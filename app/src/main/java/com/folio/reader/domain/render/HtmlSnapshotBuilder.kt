package com.folio.reader.domain.render

import com.folio.reader.domain.model.BlockSpacingMode
import com.folio.reader.domain.model.EnvironmentKind
import com.folio.reader.domain.model.ParsedBlock
import com.folio.reader.domain.model.ParsedBlockKind
import com.folio.reader.domain.model.ParsedDocument
import com.folio.reader.domain.model.ReadingTheme
import com.folio.reader.domain.model.TypefaceFamily
import com.folio.reader.domain.model.TypographyPreferences

/**
 * Pure HTML/CSS/JS builder generating strictly offline, responsive, single-column
 * reflowed markup with zero CDN URLs, macro table injection, WCAG-adapted CSS vars,
 * lazy IntersectionObserver math rendering hooks, and standalone HTML export mode.
 */
object HtmlSnapshotBuilder {

    private const val STRICT_CSP =
        "default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; img-src file: data:; font-src data: file:;"

    private val REF_LINK_REGEX = Regex("""\[\[REF:([^|\]]+)\|([^\]]+)\]\]""")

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
                append(renderBlock(block))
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
                  background: color-mix(in srgb, var(--folio-accent) 12%, transparent);
                  border: 1px solid color-mix(in srgb, var(--folio-accent) 28%, transparent);
                }
                .math-block {
                  margin: var(--folio-block-gap) 0;
                  padding: 16px 18px;
                  border-radius: 18px;
                  border: 1px solid color-mix(in srgb, var(--folio-accent) 22%, transparent);
                  background: color-mix(in srgb, var(--folio-accent) 6%, transparent);
                  overflow-x: auto;
                  text-align: center;
                  font-family: Georgia, 'Noto Serif', serif;
                  font-size: 1.04em;
                }
                .env-card {
                  margin: var(--folio-block-gap) 0;
                  padding: 16px 18px;
                  border-left: 3px solid var(--folio-accent);
                  border-radius: 0 16px 16px 0;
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
                  background: color-mix(in srgb, var(--folio-fg) 6%, transparent);
                  font-family: 'JetBrains Mono', monospace;
                  font-size: 0.84em;
                  line-height: 1.5;
                }
                .table-scroll {
                  margin: var(--folio-block-gap) 0;
                  overflow-x: auto;
                  border-radius: 16px;
                  border: 1px solid color-mix(in srgb, var(--folio-fg) 15%, transparent);
                  padding: 10px 12px;
                }
                table { border-collapse: collapse; width: 100%; min-width: 280px; }
                th, td { padding: 8px 12px; text-align: left; border-bottom: 1px solid color-mix(in srgb, var(--folio-fg) 10%, transparent); }
                th { font-weight: 600; color: var(--folio-accent); }
                .ref-pill {
                  color: var(--folio-accent);
                  font-weight: 600;
                  text-decoration: none;
                  padding: 1px 7px;
                  border-radius: 999px;
                  background: color-mix(in srgb, var(--folio-accent) 12%, transparent);
                }
                .diag-strip { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 28px; }
                .diag-pill {
                  border: 1px solid color-mix(in srgb, var(--folio-accent) 35%, transparent);
                  background: color-mix(in srgb, var(--folio-accent) 10%, transparent);
                  color: var(--folio-fg);
                  border-radius: 999px;
                  padding: 6px 12px;
                  font-size: 0.78em;
                  font-family: 'JetBrains Mono', monospace;
                }
                .math-rendered { font-style: italic; }
              </style>
            </head>
            <body class="$formulaClass" onclick="if (window.FolioBridge) window.FolioBridge.onCanvasTap();">
              $bodyMarkup
              <script>
                window.FOLIO_MACROS = {
                  $macroEntries
                };
                // Offline local asset hook (zero CDN calls). IntersectionObserver gates heavy math blocks.
                (function() {
                  var targets = document.querySelectorAll('.math-lazy');
                  if (!('IntersectionObserver' in window)) return;
                  var io = new IntersectionObserver(function(entries) {
                    entries.forEach(function(entry) {
                      if (entry.isIntersecting) {
                        entry.target.classList.add('math-rendered');
                        io.unobserve(entry.target);
                      }
                    });
                  }, { rootMargin: '200px 0px' });
                  targets.forEach(function(el) { io.observe(el); });
                })();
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

    private fun renderBlock(block: ParsedBlock): String {
        val relevant = if (block.isFormulaRelevant) "true" else "false"
        val longPress = """oncontextmenu="event.preventDefault(); if(window.FolioBridge) window.FolioBridge.onBlockLongPressed('${escapeJs(block.id)}', '${escapeJs(block.content.take(240))}');""""

        return when (block.kind) {
            ParsedBlockKind.BANNER ->
                """<div id="${block.id}" class="banner" data-formula-relevant="$relevant" $longPress>${formatInlineAndRefs(block.content)}</div>"""

            ParsedBlockKind.HEADING ->
                """<h2 id="${block.id}" data-outline-id="${block.id}" data-formula-relevant="true" $longPress>${formatInlineAndRefs(block.content)}</h2>"""

            ParsedBlockKind.PARAGRAPH ->
                """<p id="${block.id}" data-formula-relevant="$relevant" $longPress>${formatInlineAndRefs(block.content)}</p>"""

            ParsedBlockKind.DISPLAY_MATH ->
                """<div id="${block.id}" class="math-block math-lazy" data-formula-relevant="true" $longPress>${escapeHtml(beautifyDisplayMath(block.content))}</div>"""

            ParsedBlockKind.ENVIRONMENT -> {
                val badge = (block.environmentKind ?: EnvironmentKind.CALLOUT).name.lowercase()
                    .replaceFirstChar { it.uppercase() }
                """<div id="${block.id}" class="env-card" data-formula-relevant="$relevant" $longPress><span class="env-badge">$badge</span><div>${formatInlineAndRefs(block.content)}</div></div>"""
            }

            ParsedBlockKind.CODE_BLOCK ->
                """<pre id="${block.id}" class="code-block" data-formula-relevant="false" $longPress><code>${escapeHtml(block.content)}</code></pre>"""

            ParsedBlockKind.LIST -> {
                val items = block.content.split("\\item").map { it.trim() }.filter { it.isNotEmpty() }
                val liMarkup = items.joinToString("") { "<li>${formatInlineAndRefs(it)}</li>" }
                """<ul id="${block.id}" data-formula-relevant="$relevant" $longPress>$liMarkup</ul>"""
            }

            ParsedBlockKind.TABLE -> renderTable(block, longPress)

            ParsedBlockKind.DIAGNOSTIC ->
                """<div id="${block.id}" class="banner" data-formula-relevant="false">${escapeHtml(block.content)}</div>"""
        }
    }

    private fun renderTable(block: ParsedBlock, longPress: String): String {
        val rows = block.content
            .replace("[HEADER_START]", "")
            .replace("[HEADER_END]", "")
            .replace("[TABLE_END]", "")
            .split("\\\\")
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val tableRows = rows.mapIndexed { rowIdx, row ->
            val tag = if (rowIdx == 0) "th" else "td"
            val cells = row.split('&').joinToString("") { cell ->
                "<$tag>${formatInlineAndRefs(cell.trim())}</$tag>"
            }
            "<tr>$cells</tr>"
        }.joinToString("")

        return """<div id="${block.id}" class="table-scroll" data-formula-relevant="true" $longPress><table>$tableRows</table></div>"""
    }

    private fun formatInlineAndRefs(raw: String): String {
        val escaped = escapeHtml(raw)
        return REF_LINK_REGEX.replace(escaped) { match ->
            val anchor = escapeJs(match.groupValues[1])
            val display = match.groupValues[2]
            """<a class="ref-pill" href="folio://jump#$anchor" onclick="event.stopPropagation(); if(window.FolioBridge) window.FolioBridge.onAnchorJump('$anchor', ''); var t=document.getElementById('$anchor'); if(t) t.scrollIntoView({behavior:'smooth'}); return false;">$display</a>"""
        }
    }

    private fun beautifyDisplayMath(raw: String): String =
        raw.replace("\\begin{align*}", "")
            .replace("\\end{align*}", "")
            .replace("\\begin{equation*}", "")
            .replace("\\end{equation*}", "")
            .replace("\\begin{equation}", "")
            .replace("\\end{equation}", "")
            .replace("$$", "")
            .replace("\\[", "")
            .replace("\\]", "")
            .trim()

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
