package com.isycat.cardstudio.mtg.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.isycat.cardstudio.kit.ui.ControlHeight
import com.isycat.cardstudio.kit.ui.Hint
import com.isycat.cardstudio.kit.ui.Hover
import com.isycat.cardstudio.kit.ui.LocalLabelWidth
import com.isycat.cardstudio.kit.ui.PanelSection
import com.isycat.cardstudio.kit.ui.PickOption
import com.isycat.cardstudio.kit.ui.Picker
import com.isycat.cardstudio.kit.ui.ReloadAllPicturesButton
import com.isycat.cardstudio.kit.ui.Segmented
import com.isycat.cardstudio.kit.ui.SettingHint
import com.isycat.cardstudio.kit.ui.SettingRow
import com.isycat.cardstudio.kit.ui.SmallTextButton
import com.isycat.cardstudio.kit.ui.partField
import com.isycat.cardstudio.kit.ui.selectsPart
import com.isycat.cardstudio.mtg.model.CardLayouts
import com.isycat.cardstudio.mtg.model.Design
import com.isycat.cardstudio.mtg.model.FaceIcons
import com.isycat.cardstudio.mtg.model.FrameColors
import com.isycat.cardstudio.mtg.model.ManaSymbol
import com.isycat.cardstudio.mtg.model.ManaSymbols
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.TypeLine
import com.isycat.cardstudio.mtg.plugin.EditorSession
import com.isycat.compose.components.MiddleClickScroll
import com.isycat.compose.components.ScrollHintColumn

/** The left panel: the card's frame and its colours, then its artwork. Scrolls when the window is short. */
@Composable
fun DesignPanel(session: EditorSession, card: MtgCard, icons: FieldIcons, modifier: Modifier = Modifier) {
    val background = MaterialTheme.colorScheme.surface
    ScrollHintColumn(modifier.background(background), fadeColor = background, middleClick = MiddleClickScroll.Drag) {
        PanelSection(Sections.DESIGN, "Design", session.sections) { DesignSection(session, card, icons) }
        HorizontalDivider()
        PanelSection(Sections.ART, "Artwork", session.sections, actions = {
            if (card.art.isNotEmpty()) ReloadAllPicturesButton(session.actions)
        }) { ArtSection(session, card) }
        Spacer(Modifier.height(24.dp))
    }
}

/**
 * The frame, its colours and its extras. Each starts as the card's own, worked out the way real cards are (the colours
 * from the mana cost, the crown from the type line), and each can be set to anything instead.
 */
@Composable
private fun DesignSection(session: EditorSession, card: MtgCard, icons: FieldIcons) {
    val design = card.design
    fun set(property: String, change: (Design) -> Design) = session.editor.edit("design:$property") { it.copy(design = change(it.design)) }
    SettingRow("Frame") {
        Picker(
            options = FRAMES,
            selected = design.frame,
            onSelect = { v -> set("frame") { it.copy(frame = v) } },
            modifier = Modifier.weight(1f).partField("frame"),
        )
    }
    SettingRow("Layout") {
        Picker(
            options = layoutOptions(card),
            selected = design.layout,
            onSelect = { v -> set("layout") { it.copy(layout = v) } },
            modifier = Modifier.weight(1f).selectsPart("frame"),
        )
    }
    FacesRows(session)
    val modernOnly = CardLayouts.of(card) != CardLayouts.NORMAL || session.editor.faces.doubleFaced
    if (design.frame in Design.OLDER_FRAMES && modernOnly) {
        val name = FRAMES.first { it.value == design.frame }.label
        SettingHint("The $name frame is for normal cards with one face, so this card keeps its modern frame.")
    }
    ColorsRow(card, icons) { v -> set("colors") { it.copy(colors = v) } }
    val colors = FrameColors.colorsOf(card)
    if (colors.length == 2 || design.hybrid != null) {
        SettingRow("Two colours") {
            Segmented(
                options = listOf(null to "Auto", false to "Gold", true to "Split"),
                selected = design.hybrid,
                onSelect = { v -> set("hybrid") { it.copy(hybrid = v) } },
                modifier = Modifier.weight(1f).selectsPart("frame"),
            )
        }
    }
    if (design.frame !in Design.OLDER_FRAMES && !modernOnly) {
        SettingRow("Text box") {
            Segmented(
                options = listOf(Design.DEFAULT_STYLE to "Light", Design.STYLE_INVERTED to "Dark"),
                selected = if (design.style == Design.STYLE_INVERTED) Design.STYLE_INVERTED else Design.DEFAULT_STYLE,
                onSelect = { v -> set("style") { it.copy(style = v) } },
                modifier = Modifier.weight(1f).selectsPart("frame"),
            )
        }
        if (design.style == Design.STYLE_INVERTED) {
            SettingHint("The dark text box some promos print, with the name, type line and rules in white.")
        }
    }
    // The 1997 and 1993 frames have none of the three: their legends, enchantments and snow cards print the plain frame.
    if ((design.frame == Design.FRAME_1997 || design.frame == Design.FRAME_1993) && !modernOnly) {
        val name = FRAMES.first { it.value == design.frame }.label
        SettingHint("The $name frame has no crown, Nyx stars or snow look: legends, enchantments and snow cards print the plain frame.")
        return
    }
    SettingRow("Crown") { AutoOnOff(design.legendary) { v -> set("legendary") { it.copy(legendary = v) } } }
    SettingRow("Nyx stars") { AutoOnOff(design.enchantment) { v -> set("enchantment") { it.copy(enchantment = v) } } }
    SettingRow("Snow") { AutoOnOff(design.snow) { v -> set("snow") { it.copy(snow = v) } } }
    SettingHint(
        if (design.frame == Design.FRAME_2003) {
            "Auto follows the type line: Enchantment Creature or Artifact for the stars, Snow. Legends on the 2003 frame " +
                "have no crown unless it's on."
        } else {
            "Auto follows the type line: Legendary for the crown, Enchantment Creature or Artifact for the stars, Snow."
        },
    )
}

/**
 * One face or two, and for a double-faced card, the icons in its corners. Each face has its own frame, colours and
 * words; the switch under the card picks the one the panels edit.
 */
@Composable
private fun FacesRows(session: EditorSession) {
    val faces = session.editor.faces
    SettingRow("Faces") {
        Segmented(
            options = listOf(false to "One", true to "Two"),
            selected = faces.doubleFaced,
            onSelect = { two -> if (two) faces.addBack() else faces.removeBack() },
            modifier = Modifier.weight(1f).selectsPart("frame"),
        )
    }
    val whole = session.editor.card ?: return
    if (whole.back == null) return
    fun icons(v: String?) = session.editor.edit("design:faceIcons", whole = true) { it.copy(design = it.design.copy(faceIcons = v)) }
    val modal = FaceIcons.isModal(whole)
    SettingRow("Kind") {
        Segmented(
            options = listOf(false to "Transforms", true to "Modal"),
            selected = modal,
            onSelect = { m -> icons(if (m) FaceIcons.MODAL else null) },
            modifier = Modifier.weight(1f).selectsPart("frame"),
        )
    }
    if (modal) {
        SettingHint("Either face can be cast. Each shows the other in a tab at its foot. Switch between the faces under the card.")
        return
    }
    SettingRow("Face icons") {
        Picker(
            options = FACE_ICONS,
            selected = FaceIcons.of(whole),
            onSelect = { v -> icons(v) },
            modifier = Modifier.weight(1f).selectsPart("frame"),
        )
    }
    SettingHint("Switch between the faces under the card. Each has its own frame, colours and words.")
}

/** The icons a double-faced card can show in its corners, front and back. */
private val FACE_ICONS =
    listOf(
        PickOption(FaceIcons.TRIANGLES, "Triangles", detail = "Most double-faced cards"),
        PickOption(FaceIcons.SUN_MOON, "Sun and moon", detail = "Day and night, as werewolves"),
        PickOption(FaceIcons.MOON_ELDRAZI, "Moon and Eldrazi", detail = "Turning into an Eldrazi"),
        PickOption(FaceIcons.COMPASS_LAND, "Compass and land", detail = "Turning into a land"),
        PickOption(FaceIcons.SPARK, "Spark and planeswalker", detail = "Turning into a planeswalker"),
        PickOption(FaceIcons.FAN, "Fan", detail = "A closed fan and an open one"),
    )

/** The layouts there are, after the card's own (from its type line). */
private fun layoutOptions(card: MtgCard): List<PickOption<String?>> {
    val own = LAYOUTS.first { it.value == CardLayouts.ownOf(card) }
    val detail = when (own.value) {
        CardLayouts.ADVENTURE -> "The card has an adventure"
        CardLayouts.OMEN -> "The card has an omen"
        CardLayouts.STATION -> "The card has a station threshold"
        CardLayouts.CLASS -> "The card has levels"
        CardLayouts.SPREE -> "The rules start with Spree"
        CardLayouts.ROOM -> "A door's type line says Room"
        CardLayouts.SPLIT -> "The card has a second spell"
        CardLayouts.BATTLE -> "The type line says Battle"
        else -> "Follows the type line"
    }
    return listOf(PickOption<String?>(null, "Auto: ${own.label}", detail = detail)) + LAYOUTS
}

private val LAYOUTS =
    listOf(
        PickOption<String?>(CardLayouts.NORMAL, "Normal", detail = "A rules box, and power/toughness"),
        PickOption<String?>(CardLayouts.SPREE, "Spree", detail = "A plus by the mana cost, for the modes' extra costs"),
        PickOption<String?>(CardLayouts.PLANESWALKER, "Planeswalker", detail = "Loyalty abilities in bands"),
        PickOption<String?>(CardLayouts.SAGA, "Saga", detail = "Chapters beside a tall picture"),
        PickOption<String?>(CardLayouts.SAGA_CREATURE, "Saga creature", detail = "Chapters, then power/toughness"),
        PickOption<String?>(CardLayouts.ADVENTURE, "Adventure", detail = "A second spell on a left page"),
        PickOption<String?>(CardLayouts.OMEN, "Omen", detail = "A second spell in a box on the left"),
        PickOption<String?>(CardLayouts.PREPARE, "Prepare", detail = "A second spell in a box on the right"),
        PickOption<String?>(CardLayouts.STATION, "Station", detail = "Abilities in bands by charge, over the picture"),
        PickOption<String?>(CardLayouts.CASE, "Case", detail = "The picture on the left, the rules on the right"),
        PickOption<String?>(CardLayouts.CLASS, "Class", detail = "Levels down the right, each under a bar"),
        PickOption<String?>(CardLayouts.ROOM, "Room", detail = "Two doors on a card printed on its side"),
        PickOption<String?>(CardLayouts.SPLIT, "Split", detail = "Two spells on a card printed on its side"),
        PickOption<String?>(CardLayouts.BATTLE, "Battle", detail = "Printed on its side, its defence in a shield"),
    )

/** The frames there are, by their slugs. */
private val FRAMES = listOf(
    PickOption(Design.DEFAULT_FRAME, "Modern", detail = "2015 to today"),
    PickOption(Design.FRAME_2003, "2003", detail = "Eighth Edition to 2014"),
    PickOption(Design.FRAME_1997, "1997", detail = "Mirage to Seventh Edition"),
    PickOption(Design.FRAME_1993, "1993", detail = "Alpha, Beta and Unlimited"),
)

/** Auto (the card's own), on or off. */
@Composable
private fun AutoOnOff(value: Boolean?, onChange: (Boolean?) -> Unit) {
    Segmented(
        options = listOf(null to "Auto", true to "On", false to "Off"),
        selected = value,
        onSelect = onChange,
        modifier = Modifier.selectsPart("frame"),
    )
}

/**
 * The frame's colours: the card's own (from its mana cost, or a land's from the mana it makes) until any of the five is
 * clicked, then the ones picked, with a way back to the card's own. None picked is colourless; three or more is gold.
 */
@Composable
internal fun ColorsRow(card: MtgCard, icons: FieldIcons, onChange: (String?) -> Unit) {
    val auto = card.design.colors == null
    val shown = FrameColors.colorsOf(card)
    SettingRow("Colours") {
        Row(
            Modifier.weight(1f).height(ControlHeight),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ManaSymbols.COLORS.forEach { (letter, name) ->
                val symbol = ManaSymbols.of(name) ?: return@forEach
                ColorToggle(symbol, letter in shown, icons) {
                    val next = if (letter in shown) shown.replace("$letter", "") else shown + letter
                    onChange(FrameColors.normalise(next))
                }
            }
        }
    }
    val described = if (shown.isEmpty()) "colourless" else shown.map { ManaSymbols.nameOf(it) }.joinToString(" and ")
    if (auto) {
        SettingHint("${autoSource(card)}: $described")
    } else {
        Row(Modifier.padding(start = LocalLabelWidth.current), verticalAlignment = Alignment.CenterVertically) {
            Hint("Picked: $described", Modifier.weight(1f))
            SmallTextButton("Card's own", Icons.Outlined.RestartAlt) { onChange(null) }
        }
    }
}

/** Where the card's own colours come from, for the hint under them. */
private fun autoSource(card: MtgCard): String = when {
    TypeLine.isLand(card.type) -> "From the mana it makes"
    card.misc.colorIndicator.isNullOrEmpty() -> "From the mana cost"
    card.cost.isBlank() -> "From the colour indicator"
    else -> "From the mana cost and colour indicator"
}

/** A colour's mana symbol, bright while the frame has the colour and faded while it doesn't; clicking it switches. */
@Composable
private fun ColorToggle(symbol: ManaSymbol, on: Boolean, icons: FieldIcons, onClick: () -> Unit) {
    Hover(symbol.displayName) {
        Box(
            Modifier
                .size(30.dp)
                .clip(CircleShape)
                .border(2.dp, if (on) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape)
                .clickable(role = Role.Checkbox, onClick = onClick)
                .pointerHoverIcon(PointerIcon.Hand),
            contentAlignment = Alignment.Center,
        ) {
            SymbolIcon(symbol, icons, size = 22.dp, modifier = Modifier.alpha(if (on) 1f else OFF_ALPHA))
        }
    }
}

private const val OFF_ALPHA = 0.3f
