package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.render.Box
import com.isycat.cardstudio.mtg.render.CardSize

/**
 * Where everything sits on the 1993 frame (Alpha to Unlimited): boxes in card pixels, and text sizes as fractions of the
 * card's height, as [M15Layout] gives the modern frame's. The name, type line, power/toughness and artist are set
 * straight on the frame in grey ([TEXT]) with a shadow, and the rules text is large.
 */
object OriginalLayout {
    private const val H = CardSize.HEIGHT.toDouble()
    private const val W = CardSize.WIDTH.toDouble()

    val ART = Box.of(0.116, 0.1043, 0.7654, 0.441)

    val NAME = Box.of(0.07, 0.05, 0.8667, 0.0429)
    val NAME_SIZE = (0.0429 * H).toFloat()

    /** The mana cost's box: its right edge is where the last symbol ends. */
    val COST = Box.of(0.07, 0.0572, 0.8467, 74.0 / 2100)
    val COST_SIZE = (74.0 / 1638 * H).toFloat()

    val TYPE = Box.of(0.1, 0.5586, 0.8, 0.0334)
    val TYPE_SIZE = (0.0334 * H).toFloat()

    val RULES = Box.of(0.15, 0.6048, 0.7, 0.2762)
    val RULES_SIZE = (0.0477 * H).toFloat()

    val PT = Box.of(0.8, 0.8972, 0.16, 0.0415)
    val PT_SIZE = (0.0415 * H).toFloat()

    /** The set symbol fits in this box, against its right edge and centred on its middle. */
    val SET_SYMBOL = Box.of(0.8914 - 0.12, 0.5758 - 0.0353 / 2, 0.12, 0.0353)

    /** The watermark fits in this box, centred on the rules box. */
    val WATERMARK = Box.of(0.5 - 0.64 / 2, 0.7429 - 0.24 / 2, 0.64, 0.24)

    /** The grey the frame's text is printed in. */
    const val TEXT = 0xFFABABAB.toInt()
    val SHADOW = shadow(0.0021, 0.0015)

    /** The artist (`Illus. …`) at the left of the frame's foot, with a deeper shadow. */
    val ARTIST = Box.of(0.1, 0.9, 0.7334, 0.0334)
    val ARTIST_SIZE = (0.0334 * H).toFloat()
    val ARTIST_SHADOW = shadow(0.0027, 0.002)

    /** A legal line and number, when the card gives them (the first sets printed neither), under the artist. */
    val LEGAL = Box.of(0.1, 0.9362, 0.7334, 0.0172)
    val LEGAL_SIZE = (0.0172 * H).toFloat()
    val LEGAL_SHADOW = shadow(0.0014, 0.001)

    // A shadow [dx] of the card's width to the right and [dy] of its height down.
    private fun shadow(dx: Double, dy: Double) = TextBox.Shadow((dx * W).toFloat(), (dy * H).toFloat())
}
