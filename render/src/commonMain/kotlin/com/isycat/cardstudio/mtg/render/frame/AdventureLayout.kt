package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.model.CardLayouts
import com.isycat.cardstudio.mtg.render.Box
import com.isycat.cardstudio.mtg.render.CardSize
import kotlin.math.min

/**
 * Where everything sits on the adventure, omen and prepare frames: the title bar, art and type line as on the modern
 * frame, and the text box split in two. One side has the second spell (the adventure on the book's left page, the omen
 * in its box on the left, or the prepared spell in its box on the right): its name and mana cost in the band at the top,
 * its type line in the band under that, and its rules below. The other side has the card's own rules and flavour. Boxes
 * are in card pixels, text sizes fractions of the card's height.
 */
object AdventureLayout {
    private const val H = CardSize.HEIGHT.toDouble()

    /**
     * One frame's boxes: the card's own [rules], with where its lines are centred ([TextBox.middle]; null to centre them
     * in the box); the second spell's [name], [cost], [type] and [spellRules]; the largest both sides' rules are set at,
     * [rulesSize]; and the box the [watermark] fits in, centred on the card's own side.
     */
    class Boxes(
        val rules: Box,
        val name: Box,
        val cost: Box,
        val type: Box,
        val spellRules: Box,
        val rulesSize: Float,
        val rulesMiddle: Float? = null,
        val watermark: Box = RIGHT_WATERMARK,
    )

    private val RIGHT_WATERMARK = Box.of(0.72 - 0.3867 / 2, 0.7681 - 0.2358 / 2, 0.3867, 0.2358)

    /**
     * The adventure's book: printed adventures fill the left page, from under its type band to its foot (Beanstalk Wurm's
     * six lines run from baseline 2104 to 2547), centre the right page's lines on card y 2202 as the modern frame's box
     * does, and set sparse text larger than other two-box cards, lines 92 apart (Virtue of Persistence, Studious First-Year).
     */
    val BOOK =
        Boxes(
            rules = Box.of(0.5267, 0.65, 0.3867, 0.2358),
            rulesMiddle = ((2202.0 / 2814 - 0.65) / 0.2358).toFloat(),
            name = Box.of(0.0814, 0.6391, 0.4, 0.0296),
            cost = Box.of(0.0814, 0.6391, 0.4, 60.0 / 2100),
            type = Box.of(0.0814, 0.6839, 0.4, 0.0296),
            spellRules = Box.of(0.0854, 2038.0 / 2814, 0.3997, 535.0 / 2814),
            rulesSize = (0.0333 * H).toFloat(),
        )

    /**
     * The omen's box, a little taller than the book's left page, and the right box down to the frame. Printed omens set
     * sparse text smaller than adventures, lines 84 apart (Tarkir Dragonstorm's).
     */
    val OMEN =
        Boxes(
            rules = Box.of(0.5267, 1785.0 / 2814, 0.3867, 786.0 / 2814),
            name = Box.of(0.0814, 0.6391, 0.4, 0.0296),
            cost = Box.of(0.0814, 0.6391, 0.4, 60.0 / 2100),
            type = Box.of(0.0814, 1932.0 / 2814, 0.4, 0.0296),
            spellRules = Box.of(0.0854, 0.7358, 0.3997, 488.0 / 2814),
            rulesSize = (0.0306 * H).toFloat(),
        )

    /**
     * The prepare frame: the omen's turned round, the card's own rules on the left and the prepared spell's box on the
     * right. Printed prepare cards set sparse text as large as adventures (Studious First-Year's own side, lines 91 apart).
     */
    val PREPARE =
        Boxes(
            rules = Box.of(0.086, 0.6303, 808.0 / 2010, 0.2875),
            name = Box.of(1042.0 / 2010, 0.6391, 0.4, 0.0296),
            cost = Box.of(1319.0 / 2010, 1798.0 / 2814, 550.0 / 2010, 60.0 / 2100),
            type = Box.of(1042.0 / 2010, 1932.0 / 2814, 0.4, 0.0296),
            spellRules = Box.of(1035.0 / 2010, 2059.0 / 2814, 0.3997, 438.0 / 2814),
            rulesSize = (0.0333 * H).toFloat(),
            watermark = Box.of(0.2853 - 0.3867 / 2, 0.7681 - 0.2358 / 2, 0.3867, 0.2358),
        )

    /** The boxes for [layout], one of [CardLayouts.TWO_SPELLS]. */
    fun of(layout: String) = when (layout) {
        CardLayouts.OMEN -> OMEN
        CardLayouts.PREPARE -> PREPARE
        else -> BOOK
    }

    /**
     * The largest rules size of a split card's halves and a room's doors ([SplitLayout], [RoomLayout]): printed ones keep
     * short text at this size (about 87 px a line) and centre it, rather than growing it to fill the box.
     */
    val RULES_SIZE = (0.0316 * H).toFloat()
    val NAME_SIZE = (0.0296 * H).toFloat()
    val COST_SIZE = (60.0 / 1638 * H).toFloat()
    val TYPE_SIZE = (0.0296 * H).toFloat()

    /**
     * How much larger the card's own side may be set than the spell's: printed two-box cards never set the spell larger
     * than the card's own side (Virtue of Knowledge's comes down to its own side's 83 px a line), and the card's own side
     * at most about a tenth larger than the spell (Bloomvine Regent 77 to 70, Studious First-Year 91 to 83).
     */
    const val SIDES_RATIO = 1.1f

    /** The sizes to set the spell's side and the card's own side at, given the sizes [spell] and [own] each fits at alone. */
    fun sides(spell: Float, own: Float): Pair<Float, Float> {
        val set = min(spell, own)
        return set to min(own, set * SIDES_RATIO)
    }
}
