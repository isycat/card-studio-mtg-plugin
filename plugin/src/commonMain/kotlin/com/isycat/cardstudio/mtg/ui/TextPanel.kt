package com.isycat.cardstudio.mtg.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.isycat.cardstudio.kit.editor.CardActions
import com.isycat.cardstudio.kit.ui.ControlHeight
import com.isycat.cardstudio.kit.ui.GroupTitle
import com.isycat.cardstudio.kit.ui.PanelField
import com.isycat.cardstudio.kit.ui.PanelSection
import com.isycat.cardstudio.kit.ui.PickOption
import com.isycat.cardstudio.kit.ui.Picker
import com.isycat.cardstudio.kit.ui.SendToSheetButton
import com.isycat.cardstudio.kit.ui.SettingHint
import com.isycat.cardstudio.kit.ui.SettingRow
import com.isycat.cardstudio.kit.ui.SmallIconButton
import com.isycat.cardstudio.kit.ui.Tooltip
import com.isycat.cardstudio.kit.ui.partField
import com.isycat.cardstudio.kit.ui.selectsPart
import com.isycat.cardstudio.mtg.editor.CardLayers
import com.isycat.cardstudio.mtg.editor.EditorActions
import com.isycat.cardstudio.mtg.model.Adventure
import com.isycat.cardstudio.mtg.model.CardInfo
import com.isycat.cardstudio.mtg.model.CardLayouts
import com.isycat.cardstudio.mtg.model.CostWords
import com.isycat.cardstudio.mtg.model.Design
import com.isycat.cardstudio.mtg.model.ManaCost
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.Rarity
import com.isycat.cardstudio.mtg.model.TypeLine
import com.isycat.cardstudio.mtg.plugin.EditorSession
import com.isycat.compose.components.ClassicButtonDefaults
import com.isycat.compose.components.HoverTooltip
import com.isycat.compose.components.MiddleClickScroll
import com.isycat.compose.components.ScrollHintColumn
import com.isycat.compose.components.clearFocusOnPress

/**
 * The right panel: the card's words as they sit on the card (the name and cost, the type line, the rules and flavour,
 * the power and toughness), then the set and collector line, the rarely needed Misc folded away at the end, and the
 * button that sends the card to the sheet under it all, where cardSTUDIO keeps its export button.
 */
@Composable
fun TextPanel(session: EditorSession, card: MtgCard, icons: FieldIcons, modifier: Modifier = Modifier) {
    val background = MaterialTheme.colorScheme.surface
    Column(modifier.background(background)) {
        ScrollHintColumn(Modifier.weight(1f).fillMaxWidth(), fadeColor = background, middleClick = MiddleClickScroll.Drag) {
            PanelSection(Sections.CARD, "Card", session.sections) { CardSection(session, card, icons) }
            HorizontalDivider()
            PanelSection(Sections.INFO, "Set and collector line", session.sections) { InfoSection(session, card) }
            HorizontalDivider()
            PanelSection(Sections.MISC, "Misc", session.sections) { MiscSection(session, card, icons) }
            Spacer(Modifier.height(24.dp))
        }
        HorizontalDivider()
        SendButton(session, card, Modifier.fillMaxWidth().clearFocusOnPress().padding(12.dp))
    }
}

/** The name and mana cost, the type line, the rules and flavour text, and the power and toughness. */
@Composable
private fun CardSection(session: EditorSession, card: MtgCard, icons: FieldIcons) {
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
            Spacer(Modifier.width(12.dp))
            FieldNote("Starting loyalty, in the shield")
        }
    } else if (layout == CardLayouts.BATTLE) {
        SettingRow("Defence") {
            PanelField(card.loyalty, { v ->
                editor.edit("loyalty") { it.copy(loyalty = v) }
            }, Modifier.width(PT_WIDTH).partField("loyalty"), placeholder = "e.g. 5")
            Spacer(Modifier.width(12.dp))
            FieldNote("In the shield at the rules' end")
        }
    } else if (layout in PT_LAYOUTS || layout in CardLayouts.TWO_SPELLS) {
        SettingRow("P/T") {
            PanelField(card.pt, { v ->
                editor.edit("pt") { it.copy(pt = v) }
            }, Modifier.width(PT_WIDTH).partField("pt"), placeholder = "e.g. 2/2")
            Spacer(Modifier.width(12.dp))
            FieldNote("Power and toughness; blank for no box")
        }
    }
    if (layout in CardLayouts.TWO_SPELLS || layout in CardLayouts.SIDEWAYS) {
        HorizontalDivider(Modifier.padding(vertical = 4.dp))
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

/** A short note beside a small field, in the hint style. */
@Composable
private fun RowScope.FieldNote(text: String) {
    Box(Modifier.weight(1f).height(ControlHeight), contentAlignment = Alignment.CenterStart) {
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

/**
 * The set code (which picks the set symbol), the rarity (its colour), and the collector line's letter, number, language,
 * artist and note. The older frames' small print has only the artist, the legal line and the number, so a card drawn on
 * one shows just those.
 */
@Composable
internal fun InfoSection(session: EditorSession, card: MtgCard) {
    fun info(property: String, change: (CardInfo) -> CardInfo) = session.editor.edit(property) { it.copy(info = change(it.info)) }
    val info = card.info
    val older = card.design.frame in Design.OLDER_FRAMES && CardLayouts.of(card) == CardLayouts.NORMAL &&
        !session.editor.faces.doubleFaced
    SettingRow("Set") {
        PanelField(info.set, { v ->
            info("set") { it.copy(set = v.trim().uppercase()) }
        }, Modifier.width(SET_WIDTH).partField("set"), placeholder = "e.g. DSK")
        Spacer(Modifier.width(12.dp))
        Picker(
            options = Rarity.entries.map { PickOption(it, it.displayName) },
            selected = info.rarity,
            onSelect = { v -> info("rarity") { it.copy(rarity = v) } },
            modifier = Modifier.weight(1f).selectsPart("set"),
        )
    }
    if (!older) RarityMarkRow(info) { change -> info("rarity-text", change) }
    SettingRow("Number") {
        PanelField(info.number, { v ->
            info("number") { it.copy(number = v) }
        }, Modifier.weight(1f).partField("info"), placeholder = if (older) "e.g. 43/350" else "e.g. 0123")
        if (!older) {
            Spacer(Modifier.width(12.dp))
            Box(Modifier.height(ControlHeight), contentAlignment = Alignment.Center) {
                Text("Language", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            PanelField(info.language, { v ->
                info("language") { it.copy(language = v.trim().uppercase().take(LANGUAGE_MAX)) }
            }, Modifier.width(LANGUAGE_WIDTH).selectsPart("info"), placeholder = "EN")
        }
    }
    SettingRow("Artist") {
        PanelField(info.artist, { v ->
            info("artist") { it.copy(artist = v) }
        }, Modifier.weight(1f).selectsPart("info"))
    }
    if (older) {
        val prints = when (card.design.frame) {
            Design.FRAME_1993 ->
                "The 1993 frame prints the artist, and a legal line and number only when given; the first core sets printed no " +
                    "set symbol."
            Design.FRAME_1997 -> "The 1997 frame prints the artist, the legal line and the number."
            else -> "The 2003 frame prints the artist, the legal line and the number."
        }
        SettingHint("The set code picks the set symbol and the rarity its colour. $prints")
        return
    }
    SettingRow("Note") {
        PanelField(card.misc.note, { v ->
            session.misc("note") { it.copy(note = v) }
        }, Modifier.weight(1f).selectsPart("info"), placeholder = "e.g. Promo Pack")
    }
    SettingHint(
        "The set code picks the set symbol and the rarity its colour. Letter replaces or hides the rarity's letter (promos " +
            "print P), and the note goes over the artist's brush.",
    )
}

/**
 * What the collector line prints over the brush: empty for the rarity's letter, words of the card's own, or (with the
 * eye) nothing at all.
 */
@Composable
private fun RarityMarkRow(info: CardInfo, change: ((CardInfo) -> CardInfo) -> Unit) {
    val text = info.rarityText
    val hidden = text == ""
    SettingRow("Letter") {
        PanelField(
            text.orEmpty(),
            { v -> change { it.copy(rarityText = v.ifEmpty { null }) } },
            Modifier.weight(1f).selectsPart("info"),
            placeholder = if (hidden) "None" else "${info.rarity.letter}, the rarity's letter",
            trailing = {
                SmallIconButton(
                    if (hidden) "Print the rarity's letter" else "Leave the letter out",
                    if (hidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    size = RARITY_EYE,
                ) { change { it.copy(rarityText = if (hidden) null else "") } }
            },
        )
    }
}

private val RARITY_EYE = 24.dp
private val SET_WIDTH = 96.dp
private val LANGUAGE_WIDTH = 56.dp
private const val LANGUAGE_MAX = 3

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

/** The kit's Send to sheet button and export menu, saying which layers the card is sent as. */
@Composable
private fun SendButton(session: EditorSession, card: MtgCard, modifier: Modifier = Modifier) {
    SendToSheetButton(session.actions, "${CardLayers.tags(card).joinToString(" and ")} layers, full size", modifier)
}
