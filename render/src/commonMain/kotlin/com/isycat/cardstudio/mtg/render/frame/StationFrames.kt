package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.model.FrameColors
import com.isycat.cardstudio.mtg.model.MtgCard

/**
 * The station frame's layers for a card, top first: the modern frame's crown and stamp, then the pinline, title bar, type
 * line, the see-through text box and the border. There's no frame around the picture: it shows to the border.
 */
object StationFrames {
    private const val BASE = "img/frames/station/"
    private const val M15_MASKS = "img/frames/m15/regular/"

    /** The layers, top first. */
    fun layers(card: MtgCard): List<FrameLayer> {
        val p = FrameColors.lettersOf(card)
        return M15Frames.extras(card, p, M15Frames.Style.REGULAR, withPt = false) + buildList {
            p.pinlineRight?.let { add(piece(it, "Pinline", "m15MaskPinline", true)) }
            add(piece(p.pinline, "Pinline", "m15MaskPinline", false))
            add(piece(p.typeTitle, "Type", "m15MaskType", false))
            add(piece(p.typeTitle, "Title", "m15MaskTitle", false))
            if (p.pinlineRight != null) p.rulesRight?.let { add(piece(it, "Rules", "m15MaskRules", true)) }
            add(piece(p.rules, "Rules", "m15MaskRules", false))
            add(piece(p.frame, "Border", "m15MaskBorder", false))
        }
    }

    /** The badge for a threshold's charge, in the card's colour. */
    fun badge(card: MtgCard): String = BASE + "badges/${tint(card)}.png"

    /** The power/toughness box in the last band, in the card's colour. */
    fun pt(card: MtgCard): String = BASE + "pt/${tint(card)}.png"

    /**
     * The bands' shade for a card's colours: what the first band multiplies the text box by, red, green and blue, as
     * printed cards' bands darken it (measured on 14 printed stations). A later band is darker still: the last of two or
     * more is the first's shade twice over.
     */
    fun bandShade(card: MtgCard): FloatArray = SHADES[colorKey(card)] ?: SHADES.getValue("")

    // The badge and box come in the five colours, gold and artifact.
    private fun tint(card: MtgCard): String = colorKey(card).ifEmpty { "a" }

    private fun colorKey(card: MtgCard): String {
        val colors = FrameColors.colorsOf(card)
        return when (colors.length) {
            0 -> ""
            1 -> colors.lowercase()
            else -> "m"
        }
    }

    private val SHADES = mapOf(
        "" to floatArrayOf(0.915f, 0.94f, 0.98f),
        "w" to floatArrayOf(0.885f, 0.9f, 0.91f),
        "u" to floatArrayOf(0.74f, 0.88f, 0.94f),
        "b" to floatArrayOf(0.89f, 0.91f, 0.91f),
        "r" to floatArrayOf(0.98f, 0.84f, 0.84f),
        "g" to floatArrayOf(0.785f, 0.89f, 0.83f),
        "m" to floatArrayOf(0.94f, 0.94f, 0.81f),
    )

    private fun piece(letter: String, name: String, mask: String, rightHalf: Boolean) = FrameLayer(
        "$letter $name",
        src(letter),
        listOf("$M15_MASKS$mask.png") + if (rightHalf) listOf(FrameLayer.RIGHT_HALF) else emptyList(),
        outer = name == "Border",
    )

    // The frame comes in the five colours, gold, artifact and land; a land's tint is its colour's, and colourless frames
    // and vehicles use the artifact one.
    private fun src(letter: String): String {
        val solid = if (letter.length == 2 && letter.endsWith("L")) letter.first().toString() else letter
        val name = when (solid) {
            in COLOURED -> solid.lowercase()
            "L" -> "L"
            else -> "a"
        }
        return "$BASE$name.png"
    }

    private val COLOURED = setOf("W", "U", "B", "R", "G", "M")
}
