package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.model.FrameColors
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.TypeLine

/**
 * A modal double-faced card's frames, top first. Each face's title bar opens with a tab holding its face icon (built
 * into the frames: one triangle on the front, two on the back), its rules box stops short of a tab at its foot, and that
 * tab is painted in the other face's colour, from the other face's frames: the front's frames carry the back's dark tab,
 * the back's the front's light one. The back's bars are darker. Each piece is in the colour its letter names, as on the
 * modern frame.
 */
object ModalFrames {
    private const val BASE = "img/frames/modal/"
    private const val FRONT = BASE + "regular/"
    private const val BACK = BASE + "regular/back/"
    private const val CROWNS = BASE + "crowns/regular/"

    private val MASKS = mapOf(
        "Flipside" to FRONT + "reminder.svg",
        "Pinline" to FRONT + "pinline.svg",
        "Title" to FRONT + "title.svg",
        "Type" to "img/frames/m15/regular/m15MaskType.png",
        "Rules" to FRONT + "textbox.svg",
        "Arrow" to BASE + "titleMDFCArrow.svg",
        "Frame" to FRONT + "frame.svg",
        "Border" to FRONT + "border.svg",
    )

    private val CROWN = TransformFrames.CROWN

    /** [face]'s layers, top first: the [back] face's, or the front's, with the [other] face's tab. */
    fun layers(face: MtgCard, back: Boolean, other: MtgCard): List<FrameLayer> {
        val p = FrameColors.lettersOf(face)
        val frames = mutableListOf<FrameLayer>()
        if (face.design.legendary ?: TypeLine.isLegendary(face.type)) {
            val crown = face.misc.pieces.crown?.uppercase()
            val left = crown?.substring(0, 1) ?: p.pinline
            val right = if (crown != null) crown.getOrNull(1)?.toString() else p.pinlineRight
            right?.let { frames += crown(it, rightHalf = true) }
            frames += crown(left, rightHalf = false)
            frames += FrameLayer("Legend Crown Border Cover", CROWNS + "cover.svg", outer = true)
        }
        frames += M15Frames.stamps(face, p, back)
        p.pt?.let { frames += TransformFrames.ptLayer(it, back) }
        fun piece(letter: String, name: String, rightHalf: Boolean = false, faceBack: Boolean = back) = FrameLayer(
            "$letter $name",
            (if (faceBack) BACK else FRONT) + "${letter.lowercase()}.png",
            listOf(MASKS.getValue(name)) + if (rightHalf) listOf(FrameLayer.RIGHT_HALF) else emptyList(),
            outer = name == "Frame" || name == "Border",
        )
        // The tab is the other face's colour, on this face's frames.
        frames += piece(FrameColors.lettersOf(other).typeTitle, "Flipside")
        frames += piece(p.typeTitle, "Arrow")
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

    private fun crown(letter: String, rightHalf: Boolean) = FrameLayer(
        "$letter Legend Crown",
        CROWNS + "${crownLetter(letter)}.png",
        if (rightHalf) listOf(FrameLayer.RIGHT_HALF) else emptyList(),
        CROWN,
    )

    // Crowns have no land tints, colourless or vehicle ones: a tinted land's is its colour's, the others the artifact's.
    private fun crownLetter(letter: String): String {
        val solid = if (letter.length == 2 && letter.endsWith("L")) letter.substring(0, 1) else letter
        return solid.lowercase().let { if (it == "c" || it == "v") "a" else it }
    }
}
