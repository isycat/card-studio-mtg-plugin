package com.isycat.cardstudio.mtg.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ManaSymbolsTest {
    private fun name(token: String) = ManaSymbols.of(token)?.name

    @Test
    fun `names, letters and the Oracle's codes find the same symbols`() {
        assertEquals("white", name("white"))
        assertEquals("white", name("W"))
        assertEquals("white/blue", name("U/W"))
        assertEquals("white/blue", name("blue/white"))
        assertEquals("white/blue", name("wu"))
        assertEquals("2/blue", name("2/U"))
        assertEquals("phyrexian white", name("W/P"))
        assertEquals("phyrexian white", name("phyrexian white"))
        assertEquals("phyrexian white/blue", name("W/U/P"))
        assertEquals("colorless/white", name("C/W"))
        assertEquals("tap", name("T"))
        assertEquals("untap", name("Q"))
        assertEquals("12", name("12"))
        assertEquals("X", name("x"))
    }

    @Test
    fun `the Oracle's P on its own is a pawprint, drawn smaller, as an older phyrexian token drew it`() {
        assertEquals("pawprint", name("P"))
        assertEquals("pawprint", name("paw"))
        assertEquals("pawprint", name("phyrexian"))
        assertTrue(ManaSymbols.of("P")!!.scale < 1f)
    }

    @Test
    fun `clear abbreviations work and unclear ones don't`() {
        assertEquals("blue", name("blu"))
        assertEquals("green", name("grn"))
        assertEquals("black", name("blk"))
        assertEquals("white", name("wht"))
        assertEquals("phyrexian white", name("phy white"))
        assertNull(name("bl"))
        assertNull(name("bla bla"))
        assertNull(name(""))
    }

    @Test
    fun `every symbol has a unique name that finds itself`() {
        assertEquals(ManaSymbols.ALL.size, ManaSymbols.ALL.map { it.name }.toSet().size)
        ManaSymbols.ALL.forEach { assertEquals(it, ManaSymbols.of(it.name), it.name) }
        ManaSymbols.ALL.forEach { assertEquals(it, ManaSymbols.of(it.oracle), it.oracle) }
    }

    @Test
    fun `a cost's colours and hybrids`() {
        assertEquals("WU", ManaSymbols.colorsOf("[2][blue][white]"))
        assertEquals("BG", ManaSymbols.colorsOf("{1}{G/B}"))
        assertTrue(ManaSymbols.hasHybrid("{1}{G/W}{G/W}"))
        assertTrue(!ManaSymbols.hasHybrid("[red][white]"))
    }
}
