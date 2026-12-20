package com.folio.reader.domain.render

import com.folio.reader.domain.model.MacroDefinition

/**
 * Pure Kotlin, strictly offline LaTeX-to-HTML/CSS math typesetter with zero Android,
 * network, or external font/JS dependencies.
 *
 * Converts inline and display LaTeX math expressions into semantic HTML structures
 * (stacked fractions, tall integral/sum/product operators with limits, nested sub/sup,
 * square/nth roots, accents, scaled delimiters, matrices, cases, aligned equations,
 * calligraphic/blackboard fonts, Greek letters, and custom document macros).
 *
 * Every literal character emitted is strictly HTML-escaped to prevent script injection.
 */
object LatexMathRenderer {

    private const val MAX_MACRO_EXPANSION_DEPTH = 6
    private const val MAX_PARSE_DEPTH = 32

    private val LABEL_REGEX = Regex("""\\label\{[^}]*\}""")
    private val TAG_REGEX = Regex("""\\tag\*?\{([^{}]*(?:\{[^{}]*\}[^{}]*)*)\}""")
    private val OUTER_ENV_REGEX = Regex(
        """^\s*\\begin\{(equation\*?|align\*?|alignat\*?|gather\*?|multline\*?|eqnarray\*?)\}(?:\{[^}]*\})?([\s\S]*?)\\end\{\1\}\s*$""",
    )
    private val ALIGN_ENV_NAMES = setOf(
        "align", "align*", "alignat", "alignat*", "eqnarray", "eqnarray*", "aligned", "split",
    )
    private val CENTERED_MULTIROW_ENVS = setOf(
        "gather", "gather*", "multline", "multline*", "gathered",
    )
    private val MATRIX_DELIMITERS = mapOf(
        "matrix" to ("" to ""),
        "smallmatrix" to ("" to ""),
        "pmatrix" to ("(" to ")"),
        "bmatrix" to ("[" to "]"),
        "Bmatrix" to ("{" to "}"),
        "vmatrix" to ("|" to "|"),
        "Vmatrix" to ("‖" to "‖"),
    )

    private val NAMED_OPERATORS = setOf(
        "sin", "cos", "tan", "cot", "sec", "csc",
        "arcsin", "arccos", "arctan",
        "sinh", "cosh", "tanh", "coth",
        "log", "ln", "lg", "exp",
        "det", "dim", "ker", "hom", "deg", "gcd", "lcm", "rank",
        "tr", "Tr", "Pr", "Re", "Im", "arg", "sup", "inf", "max", "min",
        "mod", "bmod",
    )

    private val LIMIT_OPERATORS = mapOf(
        "int" to ("∫" to true),
        "iint" to ("∬" to true),
        "iiint" to ("∭" to true),
        "iiiint" to ("⨌" to true),
        "oint" to ("∮" to true),
        "sum" to ("∑" to true),
        "prod" to ("∏" to true),
        "coprod" to ("∐" to true),
        "bigcup" to ("⋃" to true),
        "bigcap" to ("⋂" to true),
        "bigoplus" to ("⨁" to true),
        "bigotimes" to ("⨂" to true),
        "bigvee" to ("⋁" to true),
        "bigwedge" to ("⋀" to true),
        "lim" to ("lim" to false),
        "limsup" to ("lim sup" to false),
        "liminf" to ("lim inf" to false),
        "sup" to ("sup" to false),
        "inf" to ("inf" to false),
        "max" to ("max" to false),
        "min" to ("min" to false),
    )

    private val ACCENT_MAP = mapOf(
        "dot" to "˙",
        "ddot" to "¨",
        "dddot" to "⃛",
        "hat" to "ˆ",
        "widehat" to "ˆ",
        "bar" to "¯",
        "tilde" to "˜",
        "widetilde" to "˜",
        "vec" to "→",
        "overrightarrow" to "→",
        "overleftarrow" to "←",
        "breve" to "˘",
        "acute" to "´",
        "grave" to "`",
        "check" to "ˇ",
    )

    private val IGNORED_STYLE_COMMANDS = setOf(
        "displaystyle", "textstyle", "scriptstyle", "scriptscriptstyle",
        "big", "Big", "bigg", "Bigg",
        "bigl", "bigr", "Bigl", "Bigr", "biggl", "biggr", "Biggl", "Biggr",
        "bigm", "Bigm", "biggm", "Biggm",
        "nonumber", "notag", "allowbreak", "centering", "limits", "nolimits",
        "mathord", "mathbin", "mathrel", "mathopen", "mathclose", "mathpunct",
        "phantom", "hphantom", "vphantom", "relax", "xspace",
    )

    private val SPACING_COMMANDS = mapOf(
        "," to """<span class="math-sp-thin"></span>""",
        ":" to """<span class="math-sp-med"></span>""",
        ";" to """<span class="math-sp-thick"></span>""",
        "!" to "",
        " " to """<span class="math-sp-med"></span>""",
        "quad" to """<span class="math-sp-quad"></span>""",
        "qquad" to """<span class="math-sp-qquad"></span>""",
        "enspace" to """<span class="math-sp-med"></span>""",
        "thinspace" to """<span class="math-sp-thin"></span>""",
        "medspace" to """<span class="math-sp-med"></span>""",
        "thickspace" to """<span class="math-sp-thick"></span>""",
    )

    private val CALLIGRAPHIC_MAP = mapOf(
        'A' to "𝒜", 'B' to "ℬ", 'C' to "𝒞", 'D' to "𝒟", 'E' to "ℰ", 'F' to "ℱ",
        'G' to "𝒢", 'H' to "ℋ", 'I' to "ℐ", 'J' to "𝒥", 'K' to "𝒦", 'L' to "ℒ",
        'M' to "ℳ", 'N' to "𝒩", 'O' to "𝒪", 'P' to "𝒫", 'Q' to "𝒬", 'R' to "ℛ",
        'S' to "𝒮", 'T' to "𝒯", 'U' to "𝒰", 'V' to "𝒱", 'W' to "𝒲", 'X' to "𝒳",
        'Y' to "𝒴", 'Z' to "𝒵",
    )

    private val BLACKBOARD_MAP = mapOf(
        'A' to "𝔸", 'B' to "𝔹", 'C' to "ℂ", 'D' to "𝔻", 'E' to "𝔼", 'F' to "𝔽",
        'G' to "𝔾", 'H' to "ℍ", 'I' to "𝕀", 'J' to "𝕁", 'K' to "𝕂", 'L' to "𝕃",
        'M' to "𝕄", 'N' to "ℕ", 'O' to "𝕆", 'P' to "ℙ", 'Q' to "ℚ", 'R' to "ℝ",
        'S' to "𝕊", 'T' to "𝕋", 'U' to "𝕌", 'V' to "𝕍", 'W' to "𝕎", 'X' to "𝕏",
        'Y' to "𝕐", 'Z' to "ℤ", '1' to "𝟙",
    )

    private val SYMBOL_MAP = mapOf(
        // Lowercase Greek
        "alpha" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ",
        "epsilon" to "ϵ", "varepsilon" to "ε", "zeta" to "ζ", "eta" to "η",
        "theta" to "θ", "vartheta" to "ϑ", "iota" to "ι", "kappa" to "κ",
        "varkappa" to "ϰ", "lambda" to "λ", "mu" to "μ", "nu" to "ν",
        "xi" to "ξ", "omicron" to "ο", "pi" to "π", "varpi" to "ϖ",
        "rho" to "ρ", "varrho" to "ϱ", "sigma" to "σ", "varsigma" to "ς",
        "tau" to "τ", "upsilon" to "υ", "phi" to "ϕ", "varphi" to "φ",
        "chi" to "χ", "psi" to "ψ", "omega" to "ω",
        // Uppercase Greek
        "Gamma" to "Γ", "Delta" to "Δ", "Theta" to "Θ", "Lambda" to "Λ",
        "Xi" to "Ξ", "Pi" to "Π", "Sigma" to "Σ", "Upsilon" to "Υ",
        "Phi" to "Φ", "Psi" to "Ψ", "Omega" to "Ω",
        // Calculus & special symbols
        "partial" to "∂", "nabla" to "∇", "infty" to "∞", "infinity" to "∞",
        "ell" to "ℓ", "hbar" to "ℏ", "hslash" to "ℏ", "wp" to "℘",
        "aleph" to "ℵ", "beth" to "ℶ", "imath" to "ı", "jmath" to "ȷ",
        "forall" to "∀", "exists" to "∃", "nexists" to "∄",
        "emptyset" to "∅", "varnothing" to "∅", "angle" to "∠",
        "degree" to "°", "circ" to "∘", "dagger" to "†", "ddagger" to "‡",
        "prime" to "′", "square" to "□", "blacksquare" to "■", "qed" to "∎",
        "triangle" to "△", "perp" to "⊥", "parallel" to "∥",
        "top" to "⊤", "bot" to "⊥", "checkmark" to "✓",
        // Relations
        "le" to "≤", "leq" to "≤", "leqslant" to "≤",
        "ge" to "≥", "geq" to "≥", "geqslant" to "≥",
        "ne" to "≠", "neq" to "≠",
        "approx" to "≈", "simeq" to "≃", "sim" to "∼", "equiv" to "≡",
        "cong" to "≅", "propto" to "∝", "ll" to "≪", "gg" to "≫",
        "prec" to "≺", "succ" to "≻", "preceq" to "⪯", "succeq" to "⪰",
        "doteq" to "≐", "triangleq" to "≜", "coloneqq" to "≔", "eqcolon" to "≕",
        "mid" to "∣", "nmid" to "∤", "asymp" to "≍", "bowtie" to "⋈",
        "models" to "⊨", "vdash" to "⊢", "dashv" to "⊣",
        // Binary operators & dots
        "cdot" to "·", "cdotp" to "·", "centerdot" to "·",
        "cdots" to "⋯", "ldots" to "…", "dots" to "…", "dotsb" to "⋯", "dotsc" to "…",
        "vdots" to "⋮", "ddots" to "⋱",
        "times" to "×", "div" to "÷", "pm" to "±", "mp" to "∓",
        "bullet" to "∙", "star" to "⋆", "ast" to "∗", "wr" to "≀",
        "oplus" to "⊕", "ominus" to "⊖", "otimes" to "⊗", "oslash" to "⊘", "odot" to "⊙",
        "setminus" to "∖", "smallsetminus" to "∖", "amalg" to "⨿",
        // Sets & logic
        "cup" to "∪", "cap" to "∩", "uplus" to "⊎", "sqcap" to "⊓", "sqcup" to "⊔",
        "subset" to "⊂", "subseteq" to "⊆", "subsetneq" to "⊊",
        "supset" to "⊃", "supseteq" to "⊇", "supsetneq" to "⊋",
        "in" to "∈", "notin" to "∉", "ni" to "∋", "owns" to "∋",
        "land" to "∧", "wedge" to "∧", "lor" to "∨", "vee" to "∨",
        "neg" to "¬", "lnot" to "¬",
        // Arrows
        "to" to "→", "rightarrow" to "→", "longrightarrow" to "⟶",
        "leftarrow" to "←", "gets" to "←", "longleftarrow" to "⟵",
        "leftrightarrow" to "↔", "longleftrightarrow" to "⟷",
        "Rightarrow" to "⇒", "implies" to "⟹", "Longrightarrow" to "⟹",
        "Leftarrow" to "⇐", "impliedby" to "⟸", "Longleftarrow" to "⟸",
        "Leftrightarrow" to "⇔", "iff" to "⟺", "Longleftrightarrow" to "⟺",
        "mapsto" to "↦", "longmapsto" to "⟼",
        "uparrow" to "↑", "downarrow" to "↓", "updownarrow" to "↕",
        "Uparrow" to "⇑", "Downarrow" to "⇓",
        "nearrow" to "↗", "searrow" to "↘", "swarrow" to "↙", "nwarrow" to "↖",
        "rightleftharpoons" to "⇌", "rightharpoonup" to "⇀", "rightharpoondown" to "⇁",
        "hookrightarrow" to "↪", "hookleftarrow" to "↩", "leadsto" to "⇝",
        // Delimiters
        "langle" to "⟨", "rangle" to "⟩",
        "lfloor" to "⌊", "rfloor" to "⌋",
        "lceil" to "⌈", "rceil" to "⌉",
        "lbrace" to "{", "rbrace" to "}",
        "vert" to "|", "Vert" to "‖", "lVert" to "‖", "rVert" to "‖",
        "backslash" to "\\",
    )

    data class RenderedDisplayEquation(
        val html: String,
        val tagText: String? = null,
    )

    /**
     * Renders a display math block (stripping outer `$$`, `\[...\]`, `\begin{align*}`, etc.)
     * into semantic HTML/CSS math markup with optional equation tag.
     */
    fun renderDisplayMath(
        rawDisplayMath: String,
        macros: List<MacroDefinition> = emptyList(),
    ): RenderedDisplayEquation {
        var body = rawDisplayMath.trim()
        var outerEnv: String? = null

        val envMatch = OUTER_ENV_REGEX.matchEntire(body)
        if (envMatch != null) {
            outerEnv = envMatch.groupValues[1]
            body = envMatch.groupValues[2].trim()
        } else {
            when {
                body.startsWith("$$") && body.endsWith("$$") && body.length >= 4 ->
                    body = body.substring(2, body.length - 2).trim()

                body.startsWith("\\[") && body.endsWith("\\]") && body.length >= 4 ->
                    body = body.substring(2, body.length - 2).trim()
            }
        }

        val tagMatch = TAG_REGEX.find(body)
        val tagText = tagMatch?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
        if (tagMatch != null) {
            body = TAG_REGEX.replace(body, "")
        }
        body = LABEL_REGEX.replace(body, "").trim()

        val expanded = expandMacros(body, macros)
        val innerHtml = when {
            outerEnv in ALIGN_ENV_NAMES -> renderAlignedRows(expanded, displayMode = true, depth = 0)
            outerEnv in CENTERED_MULTIROW_ENVS -> renderCenteredRows(expanded, displayMode = true, depth = 0)
            hasTopLevelRowBreak(expanded) -> renderAlignedRows(expanded, displayMode = true, depth = 0)
            else -> parseExpression(ParserState(expanded), displayMode = true, depth = 0, stopAt = null)
        }

        val wrapped = """<span class="math-display">$innerHtml</span>"""
        return RenderedDisplayEquation(html = wrapped, tagText = tagText)
    }

    /**
     * Renders an inline math expression (with or without outer `$...$` or `\(...\)` delimiters).
     */
    fun renderInlineMath(
        rawInlineMath: String,
        macros: List<MacroDefinition> = emptyList(),
    ): String {
        var body = rawInlineMath.trim()
        when {
            body.startsWith("\\(") && body.endsWith("\\)") && body.length >= 4 ->
                body = body.substring(2, body.length - 2).trim()

            body.startsWith("$") && body.endsWith("$") && body.length >= 2 ->
                body = body.substring(1, body.length - 1).trim()
        }
        body = LABEL_REGEX.replace(body, "")
        val expanded = expandMacros(body, macros)
        val rendered = parseExpression(ParserState(expanded), displayMode = false, depth = 0, stopAt = null)
        return """<span class="math-inline">$rendered</span>"""
    }

    /**
     * Replaces a standalone known LaTeX symbol command (e.g. `\theta` in a table cell)
     * with its Unicode glyph if present, otherwise returns null.
     */
    fun lookupSymbol(commandName: String): String? = SYMBOL_MAP[commandName]

    /**
     * Expands document `\newcommand`, `\DeclareMathOperator`, and `\def` macros safely
     * with bounded recursion depth.
     */
    fun expandMacros(source: String, macros: List<MacroDefinition>): String {
        if (macros.isEmpty() || !source.contains('\\')) return source
        var current = source
        repeat(MAX_MACRO_EXPANSION_DEPTH) {
            var changed = false
            for (macro in macros) {
                val cmdToken = "\\${macro.name}"
                if (!current.contains(cmdToken)) continue
                val next = replaceSingleMacro(current, macro)
                if (next != current) {
                    current = next
                    changed = true
                }
            }
            if (!changed) return current
        }
        return current
    }

    private fun replaceSingleMacro(input: String, macro: MacroDefinition): String {
        val name = macro.name
        if (name.isEmpty()) return input
        val sb = StringBuilder(input.length)
        var i = 0
        while (i < input.length) {
            if (input[i] == '\\' && input.startsWith(name, startIndex = i + 1)) {
                val afterIdx = i + 1 + name.length
                val boundaryOk = afterIdx >= input.length || !input[afterIdx].isLetter()
                if (boundaryOk) {
                    if (macro.argCount <= 0) {
                        sb.append(macro.replacement)
                        i = afterIdx
                        continue
                    }
                    var cursor = afterIdx
                    val args = mutableListOf<String>()
                    var ok = true
                    for (argIndex in 0 until macro.argCount) {
                        while (cursor < input.length && input[cursor].isWhitespace()) cursor++
                        val extracted = readRawArgument(input, cursor)
                        if (extracted == null) {
                            ok = false
                            break
                        }
                        args += extracted.first
                        cursor = extracted.second
                    }
                    if (ok) {
                        var body = macro.replacement
                        args.forEachIndexed { idx, value ->
                            body = body.replace("#${idx + 1}", value)
                        }
                        sb.append(body)
                        i = cursor
                        continue
                    }
                }
            }
            sb.append(input[i])
            i++
        }
        return sb.toString()
    }

    private fun readRawArgument(text: String, start: Int): Pair<String, Int>? {
        if (start >= text.length) return null
        return if (text[start] == '{') {
            var depth = 0
            var i = start
            while (i < text.length) {
                val ch = text[i]
                if (ch == '\\' && i + 1 < text.length) {
                    i += 2
                    continue
                }
                if (ch == '{') depth++
                else if (ch == '}') {
                    depth--
                    if (depth == 0) {
                        return text.substring(start + 1, i) to (i + 1)
                    }
                }
                i++
            }
            null
        } else if (text[start] == '\\') {
            var i = start + 1
            while (i < text.length && text[i].isLetter()) i++
            if (i == start + 1 && i < text.length) i++
            text.substring(start, i) to i
        } else {
            text[start].toString() to (start + 1)
        }
    }

    private class ParserState(val src: String, var pos: Int = 0) {
        fun hasNext(): Boolean = pos < src.length
        fun peek(): Char = src[pos]
        fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }
        fun startsWith(prefix: String): Boolean = src.startsWith(prefix, pos)
    }

    private fun parseExpression(
        state: ParserState,
        displayMode: Boolean,
        depth: Int,
        stopAt: String?,
    ): String {
        if (depth > MAX_PARSE_DEPTH) return escapeHtml(state.src.substring(state.pos))
        val out = StringBuilder()

        while (state.hasNext()) {
            state.skipWhitespace()
            if (!state.hasNext()) break

            if (stopAt != null && state.startsWith(stopAt)) {
                break
            }

            val ch = state.peek()
            if (ch == '}') break

            if (ch == '\\' && state.startsWith("\\right") && !isLetterAt(state.src, state.pos + 6)) {
                if (stopAt == "\\right") break
            }

            if (ch == '^' || ch == '_') {
                // Standalone script without preceding base atom
                val (sub, sup) = readScripts(state, depth + 1)
                out.append(wrapScripts("", sub, sup, isLimitOp = false, displayMode = displayMode))
                continue
            }

            val atom = parseAtom(state, displayMode, depth)
            val (sub, sup) = readScripts(state, depth + 1)

            // Handle prime notation right after atom (e.g. f'(x) or q'')
            var primes = 0
            while (state.hasNext() && state.peek() == '\'') {
                primes++
                state.pos++
            }
            val (subAfterPrime, supAfterPrime) = if (primes > 0 && sub == null && sup == null) {
                readScripts(state, depth + 1)
            } else {
                sub to sup
            }

            val combinedSup = if (primes > 0) {
                val primeGlyph = "′".repeat(primes.coerceAtMost(4))
                if (supAfterPrime != null) "$primeGlyph$supAfterPrime" else primeGlyph
            } else {
                supAfterPrime
            }

            if (subAfterPrime != null || combinedSup != null) {
                out.append(
                    wrapScripts(
                        baseHtml = atom.html,
                        subHtml = subAfterPrime,
                        supHtml = combinedSup,
                        isLimitOp = atom.isLimitOperator,
                        displayMode = displayMode && atom.stackLimitsInDisplay,
                    ),
                )
            } else {
                out.append(atom.html)
            }
        }
        return out.toString()
    }

    private data class ParsedAtom(
        val html: String,
        val isLimitOperator: Boolean = false,
        val stackLimitsInDisplay: Boolean = false,
    )

    private fun parseAtom(state: ParserState, displayMode: Boolean, depth: Int): ParsedAtom {
        state.skipWhitespace()
        if (!state.hasNext()) return ParsedAtom("")
        val ch = state.peek()

        return when {
            ch == '{' -> {
                val group = readBalancedGroup(state)
                val inner = parseExpression(ParserState(group), displayMode, depth + 1, stopAt = null)
                ParsedAtom(inner)
            }

            ch == '\\' -> parseCommand(state, displayMode, depth)

            ch == '-' -> {
                state.pos++
                ParsedAtom("""<span class="math-op">−</span>""")
            }

            ch == '+' || ch == '=' -> {
                state.pos++
                ParsedAtom("""<span class="math-op">${escapeHtml(ch.toString())}</span>""")
            }

            ch == '<' || ch == '>' -> {
                state.pos++
                ParsedAtom("""<span class="math-op">${escapeHtml(ch.toString())}</span>""")
            }

            ch == ',' || ch == ';' || ch == ':' -> {
                state.pos++
                ParsedAtom("""<span class="math-punct">${escapeHtml(ch.toString())}</span>""")
            }

            ch.isDigit() -> {
                val start = state.pos
                while (state.hasNext() && (state.peek().isDigit() || state.peek() == '.')) {
                    state.pos++
                }
                ParsedAtom("""<span class="math-num">${escapeHtml(state.src.substring(start, state.pos))}</span>""")
            }

            ch.isLetter() -> {
                state.pos++
                ParsedAtom("""<i class="math-var">${escapeHtml(ch.toString())}</i>""")
            }

            ch == '(' || ch == ')' || ch == '[' || ch == ']' || ch == '|' || ch == '/' -> {
                state.pos++
                ParsedAtom("""<span class="math-delim-inline">${escapeHtml(ch.toString())}</span>""")
            }

            else -> {
                state.pos++
                ParsedAtom(escapeHtml(ch.toString()))
            }
        }
    }

    private fun parseCommand(state: ParserState, displayMode: Boolean, depth: Int): ParsedAtom {
        state.pos++ // skip '\'
        if (!state.hasNext()) return ParsedAtom("")

        val first = state.peek()
        if (!first.isLetter()) {
            state.pos++
            val sym = first.toString()
            return when {
                sym in SPACING_COMMANDS -> ParsedAtom(SPACING_COMMANDS[sym]!!)
                sym == "\\" -> ParsedAtom("""<br class="math-br">""")
                sym == "{" || sym == "}" || sym == "%" || sym == "$" || sym == "&" || sym == "_" || sym == "#" ->
                    ParsedAtom("""<span class="math-delim-inline">${escapeHtml(sym)}</span>""")
                else -> ParsedAtom(escapeHtml(sym))
            }
        }

        val cmdStart = state.pos
        while (state.hasNext() && state.peek().isLetter()) {
            state.pos++
        }
        val cmd = state.src.substring(cmdStart, state.pos)
        // Consume optional trailing '*' for starred commands like \operatorname*
        val starred = if (state.hasNext() && state.peek() == '*') {
            state.pos++
            true
        } else {
            false
        }

        return when (cmd) {
            // Spacing & ignored formatting commands
            in SPACING_COMMANDS -> ParsedAtom(SPACING_COMMANDS[cmd]!!)
            in IGNORED_STYLE_COMMANDS -> ParsedAtom("")

            "color", "pagecolor" -> {
                readOptionalBracketArg(state)
                readMandatoryArg(state)
                ParsedAtom("")
            }

            "label" -> {
                readMandatoryArg(state)
                ParsedAtom("")
            }

            // Fractions & binomials
            "frac", "dfrac", "tfrac", "cfrac" -> {
                val fracDisplay = cmd == "dfrac" || cmd == "cfrac" || (displayMode && cmd != "tfrac")
                val numRaw = readMandatoryArg(state)
                val denRaw = readMandatoryArg(state)
                val numHtml = parseExpression(ParserState(numRaw), fracDisplay, depth + 1, stopAt = null)
                val denHtml = parseExpression(ParserState(denRaw), fracDisplay, depth + 1, stopAt = null)
                val cls = if (fracDisplay) "math-frac" else "math-frac math-frac-inline"
                ParsedAtom(
                    """<span class="$cls"><span class="math-num-cell">$numHtml</span><span class="math-den-cell">$denHtml</span></span>""",
                )
            }

            "binom", "dbinom", "tbinom" -> {
                val topRaw = readMandatoryArg(state)
                val botRaw = readMandatoryArg(state)
                val topHtml = parseExpression(ParserState(topRaw), false, depth + 1, stopAt = null)
                val botHtml = parseExpression(ParserState(botRaw), false, depth + 1, stopAt = null)
                ParsedAtom(
                    """<span class="math-delim-group"><span class="math-delim">(</span><span class="math-binom"><span class="math-binom-top">$topHtml</span><span class="math-binom-bot">$botHtml</span></span><span class="math-delim">)</span></span>""",
                )
            }

            // Roots
            "sqrt" -> {
                val indexRaw = readOptionalBracketArg(state)
                val bodyRaw = readMandatoryArg(state)
                val bodyHtml = parseExpression(ParserState(bodyRaw), displayMode, depth + 1, stopAt = null)
                val indexHtml = indexRaw?.takeIf { it.isNotBlank() }?.let {
                    val parsedIdx = parseExpression(ParserState(it), false, depth + 1, stopAt = null)
                    """<span class="math-root-idx">$parsedIdx</span>"""
                } ?: ""
                ParsedAtom(
                    """<span class="math-sqrt">$indexHtml<span class="math-sqrt-sign">√</span><span class="math-sqrt-body">$bodyHtml</span></span>""",
                )
            }

            // Scaled delimiters \left ... \right
            "left" -> {
                val leftDelim = readDelimiter(state)
                val inner = parseExpression(state, displayMode, depth + 1, stopAt = "\\right")
                var rightDelim = ""
                if (state.startsWith("\\right") && !isLetterAt(state.src, state.pos + 6)) {
                    state.pos += 6
                    rightDelim = readDelimiter(state)
                }
                val lHtml = if (leftDelim.isNotEmpty()) """<span class="math-delim">${escapeHtml(leftDelim)}</span>""" else ""
                val rHtml = if (rightDelim.isNotEmpty()) """<span class="math-delim">${escapeHtml(rightDelim)}</span>""" else ""
                ParsedAtom("""<span class="math-delim-group">$lHtml<span class="math-delim-inner">$inner</span>$rHtml</span>""")
            }

            "right" -> ParsedAtom("")

            // Nested environments (\begin{pmatrix}...\end{pmatrix}, \begin{cases}...\end{cases}, etc.)
            "begin" -> {
                val envName = readMandatoryArg(state).trim()
                val innerRaw = readUntilEndEnv(state, envName)
                when {
                    envName in MATRIX_DELIMITERS -> {
                        val (open, close) = MATRIX_DELIMITERS[envName]!!
                        ParsedAtom(renderMatrix(innerRaw, open, close, envName == "smallmatrix", depth + 1))
                    }

                    envName == "cases" -> {
                        ParsedAtom(renderCases(innerRaw, depth + 1))
                    }

                    envName in ALIGN_ENV_NAMES -> {
                        ParsedAtom(renderAlignedRows(innerRaw, displayMode, depth + 1))
                    }

                    envName in CENTERED_MULTIROW_ENVS -> {
                        ParsedAtom(renderCenteredRows(innerRaw, displayMode, depth + 1))
                    }

                    envName == "array" -> {
                        var trimmedInner = innerRaw.trimStart()
                        if (trimmedInner.startsWith("[")) {
                            val optEnd = trimmedInner.indexOf(']')
                            if (optEnd in 1..4) {
                                trimmedInner = trimmedInner.substring(optEnd + 1).trimStart()
                            }
                        }
                        val bodyWithoutColSpec = if (trimmedInner.startsWith("{")) {
                            val specState = ParserState(trimmedInner)
                            readBalancedGroup(specState)
                            specState.src.substring(specState.pos)
                        } else {
                            trimmedInner
                        }
                        ParsedAtom(renderMatrix(bodyWithoutColSpec, "", "", compact = false, depth + 1))
                    }

                    else -> ParsedAtom(parseExpression(ParserState(innerRaw), displayMode, depth + 1, stopAt = null))
                }
            }

            // Accents & over/under decorators
            in ACCENT_MAP -> {
                val accent = ACCENT_MAP[cmd]!!
                val bodyRaw = readMandatoryArg(state)
                val bodyHtml = parseExpression(ParserState(bodyRaw), false, depth + 1, stopAt = null)
                val extraClass = if (cmd == "vec" || cmd == "overrightarrow" || cmd == "overleftarrow") {
                    "math-accent-vec"
                } else {
                    "math-accent-mark"
                }
                ParsedAtom(
                    """<span class="math-accent"><span class="$extraClass">${escapeHtml(accent)}</span><span class="math-accent-base">$bodyHtml</span></span>""",
                )
            }

            "overline" -> {
                val bodyRaw = readMandatoryArg(state)
                val bodyHtml = parseExpression(ParserState(bodyRaw), displayMode, depth + 1, stopAt = null)
                ParsedAtom("""<span class="math-overline">$bodyHtml</span>""")
            }

            "underline" -> {
                val bodyRaw = readMandatoryArg(state)
                val bodyHtml = parseExpression(ParserState(bodyRaw), displayMode, depth + 1, stopAt = null)
                ParsedAtom("""<span class="math-underline">$bodyHtml</span>""")
            }

            "overbrace" -> {
                val bodyRaw = readMandatoryArg(state)
                val bodyHtml = parseExpression(ParserState(bodyRaw), displayMode, depth + 1, stopAt = null)
                ParsedAtom("""<span class="math-overline">$bodyHtml</span>""")
            }

            "underbrace" -> {
                val bodyRaw = readMandatoryArg(state)
                val bodyHtml = parseExpression(ParserState(bodyRaw), displayMode, depth + 1, stopAt = null)
                ParsedAtom("""<span class="math-underline">$bodyHtml</span>""")
            }

            "cancel", "bcancel", "xcancel" -> {
                val bodyRaw = readMandatoryArg(state)
                val bodyHtml = parseExpression(ParserState(bodyRaw), displayMode, depth + 1, stopAt = null)
                ParsedAtom("""<span class="math-cancel">$bodyHtml</span>""")
            }

            // Text & font styles
            "text", "textrm", "mbox", "hbox" -> {
                val txt = readMandatoryArg(state)
                ParsedAtom("""<span class="math-text">${escapeHtml(cleanPlainText(txt))}</span>""")
            }

            "mathrm", "operatorname" -> {
                val bodyRaw = readMandatoryArg(state)
                val txt = cleanPlainText(bodyRaw)
                ParsedAtom(
                    html = """<span class="math-rm">${escapeHtml(txt)}</span>""",
                    isLimitOperator = starred,
                    stackLimitsInDisplay = starred,
                )
            }

            "mathbf", "textbf" -> {
                val bodyRaw = readMandatoryArg(state)
                val inner = parseExpression(ParserState(bodyRaw), displayMode, depth + 1, stopAt = null)
                ParsedAtom("""<span class="math-bf">$inner</span>""")
            }

            "boldsymbol", "bm" -> {
                val bodyRaw = readMandatoryArg(state)
                val inner = parseExpression(ParserState(bodyRaw), displayMode, depth + 1, stopAt = null)
                ParsedAtom("""<span class="math-bm">$inner</span>""")
            }

            "mathit", "textit", "emph" -> {
                val bodyRaw = readMandatoryArg(state)
                val inner = parseExpression(ParserState(bodyRaw), displayMode, depth + 1, stopAt = null)
                ParsedAtom("""<i class="math-var">$inner</i>""")
            }

            "mathsf", "textsf" -> {
                val bodyRaw = readMandatoryArg(state)
                val inner = escapeHtml(cleanPlainText(bodyRaw))
                ParsedAtom("""<span class="math-sf">$inner</span>""")
            }

            "mathtt", "texttt" -> {
                val bodyRaw = readMandatoryArg(state)
                val inner = escapeHtml(cleanPlainText(bodyRaw))
                ParsedAtom("""<span class="math-tt">$inner</span>""")
            }

            "mathcal", "mathscr" -> {
                val bodyRaw = readMandatoryArg(state)
                val mapped = buildString {
                    cleanPlainText(bodyRaw).forEach { c ->
                        append(CALLIGRAPHIC_MAP[c] ?: c)
                    }
                }
                ParsedAtom("""<span class="math-cal">${escapeHtml(mapped)}</span>""")
            }

            "mathbb", "Bbb" -> {
                val bodyRaw = readMandatoryArg(state)
                val mapped = buildString {
                    cleanPlainText(bodyRaw).forEach { c ->
                        append(BLACKBOARD_MAP[c] ?: c)
                    }
                }
                ParsedAtom("""<span class="math-bb">${escapeHtml(mapped)}</span>""")
            }

            "mathfrak" -> {
                val bodyRaw = readMandatoryArg(state)
                ParsedAtom("""<span class="math-bf">${escapeHtml(cleanPlainText(bodyRaw))}</span>""")
            }

            // Big operators & limit operators
            in LIMIT_OPERATORS -> {
                val (glyph, isBigGlyph) = LIMIT_OPERATORS[cmd]!!
                val cls = if (isBigGlyph) {
                    if (displayMode) "math-bigop math-bigop-display" else "math-bigop math-bigop-inline"
                } else {
                    "math-rm math-limit-word"
                }
                ParsedAtom(
                    html = """<span class="$cls">${escapeHtml(glyph)}</span>""",
                    isLimitOperator = true,
                    stackLimitsInDisplay = cmd != "int" && cmd != "iint" && cmd != "iiint" && cmd != "iiiint" && cmd != "oint",
                )
            }

            // Named upright math operators (\sin, \cos, \log, \det, ...)
            in NAMED_OPERATORS -> {
                ParsedAtom("""<span class="math-rm math-func">${escapeHtml(cmd)}</span>""")
            }

            "pmod" -> {
                val bodyRaw = readMandatoryArg(state)
                val inner = parseExpression(ParserState(bodyRaw), false, depth + 1, stopAt = null)
                ParsedAtom("""<span class="math-sp-med"></span><span class="math-rm">(mod </span>$inner<span class="math-rm">)</span>""")
            }

            // Standard math symbols & Greek letters
            in SYMBOL_MAP -> {
                val glyph = SYMBOL_MAP[cmd]!!
                val cls = when {
                    cmd in setOf("le", "leq", "leqslant", "ge", "geq", "geqslant", "ne", "neq", "approx", "simeq", "sim", "equiv", "cong", "propto", "in", "notin", "subset", "subseteq", "supset", "supseteq", "to", "rightarrow", "leftarrow", "leftrightarrow", "Rightarrow", "Leftarrow", "Leftrightarrow", "implies", "iff", "mapsto", "cdot", "times", "div", "pm", "mp", "cup", "cap", "oplus", "otimes", "setminus", "land", "lor", "wedge", "vee") -> "math-op"
                    else -> "math-sym"
                }
                ParsedAtom("""<span class="$cls">${escapeHtml(glyph)}</span>""")
            }

            // Unknown command fallback: render cleanly without raw stray braces
            else -> ParsedAtom("""<span class="math-rm">\$cmd</span>""")
        }
    }

    private fun readScripts(state: ParserState, depth: Int): Pair<String?, String?> {
        var sub: String? = null
        var sup: String? = null
        while (true) {
            state.skipWhitespace()
            if (!state.hasNext()) break
            val ch = state.peek()
            if (ch == '_' && sub == null) {
                state.pos++
                val arg = readMandatoryArg(state)
                sub = parseExpression(ParserState(arg), displayMode = false, depth = depth, stopAt = null)
            } else if (ch == '^' && sup == null) {
                state.pos++
                val arg = readMandatoryArg(state)
                sup = parseExpression(ParserState(arg), displayMode = false, depth = depth, stopAt = null)
            } else {
                break
            }
        }
        return sub to sup
    }

    private fun wrapScripts(
        baseHtml: String,
        subHtml: String?,
        supHtml: String?,
        isLimitOp: Boolean,
        displayMode: Boolean,
    ): String {
        if (isLimitOp && displayMode) {
            val supCell = supHtml?.let { """<span class="math-lim-sup">$it</span>""" } ?: ""
            val subCell = subHtml?.let { """<span class="math-lim-sub">$it</span>""" } ?: ""
            return """<span class="math-lim-stack">$supCell<span class="math-lim-op">$baseHtml</span>$subCell</span>"""
        }
        return if (subHtml != null && supHtml != null) {
            """<span class="math-atom-scripts">$baseHtml<span class="math-subsup"><span class="math-sup">$supHtml</span><span class="math-sub">$subHtml</span></span></span>"""
        } else if (supHtml != null) {
            """$baseHtml<sup class="math-sup-only">$supHtml</sup>"""
        } else if (subHtml != null) {
            """$baseHtml<sub class="math-sub-only">$subHtml</sub>"""
        } else {
            baseHtml
        }
    }

    private fun renderAlignedRows(raw: String, displayMode: Boolean, depth: Int): String {
        val rows = splitTopLevel(raw, "\\\\")
            .map { row -> stripOptionalSpacingBracket(row).trim() }
            .filter { it.isNotEmpty() }
        if (rows.isEmpty()) return ""
        val trs = rows.joinToString("") { row ->
            val cols = splitTopLevel(row, "&")
            val tds = if (cols.size == 1) {
                val html = parseExpression(ParserState(cols[0].trim()), displayMode, depth + 1, stopAt = null)
                """<td class="math-center-cell">$html</td>"""
            } else {
                cols.mapIndexed { colIdx, col ->
                    val cls = if (colIdx % 2 == 0) "math-align-r" else "math-align-l"
                    val html = parseExpression(ParserState(col.trim()), displayMode, depth + 1, stopAt = null)
                    """<td class="$cls">$html</td>"""
                }.joinToString("")
            }
            "<tr>$tds</tr>"
        }
        return """<table class="math-align-table">$trs</table>"""
    }

    private fun renderCenteredRows(raw: String, displayMode: Boolean, depth: Int): String {
        val rows = splitTopLevel(raw, "\\\\")
            .map { row -> stripOptionalSpacingBracket(row).trim() }
            .filter { it.isNotEmpty() }
        val trs = rows.joinToString("") { row ->
            val html = parseExpression(ParserState(row), displayMode, depth + 1, stopAt = null)
            """<tr><td class="math-center-cell">$html</td></tr>"""
        }
        return """<table class="math-align-table">$trs</table>"""
    }

    private fun renderMatrix(
        raw: String,
        openDelim: String,
        closeDelim: String,
        compact: Boolean,
        depth: Int,
    ): String {
        val rows = splitTopLevel(raw, "\\\\")
            .map { row -> stripOptionalSpacingBracket(row).trim() }
            .filter { it.isNotEmpty() }
        val cls = if (compact) "math-matrix math-matrix-small" else "math-matrix"
        val trs = rows.joinToString("") { row ->
            val cols = splitTopLevel(row, "&")
            val tds = cols.joinToString("") { col ->
                val html = parseExpression(ParserState(col.trim()), displayMode = false, depth = depth + 1, stopAt = null)
                "<td>$html</td>"
            }
            "<tr>$tds</tr>"
        }
        val openHtml = if (openDelim.isNotEmpty()) """<span class="math-delim">${escapeHtml(openDelim)}</span>""" else ""
        val closeHtml = if (closeDelim.isNotEmpty()) """<span class="math-delim">${escapeHtml(closeDelim)}</span>""" else ""
        return """<span class="math-delim-group">$openHtml<table class="$cls">$trs</table>$closeHtml</span>"""
    }

    private fun renderCases(raw: String, depth: Int): String {
        val rows = splitTopLevel(raw, "\\\\")
            .map { row -> stripOptionalSpacingBracket(row).trim() }
            .filter { it.isNotEmpty() }
        val trs = rows.joinToString("") { row ->
            val cols = splitTopLevel(row, "&")
            val tds = cols.mapIndexed { idx, col ->
                val cls = if (idx == 0) "math-cases-val" else "math-cases-cond"
                val html = parseExpression(ParserState(col.trim()), displayMode = false, depth = depth + 1, stopAt = null)
                """<td class="$cls">$html</td>"""
            }.joinToString("")
            "<tr>$tds</tr>"
        }
        return """<span class="math-delim-group"><span class="math-delim math-cases-brace">{</span><table class="math-cases">$trs</table></span>"""
    }

    private fun readBalancedGroup(state: ParserState): String {
        state.skipWhitespace()
        if (!state.hasNext() || state.peek() != '{') return ""
        state.pos++ // skip '{'
        var depth = 1
        val start = state.pos
        while (state.hasNext() && depth > 0) {
            val ch = state.peek()
            if (ch == '\\' && state.pos + 1 < state.src.length) {
                state.pos += 2
                continue
            }
            if (ch == '{') depth++
            else if (ch == '}') depth--
            state.pos++
        }
        val end = if (depth == 0) state.pos - 1 else state.pos
        return state.src.substring(start, end)
    }

    private fun readOptionalBracketArg(state: ParserState): String? {
        state.skipWhitespace()
        if (!state.hasNext() || state.peek() != '[') return null
        state.pos++
        val start = state.pos
        var depth = 1
        while (state.hasNext() && depth > 0) {
            val ch = state.peek()
            if (ch == '[') depth++
            else if (ch == ']') depth--
            state.pos++
        }
        val end = if (depth == 0) state.pos - 1 else state.pos
        return state.src.substring(start, end)
    }

    private fun readMandatoryArg(state: ParserState): String {
        state.skipWhitespace()
        if (!state.hasNext()) return ""
        return when (state.peek()) {
            '{' -> readBalancedGroup(state)
            '\\' -> {
                val start = state.pos
                state.pos++
                if (state.hasNext() && state.peek().isLetter()) {
                    while (state.hasNext() && state.peek().isLetter()) state.pos++
                } else if (state.hasNext()) {
                    state.pos++
                }
                state.src.substring(start, state.pos)
            }
            else -> {
                val ch = state.peek()
                state.pos++
                ch.toString()
            }
        }
    }

    private fun readDelimiter(state: ParserState): String {
        state.skipWhitespace()
        if (!state.hasNext()) return ""
        val ch = state.peek()
        if (ch == '.') {
            state.pos++
            return ""
        }
        if (ch == '\\') {
            state.pos++
            if (!state.hasNext()) return ""
            val next = state.peek()
            return if (!next.isLetter()) {
                state.pos++
                when (next) {
                    '{' -> "{"
                    '}' -> "}"
                    '|' -> "‖"
                    else -> next.toString()
                }
            } else {
                val start = state.pos
                while (state.hasNext() && state.peek().isLetter()) state.pos++
                val name = state.src.substring(start, state.pos)
                SYMBOL_MAP[name] ?: name
            }
        }
        state.pos++
        return ch.toString()
    }

    private fun readUntilEndEnv(state: ParserState, envName: String): String {
        val start = state.pos
        val beginMarker = "\\begin{$envName}"
        val endMarker = "\\end{$envName}"
        var depth = 1
        while (state.hasNext() && depth > 0) {
            when {
                state.startsWith(beginMarker) -> {
                    depth++
                    state.pos += beginMarker.length
                }
                state.startsWith(endMarker) -> {
                    depth--
                    if (depth == 0) {
                        val content = state.src.substring(start, state.pos)
                        state.pos += endMarker.length
                        return content
                    }
                    state.pos += endMarker.length
                }
                else -> state.pos++
            }
        }
        return state.src.substring(start)
    }

    private fun hasTopLevelRowBreak(raw: String): Boolean = splitTopLevel(raw, "\\\\").size > 1

    private fun splitTopLevel(raw: String, delimiter: String): List<String> {
        val parts = mutableListOf<String>()
        var envDepth = 0
        var braceDepth = 0
        var start = 0
        var i = 0
        while (i < raw.length) {
            when {
                raw.startsWith("\\begin{", i) -> {
                    envDepth++
                    i += 7
                }
                raw.startsWith("\\end{", i) -> {
                    if (envDepth > 0) envDepth--
                    i += 5
                }
                envDepth == 0 && braceDepth == 0 && raw.startsWith(delimiter, i) -> {
                    parts += raw.substring(start, i)
                    i += delimiter.length
                    start = i
                }
                raw[i] == '\\' && i + 1 < raw.length -> {
                    i += 2
                }
                raw[i] == '{' -> {
                    braceDepth++
                    i++
                }
                raw[i] == '}' -> {
                    if (braceDepth > 0) braceDepth--
                    i++
                }
                else -> i++
            }
        }
        parts += raw.substring(start)
        return parts
    }

    private fun stripOptionalSpacingBracket(row: String): String {
        val trimmed = row.trimStart()
        if (!trimmed.startsWith("[")) return row
        val endIdx = trimmed.indexOf(']')
        return if (endIdx in 1..12) trimmed.substring(endIdx + 1) else row
    }

    private fun cleanPlainText(raw: String): String = raw
        .replace("~", " ")
        .replace("\\,", " ")
        .replace("\\;", " ")
        .replace("\\ ", " ")
        .replace("\\&", "&")
        .replace("\\%", "%")
        .replace("\\_", "_")
        .replace("\\$", "$")
        .replace("\\#", "#")

    private fun isLetterAt(text: String, index: Int): Boolean =
        index < text.length && text[index].isLetter()

    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
