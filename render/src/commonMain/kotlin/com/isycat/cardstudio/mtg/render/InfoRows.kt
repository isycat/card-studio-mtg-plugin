package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.kit.card.CardHitMap
import org.jetbrains.skia.Rect

/** The rows of the collector line's editor, named as the small print says where each is printed ([CardHitMap.Row]). */
object InfoRows {
    const val SET = "set"
    const val LETTER = "info:letter"
    const val NUMBER = "info"
    const val LANGUAGE = "info:language"
    const val ARTIST = "info:artist"
    const val NOTE = "info:note"
    const val LEGAL = "info:legal"
    const val LICENCE = "info:licence"

    internal fun row(name: String, box: Rect) = CardHitMap.Row(name, CardHitMap.Box(box.left, box.top, box.right, box.bottom))
}
