package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.model.CardLayouts
import com.isycat.cardstudio.mtg.model.FrameColors
import com.isycat.cardstudio.mtg.model.MtgCard

/**
 * The see-through frame colourless cards print (Ugin, Eye of the Storms, TDM; Case of the Shattered Pact, MKM): the
 * illustration runs on under the whole card, and the frame round it, the text box and the bars are glass over it, a
 * silver one the illustration shows through, the text box and bars more frosted than the frame. The pinlines, the
 * border and the badges stay as they are, and a planeswalker frame's outlines keep only their black lines. A colourless
 * card that's neither an artifact nor a land has it, on the modern, case and planeswalker frames, devoid cards among
 * them (Sowing Mycospawn, MH3).
 */
object SeeThroughFrames {
    /** Whether [card] prints the see-through frame. */
    fun applies(card: MtgCard): Boolean = FrameColors.colorsOf(card).isEmpty() && !card.type.contains("Artifact") &&
        !card.type.contains("Land") && CardLayouts.of(card) in LAYOUTS

    /**
     * [layers] (a frame's, top first) with their frame, text box and bars made glass: a [devoid] card's text box nearly
     * opaque, as Sowing Mycospawn (MH3) prints it.
     */
    fun of(layers: List<FrameLayer>, devoid: Boolean = false): List<FrameLayer> = layers.map { layer ->
        when (layer.name.substringAfterLast(' ')) {
            "Frame" -> layer.copy(src = FrameLayer.fill(FRAME_GLASS), tint = null, grey = false, alpha = FRAME_ALPHA)
            "Rules", "Text" -> layer.copy(
                src = FrameLayer.fill(TEXT_GLASS),
                tint = null,
                grey = false,
                alpha = if (devoid) DEVOID_TEXT_ALPHA else TEXT_ALPHA,
            )
            "Title", "Type" -> layer.copy(grey = true, alpha = BAR_ALPHA)
            "Outlines" -> layer.copy(linesOnly = FrameLayer.LINES)
            else -> layer
        }
    }

    private val LAYOUTS = setOf(CardLayouts.NORMAL, CardLayouts.CASE, CardLayouts.PLANESWALKER)

    // The glass: a silver frame half see-through, and a near-white frosted text box and bars that let a little through.
    private const val FRAME_GLASS = 0xFFAEAEB2.toInt()
    private const val FRAME_ALPHA = 0.5f
    private const val TEXT_GLASS = 0xFFF2F1F2.toInt()
    private const val TEXT_ALPHA = 0.7f
    private const val DEVOID_TEXT_ALPHA = 0.9f
    private const val BAR_ALPHA = 0.85f
}
