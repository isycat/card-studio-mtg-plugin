package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.render.Box
import com.isycat.cardstudio.mtg.render.CardSize

/**
 * Where everything sits on the aftermath frame: the card's own spell upright in the top half, as on a normal card, with
 * its name and mana cost in its title bar, its picture, its type line ending in the set symbol and its rules; and the
 * spell cast from the graveyard in the bottom half, turned to read down the card ([Turn.DOWN]), its title bar down the
 * right edge, then its picture, then its type line, and its rules down the left, with no set symbol of its own. The
 * bottom half's text boxes are on the turned card; its picture's box is on the card as it's printed. Text sizes are
 * fractions of the card's height.
 */
object AftermathLayout {
    private const val H = CardSize.HEIGHT.toDouble()
    private const val W = CardSize.WIDTH.toDouble()

    /**
     * The top half's text: a normal card's name, its type line a little smaller, and its rules smaller to sit in its short
     * box, as printed.
     */
    private val TOP_SIZES = SplitLayout.Sizes((0.0381 * H).toFloat(), (0.032 * H).toFloat(), (0.0335 * H).toFloat())

    /** The bottom half's text: its name a split card's half's ([SplitLayout.NAME_SIZE]), its rules a normal card's. */
    private val BOTTOM_SIZES = SplitLayout.Sizes(SplitLayout.NAME_SIZE, (0.032 * H).toFloat(), (0.0362 * H).toFloat())

    /** Where the halves meet, down the card. */
    const val MIDDLE = 1540f

    val TOP = SplitLayout.Half(
        RoomLayout.Door(
            name = Box.of(0.0854, 0.0522, 0.8292, 0.0543),
            cost = Box.of(0.0, 0.0613, 0.9292, 71.0 / 2100),
            rules = Box.of(0.086, 0.4139, 0.828, 0.12),
        ),
        type = Box.of(0.0854, 0.3467, 0.8292, 0.0543),
        art = Box.of(0.076, 0.1124, 0.848, 0.2234),
        what = "Top half",
        turn = Turn.UPRIGHT,
        sizes = TOP_SIZES,
        // The modern frame's, at the end of this half's type line.
        setSymbol = M15Layout.SET_SYMBOL.copy(y = (0.371 * H).toFloat() - M15Layout.SET_SYMBOL.h / 2),
    )

    val BOTTOM = SplitLayout.Half(
        RoomLayout.Door(
            name = down(0.92, 0.5648, 0.48, 0.0543),
            cost = down(0.9074, 0.5039, 0.58, 71.0 / 2100),
            rules = down(0.4494, 0.57, 0.47, 0.2715),
        ),
        type = down(0.5358, 0.5648, 0.48, 0.0543),
        // The frame's window, and a little more under its edges.
        art = Box(1107f, 1580f, 573f, 993f),
        what = "Bottom half",
        turn = Turn.DOWN,
        sizes = BOTTOM_SIZES,
        setSymbol = null,
    )

    /** The card's own spell on top, the spell cast from the graveyard below. */
    val HALVES = SplitLayout.Halves(TOP, BOTTOM, MIDDLE)

    /**
     * A box on the card turned to read down it ([Turn.DOWN]), given as the card maker's turned text boxes are: its corner
     * at [x], [y] on the card (fractions of its width and height), running [w] of the card's width down the card and [h]
     * of its height across it, leftward.
     */
    private fun down(x: Double, y: Double, w: Double, h: Double) =
        Box((y * H).toFloat(), (W - x * W).toFloat(), (w * W).toFloat(), (h * H).toFloat())
}
