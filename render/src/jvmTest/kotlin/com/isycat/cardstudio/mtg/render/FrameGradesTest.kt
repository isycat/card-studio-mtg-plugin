package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.mtg.render.frame.FrameLayer
import com.isycat.cardstudio.mtg.render.frame.SagaFrames
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Color
import org.jetbrains.skia.ColorFilter
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FrameGradesTest {
    private val whiteSagaText = FrameLayer("W Text", "img/frames/saga/regular/sagaFrameW.png", listOf("img/frames/saga/sagaMaskText.png"))

    @Test
    fun `the bundled grades lift a white saga's text box to print's`() {
        val grade = assertNotNull(FrameGrades.BUNDLED.of(whiteSagaText))
        // Measured on Three Blind Mice (WOE): the pack's (223, 221, 209) prints about (244, 243, 235).
        val graded = colourThrough(grade, Color.makeRGB(223, 221, 209))
        listOf(Color.getR(graded) to 244, Color.getG(graded) to 243, Color.getB(graded) to 235).forEach { (got, print) ->
            assertTrue(abs(got - print) <= 2, "graded to ${Integer.toHexString(graded)}")
        }
    }

    @Test
    fun `a layer tinted on purpose, an erase layer and a plain box are never graded`() {
        assertNull(FrameGrades.keyOf(whiteSagaText.copy(tint = 0xFFE4CDAB.toInt())))
        assertNull(FrameGrades.keyOf(whiteSagaText.copy(erase = true)))
        assertNull(FrameGrades.keyOf(FrameLayer("Cover", FrameLayer.BLACK)))
    }

    @Test
    fun `a piece is its picture and first mask, and whether it's made grey`() {
        val piece = "img/frames/saga/regular/sagaFrameW.png|img/frames/saga/sagaMaskText.png"
        assertEquals(piece, FrameGrades.keyOf(whiteSagaText))
        assertEquals("$piece|grey", FrameGrades.keyOf(whiteSagaText.copy(grey = true)))
        assertEquals("${SagaFrames.CHAPTER}|", FrameGrades.keyOf(SagaFrames.CHAPTER))
    }

    @Test
    fun `no grades leave every piece as the pack has it`() {
        assertNull(FrameGrades.NONE.of(whiteSagaText))
    }

    @Test
    fun `a card printed before an era keeps the earlier grade, one since and a new design take the later`() {
        val key = assertNotNull(FrameGrades.keyOf(whiteSagaText))
        val earlier = FrameGrades.Grade(listOf(1f, 1f, 1f), listOf(10f, 10f, 10f))
        val later = FrameGrades.Grade(listOf(1f, 1f, 1f), listOf(-10f, 0f, 0f))
        val grades = FrameGrades(mapOf(key to earlier), FrameGrades.Era("2024-11-15", mapOf(key to later)))
        assertEquals("", grades.eraOf("2024-08-02"))
        assertEquals("2024-11-15", grades.eraOf("2024-11-15"))
        assertEquals("2024-11-15", grades.eraOf(null))
        val grey = Color.makeRGB(100, 100, 100)
        val before = colourThrough(assertNotNull(grades.at(grades.eraOf("2024-08-02")).of(whiteSagaText)), grey)
        val since = colourThrough(assertNotNull(grades.at(grades.eraOf("2025-04-11")).of(whiteSagaText)), grey)
        assertClose(Color.makeRGB(110, 110, 110), before)
        assertClose(Color.makeRGB(90, 100, 100), since)
    }

    // [actual]'s channels within one of [expected]'s.
    private fun assertClose(expected: Int, actual: Int) = listOf(Color::getR, Color::getG, Color::getB).forEach { channel ->
        val message = "expected ${Integer.toHexString(expected)}, got ${Integer.toHexString(actual)}"
        assertTrue(abs(channel(expected) - channel(actual)) <= 1, message)
    }

    // [colour] drawn through [filter].
    private fun colourThrough(filter: ColorFilter, colour: Int): Int {
        val bitmap = Bitmap().apply { allocN32Pixels(1, 1) }
        val paint = Paint().apply {
            color = colour
            colorFilter = filter
        }
        Canvas(bitmap).drawRect(Rect.makeWH(1f, 1f), paint)
        return bitmap.getColor(0, 0)
    }
}
