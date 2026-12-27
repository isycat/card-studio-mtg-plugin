package com.isycat.cardstudio.mtg.plugin

import com.isycat.cardstudio.mtg.TestCards
import com.isycat.cardstudio.mtg.model.ArtLayer
import com.isycat.cardstudio.mtg.model.CardCodec
import com.isycat.cardstudio.mtg.model.LayerTags
import com.isycat.cardstudio.mtg.model.Misc
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.session
import com.isycat.cardstudio.mtg.withArt
import kotlinx.coroutines.runBlocking
import toolkit.files.FilePath
import toolkit.files.systemFiles
import java.nio.file.Files
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Card files as the program prints them. */
class MagicCardsTest {
    private fun saved(name: String, text: String): FilePath =
        FilePath.of(Files.createTempDirectory("mtg-cards").resolve(name).apply { writeText(text) }.toString())

    private fun cards(card: MtgCard) = runBlocking { TestCards.game.cards(systemFiles, saved("Ink.mtgcard", CardCodec.encode(card))) }

    @Test
    fun `a card prints on White then Color, then its own tags as they first appear`() {
        val card = TestCards.elves.withArt().let {
            it.copy(
                layers = mapOf("name" to listOf("Foil", "Color")),
                art = it.art.map { a ->
                    a.copy(layers = listOf("Spot", LayerTags.WHITE))
                },
            )
        }
        val printed = cards(card).single()
        assertEquals("Ink", printed.name)
        assertEquals(listOf(LayerTags.WHITE, LayerTags.COLOR, "Foil", "Spot"), printed.layers.map { it.tag })
    }

    /** "pokemon and magic cards might be 88.9x63.5/64/64.2 in our creators instead of 88x63, fix it". */
    @Test
    fun `every layer is 63 by 88 mm at the sheet's resolution, and drawn the same each time`() {
        val color = cards(TestCards.elves).single().layers.single { it.tag == LayerTags.COLOR }
        assertEquals(2803 to 3915, color.widthPx to color.heightPx)
        val pixels = runBlocking { color.pixels() }
        assertEquals(2803 * 3915 * 4, pixels.size)
        assertContentEquals(pixels, runBlocking { color.pixels() })
    }

    @Test
    fun `a double-faced card prints a card for each face, the front first`() {
        val (front, back) = cards(TestCards.doubleFaced)
        assertEquals(listOf("Ink", "Ink (back)"), listOf(front.name, back.name))
        val pixels = listOf(front, back).map { face -> runBlocking { face.layers.single { it.tag == LayerTags.COLOR }.pixels() } }
        assertFalse(pixels[0].contentEquals(pixels[1]))
    }

    @Test
    fun `a card whose picture is gone still prints, and a file that isn't a card says why`() {
        assertTrue(cards(TestCards.elves.copy(art = listOf(ArtLayer("gone.png")))).single().layers.isNotEmpty())
        assertFailsWith<IllegalArgumentException> { runBlocking { TestCards.game.cards(systemFiles, saved("x.mtgcard", "not a card")) } }
    }

    @Test
    fun `a set symbol named by a set's code isn't a picture of the card's, and one from a file is`() {
        val art = TestCards.elves.withArt().session().art
        assertEquals(emptyList(), art.sources(TestCards.elves.copy(misc = Misc(setSymbol = "DSK", watermark = "guild-boros"))))
        assertEquals(listOf("mark.svg"), art.sources(TestCards.elves.copy(misc = Misc(setSymbol = "mark.svg"))))
    }
}
