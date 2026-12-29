package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.mtg.render.frame.FrameLayer
import com.isycat.cardstudio.mtg.render.frame.NearestFrames
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FrameCutsTest {
    @Test
    fun `a layer's id is 64-bit FNV-1a of its key, the same on every platform`() {
        assertEquals("cbf29ce484222325", FrameCuts.idOf(""))
        assertEquals("af63dc4c8601ec8c", FrameCuts.idOf("a"))
    }

    @Test
    fun `how a layer is stacked isn't part of its key, what it draws is`() {
        val layer = FrameLayer("W Title", "img/frames/m15/new/w.png", listOf("img/frames/m15/new/title.png"))
        val key = FrameCuts.keyOf(layer, FrameGrades.NONE)
        assertEquals(key, FrameCuts.keyOf(layer.copy(name = "Other", alpha = 0.5f, erase = true, outer = true), FrameGrades.NONE))
        assertNotEquals(key, FrameCuts.keyOf(layer.copy(grey = true), FrameGrades.NONE))
        assertNotEquals(key, FrameCuts.keyOf(layer.copy(tint = 0xFF102030.toInt()), FrameGrades.NONE))
        assertNull(FrameCuts.keyOf(FrameLayer.patch("Patch", CardSize.full, CardSize.full), FrameGrades.NONE))
    }

    @Test
    fun `the index reads back as it's written`() {
        val index = FrameCuts.Index(mapOf("01" to FrameCuts.Cut("img/cuts/a.png", 3, 4), "00" to FrameCuts.Cut(FrameCuts.UNCUT, 0, 0)))
        assertEquals("00\t?\t0\t0\n01\timg/cuts/a.png\t3\t4\n", index.text())
        assertEquals(index.text(), FrameCuts.Index.parse(index.text()).text())
    }

    // What stands in for a frame no card has is cut as it is drawn.
    @Test
    fun `the bundled index has every layer the frame picker can make`() {
        val frames = FrameCombinations.frames(FrameCombinations.seeds(listOf(File("../samples"))))
        val unlisted = frames.flatMap { f -> f.layers.map { it to f.era } }.distinct().filter { (layer, era) ->
            layer.copy == null && layer.src !in NearestFrames.pictures &&
                FrameCuts.Index.BUNDLED.entry(layer, FrameGrades.BUNDLED.at(era)) == null
        }
        assertTrue(unlisted.isEmpty(), "not cut (run gradlew :render:frameCuts): ${unlisted.take(UNLISTED_SHOWN)}")
    }

    private companion object {
        const val UNLISTED_SHOWN = 10
    }
}
