package com.isycat.cardstudio.mtg.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.isycat.cardstudio.kit.ui.ChangedDot
import com.isycat.cardstudio.kit.ui.ControlHeight
import com.isycat.cardstudio.kit.ui.PickOption
import com.isycat.cardstudio.kit.ui.Picker
import com.isycat.cardstudio.kit.ui.PicturePanels
import com.isycat.cardstudio.kit.ui.Segmented
import com.isycat.cardstudio.kit.ui.SettingHint
import com.isycat.cardstudio.kit.ui.SettingRow
import com.isycat.cardstudio.kit.ui.SwitchSetting
import com.isycat.cardstudio.kit.ui.TagToggle
import com.isycat.cardstudio.mtg.editor.ArtLayers
import com.isycat.cardstudio.mtg.model.ArtLayer
import com.isycat.cardstudio.mtg.model.ArtPlacement
import com.isycat.cardstudio.mtg.model.CardElement
import com.isycat.cardstudio.mtg.model.CardLayouts
import com.isycat.cardstudio.mtg.model.LayerTags
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.plugin.EditorSession

/** The card's pictures: the kit's panels, with Magic's placement, split-card halves, print layers and greyscale. */
internal class ArtPanels(private val session: EditorSession) :
    PicturePanels<MtgCard, ArtLayer>(session.editor, session.actions, session.art, session.scenes.dispatcher, ArtLayers) {
    override fun detail(card: MtgCard, index: Int, layer: ArtLayer): String =
        listOfNotNull(
            if (split(card)) halfName(layer.rightHalf) else null,
            printedOn(layer.layers),
            layer.placement.displayName,
        ).joinToString(" · ")

    private fun split(card: MtgCard) = CardLayouts.of(card) == CardLayouts.SPLIT

    @Composable
    override fun LayoutRows(card: MtgCard, index: Int, layer: ArtLayer) {
        if (split(card)) SplitRows(layer) { property, change -> set(index, property, change) }
        SettingRow("Placement") {
            Picker(
                options = ArtPlacement.entries.map { PickOption(it, it.displayName, detail = it.detail) },
                selected = layer.placement,
                onSelect = { p -> set(index, "placement") { it.copy(placement = p) } },
                modifier = Modifier.weight(1f),
            )
        }
    }

    @Composable
    override fun PrintRows(card: MtgCard, index: Int, layer: ArtLayer) =
        PrintsOnRow(card, layer) { v -> set(index, "layers") { it.copy(layers = v) } }

    @Composable
    override fun ColourRows(index: Int, layer: ArtLayer) =
        SwitchSetting("Greyscale", layer.grayscale, hint = "Draws the picture in greys") { v ->
            set(index, "grayscale") { it.copy(grayscale = v) }
        }

    override fun colourRowsChanged(layer: ArtLayer): Boolean = layer.grayscale

    override fun resetColourRows(layer: ArtLayer): ArtLayer = layer.copy(grayscale = false)
}

/** "White only" for a picture on just White, "White and Color" for one on both; null for one on the artwork's layers. */
private fun printedOn(layers: List<String>?): String? = when {
    layers == null -> null
    layers.isEmpty() -> "No print layer"
    layers.size == 1 -> "${layers.single()} only"
    else -> layers.joinToString(" and ")
}

/**
 * The print layers the picture goes on: the artwork's (Print layers, under Misc) until changed here, so a picture can be
 * white ink only, or on both. Stores null while it matches the artwork's, so the picture follows that setting.
 */
@Composable
private fun PrintsOnRow(card: MtgCard, layer: ArtLayer, onChange: (List<String>?) -> Unit) {
    val artwork = card.tagsOf(CardElement.ART)
    val tags = layer.layers ?: artwork
    SettingRow("Print on") {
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

/** What the editor calls a split card's half: the left (the card's own spell) or the right. */
private fun halfName(right: Boolean) = if (right) "Right half" else "Left half"
