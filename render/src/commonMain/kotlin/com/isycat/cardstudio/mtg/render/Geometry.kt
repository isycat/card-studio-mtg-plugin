package com.isycat.cardstudio.mtg.render

import org.jetbrains.skia.Rect

/** The card's own pixels: the frames are drawn 2010 × 2814, and every position here is in them. */
object CardSize {
    const val WIDTH = 2010f
    const val HEIGHT = 2814f

    val full: Box get() = Box(0f, 0f, WIDTH, HEIGHT)
}

/** A box on the card, in card pixels. */
data class Box(val x: Float, val y: Float, val w: Float, val h: Float) {
    val right: Float get() = x + w
    val bottom: Float get() = y + h
    val centerX: Float get() = x + w / 2
    val centerY: Float get() = y + h / 2

    val rect: Rect get() = Rect.makeXYWH(x, y, w, h)

    fun withRight(right: Float) = copy(w = right - x)

    /** The box with its left edge moved to [left], its right edge kept. */
    fun withLeft(left: Float) = copy(x = left, w = right - left)

    /** Where an empty mana cost would print in this box, which sets a cost at its right: about three symbols' room. */
    fun costRoom(): Box = withLeft(maxOf(x, right - h * COST_ROOM_SYMBOLS))

    /** The box with its top edge moved to [top], its bottom edge kept. */
    fun withTop(top: Float) = copy(y = top, h = bottom - top)

    companion object {
        private const val COST_ROOM_SYMBOLS = 3

        /** A box given as fractions of the card's width and height, as the layout gives them. */
        fun of(x: Double, y: Double, w: Double, h: Double) = Box(
            (x * CardSize.WIDTH).toFloat(),
            (y * CardSize.HEIGHT).toFloat(),
            (w * CardSize.WIDTH).toFloat(),
            (h * CardSize.HEIGHT).toFloat(),
        )

        fun of(rect: Rect) = Box(rect.left, rect.top, rect.width, rect.height)
    }
}
