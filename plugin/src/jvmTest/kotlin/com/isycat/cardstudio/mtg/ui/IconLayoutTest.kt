package com.isycat.cardstudio.mtg.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import com.isycat.cardstudio.kit.ui.IconLayout
import com.isycat.cardstudio.mtg.model.CostWords
import kotlin.test.Test
import kotlin.test.assertEquals

// The layout itself is the kit's (and tested there); this is the mana cost's reading of it.
class IconLayoutTest {
    @Test
    fun `a typed cost shows each symbol as an icon, as long as the words it was typed as`() {
        val cost = "2whiteu"
        val layout = IconLayout(cost, null, FieldIcons.DISCS, CostWords::parse)
        assertEquals(listOf("2", "white", "u"), layout.shown.map { it.token.name })
        val shown = layout.annotated(18.sp, Color.Red).text
        assertEquals(cost.length, shown.length)
        assertEquals(3, shown.count { it == IconLayout.ICON_CHAR })
    }
}
