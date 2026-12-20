package com.folio.reader.data.repository

import android.content.Context
import android.net.Uri
import com.folio.reader.data.archive.ZipArchiveAdapter
import com.folio.reader.data.db.AnnotationEntity
import com.folio.reader.data.db.FolioDatabase
import com.folio.reader.data.db.FolderEntity
import com.folio.reader.data.db.VaultDocumentEntity
import com.folio.reader.data.export.DocumentExportAdapter
import com.folio.reader.data.prefs.PreferencesStore
import com.folio.reader.data.storage.StarterDocumentSeeder
import com.folio.reader.data.storage.VaultFileStore
import com.folio.reader.domain.model.Annotation
import com.folio.reader.domain.model.Folder
import com.folio.reader.domain.model.ReadingTheme
import com.folio.reader.domain.model.ReadingThemeId
import com.folio.reader.domain.model.TypographyPreferences
import com.folio.reader.domain.model.VaultBackupManifest
import com.folio.reader.domain.model.VaultDocument
import com.folio.reader.domain.parser.LatexReflowParser
import com.folio.reader.domain.parser.ReflowParseResult
import com.folio.reader.domain.render.HtmlSnapshotBuilder
import com.folio.reader.domain.vault.VaultRules
import com.folio.reader.ui.modals.RestoreMode
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Single source of truth coordinating Room DAOs, DataStore Preferences,
 * sandboxed VaultFileStore, ZipArchiveAdapter, and pure domain engines.
 */
class FolioRepository(
    private val context: Context,
    private val database: FolioDatabase,
    private val preferencesStore: PreferencesStore,
    private val fileStore: VaultFileStore,
    private val exportAdapter: DocumentExportAdapter,
) {
    private val folderDao = database.folderDao()
    private val documentDao = database.documentDao()
    private val annotationDao = database.annotationDao()
    private val seeder = StarterDocumentSeeder(folderDao, documentDao, fileStore, preferencesStore)
    private val json = Json { ignoreUnknownKeys = true }

    val foldersFlow: Flow<List<Folder>> = folderDao.observeAll().map { list -> list.map { it.toDomain() } }
    val documentsFlow: Flow<List<VaultDocument>> = documentDao.observeAll().map { list -> list.map { it.toDomain() } }
    val annotationsFlow: Flow<List<Annotation>> = annotationDao.observeAll().map { list -> list.map { it.toDomain() } }
    val typographyFlow: Flow<TypographyPreferences> = preferencesStore.typographyPreferences

    suspend fun initializeVault() = withContext(Dispatchers.IO) {
        seeder.seedIfNeeded()
    }

    suspend fun saveTypography(prefs: TypographyPreferences) {
        preferencesStore.saveTypographyPreferences(prefs)
    }

    suspend fun createOrRenameFolder(
        name: String,
        colorHex: String,
        editingFolderId: String? = null,
    ): Folder = withContext(Dispatchers.IO) {
        val id = editingFolderId ?: "folder_${UUID.randomUUID().toString().take(8)}"
        val existing = folderDao.getAll().find { it.id == id }
        val folder = Folder(
            id = id,
            name = name.trim(),
            colorHex = colorHex,
            createdAtEpochMs = existing?.createdAtEpochMs ?: System.currentTimeMillis(),
        )
        folderDao.upsert(FolderEntity.fromDomain(folder))
        folder
    }

    suspend fun deleteFolder(folderId: String) = withContext(Dispatchers.IO) {
        folderDao.deleteFolderSafely(folderId)
    }

    suspend fun saveDocumentSource(
        documentId: String?,
        title: String,
        content: String,
        folderId: String?,
        theme: ReadingTheme,
    ): VaultDocument = withContext(Dispatchers.IO) {
        val id = documentId ?: "doc_${UUID.randomUUID().toString().take(8)}"
        val existing = documentDao.getById(id)?.toDomain()
        val parsed = LatexReflowParser.parseLatexToReflow(
            rawSource = content,
            theme = theme,
            resolver = { path -> fileStore.resolveInputFile(id, path) },
        )
        val relPath = fileStore.writeDocumentSource(documentId = id, content = content)
        val now = System.currentTimeMillis()
        val cleanTitle = title.trim().ifBlank { parsed.suggestedTitle }.take(VaultDocument.MAX_TITLE_LENGTH)

        val doc = VaultDocument(
            id = id,
            title = cleanTitle,
            folderId = folderId,
            tags = existing?.tags ?: listOf("quick-paste"),
            relativeSourcePath = relPath,
            assetRootPath = existing?.assetRootPath,
            isFavorite = existing?.isFavorite ?: false,
            scrollProgress = existing?.scrollProgress ?: 0f,
            scrollOffsetPx = existing?.scrollOffsetPx ?: 0,
            sectionCount = parsed.sectionCount,
            equationCount = parsed.equationCount,
            lastOpenedAtEpochMs = existing?.lastOpenedAtEpochMs,
            updatedAtEpochMs = now,
            createdAtEpochMs = existing?.createdAtEpochMs ?: now,
        )
        documentDao.upsert(VaultDocumentEntity.fromDomain(doc))
        doc
    }

    suspend fun importFromUri(
        uri: Uri,
        displayName: String,
        theme: ReadingTheme,
    ): VaultDocument = withContext(Dispatchers.IO) {
        val docId = "doc_${UUID.randomUUID().toString().take(8)}"
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Could not read selected file.")

        val isZip = displayName.endsWith(".zip", ignoreCase = true)
        val (relPath, rawSource) = stream.use { input ->
            if (isZip) {
                val imported = ZipArchiveAdapter.importLatexZip(docId, input, fileStore)
                imported.primaryRelativePath to imported.primaryContent
            } else {
                val text = input.bufferedReader(Charsets.UTF_8).readText()
                val safeName = displayName.ifBlank { "main.tex" }
                val path = fileStore.writeDocumentSource(docId, safeName, text)
                path to text
            }
        }

        val parsed = LatexReflowParser.parseLatexToReflow(
            rawSource = rawSource,
            theme = theme,
            resolver = { path -> fileStore.resolveInputFile(docId, path) },
        )
        val now = System.currentTimeMillis()
        val fallbackTitle = displayName.substringBeforeLast('.').ifBlank { "Imported Document" }
        val finalTitle = if (parsed.suggestedTitle == "Untitled Document") fallbackTitle else parsed.suggestedTitle

        val doc = VaultDocument(
            id = docId,
            title = finalTitle.take(VaultDocument.MAX_TITLE_LENGTH),
            folderId = null,
            tags = listOf(if (isZip) "archive" else "imported"),
            relativeSourcePath = relPath,
            assetRootPath = if (isZip) fileStore.documentDirectory(docId).canonicalPath else null,
            isFavorite = false,
            scrollProgress = 0f,
            scrollOffsetPx = 0,
            sectionCount = parsed.sectionCount,
            equationCount = parsed.equationCount,
            lastOpenedAtEpochMs = now,
            updatedAtEpochMs = now,
            createdAtEpochMs = now,
        )
        documentDao.upsert(VaultDocumentEntity.fromDomain(doc))
        doc
    }

    suspend fun readDocumentSource(doc: VaultDocument): String = withContext(Dispatchers.IO) {
        fileStore.readDocumentSource(doc.relativeSourcePath)
    }

    suspend fun parseDocument(
        doc: VaultDocument,
        theme: ReadingTheme,
    ): ReflowParseResult = withContext(Dispatchers.IO) {
        val raw = fileStore.readDocumentSource(doc.relativeSourcePath)
        LatexReflowParser.parseLatexToReflow(
            rawSource = raw,
            theme = theme,
            resolver = { path -> fileStore.resolveInputFile(doc.id, path) },
        )
    }

    fun getAssetRoot(doc: VaultDocument): File? =
        doc.assetRootPath?.let { File(it) }?.takeIf { it.exists() && it.isDirectory }

    suspend fun updateScrollProgress(
        documentId: String,
        offsetPx: Int,
        maxPx: Int,
    ) = withContext(Dispatchers.IO) {
        val progress = VaultRules.computeReadingProgress(offsetPx, maxPx)
        documentDao.updateScrollState(
            documentId = documentId,
            progress = progress,
            offsetPx = offsetPx.coerceAtLeast(0),
            openedAtMs = System.currentTimeMillis(),
        )
    }

    suspend fun toggleFavorite(document: VaultDocument) = withContext(Dispatchers.IO) {
        documentDao.updateFavorite(
            documentId = document.id,
            favorite = !document.isFavorite,
            updatedAtMs = System.currentTimeMillis(),
        )
    }

    suspend fun moveToFolder(documentId: String, folderId: String?) = withContext(Dispatchers.IO) {
        documentDao.moveToFolder(
            documentId = documentId,
            folderId = folderId,
            updatedAtMs = System.currentTimeMillis(),
        )
    }

    suspend fun updateTags(documentId: String, rawTags: List<String>) = withContext(Dispatchers.IO) {
        val normalized = VaultRules.normalizeTags(rawTags)
        documentDao.updateTags(
            documentId = documentId,
            tagsJson = json.encodeToString(normalized),
            updatedAtMs = System.currentTimeMillis(),
        )
    }

    suspend fun deleteDocument(documentId: String) = withContext(Dispatchers.IO) {
        documentDao.deleteById(documentId)
        fileStore.deleteDocumentDirectory(documentId)
    }

    suspend fun upsertAnnotation(annotation: Annotation) = withContext(Dispatchers.IO) {
        annotationDao.upsert(AnnotationEntity.fromDomain(annotation))
    }

    suspend fun deleteAnnotation(annotationId: String) = withContext(Dispatchers.IO) {
        annotationDao.deleteById(annotationId)
    }

    suspend fun exportDocumentTex(doc: VaultDocument, targetUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        val raw = fileStore.readDocumentSource(doc.relativeSourcePath)
        exportAdapter.writeTextToUri(targetUri, raw)
    }

    suspend fun exportDocumentHtml(
        doc: VaultDocument,
        targetUri: Uri,
        theme: ReadingTheme,
        prefs: TypographyPreferences,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val parsed = parseDocument(doc, theme)
        val html = HtmlSnapshotBuilder.buildReaderHtml(
            document = parsed.document,
            theme = theme,
            preferences = prefs,
            colorMap = parsed.colorMap,
            standaloneExport = true,
        )
        exportAdapter.writeTextToUri(targetUri, html)
    }

    suspend fun printDocument(
        doc: VaultDocument,
        theme: ReadingTheme,
        prefs: TypographyPreferences,
    ) {
        val parsed = parseDocument(doc, theme)
        val html = HtmlSnapshotBuilder.buildReaderHtml(
            document = parsed.document,
            theme = theme,
            preferences = prefs,
            colorMap = parsed.colorMap,
            standaloneExport = true,
        )
        withContext(Dispatchers.Main) {
            exportAdapter.printHtmlDocument(doc.title, html)
        }
    }

    suspend fun createBackupZip(targetUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val manifest = VaultBackupManifest(
                schemaVersion = VaultBackupManifest.CURRENT_SCHEMA_VERSION,
                exportedAtEpochMs = System.currentTimeMillis(),
                folders = folderDao.getAll().map { it.toDomain() },
                documents = documentDao.getAll().map { it.toDomain() },
                annotations = annotationDao.getAll().map { it.toDomain() },
                typographyPreferences = preferencesStore.typographyPreferences.first(),
            )
            val stream = context.contentResolver.openOutputStream(targetUri)
                ?: throw IllegalStateException("Could not open backup destination.")
            stream.use { out ->
                ZipArchiveAdapter.writeVaultBackupZip(manifest, fileStore, out)
            }
        }
    }

    suspend fun restoreBackupZip(sourceUri: Uri, mode: RestoreMode): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val stream = context.contentResolver.openInputStream(sourceUri)
                ?: throw IllegalStateException("Could not open selected backup archive.")
            val parsed = stream.use { input -> ZipArchiveAdapter.readVaultBackupZip(input) }

            if (mode == RestoreMode.REPLACE) {
                annotationDao.deleteAll()
                documentDao.deleteAll()
                folderDao.deleteAll()
                fileStore.clearAllVaultFiles()
            }

            parsed.files.forEach { (relPath, bytes) ->
                val target = fileStore.resolveSafeRelative(relPath)
                target.parentFile?.mkdirs()
                target.writeBytes(bytes)
            }

            folderDao.upsertAll(parsed.manifest.folders.map { FolderEntity.fromDomain(it) })
            documentDao.upsertAll(parsed.manifest.documents.map { VaultDocumentEntity.fromDomain(it) })
            annotationDao.upsertAll(parsed.manifest.annotations.map { AnnotationEntity.fromDomain(it) })
            preferencesStore.saveTypographyPreferences(parsed.manifest.typographyPreferences)

            parsed.manifest.documents.size
        }
    }

    companion object {
        fun themeForId(id: ReadingThemeId): ReadingTheme = when (id) {
            ReadingThemeId.PAPER_DAYLIGHT -> ReadingTheme(
                id = id,
                displayName = "Paper Daylight",
                backgroundHex = "#FAF9F6",
                foregroundHex = "#1C1E21",
                accentHex = "#2B5B84",
                isDark = false,
                minContrast = 4.5f,
            )

            ReadingThemeId.WARM_SEPIA -> ReadingTheme(
                id = id,
                displayName = "Warm Sepia",
                backgroundHex = "#F4EDE1",
                foregroundHex = "#2B2218",
                accentHex = "#7A4E24",
                isDark = false,
                minContrast = 4.5f,
            )

            ReadingThemeId.SAGE_EYE_REST -> ReadingTheme(
                id = id,
                displayName = "Sage Eye-Rest",
                backgroundHex = "#EAF0E8",
                foregroundHex = "#1D2820",
                accentHex = "#2F6349",
                isDark = false,
                minContrast = 4.5f,
            )

            ReadingThemeId.CHARCOAL_NIGHT -> ReadingTheme(
                id = id,
                displayName = "Charcoal Night",
                backgroundHex = "#16181D",
                foregroundHex = "#E6E8EE",
                accentHex = "#8AB4F8",
                isDark = true,
                minContrast = 4.5f,
            )

            ReadingThemeId.AMOLED_MIDNIGHT -> ReadingTheme(
                id = id,
                displayName = "AMOLED Midnight",
                backgroundHex = "#000000",
                foregroundHex = "#DCE0E8",
                accentHex = "#91C4F2",
                isDark = true,
                minContrast = 7.0f,
            )
        }
    }
}
