package com.isycat.cardstudio.mtg.render

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.isycat.cardstudio.kit.print.PrintSize
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.ImageInfo
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import org.jetbrains.skia.Image as SkiaImage

/**
 * Cards drawn to pictures for export: the whole card, or one layer of it, at a given height. The width is 63/88 of the
 * height, a real card's shape, so at [HEIGHT] the card prints 63 × 88 mm on cardSTUDIO's sheet.
 */
object CardExport {
    /** cardSTUDIO's full-resolution card height, in pixels: 88 mm on its sheet. */
    val HEIGHT: Int = PrintSize.CARD_HEIGHT_PX

    /**
     * [scene] drawn [height] pixels tall, transparent where nothing is drawn. [tag] draws one layer's parts; [asMask]
     * draws them solid white, as the white-ink layer prints.
     */
    fun draw(scene: CardScene, height: Int = HEIGHT, tag: String? = null, asMask: Boolean = false): ImageBitmap {
        val width = width(height)
        val image = ImageBitmap(width, height)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(width.toFloat(), height.toFloat())) {
            scale(width / scene.size.width, height / scene.size.height, pivot = androidx.compose.ui.geometry.Offset.Zero) {
                scene.draw(this, tag, asMask)
            }
        }
        return image
    }

    /**
     * How wide a card is drawn [height] pixels tall: a real card's shape. The frames are 2.5 × 3.5 inches, a hair
     * narrower, so they're drawn a fraction of a percent wider than tall.
     */
    fun width(height: Int = HEIGHT): Int = (height * PrintSize.CARD_WIDTH_MM / PrintSize.CARD_HEIGHT_MM).roundToInt()

    /** Export pixels per card unit, drawn at [HEIGHT], for a card [size] units: down it. */
    fun scale(size: Size): Float = HEIGHT / size.height

    /**
     * Each part of [scene] drawn on its own at a card [height] pixels tall, cropped to the pixels it covers, bottom part
     * first: the layers of a layered file. Parts that cover nothing are left out.
     */
    fun parts(scene: CardScene, height: Int = HEIGHT): List<PartPicture> {
        val width = width(height)
        val scaleX = width / scene.size.width
        val scaleY = height / scene.size.height
        return scene.parts.mapNotNull { part ->
            val left = floor(part.bounds.left * scaleX).toInt().coerceIn(0, width)
            val top = floor(part.bounds.top * scaleY).toInt().coerceIn(0, height)
            val right = ceil(part.bounds.right * scaleX).toInt().coerceIn(0, width)
            val bottom = ceil(part.bounds.bottom * scaleY).toInt().coerceIn(0, height)
            if (right <= left || bottom <= top) return@mapNotNull null
            val w = right - left
            val h = bottom - top
            val image = ImageBitmap(w, h)
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(w.toFloat(), h.toFloat())) {
                translate(-left.toFloat(), -top.toFloat()) {
                    scale(scaleX, scaleY, pivot = androidx.compose.ui.geometry.Offset.Zero) { scene.drawPart(this, part) }
                }
            }
            val straight = ImageInfo(w, h, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL)
            val rgba = checkNotNull(image.asSkiaBitmap().readPixels(straight, w * RGBA, 0, 0)) { "The picture couldn't be read" }
            PartPicture(part, left, top, w, h, rgba)
        }
    }

    private const val RGBA = 4

    /** [image] as PNG bytes. */
    fun png(image: ImageBitmap): ByteArray {
        val encoded = SkiaImage.makeFromBitmap(image.asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)
        return checkNotNull(encoded) { "The picture couldn't be encoded" }.bytes
    }
}

/**
 * One part of a card drawn on its own: [width] x [height] pixels of straight (not premultiplied) RGBA, rows top to
 * bottom, its top left corner at ([left], [top]) on the card.
 */
class PartPicture(val part: CardScene.Part, val left: Int, val top: Int, val width: Int, val height: Int, val rgba: ByteArray)
