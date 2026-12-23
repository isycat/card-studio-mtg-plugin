package com.isycat.cardstudio.mtg.render

import org.jetbrains.skia.Typeface

/** A plain serif for a font that isn't there: the system's Times New Roman or its nearest match, or the web app's own. */
internal expect fun fallbackTypeface(): Typeface
