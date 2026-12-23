package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.render.Box
import com.isycat.cardstudio.mtg.render.CardSize

/**
 * Where a double-faced card's text moves on its frames: the front's name starts after the face icon, the back's ends
 * before it, and the front prints the back's power and toughness in grey at the foot of its rules box.
 */
object TransformLayout {
    private const val H = CardSize.HEIGHT.toDouble()

    val FRONT_NAME_LEFT = (0.16 * CardSize.WIDTH).toFloat()
    val BACK_NAME_RIGHT = ((0.0854 + 0.7547) * CardSize.WIDTH).toFloat()

    /** The back's power and toughness on the front, right-aligned. */
    val BACK_PT = Box.of(0.086, 0.842, 0.838, 0.0362)
    val BACK_PT_SIZE = (0.0291 * H).toFloat()
    const val BACK_PT_COLOR = 0xFF666666.toInt()
}
