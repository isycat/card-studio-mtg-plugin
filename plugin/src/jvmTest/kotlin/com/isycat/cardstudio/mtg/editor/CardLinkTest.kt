package com.isycat.cardstudio.mtg.editor

import com.isycat.cardstudio.kit.editor.CardLinks
import com.isycat.cardstudio.mtg.model.CardCodec
import com.isycat.cardstudio.mtg.plugin.MtgGenerator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CardLinkTest {
    private val card =
        CardCodec.decode(
            """
        version: 1
        design:
          frame: m15
          style: regular
          colors: null
        name: Kitchen Finks
        cost: "[1][green/white][green/white]"
        type: Creature — Ouphe
        rules: |-
          When Kitchen Finks enters, you gain 2 life.
          Persist (When this creature dies, if it had no -1/-1 counters on it, return it to the battlefield under its owner's control with a -1/-1 counter on it.)
        flavor: '"Accept the gift, accept the debt."'
        pt: 3/2
        info:
          set: SHM
          number: "229"
          rarity: uncommon
          artist: Kev Walker
        art:
        - source: https://cards.scryfall.io/art_crop/front/0/5/0516b7ce-37a8-4c71-9f60-4d5d9e7d8a0a.jpg
            """.trimIndent(),
        )

    /** Copy link, a short link that opens the same card. */
    @Test
    fun `a card goes into a link and comes back the same`() {
        val link = CardLinks.link("https://example.web.app/", MtgGenerator.ID, CardCodec.encode(card))
        val linked = assertNotNull(CardLinks.read(link.substringAfter('#')))
        assertEquals(MtgGenerator.ID, linked.generatorId)
        assertEquals(CardCodec.decode(CardCodec.encode(card)), CardCodec.decode(linked.card))
        println("A MTG card's link: ${link.length} characters, for ${CardCodec.encode(card).length} of card text")
        assertTrue(link.length < 1000, "${link.length} characters")
    }
}
