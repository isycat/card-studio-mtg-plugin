package com.isycat.cardstudio.mtg.model

/**
 * The colour letter of each piece of a card's frame, as the modern frame picks them from the card:
 * a colour (`W`…`G`), `M` gold, `A` artifact, `C` colourless, `L` land, `V` vehicle, or a colour then `L` for a land's
 * tint (`WL`). A `…Right` piece is the right half of a two-colour card's split.
 */
data class FrameLetters(
    val pinline: String,
    val pinlineRight: String? = null,
    val rules: String,
    val rulesRight: String? = null,
    val typeTitle: String,
    val pt: String? = null,
    val frame: String,
    val frameRight: String? = null,
)

/** A card's colours and the frame pieces they make. */
object FrameColors {
    /**
     * The card's colours as WUBRG letters: the design's when it names them, else the cost's symbols and its colour
     * indicator, or for a land the mana its rules make and the basic land types it names.
     */
    fun colorsOf(card: MtgCard): String = card.design.colors?.let(::normalise) ?: autoColors(card)

    /** The colours worked out from the card itself, ignoring the design's choice. */
    fun autoColors(card: MtgCard): String = when {
        TypeLine.isLand(card.type) -> landColors(card)
        // An adventurer is both its spells' colours, and a back face with no cost its colour indicator's.
        else -> normalise(
            ManaCost.colorsOf(card.cost) + card.adventure?.cost?.let(ManaCost::colorsOf).orEmpty() + card.misc.colorIndicator.orEmpty(),
        )
    }

    /** [letters] in WUBRG order, unknown letters dropped. */
    fun normalise(letters: String): String = ManaSymbols.WUBRG.filter { it in letters.uppercase() }

    /** Whether the card is drawn as a hybrid (split) rather than gold. */
    fun isHybrid(card: MtgCard): Boolean = card.design.hybrid ?: ManaCost.hasHybrid(card.cost)

    /**
     * The pieces for [card], in the rules of the frame [style] (`borderless` and `seventh` differ), with [Misc.pieces]
     * laid over them.
     */
    fun lettersOf(card: MtgCard, style: String? = null): FrameLetters {
        val auto = letters(orderedPair(colorsOf(card)), isHybrid(card), card.type, card.pt.isNotBlank(), style)
        val p = card.misc.pieces
        fun split(value: String?) = value?.uppercase()?.let { pieceLetters(it) }
        val frame = split(p.frame)
        val rules = split(p.rules)
        val pinline = split(p.pinline)
        val title = p.title?.uppercase()
        return auto.copy(
            frame = frame?.first ?: auto.frame,
            frameRight = if (frame != null) frame.second else auto.frameRight,
            rules = rules?.first ?: auto.rules,
            rulesRight = if (rules != null) rules.second else auto.rulesRight,
            pinline = pinline?.first ?: auto.pinline,
            pinlineRight = if (pinline != null) pinline.second else auto.pinlineRight,
            typeTitle = title ?: auto.typeTitle,
            pt = p.pt?.uppercase() ?: auto.pt,
        )
    }

    /** A piece written as one letter (or a land tint, `WL`) or as two colours split (`WU`). */
    private fun pieceLetters(value: String): Pair<String, String?> {
        val colorsOnly = value.all { it in ManaSymbols.WUBRG }
        return if (colorsOnly && value.length == 2) value.substring(0, 1) to value.substring(1) else value to null
    }

    /**
     * Two colours in the order the frame paints them, left then right: the Oracle's order for the pair (white/blue,
     * not blue/white), as printed hybrids turn them.
     */
    fun orderedPair(colors: String): List<String> {
        val list = colors.map { "$it" }
        if (list.size != 2) return list
        val pair = list.joinToString("")
        return if (pair in ManaSymbols.HYBRID_PAIRS) list else list.reversed()
    }

    // Which colour each piece takes, for every mix of colours, types and frame styles.
    @Suppress("CyclomaticComplexMethod", "LongMethod", "NestedBlockDepth", "ComplexCondition")
    internal fun letters(colors: List<String>, isHybrid: Boolean, typeLine: String, hasPower: Boolean, style: String?): FrameLetters {
        val land = TypeLine.isLand(typeLine)
        val seventh = style == "seventh"
        val etched = style == "etched"
        val borderless = style == "borderless"
        val artifact = typeLine.contains("Artifact")
        val vehicle = typeLine.contains("Vehicle")

        val rules =
            if (seventh) {
                when {
                    land -> if (colors.isEmpty() || colors.size > 2) "L" else colors[0] + "L"
                    colors.size == 1 -> colors[0]
                    colors.size >= 2 -> "M"
                    artifact -> "A"
                    else -> "C"
                }
            } else {
                when {
                    land -> when {
                        colors.isEmpty() -> "L"
                        colors.size > 2 -> "ML"
                        else -> colors[0] + "L"
                    }
                    colors.size > 2 -> if (etched && artifact) "A" else "M"
                    colors.isNotEmpty() -> colors[0]
                    borderless && !artifact -> "C"
                    else -> "A"
                }
            }
        val rulesRight =
            if (colors.size == 2) {
                when {
                    land -> colors[1] + "L"
                    !seventh -> colors[1]
                    else -> null
                }
            } else {
                null
            }
        var pinline = rules
        var pinlineRight = rulesRight
        if (seventh && land && colors.size >= 2) {
            pinline = "L"
            pinlineRight = null
        }
        val typeTitle =
            when {
                colors.size >= 2 -> if (isHybrid || land) (if (colors.size >= 3) "M" else "L") else "M"
                land -> when {
                    colors.isEmpty() -> "L"
                    etched -> if (colors.size == 1) colors[0] else "L"
                    else -> colors[0] + "L"
                }
                colors.size == 1 -> colors[0]
                borderless && !artifact -> "C"
                else -> "A"
            }
        val pt =
            if (hasPower) {
                when {
                    vehicle -> "V"
                    typeTitle == "L" -> "C"
                    else -> typeTitle
                }
            } else {
                null
            }
        val frame =
            when {
                seventh -> if (land) "L" else pinline
                land -> if (etched) {
                    when {
                        colors.size > 2 -> "M"
                        colors.isNotEmpty() -> colors[0]
                        else -> "L"
                    }
                } else {
                    "L"
                }
                vehicle -> "V"
                artifact -> "A"
                colors.size > 2 -> "M"
                colors.size == 2 -> if (isHybrid || etched) colors[0] else "M"
                colors.size == 1 -> colors[0]
                else -> "L"
            }
        val frameRight = if (!(vehicle || artifact) && colors.size == 2 && (isHybrid || etched)) colors[1] else null
        return FrameLetters(pinline, pinlineRight, rules, rulesRight, typeTitle, pt, frame, frameRight)
    }

    // A land's colours: the mana its abilities add, the basic land types it names, and the fetch
    // and "any colour" lands as all five.
    private fun landColors(card: MtgCard): String {
        val lower = card.rules.lowercase()
        val type = card.type.lowercase()
        val found = addedColors(card.rules).toMutableSet()
        BASIC_TYPES.forEach { (color, basic) -> if (basic in lower || basic in type) found += color }
        val colors = ManaSymbols.WUBRG.filter { it in found }
        return if (colors.isEmpty() && (isFetch(card.rules) || ANY_COLOR.any { it in card.rules })) ManaSymbols.WUBRG else colors
    }

    // The colours of the mana [rules] say to add.
    private fun addedColors(rules: String): Set<Char> = rules.lines().flatMap { line ->
        val add = line.indexOf("Add").takeIf { it >= 0 }?.let { it + "Add".length }
            ?: line.lowercase().indexOf(" add").takeIf { it >= 0 }?.let { it + " add".length }
        add?.let { ManaSymbols.colorsOf(line.substring(it)).toList() }.orEmpty()
    }.toSet()

    // A land that fetches another onto the battlefield (rather than tutoring one into the hand).
    private fun isFetch(rules: String): Boolean {
        val lower = rules.lowercase()
        if ("search" !in lower) return false
        val tutor = "into your hand" in rules || ("tapped" in rules && "enters the battlefield tapped" !in lower && "untap" !in lower)
        return !tutor
    }

    private val BASIC_TYPES = listOf('W' to "plains", 'U' to "island", 'B' to "swamp", 'R' to "mountain", 'G' to "forest")
    private val ANY_COLOR = listOf("any color", "any one color", "choose a color", "any combination of colors")
}

/** What a type line says about a card. */
object TypeLine {
    fun isLand(type: String): Boolean = type.contains("Land", ignoreCase = true)

    fun isLegendary(type: String): Boolean = type.contains("Legendary", ignoreCase = true)

    fun isSnow(type: String): Boolean = Regex("\\bsnow\\b", RegexOption.IGNORE_CASE).containsMatchIn(type)

    fun isCreature(type: String): Boolean = type.contains("Creature", ignoreCase = true)

    fun isVehicle(type: String): Boolean = type.contains("Vehicle", ignoreCase = true)

    fun isPlaneswalker(type: String): Boolean = type.contains("Planeswalker", ignoreCase = true)

    fun isSaga(type: String): Boolean = Regex("\\bSaga\\b", RegexOption.IGNORE_CASE).containsMatchIn(type)

    fun isRoom(type: String): Boolean = Regex("\\bRoom\\b", RegexOption.IGNORE_CASE).containsMatchIn(type)

    /** [type] as cards print it: a dash typed between the types and the subtypes (`-`, `--`) as the long dash. */
    fun tidy(type: String): String = DASH.replace(type, " — ")

    private val DASH = Regex("""\s+(--?|–)\s+""")

    /** An enchantment that's also a creature or artifact, which modern frames draw with the Nyx starfield. */
    fun isNyx(type: String): Boolean {
        val lower = type.lowercase()
        return "enchantment creature" in lower || "enchantment artifact" in lower
    }
}
