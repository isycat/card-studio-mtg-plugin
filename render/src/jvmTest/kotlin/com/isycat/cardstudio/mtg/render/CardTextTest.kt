package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.mtg.render.frame.Piece
import com.isycat.cardstudio.mtg.render.frame.TextBox
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CardTextTest {
    private val text = CardText(AssetPack(emptyList()))

    private val charm = "Choose one —\n• Draw a card.\n• Return target spell or creature to its owner’s hand.\nFlash"

    @Test
    fun `a modal spell's modes follow their header with a smaller gap than the next ability's`() {
        val breaks = text.rules(charm, "").filterIsInstance<Piece.Break>()
        assertEquals(
            listOf(Piece.Break(TextBox.MODE_GAP), Piece.Break(TextBox.MODE_GAP), Piece.Break(pixels = TextBox.PARAGRAPH_GAP)),
            breaks,
        )
        assertEquals(2, text.rules(charm, "").count { it == Piece.Hang })
    }

    @Test
    fun `a mode's wrapped lines start under its text, not under its bullet`() {
        val box = TextBox(Box(100f, 0f, 900f, 2000f), 60f, verticalCenter = false)
        val lines = box.layout(text.rules("• Return target spell or creature to its owner’s hand.", "")).lines()
        assertTrue(lines.size >= 2, "the mode wraps")
        val bullet = lines[0][0]
        val modeText = lines[0][1]
        assertEquals(100f, bullet.x)
        assertTrue(modeText.x > bullet.x)
        lines.drop(1).forEach { assertEquals(modeText.x, it[0].x) }
    }

    @Test
    fun `an ability that isn't a mode wraps to the left edge`() {
        val box = TextBox(Box(100f, 0f, 900f, 2000f), 60f, verticalCenter = false)
        val lines = box.layout(text.rules("Return target spell or creature to its owner’s hand. Draw a card.", "")).lines()
        assertTrue(lines.size >= 2, "the ability wraps")
        lines.forEach { assertEquals(100f, it[0].x) }
    }

    @Test
    fun `a spree card's modes are paragraphs that start with their plus and wrap to the left edge, as printed`() {
        val spree = "Spree (Choose one or more additional costs.)\n+ [1] — Draw a card.\n+ [2][u] — Tap target creature."
        val pieces = text.rules(spree, "")
        assertEquals(List(2) { Piece.Break(pixels = TextBox.PARAGRAPH_GAP) }, pieces.filterIsInstance<Piece.Break>())
        assertEquals(0, pieces.count { it == Piece.Hang })
        assertEquals(2, pieces.filterIsInstance<Piece.Word>().count { it.text == "+" })
        assertEquals(0, text.rules("+1/+1 counters.\nThey get +2/+2.", "").count { it == Piece.Hang })
    }

    @Test
    fun `a card with only flavour text has no bar over it`() {
        val pieces = text.rules("", "Just a cat.")
        assertTrue(pieces.none { it is Piece.Bar || it is Piece.Break })
    }

    @Test
    fun `a flavour word written like *this* is set upright among the italics, without its asterisks`() {
        val words = text.rules("", "\u201cLaughing at you? No, no, I\u2019m laughing *as* you!\u201d").filterIsInstance<Piece.Word>()
        assertTrue(words.none { '*' in it.text })
        assertEquals(listOf("as"), words.filterNot { it.style.italic }.map { it.text })
    }

    @Test
    fun `a closing quote after a full stop is set tight, as printed`() {
        val italic = Fonts.font(Fonts.PLANTIN, 100f, italic = true)
        val apart = Fonts.line(".", italic).width + Fonts.line("\u201d", italic).width
        assertTrue(Fonts.line(".\u201d", italic).width < apart - 10f)
    }

    // The laid-out words, line by line (by baseline), each line left to right.
    private fun TextBox.Laid.lines(): List<List<TextBox.Item.Text>> =
        items.filterIsInstance<TextBox.Item.Text>().groupBy { it.baseline }.toSortedMap().values.map { line -> line.sortedBy { it.x } }

    @Test
    fun `a case's To solve and Solved sections each start after a rule, and aren't set as ability words`() {
        val bars = CardText(AssetPack(listOf(AssetPack.Root { path -> if (path == CardText.SECTION_RULE) RULE else null })))
        val rules = "You may play an additional land.\nTo solve — You control seven lands.\nSolved — Draw a card."
        val pieces = bars.rules(rules, "", caseBars = true)
        assertEquals(2, pieces.count { it is Piece.Bar })
        assertEquals(0, bars.rules(rules, "").count { it is Piece.Bar })
        val italic = pieces.filterIsInstance<Piece.Word>().filter { it.style.italic }.map { it.text }
        assertTrue("To" !in italic && "Solved" !in italic, "$italic")
    }

    @Test
    fun `a class's reminder comes apart from its first level, with a rule under it, when it has a line of its own`() {
        val rules = CardText(AssetPack(listOf(AssetPack.Root { path -> if (path == CardText.SECTION_RULE) RULE else null })))
        val level = "(Gain the next level as a sorcery to add its ability.)\nYou have no maximum hand size."
        val (reminder, rest) = rules.classReminder(level, italicReminders = true, hideReminders = false)!!
        assertEquals(1, reminder.count { it is Piece.Bar })
        assertTrue(reminder.filterIsInstance<Piece.Word>().all { it.style.italic })
        assertEquals("You have no maximum hand size.", rest)
        assertNull(rules.classReminder(level, italicReminders = true, hideReminders = true))
        assertNull(rules.classReminder("You have no maximum hand size.\nFlying", italicReminders = true, hideReminders = false))
    }

    private companion object {
        val RULE = """<svg xmlns="http://www.w3.org/2000/svg" width="4" height="4"/>""".toByteArray()
    }
}
