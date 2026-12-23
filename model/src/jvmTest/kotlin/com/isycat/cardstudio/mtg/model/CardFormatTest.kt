package com.isycat.cardstudio.mtg.model

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.fail

/**
 * Files leave defaults out, so a format version's defaults are part of the format and must never change. This pins
 * every default of the current format. If it fails, a default (or a field) changed: put it back, or bump
 * [MtgCard.CURRENT_VERSION], add a migration in [CardCodec], and add a snapshot for the new version.
 */
class CardFormatTest {
    private fun snapshot(version: Int) = javaClass.getResource("/format/v$version-defaults.yaml")?.readText()

    @Test
    fun `the current format's defaults are the ones pinned for it`() {
        val actual = CardCodec.encodeWithDefaults(MtgCard()) +
            "\n# A picture and a text style at their defaults:\n" +
            CardCodec.encodeWithDefaults(
                MtgCard(art = listOf(ArtLayer(source = "a.png")), misc = Misc(textStyles = mapOf("name" to TextStyle()))),
            )
        val expected = snapshot(MtgCard.CURRENT_VERSION)
        if (expected == null) {
            val out = File("build/format/v${MtgCard.CURRENT_VERSION}-defaults.yaml")
            out.parentFile.mkdirs()
            out.writeText(actual)
            fail("No snapshot for format ${MtgCard.CURRENT_VERSION}; wrote one to ${out.absolutePath} to review and add")
        }
        assertEquals(expected, actual, "A default changed: see CardFormatTest's documentation")
    }

    @Test
    fun `a sparse format 1 file means the same card it always has`() {
        val card =
            CardCodec.decode(
                """
                version: 1
                design:
                  frame: m15
                  style: regular
                  colors: null
                name: Llanowar Elves
                cost: "[green]"
                """.trimIndent(),
            )
        // Format 1 printed the flavour text on Color only, so it still does.
        assertEquals(MtgCard(name = "Llanowar Elves", cost = "[green]", layers = mapOf("flavor" to listOf("Color"))), card)
        assertEquals(Misc(), card.misc)
        assertEquals(Rarity.COMMON, card.info.rarity)
    }

    @Test
    fun `a format 1 file that chose the flavour text's layers keeps them`() {
        val card =
            CardCodec.decode(
                """
                version: 1
                name: Llanowar Elves
                layers:
                  flavor: [White, Color]
                """.trimIndent(),
            )
        assertEquals(mapOf("flavor" to listOf("White", "Color")), card.layers)
        assertEquals(MtgCard.CURRENT_VERSION, card.version)
    }
}
