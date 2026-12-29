package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.mtg.render.frame.FrameLayer
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface

/**
 * Draws frame layers from the pack's own pictures, as the renderer did before frames were stacked from cuts: each layer's
 * picture cut to the intersection of its masks, in its grade (from [grades]), tint or grey, turned as it's turned. The
 * frame cutter ([FrameCutsTool]) draws each layer's [cut] once with it; [stack] draws a whole frame the old way, which
 * [FrameCutsCheck] holds the stacked cuts to, pixel for pixel.
 */
class FrameCutter(private val pack: AssetPack, val grades: FrameGrades) {
    private val drawing = LayerDrawing(pack, grades)

    /**
     * What [layer] draws before it's stacked, card-sized: the pixels a layer of the old stacking held before it was put
     * over the frame under it. Null when its pictures aren't in the pack, or for a patch.
     */
    fun cut(layer: FrameLayer): Image? {
        if (layer.copy != null) return null
        return Surface.makeRasterN32Premul(CardSize.WIDTH.toInt(), CardSize.HEIGHT.toInt()).use { surface ->
            val c = surface.canvas
            c.save()
            if (drawing.content(c, layer)) {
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
            val drawn = layers.asReversed().count { if (it.copy != null) copyLayer(surface, it) else drawing.draw(surface.canvas, it) }
            if (drawn == 0) null else surface.makeImageSnapshot()
        }

    private fun copyLayer(surface: Surface, layer: FrameLayer): Boolean {
        val from = layer.copy?.rect ?: return false
        val to = layer.bounds?.rect ?: return false
        val masks = layer.masks.map { pack.image(it) ?: return false }
        surface.makeImageSnapshot().use { sofar ->
            val c = surface.canvas
            c.saveLayer(null, null)
            drawing.cutTo(c, masks, Rect.makeWH(CardSize.WIDTH, CardSize.HEIGHT)) {
                c.drawImageRect(sofar, from, to, FrameCompositor.SAMPLING, null, true)
            }
            c.restore()
        }
        return true
    }
}
