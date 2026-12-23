package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.model.FrameColors
import com.isycat.cardstudio.mtg.model.FrameLetters
import com.isycat.cardstudio.mtg.model.MtgCard

/**
 * The case frame's layers for a card, top first: the modern frame's crown, the holo stamp, then the pinline, title bar,
 * type line, the rules box down the right, and the frame and border.
 */
object CaseFrames {
    private const val BASE = "img/frames/class/"
    private const val MASKS = BASE + "masks/"
    private const val STAMP = "img/frames/saga/stamp.png"

    /** The layers, top first. */
    fun layers(card: MtgCard): List<FrameLayer> {
        val p = FrameColors.lettersOf(card)
        val style = M15Frames.styleOf(card)
        fun piece(letter: String, name: String, mask: String, rightHalf: Boolean = false) = FrameLayer(
            "$letter $name",
            src(letter, style),
            listOf(MASKS + mask) + if (rightHalf) listOf(FrameLayer.RIGHT_HALF) else emptyList(),
            outer = name == "Frame" || name == "Border",
        )
        return M15Frames.extras(card, p, style, withPt = false, withStamp = false) + stamp(card, p) + buildList {
            // Print's outlines along the pinlines are black, where the pictures' are a teal black: their dark lines alone
            // over them (Case of the Crimson Pulse, MKM).
            fun outlines(letter: String, rightHalf: Boolean) =
                piece(letter, "Pinline", "maskPinlines.png", rightHalf).copy(name = "$letter Outlines", linesOnly = FrameLayer.DARK_LINES)
            p.pinlineRight?.let { add(outlines(it, true)) }
            add(outlines(p.pinline, false))
            p.pinlineRight?.let { add(piece(it, "Pinline", "maskPinlines.png", rightHalf = true)) }
            add(piece(p.pinline, "Pinline", "maskPinlines.png"))
            add(piece(p.typeTitle, "Type", "maskType.png"))
            add(piece(p.typeTitle, "Title", "maskTitle.png"))
            // A two-colour rules box fades from one colour to the other across its width.
            if (p.pinlineRight != null) {
                p.rulesRight?.let { add(FrameLayer("$it Rules", src(it, style), listOf(MASKS + "maskRules.png", BASE + "textRight.png"))) }
            }
            add(piece(p.rules, "Rules", "maskRules.png"))
            p.frameRight?.let { add(piece(it, "Frame", "maskFrame.png", rightHalf = true)) }
            add(piece(p.frame, "Frame", "maskFrame.png"))
            add(piece(p.frame, "Border", "maskBorder.png"))
        }
    }

    // The holo stamp sits in a notch in the frame's foot, the oval alone without the modern frame's coloured arch over it.
    private fun stamp(card: MtgCard, p: FrameLetters): List<FrameLayer> = when {
        !M15Frames.hasStamp(card) -> emptyList()
        card.misc.stamp.equals(TriangleStamp.NAME, ignoreCase = true) -> M15Frames.stamps(card, p)
        else -> listOf(FrameLayer("Holo Stamp", STAMP, bounds = CaseLayout.STAMP))
    }

    // The frame comes in the five colours, gold, artifact, colourless and land, and all but land with the enchantment
    // starfield. A land's tint is its colour's; vehicles use the artifact frame.
    private fun src(letter: String, style: M15Frames.Style): String {
        val solid = if (letter.length == 2 && letter.endsWith("L")) letter.first().toString() else letter
        val name = when (solid) {
            in COLOURED -> solid.lowercase()
            "L" -> "l"
            "C" -> "c"
            else -> "a"
        }
        val nyx = style == M15Frames.Style.NYX && name != "l"
        return BASE + (if (nyx) "nyx/" else "") + "$name.png"
    }

    private val COLOURED = setOf("W", "U", "B", "R", "G", "M")
}
