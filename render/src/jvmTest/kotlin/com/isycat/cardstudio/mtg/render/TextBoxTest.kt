package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.mtg.render.frame.Piece
import com.isycat.cardstudio.mtg.render.frame.RunStyle
import com.isycat.cardstudio.mtg.render.frame.TextBox
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TextBoxTest {
    private val text = CardText(AssetPack(emptyList()))

    private val ability = "Return target spell or creature to its owner’s hand. Draw a card, then discard a card."

    @Test
    fun `a paragraph's lines step a little less than the text size`() {
        val box = TextBox(Box(100f, 0f, 700f, 2000f), 60f, verticalCenter = false)
        val baselines = box.layout(text.rules(ability, "")).baselines()
        assertTrue(baselines.size >= 3, "the ability wraps")
        baselines.zipWithNext { a, b -> assertEquals(60f * TextBox.LINE_PITCH, b - a, 0.01f) }
    }

    @Test
    fun `paragraphs step a line and the paragraph gap apart, whatever the size`() {
        val box = TextBox(Box(100f, 0f, 1700f, 2000f), 60f, verticalCenter = false)
        val baselines = box.layout(text.rules("Flying\nHaste", "")).baselines()
        assertEquals(60f * TextBox.LINE_PITCH + TextBox.PARAGRAPH_GAP, baselines[1] - baselines[0], 0.01f)
    }

    @Test
    fun `the flavour text starts a line's step and the bar's own height under the rules, whatever the size`() {
        val bar = Surface.makeRasterN32Premul(4, 4).makeImageSnapshot()
        val roman = RunStyle(Fonts.PLANTIN)
        val italic = RunStyle(Fonts.PLANTIN, italic = true)
        val pieces = text.pieces("Draw a card.", roman) + Piece.Break() + Piece.Bar(bar) + Piece.Break() + text.pieces("A cat.", italic)
        for (size in listOf(60f, 100f)) {
            val baselines = TextBox(Box(100f, 0f, 1700f, 2000f), size, verticalCenter = false).layout(pieces).baselines()
            assertEquals(size * TextBox.LINE_PITCH + TextBox.BAR_LINE, baselines[1] - baselines[0], 0.01f)
        }
    }

    @Test
    fun `a line over the holo stamp stays above it, and a line short of it goes on down beside it`() {
        val roman = RunStyle(Fonts.PLANTIN)
        val pieces = text.pieces("Draw a card, then discard a card.", roman) + Piece.Break() + text.pieces("Yes.", roman)
        val stamp = TextBox.Stamp(400f, 600f, 100f)
        val laid = TextBox(Box(100f, 0f, 1700f, 200f), 60f, stamp = stamp).layout(pieces)
        assertEquals(60f, laid.size, "both lines fit at full size, though both together are taller than the room over the stamp")
        // A line's box ends 0.3 of the size under its baseline.
        val (over, beside) = laid.baselines().map { it + 60f * (1 - TextBox.BASELINE) }
        assertEquals(200f - stamp.height, over, 0.01f)
        assertTrue(beside > 200f - stamp.height)
    }

    @Test
    fun `a word over the power and toughness box keeps its baseline clear above it, the block moving up for it`() {
        val roman = RunStyle(Fonts.PLANTIN)
        val pt = Rect.makeLTRB(1000f, 150f, 1800f, 300f)
        fun laid(last: String) = TextBox(Box(100f, 0f, 1700f, 200f), 60f, under = listOf(pt))
            .layout(text.pieces("Draw a card.", roman) + Piece.Break() + text.pieces(last, roman))
        // Centred, the last line's baseline would sit about 145 down.
        val over = laid("Return target spell or creature to its owner’s hand.")
        assertEquals(60f, over.size)
        assertEquals(pt.top - TextBox.UNDER_GAP, over.baselines().last(), 0.01f)
        assertTrue(laid("Yes.").baselines().last() > pt.top - TextBox.UNDER_GAP, "a line short of the box stays centred")
    }

    @Test
    fun `a centred block's first and last baselines sit either side of the box's middle, whatever the size`() {
        for (size in listOf(60f, 100f)) {
            for (rules in listOf("Flying", ability)) {
                val baselines = TextBox(Box(100f, 200f, 1700f, 1000f), size, middle = 0.4f).layout(text.rules(rules, "")).baselines()
                assertEquals(200f + 1000f * 0.4f, (baselines.first() + baselines.last()) / 2, 0.01f)
            }
        }
    }

    @Test
    fun `a line breaks after a number as after any word, as printed cards do`() {
        val roman = RunStyle(Fonts.PLANTIN)
        // Room for "Dawnsire deals 100" on the first line, but not for "damage" after it (Dawnsire, EOE).
        val width = Fonts.line("Dawnsire deals 100", Fonts.font(Fonts.PLANTIN, 60f)).width + 5f
        val words = TextBox(Box(0f, 0f, width, 2000f), 60f, verticalCenter = false)
            .layout(text.pieces("Dawnsire deals 100 damage", roman))
            .items.filterIsInstance<TextBox.Item.Text>()
        val (deals, hundred, damage) = words.drop(1).map { it.baseline }
        assertEquals(deals, hundred)
        assertTrue(damage > hundred, "damage goes down a line")
    }

    // The laid-out words' baselines, top first.
    private fun TextBox.Laid.baselines(): List<Float> = items.filterIsInstance<TextBox.Item.Text>().map { it.baseline }.distinct().sorted()
}
