package com.isycat.cardstudio.mtg.model.importers

import com.isycat.cardstudio.kit.io.BundledFiles

/**
 * The card count each set's cards print after their number (`123/274`), for the sets numbered that way, by set code:
 * the table in `mtg/set-totals.tsv`.
 */
internal object SetTotals {
    private val totals: Map<String, String> by lazy {
        val text = BundledFiles.read("mtg/set-totals.tsv")?.decodeToString().orEmpty()
        text.lineSequence()
            .filterNot { it.isBlank() || it.startsWith("#") }
            .mapNotNull { line -> line.split('\t').takeIf { it.size == 2 }?.let { (code, total) -> code.trim() to total.trim() } }
            .toMap()
    }

    /** The total [set]'s cards print, or null when it isn't one of them. */
    fun of(set: String): String? = totals[set.lowercase()]
}
