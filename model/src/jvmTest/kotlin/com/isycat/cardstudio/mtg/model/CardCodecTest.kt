package com.isycat.cardstudio.mtg.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import toolkit.files.FilePath

class CardCodecTest {
    private val sheoldred =
        MtgCard(
            name = "Sheoldred, the Apocalypse",
            cost = "[2][black][black]",
            type = "Legendary Creature — Phyrexian Praetor",
            rules = "Deathtouch\nWhenever you draw a card, you gain 2 life.",
            pt = "4/5",
            info = CardInfo(set = "DMU", number = "107", rarity = Rarity.MYTHIC, artist = "Chris Rahn"),
            layers = mapOf("name" to listOf("Color")),
        )

    @Test
    fun `a card survives a save and load`() {
        assertEquals(sheoldred, CardCodec.decode(CardCodec.encode(sheoldred)))
    }

    @Test
    fun `text YAML would misread is kept as written`() {
        val card =
            MtgCard(
                name = "[tap] first: # not a comment",
                cost = "{2}{U}",
                pt = "*/1+*",
                flavor = "Line one.\n\nLine two, 'quoted' and \"double\".",
                info = CardInfo(number = "0005", language = "null", artist = "true"),
            )
        assertEquals(card, CardCodec.decode(CardCodec.encode(card)))
    }

    @Test
    fun `files are written with defaults left out and the design spelled out`() {
        val text = CardCodec.encode(sheoldred)
        assertTrue(text.startsWith("version: ${MtgCard.CURRENT_VERSION}\n"), text)
        assertTrue("frame: m15" in text && "style: regular" in text && "colors: null" in text, text)
        assertTrue("misc:" !in text && "flavor:" !in text && "art:" !in text, text)
        assertTrue("rarity: mythic" in text, text)
    }

    @Test
    fun `a newer file says so`() {
        val e = assertFailsWith<IllegalArgumentException> { CardCodec.decode("version: 99\nname: X\n") }
        assertTrue("newer" in e.message.orEmpty())
    }

    @Test
    fun `something else isn't taken for a card`() {
        assertFailsWith<IllegalArgumentException> { CardCodec.decode("name: X\n") }
    }

    @Test
    fun `pictures are kept by their whole paths`() {
        val dir = FilePath.of("/home/cards")
        val card =
            MtgCard(
                art = listOf(ArtLayer("art/sheoldred.png"), ArtLayer(dir.resolve("x.png").text), ArtLayer("https://example.com/a.png")),
                misc = Misc(setSymbol = "DSK", watermark = "marks/phyrexian.svg"),
            )
        val whole = CardCodec.withWholePaths(card, dir)
        assertEquals(dir.resolve("art/sheoldred.png").text, whole.art[0].source)
        assertEquals(dir.resolve("x.png").text, whole.art[1].source)
        assertEquals("https://example.com/a.png", whole.art[2].source)
        assertEquals("DSK", whole.misc.setSymbol)
        assertEquals(dir.resolve("marks/phyrexian.svg").text, whole.misc.watermark)
        assertEquals(dir.resolve("x.png").text, CardCodec.pathFor(dir.resolve("art/../x.png")))
    }

    @Test
    fun `a double-faced card keeps its back face, with the back's own pictures made whole`() {
        val card =
            MtgCard(
                name = "Delver of Secrets",
                cost = "[blue]",
                design = Design(faceIcons = FaceIcons.SUN_MOON),
                back = MtgCard(name = "Insectile Aberration", pt = "3/2", art = listOf(ArtLayer("back.png"))),
            )
        val read = CardCodec.decode(CardCodec.encode(card))
        assertEquals(card, read)
        assertEquals("Insectile Aberration", read.face(Face.BACK).name)
        assertEquals(read, read.face(Face.FRONT))
        val dir = FilePath.of("/home/cards")
        assertEquals(CardCodec.pathFor(dir.resolve("back.png")), CardCodec.withWholePaths(read, dir).back?.art?.single()?.source)
    }

    @Test
    fun `a single-faced card shows its front for either face, and unknown face icons are the triangles`() {
        val card = MtgCard(name = "Opt", design = Design(faceIcons = "spirals"))
        assertEquals(card, card.face(Face.BACK))
        assertEquals(FaceIcons.TRIANGLES, FaceIcons.of(card))
    }
}
