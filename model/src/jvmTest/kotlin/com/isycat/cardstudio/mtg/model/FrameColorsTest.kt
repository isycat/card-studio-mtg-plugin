package com.isycat.cardstudio.mtg.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FrameColorsTest {
    private fun letters(cost: String, type: String, rules: String = "", pt: String = "") =
        FrameColors.lettersOf(MtgCard(cost = cost, type = type, rules = rules, pt = pt))

    @Test
    fun `a mono-coloured creature`() {
        val l = letters("[green]", "Creature — Elf", pt = "1/1")
        assertEquals("G", l.frame)
        assertEquals("G", l.rules)
        assertEquals("G", l.pt)
        assertNull(l.pinlineRight)
    }

    @Test
    fun `two colours are gold with split pinlines, a hybrid is split`() {
        val gold = letters("[red][white]", "Instant")
        assertEquals("M", gold.frame)
        assertEquals("R" to "W", gold.pinline to gold.pinlineRight)
        val hybrid = letters("[1][green/white][green/white]", "Creature — Ouphe", pt = "3/2")
        assertEquals("G" to "W", hybrid.frame to hybrid.frameRight)
        assertEquals("L", hybrid.typeTitle)
        assertEquals("C", hybrid.pt)
    }

    @Test
    fun `a land takes its colours from the mana it makes`() {
        val card = MtgCard(type = "Land", rules = "[tap]: Add [colorless].\n{T}: Add {B} or {G}.")
        assertEquals("BG", FrameColors.colorsOf(card))
        val l = FrameColors.lettersOf(card)
        assertEquals("L", l.frame)
        assertEquals("BL" to "GL", l.rules to l.rulesRight)
    }

    @Test
    fun `a basic land's colour is its one basic land type's`() {
        assertEquals('W', BasicLands.colorOf("Basic Land — Plains"))
        assertEquals('U', BasicLands.colorOf("Basic Snow Land - Island"))
        assertEquals('C', BasicLands.colorOf("Basic Land — Wastes"))
        assertNull(BasicLands.colorOf("Land — Forest Plains"))
        assertNull(BasicLands.colorOf("Basic Land — Forest Plains"))
        assertNull(BasicLands.colorOf("Basic Land"))
    }

    @Test
    fun `vehicles and artifacts`() {
        val l = letters("[2]", "Artifact — Vehicle", pt = "3/3")
        assertEquals("V", l.frame)
        assertEquals("V", l.pt)
        assertEquals("A", l.rules)
    }
}
