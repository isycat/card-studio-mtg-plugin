package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.model.FrameColors
import com.isycat.cardstudio.mtg.render.Box

/**
 * The colour indicator: a dot at the start of the type line in the card's colours (split in halves or thirds for two or
 * three), for a card whose colours its cost doesn't show, such as a double-faced card's back. The type line starts
 * after it.
 */
object ColorIndicator {
    private const val BASE = "img/frames/m15/ciPips/"

    /** The dot's ring, on the modern frame's type line. */
    val RING = Box.of(0.0767, 0.5748, 0.0467, 0.0334)

    /** Where the type line starts beside it. */
    val TYPE_LEFT = RING.right + 14f

    private val SPLITS = mapOf(
        2 to listOf("firstHalf", "secondHalf"),
        3 to listOf("firstThird", "secondThird", "thirdThird"),
    )

    /**
     * The dot's layers for [colors] (WUBRG letters), top first, on the modern frame's type line: none when there are no
     * colours. Four or five colours show their first three.
     */
    fun layers(colors: String): List<FrameLayer> {
        val letters = FrameColors.normalise(colors).take(SPLITS.keys.max()).map { "$it".lowercase() }
        if (letters.isEmpty()) return emptyList()
        val pips = letters.mapIndexed { i, letter ->
            val mask = SPLITS[letters.size]?.get(i)?.let { listOf("$BASE$it.svg") }.orEmpty()
            FrameLayer("${letter.uppercase()} Pip", "$BASE$letter.svg", mask)
        }
        return pips.reversed() + FrameLayer("Colour indicator ring", BASE + "base.png", bounds = RING)
    }
}
