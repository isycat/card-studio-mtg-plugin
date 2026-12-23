package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.model.FaceIcons
import com.isycat.cardstudio.mtg.model.FrameColors
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.TypeLine
import com.isycat.cardstudio.mtg.render.Box
import com.isycat.cardstudio.mtg.render.CardSize

/**
 * A double-faced card's frames, top first. The front's title bar opens with a circle for the face icon, and its rules
 * box leaves room at the right for the back's power and toughness; the back's title and type bars are darker, with the
 * circle at the end of the title bar. Each piece is in the colour its letter names, as on the modern frame.
 */
object TransformFrames {
    private const val BASE = "img/frames/m15/transform/"
    private const val FRONT = BASE + "regular/"
    private const val BACK = BASE + "regular/new/"
    private const val M15 = "img/frames/m15/regular/"
    private const val ICONS = BASE + "icons/"

    /** Where a double-faced card's crown goes. */
    val CROWN = Box.of(0.0274, 0.0191, 0.9454, 0.1667)
    private val CROWN_BORDER_COVER = Box(0f, 0f, CardSize.WIDTH, 137f)
    private const val CROWN_MASK = "img/frames/m15/crowns/m15MaskLegendCrownPinline.png"

    /** The face icon's circle: at the start of the front's title bar, at the end of the back's. */
    val FRONT_ICON = Box.of(0.0594, 0.0505, 0.0734, 0.0524)
    val BACK_ICON = Box.of(1737.0 / 2010, 0.0505, 0.0734, 0.0524)

    // Each piece's mask on each face.
    private val FRONT_MASKS = mapOf(
        "Pinline" to FRONT + "maskPinlineFront.png",
        "Title" to FRONT + "maskTitle.png",
        "Type" to M15 + "m15MaskType.png",
        "Rules" to FRONT + "maskRulesFront.png",
        "Frame" to FRONT + "maskFrameFront.png",
        "Border" to FRONT + "maskBorderFront.png",
    )
    private val BACK_MASKS = mapOf(
        "Pinline" to BACK + "maskPinlineBack.png",
        "Title" to BACK + "maskTitle.png",
        "Type" to M15 + "m15MaskType.png",
        "Rules" to M15 + "m15MaskRules.png",
        "Frame" to BACK + "maskFrameBack.png",
        "Border" to M15 + "m15MaskBorder.png",
    )

    /** The icons each pair puts on the front and the back. The triangles are part of the frames themselves. */
    private val ICON_FILES = mapOf(
        FaceIcons.SUN_MOON to ("sun.svg" to "moon.svg"),
        FaceIcons.MOON_ELDRAZI to ("fullmoon.svg" to "emrakul.svg"),
        FaceIcons.COMPASS_LAND to ("compass.svg" to "land.svg"),
        FaceIcons.SPARK to ("spark.svg" to "planeswalker.svg"),
        FaceIcons.FAN to ("fanClosed.svg" to "fanOpen.svg"),
    )

    /** [face]'s layers, top first: the [back] face's, or the front's; [icons] is the card's [FaceIcons] slug. */
    fun layers(face: MtgCard, back: Boolean, icons: String): List<FrameLayer> {
        val p = FrameColors.lettersOf(face)
        val frames = mutableListOf<FrameLayer>()
        ICON_FILES[icons]?.let { (front, rear) ->
            frames += FrameLayer("Face icon", ICONS + if (back) rear else front, bounds = if (back) BACK_ICON else FRONT_ICON)
        }
        if (face.design.legendary ?: TypeLine.isLegendary(face.type)) {
            val crown = face.misc.pieces.crown?.uppercase()
            val left = crown?.substring(0, 1) ?: p.pinline
            val right = if (crown != null) crown.getOrNull(1)?.toString() else p.pinlineRight
            right?.let { frames += crown(it, back, rightHalf = true) }
            frames += crown(left, back, rightHalf = false)
            frames += FrameLayer("Legend Crown Border Cover", FrameLayer.BLACK, bounds = CROWN_BORDER_COVER, outer = true)
        }
        frames += M15Frames.stamps(face, p, back)
        p.pt?.let { frames += ptLayer(it, back) }
        val masks = if (back) BACK_MASKS else FRONT_MASKS
        fun piece(letter: String, name: String, rightHalf: Boolean = false) = FrameLayer(
            "$letter $name",
            (if (back) "${BACK}back" else "${FRONT}front") + "${letter.uppercase()}.png",
            listOf(masks.getValue(name)) + if (rightHalf) listOf(FrameLayer.RIGHT_HALF) else emptyList(),
            outer = name == "Frame" || name == "Border",
        )
        p.pinlineRight?.let { frames += piece(it, "Pinline", rightHalf = true) }
        frames += piece(p.pinline, "Pinline")
        frames += piece(p.typeTitle, "Type")
        frames += piece(p.typeTitle, "Title")
        if (p.pinlineRight != null) p.rulesRight?.let { frames += piece(it, "Rules", rightHalf = true) }
        frames += piece(p.rules, "Rules")
        p.frameRight?.let { frames += piece(it, "Frame", rightHalf = true) }
        frames += piece(p.frame, "Frame")
        frames += piece(p.frame, "Border")
        return frames
    }

    /** The power/toughness box in [letter]'s colour: the [back]'s is the darker one that goes with its bars. */
    fun ptLayer(letter: String, back: Boolean): FrameLayer {
        val src = if (back) "${FRONT}pt${backPt(letter)}.png" else "${M15}m15PT${solid(letter)}.png"
        return FrameLayer("Power/Toughness", src, bounds = M15Frames.PT)
    }

    // The front's crown leaves the circle at its start, the back's at its end.
    private fun crown(letter: String, back: Boolean, rightHalf: Boolean) = FrameLayer(
        "$letter Legend Crown",
        BASE + "crowns/regular/" + (if (back) "new/" else "") + "${crownLetter(letter)}.png",
        listOf(CROWN_MASK) + if (rightHalf) listOf(FrameLayer.RIGHT_HALF) else emptyList(),
        CROWN,
    )

    // Crowns and boxes have no land tints: a tinted land's is its colour's.
    private fun solid(letter: String): String = if (letter.length == 2 && letter.endsWith("L")) letter.substring(0, 1) else letter

    // The back has no colourless or land power/toughness boxes: those use the artifact one.
    private fun backPt(letter: String): String = solid(letter).let { if (it == "C" || it == "L") "A" else it }

    // There are no colourless or vehicle crowns: those use the artifact one.
    private fun crownLetter(letter: String): String = solid(letter).lowercase().let { if (it == "c" || it == "v") "a" else it }
}
