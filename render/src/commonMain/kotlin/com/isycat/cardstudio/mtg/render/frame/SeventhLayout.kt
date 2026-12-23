package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.render.Box
import com.isycat.cardstudio.mtg.render.CardSize

/**
 * Where everything sits on the 1997 frame (from Mirage to Seventh Edition): boxes in card pixels, and text sizes as
 * fractions of the card's height, as [M15Layout] gives the modern frame's. The name, type line and power/toughness are
 * set straight on the frame, in white with a shadow ([SHADOW]).
 */
object SeventhLayout {
    private const val H = CardSize.HEIGHT.toDouble()
    private const val W = CardSize.WIDTH.toDouble()

    val ART = Box.of(0.12, 0.0991, 0.7667, 0.4429)

    val NAME = Box.of(0.1134, 0.0481, 0.7734, 0.041)
    val NAME_SIZE = (0.041 * H).toFloat()

    /** The mana cost's box: its right edge is where the last symbol ends. */
    val COST = Box.of(0.1067, 0.0539, 0.8174, 72.0 / 2100)
    val COST_SIZE = (72.0 / 1638 * H).toFloat()

    val TYPE = Box.of(0.1074, 0.5486, 0.7852, 0.0543)
    val TYPE_SIZE = (0.032 * H).toFloat()

    val RULES = Box.of(0.128, 0.6067, 0.744, 0.2724)
    val RULES_SIZE = (0.0358 * H).toFloat()

    val PT = Box.of(0.8074, 0.9043, 0.1367, 0.0429)
    val PT_SIZE = (0.0429 * H).toFloat()

    /** The set symbol fits in this box, against its right edge and centred on its middle. */
    val SET_SYMBOL = Box.of(0.9 - 0.12, 0.5739 - 0.0372 / 2, 0.12, 0.0372)

    /** The watermark fits in this box, centred on the rules box. */
    val WATERMARK = Box.of(0.5 - 0.64 / 2, 0.7429 - 0.24 / 2, 0.64, 0.24)

    /** The white text's shadow, down and to the right. */
    val SHADOW = shadow(0.002, 0.0015)

    /**
     * The small print, centred on the frame's foot under the rules box: the artist (`Illus. …`) level with the
     * power/toughness, and under it the legal line and the collector number, in white with smaller shadows. With a
     * power/toughness, both end short of it ([INFO_PT_RIGHT]) and start as far in from the left, to stay centred.
     */
    val ARTIST = Box.of(0.1, 0.9077, 0.8, 0.0267)
    val ARTIST_SIZE = (0.0267 * H).toFloat()
    val ARTIST_SHADOW = shadow(0.0021, 0.0015)
    val LEGAL = Box.of(0.1, 0.9333, 0.8, 0.0172)
    val LEGAL_SIZE = (0.0172 * H).toFloat()
    val LEGAL_SHADOW = shadow(0.0014, 0.001)

    val INFO_PT_RIGHT = PT.x - 0.02f * CardSize.WIDTH

    /** What the artist's name follows. */
    const val ILLUSTRATOR = "Illus."

    // A shadow [dx] of the card's width to the right and [dy] of its height down.
    private fun shadow(dx: Double, dy: Double) = TextBox.Shadow((dx * W).toFloat(), (dy * H).toFloat())
}
