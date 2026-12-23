package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.model.FrameColors
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.render.Box

/**
 * The planeswalker frame's layers for a card, top first: the pinline, title bar, type line and frame in the colours
 * their letters name, and the loyalty shield, over the border, on the regular frame or the tall one
 * ([PlaneswalkerLayout.of]). The text area is open, so the art shows through behind the ability bands.
 */
object PlaneswalkerFrames {
    private const val BASE = "img/frames/planeswalker/"
    private val HOLO_STAMP = Box.of(0.4394, 0.9015, 0.1214, 0.051)

    /** The ability area's shape, which the bands are cut to, on the regular frame and the tall one. */
    const val TEXT_MASK = BASE + "planeswalkerMaskText.png"
    const val TALL_TEXT_MASK = BASE + "tall/planeswalkerTallMaskRules.png"
    const val PLUS = BASE + "planeswalkerPlus.png"
    const val MINUS = BASE + "planeswalkerMinus.png"
    const val ZERO = BASE + "planeswalkerNeutral.png"

    /** The soft lines where a light band meets a dark one, and a dark one a light one. */
    const val LIGHT_TO_DARK = BASE + "abilityLineOdd.png"
    const val DARK_TO_LIGHT = BASE + "abilityLineEven.png"

    /** The layers, top first. */
    fun layers(card: MtgCard): List<FrameLayer> {
        val p = FrameColors.lettersOf(card)
        val tall = PlaneswalkerLayout.of(card).tall
        val silver = isSilver(card)
        fun piece(letter: String, mask: String, rightHalf: Boolean) = piece(letter, mask, rightHalf, tall).greyIf(silver && letter == "A")
        return buildList {
            if (M15Frames.hasStamp(card)) {
                p.pinlineRight?.let { add(stamp(it, true).greyIf(silver && it == "A")) }
                add(stamp(p.pinline, false).greyIf(silver && p.pinline == "A"))
            }
            add(piece(p.frame, "Loyalty", false))
            p.pinlineRight?.let { add(piece(it, "Pinline", true)) }
            add(piece(p.pinline, "Pinline", false))
            add(piece(p.typeTitle, "Type", false))
            add(piece(p.typeTitle, "Title", false))
            p.frameRight?.let { add(piece(it, "Frame", true)) }
            add(piece(p.frame, "Frame", false))
            add(piece(p.frame, "Border", false))
            // The black lines round the art and the ability area, which none of the pieces' masks take in.
            add(FrameLayer("${p.frame} Outlines", src(p.frame, tall)).greyIf(silver && p.frame == "A"))
        }
    }

    // The tall frame has its own pictures, and its own masks for the pieces that move or grow; the title, border and
    // loyalty shield are where the regular frame's are.
    private fun piece(letter: String, mask: String, rightHalf: Boolean, tall: Boolean): FrameLayer {
        val cut = when {
            mask == "Loyalty" -> BASE + "maskLoyalty.png"
            tall && mask in TALL_MASKS -> BASE + "tall/planeswalkerTallMask$mask.png"
            else -> BASE + "regular/planeswalkerMask$mask.png"
        }
        val masks = listOf(cut) + if (rightHalf) listOf(FrameLayer.RIGHT_HALF) else emptyList()
        return FrameLayer("$letter $mask", src(letter, tall), masks, outer = mask == "Frame" || mask == "Border", grey = letter == "C")
    }

    // The whole frame's picture in [letter]'s colour, regular or [tall].
    private fun src(letter: String, tall: Boolean) =
        if (tall) BASE + "tall/planeswalkerTall${frameLetter(letter)}.png" else BASE + "regular/planeswalkerFrame${frameLetter(letter)}.png"

    /**
     * Whether [card] is colourless and not an artifact, which prints the artifact frame in grey (Ugin's silver) rather than
     * the artifact's blue-grey.
     */
    fun isSilver(card: MtgCard): Boolean = FrameColors.colorsOf(card).isEmpty() && !card.type.contains("Artifact")

    private fun FrameLayer.greyIf(grey: Boolean) = if (grey) copy(grey = true) else this

    private val TALL_MASKS = setOf("Frame", "Pinline", "Type")

    private fun stamp(letter: String, rightHalf: Boolean) = FrameLayer(
        "$letter Holo Stamp",
        BASE + "holo/${frameLetter(letter).lowercase()}.png",
        if (rightHalf) listOf(FrameLayer.RIGHT_HALF) else emptyList(),
        HOLO_STAMP,
        grey = letter == "C",
    )

    // The frame comes in the five colours, gold and artifact: a land's tint is its colour's, and the colourless frames
    // (lands, vehicles, colourless) use the artifact one, a `C` piece's in grey.
    private fun frameLetter(letter: String): String {
        val solid = if (letter.length == 2) letter.first().toString() else letter
        return if (solid in COLOURED) solid else "A"
    }

    private val COLOURED = setOf("W", "U", "B", "R", "G", "M", "A")
}
