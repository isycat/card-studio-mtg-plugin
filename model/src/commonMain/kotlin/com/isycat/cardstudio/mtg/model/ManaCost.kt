package com.isycat.cardstudio.mtg.model

import com.isycat.cardstudio.kit.text.MarkupText
import com.isycat.cardstudio.kit.text.MarkupToken

/**
 * A mana cost as people type it. The editor writes costs as tokens (`[2][white][blue]`), but a cost can also be typed
 * the quick way and is read the same: `2wu`, `2 white blue`, `whiteblue`, `{2}{W}{U}` (pasted from Scryfall), `x r r`,
 * `w/u w/u`, `2/g`, `phyrexian green`. [CostWords] says how the words are read.
 */
object ManaCost {
    /** The symbols [text] stands for, in order, or null when some of it isn't a cost. Blank is no symbols. */
    fun parse(text: String): List<ManaSymbol>? = CostWords.parse(text).map { part ->
        when (part) {
            is MarkupToken -> CostWords.symbolOf(part) ?: return null
            is MarkupText -> if (part.text.all { it.isWhitespace() || it == ',' }) null else return null
        }
    }.filterNotNull()

    /**
     * [text] the way the editor writes a cost, `[2][white][blue]`, when it reads as one; otherwise as typed, with its
     * tokens spelt the editor's way.
     */
    fun normalise(text: String): String = parse(text)?.joinToString("") { it.token } ?: Markup.canonical(text)

    /** The colours (WUBRG letters, in that order) [cost]'s symbols carry. */
    fun colorsOf(cost: String): String {
        val found = symbols(cost).flatMap { it.colors.toList() }.toSet()
        return ManaSymbols.WUBRG.filter { it in found }
    }

    /** Whether [cost] has a two-colour symbol (a hybrid), so a two-colour card is drawn split rather than gold. */
    fun hasHybrid(cost: String): Boolean = symbols(cost).any { it.colors.length == 2 }

    /** [cost]'s symbols: all of them when it reads as a cost, else just its tokens'. */
    fun symbols(cost: String): List<ManaSymbol> = parse(cost) ?: Markup.tokens(cost).mapNotNull { ManaSymbols.of(it.name) }
}
