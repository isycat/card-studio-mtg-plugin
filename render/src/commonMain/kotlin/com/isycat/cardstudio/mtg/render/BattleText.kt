package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.mtg.model.CardElement
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.render.frame.BattleLayout
import com.isycat.cardstudio.mtg.render.frame.M15Layout
import com.isycat.cardstudio.mtg.render.frame.RunStyle
import com.isycat.cardstudio.mtg.render.frame.TextBox
import com.isycat.cardstudio.mtg.render.frame.TransformLayout
import org.jetbrains.skia.Color
import org.jetbrains.skia.Rect
import kotlin.math.min

/**
 * A battle's front's text as its frame sets it, on the card turned on its side ([BattleLayout]): the name and mana cost
 * in the title bar, the type line short of the set symbol, the rules and flavour text, the back face's power and
 * toughness in grey at the end of the rules box's foot, and the defence in white in the shield.
 */
class BattleText(private val text: CardText) {
    /**
     * [card]'s parts, the type line kept short of the [symbol]'s box, with the back face's power and toughness [backPt]
     * (blank for none), each in a box styled by [style] (given the part's id).
     */
    fun parts(card: MtgCard, symbol: Rect?, backPt: String, style: (String, TextBox) -> TextBox): List<RoomText.Part> = buildList {
        val m = card.misc
        val costBox = TextBox(
            BattleLayout.COST,
            BattleLayout.COST_SIZE,
            align = TextBox.Align.RIGHT,
            oneLine = true,
            shadow = TextBox.Shadow(M15Layout.COST_SHADOW_X, M15Layout.COST_SHADOW_Y),
        )
        val cost = style("cost", costBox).layout(text.cost(card.cost))
        add(RoomText.Part.cost(CardElement.COST.id, CardElement.COST.displayName, cost, BattleLayout.COST))
        val nameRight = cost.bounds?.let { min(BattleLayout.NAME.right, it.left - CardRenderer.TITLE_GAP) } ?: BattleLayout.NAME.right
        val name = style("name", TextBox(BattleLayout.NAME.withRight(nameRight), BattleLayout.NAME_SIZE, oneLine = true))
            .layout(text.line(card.name, RunStyle(Fonts.BELEREN)))
        add(RoomText.Part.of(CardElement.NAME, CardElement.NAME.id, CardElement.NAME.displayName, name))
        val typeRight = symbol?.let { min(BattleLayout.TYPE.right, it.left - CardRenderer.TITLE_GAP) } ?: BattleLayout.TYPE.right
        val type = style("type", TextBox(BattleLayout.TYPE.withRight(typeRight), BattleLayout.TYPE_SIZE, oneLine = true))
            .layout(text.line(card.type, RunStyle(Fonts.BELEREN)))
        add(RoomText.Part.of(CardElement.TYPE, CardElement.TYPE.id, CardElement.TYPE.displayName, type))
        // The back face's power and toughness first: the rules' lines beside it, and beside the shield, end short of them.
        val pt = backPt.takeIf { it.isNotBlank() }?.let {
            val box = TextBox(
                BattleLayout.BACK_PT,
                BattleLayout.BACK_PT_SIZE,
                TransformLayout.BACK_PT_COLOR,
                TextBox.Align.RIGHT,
                oneLine = true,
            )
            style("pt", box).layout(text.line(it, RunStyle(Fonts.BELEREN_SMALL_CAPS)))
        }
        val size = BattleLayout.RULES_SIZE + m.rulesSizeOffset.toFloat()
        val rules = style("rules", TextBox(BattleLayout.RULES, size, asides = listOfNotNull(pt?.ink, BattleLayout.SHIELD.rect)))
            .layout(text.rules(card.rules, card.flavor, m.italicReminders, m.hideReminders, m.flavorBar))
        add(RoomText.Part.of(CardElement.RULES, CardElement.RULES.id, CardElement.RULES.displayName, rules, 0))
        val flavorStyle = style("flavor", TextBox(BattleLayout.RULES, size))
        add(
            RoomText.Part.of(
                CardElement.FLAVOR,
                CardElement.FLAVOR.id,
                CardElement.FLAVOR.displayName,
                rules,
                CardText.FLAVOR,
                flavorStyle,
            ),
        )
        pt?.let { add(RoomText.Part.of(CardElement.PT, "pt:back", "Back face's power/toughness", it)) }
        if (card.loyalty.isNotBlank()) {
            val box = TextBox(BattleLayout.DEFENSE, BattleLayout.DEFENSE_SIZE, Color.WHITE, TextBox.Align.CENTER, oneLine = true)
            val laid = style("loyalty", box).layout(text.line(card.loyalty, RunStyle(Fonts.BELEREN_SMALL_CAPS)))
            add(RoomText.Part.of(CardElement.LOYALTY, CardElement.LOYALTY.id, "Defence", laid))
        }
    }
}
