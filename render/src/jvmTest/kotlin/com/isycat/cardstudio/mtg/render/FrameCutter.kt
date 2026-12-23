package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.mtg.render.frame.FrameLayer
import com.isycat.cardstudio.mtg.render.frame.Turn
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Color
import org.jetbrains.skia.ColorFilter
import org.jetbrains.skia.ColorMatrix
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface

/**
 * Draws frame layers from the pack's own pictures, as the renderer did before frames were stacked from cuts: each layer's
 * picture cut to the intersection of its masks, in its grade (from [grades]), tint or grey, turned as it's turned. The
 * frame cutter ([FrameCutsTool]) draws each layer's [cut] once with it; [stack] draws a whole frame the old way, which
 * [FrameCutsCheck] holds the stacked cuts to, pixel for pixel.
 */
class FrameCutter(private val pack: AssetPack, val grades: FrameGrades) {
    /**
     * What [layer] draws before it's stacked, card-sized: the pixels a layer of the old stacking held before it was put
     * over the frame under it. Null when its pictures aren't in the pack, or for a patch.
     */
    fun cut(layer: FrameLayer): Image? {
        if (layer.copy != null) return null
        return Surface.makeRasterN32Premul(CardSize.WIDTH.toInt(), CardSize.HEIGHT.toInt()).use { surface ->
            val c = surface.canvas
            c.save()
            if (drawContent(c, layer)) {
                c.restore()
                surface.makeImageSnapshot()
            } else {
                null
            }
        }
    }

    /** [layers] (top first) stacked the old way; null when none of them could be drawn. */
    fun stack(layers: List<FrameLayer>): Image? =
        Surface.makeRasterN32Premul(CardSize.WIDTH.toInt(), CardSize.HEIGHT.toInt()).use { surface ->
            val drawn = layers.asReversed().count { if (it.copy != null) copyLayer(surface, it) else drawLayer(surface.canvas, it) }
            if (drawn == 0) null else surface.makeImageSnapshot()
        }

    private fun copyLayer(surface: Surface, layer: FrameLayer): Boolean {
        val from = layer.copy?.rect ?: return false
        val to = layer.bounds?.rect ?: return false
        val masks = layer.masks.map { pack.image(it) ?: return false }
        surface.makeImageSnapshot().use { sofar ->
            val c = surface.canvas
            c.saveLayer(null, null)
            cutTo(c, masks, Rect.makeWH(CardSize.WIDTH, CardSize.HEIGHT)) {
                c.drawImageRect(sofar, from, to, FrameCompositor.SAMPLING, null, true)
            }
            c.restore()
        }
        return true
    }

    private fun drawLayer(c: Canvas, layer: FrameLayer): Boolean {
        if (!canDraw(layer)) return false
        c.saveLayer(
            null,
            Paint().apply {
                blendMode = if (layer.erase) BlendMode.DST_OUT else BlendMode.SRC_OVER
                alpha = (layer.alpha.coerceIn(0f, 1f) * OPAQUE).toInt()
            },
        )
        drawContent(c, layer)
        c.restore()
        return true
    }

    private fun canDraw(layer: FrameLayer): Boolean =
        (FrameLayer.fillOf(layer.src) != null || pack.image(layer.src) != null) && layer.masks.all { pack.image(it) != null }

    // Draws [layer]'s picture cut to its masks on [c], turned; false when its pictures aren't in the pack.
    private fun drawContent(c: Canvas, layer: FrameLayer): Boolean {
        val (width, height) = if (layer.turn == Turn.UPRIGHT) CardSize.WIDTH to CardSize.HEIGHT else CardSize.HEIGHT to CardSize.WIDTH
        val full = Rect.makeWH(width, height)
        val bounds = layer.bounds?.rect ?: full
        val fill = FrameLayer.fillOf(layer.src)
        val picture = if (fill != null) null else pack.image(layer.src) ?: return false
        val masks = layer.masks.map { pack.image(it) ?: return false }
        layer.turn.apply(c)
        cutTo(c, masks, if (layer.masksInBounds) bounds else full) { drawPicture(c, layer, picture, fill, bounds) }
        return true
    }

    private fun drawPicture(c: Canvas, layer: FrameLayer, picture: Image?, fill: Int?, bounds: Rect) {
        if (picture == null) {
            c.drawRect(bounds, Paint().apply { color = fill ?: Color.BLACK })
        } else {
            val src = Rect.makeWH(picture.width.toFloat(), picture.height.toFloat())
            c.drawImageRect(picture, src, bounds, FrameCompositor.SAMPLING, paintOf(layer), true)
        }
    }

    // Draws with [draw], cut to where every one of [masks] (each drawn over [area]) is opaque.
    private fun cutTo(c: Canvas, masks: List<Image>, area: Rect, draw: () -> Unit) {
        masks.forEachIndexed { i, mask ->
            if (i > 0) c.saveLayer(null, Paint().apply { blendMode = BlendMode.SRC_IN })
            c.drawImageRect(mask, Rect.makeWH(mask.width.toFloat(), mask.height.toFloat()), area, FrameCompositor.SAMPLING, null, true)
            if (i > 0) c.restore()
        }
        if (masks.isEmpty()) return draw()
        c.saveLayer(null, Paint().apply { blendMode = BlendMode.SRC_IN })
        draw()
        c.restore()
    }

    private fun paintOf(layer: FrameLayer): Paint? {
        val filter = filterOf(layer)
        if (filter == null && layer.blur <= 0f) return null
        return Paint().apply {
            colorFilter = filter
            if (layer.blur > 0f) imageFilter = ImageFilter.makeBlur(layer.blur, layer.blur, FilterTileMode.CLAMP)
        }
    }

    private fun filterOf(layer: FrameLayer): ColorFilter? {
        val grey = if (layer.grey) ColorFilter.makeMatrix(GREY) else null
        val tint = layer.tint?.let { ColorFilter.makeBlend(it, BlendMode.MODULATE) }
        val lines = if (layer.linesOnly > 0f) ColorFilter.makeMatrix(lines(layer.linesOnly)) else null
        return listOfNotNull(grey, tint, grades.of(layer), lines).reduceOrNull { inner, outer -> ColorFilter.makeComposed(outer, inner) }
    }

    private companion object {
        const val OPAQUE = 255
        const val LR = 0.2126f
        const val LG = 0.7152f
        const val LB = 0.0722f

        val GREY = ColorMatrix(
            LR, LG, LB, 0f, 0f,
            LR, LG, LB, 0f, 0f,
            LR, LG, LB, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        )

        fun lines(darkness: Float) = ColorMatrix(
            0f, 0f, 0f, 0f, 0f,
            0f, 0f, 0f, 0f, 0f,
            0f, 0f, 0f, 0f, 0f,
            -darkness * LR, -darkness * LG, -darkness * LB, 1f, 0f,
        )
    }
}
