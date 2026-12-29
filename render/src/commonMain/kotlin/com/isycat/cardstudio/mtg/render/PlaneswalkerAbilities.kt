package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.kit.pictures.drawPart
import com.isycat.cardstudio.mtg.model.LoyaltyAbilities
import com.isycat.cardstudio.mtg.model.LoyaltyAbilities.Ability
import com.isycat.cardstudio.mtg.render.frame.Piece
import com.isycat.cardstudio.mtg.render.frame.PlaneswalkerFrames
import com.isycat.cardstudio.mtg.render.frame.PlaneswalkerLayout
import com.isycat.cardstudio.mtg.render.frame.TextBox
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Color
import org.jetbrains.skia.ColorFilter
import org.jetbrains.skia.ColorMatrix
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.TextLine

/**
 * A planeswalker's abilities as its frame sets them: one band each across the ability area, shaded light and dark in turn
 * over the art, every ability's text at one size and centred in its band, and a loyalty cost in a badge at the band's
 * left, centred on it. The bands share the area as [Bands] stacks them.
 */
class PlaneswalkerAbilities(private val pack: AssetPack) {
    /**
     * One ability's band: from [top] to [bottom] in card pixels, with its text laid out in it, and its badge on the
     * text's [center] (the band's middle, unless the loyalty shield keeps the text higher).
     */
    class Band(val ability: Ability, val top: Float, val bottom: Float, val laid: TextBox.Laid) {
        val center: Float get() = if (laid.items.isEmpty()) (top + bottom) / 2 else laid.textMiddle
    }

    /** The abilities laid out at [size], in their bands from the top of the frame's ability area ([boxes]). */
    class Laid(val size: Float, val bands: List<Band>, val boxes: PlaneswalkerLayout.Boxes = PlaneswalkerLayout.REGULAR) {
        /** The box the abilities' text covers. */
        val bounds: Rect? get() = bands.mapNotNull { it.laid.bounds }.reduceOrNull(TextBox::union)
    }

    /**
     * [abilities] laid out from [size] down until they fit the area (the [boxes]' frame's), in boxes styled by [style] (the
     * card's text style for the rules), with their pieces from [pieces]. The last band's lines keep clear of the loyalty
     * shield as printed cards' do: one that reaches over it has its baseline no lower than the shield's top, and the text
     * sits as low as that lets it; when that leaves the last band's text too little room, every band's text is set
     * smaller, so they stay one size.
     */
    fun layout(
        abilities: List<Ability>,
        size: Float,
        style: (TextBox) -> TextBox,
        boxes: PlaneswalkerLayout.Boxes = PlaneswalkerLayout.REGULAR,
        pieces: (Ability) -> List<Piece>,
    ): Laid {
        val area = boxes.abilities
        val parts = abilities.map(pieces)
        var start = size
        while (true) {
            val fit = Bands.fit(abilities.size, start, area.h, PlaneswalkerLayout.BAND_PADDING) { i, s ->
                Bands.textHeight(parts[i], widthOf(abilities[i]), s)
            }
            var top = area.y
            val bands = abilities.mapIndexed { i, ability ->
                val bottom = top + fit.heights[i]
                val box = Box(leftOf(ability), top, widthOf(ability), bottom - top)
                val shield = if (i == abilities.lastIndex) shieldIn(box, fit.size) else null
                Band(ability, top, bottom, style(TextBox(box, fit.size, stamp = shield)).layout(parts[i])).also { top = bottom }
            }
            if (bands.isEmpty() || bands.last().laid.size >= fit.size || fit.size <= 1f) return Laid(fit.size, bands, boxes)
            start = fit.size - 1f
        }
    }

    // The loyalty shield, as the part of the bottom band's box that lines set at size [s] keep clear of: only their
    // descenders may reach below its top.
    private fun shieldIn(box: Box, s: Float) = PlaneswalkerLayout.SHIELD.let {
        TextBox.Stamp(it.x, it.right, box.bottom - it.y - (1 - TextBox.BASELINE) * s)
    }

    private fun widthOf(ability: Ability) = PlaneswalkerLayout.ABILITY_RIGHT - leftOf(ability)

    private fun leftOf(ability: Ability) = if (ability.cost == null) PlaneswalkerLayout.STATIC_LEFT else PlaneswalkerLayout.ABILITY_LEFT

    /**
     * The bands' shading over the art: light and dark in turn from the top, torn where they meet, the first running up
     * under the type line and the last down to the frame, all cut to the ability area's shape.
     */
    fun drawBands(c: Canvas, laid: Laid) {
        val full = CardSize.full.rect
        val mask = pack.image(if (laid.boxes.tall) PlaneswalkerFrames.TALL_TEXT_MASK else PlaneswalkerFrames.TEXT_MASK) ?: return
        val n = c.saveLayer(full, null)
        val area = laid.boxes.abilities
        val bands = laid.bands.ifEmpty { listOf(null) }
        val edges = bands.indices.map { i -> if (i == bands.lastIndex) CardSize.HEIGHT else bands[i]!!.bottom }
        bands.indices.forEach { i ->
            val top = if (i == 0) 0f else edges[i - 1]
            val color = if (i % 2 == 0) PlaneswalkerLayout.LIGHT else PlaneswalkerLayout.DARK
            c.drawRect(Rect(area.x, top, area.right, edges[i]), Paint().apply { this.color = color })
        }
        // Each torn edge replaces the bands' shading where it runs, in their colours.
        edges.dropLast(1).forEachIndexed { i, bottom ->
            val edge =
                pack.image(if (i % 2 == 0) PlaneswalkerFrames.LIGHT_TO_DARK else PlaneswalkerFrames.DARK_TO_LIGHT) ?: return@forEachIndexed
            val h = PlaneswalkerLayout.BAND_EDGE
            c.drawPart(
                edge,
                Rect.makeWH(edge.width.toFloat(), edge.height.toFloat()),
                Rect(
                    area.x,
                    bottom - h / 2,
                    area.right,
                    bottom + h / 2,
                ),
                FrameCompositor.SAMPLING,
                Paint().apply {
                    blendMode = BlendMode.SRC
                    colorFilter = TEAR
                },
            )
        }
        c.drawPart(
            mask,
            Rect.makeWH(mask.width.toFloat(), mask.height.toFloat()),
            full,
            FrameCompositor.SAMPLING,
            Paint().apply {
                blendMode =
                    BlendMode.DST_IN
            },
        )
        c.restoreToCount(n)
    }

    /** The box the badges cover, for the abilities that have a loyalty cost. */
    fun badgeBounds(laid: Laid): Rect? =
        laid.bands.mapNotNull { band -> badgeOf(band)?.let { (b, top) -> b.rect(top) } }.reduceOrNull(TextBox::union)

    /** The loyalty badges: each cost's icon, centred on its band. */
    fun drawBadges(c: Canvas, laid: Laid) = laid.bands.forEach { band ->
        val (badge, top) = badgeOf(band) ?: return@forEach
        val image = pack.image(badge.src) ?: return@forEach
        c.drawPart(image, Rect.makeWH(image.width.toFloat(), image.height.toFloat()), badge.rect(top), FrameCompositor.SAMPLING, null)
    }

    /** The costs in the badges, in the white small capitals. */
    fun drawCosts(c: Canvas, laid: Laid, color: Int = Color.WHITE) = laid.bands.forEach { band ->
        val (badge, top) = badgeOf(band) ?: return@forEach
        val lines = costLines(band.ability.cost.orEmpty())
        val paint = Paint().apply { this.color = color }
        var x = PlaneswalkerLayout.BADGE_TEXT_X - lines.sumOf { it.width.toDouble() }.toFloat() / 2
        lines.forEach { line ->
            c.drawTextLine(line, x, top + badge.baseline, paint)
            x += line.width
        }
    }

    // A cost's minus sign and its figures. Beleren small caps has no minus sign, and without one a system font's is drawn,
    // which differs between computers and is missing in the browser: Beleren's own is used.
    private fun costLines(cost: String): List<TextLine> {
        val minus = cost.takeWhile { it == LoyaltyAbilities.MINUS }
        return listOf(Fonts.BELEREN to minus, Fonts.BELEREN_SMALL_CAPS to cost.drop(minus.length))
            .filter { (_, text) -> text.isNotEmpty() }
            .map { (font, text) -> Fonts.line(text, Fonts.font(font, PlaneswalkerLayout.BADGE_TEXT_SIZE)) }
    }

    /** The box the costs' text covers. */
    fun costBounds(laid: Laid): Rect? = laid.bands.mapNotNull { band ->
        val (badge, top) = badgeOf(band) ?: return@mapNotNull null
        val size = PlaneswalkerLayout.BADGE_TEXT_SIZE
        Rect(
            PlaneswalkerLayout.BADGE_TEXT_X - size,
            top + badge.baseline - size,
            PlaneswalkerLayout.BADGE_TEXT_X + size,
            top + badge.baseline + size / 2,
        )
    }.reduceOrNull(TextBox::union)

    // The badge for a band's cost, and the top it's placed from, so the cost's figures sit on the band's centre.
    private fun badgeOf(band: Band): Pair<Badge, Float>? {
        val badge = when (band.ability.kind ?: return null) {
            LoyaltyAbilities.Kind.PLUS -> PLUS
            LoyaltyAbilities.Kind.MINUS -> MINUS
            LoyaltyAbilities.Kind.ZERO -> ZERO
        }
        // The figures' middle is about a third of their size above the baseline.
        return badge to band.center - (badge.baseline - FIGURE_MIDDLE * PlaneswalkerLayout.BADGE_TEXT_SIZE)
    }

    /** A badge picture, placed from a top: its box ([x], [y] down from the top, [w] by [h]) and the cost's [baseline]. */
    private class Badge(val src: String, val x: Float, val y: Float, val w: Float, val h: Float, val baseline: Float) {
        fun rect(top: Float) = Rect.makeXYWH(x, top + y, w, h)
    }

    private companion object {
        const val FIGURE_MIDDLE = 0.35f
        private const val W = CardSize.WIDTH
        private const val H = CardSize.HEIGHT

        // Measured from the frame's badges: the plus badge's arrow rises above its figures, the minus badge's hangs below.
        val PLUS = Badge(PlaneswalkerFrames.PLUS, 0.0294f * W, -0.0258f * H, 0.14f * W, 0.0724f * H, 0.0172f * H)
        val MINUS = Badge(PlaneswalkerFrames.MINUS, 0.028f * W, -0.0153f * H, 0.1414f * W, 0.0705f * H, 0.0181f * H)
        val ZERO = Badge(PlaneswalkerFrames.ZERO, 0.028f * W, -0.0153f * H, 0.1414f * W, 0.061f * H, 0.0191f * H)

        // The torn edges' pictures are white where the light band runs and grey (this, of 255) where the dark one does;
        // their red channel is mapped onto the bands' own colours and opacities, so an edge meets both bands seamlessly.
        private const val CHANNEL = 255f
        private const val EDGE_GREY = 164f / CHANNEL

        val TEAR: ColorFilter = PlaneswalkerLayout.LIGHT.let { light ->
            val dark = PlaneswalkerLayout.DARK
            val r = tear(Color.getR(light), Color.getR(dark))
            val g = tear(Color.getG(light), Color.getG(dark))
            val b = tear(Color.getB(light), Color.getB(dark))
            val a = tear(Color.getA(light), Color.getA(dark))
            ColorFilter.makeMatrix(
                ColorMatrix(
                    r.first, 0f, 0f, 0f, r.second,
                    g.first, 0f, 0f, 0f, g.second,
                    b.first, 0f, 0f, 0f, b.second,
                    a.first, 0f, 0f, 0f, a.second,
                ),
            )
        }

        // One output channel as its share of the red channel and the share added: [light] where the picture is white,
        // [dark] where it's grey, and in between on the torn edge.
        private fun tear(light: Int, dark: Int): Pair<Float, Float> {
            val perRed = (light - dark) / CHANNEL / (1 - EDGE_GREY)
            return perRed to light / CHANNEL - perRed
        }
    }
}
