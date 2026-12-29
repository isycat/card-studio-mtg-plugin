package com.isycat.cardstudio.mtg.ui

import com.isycat.cardstudio.kit.ui.inlineSymbols
import com.isycat.cardstudio.mtg.model.CostWords
import kotlin.test.Test
import kotlin.test.assertEquals

class CostSymbolsTest {
    @Test
    fun `a typed cost shows each symbol it was typed as`() {
        val cost = "2whiteu"
        val shown = inlineSymbols(cost, FieldIcons.DISCS, CostWords::parse)
        assertEquals(listOf("2", "white", "u"), shown.map { cost.substring(it.range) })
    }
}
