package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.render.Box
import com.isycat.cardstudio.mtg.render.CardSize

/**
 * Where a class's levels sit on the case frame: down the rules half, from under the title bar to over the type line,
 * each level after the first under a bar with what gaining it costs at the left and its number at the right. Boxes are
 * in card pixels, text sizes fractions of the card's height.
 */
object ClassLayout {
    private const val H = CardSize.HEIGHT.toDouble()
    private const val W = CardSize.WIDTH.toDouble()

    /** The levels share this box, top to bottom, bars and all: as wide as the cases' rules ([CaseLayout.RULES]). */
    val RULES = Box.of(CaseLayout.RULES.x / W, 0.1129, CaseLayout.RULES.w / W, 0.8368 - 0.1129)

    /**
     * The largest the levels' text is set: printed classes set it at this when it fits (Caretaker's Talent), measured, as
     * the cases' is, by how long its lines are.
     */
    val RULES_SIZE = (0.0311 * H).toFloat()

    /**
     * The reminder of how levels are gained, at the top: printed classes set it at this size whatever the levels' size,
     * its first baseline 108 under the box's top and the rule under it at card y 560 (8 printed classes).
     */
    val REMINDER_SIZE = (0.0278 * H).toFloat()
    const val REMINDER_TOP = 53f

    /** How far down its line the section rule's line is drawn (the rule's picture is a line of its own). */
    const val RULE_LINE = 36f

    /** A level's bar: its left, width and height. */
    val BAR_X = (0.5014 * W).toFloat()
    val BAR_WIDTH = (0.422 * W).toFloat()
    val BAR_HEIGHT = (0.0481 * H).toFloat()
    const val BAR = "img/frames/class/header.png"

    /**
     * A bar's cost and level, from the rules' left, this far down the bar, in this width, at these sizes: the level in
     * Plantin bold, its baseline about 93 under the bar's rule and its right edge at card x 1819 (8 printed classes).
     */
    val HEADER_INSET = (0.0145 * H).toFloat()
    val HEADER_WIDTH = (0.3992 * W).toFloat()
    val COST_SIZE = (0.0277 * H).toFloat()
    val LEVEL_SIZE = (0.0272 * H).toFloat()
}
