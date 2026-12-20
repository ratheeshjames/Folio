package com.folio.reader.ui.navigation

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.folio.reader.domain.model.ActiveScreen
import com.folio.reader.domain.model.Annotation
import com.folio.reader.domain.model.ParseDiagnostic
import com.folio.reader.domain.model.ReadingThemeId
import com.folio.reader.domain.model.SmartFilter
import com.folio.reader.domain.model.SortOption
import com.folio.reader.domain.model.TypographyPreferences
import com.folio.reader.domain.model.VaultDocument
import com.folio.reader.domain.model.VaultQueryState
import com.folio.reader.ui.components.DrawerUtilityAction
import com.folio.reader.ui.components.FloatingSearchBar
import com.folio.reader.ui.components.FolioBottomBar
import com.folio.reader.ui.components.FolioDrawerContent
import com.folio.reader.ui.components.ReaderShimmerSkeleton
import com.folio.reader.ui.components.VaultShimmerSkeleton
import com.folio.reader.ui.components.rememberFolioHaptics
import com.folio.reader.ui.modals.AnnotationDialog
import com.folio.reader.ui.modals.DeleteDocumentDialog
import com.folio.reader.ui.modals.DiagnosticDetailDialog
import com.folio.reader.ui.modals.DiscardChangesDialog
import com.folio.reader.ui.modals.ExportBackupSheet
import com.folio.reader.ui.modals.FolderDialog
import com.folio.reader.ui.modals.LocalProfileSheet
import com.folio.reader.ui.modals.MoveToFolderDialog
import com.folio.reader.ui.modals.OutlineAnnotationsSheet
import com.folio.reader.ui.modals.RestoreMode
import com.folio.reader.ui.modals.TagEditorDialog
import com.folio.reader.ui.modals.TypographySheet
import com.folio.reader.ui.screens.editor.EditorScreen
import com.folio.reader.ui.screens.reader.ReaderScreen
import com.folio.reader.ui.screens.vault.VaultScreen
import com.folio.reader.ui.state.FolioViewModel
import com.folio.reader.ui.theme.CuratedReadingThemes
import kotlinx.coroutines.launch

/**
 * Root navigation shell driven completely by FolioViewModel StateFlow, Room persistence,
 * SAF zero-permission document pickers, shimmer loading states, and overlay-first back handling.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun FolioNavHost(
    viewModel: FolioViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = rememberFolioHaptics()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var activeVaultTab by remember { mutableStateOf<FolioDestination.VaultTab>(FolioDestination.VaultTab.All) }
    var searchExpanded by remember { mutableStateOf(false) }
    var speedDialExpanded by remember { mutableStateOf(false) }
    var editorIsDirty by remember { mutableStateOf(false) }

    // Modal visibility state
    var showProfileSheet by remember { mutableStateOf(false) }
    var showTypographySheet by remember { mutableStateOf(false) }
    var showOutlineSheet by remember { mutableStateOf(false) }
    var showFolderDialog by remember { mutableStateOf(false) }
    var showExportBackupSheet by remember { mutableStateOf(false) }
    var exportDocumentContext by remember { mutableStateOf<VaultDocument?>(null) }
    var moveFolderTarget by remember { mutableStateOf<VaultDocument?>(null) }
    var deleteTarget by remember { mutableStateOf<VaultDocument?>(null) }
    var tagEditorTarget by remember { mutableStateOf<VaultDocument?>(null) }
    var activeDiagnostic by remember { mutableStateOf<ParseDiagnostic?>(null) }
    var annotationDraft by remember { mutableStateOf<Pair<String, String>?>(null) }
    var editingAnnotation by remember { mutableStateOf<Annotation?>(null) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    var pendingRestoreMode by remember { mutableStateOf(RestoreMode.MERGE) }

    // Zero-permission SAF pickers
    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            val displayName = resolveDisplayName(context, uri) ?: "imported.tex"
            viewModel.importFile(uri, displayName)
        }
    }

    val exportTexLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/x-tex"),
    ) { uri: Uri? ->
        val doc = exportDocumentContext
        if (uri != null && doc != null) {
            viewModel.exportTex(doc, uri)
        }
    }

    val exportHtmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/html"),
    ) { uri: Uri? ->
        val doc = exportDocumentContext
        if (uri != null && doc != null) {
            viewModel.exportHtml(doc, uri)
        }
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.createBackupZip(uri)
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.restoreBackupZip(uri, pendingRestoreMode)
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusMessage()
    }

    val appState = uiState.appState
    val queryState = appState.vaultQuery
    val typographyPrefs = appState.typographyPreferences
    val activeReadingPalette = remember(typographyPrefs.themeId) {
        CuratedReadingThemes.find { it.id == typographyPrefs.themeId.key } ?: CuratedReadingThemes.first()
    }

    val isVaultTopLevel = appState.activeScreen == ActiveScreen.VAULT
    val folderCounts = remember(uiState.allDocuments, uiState.folders) {
        uiState.folders.associate { folder -> folder.id to uiState.allDocuments.count { it.folderId == folder.id } }
    }
    val filterCounts = remember(uiState.allDocuments) {
        mapOf(
            SmartFilter.ALL to uiState.allDocuments.size,
            SmartFilter.FAVORITES to uiState.allDocuments.count { it.isFavorite },
            SmartFilter.UNREAD to uiState.allDocuments.count { it.scrollProgress == 0f },
            SmartFilter.IN_PROGRESS to uiState.allDocuments.count { it.scrollProgress > 0f && it.scrollProgress < 1f },
            SmartFilter.RECENT to uiState.allDocuments.count { it.lastOpenedAtEpochMs != null },
        )
    }

    val hasAnyModalOpen = showProfileSheet ||
        showTypographySheet ||
        showOutlineSheet ||
        showFolderDialog ||
        showExportBackupSheet ||
        moveFolderTarget != null ||
        deleteTarget != null ||
        tagEditorTarget != null ||
        activeDiagnostic != null ||
        annotationDraft != null ||
        editingAnnotation != null ||
        showDiscardDialog

    val attemptLeaveEditor: () -> Unit = {
        if (editorIsDirty) {
            showDiscardDialog = true
        } else {
            viewModel.cancelDraft()
        }
    }

    // Strict overlay-first back handling
    BackHandler(
        enabled = hasAnyModalOpen ||
            drawerState.isOpen ||
            searchExpanded ||
            speedDialExpanded ||
            (appState.activeScreen == ActiveScreen.READER && appState.readerState.searchBarOpen) ||
            !isVaultTopLevel ||
            activeVaultTab != FolioDestination.VaultTab.All,
    ) {
        when {
            showDiscardDialog -> showDiscardDialog = false
            editingAnnotation != null -> editingAnnotation = null
            annotationDraft != null -> annotationDraft = null
            activeDiagnostic != null -> activeDiagnostic = null
            tagEditorTarget != null -> tagEditorTarget = null
            deleteTarget != null -> deleteTarget = null
            moveFolderTarget != null -> moveFolderTarget = null
            showFolderDialog -> showFolderDialog = false
            showExportBackupSheet -> {
                showExportBackupSheet = false
                viewModel.clearBackupError()
            }
            showOutlineSheet -> showOutlineSheet = false
            showTypographySheet -> showTypographySheet = false
            showProfileSheet -> showProfileSheet = false
            drawerState.isOpen -> coroutineScope.launch { drawerState.close() }
            searchExpanded -> searchExpanded = false
            speedDialExpanded -> speedDialExpanded = false
            appState.activeScreen == ActiveScreen.READER && appState.readerState.searchBarOpen -> {
                viewModel.toggleSearchInDocument()
            }
            appState.activeScreen == ActiveScreen.EDITOR -> attemptLeaveEditor()
            !isVaultTopLevel -> viewModel.navigateBackToVault()
            activeVaultTab != FolioDestination.VaultTab.All -> {
                activeVaultTab = FolioDestination.VaultTab.All
                viewModel.updateVaultQuery {
                    it.copy(activeFilter = SmartFilter.ALL, activeFolderId = null, activeTag = null)
                }
            }
        }
    }

    ModalNavigationDrawer(
        modifier = modifier,
        drawerState = drawerState,
        gesturesEnabled = isVaultTopLevel && !searchExpanded && !speedDialExpanded && !hasAnyModalOpen,
        drawerContent = {
            FolioDrawerContent(
                activeFilter = queryState.activeFilter,
                activeFolderId = queryState.activeFolderId,
                activeTag = queryState.activeTag,
                folders = uiState.folders,
                folderCounts = folderCounts,
                filterCounts = filterCounts,
                availableTags = uiState.availableTags,
                onSelectFilter = { filter ->
                    viewModel.updateVaultQuery {
                        it.copy(activeFilter = filter, activeFolderId = null, activeTag = null)
                    }
                    activeVaultTab = when (filter) {
                        SmartFilter.IN_PROGRESS -> FolioDestination.VaultTab.InProgress
                        SmartFilter.FAVORITES -> FolioDestination.VaultTab.Favorites
                        else -> FolioDestination.VaultTab.All
                    }
                    viewModel.navigateBackToVault()
                    coroutineScope.launch { drawerState.close() }
                },
                onSelectFolder = { folderId ->
                    viewModel.updateVaultQuery { it.copy(activeFolderId = folderId, activeTag = null) }
                    activeVaultTab = FolioDestination.VaultTab.All
                    viewModel.navigateBackToVault()
                    coroutineScope.launch { drawerState.close() }
                },
                onSelectTag = { tag ->
                    viewModel.updateVaultQuery { it.copy(activeTag = tag) }
                    activeVaultTab = FolioDestination.VaultTab.All
                    viewModel.navigateBackToVault()
                    coroutineScope.launch { drawerState.close() }
                },
                onNewFolderClick = {
                    coroutineScope.launch { drawerState.close() }
                    showFolderDialog = true
                },
                onUtilityClick = { action ->
                    coroutineScope.launch {
                        drawerState.close()
                        when (action) {
                            DrawerUtilityAction.BACKUP_RESTORE -> {
                                exportDocumentContext = null
                                viewModel.clearBackupError()
                                showExportBackupSheet = true
                            }
                            DrawerUtilityAction.READING_PREFERENCES -> showTypographySheet = true
                            DrawerUtilityAction.OFFLINE_PRIVACY -> {
                                snackbarHostState.showSnackbar("0 network permissions • 0 remote fetches.")
                            }
                        }
                    }
                },
            )
        },
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                FolioBottomBar(
                    visible = isVaultTopLevel && !searchExpanded,
                    selectedTab = activeVaultTab,
                    onSelectTab = { tab ->
                        speedDialExpanded = false
                        activeVaultTab = tab
                        tab.impliedFilter?.let { implied ->
                            viewModel.updateVaultQuery { it.copy(activeFilter = implied, activeFolderId = null) }
                        }
                    },
                )
            },
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize()) {
                SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
                    AnimatedContent(
                        targetState = appState.activeScreen,
                        transitionSpec = {
                            (fadeIn(animationSpec = tween(220)) + scaleIn(
                                initialScale = 0.97f,
                                animationSpec = tween(220),
                            )).togetherWith(fadeOut(animationSpec = tween(160)))
                        },
                        label = "screen_shared_transition",
                    ) { screen ->
                        when (screen) {
                            ActiveScreen.VAULT -> {
                                if (uiState.isVaultLoading) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(top = 128.dp),
                                        contentAlignment = Alignment.TopCenter,
                                    ) {
                                        VaultShimmerSkeleton(itemCount = 4)
                                    }
                                } else {
                                    val heading = when (activeVaultTab) {
                                        FolioDestination.VaultTab.Notes -> "Notes"
                                        FolioDestination.VaultTab.Favorites -> "Favorites"
                                        FolioDestination.VaultTab.InProgress -> "Reading"
                                        FolioDestination.VaultTab.All -> when (queryState.activeFilter) {
                                            SmartFilter.UNREAD -> "Unread"
                                            SmartFilter.RECENT -> "Recent"
                                            else -> "Vault"
                                        }
                                    }
                                    VaultScreen(
                                        documents = uiState.visibleDocuments,
                                        folders = uiState.folders,
                                        queryState = queryState,
                                        speedDialExpanded = speedDialExpanded,
                                        onSpeedDialExpandedChange = { speedDialExpanded = it },
                                        onSelectFilter = { filter ->
                                            viewModel.updateVaultQuery {
                                                it.copy(activeFilter = filter, activeFolderId = null, activeTag = null)
                                            }
                                        },
                                        onClearFolderFilter = {
                                            viewModel.updateVaultQuery { it.copy(activeFolderId = null) }
                                        },
                                        onClearTagFilter = {
                                            viewModel.updateVaultQuery { it.copy(activeTag = null) }
                                        },
                                        onSelectSortOption = { sort ->
                                            viewModel.updateVaultQuery { it.copy(sortOption = sort) }
                                        },
                                        onOpenDocument = { doc -> viewModel.selectDocument(doc.id) },
                                        onToggleFavorite = { doc -> viewModel.toggleFavorite(doc) },
                                        onMoveToFolder = { doc -> moveFolderTarget = doc },
                                        onEditTags = { doc -> tagEditorTarget = doc },
                                        onEditDocument = { doc ->
                                            editorIsDirty = false
                                            viewModel.openEditor(doc.id)
                                        },
                                        onExportDocument = { doc ->
                                            exportDocumentContext = doc
                                            viewModel.clearBackupError()
                                            showExportBackupSheet = true
                                        },
                                        onDeleteDocument = { doc -> deleteTarget = doc },
                                        onImportClick = {
                                            importFileLauncher.launch(
                                                arrayOf("application/zip", "application/x-tex", "text/plain", "*/*"),
                                            )
                                        },
                                        onQuickPasteClick = {
                                            editorIsDirty = false
                                            viewModel.openQuickPaste()
                                        },
                                        onNewFolderClick = { showFolderDialog = true },
                                        topOverlayPadding = 84.dp,
                                        bottomBarPadding = innerPadding.calculateBottomPadding(),
                                        headingLabel = heading,
                                        sharedTransitionScope = this@SharedTransitionLayout,
                                        animatedVisibilityScope = this@AnimatedContent,
                                    )
                                }
                            }

                            ActiveScreen.READER -> {
                                val activeDoc = uiState.activeDocument
                                if (uiState.isReaderParsing) {
                                    ReaderShimmerSkeleton(
                                        backgroundColor = activeReadingPalette.background,
                                        tintColor = activeReadingPalette.foreground,
                                    )
                                } else {
                                    ReaderScreen(
                                        documentId = activeDoc?.id,
                                        title = activeDoc?.title ?: "Reading Canvas",
                                        htmlPayload = uiState.activeReaderHtml,
                                        palette = activeReadingPalette,
                                        preferences = typographyPrefs,
                                        readerState = appState.readerState,
                                        scrollProgress = activeDoc?.scrollProgress ?: 0f,
                                        initialScrollOffsetPx = activeDoc?.scrollOffsetPx ?: 0,
                                        allowedAssetRoot = viewModel.getActiveDocumentAssetRoot(),
                                        onBackClick = { viewModel.navigateBackToVault() },
                                        onToggleChrome = { viewModel.toggleChrome() },
                                        onToggleFormulaOnly = {
                                            viewModel.updateTypography { it.copy(formulaOnlyMode = !it.formulaOnlyMode) }
                                        },
                                        onToggleSearch = { viewModel.toggleSearchInDocument() },
                                        onSearchQueryChange = { q -> viewModel.searchInDocument(q) },
                                        onToggleRawLatex = {
                                            viewModel.searchInDocument(
                                                query = appState.readerState.searchQuery,
                                                rawLatex = !appState.readerState.searchRawLatex,
                                            )
                                        },
                                        onPrevMatch = { viewModel.stepSearchMatch(-1) },
                                        onNextMatch = { viewModel.stepSearchMatch(1) },
                                        onOpenTypography = { showTypographySheet = true },
                                        onOpenOutline = { showOutlineSheet = true },
                                        onEditSource = {
                                            activeDoc?.let {
                                                editorIsDirty = false
                                                viewModel.openEditor(it.id)
                                            }
                                        },
                                        onReturnJump = { viewModel.returnJump() },
                                        onScrollChanged = { offsetPx, maxPx, outlineId ->
                                            viewModel.onScrollChanged(offsetPx, maxPx, outlineId)
                                        },
                                        onAnchorJump = { targetId, fromId ->
                                            viewModel.followLink(targetId, fromId)
                                        },
                                        onDiagnosticTapped = { lineNumber, code ->
                                            val found = uiState.activeParsedDocument?.diagnostics
                                                ?.find { it.lineNumber == lineNumber && it.code == code }
                                            activeDiagnostic = found ?: ParseDiagnostic(
                                                lineNumber = lineNumber,
                                                severity = com.folio.reader.domain.model.DiagnosticSeverity.WARNING,
                                                code = code,
                                                message = "Diagnostic reported during local LaTeX parsing.",
                                            )
                                        },
                                        onBlockLongPressed = { blockId, excerpt ->
                                            annotationDraft = blockId to excerpt
                                        },
                                        sharedTransitionScope = this@SharedTransitionLayout,
                                        animatedVisibilityScope = this@AnimatedContent,
                                    )
                                }
                            }

                            ActiveScreen.EDITOR -> {
                                val draft = appState.editorDraft
                                val initialFolder = uiState.activeDocument?.takeIf { it.id == draft.documentId }?.folderId
                                EditorScreen(
                                    initialTitle = draft.title,
                                    initialContent = draft.content,
                                    initialFolderId = initialFolder,
                                    folders = uiState.folders,
                                    onBackClick = attemptLeaveEditor,
                                    onDirtyChanged = { editorIsDirty = it },
                                    onSaveClick = { savedTitle, savedContent, folderId ->
                                        editorIsDirty = false
                                        haptics.confirm()
                                        viewModel.saveDraft(savedTitle, savedContent, folderId)
                                    },
                                )
                            }
                        }
                    }
                }

                if (isVaultTopLevel && !speedDialExpanded) {
                    FloatingSearchBar(
                        query = queryState.searchQuery,
                        onQueryChange = { updated -> viewModel.updateVaultQuery { it.copy(searchQuery = updated) } },
                        onSearch = { submitted -> viewModel.updateVaultQuery { it.copy(searchQuery = submitted) } },
                        expanded = searchExpanded,
                        onExpandedChange = { expanded -> searchExpanded = expanded },
                        onOpenDrawer = { coroutineScope.launch { drawerState.open() } },
                        onProfileClick = { showProfileSheet = true },
                        availableTags = uiState.availableTags,
                        activeTag = queryState.activeTag,
                        onSelectTag = { tag -> viewModel.updateVaultQuery { it.copy(activeTag = tag) } },
                        modifier = Modifier.align(Alignment.TopCenter),
                    )
                }
            }
        }
    }

    // ---- Modals & Sheets ----

    if (showProfileSheet) {
        LocalProfileSheet(
            documentCount = uiState.allDocuments.size,
            equationCount = uiState.allDocuments.sumOf { it.equationCount },
            annotationCount = uiState.annotations.size,
            activeThemeName = activeReadingPalette.displayName,
            onDismissRequest = { showProfileSheet = false },
            onSelectAllDocuments = {
                viewModel.updateVaultQuery { VaultQueryState(activeFilter = SmartFilter.ALL) }
                activeVaultTab = FolioDestination.VaultTab.All
                viewModel.navigateBackToVault()
            },
            onSelectFormulaFocus = {
                viewModel.updateTypography { it.copy(formulaOnlyMode = true) }
                uiState.allDocuments.firstOrNull()?.let { viewModel.selectDocument(it.id) }
            },
            onSelectRecentlyOpened = {
                viewModel.updateVaultQuery {
                    VaultQueryState(activeFilter = SmartFilter.RECENT, sortOption = SortOption.OPENED_DESC)
                }
                activeVaultTab = FolioDestination.VaultTab.All
                viewModel.navigateBackToVault()
            },
            onOpenExportBackup = {
                exportDocumentContext = null
                viewModel.clearBackupError()
                showExportBackupSheet = true
            },
            onCycleReadingTheme = {
                val themes = ReadingThemeId.entries
                val next = themes[(themes.indexOf(typographyPrefs.themeId) + 1) % themes.size]
                viewModel.updateTypography { it.copy(themeId = next) }
            },
            onInspectOfflinePrivacy = {
                coroutineScope.launch {
                    snackbarHostState.showSnackbar("Verified: 0 network permissions • 0 remote fetches.")
                }
            },
        )
    }

    if (showTypographySheet) {
        TypographySheet(
            preferences = typographyPrefs,
            onPreferencesChange = { updated -> viewModel.updateTypography { updated } },
            onResetDefaults = { viewModel.updateTypography { TypographyPreferences() } },
            onDismissRequest = { showTypographySheet = false },
        )
    }

    if (showOutlineSheet) {
        val currentDocId = uiState.activeDocument?.id
        OutlineAnnotationsSheet(
            outline = uiState.activeParsedDocument?.outline.orEmpty(),
            activeOutlineId = uiState.activeOutlineId,
            annotations = uiState.annotations.filter { currentDocId == null || it.documentId == currentDocId },
            onJumpToAnchor = { anchorId -> viewModel.followLink(anchorId, uiState.activeOutlineId) },
            onEditAnnotation = { ann -> editingAnnotation = ann },
            onDeleteAnnotation = { ann -> viewModel.deleteAnnotation(ann.id) },
            onDismissRequest = { showOutlineSheet = false },
        )
    }

    annotationDraft?.let { (anchorId, excerpt) ->
        val docId = uiState.activeDocument?.id ?: return@let
        AnnotationDialog(
            excerpt = excerpt,
            onSave = { kind, noteText, colorHex ->
                haptics.confirm()
                viewModel.addOrUpdateAnnotation(
                    documentId = docId,
                    kind = kind,
                    anchorId = anchorId,
                    excerpt = excerpt,
                    noteText = noteText,
                    colorHex = colorHex,
                )
                annotationDraft = null
            },
            onDismissRequest = { annotationDraft = null },
        )
    }

    editingAnnotation?.let { target ->
        AnnotationDialog(
            excerpt = target.excerpt,
            initialKind = target.kind,
            initialNoteText = target.noteText,
            initialColorHex = target.colorHex,
            onSave = { kind, noteText, colorHex ->
                haptics.confirm()
                viewModel.addOrUpdateAnnotation(
                    existingId = target.id,
                    documentId = target.documentId,
                    kind = kind,
                    anchorId = target.anchorId,
                    excerpt = target.excerpt,
                    noteText = noteText,
                    colorHex = colorHex,
                )
                editingAnnotation = null
            },
            onDismissRequest = { editingAnnotation = null },
        )
    }

    if (showFolderDialog) {
        FolderDialog(
            existingFolders = uiState.folders,
            onConfirm = { name, colorHex ->
                viewModel.createOrRenameFolder(name, colorHex)
                showFolderDialog = false
            },
            onDismissRequest = { showFolderDialog = false },
        )
    }

    moveFolderTarget?.let { target ->
        MoveToFolderDialog(
            documentTitle = target.title,
            currentFolderId = target.folderId,
            folders = uiState.folders,
            onSelectFolder = { newFolderId -> viewModel.moveDocumentToFolder(target.id, newFolderId) },
            onDismissRequest = { moveFolderTarget = null },
        )
    }

    deleteTarget?.let { target ->
        DeleteDocumentDialog(
            documentTitle = target.title,
            onConfirmDelete = { viewModel.deleteDocument(target.id) },
            onDismissRequest = { deleteTarget = null },
        )
    }

    tagEditorTarget?.let { target ->
        TagEditorDialog(
            initialTags = target.tags,
            onSave = { tags ->
                viewModel.updateDocumentTags(target.id, tags)
                tagEditorTarget = null
            },
            onDismissRequest = { tagEditorTarget = null },
        )
    }

    activeDiagnostic?.let { diag ->
        DiagnosticDetailDialog(
            diagnostic = diag,
            onDismissRequest = { activeDiagnostic = null },
        )
    }

    if (showExportBackupSheet) {
        ExportBackupSheet(
            documentTitle = exportDocumentContext?.title,
            restoreErrorMessage = uiState.backupErrorMessage,
            onExportTexSource = {
                val baseName = exportDocumentContext?.title?.replace(Regex("[^a-zA-Z0-9_-]"), "_") ?: "document"
                exportTexLauncher.launch("$baseName.tex")
            },
            onExportHtmlSnapshot = {
                val baseName = exportDocumentContext?.title?.replace(Regex("[^a-zA-Z0-9_-]"), "_") ?: "document"
                exportHtmlLauncher.launch("$baseName.html")
            },
            onPrintDocument = {
                exportDocumentContext?.let { viewModel.printDocument(it) }
            },
            onCreateZipBackup = {
                createBackupLauncher.launch("folio_vault_backup.zip")
            },
            onRestoreZipBackup = { mode ->
                pendingRestoreMode = mode
                restoreBackupLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
            },
            onDismissRequest = {
                showExportBackupSheet = false
                viewModel.clearBackupError()
            },
        )
    }

    if (showDiscardDialog) {
        DiscardChangesDialog(
            onKeepEditing = { showDiscardDialog = false },
            onDiscard = {
                showDiscardDialog = false
                editorIsDirty = false
                viewModel.cancelDraft()
            },
        )
    }
}

private fun resolveDisplayName(context: android.content.Context, uri: Uri): String? {
    return try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    } catch (_: Exception) {
        uri.lastPathSegment?.substringAfterLast('/')
    }
}
