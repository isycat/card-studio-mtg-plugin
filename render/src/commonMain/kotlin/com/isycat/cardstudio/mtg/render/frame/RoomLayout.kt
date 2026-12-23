package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.render.Box
import com.isycat.cardstudio.mtg.render.CardSize
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Rect

/**
 * Where everything sits on the room frame, which is printed on its side: turned a quarter clockwise, the left door's
 * name, cost and rules are on the left and the right door's on the right, with one picture across both, the shared type
 * line under it and the room's reminder under that. The boxes here are on the turned card (as wide as the card is tall),
 * [turn] draws onto the card from there and [toCard] maps a box back. Text sizes are fractions of the card's height.
 */
object RoomLayout {
    private const val H = CardSize.HEIGHT.toDouble()
    private const val W = CardSize.WIDTH.toDouble()

    /** One door's name and mana cost (in the bar along its top) and its rules. */
    class Door(val name: Box, val cost: Box, val rules: Box)

    val LEFT = Door(
        name = turned(105.0 / 2010, 0.8943, 0.5367, 0.0543),
        cost = turned(130.0 / 2010, 0.8943, 0.5367, 71.0 / 2100),
        rules = rules(1054.0 / 1500, 0.8896, 776.0 / 1500, 372.0 / 2100),
    )
    val RIGHT = Door(
        name = turned(105.0 / 2010, 0.4381, 0.5367, 0.0543),
        cost = turned(130.0 / 2010, 0.4381, 0.5367, 71.0 / 2100),
        rules = rules(1054.0 / 1500, 0.4334, 776.0 / 1500, 372.0 / 2100),
    )

    /** The type line across both doors: the left door's type at its start, the right door's at its end. */
    val TYPE = turned(0.55, 0.8943, 1762.0 / 1500, 0.0286)

    /** The room's reminder, centred under the type line. */
    val REMINDER = turned(916.0 / 1500, 1868.0 / 2100, 1734.0 / 1500, 110.0 / 2100)

    /** A door's name: a little smaller than a normal card's, as a split card's half's is ([SplitLayout.NAME_SIZE]). */
    val NAME_SIZE = (0.0362 * H).toFloat()
    val COST_SIZE = (71.0 / 1638 * H).toFloat()

    /** The type line in its dark bar, smaller than a split card's half's ([SplitLayout.TYPE_SIZE]) as printed. */
    val TYPE_SIZE = (0.024 * H).toFloat()

    /** Each door's largest rules size: a two-box card's ([AdventureLayout.RULES_SIZE]). */
    val RULES_SIZE = AdventureLayout.RULES_SIZE

    /** The room's reminder: a little smaller than a normal card's rules, as printed. */
    val REMINDER_SIZE = (0.0341 * H).toFloat()

    /**
     * The set symbol fits in this box, against its right edge and centred on the type bar, which it ends: about half
     * the bar's height, as printed, and no wider than the modern frame's.
     */
    val SET_SYMBOL = Box(2640f - 0.1f * W.toFloat(), 1142f - 0.0186f * H.toFloat() / 2, 0.1f * W.toFloat(), 0.0186f * H.toFloat())

    /** On the card as it's printed (not turned): the picture, and the holo stamp at the bottom. */
    val ART = Box(276f, 133f, 1115f, 2428f)
    val STAMP = Box(883f, 2558f, 240f, 107f)

    /** Turns [c] so what's drawn next in the turned boxes lands on the card. */
    fun turn(c: Canvas) {
        c.translate(0f, CardSize.HEIGHT)
        c.rotate(-QUARTER)
    }

    /** A box on the turned card, on the card as it's printed. */
    fun toCard(r: Rect): Rect = Rect(r.top, CardSize.HEIGHT - r.right, r.bottom, CardSize.HEIGHT - r.left)

    /**
     * A door's (or a split card's half's) rules box, given as [turned] takes it: printed rules run from [RULES_BACK]
     * before that box to [RULES_ON] past it, nearer the edges of the frame's text box (Walk-In Closet, Wear // Tear).
     */
    fun rules(x: Double, y: Double, w: Double, h: Double) =
        turned(x, y, w, h).let { Box(it.x - RULES_BACK, it.y, it.w + RULES_BACK + RULES_ON, it.h) }

    /**
     * A box on the turned card, given as the card maker's turned text boxes are: its corner at [x], [y] on the card
     * (fractions of its width and height), running [w] of the card's width up the card and [h] of its height across it.
     */
    fun turned(x: Double, y: Double, w: Double, h: Double) =
        Box((H - y * H).toFloat(), (x * W).toFloat(), (w * W).toFloat(), (h * H).toFloat())

    // How much further back than the frame's box printed rules start on the turned card, and further on they can end, in
    // pixels.
    private const val RULES_BACK = 11f
    private const val RULES_ON = 22f

    /** A quarter turn, in degrees. */
    const val QUARTER = 90f
}
