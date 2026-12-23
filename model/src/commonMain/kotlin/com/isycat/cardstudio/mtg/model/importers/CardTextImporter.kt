package com.isycat.cardstudio.mtg.model.importers

import com.isycat.cardstudio.mtg.model.ManaCost
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.TypeLine

/**
 * Reads a card's text as Scryfall's "copy text" and most card lists give it: the name (with the mana cost after it),
 * the type line, the rules, then power/toughness or loyalty on a line of their own.
 *
 * ```
 * Llanowar Elves {G}
 * Creature — Elf Druid
 * {T}: Add {G}.
 * 1/1
 * ```
 *
 * It's only taken for a card when the second line reads as a type line, so ordinary text pasted elsewhere isn't.
 */
object CardTextImporter : CardImporter {
    override val siteName = "the card's text"

    override fun accepts(text: String): Boolean {
        if (parseJson(text) != null) return false
        val lines = lines(text)
        return lines.size >= 2 && lines[0].length <= MAX_NAME && TYPE_LINE.containsMatchIn(lines[1]) && lines[1].length <= MAX_TYPE
    }

    override fun import(text: String): ImportedCard {
        val lines = lines(text).toMutableList()
        val (name, cost) = nameAndCost(lines.removeAt(0))
        val type = lines.removeAt(0).replace(" - ", " — ")
        var pt = ""
        var loyalty = ""
        lines.lastOrNull()?.let { last ->
            when {
                PT.matches(last) -> pt = last.replace(" ", "").also { lines.removeAt(lines.lastIndex) }
                LOYALTY.matches(last) -> loyalty = LOYALTY.find(last)!!.groupValues[1].also { lines.removeAt(lines.lastIndex) }
                TypeLine.isPlaneswalker(type) && NUMBER.matches(last) -> loyalty = last.also { lines.removeAt(lines.lastIndex) }
            }
        }
        val card = MtgCard(name = name, cost = cost, type = type, rules = symbols(lines.joinToString("\n")), pt = pt, loyalty = loyalty)
        return ImportedCard(card, siteName)
    }

    private fun lines(text: String) = text.replace("\r\n", "\n").lines().map { it.trim() }.filter { it.isNotEmpty() }

    /** `Llanowar Elves {G}` as the name and the cost, the cost being the symbols at the end of the line. */
    private fun nameAndCost(line: String): Pair<String, String> {
        val match = TRAILING_COST.find(line) ?: return line to ""
        val cost = ManaCost.parse(match.value.trim()) ?: return line to ""
        return line.substring(0, match.range.first).trim() to cost.joinToString("") { it.token }
    }

    private const val MAX_NAME = 120
    private const val MAX_TYPE = 120
    private val TYPE_LINE =
        Regex(
            "\\b(Creature|Instant|Sorcery|Artifact|Enchantment|Land|Planeswalker|Battle|Kindred|Tribal|Conspiracy|Dungeon|Plane|Scheme)\\b",
        )
    private val TRAILING_COST = Regex("(\\s*[\\[{][^\\[\\]{}]+[]}])+\\s*$")
    private val PT = Regex("^[0-9*+X?∞-]+\\s*/\\s*[0-9*+X?∞-]+$")

    // A planeswalker's loyalty, or a battle's defence.
    private val LOYALTY = Regex("^(?:Loyalty|Defen[cs]e):?\\s*([0-9X*]+)$", RegexOption.IGNORE_CASE)
    private val NUMBER = Regex("^[0-9X*]+$")
}
