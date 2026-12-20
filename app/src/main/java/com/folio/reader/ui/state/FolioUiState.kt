package com.folio.reader.ui.state

import com.folio.reader.domain.model.Annotation
import com.folio.reader.domain.model.AppState
import com.folio.reader.domain.model.Folder
import com.folio.reader.domain.model.ParseDiagnostic
import com.folio.reader.domain.model.ParsedDocument
import com.folio.reader.domain.model.VaultDocument
import com.folio.reader.domain.vault.VaultRules

/**
 * Complete reactive UI state snapshot exposed via StateFlow from FolioViewModel.
 */
data class FolioUiState(
    val appState: AppState = AppState(),
    val isVaultLoading: Boolean = true,
    val isReaderParsing: Boolean = false,
    val folders: List<Folder> = emptyList(),
    val allDocuments: List<VaultDocument> = emptyList(),
    val annotations: List<Annotation> = emptyList(),
    val activeParsedDocument: ParsedDocument? = null,
    val activeReaderHtml: String = "",
    val activeOutlineId: String? = null,
    val activeColorMap: Map<String, String> = emptyMap(),
    val editorDiagnostics: List<ParseDiagnostic> = emptyList(),
    val backupErrorMessage: String? = null,
    val statusMessage: String? = null,
) {
    val visibleDocuments: List<VaultDocument>
        get() = VaultRules.filterAndSortDocuments(allDocuments, appState.vaultQuery)

    val activeDocument: VaultDocument?
        get() = appState.activeDocumentId?.let { id -> allDocuments.find { it.id == id } }

    val availableTags: List<String>
        get() = allDocuments.flatMap { it.tags }.distinct().sorted()
}
