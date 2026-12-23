package com.isycat.cardstudio.mtg.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ManaCostTest {
    private fun cost(text: String) = ManaCost.parse(text)?.joinToString("") { it.token }

    @Test
    fun `quick costs read as their symbols`() {
        assertEquals("[2][white][blue]", cost("2wu"))
        assertEquals("[2][white][blue]", cost("2 white blue"))
        assertEquals("[2][white][blue]", cost("2WU"))
        assertEquals("[10][green]", cost("10g"))
        assertEquals("[X][red][red]", cost("xrr"))
        assertEquals("[green][red]", cost("gr"))
        assertEquals("[blue][green]", cost("blu, grn"))
        assertEquals("[white/blue][white/blue]", cost("w/u w/u"))
        assertEquals("[2/green]", cost("2/g"))
        assertEquals("[phyrexian green][1]", cost("phyrexian green 1"))
        assertEquals("[colorless][colorless]", cost("cc"))
        assertEquals("[white][blue]", cost("whiteblue"))
        assertEquals("[2][white][blue]", cost("2whtblu"))
        assertEquals("[black][red][red]", cost("blackredred"))
        assertEquals("[phyrexian green]", cost("gp"))
        assertEquals("[phyrexian green]", cost("phy g"))
        assertEquals("", cost(""))
    }

    @Test
    fun `pasted and written costs read too`() {
        assertEquals("[2][white][blue]", cost("{2}{W}{U}"))
        assertEquals("[3][black/green]", cost("{3}{B/G}"))
        assertEquals("[2][white][blue]", cost("[2] white [blue]"))
    }

    @Test
    fun `what isn't a cost isn't read as one`() {
        assertNull(cost("bl"))
        assertNull(cost("hello"))
        assertNull(cost("[nothing]"))
        assertEquals("hello [white]", ManaCost.normalise("hello {W}"))
    }

    @Test
    fun `colours come from quick costs as from tokens`() {
        assertEquals("WU", ManaCost.colorsOf("2uw"))
        assertEquals("BG", ManaCost.colorsOf("{3}{B/G}"))
        assertEquals(true, ManaCost.hasHybrid("w/u"))
        assertEquals(false, ManaCost.hasHybrid("wu"))
    }
}
