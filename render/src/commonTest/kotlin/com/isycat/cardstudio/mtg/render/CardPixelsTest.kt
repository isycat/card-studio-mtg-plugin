package com.isycat.cardstudio.mtg.render

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import com.isycat.cardstudio.mtg.model.CardCodec
import com.isycat.cardstudio.mtg.model.MtgCard
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The native program draws a card to the same pixels as the JVM, where the plugins ran at first. Only checked on Linux:
 * other systems draw letters' edges their own way.
 */
class CardPixelsTest {
    @Test
    fun `cards are drawn to the same pixels as ever`() {
        if (!runsOnLinux) return
        useComposeGraphics()
        assertEquals(PIXELS, CARDS.mapValues { (_, card) -> hash(CardExport.draw(sceneOf(CardCodec.decode(card)), LONG_SIDE)) })
    }

    private fun sceneOf(card: MtgCard): CardScene =
        CardRenderer(AssetPack(listOf(AssetPack.BUNDLED))).scene(card, { if (it == "art.png") picture else null }, YEAR)

    /** A picture with every colour and a soft edge, so the artwork's placing, colour and blur settings all show. */
    private val picture: Image = run {
        val pixels = ByteArray(SIDE * SIDE * BYTES)
        for (y in 0 until SIDE) {
            for (x in 0 until SIDE) {
                val at = (y * SIDE + x) * BYTES
                pixels[at] = x.toByte()
                pixels[at + 1] = y.toByte()
                pixels[at + 2] = (x xor y).toByte()
                pixels[at + 3] = minOf(x * 4, 255).toByte()
            }
        }
        Image.makeRaster(ImageInfo(SIDE, SIDE, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL), pixels, SIDE * BYTES)
    }

    // FNV-1a over the picture's pixels, as eight hex digits a card.
    private fun hash(image: ImageBitmap): String {
        val info = ImageInfo(image.width, image.height, ColorType.RGBA_8888, ColorAlphaType.PREMUL)
        val pixels = checkNotNull(image.asSkiaBitmap().readPixels(info, image.width * BYTES, 0, 0))
        val hash = pixels.fold(FNV_OFFSET) { hash, byte -> (hash xor byte.toUByte().toUInt()) * FNV_PRIME }
        return hash.toString(HEX).padStart(HEX_DIGITS, '0')
    }

    private companion object {
        const val LONG_SIDE = 1400
        const val SIDE = 256
        const val BYTES = 4
        const val FNV_OFFSET = 2166136261u
        const val FNV_PRIME = 16777619u
        const val HEX = 16
        const val HEX_DIGITS = 8
        const val YEAR = 2026

        /** Each card's pixels, by [hash]. */
        val PIXELS = mapOf(
            "creature" to "67669a9b",
            "planeswalker" to "a53fd22f",
        )

        val CARDS = mapOf(
            "creature" to """
                version: 1
                design:
                  frame: m15
                  style: regular
                  colors: null
                name: Test Ouphe
                cost: "[1][green/white][green/white]"
                type: Creature — Ouphe
                rules: |-
                  When Test Ouphe enters, you gain 2 life. [T]: Add [G].
                  Persist (When this creature dies, if it had no -1/-1 counters on it, return it to the battlefield under its owner's control with a -1/-1 counter on it.)
                flavor: '"Accept the test."'
                pt: 3/2
                info:
                  set: TST
                  number: "229"
                  rarity: uncommon
                  artist: A Tester
                art:
                - source: art.png
                  x: 0.1
                  scale: 0.8
                  rotation: 12.0
                """.trimIndent(),
            "planeswalker" to """
                version: 1
                design:
                  frame: m15
                  style: regular
                  colors: null
                name: Tess, the Tester
                cost: "[2][U][U]"
                type: Legendary Planeswalker — Tess
                rules: |-
                  +1: Draw a card.
                  −2: Return target creature to its owner's hand.
                  −7: Tap all permanents target opponent controls.
                loyalty: "4"
                art:
                - source: art.png
                  hue: 40.0
                  saturation: 1.4
                  blur: 6.0
                """.trimIndent(),
        )
    }
}
