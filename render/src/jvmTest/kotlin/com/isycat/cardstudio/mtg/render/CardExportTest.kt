package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.kit.print.PrintSize
import com.isycat.cardstudio.mtg.model.MtgCard
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class CardExportTest {
    @BeforeTest
    fun graphics() = useComposeGraphics()

    /** "pokemon and magic cards might be 88.9x63.5/64/64.2 in our creators instead of 88x63, fix it". */
    @Test
    fun `a card prints 63 by 88 mm on the sheet, as do its layers`() {
        val elf = MtgCard(name = "Elf", type = "Creature — Elf", pt = "1/1")
        val scene = CardRenderer(AssetPack(emptyList())).scene(elf, ImageSource { null })
        val card = CardExport.draw(scene)
        assertEquals(63.0, PrintSize.mm(card.width), HALF_PIXEL_MM)
        assertEquals(88.0, PrintSize.mm(card.height), HALF_PIXEL_MM)
        for (part in CardExport.parts(scene)) {
            assertEquals(
                true,
                part.left + part.width <= card.width && part.top + part.height <= card.height,
                "${part.part.label} is on the card",
            )
        }
    }

    private companion object {
        val HALF_PIXEL_MM = 0.5 / PrintSize.PX_PER_MM
    }
}
