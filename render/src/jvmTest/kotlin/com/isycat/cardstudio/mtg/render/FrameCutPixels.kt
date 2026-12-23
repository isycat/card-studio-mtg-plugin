package com.isycat.cardstudio.mtg.render

import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo

// What the frame cutter ([FrameCutsTool]) and the checks of its cuts ([FrameCutsCheck], [FrameCutsSampleTest]) share.

private const val RGBA = 4
private const val ALPHA = 3

/** [image]'s premultiplied RGBA pixels. */
internal fun pixelsOf(image: Image): ByteArray {
    val info = ImageInfo(image.width, image.height, ColorType.RGBA_8888, ColorAlphaType.PREMUL)
    return Bitmap.makeFromImage(image).use { checkNotNull(it.readPixels(info, image.width * RGBA, 0, 0)) }
}

/** How many pixels differ between [a] and [b]; every pixel when only one of them is drawn. */
internal fun differingPixels(a: Image?, b: Image?): Int {
    if (a == null || b == null) return if (a == null && b == null) 0 else CardSize.WIDTH.toInt() * CardSize.HEIGHT.toInt()
    val pa = pixelsOf(a)
    val pb = pixelsOf(b)
    var n = 0
    for (i in pa.indices step RGBA) {
        if ((0 until RGBA).any { pa[i + it] != pb[i + it] }) n++
    }
    return n
}

/**
 * [image]'s pixels that aren't transparent, as a cut's file ([FrameCuts.fileOf]), with where its top left corner was;
 * null when it's all transparent.
 */
internal fun cropped(image: Image): Triple<ByteArray, Int, Int>? {
    val w = image.width
    val h = image.height
    val px = pixelsOf(image)
    fun covered(x: Int, y: Int) = px[(y * w + x) * RGBA + ALPHA] != 0.toByte()
    val rows = (0 until h).filter { y -> (0 until w).any { covered(it, y) } }
    if (rows.isEmpty()) return null
    val top = rows.first()
    val bottom = rows.last()
    val columns = (0 until w).filter { x -> (top..bottom).any { covered(x, it) } }
    val left = columns.first()
    val right = columns.last()
    val cw = right - left + 1
    val ch = bottom - top + 1
    val out = ByteArray(cw * ch * RGBA)
    for (y in 0 until ch) System.arraycopy(px, ((top + y) * w + left) * RGBA, out, y * cw * RGBA, cw * RGBA)
    return Triple(FrameCuts.fileOf(out, cw, ch), left, top)
}
