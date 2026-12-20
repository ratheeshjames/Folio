package com.folio.reader.data.storage

import android.content.Context
import java.io.File
import java.io.IOException

/**
 * Sandboxed internal vault storage rooted at filesDir/vault/<documentId>/.
 * Enforces safe canonical relative path resolution and cascading directory cleanup.
 */
class VaultFileStore(context: Context) {

    val vaultRoot: File = File(context.filesDir, "vault").apply { mkdirs() }

    fun documentDirectory(documentId: String): File {
        val safeId = sanitizeId(documentId)
        return File(vaultRoot, safeId).apply { mkdirs() }
    }

    fun resolveSafeRelative(relativePath: String): File {
        val cleaned = relativePath.trim().replace('\\', '/')
        if (cleaned.startsWith("/") || cleaned.contains("..")) {
            throw SecurityException("Unsafe vault path rejected: $relativePath")
        }
        val candidate = File(vaultRoot, cleaned).canonicalFile
        val rootCanonical = vaultRoot.canonicalFile
        if (!candidate.path.startsWith(rootCanonical.path + File.separator) && candidate != rootCanonical) {
            throw SecurityException("Path escapes vault root: $relativePath")
        }
        return candidate
    }

    fun writeDocumentSource(
        documentId: String,
        fileName: String = "main.tex",
        content: String,
    ): String {
        val safeName = fileName.substringAfterLast('/').substringAfterLast('\\')
            .takeIf { it.isNotBlank() && !it.contains("..") }
            ?: "main.tex"
        val relativePath = "${sanitizeId(documentId)}/$safeName"
        val target = resolveSafeRelative(relativePath)
        target.parentFile?.mkdirs()
        target.writeText(content, Charsets.UTF_8)
        return relativePath
    }

    fun readDocumentSource(relativePath: String): String {
        val target = resolveSafeRelative(relativePath)
        if (!target.exists() || !target.isFile) {
            return ""
        }
        return target.readText(Charsets.UTF_8)
    }

    fun resolveInputFile(documentId: String, inputPath: String): String? {
        val docDir = documentDirectory(documentId).canonicalFile
        val cleaned = inputPath.trim().replace('\\', '/').trimStart('/')
        if (cleaned.contains("..")) return null
        val direct = File(docDir, cleaned).canonicalFile
        if (direct.path.startsWith(docDir.path + File.separator) && direct.isFile) {
            return direct.readText(Charsets.UTF_8)
        }
        val withTex = File(docDir, "$cleaned.tex").canonicalFile
        if (withTex.path.startsWith(docDir.path + File.separator) && withTex.isFile) {
            return withTex.readText(Charsets.UTF_8)
        }
        return null
    }

    fun deleteDocumentDirectory(documentId: String): Boolean {
        val dir = File(vaultRoot, sanitizeId(documentId))
        return if (dir.exists()) dir.deleteRecursively() else true
    }

    fun clearAllVaultFiles() {
        if (vaultRoot.exists()) {
            vaultRoot.listFiles()?.forEach { child ->
                if (!child.deleteRecursively()) {
                    throw IOException("Failed to remove ${child.name}")
                }
            }
        }
    }

    fun listAllRelativeFiles(): List<Pair<String, File>> {
        val rootCanonical = vaultRoot.canonicalFile
        if (!rootCanonical.exists()) return emptyList()
        return rootCanonical.walkTopDown()
            .filter { it.isFile }
            .map { file ->
                val rel = file.canonicalFile.relativeTo(rootCanonical).invariantSeparatorsPath
                rel to file
            }
            .toList()
    }

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "doc" }
}
