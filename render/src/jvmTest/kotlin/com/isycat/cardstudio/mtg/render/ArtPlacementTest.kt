package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.mtg.model.ArtLayer
import com.isycat.cardstudio.mtg.model.ArtPlacement
import com.isycat.cardstudio.mtg.model.CardElement
import com.isycat.cardstudio.mtg.model.LayerTags
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.TextStyle
import com.isycat.cardstudio.mtg.render.frame.M15Frames
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Surface
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ArtPlacementTest {
    // Any picture the frame asks for: a small opaque square, so every layer draws.
    private val square = Surface.makeRasterN32Premul(4, 4).apply { canvas.clear(0xFF808080.toInt()) }.makeImageSnapshot()
    private val pack =
        AssetPack(
            listOf(
                AssetPack.Root { path ->
                    when {
                        path.endsWith(".png") -> square.encodeToData(EncodedImageFormat.PNG)?.bytes
                        path.endsWith(".svg") -> DISC.toByteArray()
                        else -> null
                    }
                },
            ),
        )
    private val renderer = CardRenderer(pack)
    private val card = MtgCard(name = "Elf", cost = "[g]", type = "Legendary Creature — Elf", pt = "1/1")

    private fun labels(placement: ArtPlacement): List<String> =
        renderer.scene(card.copy(art = listOf(ArtLayer("art.png", placement))), ImageSource { square }).parts.map { it.label }

    @Test
    fun `under the frame, the picture is below it`() {
        assertEquals(listOf("Picture 1", "Frame"), labels(ArtPlacement.BEHIND_FRAME).take(2))
    }

    @Test
    fun `over the border, the frame splits around the picture, the boxes over it`() {
        assertEquals(listOf("Frame border", "Picture 1", "Frame boxes"), labels(ArtPlacement.ABOVE_BORDER).take(3))
    }

    @Test
    fun `over the frame, the picture is under the text`() {
        val labels = labels(ArtPlacement.ABOVE_FRAME)
        assertEquals(listOf("Frame", "Picture 1"), labels.take(2))
        assertTrue(labels.indexOf("Picture 1") < labels.indexOf("Name"))
    }

    @Test
    fun `over everything, the picture is last`() {
        assertEquals("Picture 1", labels(ArtPlacement.ABOVE_TEXT).last())
    }

    @Test
    fun `a picture on its own print layers goes on those, the rest on the artwork's`() {
        val art = listOf(ArtLayer("art.png"), ArtLayer("white.png", layers = listOf(LayerTags.WHITE)))
        val parts = renderer.scene(card.copy(art = art), ImageSource { square }).parts.associateBy { it.key }
        assertEquals(listOf(LayerTags.COLOR), parts.getValue("art:0").tags)
        assertEquals(listOf(LayerTags.WHITE), parts.getValue("art:1").tags)
        assertTrue(parts.getValue("art:1").whiteOnly && !parts.getValue("art:0").whiteOnly)
    }

    @Test
    fun `a hidden picture is left out of the card`() {
        val art = listOf(ArtLayer("shown.png"), ArtLayer("hidden.png", hidden = true))
        val keys = renderer.scene(card.copy(art = art), ImageSource { square }).parts.map { it.key }
        assertTrue("art:0" in keys && "art:1" !in keys)
    }

    @Test
    fun `pictures are named as the Artwork list shows them, the top one first`() {
        val art = listOf(ArtLayer("bottom.png"), ArtLayer("top.png"))
        val parts = renderer.scene(card.copy(art = art), ImageSource { square }).parts.associateBy { it.key }
        assertEquals("Picture 1", parts.getValue("art:1").label)
        assertEquals("Picture 2", parts.getValue("art:0").label)
    }

    private val texts = card.copy(
        rules = "[t]: Add [g].",
        flavor = "Flavour",
        info = card.info.copy(set = "DSK", number = "1", artist = "A"),
    )

    @Test
    fun `black text is printed on Color alone, white text on White too`() {
        val parts = renderer.scene(texts, ImageSource { square }).parts.filter { it.element.id in TEXTS && !it.whiteOnly }
        assertEquals(TEXTS, parts.map { it.element.id }.toSet())
        parts.forEach {
            val tags = if (it.element == CardElement.INFO) listOf(LayerTags.WHITE, LayerTags.COLOR) else listOf(LayerTags.COLOR)
            assertEquals(tags, it.tags, it.label)
        }
    }

    @Test
    fun `the symbols in black text have white under them, and the mana cost stays on both`() {
        val scene = renderer.scene(texts, ImageSource { square })
        val under = scene.parts.single { it.whiteOnly && it.element == CardElement.RULES }
        assertEquals("Rules text symbols", under.label)
        assertEquals(scene.parts.first { it.element == CardElement.RULES }.bounds, under.bounds)
        assertTrue(scene.parts.none { it.whiteOnly && it.element == CardElement.FLAVOR }, "the flavour has no symbols")
        assertEquals(listOf(LayerTags.WHITE, LayerTags.COLOR), scene.parts.single { it.element == CardElement.COST }.tags)
        assertEquals(listOf(LayerTags.COLOR), scene.layerDefaultsOf(CardElement.RULES))
        assertEquals(listOf(LayerTags.WHITE, LayerTags.COLOR), scene.layerDefaultsOf(CardElement.INFO))
    }

    @Test
    fun `text in another colour goes on White too, and the card's own choice of layers wins`() {
        val styled = texts.copy(
            misc = texts.misc.copy(textStyles = mapOf("name" to TextStyle(color = "#ffffff"))),
            layers = mapOf("rules" to listOf(LayerTags.WHITE, LayerTags.COLOR)),
        )
        val scene = renderer.scene(styled, ImageSource { square })
        assertEquals(listOf(LayerTags.WHITE, LayerTags.COLOR), scene.parts.single { it.element == CardElement.NAME }.tags)
        assertEquals(listOf(LayerTags.WHITE, LayerTags.COLOR), scene.parts.single { it.element == CardElement.RULES }.tags)
        assertEquals(listOf(LayerTags.COLOR), scene.layerDefaultsOf(CardElement.RULES), "the default is still black text's")
    }

    @Test
    fun `the border, the frame around the art and the crown's cover are the outer frame`() {
        val (outer, boxes) = M15Frames.split(M15Frames.layers(card))
        assertTrue(outer.isNotEmpty() && outer.all { it.name.endsWith("Frame") || it.name.endsWith("Border") || it.name.endsWith("Cover") })
        assertTrue(boxes.any { it.name.endsWith("Rules") } && boxes.any { it.name.endsWith("Legend Crown") })
    }

    private companion object {
        val TEXTS = setOf("name", "type", "rules", "flavor", "pt", "info")

        // Any symbol: a grey disc.
        const val DISC = """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 10 10"><circle cx="5" cy="5" r="5" fill="#ccc"/></svg>"""
    }
}
