package com.folio.reader.ui.state

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.folio.reader.data.repository.FolioRepository
import com.folio.reader.domain.model.ActiveScreen
import com.folio.reader.domain.model.Annotation
import com.folio.reader.domain.model.AnnotationKind
import com.folio.reader.domain.model.EditorDraft
import com.folio.reader.domain.model.ReaderState
import com.folio.reader.domain.model.TypographyPreferences
import com.folio.reader.domain.model.VaultDocument
import com.folio.reader.domain.model.VaultQueryState
import com.folio.reader.domain.parser.LatexLinter
import com.folio.reader.domain.render.HtmlSnapshotBuilder
import com.folio.reader.domain.search.DocumentSearchEngine
import com.folio.reader.domain.vault.VaultRules
import com.folio.reader.ui.modals.RestoreMode
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Unidirectional MVVM ViewModel driving Folio's StateFlow<FolioUiState>,
 * debounced scroll persistence, immediate typography persistence, live linting,
 * and offline import/export/backup operations.
 */
class FolioViewModel(
    private val repository: FolioRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FolioUiState())
    val uiState: StateFlow<FolioUiState> = _uiState.asStateFlow()

    private var scrollPersistJob: Job? = null
    private var pendingScroll: Triple<String, Int, Int>? = null // docId, offsetPx, maxPx
    private var activeEditorFolderId: String? = null

    init {
        viewModelScope.launch {
            repository.initializeVault()
        }

        viewModelScope.launch {
            combine(
                repository.foldersFlow,
                repository.documentsFlow,
                repository.annotationsFlow,
                repository.typographyFlow,
            ) { folders, docs, annotations, prefs ->
                Quadruple(folders, docs, annotations, prefs)
            }.collect { (folders, docs, annotations, prefs) ->
                _uiState.update { current ->
                    current.copy(
                        isVaultLoading = false,
                        folders = folders,
                        allDocuments = docs,
                        annotations = annotations,
                        appState = current.appState.copy(typographyPreferences = prefs),
                    )
                }
            }
        }
    }

    fun selectDocument(documentId: String) {
        val doc = _uiState.value.allDocuments.find { it.id == documentId } ?: return
        _uiState.update { current ->
            current.copy(
                isReaderParsing = true,
                appState = current.appState.copy(
                    activeScreen = ActiveScreen.READER,
                    activeDocumentId = doc.id,
                    readerState = ReaderState(chromeVisible = true),
                ),
            )
        }
        viewModelScope.launch {
            val prefs = _uiState.value.appState.typographyPreferences
            val theme = FolioRepository.themeForId(prefs.themeId)
            val parsed = repository.parseDocument(doc, theme)
            val html = HtmlSnapshotBuilder.buildReaderHtml(
                document = parsed.document,
                theme = theme,
                preferences = prefs,
                colorMap = parsed.colorMap,
            )
            _uiState.update { current ->
                current.copy(
                    isReaderParsing = false,
                    activeParsedDocument = parsed.document,
                    activeReaderHtml = html,
                    activeColorMap = parsed.colorMap,
                    activeOutlineId = parsed.document.outline.firstOrNull()?.id,
                )
            }
        }
    }

    fun getActiveDocumentAssetRoot(): File? =
        _uiState.value.activeDocument?.let { repository.getAssetRoot(it) }

    fun importFile(uri: Uri, displayName: String) {
        viewModelScope.launch {
            val theme = FolioRepository.themeForId(_uiState.value.appState.typographyPreferences.themeId)
            runCatching {
                repository.importFromUri(uri, displayName, theme)
            }.onSuccess { imported ->
                emitStatus("Imported \"${imported.title}\" offline.")
            }.onFailure { err ->
                emitStatus(err.message ?: "Import failed.")
            }
        }
    }

    fun openQuickPaste() {
        activeEditorFolderId = _uiState.value.appState.vaultQuery.activeFolderId
        _uiState.update { current ->
            current.copy(
                editorDiagnostics = emptyList(),
                appState = current.appState.copy(
                    activeScreen = ActiveScreen.EDITOR,
                    activeDocumentId = null,
                    editorDraft = EditorDraft(documentId = null, title = "", content = "", isDirty = false),
                ),
            )
        }
    }

    fun openEditor(documentId: String) {
        val doc = _uiState.value.allDocuments.find { it.id == documentId } ?: return
        activeEditorFolderId = doc.folderId
        viewModelScope.launch {
            val raw = repository.readDocumentSource(doc)
            val diagnostics = LatexLinter.lintLatexSource(raw)
            _uiState.update { current ->
                current.copy(
                    editorDiagnostics = diagnostics,
                    appState = current.appState.copy(
                        activeScreen = ActiveScreen.EDITOR,
                        activeDocumentId = doc.id,
                        editorDraft = EditorDraft(
                            documentId = doc.id,
                            title = doc.title,
                            content = raw,
                            isDirty = false,
                        ),
                    ),
                )
            }
        }
    }

    fun updateDraft(title: String, content: String, folderId: String?) {
        activeEditorFolderId = folderId
        val diagnostics = LatexLinter.lintLatexSource(content)
        _uiState.update { current ->
            current.copy(
                editorDiagnostics = diagnostics,
                appState = current.appState.copy(
                    editorDraft = current.appState.editorDraft.copy(
                        title = title,
                        content = content,
                        isDirty = true,
                    ),
                ),
            )
        }
    }

    fun saveDraft(title: String, content: String, folderId: String?) {
        val draftId = _uiState.value.appState.editorDraft.documentId
        viewModelScope.launch {
            val theme = FolioRepository.themeForId(_uiState.value.appState.typographyPreferences.themeId)
            val saved = repository.saveDocumentSource(
                documentId = draftId,
                title = title,
                content = content,
                folderId = folderId,
                theme = theme,
            )
            _uiState.update { current ->
                current.copy(
                    editorDiagnostics = emptyList(),
                    appState = current.appState.copy(
                        activeScreen = ActiveScreen.VAULT,
                        activeDocumentId = saved.id,
                        editorDraft = EditorDraft(),
                    ),
                )
            }
            emitStatus("Saved \"${saved.title}\" locally.")
        }
    }

    fun cancelDraft() {
        _uiState.update { current ->
            current.copy(
                editorDiagnostics = emptyList(),
                appState = current.appState.copy(
                    activeScreen = ActiveScreen.VAULT,
                    editorDraft = EditorDraft(),
                ),
            )
        }
    }

    fun updateVaultQuery(transform: (VaultQueryState) -> VaultQueryState) {
        _uiState.update { current ->
            current.copy(
                appState = current.appState.copy(
                    vaultQuery = transform(current.appState.vaultQuery),
                ),
            )
        }
    }

    fun toggleChrome() {
        _uiState.update { current ->
            val rs = current.appState.readerState
            current.copy(
                appState = current.appState.copy(
                    readerState = rs.copy(chromeVisible = !rs.chromeVisible),
                ),
            )
        }
    }

    fun updateTypography(transform: (TypographyPreferences) -> TypographyPreferences) {
        val clamped = VaultRules.clampTypographyPreferences(
            transform(_uiState.value.appState.typographyPreferences),
        )
        _uiState.update { current ->
            current.copy(
                appState = current.appState.copy(typographyPreferences = clamped),
            )
        }
        viewModelScope.launch {
            repository.saveTypography(clamped)
        }
    }

    fun followLink(targetAnchorId: String, returnFromId: String?) {
        _uiState.update { current ->
            val rs = current.appState.readerState
            val updatedStack = if (!returnFromId.isNullOrBlank()) {
                rs.returnJumpStack + returnFromId
            } else {
                rs.returnJumpStack + (current.activeOutlineId ?: targetAnchorId)
            }
            current.copy(
                appState = current.appState.copy(
                    readerState = rs.copy(returnJumpStack = updatedStack),
                ),
            )
        }
    }

    fun returnJump(): String? {
        val stack = _uiState.value.appState.readerState.returnJumpStack
        val target = stack.lastOrNull() ?: return null
        _uiState.update { current ->
            current.copy(
                appState = current.appState.copy(
                    readerState = current.appState.readerState.copy(
                        returnJumpStack = stack.dropLast(1),
                    ),
                ),
            )
        }
        return target
    }

    fun onScrollChanged(offsetPx: Int, maxPx: Int, activeOutlineId: String?) {
        val docId = _uiState.value.appState.activeDocumentId ?: return
        val progress = VaultRules.computeReadingProgress(offsetPx, maxPx)
        pendingScroll = Triple(docId, offsetPx, maxPx)

        _uiState.update { current ->
            current.copy(
                activeOutlineId = activeOutlineId ?: current.activeOutlineId,
                allDocuments = current.allDocuments.map { doc ->
                    if (doc.id == docId) {
                        doc.copy(scrollProgress = progress, scrollOffsetPx = offsetPx.coerceAtLeast(0))
                    } else {
                        doc
                    }
                },
            )
        }

        scrollPersistJob?.cancel()
        scrollPersistJob = viewModelScope.launch {
            delay(500L)
            flushPendingScroll()
        }
    }

    fun flushPendingScroll() {
        val snapshot = pendingScroll ?: return
        pendingScroll = null
        scrollPersistJob?.cancel()
        viewModelScope.launch {
            repository.updateScrollProgress(snapshot.first, snapshot.second, snapshot.third)
        }
    }

    fun toggleSearchInDocument() {
        _uiState.update { current ->
            val rs = current.appState.readerState
            val opening = !rs.searchBarOpen
            current.copy(
                appState = current.appState.copy(
                    readerState = rs.copy(
                        searchBarOpen = opening,
                        searchQuery = if (opening) rs.searchQuery else "",
                        searchMatches = if (opening) rs.searchMatches else emptyList(),
                        activeMatchIndex = if (opening) rs.activeMatchIndex else -1,
                    ),
                ),
            )
        }
    }

    fun searchInDocument(query: String, rawLatex: Boolean = _uiState.value.appState.readerState.searchRawLatex) {
        val parsed = _uiState.value.activeParsedDocument
        val matches = if (parsed != null) {
            DocumentSearchEngine.search(parsed, query, rawLatex)
        } else {
            emptyList()
        }
        _uiState.update { current ->
            current.copy(
                appState = current.appState.copy(
                    readerState = current.appState.readerState.copy(
                        searchQuery = query,
                        searchRawLatex = rawLatex,
                        searchMatches = matches,
                        activeMatchIndex = if (matches.isNotEmpty()) 0 else -1,
                    ),
                ),
            )
        }
    }

    fun stepSearchMatch(delta: Int) {
        _uiState.update { current ->
            val rs = current.appState.readerState
            val total = rs.searchMatches.size
            if (total == 0) return@update current
            val next = (rs.activeMatchIndex + delta + total) % total
            current.copy(
                appState = current.appState.copy(
                    readerState = rs.copy(activeMatchIndex = next),
                ),
            )
        }
    }

    fun addOrUpdateAnnotation(
        existingId: String? = null,
        documentId: String,
        kind: AnnotationKind,
        anchorId: String,
        excerpt: String,
        noteText: String,
        colorHex: String?,
    ) {
        viewModelScope.launch {
            val annotation = Annotation(
                id = existingId ?: "ann_${UUID.randomUUID().toString().take(8)}",
                documentId = documentId,
                kind = kind,
                anchorId = anchorId,
                excerpt = excerpt.take(Annotation.MAX_EXCERPT_LENGTH),
                noteText = noteText.take(Annotation.MAX_NOTE_LENGTH),
                colorHex = colorHex,
                createdAtEpochMs = System.currentTimeMillis(),
            )
            repository.upsertAnnotation(annotation)
        }
    }

    fun deleteAnnotation(annotationId: String) {
        viewModelScope.launch { repository.deleteAnnotation(annotationId) }
    }

    fun createOrRenameFolder(name: String, colorHex: String, editingId: String? = null) {
        viewModelScope.launch {
            val folder = repository.createOrRenameFolder(name, colorHex, editingId)
            emitStatus("Saved folder \"${folder.name}\".")
        }
    }

    fun toggleFavorite(doc: VaultDocument) {
        viewModelScope.launch { repository.toggleFavorite(doc) }
    }

    fun moveDocumentToFolder(documentId: String, folderId: String?) {
        viewModelScope.launch { repository.moveToFolder(documentId, folderId) }
    }

    fun updateDocumentTags(documentId: String, tags: List<String>) {
        viewModelScope.launch { repository.updateTags(documentId, tags) }
    }

    fun deleteDocument(documentId: String) {
        viewModelScope.launch { repository.deleteDocument(documentId) }
    }

    fun exportTex(doc: VaultDocument, uri: Uri) {
        viewModelScope.launch {
            repository.exportDocumentTex(doc, uri)
                .onSuccess { emitStatus("Exported .tex source.") }
                .onFailure { emitStatus(it.message ?: "Export failed.") }
        }
    }

    fun exportHtml(doc: VaultDocument, uri: Uri) {
        viewModelScope.launch {
            val prefs = _uiState.value.appState.typographyPreferences
            val theme = FolioRepository.themeForId(prefs.themeId)
            repository.exportDocumentHtml(doc, uri, theme, prefs)
                .onSuccess { emitStatus("Exported standalone HTML snapshot.") }
                .onFailure { emitStatus(it.message ?: "Export failed.") }
        }
    }

    fun printDocument(doc: VaultDocument) {
        viewModelScope.launch {
            val prefs = _uiState.value.appState.typographyPreferences
            val theme = FolioRepository.themeForId(prefs.themeId)
            repository.printDocument(doc, theme, prefs)
        }
    }

    fun createBackupZip(uri: Uri) {
        viewModelScope.launch {
            repository.createBackupZip(uri)
                .onSuccess { emitStatus("Created versioned backup archive.") }
                .onFailure { emitStatus(it.message ?: "Backup failed.") }
        }
    }

    fun restoreBackupZip(uri: Uri, mode: RestoreMode) {
        viewModelScope.launch {
            repository.restoreBackupZip(uri, mode)
                .onSuccess { count ->
                    _uiState.update { it.copy(backupErrorMessage = null) }
                    emitStatus("Restored $count document(s) cleanly.")
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(backupErrorMessage = err.message ?: "Backup archive is corrupt or unsupported.")
                    }
                }
        }
    }

    fun clearBackupError() {
        _uiState.update { it.copy(backupErrorMessage = null) }
    }

    fun navigateBackToVault() {
        flushPendingScroll()
        _uiState.update { current ->
            current.copy(
                appState = current.appState.copy(activeScreen = ActiveScreen.VAULT),
            )
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun emitStatus(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

    class Factory(private val repository: FolioRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FolioViewModel(repository) as T
        }
    }
}
