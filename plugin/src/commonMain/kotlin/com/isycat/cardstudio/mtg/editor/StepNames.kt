package com.isycat.cardstudio.mtg.editor

import com.isycat.cardstudio.kit.editor.StepNames as KitStepNames

/**
 * Names of this maker's undo steps, made from the keys its fields record edits under (`cost`, `adventure:name`,
 * `misc:watermark`); null for a key the kit names ([KitStepNames]).
 */
internal object StepNames {
    private val fields = mapOf(
        "name" to "Change name",
        "cost" to "Change mana cost",
        "type" to "Change type line",
        "rules" to "Change rules text",
        "flavor" to "Change flavor text",
        "pt" to "Change power and toughness",
        "loyalty" to "Change loyalty",
        "text" to "Change text",
        "artist" to "Change artist",
        "language" to "Change language",
        "number" to "Change collector number",
        "rarity" to "Change rarity",
        "rarity-text" to "Change rarity text",
        "set" to "Change set",
        "style" to "Change text style",
    )

    fun of(key: Any?): String? {
        val parts = key?.toString()?.split(':')?.filter { it.isNotBlank() && it.toIntOrNull() == null && it != "null" }.orEmpty()
        val first = parts.firstOrNull() ?: return null
        val rest = parts.drop(1).joinToString(" ") { KitStepNames.words(it) }
        return when (first) {
            "adventure" -> "Change adventure $rest".trimEnd()
            "design", "misc" -> if (rest.isEmpty()) null else "Change $rest"
            else -> fields[first]
        }
    }
}
