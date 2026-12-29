package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.kit.pictures.PictureFile
import com.isycat.cardstudio.mtg.render.frame.FrameLayer
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Surface
import java.lang.management.ManagementFactory
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class FrameCompositorTest {
    // A PNG [w] by [h] pixels, all [color] (ARGB).
    private fun png(w: Int, h: Int, color: Int): ByteArray {
        val surface = Surface.makeRasterN32Premul(w, h).apply { canvas.clear(color) }
        return checkNotNull(surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)).bytes
    }

    private fun pixel(image: Image, x: Int, y: Int): Int {
        val info = ImageInfo(1, 1, ColorType.BGRA_8888, ColorAlphaType.PREMUL)
        val px = checkNotNull(Bitmap.makeFromImage(image).readPixels(info, 4, x, y))
        return (px[3].toInt() and 0xFF shl 24) or (px[2].toInt() and 0xFF shl 16) or (px[1].toInt() and 0xFF shl 8) or
            (px[0].toInt() and 0xFF)
    }

    private val title = FrameLayer("W Title", "img/frames/m15/new/w.png", listOf("img/frames/m15/new/title.png"))
    private val frame = FrameLayer("W Frame", "img/frames/m15/new/w.png", listOf("img/frames/m15/new/frame.png"))

    // An index with [title]'s cut at (10, 20) and [frame]'s at the card's corner.
    private val index = FrameCuts.Index(
        mapOf(
            FrameCuts.idOf(checkNotNull(FrameCuts.keyOf(title, FrameGrades.NONE))) to FrameCuts.Cut("img/cuts/title.png", 10, 20),
            FrameCuts.idOf(checkNotNull(FrameCuts.keyOf(frame, FrameGrades.NONE))) to FrameCuts.Cut("img/cuts/frame.png", 0, 0),
        ),
    )

    @Test
    fun `a frame is stacked from its layers' cuts, each where its index puts it`() {
        val files = mapOf("img/cuts/title.png" to png(5, 5, RED), "img/cuts/frame.png" to png(40, 40, BLUE))
        val frames = FrameCompositor(AssetPack(listOf(AssetPack.Root { files[it] })), FrameGrades.NONE, index)
        val stacked = assertNotNull(frames.compose(listOf(title, frame)))
        assertEquals(RED, pixel(stacked, 12, 22), "the title over the frame")
        assertEquals(BLUE, pixel(stacked, 2, 2))
        assertEquals(0, pixel(stacked, 100, 100), "nothing where no cut is")
        val erased = assertNotNull(frames.compose(listOf(title.copy(erase = true), frame)))
        assertEquals(0, pixel(erased, 12, 22), "an erase layer's cut cuts away what's under it")
    }

    @Test
    fun `a layer with no cut is drawn from its picture, cut to its mask`() {
        val none = FrameCuts.Index(emptyMap())
        val missing = FrameCompositor(AssetPack(emptyList()), FrameGrades.NONE, none).missing(listOf(title))
        assertEquals(listOf(title.src) + title.masks, missing)
        val files = mapOf(title.src to png(40, 40, RED), title.masks.single() to png(40, 40, HALF_RED))
        val frames = FrameCompositor(AssetPack(listOf(AssetPack.Root { files[it] })), FrameGrades.NONE, none)
        assertEquals(emptyList(), frames.missing(listOf(title)))
        assertEquals(0x80800000.toInt(), pixel(assertNotNull(frames.compose(listOf(title))), 900, 900), "half red, its red by its alpha")
    }

    @Test
    fun `a frame is stacked once, when the last of its cuts arrives`() {
        val arrivals = mutableMapOf<String, (PictureFile?) -> Unit>()
        val pack = AssetPack(emptyList(), remote = { path, arrived -> arrivals[path] = arrived })
        val frames = FrameCompositor(pack, FrameGrades.NONE, index)
        val layers = listOf(title, frame)

        assertNull(frames.compose(layers))
        assertEquals(setOf("img/cuts/title.png", "img/cuts/frame.png"), arrivals.keys, "every cut is asked for at once")
        arrivals.getValue("img/cuts/title.png")(PictureFile(png(5, 5, RED)))
        assertNull(frames.compose(layers), "not stacked while the frame's cut is on its way")
        arrivals.getValue("img/cuts/frame.png")(PictureFile(png(40, 40, BLUE)))
        val stacked = assertNotNull(frames.compose(layers))
        assertSame(stacked, frames.compose(layers), "kept once stacked")
    }

    @Test
    fun `a frame prepared in bands has the same pixels as one stacked at once`() {
        val files = mapOf("img/cuts/title.png" to png(900, 1500, HALF_RED), "img/cuts/frame.png" to png(2010, 2814, BLUE))
        val pack = AssetPack(listOf(AssetPack.Root { files[it] }))
        for (layers in listOf(listOf(title, frame), listOf(title.copy(erase = true), frame))) {
            val atOnce = assertNotNull(FrameCompositor(pack, FrameGrades.NONE, index).compose(layers))
            val frames = FrameCompositor(pack, FrameGrades.NONE, index)
            var pauses = 0
            runBlocking { frames.prepare(layers) { pauses++ } }
            assertTrue(pauses > layers.size, "a pause inside each layer: $pauses")
            assertContentEquals(pixels(atOnce), pixels(assertNotNull(frames.compose(layers))))
            val stacked = pauses
            runBlocking { frames.prepare(layers) { pauses++ } }
            assertEquals(stacked, pauses, "not stacked again")
        }
    }

    private fun pixels(image: Image): ByteArray = checkNotNull(Bitmap.makeFromImage(image).readPixels())

    @Test
    fun `stacking a frame frees what it drew on the way at once, not when the garbage collector next runs`() {
        // A card-sized frame with a patch: the surface and the patch's snapshot are each about 22 MB of native memory.
        val files = mapOf("img/cuts/frame.png" to png(CardSize.WIDTH.toInt(), CardSize.HEIGHT.toInt(), BLUE))
        val pack = AssetPack(listOf(AssetPack.Root { files[it] }))
        val patch = FrameLayer("Patch", "", copy = Box(0f, 0f, 10f, 10f), bounds = Box(20f, 20f, 10f, 10f))
        val layers = listOf(patch, frame)
        assertNotNull(FrameCompositor(pack, FrameGrades.NONE, index).compose(layers)).close()
        val before = committedBytes()
        repeat(STACKS) { assertNotNull(FrameCompositor(pack, FrameGrades.NONE, index).compose(layers)).close() }
        val grown = committedBytes() - before
        assertTrue(grown < GROWTH_LIMIT, "$STACKS frames, each closed, left ${grown shr 20} MB committed")
    }

    // The memory the process has committed, native and Java.
    private fun committedBytes(): Long =
        (ManagementFactory.getOperatingSystemMXBean() as com.sun.management.OperatingSystemMXBean).committedVirtualMemorySize

    private companion object {
        const val RED = 0xFFFF0000.toInt()
        const val HALF_RED = 0x80FF0000.toInt()
        const val BLUE = 0xFF0000FF.toInt()
        const val STACKS = 20
        const val GROWTH_LIMIT = 200L shl 20
    }
}
