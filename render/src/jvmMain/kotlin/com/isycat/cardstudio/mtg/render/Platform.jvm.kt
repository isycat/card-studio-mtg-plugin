package com.isycat.cardstudio.mtg.render

import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.Typeface

internal actual fun fallbackTypeface(): Typeface = listOf("Times New Roman", "Liberation Serif", "DejaVu Serif").firstNotNullOfOrNull {
    FontMgr.default.matchFamilyStyle(it, FontStyle.NORMAL)
}
    ?: FontMgr.default.legacyMakeTypeface("", FontStyle.NORMAL)
    ?: Typeface.makeEmpty()
