package com.isycat.cardstudio.mtg.ui

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.outlined.EmojiSymbols
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.isycat.cardstudio.kit.text.MarkupPart
import com.isycat.cardstudio.kit.ui.MarkupTextField
import com.isycat.cardstudio.kit.ui.MenuGroup
import com.isycat.cardstudio.kit.ui.MenuIcon
import com.isycat.cardstudio.kit.ui.MenuLetter
import com.isycat.cardstudio.kit.ui.Suggestion
import com.isycat.cardstudio.kit.ui.SymbolMenu
import com.isycat.cardstudio.kit.ui.SymbolPicker
import com.isycat.cardstudio.mtg.model.ManaSymbol
import com.isycat.cardstudio.mtg.model.ManaSymbols
import com.isycat.cardstudio.mtg.model.Markup
import com.isycat.cardstudio.mtg.model.SymbolGroup

/**
 * A text field for card text with icon markup, edited in place ([MarkupTextField]): `[white]`, `{T}` and `[2/blue]`
 * show as their symbols unless the caret is inside them. With [symbols], a button in the field offers every symbol to
 * insert at the caret, or with [manaOnly] just the mana symbols. With [pickerInline], the symbols are laid out under the
 * field instead of behind the button.
 *
 * [parse] and [printed] are [com.isycat.cardstudio.kit.ui.IconLayout]'s: the mana cost reads symbols written without
 * brackets (`2wu`). [suggest] offers words for the one at the caret, listed under the field while it has focus.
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
    printed: (String, Int) -> Char = { text, i -> text[i] },
    suggest: ((text: String, caret: Int) -> List<Suggestion>)? = null,
    onSubmit: () -> Unit = {},
    onFocusLost: () -> Unit = {},
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val picker =
        if (!symbols) {
            null
        } else if (manaOnly) {
            SymbolPicker("Add mana", Icons.Default.ArrowDropDown) { onPick -> SymbolMenu(icons, true, onPick) }
        } else {
            SymbolPicker("Insert a symbol", Icons.Outlined.EmojiSymbols) { onPick -> SymbolMenu(icons, false, onPick) }
        }
    MarkupTextField(
        value,
        onValueChange,
        icons,
        parse,
        modifier,
        singleLine = singleLine,
        placeholder = placeholder,
        picker = picker,
        pickerInline = pickerInline,
        printed = printed,
        suggest = suggest,
        onSubmit = onSubmit,
        onFocusLost = onFocusLost,
        trailing = trailing,
    )
}

/**
 * Every symbol card text can show, to pick one, group by group (mana, generic, hybrid, Phyrexian, then tap, untap and
 * the others), and the characters card text uses that keyboards lack (—, •, −). Each says its token when pointed at, so
 * it's learnt by using it. With [manaOnly], just the mana. Generic mana above 10 is typed (`[12]`).
 */
@Composable
internal fun SymbolMenu(icons: FieldIcons, manaOnly: Boolean = false, onPick: (String) -> Unit) = SymbolMenu(MENU_WIDTH) {
    SymbolGroup.entries.filter { !manaOnly || it != SymbolGroup.ACTIONS }.forEach { group ->
        MenuGroup(group.displayName) {
            ManaSymbols.ALL.filter { it.group == group && it.inMenu() }.forEach { symbol ->
                val icon = icons.symbol(symbol) ?: return@forEach
                MenuIcon("${symbol.displayName}  ${symbol.token}", icon) { onPick(symbol.token) }
            }
        }
    }
    if (manaOnly) return@SymbolMenu
    MenuGroup("Characters") {
        LETTERS.forEach { (letter, name) -> MenuLetter(letter, name) { onPick(letter) } }
    }
}

// Generic mana from 0 to 10, and X, Y, Z, ½ and ∞: higher numbers are rare enough to type.
private fun ManaSymbol.inMenu(): Boolean = group != SymbolGroup.GENERIC || (name.toIntOrNull() ?: 0) <= MENU_GENERIC_MAX

private const val MENU_GENERIC_MAX = 10

// The characters card text needs that keyboards don't have, with what they're for.
private val LETTERS =
    listOf(
        "—" to "Em dash, as in Creature — Elf and Choose one —",
        "•" to "Bullet, before each mode",
        "−" to "Minus sign, as in a −3 loyalty ability",
        "Æ" to "Æ, as in Æther",
    )

private val MENU_WIDTH = 320.dp
