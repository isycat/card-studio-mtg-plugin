package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.kit.text.MarkupText
import com.isycat.cardstudio.kit.text.MarkupToken
import com.isycat.cardstudio.mtg.model.ManaCost
import com.isycat.cardstudio.mtg.model.ManaSymbol
import com.isycat.cardstudio.mtg.model.ManaSymbols
import com.isycat.cardstudio.mtg.model.Markup
import com.isycat.cardstudio.mtg.render.frame.Piece
import com.isycat.cardstudio.mtg.render.frame.RunStyle
import com.isycat.cardstudio.mtg.render.frame.TextBox

/**
 * Card text turned into the pieces a text box lays out, set the way printed cards set it: symbols drawn, straight
 * quotes curled, a spaced hyphen made a dash, reminder text and ability words in italics, a modal spell's modes a little
 * apart with their wrapped lines hanging under the bullet's text, and the flavour text in italics under its bar. With
 * [oldSymbols], the five coloured mana symbols are the first sets' painted ones, as the 1993 frame printed them.
 */
class CardText(private val pack: AssetPack, private val oldSymbols: Boolean = false) {
    /** One line of [text] in [style]: a name or type line. Beleren's end-of-word letters are used as printed names use them. */
    fun line(text: String, style: RunStyle): List<Piece> = pieces(typeset(text), style)

    /** A mana cost: its symbols only, typed the quick way (`2wu`) or as tokens. */
    fun cost(text: String): List<Piece> = ManaCost.parse(text)?.mapNotNull { symbol -> svgOf(symbol)?.let { Piece.Symbol(symbol, it) } }
        ?: pieces(text, RunStyle(Fonts.PLANTIN)).filterIsInstance<Piece.Symbol>()

    /**
     * Rules and flavour text in one box: the rules paragraphs, then (when there's flavour text) the bar and the flavour
     * text in italics. [italicReminders] sets reminder text in italics; [hideReminders] leaves it out. With [caseBars], a
     * case's To solve and Solved paragraphs each start a section after a rule, [caseSpread] further down than the least.
     */
    fun rules(
        rules: String,
        flavor: String,
        italicReminders: Boolean = true,
        hideReminders: Boolean = false,
        flavorBar: Boolean = true,
        caseBars: Boolean = false,
        caseSpread: Float = 0f,
    ): List<Piece> {
        val roman = RunStyle(Fonts.PLANTIN)
        val italic = RunStyle(Fonts.PLANTIN, italic = true)
        val out = mutableListOf<Piece>()
        val paragraphs =
            typeset(rules).lines()
                .map { if (hideReminders) it.replace(REMINDER_WITH_SPACE, "").trim() else it }
                .filterNot { hideReminders && it.isBlank() }
                .let { if (it.all(String::isBlank)) emptyList() else it }
        paragraphs.forEachIndexed { i, paragraph ->
            val mode = MODE.find(paragraph)
            if (i > 0) out += separator(paragraph, mode != null, caseBars, caseSpread)
            if (mode == null) {
                out += paragraph(paragraph, roman, italic, italicReminders)
            } else {
                out += Piece.Word(mode.groupValues[1], roman)
                out += Piece.Space(roman)
                out += Piece.Hang
                out += paragraph(paragraph.substring(mode.range.last + 1), roman, italic, italicReminders)
            }
        }
        flavor(out, flavor, flavorBar, roman, italic)
        return out
    }

    // The flavour text after [out]'s rules, in [italic] but for words written *like this* (as Scryfall marks them),
    // which print upright: under the bar (or a paragraph's gap, without [flavorBar]) when there are rules; a card with
    // only flavour text has neither.
    private fun flavor(out: MutableList<Piece>, flavor: String, flavorBar: Boolean, roman: RunStyle, italic: RunStyle) {
        val flavorLines = typeset(flavor).lines().takeIf { flavor.isNotBlank() }.orEmpty()
        if (flavorLines.isEmpty()) return
        val hasRules = out.isNotEmpty()
        out += Piece.Group(FLAVOR)
        if (hasRules) {
            out += Piece.Break()
            val bar = if (flavorBar) pack.image(BAR) else null
            if (bar != null) {
                out += Piece.Bar(bar)
                out += Piece.Break()
            } else {
                out += Piece.Break(pixels = TextBox.PARAGRAPH_GAP)
            }
        }
        flavorLines.forEachIndexed { i, line ->
            if (i > 0) out += Piece.Break()
            var at = 0
            for (m in UPRIGHT.findAll(line)) {
                out += pieces(line.substring(at, m.range.first), italic)
                out += pieces(m.groupValues[1], roman)
                at = m.range.last + 1
            }
            out += pieces(line.substring(at), italic)
        }
    }

    // What goes before a paragraph after the first: a rule before a case's next section, with more room around it than
    // the flavour bar's ([spread] more above it), a smaller gap before a mode than a paragraph's.
    private fun separator(paragraph: String, mode: Boolean, caseBars: Boolean, spread: Float): List<Piece> {
        val rule = if (caseBars && CASE_SECTION.containsMatchIn(paragraph)) pack.image(SECTION_RULE) else null
        return when {
            rule == null -> listOf(if (mode) Piece.Break(TextBox.MODE_GAP) else Piece.Break(pixels = TextBox.PARAGRAPH_GAP))
            else -> listOf(Piece.Break(pixels = CASE_BAR_ABOVE + spread), Piece.Bar(rule), Piece.Break(pixels = CASE_BAR_BELOW))
        }
    }

    /**
     * A class's reminder of how levels are gained, when its first level's [rules] start with a paragraph of reminder text
     * alone: that paragraph (in italics with [italicReminders]) with the rule under it, and the rules after it. Null
     * without one, or with reminders hidden.
     */
    fun classReminder(rules: String, italicReminders: Boolean, hideReminders: Boolean): Pair<List<Piece>, String>? {
        val lines = rules.lines()
        if (hideReminders || lines.size < 2 || !REMINDER_ONLY.matches(lines[0].trim())) return null
        val rule = pack.image(SECTION_RULE)?.let { listOf(Piece.Break(), Piece.Bar(it)) }.orEmpty()
        return rules(lines[0], "", italicReminders) + rule to lines.drop(1).joinToString("\n")
    }

    // One paragraph of rules text: an ability word (or flavour word) before a spaced dash, and reminder text in
    // brackets, in italics.
    private fun paragraph(text: String, roman: RunStyle, italic: RunStyle, italicReminders: Boolean): List<Piece> {
        val out = mutableListOf<Piece>()
        var rest = text
        abilityWord(text)?.let { word ->
            out += pieces(word, italic)
            rest = text.substring(word.length)
        }
        if (!italicReminders) return out + pieces(rest, roman)
        var at = 0
        for (m in REMINDER.findAll(rest)) {
            out += pieces(rest.substring(at, m.range.first), roman)
            out += pieces(m.value, italic)
            at = m.range.last + 1
        }
        out += pieces(rest.substring(at), roman)
        return out
    }

    /** Text split into words, spaces and symbols in [style]. A token that's no symbol is printed as written. */
    fun pieces(text: String, style: RunStyle): List<Piece> {
        val out = mutableListOf<Piece>()
        for (part in Markup.parse(text)) {
            when (part) {
                is MarkupToken -> {
                    val symbol = ManaSymbols.of(part.name)
                    val svg = symbol?.let(::svgOf)
                    if (symbol != null && svg != null) out += Piece.Symbol(symbol, svg) else words(part.source, style, out)
                }
                is MarkupText -> words(part.text, style, out)
            }
        }
        return out
    }

    // A symbol's picture: the first sets' own for a coloured one, with [oldSymbols], where the pack has it.
    private fun svgOf(symbol: ManaSymbol) =
        (if (oldSymbols && symbol.file in OLD_COLORS) pack.svg("${SYMBOLS}old/old${symbol.file}.svg") else null)
            ?: pack.svg("$SYMBOLS${symbol.file}.svg")

    private fun words(text: String, style: RunStyle, out: MutableList<Piece>) {
        val split = text.split(' ')
        split.forEachIndexed { i, word ->
            if (i > 0) out += Piece.Space(style)
            if (word.isNotEmpty()) out += Piece.Word(if (style.font == Fonts.BELEREN) beleren(word) else word, style)
        }
    }

    companion object {
        /** The flavour text's [Piece.Group], after the rules (group 0). */
        const val FLAVOR = 1

        const val SYMBOLS = "img/manaSymbols/"
        const val BAR = "img/manaSymbols/bar.png"

        /** The rule between a case's sections and under a class's reminder: darker and crisper than the flavour bar. */
        const val SECTION_RULE = "img/frames/studio/section-rule.svg"

        private const val BULLET = "•"

        // The coloured symbols the first sets painted their own way.
        private val OLD_COLORS = setOf("w", "u", "b", "r", "g")

        /**
         * A mode of a modal spell: a paragraph starting with a bullet, its
         * wrapped lines hanging under the text after it.
         */
        private val MODE = Regex("""^\s*($BULLET)\s*""")

        private val REMINDER = Regex("""\([^()\n]*\)""")
        private val REMINDER_WITH_SPACE = Regex(""" ?\([^()\n]*\)""")

        // Words printed upright among the flavour text's italics, as Scryfall writes them: *like this*.
        private val UPRIGHT = Regex("""\*([^*\n]+)\*""")
        private const val ABILITY_DASH = " — "
        private const val MAX_ABILITY_WORDS = 4

        /** Keyword abilities written with a spaced dash, which aren't set in italics as ability words are. */
        private val KEYWORDS_WITH_DASH = setOf("boast", "exhaust", "forecast", "eternalize", "embalm", "to solve", "solved")

        // The least room printed cases leave above and below the rule before a section beyond a line's step, in card
        // pixels: the rule about 77 under the last baseline and the next baseline about 120 under it (8 printed cases).
        private const val CASE_BAR_ABOVE = 12f
        private const val CASE_BAR_BELOW = 6f

        // A case's sections after its first: what solves it, and what it does once solved.
        private val CASE_SECTION = Regex("""^\s*(To solve|Solved)\b""")

        private val REMINDER_ONLY = Regex("""^\([^()]*\)$""")

        /**
         * The ability word (or flavour word) [paragraph] starts with, up to its dash: `Landfall` in `Landfall — Whenever…`.
         * A modal header (`Choose one —`) and keyword costs aren't.
         */
        fun abilityWord(paragraph: String): String? {
            val dash = paragraph.indexOf(ABILITY_DASH)
            if (dash <= 0 || dash + ABILITY_DASH.length >= paragraph.length) return null
            val word = paragraph.substring(0, dash)
            val ok =
                word.none { it == '{' || it == '(' || it == ':' || it == '•' || it.isDigit() } &&
                    word.split(' ').size <= MAX_ABILITY_WORDS &&
                    !word.startsWith("Choose") &&
                    word.lowercase() !in KEYWORDS_WITH_DASH
            return if (ok) word else null
        }

        /**
         * [text] as it's printed: straight quotes curled (read as cards use
         * them) and a spaced hyphen made a dash.
         */
        fun typeset(text: String): String = curlyQuotes(text.replace(" - ", " — ").replace("{-}", "—"))

        fun curlyQuotes(input: String): String =
            input.replace(" '", " ‘").replace(Regex("^'", RegexOption.MULTILINE), "‘").replace("'", "’")
                .replace(" \"", " “").replace("\" ", "” ").replace(Regex("\"$", RegexOption.MULTILINE), "”")
                .replace(".\"", ".”").replace("\")", "”)").replace(Regex("^\"", RegexOption.MULTILINE), "“")
                .replace("\n\"", "\n“").replace("\"", "“")

        // Beleren's word-final forms of f, h, m, n and k, which go at the end of every word in a name.
        private val FINALS = mapOf('f' to '', 'h' to '', 'm' to '', 'n' to '', 'k' to '')

        fun beleren(word: String): String = FINALS[word.lastOrNull()]?.let { word.dropLast(1) + it } ?: word
    }
}
