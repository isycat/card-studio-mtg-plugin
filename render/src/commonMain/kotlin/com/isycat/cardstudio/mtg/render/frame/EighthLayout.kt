package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.render.Box
import com.isycat.cardstudio.mtg.render.CardSize

/**
 * Where everything sits on the 2003 frame (first printed in Eighth Edition): boxes in card pixels, and text sizes as
 * fractions of the card's height, as [M15Layout] gives the modern frame's.
 */
object EighthLayout {
    private const val H = CardSize.HEIGHT.toDouble()
    private const val W = CardSize.WIDTH.toDouble()

    val ART = Box(180f, 341f, 1656f, 1216f)

    val NAME = Box.of(0.09, 0.0629, 0.824, 0.0429)
    val NAME_SIZE = (0.0429 * H).toFloat()

    /** The mana cost's box: its right edge is where the last symbol ends. */
    val COST = Box(0f, 202f, (0.9147 * W).toFloat(), (65.0 / 2100 * H).toFloat())
    val COST_SIZE = (65.0 / 1638 * H).toFloat()

    val TYPE = Box(205f, 1611f, 1601f, (0.0358 * H).toFloat())
    val TYPE_SIZE = (0.0358 * H).toFloat()

    val RULES = Box(205f, 1779f, 1596f, 729f)
    val RULES_SIZE = (0.0362 * H).toFloat()

    val PT = Box((0.7667 * W).toFloat(), 2514f, (0.1367 * W).toFloat(), (0.0443 * H).toFloat())
    val PT_SIZE = (0.0443 * H).toFloat()

    /** The power/toughness box's picture, over the frame's bottom right corner. */
    val PT_BOX = Box(1461f, 2481f, 414f, 218f)

    /** The set symbol fits in this box, against its right edge and centred on its middle. */
    val SET_SYMBOL = Box.of(0.9079 - 0.12, 0.5886 - 0.0391 / 2, 0.12, 0.0391)

    /** The watermark fits in this box, centred. */
    val WATERMARK = Box.of(0.5 - 0.75 / 2, 0.7605 - 0.2305 / 2, 0.75, 0.2305)

    /**
     * The small print on the frame under the rules box, at its left: the artist's brush and name in Matrix Bold, and under
     * them the legal line and the collector number in Plantin. Its right end stops short of the power/toughness box.
     */
    val ARTIST = Box(150f, 2566f, (0.8107 * W).toFloat(), (0.0248 * H).toFloat())
    val ARTIST_SIZE = (0.0248 * H).toFloat()
    val LEGAL = Box(150f, 2631f, (0.8107 * W).toFloat(), (0.0153 * H).toFloat())
    val LEGAL_SIZE = (0.0153 * H).toFloat()
    const val INFO_PT_RIGHT = 1436f
}
