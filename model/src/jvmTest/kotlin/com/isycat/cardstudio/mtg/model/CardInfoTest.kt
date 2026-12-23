package com.isycat.cardstudio.mtg.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CardInfoTest {
    private fun roundTrip(card: MtgCard) = CardCodec.decode(CardCodec.encode(card))

    @Test
    fun `a rarity mark of the card's own, or none, is kept, and the letter isn't written`() {
        val words = MtgCard(info = CardInfo(rarity = Rarity.UNCOMMON, rarityText = "Promo Pack"))
        assertEquals(words, roundTrip(words))
        assertTrue("rarityText: Promo Pack" in CardCodec.encode(words))
        val none = MtgCard(info = CardInfo(rarityText = ""))
        assertEquals("", roundTrip(none).info.rarityText)
        val letter = MtgCard(info = CardInfo(rarity = Rarity.UNCOMMON))
        assertFalse("rarityText" in CardCodec.encode(letter))
        assertEquals(null, roundTrip(letter).info.rarityText)
    }
}
