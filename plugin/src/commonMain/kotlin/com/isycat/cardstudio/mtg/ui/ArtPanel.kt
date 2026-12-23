package com.isycat.cardstudio.mtg.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.isycat.cardstudio.kit.ui.ChangedDot
import com.isycat.cardstudio.kit.ui.ControlHeight
import com.isycat.cardstudio.kit.ui.PickOption
import com.isycat.cardstudio.kit.ui.Picker
import com.isycat.cardstudio.kit.ui.PictureLayersSection
import com.isycat.cardstudio.kit.ui.PictureSettings
import com.isycat.cardstudio.kit.ui.PictureThumbnail
import com.isycat.cardstudio.kit.ui.Segmented
import com.isycat.cardstudio.kit.ui.SettingHint
import com.isycat.cardstudio.kit.ui.SettingRow
import com.isycat.cardstudio.kit.ui.SwitchRow
import com.isycat.cardstudio.kit.ui.SwitchSetting
import com.isycat.cardstudio.kit.ui.TagToggle
import com.isycat.cardstudio.kit.ui.partArea
import com.isycat.cardstudio.kit.ui.pictureFileName
import com.isycat.cardstudio.kit.ui.setPicture
import com.isycat.cardstudio.mtg.editor.ArtLayers
import com.isycat.cardstudio.mtg.model.ArtLayer
import com.isycat.cardstudio.mtg.model.ArtPlacement
import com.isycat.cardstudio.mtg.model.CardElement
import com.isycat.cardstudio.mtg.model.CardLayouts
import com.isycat.cardstudio.mtg.model.LayerTags
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.plugin.EditorSession

/** The face's pictures: the kit's picture list, with MTG's placement, split-card halves, print layers and greyscale. */
@Composable
internal fun ArtSection(session: EditorSession, card: MtgCard) {
    val split = CardLayouts.of(card) == CardLayouts.SPLIT
    PictureLayersSection(
        document = session.editor,
        actions = session.actions,
        store = session.art,
        reading = session.scenes.dispatcher,
        stack = ArtLayers,
        card = card,
        detail = { _, layer ->
            val half = if (split) halfName(layer.rightHalf) else null
            listOfNotNull(half, printedOn(layer.layers), layer.placement.displayName).joinToString(" · ")
        },
        rowModifier = { Modifier.partArea("art:$it") },
    ) { index, layer -> ArtSettings(session, card, index, layer) }
}

/** "White only" for a picture on just White, "White and Color" for one on both; null for one on the artwork's layers. */
private fun printedOn(layers: List<String>?): String? = when {
    layers == null -> null
    layers.isEmpty() -> "No print layer"
    layers.size == 1 -> "${layers.single()} only"
    else -> layers.joinToString(" and ")
}

/** The picked picture's settings, with a split card's halves, its placement, its print layers, and greyscale. */
@Composable
private fun ArtSettings(session: EditorSession, card: MtgCard, index: Int, layer: ArtLayer) {
    fun set(property: String, change: (ArtLayer) -> ArtLayer) = session.editor.setPicture(ArtLayers, index, property, change)
    PictureSettings(
        session.editor,
        ArtLayers,
        index,
        layer,
        layout = {
            if (CardLayouts.of(card) == CardLayouts.SPLIT) SplitRows(layer, ::set)
            SettingRow("Placement") {
                Picker(
                    options = ArtPlacement.entries.map { PickOption(it, it.displayName, detail = it.detail) },
                    selected = layer.placement,
                    onSelect = { p -> set("placement") { it.copy(placement = p) } },
                    modifier = Modifier.weight(1f),
                )
            }
        },
        printing = { PrintsOnRow(card, layer) { v -> set("layers") { it.copy(layers = v) } } },
        colourExtraChanged = layer.grayscale,
        resetColourExtra = { it.copy(grayscale = false) },
    ) {
        SwitchSetting("Greyscale", layer.grayscale, hint = "Draws the picture in greys") { v ->
            set("grayscale") { it.copy(grayscale = v) }
        }
    }
}

/** Which half of a split card the picture is for, and whether it holds both halves' pictures. */
@Composable
private fun SplitRows(layer: ArtLayer, set: (String, (ArtLayer) -> ArtLayer) -> Unit) {
    SettingRow("Half") {
        Segmented(
            options = listOf(false to halfName(false), true to halfName(true)),
            selected = layer.rightHalf,
            onSelect = { right -> set("half") { it.copy(rightHalf = right) } },
            modifier = Modifier.weight(1f),
        )
    }
    SettingRow("Holds") {
        Segmented(
            options = listOf(false to "This half", true to "Both halves"),
            selected = layer.bothHalves,
            onSelect = { both -> set("bothHalves") { it.copy(bothHalves = both) } },
            modifier = Modifier.weight(1f),
        )
    }
    if (layer.bothHalves) {
        SettingHint("Both halves' pictures side by side, as an imported split card's: this shows the one for its half.")
    }
}

/**
 * The print layers the picture goes on: the artwork's (Print layers, under Misc) until changed here, so a picture can be
 * white ink only, or on both. Stores null while it matches the artwork's, so the picture follows that setting.
 */
@Composable
private fun PrintsOnRow(card: MtgCard, layer: ArtLayer, onChange: (List<String>?) -> Unit) {
    val artwork = card.tagsOf(CardElement.ART)
    val tags = layer.layers ?: artwork
    SettingRow("Prints on") {
        Row(Modifier.weight(1f).height(ControlHeight), verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LAYER_TAGS.forEach { tag ->
                    TagToggle(tag, tag in tags) {
                        val next = LAYER_TAGS.filter { (it == tag) != (it in tags) }
                        onChange(next.takeIf { it != artwork })
                    }
                }
            }
            if (layer.layers != null) {
                Spacer(Modifier.width(8.dp))
                ChangedDot()
            }
        }
    }
    if (tags == listOf(LayerTags.WHITE)) SettingHint("White ink sits under the colour, so it shows on the White layer, not on the card.")
}

/** A picture's name, for lists: its file's name (`C:\art\sheoldred.png` as `sheoldred.png`). */
internal fun pictureName(source: String): String = pictureFileName(source)

/** A small square of [source], cropped to fill it, or a picture icon while it loads (or if it can't be read). */
@Composable
internal fun Thumbnail(session: EditorSession, source: String, size: Dp) =
    PictureThumbnail(session.art, source, size, session.scenes.dispatcher)

internal const val PERCENT = 100.0

/** What the editor calls a split card's half: the left (the card's own spell) or the right. */
private fun halfName(right: Boolean) = if (right) "Right half" else "Left half"
