package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.render.Box
import com.isycat.cardstudio.mtg.render.CardSize

/**
 * Where everything sits on the station frame (spacecraft and planets): the title bar and type line as on the modern
 * frame, the picture in its window and carried on under the rest of the card, and the see-through text box with what the
 * card always has at the top and each threshold in a tinted band under it, its charge in a round badge on the frame's
 * left edge. The last band holds the power/toughness at its right. Boxes are in card pixels, text sizes fractions of the
 * card's height.
 */
object StationLayout {
    private const val H = CardSize.HEIGHT.toDouble()

    /** The art window: the picture covers it from its top, as printed (a Scryfall art crop is exactly this). */
    val WINDOW = Box(158f, 322f, 1692f, 1235f)

    /** The text box: what the card always has starts at its top, the bands rise from its bottom. */
    val TEXT_AREA = Box(175f, 1775f, 1660f, 821f)

    /**
     * The bands, side to side. One between others is as tall as its text needs, with [PADDING] over and under it, and no
     * less than [BAND] (Lumen-Class Frigate's one line). The last one's text starts [LAST_TOP] under its top and ends
     * [STAMP_CLEARANCE] over the box's foot, clear of the holo stamp, or [TIGHT_CLEARANCE] when there's no room for that;
     * one line of it is centred, a little high, in [LAST_BAND] (Evendo, Waking Haven).
     */
    const val BANDS_X = 148f
    const val BANDS_WIDTH = 1714f
    const val BAND = 225f
    const val LAST_BAND = 244f

    /** The space kept around a band's text, as a share of the text size. */
    const val PADDING = 0.44f

    /** The last band's first baseline under its top, as a share of the text size, and its last one's over its bottom. */
    const val LAST_TOP = 1.25f
    const val STAMP_CLEARANCE = 85f
    const val TIGHT_CLEARANCE = 40f

    /** What one line in the last band keeps under it beyond [PADDING], clear of the holo stamp (Extinguisher Battleship). */
    const val FOOT = 24f

    /** The space kept between the text over the bands and the first band, as a share of the text size. */
    const val GAP = 0.25f

    /**
     * The text box's top, under the type line, and how far the text over the bands keeps from it, its capitals' top: at
     * least [INTRO_PADDING_MIN], and at most [INTRO_PADDING] however much room it has.
     */
    const val TEXT_TOP = 1765f
    const val INTRO_PADDING_MIN = 12f
    const val INTRO_PADDING = 40f

    /**
     * A band's text: its left and right (short of the power/toughness box in the last band when there is one). A
     * spacecraft's last band keeps its text about as narrow as one with power/toughness even when the card has none (The
     * Eternity Elevator breaks a line at x 1559 that a planet's width would have taken on); a planet's runs to the edge.
     */
    const val TEXT_X = 233f
    const val TEXT_RIGHT = 1835f
    const val PT_TEXT_RIGHT = 1567f
    const val SPACECRAFT_TEXT_RIGHT = 1625f

    /** The largest the text is set: printed cards with little text use it (The Eternity Elevator, Uthros). */
    val TEXT_SIZE = (0.0322 * H).toFloat()

    /** The badge with a threshold's charge, centred down its band, and the charge's size in it. */
    const val BADGE_X = 54f
    const val BADGE_SIZE = 162f
    val BADGE_TEXT_SIZE = (0.0245 * H).toFloat()

    /** The power/toughness box at the last band's right, centred down it, and its text's size. */
    const val PT_X = 1596f
    const val PT_WIDTH = 306f
    const val PT_HEIGHT = 148f
    val PT_TEXT_SIZE = (0.032 * H).toFloat()
}
