package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.kit.platform.locked
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Data
import org.jetbrains.skia.Image
import org.jetbrains.skia.Surface
import org.jetbrains.skia.svg.SVGDOM
import org.jetbrains.skia.svg.SVGLength

/**
 * An SVG picture. Skia's SVG document isn't safe to draw from two threads at once, so drawing it is serialised; the
 * scenes record it into pictures, which are.
 */
class Svg private constructor(private val dom: SVGDOM, val width: Float, val height: Float) {
    /** Draws the picture stretched over [x], [y], [w] × [h]. */
    fun draw(canvas: Canvas, x: Float, y: Float, w: Float, h: Float) = locked(dom) {
        if (width <= 0f || height <= 0f) return@locked
        val n = canvas.save()
        canvas.translate(x, y)
        canvas.scale(w / width, h / height)
        dom.setContainerSize(width, height)
        dom.render(canvas)
        canvas.restoreToCount(n)
    }

    /** The picture as a raster [height] pixels tall. */
    fun toImage(height: Int): Image? {
        if (width <= 0f || this.height <= 0f) return null
        val w = (width / this.height * height).toInt().coerceAtLeast(1)
        val surface = Surface.makeRasterN32Premul(w, height)
        draw(surface.canvas, 0f, 0f, w.toFloat(), height.toFloat())
        return surface.makeImageSnapshot()
    }

    companion object {
        fun of(bytes: ByteArray): Svg? = runCatching {
            val text = bytes.decodeToString()
            val styled = SvgStyles.inline(text)
            val dom = SVGDOM(Data.makeFromBytes(if (styled === text) bytes else styled.encodeToByteArray()))
            val root = dom.root ?: return null
            val box = root.viewBox
            val (w, h) =
                if (box != null && box.width > 0f && box.height > 0f) {
                    box.width to box.height
                } else {
                    root.width.value to root.height.value
                }
            // With a view box, the document fills whatever it's given; the size it's drawn at is ours to choose.
            if (box != null) {
                root.width = SVGLength(w)
                root.height = SVGLength(h)
            }
            Svg(dom, w, h)
        }.getOrNull()
    }
}
