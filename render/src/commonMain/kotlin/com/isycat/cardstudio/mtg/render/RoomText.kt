package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.mtg.model.Adventure
import com.isycat.cardstudio.mtg.model.CardElement
import com.isycat.cardstudio.mtg.model.FuseReminder
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.RoomReminder
import com.isycat.cardstudio.mtg.render.frame.AftermathLayout
import com.isycat.cardstudio.mtg.render.frame.M15Layout
import com.isycat.cardstudio.mtg.render.frame.RoomLayout
import com.isycat.cardstudio.mtg.render.frame.RunStyle
import com.isycat.cardstudio.mtg.render.frame.SplitLayout
import com.isycat.cardstudio.mtg.render.frame.TextBox
import com.isycat.cardstudio.mtg.render.frame.Turn
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Color
import org.jetbrains.skia.Rect
import kotlin.math.min

/**
 * A room's text as its frame sets it, on the card turned on its side ([RoomLayout]): each door's name and mana cost in
 * the bar along its top and its rules (the left door's with its flavour text) in its box at the bottom; the type line
 * across both doors in white, the left door's at its start and the right door's at its end when it's another, short of
 * the set symbol; and the room's reminder ([RoomReminder], left out of the doors' rules) centred under it, in white
 * italics, unless reminders are hidden. The left door
 * is the card's own, the right door its [MtgCard.adventure], whose parts are keyed as an adventure's.
 *
 * A split card's halves are set the same way on the split frame ([SplitLayout]), each with its own type line short of
 * its set symbol, and the left half's rules with the card's flavour text; a fuse card's Fuse paragraph ([FuseReminder],
 * left out of both halves' rules) is centred in the bar across their foot. An aftermath card's halves are set the same
 * way, its own spell's upright on top and the second's turned below ([AftermathLayout]).
 */
class RoomText(private val text: CardText) {
    /**
     * A part laid out on the card turned as it's printed ([turn]): what it prints as, its key and label, the box it covers,
     * whether it's in black ink alone ([TextBox.blackInk]), how its symbols alone are drawn (null without any) and how
     * it's drawn. [slot] is the box it's laid out in, printed or empty, where a click finds its field.
     */
    class Part(
        val element: CardElement,
        val key: String,
        val label: String,
        val bounds: Rect?,
        val blackInk: Boolean = false,
        val symbols: ((Canvas) -> Unit)? = null,
        val turn: Turn = Turn.UP,
        val slot: Rect? = null,
        val draw: (Canvas) -> Unit,
    ) {
        /** This part, laid out on the card turned [to]. */
        fun turned(to: Turn) = Part(element, key, label, bounds, blackInk, symbols, to, slot, draw)

        companion object {
            /**
             * [laid] (or its group [group]) as a part, drawn in [style]'s colours. A whole text, or the rules group, has the
             * box it's laid out in as its slot; the flavour after the rules is found by its lines.
             */
            fun of(
                element: CardElement,
                key: String,
                label: String,
                laid: TextBox.Laid,
                group: Int? = null,
                style: TextBox = laid.style,
            ): Part {
                val slot = laid.style.box.rect.takeIf { group == null || group == 0 }
                val bounds = if (group == null) laid.bounds else laid.boundsOf(group)
                return Part(element, key, label, bounds, style.blackInk, laid.symbols(group), slot = slot) {
                    laid.drawWith(style, it, group)
                }
            }

            /** A mana cost laid out in [box], as a part, with an empty cost's room ([Box.costRoom]) as its slot. */
            fun cost(key: String, label: String, laid: TextBox.Laid, box: Box) =
                Part(CardElement.COST, key, label, laid.bounds, slot = box.costRoom().rect) { laid.draw(it) }
        }
    }

    /**
     * [card]'s parts, the type line kept short of the [symbol]'s box, each in a box styled by [style] (given the part's
     * id).
     */
    fun parts(card: MtgCard, symbol: Rect?, style: (String, TextBox) -> TextBox): List<Part> {
        val m = card.misc
        val rightDoor = card.adventure ?: Adventure()
        val size = RoomLayout.RULES_SIZE + m.rulesSizeOffset.toFloat()
        return buildList {
            addAll(door(RoomLayout.LEFT, Adventure(card.name, card.cost), right = false, style))
            addAll(door(RoomLayout.RIGHT, rightDoor, right = true, style))
            // The left door's rules and flavour share its box and size, but are separate parts.
            val area = RoomLayout.LEFT.rules
            val pieces = text.rules(RoomReminder.strip(card.rules), card.flavor, m.italicReminders, m.hideReminders, m.flavorBar)
            val laid = style("rules", TextBox(area, size)).layout(pieces)
            val flavorStyle = style("flavor", TextBox(area, size))
            add(Part.of(CardElement.RULES, CardElement.RULES.id, "Left door rules text", laid, 0))
            add(Part.of(CardElement.FLAVOR, CardElement.FLAVOR.id, "Left door flavour text", laid, CardText.FLAVOR, flavorStyle))
            val rightRules =
                style("rules", TextBox(RoomLayout.RIGHT.rules, size))
                    .layout(text.rules(RoomReminder.strip(rightDoor.rules), "", m.italicReminders, m.hideReminders, m.flavorBar))
            add(Part.of(CardElement.RULES, CardRenderer.ADVENTURE + "rules", "Right door rules text", rightRules))
            addAll(types(card.type, rightDoor.type, symbol, style))
            if (!m.hideReminders) {
                val reminder =
                    style("reminder", TextBox(RoomLayout.REMINDER, RoomLayout.REMINDER_SIZE, Color.WHITE, TextBox.Align.CENTER))
                        .layout(text.rules(RoomReminder.TEXT, "", italicReminders = true))
                add(Part.of(CardElement.RULES, "rules:reminder", "Room reminder", reminder))
            }
        }
    }

    /**
     * [card]'s halves as a split card's, each type line kept short of its set symbol's box ([symbols], the left half's
     * and the right's), each part in a box styled by [style] (given the part's id).
     */
    fun split(card: MtgCard, symbols: Pair<Rect?, Rect?>, style: (String, TextBox) -> TextBox): List<Part> {
        val m = card.misc
        val fuse = FuseReminder.of(card)
        val own = Adventure(card.name, card.cost, card.type, FuseReminder.strip(card.rules))
        val second = (card.adventure ?: Adventure()).let { it.copy(rules = FuseReminder.strip(it.rules)) }
        val halves = SplitLayout.of(card)
        val fuseBar = fuse?.let {
            val laid = style("rules", TextBox(SplitLayout.FUSE, SplitLayout.FUSE_SIZE, align = TextBox.Align.CENTER, oneLine = true))
                .layout(text.rules(it, "", m.italicReminders, m.hideReminders))
            Part.of(CardElement.RULES, "rules:fuse", "Fuse", laid)
        }
        return listOf(halves.own to own, halves.second to second).flatMapIndexed { i, (half, spell) ->
            val right = i == 1
            val what = half.what
            val key = if (right) CardRenderer.ADVENTURE else ""
            val symbol = if (right) symbols.second else symbols.first
            val end = symbol?.let { min(half.type.right, it.left - CardRenderer.TITLE_GAP) } ?: half.type.right
            val type =
                style("type", TextBox(half.type.withRight(end), half.sizes.type, oneLine = true))
                    .layout(text.line(spell.type, RunStyle(Fonts.BELEREN)))
            val area = half.door.rules
            val size = half.sizes.rules + m.rulesSizeOffset.toFloat()
            val laid = style("rules", TextBox(area, size))
                .layout(text.rules(spell.rules, if (right) "" else card.flavor, m.italicReminders, m.hideReminders, m.flavorBar))
            val parts = door(half.door, spell, right, style, what, half.sizes.name, SplitLayout.COST_SIZE) + listOfNotNull(
                Part.of(CardElement.TYPE, key + CardElement.TYPE.id, "$what type line", type),
                Part.of(CardElement.RULES, key + CardElement.RULES.id, "$what rules text", laid, 0),
                if (right) {
                    null
                } else {
                    Part.of(
                        CardElement.FLAVOR,
                        CardElement.FLAVOR.id,
                        "$what flavour text",
                        laid,
                        CardText.FLAVOR,
                        style("flavor", TextBox(area, size)),
                    )
                },
            )
            parts.map { it.turned(half.turn) }
        } + listOfNotNull(fuseBar)
    }

    // A door's (or a split card's half's) mana cost at the end of its bar, and its name ([spell]'s), which stops short of
    // the cost. The right door's parts are keyed as an adventure's.
    private fun door(
        door: RoomLayout.Door,
        spell: Adventure,
        right: Boolean,
        style: (String, TextBox) -> TextBox,
        what: String = if (right) "Right door" else "Left door",
        nameSize: Float = RoomLayout.NAME_SIZE,
        costSize: Float = RoomLayout.COST_SIZE,
    ): List<Part> {
        val key = if (right) CardRenderer.ADVENTURE else ""
        val costBox = TextBox(
            door.cost,
            costSize,
            align = TextBox.Align.RIGHT,
            oneLine = true,
            shadow = TextBox.Shadow(M15Layout.COST_SHADOW_X, M15Layout.COST_SHADOW_Y),
        )
        val laidCost = style("cost", costBox).layout(text.cost(spell.cost))
        val nameRight = laidCost.bounds?.let { min(door.name.right, it.left - CardRenderer.TITLE_GAP) } ?: door.name.right
        val laidName =
            style("name", TextBox(door.name.withRight(nameRight), nameSize, oneLine = true))
                .layout(text.line(spell.name, RunStyle(Fonts.BELEREN)))
        return listOf(
            Part.cost(key + CardElement.COST.id, "$what mana cost", laidCost, door.cost),
            Part.of(CardElement.NAME, key + CardElement.NAME.id, "$what name", laidName),
        )
    }

    // The type line: the left door's, and the right door's at the far end when it's another, each with half the line.
    private fun types(left: String, right: String, symbol: Rect?, style: (String, TextBox) -> TextBox): List<Part> {
        val line = RoomLayout.TYPE
        val end = symbol?.let { min(line.right, it.left - CardRenderer.TITLE_GAP) } ?: line.right
        val second = right.trim().takeIf { it.isNotEmpty() && it != left.trim() }
        val middle = (line.x + end) / 2
        fun part(box: Box, type: String, align: TextBox.Align, key: String, label: String): Part {
            val laid =
                style("type", TextBox(box, RoomLayout.TYPE_SIZE, Color.WHITE, align, oneLine = true))
                    .layout(text.line(type, RunStyle(Fonts.BELEREN)))
            return Part.of(CardElement.TYPE, key, label, laid)
        }
        val leftEnd = if (second != null) middle - CardRenderer.TITLE_GAP / 2 else end
        return listOfNotNull(
            part(line.withRight(leftEnd), left, TextBox.Align.LEFT, CardElement.TYPE.id, "Left door type line"),
            second?.let {
                val box = line.withLeft(middle + CardRenderer.TITLE_GAP / 2).withRight(end)
                part(box, it, TextBox.Align.RIGHT, CardRenderer.ADVENTURE + CardElement.TYPE.id, "Right door type line")
            },
        )
    }
}
