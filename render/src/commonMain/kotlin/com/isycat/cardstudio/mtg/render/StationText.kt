package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.kit.pictures.drawPart
import com.isycat.cardstudio.mtg.model.StationThresholds
import com.isycat.cardstudio.mtg.render.frame.M15Layout
import com.isycat.cardstudio.mtg.render.frame.Piece
import com.isycat.cardstudio.mtg.render.frame.StationLayout
import com.isycat.cardstudio.mtg.render.frame.TextBox
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Color
import org.jetbrains.skia.Image
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * A station card's text as its frame sets it: what the card always has at the top of the text box, then each threshold
 * in a tinted band under it with its charge in a badge on the frame's left edge, centred on the band, and the card's
 * power/toughness in a box at the last band's right. The bands rise from the box's bottom, each as tall as its text
 * needs, and the text above them starts at the box's top. Every text is set at one size, the largest at which they all
 * fit.
 */
class StationText(private val pack: AssetPack) {
    /** One threshold's band, from [top] to [bottom], its [badge] (`3+`) and its abilities laid out in it. */
    class Band(val badge: String, val top: Float, val bottom: Float, val laid: TextBox.Laid) {
        val center: Float get() = (top + bottom) / 2
    }

    /** The text above the thresholds laid out, and the thresholds in their bands. */
    class Laid(val intro: TextBox.Laid?, val bands: List<Band>) {
        /** The box the thresholds' text covers. */
        val bounds: Rect? get() = bands.mapNotNull { it.laid.bounds }.reduceOrNull(TextBox::union)

        /** The box the bands cover. */
        val bandBounds: Rect? get() = bands.takeIf { it.isNotEmpty() }?.let {
            Rect(StationLayout.BANDS_X, it.first().top, StationLayout.BANDS_X + StationLayout.BANDS_WIDTH, it.last().bottom)
        }
    }

    /**
     * [station] laid out from [size] down, in boxes styled by [style], with its pieces from [pieces]; the last band's text
     * stops at [lastRight]. Everything is set at the largest size, from [size] down, at which it all fits; a last threshold
     * that would leave one word on a line of its own is set up to a tenth smaller to bring it back (Evendo, Waking Haven).
     */
    fun layout(
        station: StationThresholds.Station,
        size: Float,
        lastRight: Float,
        style: (TextBox) -> TextBox,
        pieces: (String) -> List<Piece>,
    ): Laid {
        val introPieces = station.intro.ifBlank { null }?.let(pieces)
        val thresholds = station.thresholds.map { it.badge to pieces(it.text) }
        // The first layout that fits, and its size. At each size the last band's text keeps clear of the holo stamp if
        // it can, and a last line short of the stamp comes down nearer the box's foot if it must (Kavaron, Memorial
        // World's four lines).
        var fit: Pair<Laid, Float>? = null
        var s = size
        while (true) {
            val (laid, fits) = layoutAt(Setting(s, lastRight, style, StationLayout.STAMP_CLEARANCE), introPieces, thresholds)
                .takeIf { it.second } ?: layoutAt(Setting(s, lastRight, style, StationLayout.TIGHT_CLEARANCE), introPieces, thresholds)
            if (fits && !widowed(laid)) return laid
            if (fits && fit == null) fit = laid to s
            val floor = fit?.let { it.second * WIDOW_SHRINK } ?: 1f
            if (s <= floor) return fit?.first ?: laid
            s -= 1f
        }
    }

    /**
     * How one layout is set: at size [s], styled by [style], the last band's text stopping at [lastRight] and ending
     * [clearance] over the box's foot.
     */
    private class Setting(val s: Float, val lastRight: Float, val style: (TextBox) -> TextBox, val clearance: Float)

    /**
     * Everything set as [at] says, and whether it fits: the bands from the box's bottom up, each as tall as its text
     * needs, and the text above them in the space left over them.
     */
    private fun layoutAt(at: Setting, introPieces: List<Piece>?, thresholds: List<Pair<String, List<Piece>>>): Pair<Laid, Boolean> {
        val s = at.s
        val area = StationLayout.TEXT_AREA
        var bottom = area.bottom
        val bands = thresholds.indices.reversed().map { i ->
            band(thresholds[i], bottom, at, last = i == thresholds.lastIndex).also { bottom = it.top }
        }.reversed()
        val intro = introPieces?.let { intro(it, s, bands.firstOrNull()?.top ?: area.bottom, at.style) }
        // Only a last line short of the holo stamp comes down nearer the foot than the stamp allows.
        val clear = at.clearance >= StationLayout.STAMP_CLEARANCE ||
            bands.lastOrNull()?.let { lastLineRight(it.laid) <= M15Layout.STAMP.left } != false
        val fits = clear && (intro?.size ?: s) >= s && bands.all { it.laid.size >= s } && (bands.firstOrNull()?.top ?: area.y) >= area.y
        return Laid(intro, bands) to fits
    }

    // Where [laid]'s last line ends.
    private fun lastLineRight(laid: TextBox.Laid): Float {
        val texts = laid.items.filterIsInstance<TextBox.Item.Text>()
        val last = texts.maxOfOrNull { it.baseline } ?: return 0f
        return laid.items.filter { it.bounds.top > last - laid.size }.maxOfOrNull { it.bounds.right } ?: 0f
    }

    /**
     * A band ending at [bottom] with [threshold]'s badge and abilities in it, set as [at] says. A band between others is
     * as tall as its text with [StationLayout.PADDING] over and under it, and its text centred. The [last] band's text
     * starts [StationLayout.LAST_TOP] under its top and ends the setting's clearance over its bottom; one line is centred
     * in a band of [StationLayout.LAST_BAND], a little high, clear of the holo stamp.
     */
    private fun band(threshold: Pair<String, List<Piece>>, bottom: Float, at: Setting, last: Boolean): Band {
        val (badge, part) = threshold
        val (s, style) = at.s to at.style
        val width = (if (last) at.lastRight else StationLayout.TEXT_RIGHT) - StationLayout.TEXT_X
        val text = Bands.textHeight(part, width, s)
        val pad = StationLayout.PADDING * s
        if (!last) {
            val top = bottom - maxOf(StationLayout.BAND, text + 2 * pad)
            return Band(badge, top, bottom, style(TextBox(Box(StationLayout.TEXT_X, top, width, bottom - top), s)).layout(part))
        }
        // From the first baseline to the last, as [Bands.textHeight] counts it.
        val span = text - s
        val tall = StationLayout.LAST_TOP * s + span + at.clearance
        if (tall > StationLayout.LAST_BAND) {
            val top = bottom - tall
            val textTop = top + (StationLayout.LAST_TOP - TextBox.BASELINE) * s
            val box = Box(StationLayout.TEXT_X, textTop, width, bottom - textTop)
            return Band(badge, top, bottom, style(TextBox(box, s, verticalCenter = false)).layout(part))
        }
        val top = bottom - StationLayout.LAST_BAND
        // The text keeps its foot's more room under it than over it.
        val cut = maxOf(0f, 2 * (pad + StationLayout.FOOT) - (bottom - top - text))
        return Band(badge, top, bottom, style(TextBox(Box(StationLayout.TEXT_X, top, width, bottom - top - cut), s)).layout(part))
    }

    /**
     * The text above the bands at size [s], from the box's top down to [StationLayout.GAP] over the first band's [bandTop]:
     * centred in that space, from its capitals' top to its descenders, but no further down than
     * [StationLayout.INTRO_PADDING] (a card with little text keeps it high, as Uthros, Titanic Godcore does).
     */
    private fun intro(pieces: List<Piece>, s: Float, bandTop: Float, style: (TextBox) -> TextBox): TextBox.Laid {
        val top = StationLayout.TEXT_TOP
        val area = StationLayout.TEXT_AREA
        fun at(pad: Float, bottom: Float) =
            style(TextBox(area.copy(y = top + pad, h = bottom - top - pad), s, verticalCenter = false)).layout(pieces)
        val tight = at(StationLayout.INTRO_PADDING_MIN, bandTop - StationLayout.GAP * s)
        val baselines = tight.items.filterIsInstance<TextBox.Item.Text>().map { it.baseline }
        if (tight.size < s || baselines.isEmpty()) return tight
        val block = baselines.max() - baselines.min() + (TextBox.BASELINE + DESCENT) * s
        val pad = ((bandTop - top - block) / 2).coerceIn(StationLayout.INTRO_PADDING_MIN, StationLayout.INTRO_PADDING)
        return at(pad, area.bottom)
    }

    // Whether the last threshold's text ends with one word, and nothing else, on a line of its own (a band over others
    // keeps one: Dawnsire, Sunstar Dreadnought).
    private fun widowed(laid: Laid): Boolean = laid.bands.lastOrNull()?.let { widowed(it.laid) } ?: false

    private fun widowed(laid: TextBox.Laid): Boolean {
        val items = laid.items
        val baselines = items.filterIsInstance<TextBox.Item.Text>().map { it.baseline }.distinct().sorted()
        if (baselines.size < 2) return false
        val above = baselines[baselines.size - 2]
        return items.count { it.bounds.top > above } == 1
    }

    /**
     * The bands over the frame's see-through text box, each darkening what's under it by [shade] (red, green and blue
     * factors): the first band by it, the last of two or more by it twice over, those between in proportion.
     */
    fun drawBands(c: Canvas, laid: Laid, shade: FloatArray) {
        val n = laid.bands.size
        laid.bands.forEachIndexed { i, band ->
            val times = 1f + if (n > 1) i.toFloat() / (n - 1) else 0f
            val (r, g, b) = shade.map { (it.toDouble().pow(times.toDouble()) * OPAQUE).roundToInt() }
            val paint = Paint().apply {
                color = Color.makeRGB(r, g, b)
                blendMode = BlendMode.MULTIPLY
            }
            c.drawRect(Rect(StationLayout.BANDS_X, band.top, StationLayout.BANDS_X + StationLayout.BANDS_WIDTH, band.bottom), paint)
        }
    }

    /** The badges, from [src], one centred on each band. */
    fun drawBadges(c: Canvas, laid: Laid, src: String) {
        val image = pack.image(src) ?: return
        laid.bands.forEach { band -> draw(c, image, badgeRect(band)) }
    }

    /** The box the badges cover. */
    fun badgeBounds(laid: Laid): Rect? = laid.bands.map(::badgeRect).reduceOrNull(TextBox::union)

    /** Each threshold's charge in its badge, in white small capitals. */
    fun drawCharges(c: Canvas, laid: Laid, color: Int = Color.WHITE) {
        val font = Fonts.font(Fonts.BELEREN_SMALL_CAPS, StationLayout.BADGE_TEXT_SIZE)
        val paint = Paint().apply { this.color = color }
        laid.bands.forEach { band ->
            val line = Fonts.line(band.badge, font)
            val r = badgeRect(band)
            c.drawTextLine(line, r.left + r.width / 2 - line.width / 2, band.center + FIGURE_MIDDLE * StationLayout.BADGE_TEXT_SIZE, paint)
        }
    }

    /** The power/toughness box at the last band's right, or null without bands. */
    fun ptRect(laid: Laid): Rect? = laid.bands.lastOrNull()?.let { band ->
        Rect.makeXYWH(StationLayout.PT_X, band.center - StationLayout.PT_HEIGHT / 2, StationLayout.PT_WIDTH, StationLayout.PT_HEIGHT)
    }

    /** The power/toughness box's picture, from [src]. */
    fun drawPtBox(c: Canvas, laid: Laid, src: String) {
        val image = pack.image(src) ?: return
        ptRect(laid)?.let { draw(c, image, it) }
    }

    private fun badgeRect(band: Band) = Rect.makeXYWH(
        StationLayout.BADGE_X,
        band.center - StationLayout.BADGE_SIZE / 2,
        StationLayout.BADGE_SIZE,
        StationLayout.BADGE_SIZE,
    )

    private fun draw(c: Canvas, image: Image, r: Rect) =
        c.drawPart(image, Rect.makeWH(image.width.toFloat(), image.height.toFloat()), r, FrameCompositor.SAMPLING, null)

    private companion object {
        // The figures' middle is about a third of their size above the baseline.
        const val FIGURE_MIDDLE = 0.35f
        const val OPAQUE = 255

        // How far the descenders reach under the baseline, as a share of the size.
        const val DESCENT = 0.25f

        // The most the text is set smaller, as a share of the size it first fits at, to keep a word off its own line.
        const val WIDOW_SHRINK = 0.9f
    }
}
