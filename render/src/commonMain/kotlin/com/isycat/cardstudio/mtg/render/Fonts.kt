package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.kit.io.BundledFiles
import com.isycat.cardstudio.kit.platform.ConcurrentMap
import com.isycat.cardstudio.kit.platform.RecentlyUsed
import com.isycat.cardstudio.kit.platform.getOrPut
import com.isycat.cardstudio.kit.platform.locked
import com.isycat.cardstudio.kit.platform.systemTypeface
import org.jetbrains.skia.Data
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontEdging
import org.jetbrains.skia.FontHinting
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.TextLine
import org.jetbrains.skia.Typeface

/**
 * The card fonts, by short names (`belerenb`, `mplantin`), bundled under `mtg/fonts/`: Beleren for names and type lines,
 * Beleren small caps for power/toughness and the artist, Plantin (Plantin MT Pro, kerned as printed cards set it) for rules
 * text, Gotham for the collector line, Matrix for the 2003 frame and Goudy Medieval for the 1997 frame's names.
 */
object Fonts {
    const val BELEREN = "belerenb"
    const val BELEREN_SMALL_CAPS = "belerenbsc"
    const val PLANTIN = "mplantin"
    const val PLANTIN_ITALIC = "mplantini"
    const val GOTHAM = "gothammedium"
    const val GOTHAM_BOLD = "gothambold"
    const val MATRIX = "matrix"
    const val MATRIX_BOLD = "matrixb"
    const val MATRIX_SMALL_CAPS = "matrixbsc"
    const val PLANTIN_SEMIBOLD = "plantinsemibold"
    const val PLANTIN_BOLD = "plantinbold"
    const val GOUDY_MEDIEVAL = "goudymedieval"

    private val FILES =
        mapOf(
            BELEREN to "beleren-b.ttf",
            BELEREN_SMALL_CAPS to "beleren-bsc.ttf",
            PLANTIN to "plantin-pro.ttf",
            PLANTIN_ITALIC to "plantin-pro-i.ttf",
            GOTHAM to "gotham-medium.ttf",
            GOTHAM_BOLD to "gothambold.otf",
            MATRIX to "matrix.ttf",
            MATRIX_BOLD to "matrix-b.ttf",
            MATRIX_SMALL_CAPS to "Matrix Bold Small Caps.ttf",
            PLANTIN_SEMIBOLD to "plantin-semibold.otf",
            PLANTIN_BOLD to "plantin-bold.ttf",
            GOUDY_MEDIEVAL to "goudy-medieval.ttf",
        )

    /** Each font's italic face, where it has one of its own. */
    private val ITALICS = mapOf(PLANTIN to PLANTIN_ITALIC)

    /** How far a face with no italic of its own is slanted for one. */
    private const val FAUX_ITALIC_SKEW = -0.25f

    private class Loaded(val typeface: Typeface?)

    private val typefaces = ConcurrentMap<String, Loaded>()

    /** The bundled font [name], or null when there isn't one. */
    fun typeface(name: String): Typeface? = typefaces.getOrPut(name) {
        val file = FILES[name] ?: return@getOrPut Loaded(null)
        val bytes = BundledFiles.read("mtg/fonts/$file")
        Loaded(bytes?.let { runCatching { FontMgr.default.makeFromData(Data.makeFromBytes(it)) }.getOrNull() })
    }.typeface

    /** A plain serif for a font that isn't there. */
    private val fallback: Typeface by lazy { systemTypeface("Times New Roman", "Liberation Serif", "DejaVu Serif") }

    /** [name] at [size] pixels, in its own italic face when [italic] (or slanted, when it has none). */
    fun font(name: String, size: Float, italic: Boolean = false): Font {
        val italicFace = if (italic) ITALICS[name]?.let(::typeface) else null
        return Font(italicFace ?: typeface(name) ?: fallback, size).apply {
            skewX = if (italic && italicFace == null) FAUX_ITALIC_SKEW else 0f
            edging = FontEdging.ANTI_ALIAS
            hinting = FontHinting.NONE
            isSubpixel = true
            isLinearMetrics = true
        }
    }

    private val lines = RecentlyUsed<String, TextLine>(6000)

    /** [text] shaped in [font] (kerned, with fallback fonts for what it lacks), kept for reuse. */
    fun line(text: String, font: Font): TextLine {
        val key = "${font.typeface?.uniqueId}|${font.size}|${font.skewX}|${font.scaleX}|$text"
        return locked(lines) { lines.getOrPut(key) { TextLine.make(text, font) } }
    }
}
