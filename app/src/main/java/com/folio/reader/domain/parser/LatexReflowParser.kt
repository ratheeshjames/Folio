package com.folio.reader.domain.parser

import com.folio.reader.domain.color.WcagColorAdapter
import com.folio.reader.domain.model.ColorDeclaration
import com.folio.reader.domain.model.ColorModel
import com.folio.reader.domain.model.DiagnosticSeverity
import com.folio.reader.domain.model.EnvironmentKind
import com.folio.reader.domain.model.MacroDefinition
import com.folio.reader.domain.model.OutlineItem
import com.folio.reader.domain.model.ParseDiagnostic
import com.folio.reader.domain.model.ParsedBlock
import com.folio.reader.domain.model.ParsedBlockKind
import com.folio.reader.domain.model.ParsedDocument
import com.folio.reader.domain.model.ReadingTheme

/**
 * Pure domain result of reflowing raw LaTeX into structured blocks, outlines,
 * adapted WCAG color maps, macro tables, cross-reference anchors, and diagnostics.
 */
data class ReflowParseResult(
    val document: ParsedDocument,
    val suggestedTitle: String,
    val sectionCount: Int,
    val equationCount: Int,
    val colorMap: Map<String, String>,
    val labelToAnchor: Map<String, String>,
    val diagnostics: List<ParseDiagnostic>,
)

/**
 * Pure, deterministic LaTeX reflow parser with zero Android or I/O imports.
 */
object LatexReflowParser {

    const val CODE_MISSING_INPUT = "MISSING_INPUT"
    const val CODE_CIRCULAR_INPUT = "CIRCULAR_INPUT"
    const val MAX_INPUT_DEPTH = 5

    private val INPUT_REGEX = Regex("""\\(?:input|include)\{([^}]+)\}""")
    private val TITLE_REGEX = Regex("""\\title\{([^{}]*(?:\{[^{}]*\}[^{}]*)*)\}""")
    private val AUTHOR_REGEX = Regex("""\\author\{([^{}]*)\}""")
    private val DATE_REGEX = Regex("""\\date\{([^{}]*)\}""")
    private val DEFINE_COLOR_REGEX = Regex("""\\definecolor\{([^}]+)\}\{([^}]+)\}\{([^}]+)\}""")
    private val NEWCOMMAND_REGEX = Regex("""\\(?:re)?newcommand\*?\{\\([a-zA-Z]+)\}(?:\[(\d)\])?\{((?:[^{}]|\{[^{}]*\})*)\}""")
    private val MATH_OPERATOR_REGEX = Regex("""\\DeclareMathOperator\*?\{\\([a-zA-Z]+)\}\{([^}]+)\}""")
    private val DEF_REGEX = Regex("""\\def\\([a-zA-Z]+)\{((?:[^{}]|\{[^{}]*\})*)\}""")
    private val LABEL_REGEX = Regex("""\\label\{([^}]+)\}""")
    private val HEADING_REGEX = Regex("""\\(section|subsection|subsubsection)\*?\{([^{}]*(?:\{[^{}]*\}[^{}]*)*)\}""")
    private val COLORBOX_BANNER_REGEX = Regex(
        """\\colorbox\{([^}]+)\}\{\\parbox(?:\[[^\]]*\])?\{[^}]*\}\{((?:[^{}]|\{[^{}]*\})*)\}\}""",
    )
    private val BEGIN_ENV_REGEX = Regex("""\\begin\{([a-zA-Z*]+)\}(?:\[[^\]]*\])?(?:\{[^}]*\})?""")
    private val DISPLAY_MATH_REGEX = Regex(
        """\$\$([\s\S]*?)\$\$|\\\[([\s\S]*?)\\\]|\\begin\{(equation\*?|align\*?|gather\*?|multline\*?)\}([\s\S]*?)\\end\{\3\}""",
    )
    private val INLINE_MATH_REGEX = Regex("""(?<!\\)\$([^$\n]+?)(?<!\\)\$|\\\((.+?)\\\)""")
    private val REF_REGEX = Regex("""\\(eqref|ref|cite)\{([^}]+)\}""")

    private val PRINT_CONSTRAINT_LINES = listOf(
        Regex("""^\s*\\documentclass(?:\[[^\]]*\])?\{[^}]*\}\s*$"""),
        Regex("""^\s*\\usepackage(?:\[[^\]]*\])?\{[^}]*\}\s*$"""),
        Regex("""^\s*\\geometry\{[^}]*\}\s*$"""),
        Regex("""^\s*\\begin\{multicols\*?\}(?:\{[^}]*\})?\s*$"""),
        Regex("""^\s*\\end\{multicols\*?\}\s*$"""),
        Regex("""^\s*\\linespread\{[^}]*\}\s*$"""),
        Regex("""^\s*\\setlength\{[^}]*\}\{[^}]*\}\s*$"""),
        Regex("""^\s*\\titleformat.*$"""),
        Regex("""^\s*\\titlespacing.*$"""),
        Regex("""^\s*\\pagestyle\{[^}]*\}\s*$"""),
        Regex("""^\s*\\maketitle\s*$"""),
        Regex("""^\s*\\begin\{document\}\s*$"""),
        Regex("""^\s*\\end\{document\}\s*$"""),
    )

    private val INLINE_STRIP_REGEX = Regex(
        """\\(?:scriptsize|footnotesize|tiny|pagestyle\{[^}]*\}|setlength\{[^}]*\}\{[^}]*\}|linespread\{[^}]*\}|geometry\{[^}]*\}|begin\{multicols\*?\}(?:\{[^}]*\})?|end\{multicols\*?\})""",
    )

    private val ENV_MAP = mapOf(
        "theorem" to EnvironmentKind.THEOREM,
        "lemma" to EnvironmentKind.LEMMA,
        "proof" to EnvironmentKind.PROOF,
        "definition" to EnvironmentKind.DEFINITION,
        "example" to EnvironmentKind.EXAMPLE,
        "remark" to EnvironmentKind.REMARK,
        "tcolorbox" to EnvironmentKind.CALLOUT,
    )

    private val CODE_ENVS = setOf("verbatim", "lstlisting", "minted", "algorithmic")
    private val TABLE_ENVS = setOf("tabular", "tabularx", "longtable")

    fun parseLatexToReflow(
        rawSource: String,
        theme: ReadingTheme,
        resolver: (String) -> String? = { null },
    ): ReflowParseResult {
        val normalized = normalizeLineEndings(rawSource)
        val diagnostics = mutableListOf<ParseDiagnostic>()
        diagnostics += LatexLinter.lintLatexSource(normalized)

        // 1. Expand \input and \include recursively up to MAX_INPUT_DEPTH
        val expanded = expandInputs(
            source = normalized,
            resolver = resolver,
            activeStack = emptySet(),
            depth = 0,
            diagnostics = diagnostics,
        )

        // 2. Extract colors & adapt for active WCAG reading theme
        val colorDeclarations = mutableListOf<ColorDeclaration>()
        val colorMap = linkedMapOf<String, String>()
        DEFINE_COLOR_REGEX.findAll(expanded).forEach { match ->
            val name = match.groupValues[1].trim()
            val modelRaw = match.groupValues[2].trim()
            val spec = match.groupValues[3].trim()
            val model = ColorModel.entries.find { it.name == modelRaw }
            if (model != null) {
                WcagColorAdapter.parseColorDeclaration(name, model, spec)?.let { decl ->
                    colorDeclarations += decl
                    colorMap[decl.name] = WcagColorAdapter.adaptColorForTheme(
                        fg = decl.resolvedRgb,
                        bgHex = theme.backgroundHex,
                        minRatio = theme.minContrast.toDouble(),
                    )
                }
            }
        }

        // 3. Extract custom macros
        val macros = mutableListOf<MacroDefinition>()
        NEWCOMMAND_REGEX.findAll(expanded).forEach { match ->
            val name = match.groupValues[1]
            val argCount = match.groupValues[2].toIntOrNull() ?: 0
            val body = match.groupValues[3]
            macros += MacroDefinition(name = name, argCount = argCount.coerceIn(0, 9), replacement = body)
        }
        MATH_OPERATOR_REGEX.findAll(expanded).forEach { match ->
            val name = match.groupValues[1]
            val body = match.groupValues[2]
            macros += MacroDefinition(name = name, argCount = 0, replacement = "\\operatorname{$body}")
        }
        DEF_REGEX.findAll(expanded).forEach { match ->
            val name = match.groupValues[1]
            val body = match.groupValues[2]
            macros += MacroDefinition(name = name, argCount = 0, replacement = body)
        }

        // 4. Extract preamble metadata before stripping print constraints
        val docTitle = TITLE_REGEX.find(expanded)?.groupValues?.get(1)?.trim()
        val docAuthor = AUTHOR_REGEX.find(expanded)?.groupValues?.get(1)?.trim()
        val docDate = DATE_REGEX.find(expanded)?.groupValues?.get(1)?.trim()

        // 5. Strip declarations & desktop print constraints
        val withoutDeclarations = expanded
            .let { DEFINE_COLOR_REGEX.replace(it, "") }
            .let { NEWCOMMAND_REGEX.replace(it, "") }
            .let { MATH_OPERATOR_REGEX.replace(it, "") }
            .let { DEF_REGEX.replace(it, "") }
            .let { TITLE_REGEX.replace(it, "") }
            .let { AUTHOR_REGEX.replace(it, "") }
            .let { DATE_REGEX.replace(it, "") }

        val cleanedLines = withoutDeclarations.split('\n')
            .filterNot { line -> PRINT_CONSTRAINT_LINES.any { it.matches(line) } }
            .map { line -> INLINE_STRIP_REGEX.replace(line, "") }
        val cleanedSource = cleanedLines.joinToString("\n")

        // 6. Protect math segments with deterministic placeholders before block parsing
        val mathPlaceholders = linkedMapOf<String, String>()
        var displayMathCounter = 0
        var inlineMathCounter = 0

        val sourceWithDisplayProtected = DISPLAY_MATH_REGEX.replace(cleanedSource) { match ->
            displayMathCounter++
            val token = "@@FOLIO_DISPLAY_MATH_${displayMathCounter}@@"
            mathPlaceholders[token] = match.value.trim()
            "\n\n$token\n\n"
        }

        val sourceWithAllMathProtected = INLINE_MATH_REGEX.replace(sourceWithDisplayProtected) { match ->
            inlineMathCounter++
            val token = "@@FOLIO_INLINE_MATH_${inlineMathCounter}@@"
            mathPlaceholders[token] = match.value
            token
        }

        // 7. Parse semantic blocks deterministically
        val blocks = mutableListOf<ParsedBlock>()
        val outline = mutableListOf<OutlineItem>()
        val labelToAnchor = linkedMapOf<String, String>()

        val lines = sourceWithAllMathProtected.split('\n')
        var idx = 0
        var blockSeq = 0

        fun nextBlockId(prefix: String): String {
            blockSeq++
            return "${prefix}_$blockSeq"
        }

        val paragraphBuffer = mutableListOf<String>()
        var paragraphStartLine = 1

        fun flushParagraph() {
            val raw = paragraphBuffer.joinToString(" ").trim()
            paragraphBuffer.clear()
            if (raw.isEmpty()) return

            val blockId = nextBlockId("p")
            registerLabels(raw, blockId, labelToAnchor)

            // Check if standalone banner
            val bannerMatch = COLORBOX_BANNER_REGEX.find(raw)
            if (bannerMatch != null) {
                val bannerContent = restoreMath(bannerMatch.groupValues[2].trim(), mathPlaceholders)
                blocks += ParsedBlock(
                    id = blockId,
                    kind = ParsedBlockKind.BANNER,
                    content = bannerContent,
                    isFormulaRelevant = false,
                    lineNumber = paragraphStartLine,
                )
                return
            }

            // Check if standalone protected display math placeholder
            if (raw.startsWith("@@FOLIO_DISPLAY_MATH_") && raw.endsWith("@@") && raw.count { it == '@' } == 4) {
                val restored = mathPlaceholders[raw] ?: raw
                registerLabels(restored, blockId, labelToAnchor)
                blocks += ParsedBlock(
                    id = blockId,
                    kind = ParsedBlockKind.DISPLAY_MATH,
                    content = restored,
                    isFormulaRelevant = true,
                    label = LABEL_REGEX.find(restored)?.groupValues?.get(1),
                    lineNumber = paragraphStartLine,
                )
                return
            }

            val withoutLabels = LABEL_REGEX.replace(raw, "").trim()
            val restored = restoreMath(withoutLabels, mathPlaceholders)
            val resolved = resolveRefs(restored, labelToAnchor)
            blocks += ParsedBlock(
                id = blockId,
                kind = ParsedBlockKind.PARAGRAPH,
                content = resolved,
                isFormulaRelevant = false,
                lineNumber = paragraphStartLine,
            )
        }

        while (idx < lines.size) {
            val line = lines[idx]
            val trimmed = line.trim()
            val lineNumber = idx + 1

            if (trimmed.isEmpty() || trimmed.startsWith("%")) {
                flushParagraph()
                idx++
                continue
            }

            // Heading (\section, \subsection, \subsubsection)
            val headingMatch = HEADING_REGEX.find(trimmed)
            if (headingMatch != null && headingMatch.range.first == 0) {
                flushParagraph()
                val cmd = headingMatch.groupValues[1]
                val level = when (cmd) {
                    "section" -> 1
                    "subsection" -> 2
                    else -> 3
                }
                val rawTitle = restoreMath(headingMatch.groupValues[2].trim(), mathPlaceholders)
                val cleanTitle = LABEL_REGEX.replace(rawTitle, "").trim()
                val headingId = nextBlockId("sec")
                val label = LABEL_REGEX.find(trimmed)?.groupValues?.get(1)
                if (label != null) labelToAnchor[label] = headingId

                outline += OutlineItem(
                    id = headingId,
                    level = level,
                    title = cleanTitle,
                    rawLabel = label,
                    lineNumber = lineNumber,
                )
                blocks += ParsedBlock(
                    id = headingId,
                    kind = ParsedBlockKind.HEADING,
                    content = cleanTitle,
                    isFormulaRelevant = false,
                    label = label,
                    lineNumber = lineNumber,
                )
                idx++
                continue
            }

            // Display math placeholder line
            if (trimmed.startsWith("@@FOLIO_DISPLAY_MATH_") && trimmed.endsWith("@@")) {
                flushParagraph()
                val blockId = nextBlockId("eq")
                val restored = mathPlaceholders[trimmed] ?: trimmed
                val label = LABEL_REGEX.find(restored)?.groupValues?.get(1)
                if (label != null) labelToAnchor[label] = blockId
                blocks += ParsedBlock(
                    id = blockId,
                    kind = ParsedBlockKind.DISPLAY_MATH,
                    content = restored,
                    isFormulaRelevant = true,
                    label = label,
                    lineNumber = lineNumber,
                )
                idx++
                continue
            }

            // Environments (theorem, lemma, proof, code, table)
            val beginMatch = BEGIN_ENV_REGEX.find(trimmed)
            if (beginMatch != null && beginMatch.range.first == 0) {
                val envName = beginMatch.groupValues[1]
                val endMarker = "\\end{$envName}"
                val collected = mutableListOf<String>()
                var foundEnd = false
                var scan = idx

                while (scan < lines.size) {
                    collected += lines[scan]
                    if (lines[scan].contains(endMarker)) {
                        foundEnd = true
                        break
                    }
                    scan++
                }

                if (foundEnd) {
                    flushParagraph()
                    val fullEnv = collected.joinToString("\n")
                    val inner = fullEnv
                        .substringAfter(beginMatch.value)
                        .substringBeforeLast(endMarker)
                        .trim()
                    val blockId = nextBlockId("env")
                    val label = LABEL_REGEX.find(inner)?.groupValues?.get(1)
                    if (label != null) labelToAnchor[label] = blockId

                    when {
                        envName in CODE_ENVS -> {
                            blocks += ParsedBlock(
                                id = blockId,
                                kind = ParsedBlockKind.CODE_BLOCK,
                                content = restoreMath(inner, mathPlaceholders),
                                isFormulaRelevant = false,
                                environmentKind = EnvironmentKind.CODE,
                                label = label,
                                lineNumber = lineNumber,
                            )
                        }

                        envName in TABLE_ENVS -> {
                            val semanticTable = inner
                                .replace("\\toprule", "[HEADER_START]")
                                .replace("\\midrule", "[HEADER_END]")
                                .replace("\\bottomrule", "[TABLE_END]")
                            blocks += ParsedBlock(
                                id = blockId,
                                kind = ParsedBlockKind.TABLE,
                                content = restoreMath(semanticTable, mathPlaceholders),
                                isFormulaRelevant = true,
                                label = label,
                                lineNumber = lineNumber,
                            )
                        }

                        envName in ENV_MAP -> {
                            val envKind = ENV_MAP[envName]!!
                            val formulaRelevant = envKind == EnvironmentKind.DEFINITION ||
                                envKind == EnvironmentKind.THEOREM ||
                                envKind == EnvironmentKind.LEMMA
                            blocks += ParsedBlock(
                                id = blockId,
                                kind = ParsedBlockKind.ENVIRONMENT,
                                content = restoreMath(LABEL_REGEX.replace(inner, "").trim(), mathPlaceholders),
                                isFormulaRelevant = formulaRelevant,
                                environmentKind = envKind,
                                label = label,
                                lineNumber = lineNumber,
                            )
                        }

                        envName == "itemize" || envName == "enumerate" -> {
                            blocks += ParsedBlock(
                                id = blockId,
                                kind = ParsedBlockKind.LIST,
                                content = restoreMath(LABEL_REGEX.replace(inner, "").trim(), mathPlaceholders),
                                isFormulaRelevant = false,
                                label = label,
                                lineNumber = lineNumber,
                            )
                        }

                        else -> {
                            blocks += ParsedBlock(
                                id = blockId,
                                kind = ParsedBlockKind.PARAGRAPH,
                                content = restoreMath(LABEL_REGEX.replace(inner, "").trim(), mathPlaceholders),
                                isFormulaRelevant = false,
                                label = label,
                                lineNumber = lineNumber,
                            )
                        }
                    }
                    idx = scan + 1
                    continue
                }
            }

            if (paragraphBuffer.isEmpty()) {
                paragraphStartLine = lineNumber
            }
            paragraphBuffer += trimmed
            idx++
        }
        flushParagraph()

        // Second pass resolving refs now that all \label entries are registered
        val resolvedBlocks = blocks.map { block ->
            if (block.kind == ParsedBlockKind.CODE_BLOCK || block.kind == ParsedBlockKind.DISPLAY_MATH) {
                block
            } else {
                block.copy(content = resolveRefs(block.content, labelToAnchor))
            }
        }

        val suggestedTitle = docTitle?.takeIf { it.isNotBlank() }
            ?: outline.firstOrNull()?.title?.takeIf { it.isNotBlank() }
            ?: "Untitled Document"

        val parsedDoc = ParsedDocument(
            title = suggestedTitle,
            author = docAuthor,
            date = docDate,
            macros = macros,
            colors = colorDeclarations,
            outline = outline,
            blocks = resolvedBlocks,
            diagnostics = diagnostics,
            equationCount = displayMathCounter,
        )

        return ReflowParseResult(
            document = parsedDoc,
            suggestedTitle = suggestedTitle,
            sectionCount = outline.size,
            equationCount = displayMathCounter,
            colorMap = colorMap,
            labelToAnchor = labelToAnchor,
            diagnostics = diagnostics,
        )
    }

    private fun expandInputs(
        source: String,
        resolver: (String) -> String?,
        activeStack: Set<String>,
        depth: Int,
        diagnostics: MutableList<ParseDiagnostic>,
    ): String {
        val sb = StringBuilder()
        source.split('\n').forEachIndexed { lineIdx, line ->
            val lineNo = lineIdx + 1
            if (lineIdx > 0) sb.append('\n')
            val replaced = INPUT_REGEX.replace(line) { match ->
                val targetPath = match.groupValues[1].trim()
                if (targetPath in activeStack || depth >= MAX_INPUT_DEPTH) {
                    diagnostics += ParseDiagnostic(
                        lineNumber = lineNo,
                        severity = DiagnosticSeverity.ERROR,
                        code = CODE_CIRCULAR_INPUT,
                        message = "Circular or too-deep \\input detected for '$targetPath' (max depth $MAX_INPUT_DEPTH).",
                        snippet = line.trim().take(ParseDiagnostic.MAX_SNIPPET_LENGTH),
                    )
                    ""
                } else {
                    val resolved = resolver(targetPath)
                        ?: if (!targetPath.endsWith(".tex")) resolver("$targetPath.tex") else null
                    if (resolved == null) {
                        diagnostics += ParseDiagnostic(
                            lineNumber = lineNo,
                            severity = DiagnosticSeverity.WARNING,
                            code = CODE_MISSING_INPUT,
                            message = "Could not resolve included file '$targetPath'.",
                            snippet = line.trim().take(ParseDiagnostic.MAX_SNIPPET_LENGTH),
                        )
                        ""
                    } else {
                        expandInputs(
                            source = normalizeLineEndings(resolved),
                            resolver = resolver,
                            activeStack = activeStack + targetPath,
                            depth = depth + 1,
                            diagnostics = diagnostics,
                        )
                    }
                }
            }
            sb.append(replaced)
        }
        return sb.toString()
    }

    private fun registerLabels(
        raw: String,
        anchorId: String,
        labelToAnchor: MutableMap<String, String>,
    ) {
        LABEL_REGEX.findAll(raw).forEach { match ->
            val key = match.groupValues[1].trim()
            if (key.isNotEmpty() && key !in labelToAnchor) {
                labelToAnchor[key] = anchorId
            }
        }
    }

    private fun restoreMath(text: String, mathPlaceholders: Map<String, String>): String {
        var result = text
        mathPlaceholders.forEach { (token, original) ->
            if (result.contains(token)) {
                result = result.replace(token, original)
            }
        }
        return result
    }

    private fun resolveRefs(text: String, labelToAnchor: Map<String, String>): String =
        REF_REGEX.replace(text) { match ->
            val cmd = match.groupValues[1]
            val key = match.groupValues[2].trim()
            val anchor = labelToAnchor[key]
            val display = when (cmd) {
                "eqref" -> "($key)"
                "cite" -> "[$key]"
                else -> key
            }
            if (anchor != null) {
                "[[REF:$anchor|$display]]"
            } else {
                display
            }
        }

    private fun normalizeLineEndings(input: String): String =
        input.replace("\r\n", "\n").replace("\r", "\n")
}
