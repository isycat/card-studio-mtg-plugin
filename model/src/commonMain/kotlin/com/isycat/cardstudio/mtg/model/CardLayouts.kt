package com.isycat.cardstudio.mtg.model

/**
 * The ways a card's text can be laid out on its frame, by their slugs: [NORMAL] (a rules box, with power/toughness when
 * it has them), [SPREE] (as normal, with a plus by the mana cost for the modes' extra costs), [PLANESWALKER] (an ability per band, each with its loyalty cost, and the starting loyalty), [SAGA]
 * (chapters down the left beside a tall picture), [SAGA_CREATURE] (a saga that's a creature: the reminder across the
 * top, the chapters beside a shorter picture, and power/toughness), [ADVENTURE] (the text box as an open book, the adventure on its left
 * page and the card's own rules on its right), [OMEN] (as an adventure, the omen in a box of its own on the left),
 * [PREPARE] (the card's own rules on the left, a spell it prepares in a box of its own on the right),
 * [STATION] (a spacecraft's or planet's abilities in bands by the charge they need, over the picture), [CASE] (the
 * picture down the left, the rules with their To solve and Solved sections down the right), [CLASS] (as a case, each
 * level after the first under a bar with its cost), [ROOM] (a card printed on its side with two doors, the card's own
 * on the left and the second ([MtgCard.adventure]) on the right), [SPLIT] (a card printed on its side as two small
 * cards, the card's own spell on the left and the second on the right, each with its own picture) and [BATTLE] (a
 * battle's front, printed on its side: the picture across the top, the rules across the foot, and its defence
 * ([MtgCard.loyalty]) in the shield at their end).
 */
object CardLayouts {
    const val NORMAL = "normal"
    const val SPREE = "spree"
    const val PLANESWALKER = "planeswalker"
    const val SAGA = "saga"
    const val SAGA_CREATURE = "saga-creature"
    const val ADVENTURE = "adventure"
    const val OMEN = "omen"
    const val STATION = "station"
    const val CASE = "case"
    const val CLASS = "class"
    const val ROOM = "room"
    const val SPLIT = "split"
    const val PREPARE = "prepare"
    const val BATTLE = "battle"

    /** The slugs, in the order the editor offers them. */
    val ALL = listOf(NORMAL, SPREE, PLANESWALKER, SAGA, SAGA_CREATURE, ADVENTURE, OMEN, PREPARE, STATION, CASE, CLASS, ROOM, SPLIT, BATTLE)

    /** The layouts with the modern frame's boxes: the rules box under the picture, and power/toughness. */
    val MODERN = setOf(NORMAL, SPREE)

    /** The layouts printed on the card's side as two halves. */
    val SIDEWAYS = setOf(ROOM, SPLIT)

    /** The layouts whose text is all set with the title, on the card turned on its side: [SIDEWAYS]' and a battle's. */
    val TURNED = SIDEWAYS + BATTLE

    /** The layouts on the case frame: the picture down the left, the rules down the right. */
    val CASE_FRAME = setOf(CASE, CLASS)

    /** The layouts with chapters. */
    val SAGAS = setOf(SAGA, SAGA_CREATURE)

    /** The layouts with a second spell beside the card's own rules ([MtgCard.adventure]). */
    val TWO_SPELLS = setOf(ADVENTURE, OMEN, PREPARE)

    /** [card]'s layout: the one its design picks, or its own (from its adventure or type line). */
    fun of(card: MtgCard): String = card.design.layout?.takeIf { it in ALL } ?: ownOf(card)

    /**
     * The layout [card] asks for itself: a room's (when either door's type line says Room), a battle's, an adventurer's (an omen's
     * when the second spell's type line says Omen, a prepare frame's when the card's rules prepare it, a split card's
     * when the card's no creature and the second spell's type line doesn't say Adventure), a station's (a
     * threshold in its rules, or a Spacecraft or Planet), a planeswalker's, a saga's, a case's, a class's, a spree
     * card's (its rules start with Spree), or the normal one.
     */
    fun ownOf(card: MtgCard): String = when {
        TypeLine.isRoom(card.type) || TypeLine.isRoom(card.adventure?.type.orEmpty()) -> ROOM
        BATTLE_TYPE.containsMatchIn(card.type) -> BATTLE
        card.adventure != null -> when {
            OMEN_TYPE.containsMatchIn(card.adventure.type) -> OMEN
            !ADVENTURE_TYPE.containsMatchIn(card.adventure.type) && PREPARED.containsMatchIn(card.rules) -> PREPARE
            !ADVENTURE_TYPE.containsMatchIn(card.adventure.type) && !TypeLine.isCreature(card.type) -> SPLIT
            else -> ADVENTURE
        }
        StationThresholds.isStation(card.rules) || STATION_TYPE.containsMatchIn(card.type) -> STATION
        TypeLine.isPlaneswalker(card.type) -> PLANESWALKER
        TypeLine.isSaga(card.type) -> if (TypeLine.isCreature(card.type)) SAGA_CREATURE else SAGA
        CASE_TYPE.containsMatchIn(card.type) -> CASE
        CLASS_TYPE.containsMatchIn(card.type) || ClassLevels.isClass(card.rules) -> CLASS
        SPREE_RULES.containsMatchIn(card.rules) -> SPREE
        else -> NORMAL
    }

    /**
     * True when [card] is a split card whose second spell has aftermath (its rules start with the keyword), which prints
     * on the aftermath frame: the card's own spell upright on top, the second turned below.
     */
    fun isAftermath(card: MtgCard): Boolean = of(card) == SPLIT && AFTERMATH.containsMatchIn(card.adventure?.rules.orEmpty())

    private val AFTERMATH = Regex("""^\s*Aftermath\b""")
    private val OMEN_TYPE = Regex("""\bOmen\b""", RegexOption.IGNORE_CASE)
    private val ADVENTURE_TYPE = Regex("""\bAdventure\b""", RegexOption.IGNORE_CASE)

    // A card with a spell to prepare says it "becomes prepared" or "enters prepared".
    private val PREPARED = Regex("""\bprepared\b""", RegexOption.IGNORE_CASE)
    private val STATION_TYPE = Regex("""\b(Spacecraft|Planet)\b""", RegexOption.IGNORE_CASE)
    private val BATTLE_TYPE = Regex("""\bBattle\b""", RegexOption.IGNORE_CASE)
    private val CASE_TYPE = Regex("""\bCase\b""", RegexOption.IGNORE_CASE)
    private val CLASS_TYPE = Regex("""\bClass\b""", RegexOption.IGNORE_CASE)
    private val SPREE_RULES = Regex("""^\s*Spree\b""")
}

/**
 * A class's levels, from its rules: the first level's text (with the reminder of how levels are gained), then each
 * level gained after it, from a line `[2][red]: Level 2` to the next.
 */
object ClassLevels {
    /** One level: what gaining it [cost]s and its [number] (null for the first, which has neither), and its [text]. */
    data class Level(val cost: String?, val number: String?, val text: String)

    fun of(rules: String): List<Level> {
        val levels = mutableListOf(Level(null, null, ""))
        for (line in rules.lines().filter { it.isNotBlank() }) {
            val m = HEADER.find(line)
            levels += if (m != null) {
                Level(m.groupValues[1].trim(), m.groupValues[2], "")
            } else {
                levels.removeAt(levels.lastIndex).let {
                    it.copy(text = listOf(it.text, line.trim()).filter(String::isNotEmpty).joinToString("\n"))
                }
            }
        }
        return levels
    }

    /** True when [rules] gain a level. */
    fun isClass(rules: String): Boolean = rules.lines().any { HEADER.containsMatchIn(it) }

    // `[2][red]: Level 2`, the cost in symbols.
    private val HEADER = Regex("""^\s*((?:\[[^\]]+]|\{[^}]+})+)\s*:\s*Level\s+(\d+)\s*$""", RegexOption.IGNORE_CASE)
}

/** The reminder every room prints once, under its type line, rather than in either door's rules. */
object RoomReminder {
    const val TEXT =
        "(You may cast either half. That door unlocks on the battlefield. As a sorcery, you may pay the mana cost of a " +
            "locked door to unlock it.)"

    /** A door's [rules] without the reminder's paragraph. */
    fun strip(rules: String): String = rules.lines().filterNot { it.trim() == TEXT }.joinToString("\n").trimEnd()
}

/**
 * A fuse card's Fuse paragraph (`Fuse (You may cast one or both halves of this card from your hand.)`), which a split
 * card prints once, in a bar across the foot of both halves, rather than in either half's rules.
 */
object FuseReminder {
    /** The Fuse paragraph in either half of [card]'s rules, or null when it has none. */
    fun of(card: MtgCard): String? =
        (card.rules.lines() + card.adventure?.rules.orEmpty().lines()).map(String::trim).firstOrNull(PARAGRAPH::matches)

    /** A half's [rules] without the Fuse paragraph. */
    fun strip(rules: String): String = rules.lines().filterNot { PARAGRAPH.matches(it.trim()) }.joinToString("\n").trimEnd()

    // The keyword, alone or with its reminder.
    private val PARAGRAPH = Regex("""Fuse(\s*\(.*\))?""")
}

/**
 * A station card's rules text (a spacecraft's or a planet's) as its frame sets it: what comes before the first threshold
 * (its Station reminder, and any ability it always has) at the top, then each threshold in a band with its charge in a
 * badge. A threshold is `STATION 3+` on a line of its own with its abilities on the lines under it, or `3+ | Flying` on
 * one line.
 */
object StationThresholds {
    /** One threshold: the charge it needs as printed in its [badge] (`3+`), and its abilities' [text]. */
    data class Threshold(val badge: String, val text: String)

    /** The text above the thresholds, and the thresholds. */
    data class Station(val intro: String, val thresholds: List<Threshold>)

    fun of(rules: String): Station {
        val intro = mutableListOf<String>()
        val thresholds = mutableListOf<Threshold>()
        for (line in rules.lines().filter { it.isNotBlank() }) {
            val m = MARKER.find(line) ?: INLINE.find(line)
            when {
                m != null -> thresholds += Threshold(m.groupValues[1], m.groupValues[2].trim())
                thresholds.isEmpty() -> intro += line.trim()
                else -> thresholds[thresholds.lastIndex] = thresholds.last().let {
                    it.copy(text = listOf(it.text, line.trim()).filter(String::isNotEmpty).joinToString("\n"))
                }
            }
        }
        return Station(intro.joinToString("\n"), thresholds)
    }

    /** True when [rules] has a threshold. */
    fun isStation(rules: String): Boolean = rules.lines().any { MARKER.containsMatchIn(it) || INLINE.containsMatchIn(it) }

    // `STATION 3+` on a line of its own, or with the abilities after a bar, colon or dash.
    private val MARKER = Regex("""^\s*STATION\s+(\d+\+?)\s*(?:[|:—–-]\s*(.*))?$""", RegexOption.IGNORE_CASE)

    // `3+ | Flying`.
    private val INLINE = Regex("""^\s*(\d+\+)\s*\|\s*(.*)$""")
}

/**
 * A saga's rules text as its frame sets it: what comes before the first chapter (its reminder, and any keyword) at the
 * top, then each chapter (`I — …`, `II, III — …`) with its numerals in badges at its left. A paragraph after a chapter
 * that isn't one belongs to it, but for a saga creature's keywords after its last chapter.
 */
object SagaChapters {
    /** One chapter: its [numerals] (`I`, or `II` and `III` for two that share it) and its [text]. */
    data class Chapter(val numerals: List<String>, val text: String)

    /** The text above the chapters, the chapters, and a saga creature's [keywords] (`Flying`) for the box under them. */
    data class Saga(val intro: String, val chapters: List<Chapter>, val keywords: String = "")

    /**
     * [rules] as a saga's. A [creature]'s last paragraphs, after its last chapter, that are keywords rather than
     * sentences (`Flying`, `Flying, haste`) print in the box under its type line (Summon: Bahamut).
     */
    fun of(rules: String, creature: Boolean = false): Saga {
        val saga = chaptersOf(rules)
        val last = saga.chapters.lastOrNull()?.takeIf { creature } ?: return saga
        val paragraphs = last.text.lines()
        val cut = paragraphs.indices.drop(1).firstOrNull { i -> paragraphs.drop(i).all(::isKeywords) } ?: return saga
        val chapters = saga.chapters.dropLast(1) + last.copy(text = paragraphs.take(cut).joinToString("\n"))
        return saga.copy(chapters = chapters, keywords = paragraphs.drop(cut).joinToString("\n"))
    }

    // A line of keywords: no sentence's closing stop (a reminder in brackets aside), and no mode's bullet.
    private fun isKeywords(paragraph: String): Boolean {
        val bare = paragraph.replace(REMINDER, "").trim()
        return bare.isNotEmpty() && !bare.endsWith('.') && !bare.endsWith(':') && !bare.startsWith('•')
    }

    private fun chaptersOf(rules: String): Saga {
        val intro = mutableListOf<String>()
        val chapters = mutableListOf<Chapter>()
        for (line in rules.lines().filter { it.isNotBlank() }) {
            val m = CHAPTER.find(line)
            when {
                m != null -> chapters += Chapter(m.groupValues[1].split(',').map { it.trim() }, m.groupValues[2].trim())
                chapters.isEmpty() -> intro += line.trim()
                else -> chapters[chapters.lastIndex] = chapters.last().let { it.copy(text = it.text + "\n" + line.trim()) }
            }
        }
        return Saga(intro.joinToString("\n"), chapters)
    }

    /** [n] in Roman numerals, as chapters are numbered. */
    fun roman(n: Int): String {
        var rest = n
        return buildString {
            for ((value, numeral) in NUMERALS) {
                while (rest >= value) {
                    append(numeral)
                    rest -= value
                }
            }
        }
    }

    private val NUMERALS = listOf(10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I")

    private val REMINDER = Regex("""\([^()]*\)""")

    // Numerals (one, or several split by commas) and a dash, at the start of a paragraph.
    private val CHAPTER = Regex("""^\s*([IVX]+(?:\s*,\s*[IVX]+)*)\s*[—–-]\s*(.*)$""")
}

/**
 * A planeswalker's rules text as its frame sets it: each paragraph is one ability in a band of its own, and an ability
 * that starts with a loyalty cost (`+1:`, `−2:`, `0:`, `−X:`) shows the cost in a badge at its left.
 */
object LoyaltyAbilities {
    /** An ability's loyalty cost: it adds loyalty, takes it away, or neither. */
    enum class Kind { PLUS, MINUS, ZERO }

    /** One ability: its loyalty [cost] as printed (`+1`, `−2`, `0`), or null for a static ability, and its [text]. */
    data class Ability(val cost: String?, val text: String) {
        val kind: Kind?
            get() = cost?.let {
                when (it.first()) {
                    '+' -> Kind.PLUS
                    MINUS -> Kind.MINUS
                    else -> Kind.ZERO
                }
            }
    }

    /** [rules]' abilities, one per paragraph. A hyphen or dash typed before a cost is printed as the minus sign. */
    fun of(rules: String): List<Ability> = rules.lines().filter { it.isNotBlank() }.map { line ->
        val match = COST.find(line) ?: return@map Ability(null, line.trim())
        val (sign, amount) = match.destructured
        val printed = when (sign) {
            "" -> amount
            "+" -> "+$amount"
            else -> "$MINUS$amount"
        }
        Ability(printed, line.substring(match.range.last + 1).trim())
    }

    /**
     * [rules]' abilities as the frame bands them: one band each, but static abilities in a row share one (their
     * paragraphs kept), as printed.
     */
    fun bands(rules: String): List<Ability> = of(rules).fold(mutableListOf()) { bands, ability ->
        val last = bands.lastOrNull()
        if (ability.cost == null && last != null && last.cost == null) {
            bands[bands.lastIndex] = Ability(null, last.text + "\n" + ability.text)
        } else {
            bands += ability
        }
        bands
    }

    /** The minus sign cards print in loyalty costs. */
    const val MINUS = '−'

    // A cost at the start of a paragraph: a sign (or none, for 0 and X), the amount, and a colon.
    private val COST = Regex("""^\s*([+−\-–]?)\s*(\d+|X)\s*:""")
}
