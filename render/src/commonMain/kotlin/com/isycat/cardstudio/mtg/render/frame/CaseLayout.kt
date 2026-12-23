package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.render.Box
import com.isycat.cardstudio.mtg.render.CardSize

/**
 * Where everything sits on the case frame: the title bar as on the modern frame, the picture down the left half, the
 * rules down the right half with a bar before its To solve and Solved sections, and the type line at the bottom, as on
 * the saga frame. Boxes are in card pixels, text sizes fractions of the card's height.
 */
object CaseLayout {
    private const val H = CardSize.HEIGHT.toDouble()
    private const val W = CardSize.WIDTH.toDouble()

    val ART = Box.of(0.0753, 0.1124, 0.4247, 0.7253)

    /**
     * The rules, inside the frame's column: printed cards keep the text's first line 38 below the column's top and its
     * last 18 above its bottom at the least (Case of the Locked Hothouse), and set lines to within 15 of its right edge
     * (cases and classes alike).
     */
    val RULES = Box.of(0.5093, 394.0 / 2814, 0.4076, 1918.0 / 2814)

    /**
     * The largest the rules are set: printed cards with little text fill the column at it, their lines 99.5 apart (Cases
     * of the Ransacked Lab and the Crimson Pulse). Their font's x-height is taller than ours, so this is the size whose
     * lines are as long as theirs, not as tall.
     */
    val RULES_SIZE = (0.0363 * H).toFloat()

    /**
     * Where printed cases' first and last baselines sit when the room left over spreads their sections apart: about 457
     * and 2288 on most of 8 printed cases, whatever the text's size.
     */
    const val FIRST_BASELINE = 457f
    const val LAST_BASELINE = 2288f

    /** The holo stamp in its notch under the type line: printed cases' oval spans card x 919 to 1091, its foot at y 2661. */
    val STAMP = Box.of(0.438, 2558.0 / 2814, 0.124, 0.0372)

    /** The watermark fits in this box, centred: the rules half's. */
    val WATERMARK =
        Box((RULES.centerX - 0.38 * W / 2).toFloat(), (0.4748 * H - 0.6767 * H / 2).toFloat(), (0.38 * W).toFloat(), (0.6767 * H).toFloat())
}
