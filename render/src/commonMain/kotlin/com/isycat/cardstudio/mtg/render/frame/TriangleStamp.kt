package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.model.FrameLetters
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.Rarity
import com.isycat.cardstudio.mtg.render.Box
import com.isycat.cardstudio.mtg.render.CardSize

/**
 * The triangle holo stamp Universes Beyond cards carry in place of the oval one, on every rarity: foil on rares and
 * mythics, grey on the rest. It sits in a black well cut into the foot of the rules box, ringed by a notch in the
 * pinline's colour (split down the middle for a two-colour pinline).
 */
object TriangleStamp {
    const val NAME = "triangle"

    private const val FCA = "img/frames/fca/stamp/"
    private const val BAND = "img/frames/studio/triangle-stamp-band.svg"
    private const val WELL = "img/frames/studio/triangle-stamp-well.svg"

    // The pack's triangle (154 wide, its top 2575 down the card) drawn 1.14 times as big, its top at 2569, as printed.
    private const val SCALE = 1.14f
    private val TRIANGLE =
        Box(CardSize.WIDTH / 2 * (1 - SCALE), 2569f - SCALE * 2575f, CardSize.WIDTH * SCALE, CardSize.HEIGHT * SCALE)

    /** The notch's colour by the pinline's letter, as the oval stamp's arch is coloured. */
    private val COLORS = mapOf(
        "W" to 0xFFFCFEFF,
        "U" to 0xFF0175BE,
        "B" to 0xFF282724,
        "R" to 0xFFEF3928,
        "G" to 0xFF017B44,
        "M" to 0xFFF6D263,
        "A" to 0xFFF6F4FD,
        "V" to 0xFFF6F4FD,
        "C" to 0xFFC0BFBC,
        "L" to 0xFFAE9787,
    ).mapValues { it.value.toInt() }

    /** The stamp's layers, top first, in the colours of the pinline letters [p] give it. */
    fun layers(card: MtgCard, p: FrameLetters): List<FrameLayer> {
        val foil = card.info.rarity == Rarity.RARE || card.info.rarity == Rarity.MYTHIC
        val triangle = if (foil) {
            FrameLayer("Triangle Holo Stamp", FCA + "stampTriangle.png", listOf(FCA + "greyTriangle.png"), TRIANGLE, masksInBounds = true)
        } else {
            FrameLayer("Triangle Stamp", FCA + "greyTriangle.png", bounds = TRIANGLE)
        }
        return listOfNotNull(
            triangle,
            FrameLayer("Triangle Stamp Well", FrameLayer.BLACK, listOf(WELL)),
            p.pinlineRight?.let { band(it, true) },
            band(p.pinline, false),
        )
    }

    private fun band(letter: String, rightHalf: Boolean): FrameLayer {
        // A tinted land's notch is its colour's.
        val solid = if (letter.length == 2 && letter.endsWith("L")) letter.take(1) else letter
        val color = COLORS[solid] ?: COLORS.getValue("A")
        val masks = listOf(BAND) + if (rightHalf) listOf(FrameLayer.RIGHT_HALF) else emptyList()
        return FrameLayer("$letter Triangle Stamp Notch", FrameLayer.fill(color), masks)
    }
}
