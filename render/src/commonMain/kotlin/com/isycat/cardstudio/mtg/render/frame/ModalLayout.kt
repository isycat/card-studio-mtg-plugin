package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.render.Box
import com.isycat.cardstudio.mtg.render.CardSize
import org.jetbrains.skia.Color

/**
 * Where a modal double-faced card's text moves on its frames: the name starts after the face icon's tab, the rules box
 * ends above the tab at the foot of the face, and that tab tells what's on the other face. The back's name and type line
 * are white, on its darker bars; the tab's words are white on the front's dark tab and black on the back's light one.
 */
object ModalLayout {
    private const val H = CardSize.HEIGHT.toDouble()

    val NAME_LEFT = (0.1614 * CardSize.WIDTH).toFloat()

    /** The rules box: the modern frame's, ending above the tab, where printed modal cards end their text. */
    val RULES = M15Layout.RULES.copy(h = M15Layout.RULES.h - 87f)

    /**
     * Printed modal cards centre their rules text as the modern frame does ([M15Layout.RULES_MIDDLE]), on the middle between
     * its first and last baselines, here at card y 2157: this share of the box. The box's foot and the middle are fitted
     * on both faces of three MH3 cards.
     */
    const val RULES_MIDDLE = 0.5309f

    /** The tab: the other face's type at its left, and its cost (or a land's mana ability) at its right. */
    val FLIPSIDE = Box.of(0.068, 0.892, 0.364, 0.0391)
    val FLIPSIDE_TYPE_SIZE = (0.0234 * H).toFloat()
    val FLIPSIDE_TEXT_SIZE = (0.0258 * H).toFloat()

    /** The gap between the tab's type and its text. */
    const val FLIPSIDE_GAP = 24f

    fun flipsideColor(back: Boolean): Int = if (back) Color.BLACK else Color.WHITE
}
