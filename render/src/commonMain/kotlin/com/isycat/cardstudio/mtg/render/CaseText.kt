package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.mtg.render.frame.CaseLayout
import com.isycat.cardstudio.mtg.render.frame.Piece
import com.isycat.cardstudio.mtg.render.frame.TextBox

/**
 * A case's rules as its frame sets them, down the right half: as large as they fit, then, as printed cases spread them,
 * the room left over goes into the gaps before its To solve and Solved sections, its first and last baselines where
 * printed cases' are.
 */
object CaseText {
    /**
     * The rules from [pieces] (given how much further down each section after the first goes) laid out from [size] down,
     * in [ink], in boxes styled by [style].
     */
    fun layout(size: Float, ink: Int, style: (TextBox) -> TextBox, pieces: (Float) -> List<Piece>): TextBox.Laid {
        val fitted = style(TextBox(CaseLayout.RULES, size, ink)).layout(pieces(0f))
        val spread = spreadOf(fitted) ?: return fitted
        val s = fitted.size
        val top = CaseLayout.FIRST_BASELINE - s * TextBox.BASELINE
        val box = Box(CaseLayout.RULES.x, top, CaseLayout.RULES.w, CaseLayout.LAST_BASELINE + s - top)
        return style(TextBox(box, s, ink, verticalCenter = false)).layout(pieces(spread))
    }

    // How much further down each of [laid]'s sections after its first goes to spread them from the first baseline to the
    // last, or null when there's no gap or no room.
    private fun spreadOf(laid: TextBox.Laid): Float? {
        val gaps = laid.items.count { it is TextBox.Item.Picture && it.group == 0 }
        val baselines = laid.items.filterIsInstance<TextBox.Item.Text>().map { it.baseline }
        if (gaps == 0 || baselines.isEmpty()) return null
        val room = CaseLayout.LAST_BASELINE - CaseLayout.FIRST_BASELINE - (baselines.max() - baselines.min())
        return (room / gaps).takeIf { it > 0f }
    }
}
