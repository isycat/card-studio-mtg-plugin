package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.kit.pictures.PictureFile
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

class AssetPackTest {
    // A root that has [file] under every path, and counts how often it's read.
    private class CountingRoot(private val file: ByteArray) : AssetPack.Root {
        var reads = 0

        override fun read(path: String): ByteArray {
            reads++
            return file
        }
    }

    // A PNG [w] by [h] pixels.
    private fun png(w: Int, h: Int): ByteArray {
        val bitmap = Bitmap().apply { allocPixels(ImageInfo.makeN32Premul(w, h)) }
        return checkNotNull(Image.makeFromBitmap(bitmap).encodeToData(EncodedImageFormat.PNG)).bytes
    }

    @Test
    fun `a pack picture is decoded into its pixels once, not left for each draw to decode`() {
        val root = CountingRoot(png(40, 30))
        val pack = AssetPack(listOf(root))
        val image = assertNotNull(pack.image("img/frames/m15/new/w.png"))
        assertNotNull(image.peekPixels(), "the picture holds its pixels")
        assertSame(image, pack.image("img/frames/m15/new/w.png"))
        assertEquals(1, root.reads)
    }

    @Test
    fun `a fetched picture is decoded when it arrives, and nothing is kept while it's on its way`() {
        var arrive: (PictureFile?) -> Unit = {}
        val pack = AssetPack(emptyList(), remote = { _, arrived -> arrive = arrived })
        val path = "img/frames/m15/new/w.png"
        assertNull(pack.image(path))
        assertEquals(true, pack.isFetching(path))
        arrive(PictureFile(png(10, 10)))
        val image = assertNotNull(pack.image(path))
        assertNotNull(image.peekPixels())
    }

    @Test
    fun `past its limit the pack lets the pictures used longest ago go, and reads them again when asked`() {
        val root = CountingRoot(png(10, 10))
        // Room for two 10 x 10 pictures, at four bytes a pixel.
        val pack = AssetPack(listOf(root), cacheBytes = 800)
        listOf("a.png", "b.png", "c.png").forEach { pack.image(it) }
        assertEquals(3, root.reads)
        pack.image("c.png")
        assertEquals(3, root.reads)
        pack.image("a.png")
        assertEquals(4, root.reads)
    }
}
