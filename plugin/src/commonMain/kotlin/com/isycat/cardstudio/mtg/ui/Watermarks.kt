package com.isycat.cardstudio.mtg.ui

/**
 * The watermarks the frame pack has, by the names cards use for them ([Watermark.name], the pack's file name: a family
 * and a name, `guild-boros`), with how the editor shows them.
 */
internal object Watermarks {
    class Watermark(val name: String, val label: String, val family: String?)

    // Lazy, as it's made from the tables below.
    val ALL: List<Watermark> by lazy {
        listOf(
            "w", "u", "b", "r", "g", "c", "purple",
            "guild-azorius", "guild-boros", "guild-dimir", "guild-golgari", "guild-gruul", "guild-izzet", "guild-orzhov",
            "guild-rakdos", "guild-selesnya", "guild-simic",
            "clan-abzan", "clan-jeskai", "clan-mardu", "clan-sultai", "clan-temur", "clan-atarka", "clan-dromoka",
            "clan-kolaghan", "clan-ojutai", "clan-silumgar",
            "school-lorehold", "school-prismari", "school-quandrix", "school-silverquill", "school-witherbloom",
            "family-brokers", "family-cabaretti", "family-maestros", "family-obscura", "family-riveteers",
            "polis-akros", "polis-meletis", "polis-setessa",
            "faction-agents-of-sneak", "faction-crossbreed-labs", "faction-goblin-explosioneers",
            "faction-league-of-dastardly-doom", "faction-order-of-the-widget",
            "atla-air", "atla-earth", "atla-fire", "atla-water",
            "phyrexian", "mirran", "planeswalker", "desparked-planeswalker", "fracture", "ability-foretell", "misc-dci",
            "misc-star",
        ).map(::watermark)
    }

    private fun watermark(name: String): Watermark {
        val family = FAMILIES.keys.firstOrNull { name.startsWith("$it-") }
        val rest = family?.let { name.removePrefix("$it-") } ?: name
        val label =
            COLORS[rest]
                ?: rest.split('-').joinToString(" ") { word -> if (word in SMALL_WORDS) word else word.replaceFirstChar(Char::uppercase) }
        return Watermark(name, if (rest == "dci") "DCI" else label, family?.let(FAMILIES::getValue))
    }

    private val FAMILIES =
        mapOf(
            "guild" to "Guild",
            "clan" to "Clan",
            "school" to "College",
            "family" to "Family",
            "polis" to "Polis",
            "faction" to "Faction",
            "atla" to "Element",
            "ability" to "Ability",
            "desparked" to "Desparked",
            "misc" to "Other",
        )

    private val COLORS = mapOf("w" to "White", "u" to "Blue", "b" to "Black", "r" to "Red", "g" to "Green", "c" to "Colourless")
    private val SMALL_WORDS = setOf("of", "the")
}
