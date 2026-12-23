package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.mtg.render.frame.Piece
import com.isycat.cardstudio.mtg.render.frame.TextBox

/**
 * Texts stacked in bands that share an area's height, as a planeswalker's abilities and a saga's chapters are: each band
 * as tall as its text with some padding, and an even share of what's left over, so a long text gets a tall band. Every
 * text is set at one size, the largest (from a start, a pixel at a time) at which they all fit.
 */
internal object Bands {
    /** The [size] the texts fit at, and each band's height. */
    class Fit(val size: Float, val heights: List<Float>)

    /**
     * Fits [count] texts in [height], from [size] down, each band [padding] of the size above and below its text, which
     * takes [textHeight] (of the text's index, at a size).
     */
    fun fit(count: Int, size: Float, height: Float, padding: Float, textHeight: (Int, Float) -> Float): Fit {
        if (count == 0) return Fit(size, emptyList())
        var s = size
        while (s > 1f) {
            val needs = (0 until count).map { textHeight(it, s) + 2 * padding * s }
            if (needs.sum() <= height) {
                val spare = (height - needs.sum()) / count
                return Fit(s, needs.map { it + spare })
            }
            s -= 1f
        }
        return Fit(1f, List(count) { height / count })
    }

    /** The height [pieces] take, set [width] wide at size [s]: from their first line's top to their last line's bottom. */
    fun textHeight(pieces: List<Piece>, width: Float, s: Float): Float {
        val laid = TextBox(Box(0f, 0f, width, CardSize.HEIGHT), s, verticalCenter = false).layout(pieces)
        // A line of symbols alone is rare enough to count by its words' lines.
        val baselines = laid.items.filterIsInstance<TextBox.Item.Text>().map { it.baseline }
        if (baselines.isEmpty()) return s
        return baselines.max() - baselines.min() + s
    }
}
