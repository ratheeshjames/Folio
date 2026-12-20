package com.folio.reader.data.archive

import com.folio.reader.data.storage.VaultFileStore
import com.folio.reader.domain.model.VaultBackupManifest
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class ImportedLatexArchive(
    val primaryRelativePath: String,
    val primaryContent: String,
    val extractedCount: Int,
)

data class ParsedBackupArchive(
    val manifest: VaultBackupManifest,
    val files: Map<String, ByteArray>,
)

/**
 * Hardened ZIP archive importer and versioned VaultBackupManifest (schema v2)
 * exporter/restorer enforcing strict zip-slip defense, allowed extensions,
 * size caps, and future schemaVersion rejection.
 */
object ZipArchiveAdapter {

    const val MANIFEST_ENTRY_NAME = "manifest.json"
    const val FILES_PREFIX = "files/"
    private const val MAX_ENTRY_BYTES = 16L * 1024L * 1024L // 16 MB per entry
    private const val MAX_TOTAL_BYTES = 64L * 1024L * 1024L // 64 MB total
    private const val MAX_ENTRY_COUNT = 500

    private val ALLOWED_EXTENSIONS = setOf(
        "tex", "ltx", "txt", "bib", "sty", "cls", "png", "jpg", "jpeg", "svg", "webp",
    )

    private val BackupJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    /**
     * Validates an archive entry path against zip-slip traversal, absolute paths,
     * and null bytes. Throws SecurityException on unsafe paths.
     */
    fun validateArchiveEntryPath(rawEntryName: String): String {
        if (rawEntryName.contains('\u0000')) {
            throw SecurityException("Archive entry contains null byte: $rawEntryName")
        }
        val normalized = rawEntryName.replace('\\', '/').trim()
        if (normalized.isEmpty()) {
            throw SecurityException("Archive entry path is empty.")
        }
        if (normalized.startsWith("/") || Regex("^[a-zA-Z]:").containsMatchIn(normalized)) {
            throw SecurityException("Absolute archive path rejected: $rawEntryName")
        }
        val segments = normalized.split('/')
        if (segments.any { it == ".." }) {
            throw SecurityException("Zip-slip traversal path rejected: $rawEntryName")
        }
        return segments.filter { it.isNotEmpty() && it != "." }.joinToString("/")
    }

    /**
     * Validates schemaVersion strictly before deserializing optional v2.x fields.
     */
    fun parseAndValidateManifest(manifestJson: String): VaultBackupManifest {
        val root = try {
            BackupJson.parseToJsonElement(manifestJson).jsonObject
        } catch (ex: Exception) {
            throw IllegalArgumentException("Corrupt backup manifest JSON.", ex)
        }
        val version = root["schemaVersion"]?.jsonPrimitive?.intOrNull
            ?: throw IllegalArgumentException("Backup manifest is missing schemaVersion.")

        if (version != VaultBackupManifest.CURRENT_SCHEMA_VERSION) {
            throw IllegalArgumentException(
                "Unsupported backup schemaVersion $version (expected ${VaultBackupManifest.CURRENT_SCHEMA_VERSION}).",
            )
        }

        return try {
            BackupJson.decodeFromString<VaultBackupManifest>(manifestJson)
        } catch (ex: Exception) {
            throw IllegalArgumentException("Backup manifest could not be parsed cleanly.", ex)
        }
    }

    fun importLatexZip(
        documentId: String,
        inputStream: InputStream,
        fileStore: VaultFileStore,
    ): ImportedLatexArchive {
        val targetDir = fileStore.documentDirectory(documentId).canonicalFile
        var totalBytes = 0L
        var extracted = 0
        val texFiles = mutableListOf<File>()

        try {
            ZipInputStream(BufferedInputStream(inputStream)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) {
                        zip.closeEntry()
                        continue
                    }
                    extracted++
                    if (extracted > MAX_ENTRY_COUNT) {
                        throw IllegalArgumentException("Archive exceeds max file count ($MAX_ENTRY_COUNT).")
                    }

                    val safeRel = validateArchiveEntryPath(entry.name)
                    val ext = safeRel.substringAfterLast('.', "").lowercase()
                    if (ext !in ALLOWED_EXTENSIONS) {
                        zip.closeEntry()
                        continue
                    }

                    val outFile = File(targetDir, safeRel).canonicalFile
                    if (!outFile.path.startsWith(targetDir.path + File.separator)) {
                        throw SecurityException("Zip-slip entry escaped destination: ${entry.name}")
                    }
                    outFile.parentFile?.mkdirs()

                    var entryBytes = 0L
                    BufferedOutputStream(outFile.outputStream()).use { out ->
                        val buffer = ByteArray(8192)
                        while (true) {
                            val read = zip.read(buffer)
                            if (read <= 0) break
                            entryBytes += read
                            totalBytes += read
                            if (entryBytes > MAX_ENTRY_BYTES || totalBytes > MAX_TOTAL_BYTES) {
                                throw IllegalArgumentException("Archive exceeds allowed size limits.")
                            }
                            out.write(buffer, 0, read)
                        }
                    }

                    if (ext == "tex" || ext == "ltx" || ext == "txt") {
                        texFiles += outFile
                    }
                    zip.closeEntry()
                }
            }

            if (texFiles.isEmpty()) {
                throw IllegalArgumentException("Archive contains no readable .tex or .txt files.")
            }

            val primary = texFiles.firstOrNull { it.name.equals("main.tex", ignoreCase = true) }
                ?: texFiles.first()
            val relativeToVault = primary.canonicalFile
                .relativeTo(fileStore.vaultRoot.canonicalFile)
                .invariantSeparatorsPath

            return ImportedLatexArchive(
                primaryRelativePath = relativeToVault,
                primaryContent = primary.readText(Charsets.UTF_8),
                extractedCount = extracted,
            )
        } catch (ex: Exception) {
            fileStore.deleteDocumentDirectory(documentId)
            throw ex
        }
    }

    fun writeVaultBackupZip(
        manifest: VaultBackupManifest,
        fileStore: VaultFileStore,
        outputStream: OutputStream,
    ) {
        ZipOutputStream(BufferedOutputStream(outputStream)).use { zip ->
            val manifestBytes = BackupJson.encodeToString(manifest).toByteArray(Charsets.UTF_8)
            zip.putNextEntry(ZipEntry(MANIFEST_ENTRY_NAME))
            zip.write(manifestBytes)
            zip.closeEntry()

            fileStore.listAllRelativeFiles().forEach { (relPath, file) ->
                val safeRel = validateArchiveEntryPath(relPath)
                zip.putNextEntry(ZipEntry("$FILES_PREFIX$safeRel"))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    fun readVaultBackupZip(inputStream: InputStream): ParsedBackupArchive {
        var manifestJson: String? = null
        val files = linkedMapOf<String, ByteArray>()
        var totalBytes = 0L
        var entryCount = 0

        ZipInputStream(BufferedInputStream(inputStream)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (entry.isDirectory) {
                    zip.closeEntry()
                    continue
                }
                entryCount++
                if (entryCount > MAX_ENTRY_COUNT) {
                    throw IllegalArgumentException("Backup archive exceeds max entry count.")
                }

                val safeName = validateArchiveEntryPath(entry.name)
                val bytes = readBoundedBytes(zip, MAX_ENTRY_BYTES)
                totalBytes += bytes.size
                if (totalBytes > MAX_TOTAL_BYTES) {
                    throw IllegalArgumentException("Backup archive exceeds max allowed size.")
                }

                when {
                    safeName == MANIFEST_ENTRY_NAME -> {
                        manifestJson = bytes.toString(Charsets.UTF_8)
                    }

                    safeName.startsWith(FILES_PREFIX) -> {
                        val rel = validateArchiveEntryPath(safeName.removePrefix(FILES_PREFIX))
                        files[rel] = bytes
                    }
                }
                zip.closeEntry()
            }
        }

        val rawManifest = manifestJson
            ?: throw IllegalArgumentException("Backup archive is missing manifest.json.")
        val manifest = parseAndValidateManifest(rawManifest)
        return ParsedBackupArchive(manifest = manifest, files = files)
    }

    private fun readBoundedBytes(input: InputStream, limit: Long): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > limit) {
                throw IllegalArgumentException("Backup archive entry exceeds max size limit.")
            }
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }
}
