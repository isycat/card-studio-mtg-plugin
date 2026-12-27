package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.kit.text.inkOf
import com.isycat.cardstudio.mtg.model.CardInfo
import com.isycat.cardstudio.mtg.model.Labels
import com.isycat.cardstudio.mtg.model.Misc
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.Rarity
import com.isycat.cardstudio.mtg.render.frame.M15Layout
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CollectorLineTest {
    @Test
    fun `the letter is the rarity's, the card's own, or none`() {
        fun first(rarityText: String?) = CollectorLine(card(rarityText), 2026, false, null).lines().first().first()
        assertEquals("U", first(null))
        assertEquals("P", first("P"))
        assertEquals("0", first(""))
    }

    @Test
    fun `today's cards print the letter before the number, and the note after them over the brush`() {
        val line = CollectorLine(card(null).copy(misc = Misc(note = "Promo Pack", labels = Labels(legal = ""))), 2026, false, null)
        assertEquals(listOf("U", "0", "4", "3", "2", "Promo Pack"), line.lines().first())
    }

    @Test
    fun `older cards print the number spread under the set code, then the letter`() {
        val old = card(null).let { it.copy(info = it.info.copy(number = "123/274")) }
        assertEquals(listOf("1", "2", "3", "/", "2", "7", "4", "U"), CollectorLine(old, 2026, false, null).lines().first())
    }

    @Test
    fun `the number starts at its stop after any letter, or a set gap after a long one`() {
        fun digitAfter(letter: String) = CollectorLine(card(letter), 2026, false, null).boxes().first().let { it[it.size - 4].second }
        val font = Fonts.font(Fonts.GOTHAM, M15Layout.INFO_SIZE)
        val ink = M15Layout.INFO_NUMBER_INK_X - font.measureText("0").left
        assertEquals(ink, digitAfter("U").left, 0.01f)
        assertEquals(ink, digitAfter("M").left, 0.01f)
        val (letter, digit) = CollectorLine(card("PRERELEASE"), 2026, false, null).boxes().first()
        assertEquals(M15Layout.INFO_NUMBER_GAP, digit.second.left - letter.second.right, 0.01f)
    }

    @Test
    fun `both lines print shorter than the font sets them, though as wide`() {
        val font = Fonts.font(Fonts.GOTHAM, M15Layout.INFO_SIZE)
        val tall = Fonts.line("0", font).let { it.descent - it.ascent }
        val (top, middle) = CollectorLine(card(null), 2026, false, null).boxes()
        val digit = top[1].second
        assertEquals(tall * M15Layout.INFO_NUMBER_HEIGHT, digit.height, 0.01f)
        assertEquals(Fonts.line("0", font).width, digit.width, 0.01f)
        assertEquals(tall * M15Layout.INFO_CODE_HEIGHT, middle.first().second.height, 0.01f)
    }

    @Test
    fun `the language starts at its own place whatever the set code, with the bullet halfway between`() {
        fun middle(set: String) = CollectorLine(card(null).let { it.copy(info = it.info.copy(set = set)) }, 2026, false, null).boxes()[1]
        val fra = middle("FRA")
        val hob = middle("HOB")
        assertEquals(listOf("FRA", "•", "EN"), fra.map { it.first })
        assertEquals(fra[2].second.left, hob[2].second.left, 0.01f)
        for (line in listOf(fra, hob)) {
            val (code, bullet, language) = line.map { it.second }
            assertTrue(abs((bullet.left + bullet.right) / 2 - (code.right + language.left) / 2) < 4f, "the bullet sits halfway")
        }
        assertTrue(middle("ABCDEFG")[2].second.left > fra[2].second.left, "a long code moves the language on")
    }

    @Test
    fun `the legal line ends at its right edge, and moves down past the power and toughness box`() {
        fun legal(hasPt: Boolean) =
            CollectorLine(card(null).copy(misc = Misc()), 2026, hasPt, null).boxes().flatten().single { "Wizards" in it.first }.second
        assertEquals(M15Layout.LEGAL_RIGHT, legal(false).right, 0.01f)
        assertEquals(M15Layout.LEGAL_PT_SHIFT, legal(true).top - legal(false).top, 0.01f)
    }

    // No legal line, which reaches across to the right edge whatever the rarity mark.
    @Test
    fun `an artist's nickname is printed in curled quotes`() {
        val kafis = card(null).let { it.copy(info = it.info.copy(artist = "Kasia 'Kafis' Zielińska")) }
        val lines = CollectorLine(kafis, 2026, false, null).lines()
        assertTrue("Kasia \u2018Kafis\u2019 Zielińska" in lines.flatten(), lines.toString())
    }

    private fun card(rarityText: String?) = MtgCard(
        info = CardInfo(set = "FRA", number = "0432", rarity = Rarity.UNCOMMON, rarityText = rarityText),
        misc = Misc(labels = Labels(legal = "")),
    )

    @Test
    fun `text's ink is the box Skia measures`() {
        val font = Fonts.font(Fonts.GOTHAM, 40f)
        listOf("TST", "•", "A Tester", " x ", "", "©ž").forEach { assertEquals(font.measureText(it), font.inkOf(it), it) }
    }
}
