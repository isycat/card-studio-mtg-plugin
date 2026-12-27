package com.isycat.cardstudio.mtg.ui

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.isycat.cardstudio.kit.ui.GroupTitle
import com.isycat.cardstudio.kit.ui.PanelField
import com.isycat.cardstudio.kit.ui.SettingHint
import com.isycat.cardstudio.kit.ui.SettingRow
import com.isycat.cardstudio.kit.ui.partField
import com.isycat.cardstudio.mtg.model.Adventure
import com.isycat.cardstudio.mtg.model.CardLayouts
import com.isycat.cardstudio.mtg.model.CostWords
import com.isycat.cardstudio.mtg.model.ManaCost
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.TypeLine
import com.isycat.cardstudio.mtg.plugin.EditorSession

/** The name and mana cost, the type line, the rules and flavour text, and the power and toughness. */
@Composable
internal fun CardSection(session: EditorSession, card: MtgCard, icons: FieldIcons) {
    val editor = session.editor
    val layout = CardLayouts.of(card)
    // A room's own name, cost, type and rules are its left door's; the right door's follow.
    if (layout == CardLayouts.ROOM) GroupTitle("Left door")
    if (layout == CardLayouts.SPLIT) GroupTitle(if (CardLayouts.isAftermath(card)) "Top half" else "Left half")
    LabelledText("Name", "name", card.name, icons, symbols = false, placeholder = "e.g. Llanowar Elves") { v ->
        editor.edit("name") { it.copy(name = v) }
    }
    SettingRow("Mana cost") {
        ManaCostField(card.cost, { v -> editor.edit("cost") { it.copy(cost = v) } }, icons, Modifier.weight(1f).partField("cost"))
    }
    TypeLineRow(card.type, "type", icons, "e.g. Creature — Elf Druid") { v -> editor.edit("type") { it.copy(type = v) } }
    val walker = layout == CardLayouts.PLANESWALKER
    if (walker) {
        LabelledText("Abilities", "rules", card.rules, icons, singleLine = false, placeholder = "+1: Draw a card.") { v ->
            editor.edit("rules") { it.copy(rules = v) }
        }
        SettingHint("One ability per line. Start it with its loyalty cost, like +1:, −2: or 0:, for a badge; a line without one has none.")
    } else if (layout in CardLayouts.SAGAS) {
        LabelledText("Chapters", "rules", card.rules, icons, singleLine = false, placeholder = "I — Draw a card.") { v ->
            editor.edit("rules") { it.copy(rules = v) }
        }
        SettingHint(
            "Start each chapter with its numerals and a dash, like I — or II, III —. Lines before the first chapter, like the reminder, go at the top.",
        )
    } else if (layout == CardLayouts.CASE) {
        LabelledText("Rules text", "rules", card.rules, icons, singleLine = false, placeholder = "To solve — …") { v ->
            editor.edit("rules") { it.copy(rules = v) }
        }
        SettingHint("Start a line with To solve or Solved for a bar above it, as cases print them.")
    } else if (layout == CardLayouts.CLASS) {
        LabelledText("Levels", "rules", card.rules, icons, singleLine = false, placeholder = "[2][u]: Level 2") { v ->
            editor.edit("rules") { it.copy(rules = v) }
        }
        SettingHint(
            "Put a line like [2][u]: Level 2 before each level after the first, for its bar. A reminder on a line of its own at the top gets a bar under it.",
        )
    } else if (layout == CardLayouts.STATION) {
        LabelledText("Rules text", "rules", card.rules, icons, singleLine = false, placeholder = "STATION 3+") { v ->
            editor.edit("rules") { it.copy(rules = v) }
        }
        SettingHint(
            "Put each threshold on a line of its own, like STATION 3+, with its abilities under it. Lines before the first go at the top.",
        )
    } else {
        LabelledText("Rules text", "rules", card.rules, icons, singleLine = false, placeholder = "[t]: Add [g].") { v ->
            editor.edit("rules") { it.copy(rules = v) }
        }
        SettingHint("Symbols go in square brackets, like [t], [2] or [g]. Reminder text in (parentheses) is set in italics.")
    }
    LabelledText("Flavour", "flavor", card.flavor, icons, singleLine = false, symbols = false) { v ->
        editor.edit("flavor") { it.copy(flavor = v) }
    }
    SettingHint("Flavour text is set in italics. A word written *like this* is set upright, for emphasis.")
    if (walker) {
        SettingRow("Loyalty") {
            PanelField(card.loyalty, { v ->
                editor.edit("loyalty") { it.copy(loyalty = v) }
            }, Modifier.width(PT_WIDTH).partField("loyalty"), placeholder = "e.g. 4")
        }
        SettingHint("Starting loyalty, in the shield")
    } else if (layout == CardLayouts.BATTLE) {
        SettingRow("Defence") {
            PanelField(card.loyalty, { v ->
                editor.edit("loyalty") { it.copy(loyalty = v) }
            }, Modifier.width(PT_WIDTH).partField("loyalty"), placeholder = "e.g. 5")
        }
        SettingHint("In the shield at the rules' end")
    } else if (layout in PT_LAYOUTS || layout in CardLayouts.TWO_SPELLS) {
        SettingRow("P/T") {
            PanelField(card.pt, { v ->
                editor.edit("pt") { it.copy(pt = v) }
            }, Modifier.width(PT_WIDTH).partField("pt"), placeholder = "e.g. 2/2")
        }
        SettingHint("Power and toughness; blank for no box")
    }
    if (layout in CardLayouts.TWO_SPELLS || layout in CardLayouts.SIDEWAYS) {
        AdventureFields(session, card.adventure ?: Adventure(), icons, SecondSpell.of(layout, CardLayouts.isAftermath(card)))
    }
}

/**
 * The card's second spell, as [words] word it: an adventurer's adventure or an omen on the left of the text box, a
 * room's right door, or a split card's right half (an aftermath card's bottom half). Its name and mana cost, its type
 * line and its rules.
 */
@Composable
private fun AdventureFields(session: EditorSession, adventure: Adventure, icons: FieldIcons, words: SecondSpell) {
    fun edit(property: String, change: (Adventure) -> Adventure) =
        session.editor.edit(Parts.ADVENTURE + property) { it.copy(adventure = change(it.adventure ?: Adventure())) }
    GroupTitle(words.title)
    val example = words.name
    LabelledText("Name", Parts.ADVENTURE + "name", adventure.name, icons, symbols = false, placeholder = example) { v ->
        edit("name") { it.copy(name = v) }
    }
    SettingRow("Mana cost") {
        ManaCostField(
            adventure.cost,
            { v -> edit("cost") { it.copy(cost = v) } },
            icons,
            Modifier.weight(1f).partField(Parts.ADVENTURE + "cost"),
        )
    }
    TypeLineRow(
        adventure.type,
        Parts.ADVENTURE + "type",
        icons,
        words.type,
    ) { v ->
        edit("type") { it.copy(type = v) }
    }
    LabelledText("Rules text", Parts.ADVENTURE + "rules", adventure.rules, icons, singleLine = false) { v ->
        edit("rules") { it.copy(rules = v) }
    }
    SettingHint(words.hint)
}

/** How the editor words a layout's second spell: its group's [title], example [name] and [type], and a [hint]. */
private class SecondSpell(val title: String, val name: String, val type: String, val hint: String) {
    companion object {
        /** The words for [layout]'s second spell; a split card's are an [aftermath] card's bottom half's. */
        fun of(layout: String, aftermath: Boolean = false) = when (layout) {
            CardLayouts.OMEN -> OMEN
            CardLayouts.PREPARE -> PREPARE
            CardLayouts.ROOM -> ROOM
            CardLayouts.SPLIT -> if (aftermath) AFTERMATH else SPLIT
            else -> ADVENTURE
        }

        private val ADVENTURE = SecondSpell(
            "Adventure",
            "e.g. Stomp",
            "e.g. Instant — Adventure",
            "The adventure goes on the book's left page, the card's own rules and flavour on the right.",
        )
        private val OMEN = SecondSpell(
            "Omen",
            "e.g. Skimming Strike",
            "e.g. Instant — Omen",
            "The omen goes in the box on the left, the card's own rules and flavour on the right.",
        )
        private val PREPARE = SecondSpell(
            "Prepared spell",
            "e.g. Arcane Lesson",
            "e.g. Sorcery",
            "The prepared spell goes in the box on the right, the card's own rules and flavour on the left.",
        )
        private val SPLIT = SecondSpell(
            "Right half",
            "e.g. Ice",
            "e.g. Instant",
            "Each half has its own picture: pick which half a picture is on under Artwork. Start this half's rules with " +
                "Aftermath for an aftermath card.",
        )
        private val AFTERMATH = SecondSpell(
            "Bottom half",
            "e.g. Ribbons",
            "e.g. Sorcery",
            "Its rules start with Aftermath, so it's printed turned in the bottom half. Each half has its own picture: " +
                "pick which half a picture is on under Artwork.",
        )
        private val ROOM = SecondSpell(
            "Right door",
            "e.g. Locker Room",
            "e.g. Enchantment — Room",
            "The doors share the picture and the type line, which shows this type at its end only when it's another. " +
                "The room's reminder prints once, under the type line.",
        )
    }
}

/** A type line, with suggestions as it's typed, its dashes tidied when it's left. */
@Composable
internal fun TypeLineRow(value: String, part: String, icons: FieldIcons, placeholder: String, onChange: (String) -> Unit) {
    SettingRow("Type line") {
        IconTextField(
            value,
            onChange,
            icons,
            Modifier.weight(1f).partField(part),
            symbols = false,
            placeholder = placeholder,
            suggest = { text, caret -> TypeSuggestions.at(text, caret) },
            onFocusLost = { TypeLine.tidy(value).let { if (it != value) onChange(it) } },
        )
    }
}

private val PT_WIDTH = 96.dp

/** The layouts that print power/toughness (adventurers' and omens' as well). */
private val PT_LAYOUTS = CardLayouts.MODERN + setOf(CardLayouts.SAGA_CREATURE, CardLayouts.STATION)

/**
 * The mana cost, shown as its symbols as it's typed: the quick way (`2wu`, `2 white blue`), as pasted (`{2}{W}{U}`), or
 * picked from the field's mana menu. Leaving the field writes it the editor's way, `[2][white][blue]`.
 */
@Composable
internal fun ManaCostField(
    value: String,
    onChange: (String) -> Unit,
    icons: FieldIcons,
    modifier: Modifier = Modifier,
    pickerInline: Boolean = false,
) {
    IconTextField(
        value,
        onChange,
        icons,
        modifier,
        placeholder = "e.g. 2wu or {2}{W}{U}",
        manaOnly = true,
        pickerInline = pickerInline,
        parse = CostWords::parse,
        onFocusLost = { ManaCost.normalise(value).let { if (it != value) onChange(it) } },
    )
}

/** A labelled text with icon markup, registered as [part]'s field ([field] when the part has several). */
@Composable
internal fun LabelledText(
    label: String,
    part: String,
    value: String,
    icons: FieldIcons,
    field: String = part,
    singleLine: Boolean = true,
    symbols: Boolean = true,
    placeholder: String? = null,
    onChange: (String) -> Unit,
) {
    SettingRow(label) {
        IconTextField(
            value,
            onChange,
            icons,
            Modifier.weight(1f).partField(part, field),
            singleLine = singleLine,
            placeholder = placeholder,
            symbols = symbols,
        )
    }
}
