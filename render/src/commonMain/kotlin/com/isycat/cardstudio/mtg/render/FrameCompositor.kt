package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.kit.pictures.drawPart
import com.isycat.cardstudio.kit.platform.ConcurrentMap
import com.isycat.cardstudio.kit.platform.RecentlyUsed
import com.isycat.cardstudio.kit.platform.getOrPut
import com.isycat.cardstudio.kit.platform.locked
import com.isycat.cardstudio.mtg.render.frame.FrameLayer
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface

/**
 * Stacks a frame's layers into one picture at the card's own size, from the layers cut ahead of time ([FrameCuts]): each
 * layer's cut is drawn over the ones below it, as opaque as the layer is, or cuts them away, for an erase layer. [cuts]
 * says which cut each layer is, with [grades]' grade; a layer it doesn't list is cut and graded here
 * ([LayerDrawing]). A patch copies a part of the frame stacked under it. Frames are kept by their layers, so editing a card's text doesn't stack its frame again.
 */
class FrameCompositor(
    private val pack: AssetPack,
    private val grades: FrameGrades = FrameGrades.BUNDLED,
    private val cuts: FrameCuts.Index = FrameCuts.Index.BUNDLED,
) {
    private val cache = RecentlyUsed<List<FrameLayer>, Image?>(CACHED)
    private val drawing = LayerDrawing(pack, grades)
    private val building = ConcurrentMap<List<FrameLayer>, Any>()

    /** The files [layers] (top first) are drawn from that the pack doesn't have (and isn't fetching). */
    fun missing(layers: List<FrameLayer>): List<String> = cutsOf(layers).filter { pack.cut(it) == null && !pack.isFetching(it) } +
        picturesOf(layers).filter { pack.image(it) == null && !pack.isFetching(it) }

    /**
     * [layers] (top first) stacked into one card-sized picture, or null when none of them could be drawn. While some of
     * their cuts are on their way (from the web app's site), it's null too: the frame is stacked once, when the last of
     * them arrives, not again on each arrival.
     */
    fun compose(layers: List<FrameLayer>): Image? {
        if (layers.isEmpty()) return null
        locked(cache) { if (cache.containsKey(layers)) return cache[layers] }
        if (!allHere(layers)) return null
        val lock = building.getOrPut(layers) { Any() }
        return locked(lock) {
            locked(cache) { if (cache.containsKey(layers)) return@locked cache[layers] }
            val image = draw(layers)
            locked(cache) { cache[layers] = image }
            building.remove(layers)
            image
        }
    }

    /**
     * Stacks [layers] as [compose] does, a band of a layer at a time with a [pause] before each, and keeps the frame
     * for it: in the browser, stacking a whole frame at once holds up the UI. Nothing while some of their cuts are on their way.
     */
    suspend fun prepare(layers: List<FrameLayer>, pause: suspend () -> Unit) {
        if (layers.isEmpty() || locked(cache) { cache.containsKey(layers) } || !allHere(layers)) return
        val image = draw(layers, BANDS) { pause() }
        locked(cache) { if (!cache.containsKey(layers)) cache[layers] = image }
    }

    // Whether every picture [layers] draw has arrived, or never will. Asking for each fetches all those not here at once.
    private fun allHere(layers: List<FrameLayer>): Boolean {
        val cutFiles = cutsOf(layers)
        val pictures = picturesOf(layers)
        cutFiles.forEach { pack.cut(it) }
        pictures.forEach { pack.image(it) }
        return (cutFiles + pictures).none(pack::isFetching)
    }

    // The cuts [layers] draw, by their files in the pack.
    private fun cutsOf(layers: List<FrameLayer>): List<String> =
        layers.mapNotNull { layer -> cuts.of(layer, grades)?.file?.takeIf { it != FrameCuts.NOTHING } }.distinct()

    // The pack's own pictures [layers] draw: a patch's masks, and all of a layer that has not been cut ahead of time.
    private fun picturesOf(layers: List<FrameLayer>): List<String> = layers.flatMap { layer ->
        when {
            layer.copy != null -> layer.masks
            cuts.of(layer, grades) == null -> drawing.files(layer)
            else -> emptyList()
        }
    }.distinct()

    // The surface, and each snapshot a patch copies from, are closed once drawn, so their pixels are freed at once rather
    // than when the garbage collector next runs. The frame's own snapshot keeps its pixels. Skia's managed types are not
    // AutoCloseable on wasmJs, so they are closed in `finally` rather than with `use`.
    private inline fun draw(layers: List<FrameLayer>, bands: Int = 1, pause: () -> Unit = {}): Image? {
        val surface = Surface.makeRasterN32Premul(CardSize.WIDTH.toInt(), CardSize.HEIGHT.toInt())
        try {
            val drawn = layers.asReversed().count {
                if (it.copy != null) {
                    pause()
                    copyLayer(surface, it)
                } else {
                    drawBands(surface.canvas, it, bands, pause)
                }
            }
            return if (drawn == 0) null else surface.makeImageSnapshot()
        } finally {
            surface.close()
        }
    }

    // [drawCut] in [bands] across the card, each a whole number of pixels, with a [pause] before each.
    private inline fun drawBands(c: Canvas, layer: FrameLayer, bands: Int, pause: () -> Unit): Boolean {
        val height = CardSize.HEIGHT.toInt()
        var drawn = false
        for (band in 0 until bands) {
            pause()
            val n = c.save()
            c.clipRect(Rect.makeLTRB(0f, (height * band / bands).toFloat(), CardSize.WIDTH, (height * (band + 1) / bands).toFloat()))
            drawn = drawCut(c, layer)
            c.restoreToCount(n)
        }
        return drawn
    }

    // Draws [layer]'s cut over what's on [c], or cuts it away, for an erase layer; false when it has none in the pack.
    // The cut is put over the frame as a layer of its own is, so the frame's pixels come out as they did when each
    // layer was cut here.
    private fun drawCut(c: Canvas, layer: FrameLayer): Boolean {
        val cut = cuts.of(layer, grades) ?: return drawing.draw(c, layer)
        if (cut.file == FrameCuts.NOTHING) return true
        val image = pack.cut(cut.file) ?: return false
        val left = cut.left.toFloat()
        val top = cut.top.toFloat()
        val paint = Paint().apply {
            blendMode = if (layer.erase) BlendMode.DST_OUT else BlendMode.SRC_OVER
            alpha = (layer.alpha.coerceIn(0f, 1f) * OPAQUE).toInt()
        }
        c.saveLayer(Rect.makeXYWH(left, top, image.width.toFloat(), image.height.toFloat()), paint)
        c.drawImage(image, left, top)
        c.restore()
        return true
    }

    // Draws the frame stacked on [surface] so far, from [layer]'s copy box, over its bounds, cut to its masks.
    private fun copyLayer(surface: Surface, layer: FrameLayer): Boolean {
        val from = layer.copy?.rect ?: return false
        val to = layer.bounds?.rect ?: return false
        val masks = layer.masks.map { pack.image(it) ?: return false }
        val sofar = surface.makeImageSnapshot()
        try {
            val c = surface.canvas
            c.saveLayer(null, null)
            masks.forEachIndexed { i, mask ->
                if (i > 0) c.saveLayer(null, Paint().apply { blendMode = BlendMode.SRC_IN })
                c.drawPart(mask, Rect.makeWH(mask.width.toFloat(), mask.height.toFloat()), FULL, SAMPLING, null)
                if (i > 0) c.restore()
            }
            if (masks.isNotEmpty()) c.saveLayer(null, Paint().apply { blendMode = BlendMode.SRC_IN })
            c.drawPart(sofar, from, to, SAMPLING, null)
            if (masks.isNotEmpty()) c.restore()
            c.restore()
        } finally {
            sofar.close()
        }
        return true
    }

    companion object {
        private const val CACHED = 6

        // How many bands [prepare] draws a layer in.
        private const val BANDS = 8
        private const val OPAQUE = 255
        private val FULL = Rect.makeWH(CardSize.WIDTH, CardSize.HEIGHT)

        /** Smooth scaling for pictures drawn at another size than their own. */
        val SAMPLING: SamplingMode = FilterMipmap(FilterMode.LINEAR, MipmapMode.LINEAR)
    }
}
