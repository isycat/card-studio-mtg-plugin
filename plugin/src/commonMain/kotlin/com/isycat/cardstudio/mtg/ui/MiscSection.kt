package com.isycat.cardstudio.mtg.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.isycat.cardstudio.kit.ui.AddButton
import com.isycat.cardstudio.kit.ui.ColorField
import com.isycat.cardstudio.kit.ui.ControlIconSize
import com.isycat.cardstudio.kit.ui.GroupTitle
import com.isycat.cardstudio.kit.ui.Hint
import com.isycat.cardstudio.kit.ui.KitIcons
import com.isycat.cardstudio.kit.ui.PanelField
import com.isycat.cardstudio.kit.ui.PickOption
import com.isycat.cardstudio.kit.ui.Picker
import com.isycat.cardstudio.kit.ui.PictureThumbnail
import com.isycat.cardstudio.kit.ui.Segmented
import com.isycat.cardstudio.kit.ui.SettingHint
import com.isycat.cardstudio.kit.ui.SettingRow
import com.isycat.cardstudio.kit.ui.SliderField
import com.isycat.cardstudio.kit.ui.SwitchSetting
import com.isycat.cardstudio.kit.ui.backTo
import com.isycat.cardstudio.kit.ui.partField
import com.isycat.cardstudio.kit.ui.pictureFileName
import com.isycat.cardstudio.kit.ui.selectsPart
import com.isycat.cardstudio.mtg.model.BasicLands
import com.isycat.cardstudio.mtg.model.CardCodec
import com.isycat.cardstudio.mtg.model.Design
import com.isycat.cardstudio.mtg.model.Face
import com.isycat.cardstudio.mtg.model.FaceIcons
import com.isycat.cardstudio.mtg.model.Flipside
import com.isycat.cardstudio.mtg.model.FrameColors
import com.isycat.cardstudio.mtg.model.FramePieces
import com.isycat.cardstudio.mtg.model.Labels
import com.isycat.cardstudio.mtg.model.ManaSymbols
import com.isycat.cardstudio.mtg.model.Misc
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.TypeLine
import com.isycat.cardstudio.mtg.plugin.EditorSession
import com.isycat.cardstudio.mtg.render.CollectorLine
import com.isycat.cardstudio.mtg.render.InfoRows
import kotlin.math.roundToInt

/**
 * What real cards rarely change, folded away at the end of the panel: each piece of the frame's colour, the set symbol,
 * watermark and holo stamp, how the text is set and the small print's wording, text colours, and which print layer each
 * part goes on. Each is the card's own until it's set, and any of them can be set to anything, whatever real cards do.
 */
@Composable
internal fun MiscSection(session: EditorSession, card: MtgCard, icons: FieldIcons) {
    Hint("Real cards rarely change these. Each one is the card's own until you set it.")
    FrameGroup(session, card, icons)
    MarksGroup(session, card)
    TextGroup(session, card)
    FlipsideGroup(session, card, icons)
    TextStylesGroup(session, card)
    PrintLayersGroup(session, card)
    if (hasOverrides(card)) {
        AddButton("Reset all overrides", KitIcons.Restart) {
            session.editor.edit(name = "Reset all overrides") { c -> c.copy(misc = Misc(), layers = emptyMap()) }
        }
    }
}

/** Whether anything in Misc differs from the card's own: its own settings, or its print layers. */
private fun hasOverrides(card: MtgCard): Boolean = !card.misc.isDefault || card.layers.isNotEmpty()

/** Applies [change] to the card's misc as one edit, merging quick changes to [property]. */
internal fun EditorSession.misc(property: String, change: (Misc) -> Misc) =
    editor.edit("misc:$property") { it.copy(misc = change(it.misc)) }

private fun EditorSession.pieces(property: String, change: (FramePieces) -> FramePieces) = misc("pieces:$property") {
    it.copy(pieces = change(it.pieces))
}

private fun EditorSession.labels(property: String, change: (Labels) -> Labels) = misc("labels:$property") {
    it.copy(labels = change(it.labels))
}

/**
 * Each piece of the frame in any colour, over the one the card's colours give it (shown as the card's own), then
 * leaving the frame out, square corners and a colour behind everything.
 */
@Composable
private fun FrameGroup(session: EditorSession, card: MtgCard, icons: FieldIcons) {
    GroupTitle("Frame")
    val pieces = card.misc.pieces
    val own = FrameColors.lettersOf(card.copy(misc = card.misc.copy(pieces = FramePieces())))

    @Composable
    fun piece(label: String, value: String?, ownLetter: String?, property: String, set: (FramePieces, String?) -> FramePieces) {
        SettingRow(label) {
            Picker(
                options = pieceOptions(ownLetter, icons),
                selected = value,
                onSelect = { v -> session.pieces(property) { set(it, v) } },
                modifier = Modifier.weight(1f).selectsPart("frame"),
            )
        }
    }
    piece("Frame", pieces.frame, own.frame + own.frameRight.orEmpty(), "frame") { p, v -> p.copy(frame = v) }
    piece("Name and type", pieces.title, own.typeTitle, "title") { p, v -> p.copy(title = v) }
    piece("Rules box", pieces.rules, own.rules + own.rulesRight.orEmpty(), "rules") { p, v -> p.copy(rules = v) }
    piece("Pinlines", pieces.pinline, own.pinline + own.pinlineRight.orEmpty(), "pinline") { p, v -> p.copy(pinline = v) }
    piece("P/T box", pieces.pt, own.pt, "pt") { p, v -> p.copy(pt = v) }
    piece("Crown", pieces.crown, own.pinline + own.pinlineRight.orEmpty(), "crown") { p, v -> p.copy(crown = v) }
    val misc = card.misc
    SwitchSetting("Leave out the frame", misc.hideFrame, hint = "For artwork that brings its own") { v ->
        session.misc("hide-frame") { it.copy(hideFrame = v) }
    }
    SwitchSetting("Square corners", misc.squareCorners, hint = "For printing with bleed") { v ->
        session.misc("square-corners") { it.copy(squareCorners = v) }
    }
    SettingRow("Background") {
        ColorField(misc.background, { v ->
            session.misc("background") { it.copy(background = v) }
        }, Modifier.weight(1f).partField("background"), emptyLabel = "See-through")
    }
}

/** A frame piece's colours to choose from: the card's own ([own], named), every colour, and the other frames. */
private fun pieceOptions(own: String?, icons: FieldIcons): List<PickOption<String?>> =
    listOf(PickOption<String?>(null, own?.let { "Card's own: ${pieceName(it)}" } ?: "Card's own")) +
        PIECE_LETTERS.map { letter ->
            val symbol = ManaSymbols.COLORS.firstOrNull { it.first.toString() == letter }?.let { ManaSymbols.of(it.second) }
            PickOption(letter, pieceName(letter), icon = symbol?.let { { SymbolIcon(it, icons) } })
        }

/** The colours and frames a piece can be: the five colours, gold, artifact, colourless, land, vehicle, and land tints. */
private val PIECE_LETTERS = listOf("W", "U", "B", "R", "G", "M", "A", "C", "L", "V", "WL", "UL", "BL", "RL", "GL", "ML")

private val PIECE_NAMES =
    mapOf(
        "W" to "White",
        "U" to "Blue",
        "B" to "Black",
        "R" to "Red",
        "G" to "Green",
        "M" to "Gold",
        "A" to "Artifact",
        "C" to "Colourless",
        "L" to "Land",
        "V" to "Vehicle",
    )

/** A piece's letters by name: `W` White, `WL` White land, `WU` White and blue. */
internal fun pieceName(letters: String): String = when {
    letters.length == 2 && letters[1] == 'L' -> "${PIECE_NAMES[letters.take(1)] ?: letters} land"
    letters.length == 2 -> "${PIECE_NAMES[letters.take(1)]} and ${PIECE_NAMES[letters.drop(1)]?.lowercase()}"
    else -> PIECE_NAMES[letters] ?: letters
}

/** The set symbol, the watermark, the holo stamp and, on a basic land, its big mana symbol. */
@Composable
internal fun MarksGroup(session: EditorSession, card: MtgCard) {
    GroupTitle("Symbols and marks")
    val misc = card.misc
    MarkPicker(
        session,
        "Set symbol",
        misc.setSymbol,
        listOf(PickOption(null, "The set's own"), PickOption(NONE, "None")),
        part = "set",
        codeHint = "Another set's code, e.g. DSK",
    ) { v -> session.misc("set-symbol") { it.copy(setSymbol = v) } }
    MarkPicker(
        session,
        "Watermark",
        misc.watermark,
        listOf(PickOption<String?>(null, "None")) + Watermarks.ALL.map { PickOption(it.name, it.label, detail = it.family) },
        part = "watermark",
        codeHint = "A set's code, e.g. DSK",
        registers = true,
    ) { v -> session.misc("watermark") { it.copy(watermark = v) } }
    if (misc.watermark != null && !misc.watermark.equals(NONE, ignoreCase = true)) {
        val usual = Misc().watermarkOpacity
        SettingRow(
            "Strength",
            menu = backTo("${(usual * PERCENT).roundToInt()}%") {
                session.misc("watermark-opacity") { it.copy(watermarkOpacity = usual) }
            },
        ) {
            SliderField(misc.watermarkOpacity, { v ->
                session.misc("watermark-opacity") { it.copy(watermarkOpacity = v) }
            }, 0.0..1.0, Modifier.selectsPart("watermark"), unit = "%", shownScale = PERCENT)
        }
    }
    SettingRow("Holo stamp") {
        Segmented(
            options = listOf(null to "By rarity", "oval" to "Oval", TRIANGLE to "Triangle", NONE to "Off"),
            selected = misc.stamp?.lowercase()?.let { if (it == NONE || it == TRIANGLE) it else "oval" },
            onSelect = { v -> session.misc("stamp") { it.copy(stamp = v) } },
            modifier = Modifier.weight(1f),
        )
    }
    if (BasicLands.colorOf(card.type) != null) {
        SwitchSetting("Big mana symbol", misc.landSymbol, hint = "In the rules box, in place of the reminder text") { v ->
            session.misc("land-symbol") { it.copy(landSymbol = v) }
        }
    }
}

/**
 * A mark chosen from [choices], a set's code, or a picture file: "A set's symbol…" shows a field for the code (with
 * [codeHint]), and "Picture…" asks for a file, shown by its file name once chosen. [part] is picked in the preview while
 * it has focus; with [registers], clicking the part there scrolls to this picker.
 */
@Composable
private fun MarkPicker(
    session: EditorSession,
    label: String,
    value: String?,
    choices: List<PickOption<String?>>,
    part: String,
    codeHint: String,
    registers: Boolean = false,
    onChange: (String?) -> Unit,
) {
    val chosen = choices.firstOrNull { it.value.equals(value, ignoreCase = true) }
    val picture = value?.takeIf { chosen == null && CardCodec.isPicture(it) }
    val code = value?.takeIf { chosen == null && picture == null }
    // "A set's symbol…" picked, with no code typed yet.
    var askingCode by remember(value) { mutableStateOf(false) }
    val options =
        buildList<PickOption<String?>> {
            addAll(choices)
            add(PickOption(code ?: SET_CODE, "A set's symbol…", detail = code?.uppercase()))
            if (picture !=
                null
            ) {
                add(
                    PickOption(picture, pictureFileName(picture), icon = {
                        PictureThumbnail(session.art, picture, ControlIconSize, session.scenes.dispatcher)
                    }),
                )
            }
            add(PickOption(CHOOSE_PICTURE, "Picture…", detail = "A picture file of your own"))
        }
    SettingRow(label) {
        Picker(
            options = options,
            selected = if (askingCode) SET_CODE else chosen?.value ?: value,
            onSelect = { v ->
                askingCode = v == SET_CODE
                when (v) {
                    CHOOSE_PICTURE -> session.actions.choosePicture("Choose a picture for the ${label.lowercase()}", onChange)
                    SET_CODE -> Unit
                    else -> onChange(v)
                }
            },
            modifier = Modifier.weight(1f).then(if (registers) Modifier.partField(part) else Modifier.selectsPart(part)),
        )
    }
    if (code != null || askingCode) {
        SettingRow("") {
            PanelField(
                code.orEmpty(),
                { v -> onChange(v.trim().uppercase().ifEmpty { null }) },
                Modifier.weight(1f).selectsPart(part),
                placeholder = codeHint,
            )
        }
    }
}

private const val PERCENT = 100.0
private const val NONE = "none"
private const val TRIANGLE = "triangle"
private const val CHOOSE_PICTURE = "\u0000picture"

// "A set's symbol…" in the picker before a code is typed.
private const val SET_CODE = "\u0000set"

/** How the rules text is set, and the legal line. */
@Composable
private fun TextGroup(session: EditorSession, card: MtgCard) {
    val misc = card.misc
    // The older frames never have a bar above the flavour text.
    val older = card.design.frame in Design.OLDER_FRAMES
    GroupTitle("Text")
    SwitchSetting("Reminder text in italics", misc.italicReminders, hint = "The words in brackets, as printed") { v ->
        session.misc("italic-reminders") { it.copy(italicReminders = v) }
    }
    SwitchSetting("Leave out reminder text", misc.hideReminders) { v -> session.misc("hide-reminders") { it.copy(hideReminders = v) } }
    if (!older) {
        SwitchSetting("Bar above the flavour text", misc.flavorBar) { v -> session.misc("flavor-bar") { it.copy(flavorBar = v) } }
    }
    SettingRow("Rules size", menu = backTo("0 px") { session.misc("rules-size") { it.copy(rulesSizeOffset = 0.0) } }) {
        SliderField(misc.rulesSizeOffset, { v ->
            session.misc("rules-size") { it.copy(rulesSizeOffset = v) }
        }, -RULES_SIZE_RANGE..RULES_SIZE_RANGE, Modifier.selectsPart("rules"), unit = "px")
    }
    SettingHint("Long text still shrinks to fit its box.")
    LegalRows(session, card)
}

/** The legal line and the licence line over it: in the Misc panel, and in the collector line's editor on the card. */
@Composable
internal fun LegalRows(session: EditorSession, card: MtgCard) {
    val misc = card.misc
    // The 2003 frame prints its legal line at the left, the 1997 frame in the middle, and the 1993 frame none unless the
    // card gives one.
    val frame = card.design.frame
    val older = frame in Design.OLDER_FRAMES
    val legal = misc.labels.legal
    val where = when (frame) {
        Design.FRAME_2003 -> "Bottom left, before the number"
        Design.FRAME_1997 -> "Bottom middle, before the number"
        Design.FRAME_1993 -> "Under the artist; the first sets printed none"
        else -> "Bottom right"
    }
    val original = frame == Design.FRAME_1993
    val printed = if (original) !legal.isNullOrEmpty() else legal != ""
    SwitchSetting("Legal line", printed, hint = where) { on ->
        session.labels("legal-on") {
            it.copy(
                legal = when {
                    !on -> ""
                    original -> Labels.OLDER_LEGAL
                    else -> null
                },
            )
        }
    }
    if (printed) {
        SettingRow("") {
            PanelField(
                legal.orEmpty(),
                { v -> session.labels("legal") { it.copy(legal = v.ifEmpty { null }) } },
                Modifier.weight(1f).partField("info", InfoRows.LEGAL),
                placeholder = Labels.legalOf(card.design.frame),
            )
        }
        SettingHint("${CollectorLine.YEAR} stands for this year.")
    }
    // Universes Beyond cards print their licence over the legal line, on today's frame.
    if (!older) {
        SettingRow("Licence line") {
            PanelField(
                misc.labels.licence,
                { v -> session.labels("licence") { it.copy(licence = v) } },
                Modifier.weight(1f).partField("info", InfoRows.LICENCE),
                placeholder = "None",
            )
        }
        SettingHint("Over the legal line, as Universes Beyond cards print their owner's, e.g. ©${CollectorLine.YEAR} Viacom.")
    }
}

private const val RULES_SIZE_RANGE = 40.0

/** A modal card's tab at the foot of the face shown, which tells what's on the other face; nothing for other cards. */
@Composable
internal fun FlipsideGroup(session: EditorSession, card: MtgCard, icons: FieldIcons) {
    val whole = session.editor.card
    if (!FaceIcons.isModal(whole)) return
    val other = (if (session.editor.showing == Face.BACK) whole else whole.back) ?: return
    val own = card.misc.flipside
    fun edit(property: String, change: (Flipside) -> Flipside) =
        session.misc("flipside:$property") { it.copy(flipside = change(it.flipside)) }
    GroupTitle("Other face's tab")
    LabelledText("Left", "flipside", own.type.orEmpty(), icons, symbols = false, placeholder = Flipside.typeOf(other)) { v ->
        edit("type") { it.copy(type = v.ifEmpty { null }) }
    }
    val ability = TypeLine.isLand(other.type) && other.cost.isBlank()
    val right = if (ability) "The other face's mana ability" else "The other face's mana cost"
    LabelledText("Right", "flipside:text", own.text.orEmpty(), icons, field = "flipside-text", placeholder = right) { v ->
        edit("text") { it.copy(text = v.ifEmpty { null }) }
    }
    SettingHint("Empty, they show the other face's own: its type, and its mana cost (a land's mana ability).")
}
