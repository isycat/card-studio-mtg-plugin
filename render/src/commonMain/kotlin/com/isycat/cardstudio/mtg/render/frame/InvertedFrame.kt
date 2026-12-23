package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.render.Box

/**
 * The inverted text box some promos print (a Promo Pack's): the rules box dark in the frame's colours, lit a little
 * right of its middle and darker to its edges, and the title and type bars a little darker and browner and shaded
 * towards their ends, with the name, type line and rules text in white. Measured on a printed white and blue card; the
 * other colours' darks are made to match them.
 */
object InvertedFrame {
    /** What each colour's text box picture is multiplied by (ARGB), by the frame letter: its dark. */
    private val DARKS =
        mapOf(
            'W' to 0xFF74694F,
            'U' to 0xFF0C506F,
            'B' to 0xFF393533,
            'R' to 0xFF732D21,
            'G' to 0xFF1C5237,
            'M' to 0xFF6E5B2F,
            'A' to 0xFF525F66,
            'V' to 0xFF525F66,
            'L' to 0xFF64523F,
            'C' to 0xFF545455,
        ).mapValues { it.value.toInt() }

    /**
     * What the title and type bars are multiplied by: printed a little darker and browner, (200, 180, 150), brightened
     * to the bars' lightest point, which their shade then darkens from.
     */
    const val BARS = 0xFFE4CDAB.toInt()

    /**
     * The shade across the title and type bars, over their tint: printed darker towards both ends and lightest a little
     * right of the middle, as measured. The swirls in the bars are the gold frame's own. Our own pictures, drawn by
     * `tools/inverted_shade.py`, each cut to its bar.
     */
    val TITLE_SHADE =
        FrameLayer(
            "Inverted Title Shade",
            "img/frames/studio/inverted-shade-title.png",
            listOf("img/frames/m15/new/title.png"),
            Box(115f, 133f, 1780f, 166f),
        )
    val TYPE_SHADE =
        FrameLayer(
            "Inverted Type Shade",
            "img/frames/studio/inverted-shade-type.png",
            listOf("img/frames/m15/new/type.png"),
            Box(115f, 1582f, 1780f, 166f),
        )

    /** The light over the dark box, cut to it: darker towards the edges, with a soft glow near the middle. */
    val LIGHT = FrameLayer("Inverted Light", "img/frames/studio/inverted-light.svg", listOf("img/frames/m15/new/rules.png"))

    /** The dark a text box of [letter]'s colour (`W`, or a tinted land's `WL`) is multiplied by. */
    fun darkOf(letter: String): Int = DARKS[letter.first().uppercaseChar()] ?: DARKS.getValue('C')
}
