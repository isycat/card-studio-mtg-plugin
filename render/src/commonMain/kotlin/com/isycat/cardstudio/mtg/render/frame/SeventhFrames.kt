package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.model.FrameColors
import com.isycat.cardstudio.mtg.model.MtgCard

/**
 * The 1997 frame's layers for a normal card, top first. Each colour's picture is a whole frame, cut into pieces by the
 * frame's masks: the bevel round the art, the rules box (split down the middle for a two-colour land), the frame, the
 * trim round the rules box and the border. A gold card is gold all over, and a land's frame is the land's brown with its
 * colours in the rules box ([FrameColors.lettersOf] in the `seventh` style). It has no crown, stamp or power/toughness box.
 */
object SeventhFrames {
    const val STYLE = "seventh"
    private const val BASE = "img/frames/seventh/regular/"

    /** The layers, top first. */
    fun layers(card: MtgCard): List<FrameLayer> {
        val p = FrameColors.lettersOf(card, STYLE)
        return buildList {
            p.pinlineRight?.let { add(piece(it, "Pinline", true)) }
            add(piece(p.pinline, "Pinline", false))
            p.rulesRight?.let { add(piece(it, "Rules", true)) }
            add(piece(p.rules, "Rules", false))
            p.frameRight?.let { add(piece(it, "Frame", true)) }
            add(piece(p.frame, "Frame", false))
            add(piece(p.pinline, "Trim", false))
            add(piece(p.frame, "Border", false))
        }
    }

    /**
     * Whether the text printed on [card]'s frame (name, type line, power/toughness, small print) is black with no shadow:
     * on the white frame, whose light parchment shows white text poorly. Every other frame prints it white.
     */
    fun blackText(card: MtgCard): Boolean = FrameColors.lettersOf(card, STYLE).frame == "W"

    private fun piece(letter: String, mask: String, rightHalf: Boolean): FrameLayer {
        val masks = listOf(BASE + "${mask.lowercase()}.svg") + if (rightHalf) listOf(FrameLayer.RIGHT_HALF) else emptyList()
        return FrameLayer("$letter $mask", BASE + "${pictureOf(letter)}.png", masks, outer = mask == "Frame" || mask == "Border")
    }

    // The pictures: the colours, gold, artifact, colourless, land and the tinted lands. A vehicle's is the artifact's,
    // and a gold land's the land's.
    private fun pictureOf(letter: String): String = when (letter) {
        "V" -> "a"
        "ML" -> "l"
        else -> letter.lowercase()
    }
}
