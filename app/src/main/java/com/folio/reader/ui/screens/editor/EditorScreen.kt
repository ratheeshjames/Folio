package com.folio.reader.ui.screens.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.folio.reader.R
import com.folio.reader.domain.model.DiagnosticSeverity
import com.folio.reader.domain.model.Folder
import com.folio.reader.domain.model.ParseDiagnostic
import com.folio.reader.ui.components.rememberFolioHaptics
import com.folio.reader.ui.theme.FolioTheme
import com.folio.reader.ui.theme.PillShape
import com.folio.reader.ui.theme.TabularCounterStyle

/**
 * Raw LaTeX source Quick-Paste & Editing studio with synchronized line-number gutter,
 * folder picker pill, live section/equation counters, IME-docked SnippetBar, and
 * collapsible non-blocking diagnostics panel.
 */
@Composable
fun EditorScreen(
    initialTitle: String,
    initialContent: String,
    initialFolderId: String?,
    folders: List<Folder>,
    onBackClick: () -> Unit,
    onSaveClick: (title: String, content: String, folderId: String?) -> Unit,
    onDirtyChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val haptics = rememberFolioHaptics()
    var title by rememberSaveable(initialTitle) { mutableStateOf(initialTitle) }
    var selectedFolderId by rememberSaveable(initialFolderId) { mutableStateOf(initialFolderId) }
    var folderMenuExpanded by remember { mutableStateOf(false) }
    var diagnosticsExpanded by rememberSaveable { mutableStateOf(false) }

    var sourceField by remember(initialContent) {
        mutableStateOf(TextFieldValue(text = initialContent, selection = TextRange(initialContent.length)))
    }

    val isDirty = title != initialTitle ||
        sourceField.text != initialContent ||
        selectedFolderId != initialFolderId

    LaunchedEffect(isDirty) {
        onDirtyChanged(isDirty)
    }

    val editorScrollState = rememberScrollState()
    val stats = remember(sourceField.text) { analyzeSourcePreview(sourceField.text) }
    val selectedFolderName = folders.find { it.id == selectedFolderId }?.name
        ?: stringResource(R.string.editor_folder_unfiled)
    val lineCount = remember(sourceField.text) {
        sourceField.text.count { it == '\n' } + 1
    }

    val monoStyle = MaterialTheme.typography.bodyMedium.copy(
        fontFamily = FolioTheme.typefaces.jetbrainsMono,
        fontSize = 14.sp,
        lineHeight = 22.sp,
        color = MaterialTheme.colorScheme.onSurface,
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("editor_screen_root"),
    ) {
        // Top action bar: Back, title input, Save pill button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier.testTag("editor_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.editor_back_desc),
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (title.isEmpty()) {
                    Text(
                        text = stringResource(R.string.editor_title_placeholder),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_title_input"),
                )
            }

            Button(
                onClick = { onSaveClick(title.trim().ifBlank { "Untitled Note" }, sourceField.text, selectedFolderId) },
                shape = PillShape,
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                modifier = Modifier
                    .wrapContentWidth()
                    .testTag("editor_save_button"),
            ) {
                Text(
                    text = stringResource(R.string.editor_save),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.wrapContentWidth(),
                )
            }
        }

        // Metadata bar: Folder picker pill + live section & equation counters
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.wrapContentWidth()) {
                Surface(
                    onClick = { folderMenuExpanded = true },
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .wrapContentWidth()
                        .testTag("editor_folder_picker"),
                ) {
                    Row(
                        modifier = Modifier
                            .wrapContentWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = selectedFolderName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier.wrapContentWidth(),
                        )
                    }
                }

                DropdownMenu(
                    expanded = folderMenuExpanded,
                    onDismissRequest = { folderMenuExpanded = false },
                    shape = RoundedCornerShape(18.dp),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.editor_folder_unfiled),
                                maxLines = 1,
                                softWrap = false,
                            )
                        },
                        onClick = {
                            selectedFolderId = null
                            folderMenuExpanded = false
                        },
                    )
                    folders.forEach { folder ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = folder.name,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            },
                            onClick = {
                                selectedFolderId = folder.id
                                folderMenuExpanded = false
                            },
                        )
                    }
                }
            }

            Text(
                text = "${stats.sectionCount} § · ${stats.equationCount} eq",
                style = TabularCounterStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.wrapContentWidth(),
            )
        }

        // Synchronized monospace editor canvas with line-number gutter
        Surface(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 1.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(editorScrollState)
                    .padding(vertical = 16.dp),
            ) {
                // Line number gutter sharing the exact scroll state and line height
                Column(
                    modifier = Modifier
                        .widthIn(min = 38.dp)
                        .padding(start = 10.dp, end = 10.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    for (line in 1..lineCount) {
                        Text(
                            text = line.toString(),
                            style = monoStyle.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                fontFeatureSettings = "tnum",
                            ),
                            textAlign = TextAlign.End,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 16.dp),
                ) {
                    if (sourceField.text.isEmpty()) {
                        Text(
                            text = stringResource(R.string.editor_source_placeholder),
                            style = monoStyle.copy(
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f),
                            ),
                        )
                    }
                    BasicTextField(
                        value = sourceField,
                        onValueChange = { sourceField = it },
                        textStyle = monoStyle,
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("editor_source_input"),
                    )
                }
            }
        }

        // SnippetBar docked directly above the IME
        SnippetBar(
            onInsertSnippet = { snippet ->
                val text = sourceField.text
                val start = sourceField.selection.start.coerceIn(0, text.length)
                val end = sourceField.selection.end.coerceIn(0, text.length)
                val updated = text.replaceRange(start, end, snippet.insertion)
                val newCursor = (start + snippet.insertion.length - snippet.cursorOffsetFromEnd)
                    .coerceIn(0, updated.length)
                sourceField = TextFieldValue(
                    text = updated,
                    selection = TextRange(newCursor),
                )
            },
        )

        // Collapsible bottom diagnostics bar (non-blocking warnings)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("editor_diagnostics_bar"),
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 2.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            haptics.tick()
                            diagnosticsExpanded = !diagnosticsExpanded
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val hasIssues = stats.diagnostics.isNotEmpty()
                        Icon(
                            imageVector = if (hasIssues) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircleOutline,
                            contentDescription = null,
                            tint = if (hasIssues) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (hasIssues) {
                                "${stringResource(R.string.editor_diagnostics_title)} (${stats.diagnostics.size})"
                            } else {
                                stringResource(R.string.editor_diagnostics_clean)
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }

                    Icon(
                        imageVector = if (diagnosticsExpanded) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                        contentDescription = stringResource(R.string.editor_diagnostics_toggle_desc),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                AnimatedVisibility(visible = diagnosticsExpanded && stats.diagnostics.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 140.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        stats.diagnostics.forEach { diag ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                tonalElevation = 1.dp,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "L${diag.lineNumber}",
                                        style = TabularCounterStyle,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = diag.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = diag.code,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = FolioTheme.typefaces.jetbrainsMono,
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class EditorSourceStats(
    val sectionCount: Int,
    val equationCount: Int,
    val diagnostics: List<ParseDiagnostic>,
)

private fun analyzeSourcePreview(source: String): EditorSourceStats {
    val sectionRegex = Regex("""\\(?:sub)*section\*?\{""")
    val displayMathRegex = Regex("""\$\$|\\\[|\\begin\{(?:equation|align|gather|multline)\*?\}""")
    val beginEnvRegex = Regex("""\\begin\{([a-zA-Z*]+)\}""")
    val endEnvRegex = Regex("""\\end\{([a-zA-Z*]+)\}""")

    val sections = sectionRegex.findAll(source).count()
    val equations = displayMathRegex.findAll(source).count()

    val stack = ArrayDeque<Pair<String, Int>>()
    val diagnostics = mutableListOf<ParseDiagnostic>()
    source.lines().forEachIndexed { idx, line ->
        val lineNo = idx + 1
        beginEnvRegex.findAll(line).forEach { match ->
            stack.addLast(match.groupValues[1] to lineNo)
        }
        endEnvRegex.findAll(line).forEach { match ->
            val env = match.groupValues[1]
            if (stack.isEmpty() || stack.last().first != env) {
                diagnostics += ParseDiagnostic(
                    lineNumber = lineNo,
                    severity = DiagnosticSeverity.WARNING,
                    code = "UNMATCHED_END",
                    message = "Unexpected \\end{$env}",
                    snippet = line.trim().take(120),
                )
            } else {
                stack.removeLast()
            }
        }
    }
    stack.forEach { (env, lineNo) ->
        diagnostics += ParseDiagnostic(
            lineNumber = lineNo,
            severity = DiagnosticSeverity.WARNING,
            code = "UNCLOSED_ENV",
            message = "Unclosed \\begin{$env}",
            snippet = "\\begin{$env}",
        )
    }

    return EditorSourceStats(
        sectionCount = sections,
        equationCount = equations,
        diagnostics = diagnostics,
    )
}
