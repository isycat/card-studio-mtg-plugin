package com.isycat.cardstudio.mtg.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.isycat.cardstudio.kit.ui.FieldNote
import com.isycat.cardstudio.kit.ui.PanelField
import com.isycat.cardstudio.kit.ui.PickOption
import com.isycat.cardstudio.kit.ui.Picker
import com.isycat.cardstudio.kit.ui.SettingHint
import com.isycat.cardstudio.kit.ui.SettingRow
import com.isycat.cardstudio.kit.ui.SmallIconButton
import com.isycat.cardstudio.kit.ui.partField
import com.isycat.cardstudio.kit.ui.selectsPart
import com.isycat.cardstudio.mtg.model.CardInfo
import com.isycat.cardstudio.mtg.model.CardLayouts
import com.isycat.cardstudio.mtg.model.Design
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.Rarity
import com.isycat.cardstudio.mtg.plugin.EditorSession
import com.isycat.compose.ditto.DittoIcons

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
            FieldNote("Language")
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
                    if (hidden) DittoIcons.VisibilityOff else DittoIcons.Visibility,
                ) { change { it.copy(rarityText = if (hidden) null else "") } }
            },
        )
    }
}

private val SET_WIDTH = 96.dp
private val LANGUAGE_WIDTH = 56.dp
private const val LANGUAGE_MAX = 3
