package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.render.Box
import com.isycat.cardstudio.mtg.render.CardSize

/**
 * Where everything sits on a battle's front, which is printed on its side to read up the card ([Turn.UP]), as a room's
 * is: the title bar across the top with the mana cost at its end, the picture under it, the type line ending in the set
 * symbol, and the rules box across the foot, with the back face's power and toughness at its end and the defence in the
 * shield at its corner. The boxes are on the turned card (as wide as the card is tall); the picture's box is on the card
 * as it's printed. The collector line stays upright along the card's foot. Text sizes are fractions of the card's
 * height.
 */
object BattleLayout {
    private const val H = CardSize.HEIGHT.toDouble()

    val NAME = box(387, 81, 1547, 114)
    val COST = box(0, 100, 1957, 71)
    val TYPE = box(268, 879, 1667, 114)
    val RULES = box(272, 1008, 1661, 414)

    /** The back face's power and toughness, in grey at the rules box's end, the lines beside it ending short of it. */
    val BACK_PT = box(257, 1223, 1689, 43)

    /** The defence, in white in the shield at the rules box's corner (which [BattleFrames.END_SHIFT] moves with the frame). */
    val DEFENSE = box(1929, 1320, 86, 123)

    /** The defence shield, cutting into the rules box's corner: the rules lines beside it end short of it, as printed. */
    val SHIELD = box(1883, 1302, 162, 163)

    /** The set symbol fits in this box, against its right edge and centred on the type bar, which it ends. */
    val SET_SYMBOL = box(1765, 882, 180, 86)

    /** How much lower than the modern frame's the collector line along the card's foot is printed, in card pixels. */
    const val INFO_DROP = 11f

    /** The holo stamp, on the black border at the card's foot. */
    val STAMP = box(103, 657, 93, 186)

    /** The picture, on the card as it's printed: the frame's window between the title bar and the type bar. */
    val ART = Turn.UP.toCard(Box(224f, 276f, 2509f, 862f).rect).let { Box(it.left, it.top, it.width, it.height) }

    val NAME_SIZE = (0.0381 * H).toFloat()
    val COST_SIZE = M15Layout.COST_SIZE
    val TYPE_SIZE = (0.0324 * H).toFloat()
    val RULES_SIZE = (0.0362 * H).toFloat()
    val BACK_PT_SIZE = (0.0291 * H).toFloat()
    val DEFENSE_SIZE = (0.0372 * H).toFloat()

    /**
     * A box on the turned card from the frame's own measures: on a card 2100 wide and 1500 tall, which the turned card
     * is in proportion.
     */
    private fun box(x: Int, y: Int, w: Int, h: Int) = (H / UNITS).let { s ->
        Box((x * s).toFloat(), (y * s).toFloat(), (w * s).toFloat(), (h * s).toFloat())
    }

    private const val UNITS = 2100.0
}
