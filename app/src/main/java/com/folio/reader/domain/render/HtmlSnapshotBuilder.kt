package com.folio.reader.domain.render

import com.folio.reader.domain.model.BlockSpacingMode
import com.folio.reader.domain.model.EnvironmentKind
import com.folio.reader.domain.model.MacroDefinition
import com.folio.reader.domain.model.ParsedBlock
import com.folio.reader.domain.model.ParsedBlockKind
import com.folio.reader.domain.model.ParsedDocument
import com.folio.reader.domain.model.ReadingTheme
import com.folio.reader.domain.model.TypefaceFamily
import com.folio.reader.domain.model.TypographyPreferences

/**
 * Pure HTML/CSS/JS builder generating strictly offline, responsive, single-column
 * reflowed markup with zero CDN URLs, pure-Kotlin offline math typesetting via
 * [LatexMathRenderer], macro table injection, WCAG-adapted CSS vars, and
 * standalone HTML export mode.
 */
object HtmlSnapshotBuilder {

    private const val STRICT_CSP =
        "default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; img-src file: data:; font-src data: file:;"

    private val REF_LINK_REGEX = Regex("""\[\[REF:([^|\]]+)\|([^\]]+)\]\]""")
    private val INLINE_MATH_REGEX = Regex("""(?<!\\)\$([^$\n]+?)(?<!\\)\$|\\\((.+?)\\\)""")
    private val INLINE_FORMAT_REGEX = Regex(
        """\\(textbf|textit|emph|texttt|underline|textrm|text|mbox)\{([^{}]*(?:\{[^{}]*\}[^{}]*)*)\}""",
    )
    private val STANDALONE_SYMBOL_REGEX = Regex("""\\([a-zA-Z]+)(?![a-zA-Z])""")

    fun buildReaderHtml(
        document: ParsedDocument,
        theme: ReadingTheme,
        preferences: TypographyPreferences,
        colorMap: Map<String, String> = emptyMap(),
        standaloneExport: Boolean = false,
    ): String {
        val blockGapPx = when (preferences.blockSpacing) {
            BlockSpacingMode.COMPACT -> 12
            BlockSpacingMode.BALANCED -> 20
            BlockSpacingMode.RELAXED -> 28
        }
        val fontFamilyCss = when (preferences.typeface) {
            TypefaceFamily.NOTO_SANS -> "'Noto Sans', system-ui, sans-serif"
            TypefaceFamily.NOTO_SERIF -> "'Noto Serif', Georgia, serif"
            TypefaceFamily.JETBRAINS_MONO -> "'JetBrains Mono', monospace"
        }
        val formulaClass = if (preferences.formulaOnlyMode) "formula-only" else ""
        val customColorVars = colorMap.entries.joinToString("\n") { (name, hex) ->
            "              --folio-doc-${sanitizeCssIdent(name)}: $hex;"
        }
        val macroEntries = document.macros.joinToString(",\n") { macro ->
            "\"\\\\${escapeJs(macro.name)}\": \"${escapeJs(macro.replacement)}\""
        }

        val bodyMarkup = buildString {
            document.title?.takeIf { it.isNotBlank() }?.let { title ->
                append("""<header class="doc-header"><h1>${escapeHtml(title)}</h1>""")
                val metaParts = listOfNotNull(document.author, document.date).filter { it.isNotBlank() }
                if (metaParts.isNotEmpty()) {
                    append("""<p class="doc-meta">${escapeHtml(metaParts.joinToString(" · "))}</p>""")
                }
                append("</header>\n")
            }

            document.blocks.forEach { block ->
                append(renderBlock(block, document.macros))
                append('\n')
            }

            if (document.diagnostics.isNotEmpty() && !standaloneExport) {
                append("""<section class="diag-strip">""")
                document.diagnostics.take(8).forEach { diag ->
                    append(
                        """<button type="button" class="diag-pill" onclick="event.stopPropagation(); if(window.FolioBridge) window.FolioBridge.onDiagnosticTapped(${diag.lineNumber}, '${escapeJs(diag.code)}');">""" +
                            """L${diag.lineNumber} · ${escapeHtml(diag.code)}</button>""",
                    )
                }
                append("</section>\n")
            }
        }

        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="utf-8">
              <meta name="viewport" content="width=device-width, initial-scale=1.0">
              <meta http-equiv="Content-Security-Policy" content="$STRICT_CSP">
              <title>${escapeHtml(document.title ?: "Folio Document")}</title>
              <style>
                :root {
                  --folio-bg: ${theme.backgroundHex};
                  --folio-fg: ${theme.foregroundHex};
                  --folio-accent: ${theme.accentHex};
                  --folio-font-size: ${preferences.fontSizeSp}px;
                  --folio-line-height: ${preferences.lineSpacing};
                  --folio-block-gap: ${blockGapPx}px;
                  --folio-font-family: $fontFamilyCss;
                  --folio-margin-x: ${preferences.horizontalMarginDp}px;
$customColorVars
                }
                * { box-sizing: border-box; }
                body {
                  margin: 0;
                  padding: ${if (standaloneExport) "40px" else "96px"} var(--folio-margin-x) 72px;
                  background: var(--folio-bg);
                  color: var(--folio-fg);
                  font-family: var(--folio-font-family);
                  font-size: var(--folio-font-size);
                  line-height: var(--folio-line-height);
                  transition: background-color 180ms ease, color 180ms ease;
                  max-width: 760px;
                  margin-left: auto;
                  margin-right: auto;
                }
                body.formula-only [data-formula-relevant="false"] { display: none; }
                .doc-header { margin-bottom: calc(var(--folio-block-gap) * 1.4); }
                .doc-header h1 { margin: 0 0 8px 0; font-size: 1.75em; line-height: 1.2; letter-spacing: -0.02em; }
                .doc-meta { margin: 0; opacity: 0.68; font-size: 0.9em; }
                h2, h3, h4 { margin: calc(var(--folio-block-gap) * 1.2) 0 10px 0; line-height: 1.28; letter-spacing: -0.015em; }
                p { margin: 0 0 var(--folio-block-gap) 0; }
                .banner {
                  margin: var(--folio-block-gap) 0;
                  padding: 16px 20px;
                  border-radius: 18px;
                  background: rgba(128, 128, 128, 0.08);
                  background: color-mix(in srgb, var(--folio-accent) 12%, transparent);
                  border: 1px solid rgba(128, 128, 128, 0.22);
                  border: 1px solid color-mix(in srgb, var(--folio-accent) 28%, transparent);
                }
                .math-block {
                  margin: var(--folio-block-gap) 0;
                  padding: 18px 20px;
                  border-radius: 18px;
                  border: 1px solid rgba(128, 128, 128, 0.18);
                  border: 1px solid color-mix(in srgb, var(--folio-accent) 22%, transparent);
                  background: rgba(128, 128, 128, 0.05);
                  background: color-mix(in srgb, var(--folio-accent) 6%, transparent);
                  overflow-x: auto;
                  -webkit-overflow-scrolling: touch;
                  text-align: center;
                }
                .math-block-row {
                  display: flex;
                  align-items: center;
                  justify-content: space-between;
                  gap: 14px;
                  min-width: 100%;
                }
                .math-block-scroll {
                  flex: 1 1 auto;
                  text-align: center;
                  overflow-x: auto;
                  -webkit-overflow-scrolling: touch;
                }
                .math-tag {
                  flex: 0 0 auto;
                  font-family: Georgia, 'Noto Serif', serif;
                  font-size: 0.9em;
                  opacity: 0.72;
                  padding-left: 8px;
                }

                /* ---- Offline Typeset Math Layout ---- */
                .math-display, .math-inline {
                  font-family: 'Noto Serif', 'Cambria Math', 'STIX Two Math', Georgia, serif;
                  font-style: normal;
                  color: inherit;
                  line-height: 1.25;
                  white-space: nowrap;
                }
                .math-display {
                  display: inline-flex;
                  align-items: center;
                  font-size: 1.1em;
                  padding: 2px 4px;
                  vertical-align: middle;
                }
                .math-inline {
                  display: inline-flex;
                  align-items: baseline;
                  font-size: 1.03em;
                  vertical-align: baseline;
                  white-space: normal;
                }
                .math-var { font-style: italic; padding-right: 0.04em; }
                .math-num { font-style: normal; font-variant-numeric: lining-nums; }
                .math-rm, .math-text { font-style: normal; }
                .math-func { margin-right: 0.14em; }
                .math-bf { font-weight: 700; font-style: normal; }
                .math-bm { font-weight: 700; font-style: italic; }
                .math-sf { font-family: 'Noto Sans', system-ui, sans-serif; font-style: normal; }
                .math-tt { font-family: 'JetBrains Mono', monospace; font-size: 0.9em; font-style: normal; }
                .math-cal { font-style: normal; padding-right: 0.06em; }
                .math-bb { font-style: normal; }
                .math-op {
                  font-style: normal;
                  margin: 0 0.2em;
                }
                .math-sym { font-style: normal; }
                .math-punct { margin-right: 0.18em; }
                .math-sp-thin { display: inline-block; width: 0.18em; }
                .math-sp-med { display: inline-block; width: 0.3em; }
                .math-sp-thick { display: inline-block; width: 0.42em; }
                .math-sp-quad { display: inline-block; width: 1em; }
                .math-sp-qquad { display: inline-block; width: 2em; }

                /* Stacked fractions */
                .math-frac {
                  display: inline-flex;
                  flex-direction: column;
                  align-items: center;
                  vertical-align: middle;
                  margin: 0 0.16em;
                  line-height: 1.1;
                  font-size: 0.92em;
                }
                .math-frac-inline {
                  font-size: 0.8em;
                  margin: 0 0.12em;
                }
                .math-num-cell {
                  display: inline-flex;
                  align-items: center;
                  justify-content: center;
                  padding: 0 0.22em 0.14em;
                  border-bottom: 1.2px solid currentColor;
                  min-width: 100%;
                }
                .math-den-cell {
                  display: inline-flex;
                  align-items: center;
                  justify-content: center;
                  padding: 0.14em 0.22em 0;
                  min-width: 100%;
                }

                /* Binomials */
                .math-binom {
                  display: inline-flex;
                  flex-direction: column;
                  align-items: center;
                  vertical-align: middle;
                  line-height: 1.1;
                  font-size: 0.88em;
                  padding: 0 0.12em;
                }

                /* Square & nth roots */
                .math-sqrt {
                  display: inline-flex;
                  align-items: stretch;
                  vertical-align: middle;
                  margin: 0 0.08em;
                }
                .math-root-idx {
                  font-size: 0.62em;
                  align-self: flex-start;
                  margin-right: -0.25em;
                  margin-top: -0.15em;
                }
                .math-sqrt-sign {
                  display: inline-flex;
                  align-items: center;
                  font-size: 1.15em;
                  line-height: 1;
                  padding-right: 0.02em;
                  transform: scaleY(1.06);
                }
                .math-sqrt-body {
                  display: inline-flex;
                  align-items: center;
                  border-top: 1.2px solid currentColor;
                  padding: 0.08em 0.2em 0 0.14em;
                  line-height: 1.18;
                }

                /* Big operators & stacked limits */
                .math-bigop {
                  font-style: normal;
                  line-height: 1;
                  vertical-align: middle;
                }
                .math-bigop-display { font-size: 1.7em; margin: 0 0.06em; }
                .math-bigop-inline { font-size: 1.22em; margin: 0 0.06em; }
                .math-limit-word { font-style: normal; margin: 0 0.14em; }
                .math-lim-stack {
                  display: inline-flex;
                  flex-direction: column;
                  align-items: center;
                  vertical-align: middle;
                  margin: 0 0.16em;
                  line-height: 1;
                }
                .math-lim-sup, .math-lim-sub {
                  font-size: 0.66em;
                  line-height: 1.05;
                  padding: 0.08em 0;
                }
                .math-lim-op {
                  display: inline-flex;
                  align-items: center;
                  line-height: 1;
                }

                /* Scripts (sub / sup) */
                .math-atom-scripts {
                  display: inline-flex;
                  align-items: center;
                  vertical-align: middle;
                }
                .math-subsup {
                  display: inline-flex;
                  flex-direction: column;
                  justify-content: space-between;
                  font-size: 0.68em;
                  line-height: 1.05;
                  margin-left: 0.06em;
                  text-align: left;
                  align-self: stretch;
                  padding: 0.02em 0;
                }
                .math-sup, .math-sub { display: block; white-space: nowrap; }
                .math-sup-only, .math-sub-only {
                  font-size: 0.7em;
                  line-height: 0;
                  margin-left: 0.03em;
                }
                .math-sup-only { vertical-align: 0.42em; }
                .math-sub-only { vertical-align: -0.24em; }

                /* Accents (dot, ddot, hat, bar, vec, tilde) */
                .math-accent {
                  display: inline-flex;
                  flex-direction: column;
                  align-items: center;
                  vertical-align: baseline;
                  line-height: 1;
                  position: relative;
                }
                .math-accent-mark {
                  font-size: 0.85em;
                  line-height: 0.35;
                  height: 0.32em;
                  overflow: visible;
                  text-align: center;
                }
                .math-accent-vec {
                  font-size: 0.62em;
                  line-height: 0.4;
                  height: 0.38em;
                  margin-bottom: 0.05em;
                }
                .math-accent-base { display: inline-block; line-height: 1.1; }
                .math-overline {
                  display: inline-block;
                  border-top: 1.2px solid currentColor;
                  padding-top: 0.06em;
                  line-height: 1.12;
                }
                .math-underline {
                  display: inline-block;
                  border-bottom: 1.2px solid currentColor;
                  padding-bottom: 0.04em;
                  line-height: 1.12;
                }
                .math-cancel {
                  display: inline-block;
                  text-decoration: line-through;
                  opacity: 0.78;
                }

                /* Scaled delimiters (\left ... \right), matrices, cases, aligned equations */
                .math-delim-group {
                  display: inline-flex;
                  align-items: stretch;
                  vertical-align: middle;
                  margin: 0 0.06em;
                }
                .math-delim-inline { font-style: normal; }
                .math-delim {
                  display: inline-flex;
                  align-items: center;
                  font-size: 1.22em;
                  font-weight: 300;
                  line-height: 1;
                  transform: scaleY(1.32);
                  padding: 0 0.08em;
                  transform-origin: center;
                }
                .math-cases-brace {
                  font-size: 1.6em;
                  transform: scaleY(1.55);
                  padding-right: 0.14em;
                }
                .math-delim-inner {
                  display: inline-flex;
                  align-items: center;
                  padding: 0.04em 0.04em;
                }
                .math-align-table, .math-matrix, .math-cases {
                  border-collapse: collapse;
                  width: auto !important;
                  min-width: 0 !important;
                  margin: 0 auto;
                }
                .math-align-table td, .math-matrix td, .math-cases td {
                  border: none !important;
                  padding: 4px 6px;
                  vertical-align: middle;
                  white-space: nowrap;
                }
                .math-align-r { text-align: right; }
                .math-align-l { text-align: left; }
                .math-center-cell { text-align: center; }
                .math-matrix td { text-align: center; padding: 3px 10px; }
                .math-matrix-small td { padding: 1px 5px; font-size: 0.85em; }
                .math-cases-val { text-align: left; padding-right: 16px !important; }
                .math-cases-cond { text-align: left; font-size: 0.92em; opacity: 0.92; }

                .env-card {
                  margin: var(--folio-block-gap) 0;
                  padding: 16px 18px;
                  border-left: 3px solid var(--folio-accent);
                  border-radius: 0 16px 16px 0;
                  background: rgba(128, 128, 128, 0.05);
                  background: color-mix(in srgb, var(--folio-accent) 6%, transparent);
                }
                .env-badge {
                  display: inline-block;
                  font-size: 0.78em;
                  font-weight: 700;
                  letter-spacing: 0.04em;
                  text-transform: uppercase;
                  color: var(--folio-accent);
                  margin-bottom: 6px;
                }
                .code-block {
                  margin: var(--folio-block-gap) 0;
                  padding: 14px 16px;
                  border-radius: 16px;
                  overflow-x: auto;
                  background: rgba(128, 128, 128, 0.08);
                  background: color-mix(in srgb, var(--folio-fg) 6%, transparent);
                  font-family: 'JetBrains Mono', monospace;
                  font-size: 0.84em;
                  line-height: 1.5;
                }
                .table-scroll {
                  margin: var(--folio-block-gap) 0;
                  overflow-x: auto;
                  border-radius: 16px;
                  border: 1px solid rgba(128, 128, 128, 0.18);
                  border: 1px solid color-mix(in srgb, var(--folio-fg) 15%, transparent);
                  padding: 10px 12px;
                }
                .table-scroll table { border-collapse: collapse; width: 100%; min-width: 280px; }
                .table-scroll th, .table-scroll td {
                  padding: 8px 12px;
                  text-align: left;
                  border-bottom: 1px solid rgba(128, 128, 128, 0.12);
                  border-bottom: 1px solid color-mix(in srgb, var(--folio-fg) 10%, transparent);
                }
                .table-scroll th { font-weight: 600; color: var(--folio-accent); }
                .ref-pill {
                  color: var(--folio-accent);
                  font-weight: 600;
                  text-decoration: none;
                  padding: 1px 7px;
                  border-radius: 999px;
                  background: rgba(128, 128, 128, 0.12);
                  background: color-mix(in srgb, var(--folio-accent) 12%, transparent);
                }
                .diag-strip { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 28px; }
                .diag-pill {
                  border: 1px solid rgba(128, 128, 128, 0.3);
                  border: 1px solid color-mix(in srgb, var(--folio-accent) 35%, transparent);
                  background: rgba(128, 128, 128, 0.1);
                  background: color-mix(in srgb, var(--folio-accent) 10%, transparent);
                  color: var(--folio-fg);
                  border-radius: 999px;
                  padding: 6px 12px;
                  font-size: 0.78em;
                  font-family: 'JetBrains Mono', monospace;
                }
              </style>
            </head>
            <body class="$formulaClass" onclick="if (window.FolioBridge) window.FolioBridge.onCanvasTap();">
              $bodyMarkup
              <script>
                window.FOLIO_MACROS = {
                  $macroEntries
                };
                window.addEventListener('scroll', function() {
                  if (!window.FolioBridge) return;
                  var maxPx = Math.max(0, document.documentElement.scrollHeight - window.innerHeight);
                  var headings = document.querySelectorAll('[data-outline-id]');
                  var activeId = headings.length > 0 ? headings[0].getAttribute('data-outline-id') : '';
                  for (var i = 0; i < headings.length; i++) {
                    if (headings[i].getBoundingClientRect().top <= 140) {
                      activeId = headings[i].getAttribute('data-outline-id');
                    }
                  }
                  window.FolioBridge.onScrollChanged(Math.round(window.scrollY), Math.round(maxPx), activeId);
                }, { passive: true });
              </script>
            </body>
            </html>
        """.trimIndent()
    }

    private fun renderBlock(block: ParsedBlock, macros: List<MacroDefinition>): String {
        val relevant = if (block.isFormulaRelevant) "true" else "false"
        val excerptArg = escapeHtml(escapeJs(block.content.take(240)))
        val longPress = """oncontextmenu="event.preventDefault(); if(window.FolioBridge) window.FolioBridge.onBlockLongPressed('${escapeHtml(escapeJs(block.id))}', '$excerptArg');""""

        return when (block.kind) {
            ParsedBlockKind.BANNER ->
                """<div id="${block.id}" class="banner" data-formula-relevant="$relevant" $longPress>${formatInlineAndRefs(block.content, macros)}</div>"""

            ParsedBlockKind.HEADING ->
                """<h2 id="${block.id}" data-outline-id="${block.id}" data-formula-relevant="true" $longPress>${formatInlineAndRefs(block.content, macros)}</h2>"""

            ParsedBlockKind.PARAGRAPH ->
                """<p id="${block.id}" data-formula-relevant="$relevant" $longPress>${formatInlineAndRefs(block.content, macros)}</p>"""

            ParsedBlockKind.DISPLAY_MATH -> {
                val rendered = LatexMathRenderer.renderDisplayMath(block.content, macros)
                val inner = if (rendered.tagText != null) {
                    """<div class="math-block-row"><div class="math-block-scroll">${rendered.html}</div><span class="math-tag">(${escapeHtml(rendered.tagText)})</span></div>"""
                } else {
                    """<div class="math-block-scroll">${rendered.html}</div>"""
                }
                """<div id="${block.id}" class="math-block" data-formula-relevant="true" $longPress>$inner</div>"""
            }

            ParsedBlockKind.ENVIRONMENT -> {
                val badge = (block.environmentKind ?: EnvironmentKind.CALLOUT).name.lowercase()
                    .replaceFirstChar { it.uppercase() }
                """<div id="${block.id}" class="env-card" data-formula-relevant="$relevant" $longPress><span class="env-badge">$badge</span><div>${formatInlineAndRefs(block.content, macros)}</div></div>"""
            }

            ParsedBlockKind.CODE_BLOCK ->
                """<pre id="${block.id}" class="code-block" data-formula-relevant="false" $longPress><code>${escapeHtml(block.content)}</code></pre>"""

            ParsedBlockKind.LIST -> {
                val items = block.content.split("\\item").map { it.trim() }.filter { it.isNotEmpty() }
                val liMarkup = items.joinToString("") { "<li>${formatInlineAndRefs(it, macros)}</li>" }
                """<ul id="${block.id}" data-formula-relevant="$relevant" $longPress>$liMarkup</ul>"""
            }

            ParsedBlockKind.TABLE -> renderTable(block, longPress, macros)

            ParsedBlockKind.DIAGNOSTIC ->
                """<div id="${block.id}" class="banner" data-formula-relevant="false">${escapeHtml(block.content)}</div>"""
        }
    }

    private fun renderTable(
        block: ParsedBlock,
        longPress: String,
        macros: List<MacroDefinition>,
    ): String {
        val rows = block.content
            .replace("[HEADER_START]", "")
            .replace("[HEADER_END]", "")
            .replace("[TABLE_END]", "")
            .replace("\\hline", "")
            .split("\\\\")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val tableRows = rows.mapIndexed { rowIdx, row ->
            val tag = if (rowIdx == 0) "th" else "td"
            val cells = row.split('&').joinToString("") { cell ->
                "<$tag>${formatInlineAndRefs(cell.trim(), macros)}</$tag>"
            }
            "<tr>$cells</tr>"
        }.joinToString("")

        return """<div id="${block.id}" class="table-scroll" data-formula-relevant="true" $longPress><table>$tableRows</table></div>"""
    }

    private fun formatInlineAndRefs(raw: String, macros: List<MacroDefinition>): String {
        val tokens = linkedMapOf<String, String>()
        var seq = 0
        fun stash(html: String): String {
            seq++
            val key = "@@FOLIO_TOK_${seq}@@"
            tokens[key] = html
            return key
        }

        // 1. Protect cross-reference pills before escaping or math rendering
        var work = REF_LINK_REGEX.replace(raw) { match ->
            val anchor = escapeJs(match.groupValues[1])
            val display = escapeHtml(match.groupValues[2])
            stash(
                """<a class="ref-pill" href="folio://jump#$anchor" onclick="event.stopPropagation(); if(window.FolioBridge) window.FolioBridge.onAnchorJump('$anchor', ''); var t=document.getElementById('$anchor'); if(t) t.scrollIntoView({behavior:'smooth'}); return false;">$display</a>""",
            )
        }

        // 2. Render inline math segments ($...$ and \(...\)) with pure-Kotlin typesetter
        work = INLINE_MATH_REGEX.replace(work) { match ->
            val rendered = LatexMathRenderer.renderInlineMath(match.value, macros)
            stash(rendered)
        }

        // 3. Render common inline LaTeX text formatting commands
        var formatPass = 0
        while (INLINE_FORMAT_REGEX.containsMatchIn(work) && formatPass < 3) {
            formatPass++
            work = INLINE_FORMAT_REGEX.replace(work) { match ->
                val cmd = match.groupValues[1]
                val inner = formatInlineAndRefs(match.groupValues[2], macros)
                val html = when (cmd) {
                    "textbf" -> "<strong>$inner</strong>"
                    "textit", "emph" -> "<em>$inner</em>"
                    "texttt" -> "<code>$inner</code>"
                    "underline" -> """<span class="math-underline">$inner</span>"""
                    else -> inner
                }
                stash(html)
            }
        }

        // 4. Replace standalone known LaTeX symbols in prose/tables (e.g. \theta)
        work = STANDALONE_SYMBOL_REGEX.replace(work) { match ->
            val sym = LatexMathRenderer.lookupSymbol(match.groupValues[1])
            if (sym != null) {
                stash("""<span class="math-inline">${escapeHtml(sym)}</span>""")
            } else {
                match.value
            }
        }

        // 5. Escape remaining plain prose safely and normalize LaTeX text escapes
        var safe = escapeHtml(work)
            .replace("\\&amp;", "&amp;")
            .replace("\\%", "%")
            .replace("\\$", "$")
            .replace("\\#", "#")
            .replace("\\_", "_")
            .replace("\\,", " ")
            .replace("\\;", " ")
            .replace("\\quad", " &emsp; ")
            .replace("~", "&nbsp;")
            .replace("``", "&ldquo;")
            .replace("''", "&rdquo;")
            .replace("---", "&mdash;")
            .replace("--", "&ndash;")

        // 6. Restore stashed HTML tokens (reverse order handles nested formatting cleanly)
        tokens.entries.reversed().forEach { (key, html) ->
            safe = safe.replace(key, html)
        }
        return safe
    }

    private fun sanitizeCssIdent(name: String): String =
        name.lowercase().replace(Regex("[^a-z0-9_-]"), "-")

    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun escapeJs(text: String): String = text
        .replace("\\", "\\\\")
        .replace("'", "\\'")
        .replace("\"", "\\\"")
        .replace("\n", " ")
        .replace("\r", "")
}
