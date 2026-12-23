package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.render.CardSize
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Rect

/**
 * Which way text is set on the card: [UPRIGHT], or on the card turned on its side, in boxes on the turned card (as wide
 * as the card is tall). [UP] reads up the card, as a room's and a split card's do ([RoomLayout.turn]); [DOWN] reads down
 * it, as an aftermath card's second half does ([AftermathLayout]). A picture on a turned half is turned [degrees] with
 * it (clockwise).
 */
enum class Turn(val degrees: Float) {
    UPRIGHT(0f),
    UP(-RoomLayout.QUARTER),
    DOWN(RoomLayout.QUARTER),
    ;

    /** Turns [c] so what's drawn next in a box on the turned card lands on the card. */
    fun apply(c: Canvas) {
        when (this) {
            UPRIGHT -> Unit
            UP -> RoomLayout.turn(c)
            DOWN -> {
                c.translate(CardSize.WIDTH, 0f)
                c.rotate(RoomLayout.QUARTER)
            }
        }
    }

    /** A box on the turned card, on the card as it's printed. */
    fun toCard(r: Rect): Rect = when (this) {
        UPRIGHT -> r
        UP -> RoomLayout.toCard(r)
        DOWN -> Rect(CardSize.WIDTH - r.bottom, r.left, CardSize.WIDTH - r.top, r.right)
    }
}
