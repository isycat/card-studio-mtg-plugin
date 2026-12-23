package com.isycat.cardstudio.mtg.model

import com.isycat.cardstudio.kit.text.MarkupPart
import com.isycat.cardstudio.kit.text.MarkupText
import com.isycat.cardstudio.kit.text.MarkupToken

/**
 * The symbols in a mana cost as it's typed, with or without brackets: `2wu`, `2 white blue`, `whiteblue`, `2whtblu`,
 * `x r r`, `w/u w/u`, `gp`, `phyrexian green`, and tokens as anywhere (`{2}{W}{U}`, `[2][white]`). Each symbol written
 * without brackets is a [MarkupToken.bare] token.
 *
 * A run of colour letters is one symbol each (`gr` is green and red, `wu` white and blue); any other word is a symbol's
 * name or a clear abbreviation of one ([ManaSymbols.of]: `blu`, `grn`); numbers are generic mana. A run of letters is
 * read as symbols to its end where it can be (`whiteblue` as white and blue, not a stray letter), taking the longest
 * word at each step; what can't be read is left as text.
 */
object CostWords {
    /** [text] as plain runs and tokens. */
    fun parse(text: String): List<MarkupPart> {
        val parts = Markup.parse(text).flatMap { part -> if (part is MarkupText) words(text, part.range) else listOf(part) }
        return joinPhyrexian(text, parts)
    }

    /** The symbol a token in a cost stands for: any symbol in brackets, but a bare word only means mana. */
    fun symbolOf(token: MarkupToken): ManaSymbol? = if (token.bare) mana(token.name) else ManaSymbols.of(token.name)

    /** The letters that stand for one symbol each, run together (`2wubrg`, `xx`, `cc`). */
    private const val LETTERS = "WUBRGCXYZS"

    private fun isLetterSymbol(c: Char) = c.uppercaseChar() in LETTERS

    // The characters a symbol word is made of: `2`, `white`, `w/u`, `½`, `∞`.
    private fun isWordChar(c: Char) = c.isLetterOrDigit() || c == '/' || c == '½' || c == '∞'

    // A word as mana: anything but the tap, untap and other non-mana symbols, though "phyrexian" (written before the
    // colour it's for) is the word for the pawprint's letter.
    private fun mana(word: String): ManaSymbol? = ManaSymbols.of(word)?.takeIf { it.group != SymbolGroup.ACTIONS || isPhyrexian(word) }

    private fun isPhyrexian(word: String) = word.length > 1 && word.startsWith("ph", ignoreCase = true)

    private fun words(text: String, range: IntRange): List<MarkupPart> {
        val parts = mutableListOf<MarkupPart>()
        var plainStart = range.first
        fun token(from: Int, until: Int) {
            if (from > plainStart) parts += MarkupText(text.substring(plainStart, from), plainStart until from)
            parts += MarkupToken(text.substring(from, until), from until until, bare = true)
            plainStart = until
        }
        var i = range.first
        while (i <= range.last) {
            if (!isWordChar(text[i])) {
                i++
                continue
            }
            var end = i
            while (end <= range.last && isWordChar(text[end])) end++
            for (word in runWords(text.substring(i, end))) token(i + word.first, i + word.last + 1)
            i = end
        }
        if (plainStart <= range.last) parts += MarkupText(text.substring(plainStart, range.last + 1), plainStart..range.last)
        return parts
    }

    /** The symbol words in [run], from its start; anything after the first that can't be read is left as text. */
    private fun runWords(run: String): List<IntRange> {
        // A hybrid is written with its slashes as one word (`w/u`, `2/g`, `g/u/p`).
        if ('/' in run) return if (mana(run) != null) listOf(run.indices) else emptyList()
        // Where the rest of the run reads as symbols to its end, from each point.
        val whole = BooleanArray(run.length + 1)
        whole[run.length] = true
        for (at in run.length - 1 downTo 0) whole[at] = ends(run, at).any { whole[it] }
        val words = mutableListOf<IntRange>()
        var at = 0
        while (at < run.length) {
            val fits = ends(run, at)
            // The longest word that leaves the rest readable, else the longest.
            val until = fits.firstOrNull { whole[it] } ?: fits.firstOrNull() ?: break
            words += at until until
            at = until
        }
        return words
    }

    /** Where a symbol word starting at [at] in [run] can end, longest first. */
    private fun ends(run: String, at: Int): List<Int> {
        val c = run[at]
        fun runEnd(of: (Char) -> Boolean): Int {
            var end = at
            while (end < run.length && of(run[end])) end++
            return end
        }
        return when {
            // A number is one symbol, however many digits: `10`, never `1` and `0`.
            c.isDigit() -> runEnd(Char::isDigit).let { end -> if (mana(run.substring(at, end)) != null) listOf(end) else emptyList() }
            c.isLetter() -> {
                val end = runEnd(Char::isLetter)
                val named = (end downTo at + 2).filter { until ->
                    val word = run.substring(at, until)
                    !word.all(::isLetterSymbol) && mana(word) != null
                }
                named + listOfNotNull((at + 1).takeIf { isLetterSymbol(c) })
            }
            else -> if (mana("$c") != null) listOf(at + 1) else emptyList()
        }
    }

    /** `phyrexian green` (or `phy g`) as one symbol: the word "phyrexian", spaces, then the colour it's for. */
    private fun joinPhyrexian(text: String, parts: List<MarkupPart>): List<MarkupPart> {
        val out = mutableListOf<MarkupPart>()
        var i = 0
        while (i < parts.size) {
            val joined = phyrexianAt(text, parts, i)
            if (joined != null) {
                out += joined
                i += PHYREXIAN_PARTS
            } else {
                out += parts[i]
                i++
            }
        }
        return out
    }

    // The Phyrexian symbol written as the three parts from [i] on (the word, a gap, the colour), or null if they aren't one.
    private fun phyrexianAt(text: String, parts: List<MarkupPart>, i: Int): MarkupToken? {
        val first = parts[i] as? MarkupToken ?: return null
        val gap = parts.getOrNull(i + 1) as? MarkupText ?: return null
        val second = parts.getOrNull(i + 2) as? MarkupToken ?: return null
        val isWord = first.bare && isPhyrexian(first.name) && mana(first.name)?.oracle == "P"
        val spaced = gap.text.isNotEmpty() && gap.text.isBlank()
        if (!isWord || !second.bare || !spaced) return null
        val range = first.range.first..second.range.last
        return MarkupToken(text.substring(range.first, range.last + 1), range, bare = true).takeIf { mana(it.name) != null }
    }

    private const val PHYREXIAN_PARTS = 3
}
