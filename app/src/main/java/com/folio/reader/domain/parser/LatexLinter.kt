package com.folio.reader.domain.parser

import com.folio.reader.domain.model.DiagnosticSeverity
import com.folio.reader.domain.model.ParseDiagnostic

/**
 * Single-pass O(n) non-throwing LaTeX syntax linter tracking unescaped brace depth,
 * inline '$' parity, and begin/end environment nesting with 1-indexed line numbers.
 */
object LatexLinter {

    const val CODE_UNMATCHED_BRACE = "UNMATCHED_BRACE"
    const val CODE_UNMATCHED_MATH_DELIMITER = "UNMATCHED_MATH_DELIMITER"
    const val CODE_UNMATCHED_ENVIRONMENT = "UNMATCHED_ENVIRONMENT"

    private const val MAX_SNIPPET = ParseDiagnostic.MAX_SNIPPET_LENGTH

    fun lintLatexSource(rawSource: String): List<ParseDiagnostic> {
        if (rawSource.isEmpty()) return emptyList()

        val normalized = rawSource.replace("\r\n", "\n").replace("\r", "\n")
        val lines = normalized.split('\n')
        val diagnostics = mutableListOf<ParseDiagnostic>()

        val braceStack = ArrayDeque<Pair<Int, String>>()
        val envStack = ArrayDeque<Triple<String, Int, String>>()
        var inlineMathOpenLine: Int? = null
        var inlineMathSnippet = ""
        var displayMathOpenLine: Int? = null
        var displayMathSnippet = ""

        for (lineIndex in lines.indices) {
            val lineNumber = lineIndex + 1
            val line = lines[lineIndex]
            val snippet = line.trim().take(MAX_SNIPPET)
            var i = 0
            var escaped = false

            while (i < line.length) {
                val ch = line[i]

                if (escaped) {
                    escaped = false
                    i++
                    continue
                }

                when (ch) {
                    '\\' -> {
                        // Parse \begin{env} and \end{env} commands cleanly
                        when {
                            line.startsWith("\\begin{", startIndex = i) -> {
                                val closeIdx = line.indexOf('}', startIndex = i + 7)
                                if (closeIdx > i + 7) {
                                    val envName = line.substring(i + 7, closeIdx).trim()
                                    if (envName.isNotEmpty()) {
                                        envStack.addLast(Triple(envName, lineNumber, snippet))
                                    }
                                    i = closeIdx + 1
                                    continue
                                }
                            }

                            line.startsWith("\\end{", startIndex = i) -> {
                                val closeIdx = line.indexOf('}', startIndex = i + 5)
                                if (closeIdx > i + 5) {
                                    val envName = line.substring(i + 5, closeIdx).trim()
                                    if (envStack.isEmpty()) {
                                        diagnostics += ParseDiagnostic(
                                            lineNumber = lineNumber,
                                            severity = DiagnosticSeverity.WARNING,
                                            code = CODE_UNMATCHED_ENVIRONMENT,
                                            message = "Unexpected \\end{$envName} with no matching \\begin{$envName}.",
                                            snippet = snippet,
                                        )
                                    } else {
                                        val top = envStack.last()
                                        if (top.first == envName) {
                                            envStack.removeLast()
                                        } else {
                                            diagnostics += ParseDiagnostic(
                                                lineNumber = lineNumber,
                                                severity = DiagnosticSeverity.ERROR,
                                                code = CODE_UNMATCHED_ENVIRONMENT,
                                                message = "Expected \\end{${top.first}} but found \\end{$envName}.",
                                                snippet = snippet,
                                            )
                                            envStack.removeLast()
                                        }
                                    }
                                    i = closeIdx + 1
                                    continue
                                }
                            }
                        }
                        escaped = true
                    }

                    '%' -> {
                        // Unescaped % starts a LaTeX comment for the remainder of the line
                        break
                    }

                    '{' -> braceStack.addLast(lineNumber to snippet)

                    '}' -> {
                        if (braceStack.isEmpty()) {
                            diagnostics += ParseDiagnostic(
                                lineNumber = lineNumber,
                                severity = DiagnosticSeverity.ERROR,
                                code = CODE_UNMATCHED_BRACE,
                                message = "Unexpected closing brace '}' with no matching '{'.",
                                snippet = snippet,
                            )
                        } else {
                            braceStack.removeLast()
                        }
                    }

                    '$' -> {
                        if (i + 1 < line.length && line[i + 1] == '$') {
                            if (displayMathOpenLine == null) {
                                displayMathOpenLine = lineNumber
                                displayMathSnippet = snippet
                            } else {
                                displayMathOpenLine = null
                                displayMathSnippet = ""
                            }
                            i += 2
                            continue
                        } else {
                            if (inlineMathOpenLine == null) {
                                inlineMathOpenLine = lineNumber
                                inlineMathSnippet = snippet
                            } else {
                                inlineMathOpenLine = null
                                inlineMathSnippet = ""
                            }
                        }
                    }
                }
                i++
            }
        }

        if (inlineMathOpenLine != null) {
            diagnostics += ParseDiagnostic(
                lineNumber = inlineMathOpenLine,
                severity = DiagnosticSeverity.ERROR,
                code = CODE_UNMATCHED_MATH_DELIMITER,
                message = "Unclosed inline math delimiter '$'.",
                snippet = inlineMathSnippet,
            )
        }

        if (displayMathOpenLine != null) {
            diagnostics += ParseDiagnostic(
                lineNumber = displayMathOpenLine,
                severity = DiagnosticSeverity.ERROR,
                code = CODE_UNMATCHED_MATH_DELIMITER,
                message = "Unclosed display math delimiter '$$'.",
                snippet = displayMathSnippet,
            )
        }

        while (braceStack.isNotEmpty()) {
            val (lineNo, snip) = braceStack.removeLast()
            diagnostics += ParseDiagnostic(
                lineNumber = lineNo,
                severity = DiagnosticSeverity.ERROR,
                code = CODE_UNMATCHED_BRACE,
                message = "Unclosed opening brace '{'.",
                snippet = snip,
            )
        }

        while (envStack.isNotEmpty()) {
            val (envName, lineNo, snip) = envStack.removeLast()
            diagnostics += ParseDiagnostic(
                lineNumber = lineNo,
                severity = DiagnosticSeverity.ERROR,
                code = CODE_UNMATCHED_ENVIRONMENT,
                message = "Unclosed environment \\begin{$envName}.",
                snippet = snip,
            )
        }

        return diagnostics.sortedWith(compareBy<ParseDiagnostic> { it.lineNumber }.thenBy { it.code })
    }
}
