package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.model.CardLayouts
import com.isycat.cardstudio.mtg.model.FrameColors
import com.isycat.cardstudio.mtg.model.FrameLetters
import com.isycat.cardstudio.mtg.model.ManaCost
import com.isycat.cardstudio.mtg.model.MtgCard

/**
 * The adventure, omen and prepare frames' layers for a card, top first: the modern frame's crown, stamp and
 * power/toughness box, then the pinline, title bar and type line, the two sides of the text box, and the frame and
 * border. Each side is the colour of the spell on it, so a second spell of another colour than its card gets a side of
 * its own colour.
 */
object AdventureFrames {
    private const val BASE = "img/frames/"

    /** The colour letters of the text box's sides: the second [spell]'s, and the card's [own]. */
    data class Pages(val spell: String, val own: String)

    fun pages(card: MtgCard, p: FrameLetters = FrameColors.lettersOf(card)): Pages {
        // The rules box's colours from Misc, or the card's chosen colours, colour both pages; otherwise each page is its
        // spell's one colour, if it has one.
        if (card.misc.pieces.rules != null) return Pages(p.rules, p.rulesRight ?: p.rules)
        fun colorOf(cost: String?) = cost?.let(ManaCost::colorsOf)?.takeIf { it.length == 1 && card.design.colors == null }
        return Pages(colorOf(card.adventure?.cost) ?: p.rules, colorOf(card.cost) ?: p.rulesRight ?: p.rules)
    }

    /** The layers, top first: the omen frame's for an omen, the prepare frame's for a prepared spell, else the adventure's. */
    fun layers(card: MtgCard): List<FrameLayer> {
        val p = FrameColors.lettersOf(card)
        val style = M15Frames.styleOf(card)
        val pages = pages(card, p)
        val frame = when (CardLayouts.of(card)) {
            CardLayouts.OMEN -> OMEN
            CardLayouts.PREPARE -> PREPARE
            else -> BOOK
        }
        val (left, right) = if (frame.spellOnRight) pages.own to pages.spell else pages.spell to pages.own
        fun piece(letter: String, name: String, mask: String, rightHalf: Boolean = false) =
            piece(frame, letter, name, mask, style, rightHalf)
        return M15Frames.extras(card, p, style) + buildList {
            p.pinlineRight?.let { add(piece(it, "Pinline", frame.pinline, rightHalf = true)) }
            add(piece(p.pinline, "Pinline", frame.pinline))
            add(piece(p.typeTitle, "Type", M15_MASKS + "m15MaskType.png"))
            add(piece(p.typeTitle, "Title", M15_MASKS + "m15MaskTitle.png"))
            if (left == right && frame.both != null) {
                add(piece(right, frame.sides, frame.both))
            } else {
                add(piece(right, frame.rightName, frame.right))
                add(piece(left, frame.leftName, frame.left))
            }
            p.frameRight?.let { add(piece(it, "Frame", frame.frameMask, rightHalf = true)) }
            add(piece(p.frame, "Frame", frame.frameMask))
            add(piece(p.frame, "Border", M15_MASKS + "m15MaskBorder.png"))
        }
    }

    /**
     * One frame's pictures, in [folder] under the frames: its [pinline] mask, its text box's two sides ([left] and
     * [right], named [leftName] and [rightName]), the mask for [both] at once when it has one (named [sides]) and its
     * [frameMask]. The second spell is on the left, or on the right when [spellOnRight].
     */
    private class Frame(
        val folder: String,
        val pinline: String,
        val left: String,
        val right: String,
        val leftName: String,
        val rightName: String,
        val both: String? = null,
        val sides: String = "",
        val frameMask: String = "maskFrame.png",
        val spellOnRight: Boolean = false,
    )

    private val BOOK = Frame("adventure", "pinline.svg", "bookLeft.png", "bookRight.png", "Left page", "Right page", "book.svg", "Pages")
    private val OMEN = Frame("omen", "pinline.png", "omen.png", "rules.png", "Omen box", "Rules box")
    private val PREPARE =
        Frame(
            "prepare",
            "pinline.png",
            "rules.png",
            "prepare.png",
            "Rules box",
            "Prepare box",
            frameMask = "frame.png",
            spellOnRight = true,
        )

    private const val M15_MASKS = "img/frames/m15/regular/"

    private fun piece(
        frame: Frame,
        letter: String,
        name: String,
        mask: String,
        style: M15Frames.Style,
        rightHalf: Boolean = false,
    ): FrameLayer {
        val own = if (mask.startsWith("img/")) mask else "$BASE${frame.folder}/regular/$mask"
        val masks = listOf(own) + if (rightHalf) listOf(FrameLayer.RIGHT_HALF) else emptyList()
        return FrameLayer("$letter $name", src(frame, letter, style), masks, outer = name == "Frame" || name == "Border")
    }

    // The frame comes in the five colours, gold, artifact and land, and the colours, gold and artifact with the
    // enchantment starfield. A land's tint is its colour's; colourless frames and vehicles use the artifact one.
    private fun src(frame: Frame, letter: String, style: M15Frames.Style): String {
        val solid = if (letter.length == 2 && letter.endsWith("L")) letter.first().toString() else letter
        val name = when (solid) {
            in COLOURED -> solid.lowercase()
            "L" -> "l"
            else -> "a"
        }
        val folder = if (style == M15Frames.Style.NYX && name != "l") "nyx" else "regular"
        return "$BASE${frame.folder}/$folder/$name.png"
    }

    private val COLOURED = setOf("W", "U", "B", "R", "G", "M")
}
