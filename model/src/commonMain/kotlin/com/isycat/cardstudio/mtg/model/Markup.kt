package com.isycat.cardstudio.mtg.model

import com.isycat.cardstudio.kit.text.IconMarkup
import com.isycat.cardstudio.kit.text.MarkupToken

/**
 * The inline icon markup every card text uses, the same as the other card plugins: an icon's name between square
 * brackets, `[white]` for white mana, `[2/blue]` for a two-or-blue hybrid, `[tap]` for the tap symbol, and so on.
 * Curly brackets work the same way, so text copied from Scryfall, Gatherer and card databases (`{2}{U}`, `{T}: Add
 * {G}.`) draws as it is. `\[` and `\{` are literal brackets. Which names exist is up to [ManaSymbols], so a token
 * nothing knows (`[bla]`) is shown as the text it is.
 *
 * A token's body is one line of letters, digits, slashes, spaces, signs, and the few symbols names use (`[½]`, `[∞]`).
 */
object Markup : IconMarkup("/+-−_.:½∞ ") {
    /**
     * [text] with every symbol token written the editor's way: square brackets and full names (`{W}` and `[w]` both
     * become `[white]`, `{2/U}` becomes `[2/blue]`). Tokens that are no symbol, and everything else, are left as they are.
     */
    fun canonical(text: String): String {
        val parts = parse(text)
        if (parts.none { it is MarkupToken }) return text
        val out = StringBuilder()
        var at = 0
        parts.filterIsInstance<MarkupToken>().forEach { token ->
            out.append(text, at, token.range.first)
            out.append(ManaSymbols.canonical(token))
            at = token.range.last + 1
        }
        out.append(text, at, text.length)
        return out.toString()
    }
}
