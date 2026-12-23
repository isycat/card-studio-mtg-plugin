package com.isycat.cardstudio.mtg.model

/** Basic lands, which print their mana's big symbol in the rules box. */
object BasicLands {
    /**
     * The colour letter of the mana a basic land's [type] makes, by its one basic land type (`W` for a Plains, `C` for
     * Wastes), or null when it isn't a basic land of one basic land type.
     */
    fun colorOf(type: String): Char? {
        if (!BASIC.containsMatchIn(type) || !TypeLine.isLand(type)) return null
        val subtypes = TypeLine.tidy(type).substringAfter(" — ", "").lowercase().split(' ')
        return TYPES.filter { (_, name) -> name in subtypes }.singleOrNull()?.first
    }

    /**
     * The colour letter of the big symbol [card] shows in its rules box in place of its mana ability's reminder text, as
     * printed basic lands do: a basic land's whose rules are at most reminder text, with no flavour text, unless the
     * card turns it off ([Misc.landSymbol]). Null when it shows its text.
     */
    fun symbolOf(card: MtgCard): Char? {
        val rules = card.rules.trim()
        val onlyReminder = rules.isEmpty() || REMINDER.matches(rules)
        return colorOf(card.type)?.takeIf { card.misc.landSymbol && onlyReminder && card.flavor.isBlank() }
    }

    // Rules that are only reminder text, in brackets: a basic land's `({T}: Add {W}.)`.
    private val REMINDER = Regex("""^\([^()]*\)$""")
    private val BASIC = Regex("\\bbasic\\b", RegexOption.IGNORE_CASE)
    private val TYPES = listOf('W' to "plains", 'U' to "island", 'B' to "swamp", 'R' to "mountain", 'G' to "forest", 'C' to "wastes")
}
