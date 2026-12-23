package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.model.FrameColors
import com.isycat.cardstudio.mtg.model.MtgCard

/**
 * The spree frame's layers for a card, top first: the modern frame with a black tab and a plus at the title bar's end,
 * the bar's end cut to a point before it. It shares the modern frame's crown, stamp and power/toughness box, and its type
 * line and rules box. The frame comes in the five colours and gold, and their snow variants; other colours (artifact,
 * colourless, land) take the modern frame's picture in the spree frame's shape.
 */
object SpreeFrames {
    private const val BASE = "img/frames/m15/spree/"
    private const val M15 = "img/frames/m15/"

    private val MASKS = mapOf(
        "Pinline" to BASE + "pinline.png",
        "Title" to BASE + "title.png",
        "Type" to M15 + "regular/m15MaskType.png",
        "Rules" to M15 + "regular/m15MaskRules.png",
        "Frame" to BASE + "frame.png",
        "Border" to BASE + "border.png",
    )

    /** The layers, top first. */
    fun layers(card: MtgCard): List<FrameLayer> {
        val p = FrameColors.lettersOf(card)
        val style = M15Frames.styleOf(card)
        fun piece(letter: String, name: String, rightHalf: Boolean = false) = FrameLayer(
            "$letter $name",
            src(letter, style),
            listOf(MASKS.getValue(name)) + if (rightHalf) listOf(FrameLayer.RIGHT_HALF) else emptyList(),
            outer = name == "Frame" || name == "Border",
        )
        return M15Frames.extras(card, p, style) + buildList {
            p.pinlineRight?.let { add(piece(it, "Pinline", rightHalf = true)) }
            add(piece(p.pinline, "Pinline"))
            add(piece(p.typeTitle, "Type"))
            add(piece(p.typeTitle, "Title"))
            if (p.pinlineRight != null) p.rulesRight?.let { add(piece(it, "Rules", rightHalf = true)) }
            add(piece(p.rules, "Rules"))
            p.frameRight?.let { add(piece(it, "Frame", rightHalf = true)) }
            add(piece(p.frame, "Frame"))
            add(piece(p.frame, "Border"))
        }
    }

    // The colours and gold have spree pictures (and snow ones); the rest are the modern frame's, as a land tint's colour.
    private fun src(letter: String, style: M15Frames.Style): String {
        val solid = if (letter.length == 2 && letter.endsWith("L")) letter.first().toString() else letter
        if (solid in COLOURED) return BASE + (if (style == M15Frames.Style.SNOW) "snow/" else "") + "${solid.lowercase()}.png"
        val folder = style.path?.takeUnless { style == M15Frames.Style.NYX && letter.startsWith("L") }
        val l = (if (letter.length == 2) letter.reversed() else letter).lowercase()
        return M15 + "new/" + (folder?.let { "$it/" } ?: "") + "$l.png"
    }

    private val COLOURED = setOf("W", "U", "B", "R", "G", "M")
}
