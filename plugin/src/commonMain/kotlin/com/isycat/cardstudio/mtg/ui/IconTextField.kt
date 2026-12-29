package com.isycat.cardstudio.mtg.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.isycat.cardstudio.kit.text.MarkupPart
import com.isycat.cardstudio.kit.ui.SymbolPicker
import com.isycat.cardstudio.kit.ui.SymbolTextField
import com.isycat.cardstudio.kit.ui.letterPick
import com.isycat.cardstudio.kit.ui.symbolPick
import com.isycat.cardstudio.mtg.model.ManaSymbol
import com.isycat.cardstudio.mtg.model.ManaSymbols
import com.isycat.cardstudio.mtg.model.Markup
import com.isycat.cardstudio.mtg.model.SymbolGroup
import com.isycat.compose.ditto.CaretOffer
import com.isycat.compose.ditto.DittoIcons
import com.isycat.compose.ditto.PickGroup

/**
 * A text field for card text with icon markup, edited in place ([SymbolTextField]): `[white]`, `{T}` and `[2/blue]`
 * show as their symbols unless the caret is inside them. With [symbols], a button in the field offers every symbol to
 * insert at the caret, or with [manaOnly] just the mana symbols. With [pickerInline], the symbols are laid out under the
 * field instead of behind the button.
 *
 * [parse] finds the symbols: the mana cost reads ones written without brackets (`2wu`). [suggest] offers words for the one at the caret, listed under the field while it has focus.
 */
@Composable
fun IconTextField(
    value: String,
    onValueChange: (String) -> Unit,
    icons: FieldIcons,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    placeholder: String? = null,
    symbols: Boolean = true,
    manaOnly: Boolean = false,
    pickerInline: Boolean = false,
    parse: (String) -> List<MarkupPart> = Markup::parse,
    suggest: ((text: String, caret: Int) -> List<CaretOffer>)? = null,
    onSubmit: (() -> Unit)? = null,
    onFocusLost: () -> Unit = {},
) {
    val picker = remember(icons, symbols, manaOnly) {
        when {
            !symbols -> null
            manaOnly -> SymbolPicker("Add mana", icon = DittoIcons.KeyboardArrowDown) { symbolGroups(icons, manaOnly = true) }
            else -> SymbolPicker("Insert a symbol") { symbolGroups(icons, manaOnly = false) }
        }
    }
    SymbolTextField(
        value,
        onValueChange,
        icons,
        parse,
        modifier,
        singleLine = singleLine,
        placeholder = placeholder,
        picker = picker,
        pickerInline = pickerInline,
        suggest = suggest,
        onSubmit = onSubmit,
        onFocusLost = onFocusLost,
    )
}

/**
 * Every symbol card text can show, to pick one, group by group (mana, generic, hybrid, Phyrexian, then tap, untap and
 * the others), and the characters card text uses that keyboards lack (—, •, −). Each says its token when pointed at, so
 * it's learnt by using it. With [manaOnly], just the mana. Generic mana above 10 is typed (`[12]`).
 */
private fun symbolGroups(icons: FieldIcons, manaOnly: Boolean): List<PickGroup<String>> {
    val symbols = SymbolGroup.entries.filter { !manaOnly || it != SymbolGroup.ACTIONS }.map { group ->
        PickGroup(
            group.displayName,
            ManaSymbols.ALL.filter { it.group == group && it.inMenu() }.mapNotNull { symbol ->
                icons.symbol(symbol)?.let { symbolPick(symbol.token, symbol.displayName, it) }
            },
        )
    }
    return if (manaOnly) symbols else symbols + PickGroup("Characters", LETTERS)
}

// Generic mana from 0 to 10, and X, Y, Z, ½ and ∞: higher numbers are rare enough to type.
private fun ManaSymbol.inMenu(): Boolean = group != SymbolGroup.GENERIC || (name.toIntOrNull() ?: 0) <= MENU_GENERIC_MAX

private const val MENU_GENERIC_MAX = 10

// The characters card text needs that keyboards don't have, with what they're for.
private val LETTERS =
    listOf(
        letterPick("—", "Em dash", "As in Creature — Elf and Choose one —"),
        letterPick("•", "Bullet", "Before each mode"),
        letterPick("−", "Minus sign", "As in a −3 loyalty ability"),
        letterPick("Æ", "Æ", "As in Æther"),
    )
