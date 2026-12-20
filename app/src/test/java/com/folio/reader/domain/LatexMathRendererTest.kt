package com.folio.reader.domain

import com.folio.reader.data.storage.StarterDocumentSeeder
import com.folio.reader.domain.model.MacroDefinition
import com.folio.reader.domain.model.ReadingTheme
import com.folio.reader.domain.model.ReadingThemeId
import com.folio.reader.domain.model.TypographyPreferences
import com.folio.reader.domain.parser.LatexReflowParser
import com.folio.reader.domain.render.HtmlSnapshotBuilder
import com.folio.reader.domain.render.LatexMathRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LatexMathRendererTest {

    private val paperTheme = ReadingTheme(
        id = ReadingThemeId.PAPER_DAYLIGHT,
        displayName = "Paper Daylight",
        backgroundHex = "#FAF9F6",
        foregroundHex = "#1C1E21",
        accentHex = "#2B5B84",
        isDark = false,
        minContrast = 4.5f,
    )

    @Test
    fun rendersEulerLagrangeWithMacrosFractionsAccentsAndDelimiters() {
        val macros = listOf(MacroDefinition(name = "lag", argCount = 0, replacement = "\\mathcal{L}"))
        val latex = """
            \begin{align*}
              \frac{d}{dt}\left(\frac{\partial \lag}{\partial \dot{q}_i}\right) - \frac{\partial \lag}{\partial q_i} = 0
            \end{align*}
        """.trimIndent()

        val rendered = LatexMathRenderer.renderDisplayMath(latex, macros)

        assertTrue("Expected stacked fractions", rendered.html.contains("math-frac"))
        assertTrue("Expected tall delimiters", rendered.html.contains("math-delim-group"))
        assertTrue("Expected expanded calligraphic L", rendered.html.contains("ℒ"))
        assertTrue("Expected partial derivative glyph", rendered.html.contains("∂"))
        assertTrue("Expected dot accent", rendered.html.contains("math-accent"))
        assertTrue("Expected proper minus sign", rendered.html.contains("−"))
        assertFalse("Should not leak raw \\frac", rendered.html.contains("\\frac"))
        assertFalse("Should not leak raw \\lag", rendered.html.contains("\\lag"))
        assertFalse("Should not leak raw \\begin{align*}", rendered.html.contains("\\begin"))
    }

    @Test
    fun stripsLabelAndExtractsEquationTagWithIntegralLimits() {
        val macros = listOf(MacroDefinition(name = "lag", argCount = 0, replacement = "\\mathcal{L}"))
        val latex = """\begin{equation*} S[q] = \int_{t_1}^{t_2} \lag(q, \dot{q}, t)\,dt \label{eq:action} \tag{1.4} \end{equation*}"""

        val rendered = LatexMathRenderer.renderDisplayMath(latex, macros)

        assertEquals("1.4", rendered.tagText)
        assertTrue("Expected integral glyph", rendered.html.contains("∫"))
        assertTrue("Expected calligraphic L", rendered.html.contains("ℒ"))
        assertFalse("Should strip \\label", rendered.html.contains("eq:action"))
        assertFalse("Should strip \\tag from body", rendered.html.contains("\\tag"))
    }

    @Test
    fun rendersSummationRootsGreekSymbolsAndBlackboardBold() {
        val latex = """\sum_{n=1}^{\infty} \frac{\sqrt[3]{n}}{n^2} \leq \alpha \implies x \in \mathbb{R}"""
        val rendered = LatexMathRenderer.renderDisplayMath(latex)

        assertTrue("Expected stacked limit layout", rendered.html.contains("math-lim-stack"))
        assertTrue("Expected summation glyph", rendered.html.contains("∑"))
        assertTrue("Expected infinity glyph", rendered.html.contains("∞"))
        assertTrue("Expected nth root index", rendered.html.contains("math-root-idx"))
        assertTrue("Expected radical sign", rendered.html.contains("√"))
        assertTrue("Expected <= glyph", rendered.html.contains("≤"))
        assertTrue("Expected alpha glyph", rendered.html.contains("α"))
        assertTrue("Expected implies glyph", rendered.html.contains("⟹"))
        assertTrue("Expected element-of glyph", rendered.html.contains("∈"))
        assertTrue("Expected blackboard R", rendered.html.contains("ℝ"))
    }

    @Test
    fun rendersMatrixCasesAndParameterizedMacros() {
        val macros = listOf(MacroDefinition(name = "vecb", argCount = 1, replacement = "\\mathbf{#1}"))
        val matrixHtml = LatexMathRenderer.renderDisplayMath("""\begin{pmatrix} a & b \\ c & d \end{pmatrix}""").html
        assertTrue(matrixHtml.contains("math-matrix"))
        assertTrue(matrixHtml.contains("math-delim"))

        val casesHtml = LatexMathRenderer.renderDisplayMath("""f(x) = \begin{cases} 1 & x \geq 0 \\ 0 & x < 0 \end{cases}""").html
        assertTrue(casesHtml.contains("math-cases"))
        assertTrue(casesHtml.contains("≥"))

        val macroHtml = LatexMathRenderer.renderInlineMath("""\vecb{F} = m \vecb{a}""", macros)
        assertTrue(macroHtml.contains("math-bf"))
        assertFalse(macroHtml.contains("\\vecb"))
    }

    @Test
    fun escapesHtmlInsideMathToPreventScriptInjection() {
        val html = LatexMathRenderer.renderInlineMath("""<script>alert("x")</script> + x""")
        assertFalse(html.contains("<script>"))
        assertTrue(html.contains("&lt;"))
        assertTrue(html.contains("&gt;"))
    }

    @Test
    fun htmlSnapshotRendersStarterDocumentEquationsAndSymbolsOffline() {
        val parsed = LatexReflowParser.parseLatexToReflow(
            rawSource = StarterDocumentSeeder.STARTER_DYNAMICS_TEX,
            theme = paperTheme,
        )
        val html = HtmlSnapshotBuilder.buildReaderHtml(
            document = parsed.document,
            theme = paperTheme,
            preferences = TypographyPreferences(),
            colorMap = parsed.colorMap,
        )

        val visibleText = html
            .replace(Regex("<style[\\s\\S]*?</style>"), "")
            .replace(Regex("<script[\\s\\S]*?</script>"), "")
            .replace(Regex("<[^>]+>"), " ")

        assertTrue("Expected rendered display math", html.contains("class=\"math-display\""))
        assertTrue("Expected rendered inline math", html.contains("class=\"math-inline\""))
        assertTrue("Expected rendered stacked fractions", html.contains("class=\"math-frac\""))
        assertTrue("Expected integral symbol", visibleText.contains("∫"))
        assertTrue("Expected expanded Lagrangian symbol", visibleText.contains("ℒ"))
        assertTrue("Expected table theta rendered", visibleText.contains("θ"))
        assertFalse("Should not leak raw \\frac in visible viewer text", visibleText.contains("\\frac"))
        assertFalse("Should not leak raw \\partial in visible viewer text", visibleText.contains("\\partial"))
        assertFalse("Should not leak raw \\label in visible viewer text", visibleText.contains("\\label"))
        assertFalse("Should not leak literal inline \$q_i\$", visibleText.contains("\$q_i\$"))
        assertFalse("Must not contain external http URLs", html.contains("http://") || html.contains("https://"))
    }
}
