package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.model.FrameColors
import com.isycat.cardstudio.mtg.model.FrameLetters
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.render.Box
import com.isycat.cardstudio.mtg.render.CardSize

/**
 * The 2003 frame's layers for a normal card, top first, each piece in the colour its letter names as on the modern frame
 * ([M15Frames]): the power/toughness box, a legend crown only when the card asks for one ([Design.legendary]), and the
 * frame itself, in its enchantment (Nyx) or snow look. It has no holo stamp.
 */
object EighthFrames {
    private const val BASE = "img/frames/8th/"

    private val CROWN = Box(64f, 81f, 1886f, 482f)
    private val INNER_CROWN = Box(345f, 97f, 1325f, 60f)
    private val CROWN_BORDER_COVER = Box(0f, 0f, CardSize.WIDTH, 160f)

    // The pieces each look has pictures for; the rest are drawn in the regular look.
    private val NYX = setOf("w", "u", "b", "r", "g", "m", "a")
    private val SNOW = NYX + setOf("l", "wl", "ul", "bl", "rl", "gl", "ml")

    /** The layers, top first. */
    fun layers(card: MtgCard): List<FrameLayer> {
        val p = FrameColors.lettersOf(card)
        val style = M15Frames.styleOf(card)
        return buildList {
            if (card.design.legendary == true) addAll(crowns(card, p, style))
            p.pt?.let { add(FrameLayer("Power/Toughness", BASE + "pt/${ptLetter(it)}.png", bounds = EighthLayout.PT_BOX)) }
            addAll(main(p, style))
        }
    }

    /**
     * Whether the small print on [card]'s frame is white: on the black, red, green and land frames, whose foot is dark. The
     * white, blue, gold, artifact and colourless frames print it black.
     */
    fun whiteInfo(card: MtgCard): Boolean {
        val frame = FrameColors.lettersOf(card).frame
        return frame in DARK_FEET || frame.endsWith("L")
    }

    private val DARK_FEET = setOf("B", "R", "G")

    private fun crowns(card: MtgCard, p: FrameLetters, style: M15Frames.Style): List<FrameLayer> = buildList {
        val crown = card.misc.pieces.crown?.uppercase()
        val left = crown?.substring(0, 1) ?: p.pinline
        val right = if (crown != null) crown.getOrNull(1)?.toString() else p.pinlineRight
        if (style == M15Frames.Style.NYX) {
            right?.let { add(crown(it, true, inner = true)) }
            add(crown(left, false, inner = true))
        }
        right?.let { add(crown(it, true)) }
        add(crown(left, false))
        add(FrameLayer("Legend Crown Border Cover", FrameLayer.BLACK, bounds = CROWN_BORDER_COVER, outer = true))
    }

    private fun crown(letter: String, rightHalf: Boolean, inner: Boolean = false): FrameLayer {
        val l = crownLetter(letter)
        val masks = if (rightHalf) listOf(FrameLayer.RIGHT_HALF) else emptyList()
        return if (inner) {
            FrameLayer("$letter Inner Crown", BASE + "crowns/inner/nyx/${if (l == "l") "a" else l}.png", masks, INNER_CROWN)
        } else {
            FrameLayer("$letter Legend Crown", BASE + "crowns/$l.png", masks, CROWN)
        }
    }

    /** The frame's own pieces, below the box and crown: pinline, type, title, rules, frame, border. */
    private fun main(p: FrameLetters, style: M15Frames.Style): List<FrameLayer> = buildList {
        p.pinlineRight?.let { add(piece(it, "Pinline", true, style)) }
        add(piece(p.pinline, "Pinline", false, style))
        add(piece(p.typeTitle, "Type", false, style))
        add(piece(p.typeTitle, "Title", false, style))
        if (p.pinlineRight != null) p.rulesRight?.let { add(piece(it, "Rules", true, style)) }
        add(piece(p.rules, "Rules", false, style))
        p.frameRight?.let { add(piece(it, "Frame", true, style)) }
        add(piece(p.frame, "Frame", false, style))
        add(piece(p.frame, "Border", false, style))
    }

    private fun piece(letter: String, mask: String, rightHalf: Boolean, style: M15Frames.Style): FrameLayer {
        // The pictures name a land's tint colour first (`WL` is `wl.png`), as the letters are.
        val l = letter.lowercase()
        val folder = when (style) {
            M15Frames.Style.NYX -> "nyx/".takeIf { l in NYX }
            M15Frames.Style.SNOW -> "snow/".takeIf { l in SNOW }
            M15Frames.Style.REGULAR -> null
        }
        val masks = listOf(BASE + "${mask.lowercase()}.png") + if (rightHalf) listOf(FrameLayer.RIGHT_HALF) else emptyList()
        return FrameLayer("$letter $mask", BASE + (folder ?: "") + "$l.png", masks, outer = mask == "Frame" || mask == "Border")
    }

    // Crowns have no land tints or colourless one: a tinted land's is the land's, a colourless card's the artifact's.
    private fun crownLetter(letter: String): String = when {
        letter.length == 2 && letter.endsWith("L") -> "l"
        letter == "C" -> "a"
        else -> letter.lowercase()
    }

    // The boxes come in the colours, artifact and colourless (`l`): a tinted land's is its colour's, a vehicle's the
    // artifact's.
    private fun ptLetter(letter: String): String = when {
        letter.length == 2 && letter.endsWith("L") -> letter.substring(0, 1).lowercase()
        letter == "C" || letter == "L" -> "l"
        letter == "V" -> "a"
        else -> letter.lowercase()
    }
}
