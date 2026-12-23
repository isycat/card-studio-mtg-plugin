package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.TextStyle
import com.isycat.cardstudio.mtg.model.TextStyles
import com.isycat.cardstudio.mtg.render.CardRenderer.Companion.parseColor
import com.isycat.cardstudio.mtg.render.frame.M15Layout
import com.isycat.cardstudio.mtg.render.frame.TextBox
import org.jetbrains.skia.Color

/** A card's own text styles (its Misc's), laid over the boxes its parts are set in. */
internal object StyledText {
    /** [box] with [card]'s text style for [part] (and for every part) laid over it. */
    fun of(card: MtgCard, part: String, box: TextBox): TextBox {
        val style = styleOf(card, part) ?: return box
        val color = style.color?.let(::parseColor) ?: box.color
        return TextBox(
            box.box, box.size, color, box.align, box.oneLine,
            shadowOf(
                style,
                box,
            ),
            outlineOf(style, box), box.verticalCenter, box.symbolSpacing, box.stamp, box.middle, box.asides, box.under,
        )
    }

    private fun outlineOf(style: TextStyle, box: TextBox): TextBox.Outline? {
        val color = style.outlineColor?.let(::parseColor)
        return when (style.outline) {
            true -> TextBox.Outline(box.outline?.width ?: M15Layout.INFO_OUTLINE, color ?: Color.BLACK)
            false -> null
            null -> box.outline?.let { o -> color?.let { o.copy(color = it) } ?: o }
        }
    }

    private fun shadowOf(style: TextStyle, box: TextBox): TextBox.Shadow? {
        val color = style.shadowColor?.let(::parseColor)
        return when (style.shadow) {
            true -> TextBox.Shadow(
                box.shadow?.dx ?: M15Layout.COST_SHADOW_X,
                box.shadow?.dy ?: M15Layout.COST_SHADOW_Y,
                color ?: Color.BLACK,
            )
            false -> null
            null -> box.shadow?.let { s -> color?.let { s.copy(color = it) } ?: s }
        }
    }

    /** [card]'s own text style for [part], its style for every part laid under it; null when it has neither. */
    fun styleOf(card: MtgCard, part: String): TextStyle? {
        val all = card.misc.textStyles[TextStyles.ALL]
        val own = card.misc.textStyles[part]
        if (all == null) return own
        if (own == null) return all
        return TextStyle(
            own.color ?: all.color,
            own.outline ?: all.outline,
            own.outlineColor ?: all.outlineColor,
            own.shadow ?: all.shadow,
            own.shadowColor ?: all.shadowColor,
        )
    }
}
