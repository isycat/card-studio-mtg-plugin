package com.isycat.cardstudio.mtg.ui

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.isycat.cardstudio.kit.ui.OnCardEdit
import com.isycat.cardstudio.kit.ui.OnCardFields
import com.isycat.cardstudio.kit.ui.PanelField
import com.isycat.cardstudio.kit.ui.Unlabelled
import com.isycat.cardstudio.mtg.model.Adventure
import com.isycat.cardstudio.mtg.model.CardLayouts
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.plugin.EditorSession

/**
 * What each of a face's text fields opens when it's clicked where it's printed: the control its row in the Text panel
 * uses. Fields are named as the renderer's hit map names them (`name`, `rules`, `adventure:name`).
 */
internal class CardFieldEdits(private val session: EditorSession) : OnCardFields {
    private val icons get() = session.icons

    // The face shown, which the editor's edits change.
    private val card get() = session.editor.shown

    override fun edits(field: String): Boolean =
        field in CARD_FIELDS || (field.startsWith(Parts.ADVENTURE) && field.removePrefix(Parts.ADVENTURE) in ADVENTURE_FIELDS)

    /** The set symbol and the collector line are edited together. */
    override fun editorOf(field: String): String = if (field == "set") "info" else field

    /** An adventure's field is its own part; every other field is the part before its first `:`. */
    override fun partOf(field: String): String = if (field.startsWith(Parts.ADVENTURE)) field else field.substringBefore(':')

    override fun of(field: String, onClose: () -> Unit): OnCardEdit? {
        if (!edits(field)) return null
        val editor = session.editor
        if (field.startsWith(Parts.ADVENTURE)) return adventure(field.removePrefix(Parts.ADVENTURE), onClose)
        val card = card
        val layout = CardLayouts.of(card)
        return when (field) {
            "name" ->
                panel("Name", 320.dp) {
                    IconTextField(card.name, { v ->
                        editor.edit("name") { it.copy(name = v) }
                    }, icons, fills(), symbols = false, onSubmit = onClose)
                }
            "cost" -> panel("Mana cost", COST_WIDTH) {
                ManaCostField(card.cost, { v -> editor.edit("cost") { it.copy(cost = v) } }, icons, fills(), pickerInline = true)
            }
            "type" ->
                panel("Type line", 380.dp) {
                    Unlabelled {
                        TypeLineRow(card.type, "type", icons, "e.g. Creature — Elf Druid") { v ->
                            editor.edit("type") { it.copy(type = v) }
                        }
                    }
                }
            "rules" ->
                panel(rulesLabel(layout), 420.dp, finishedBy = OnCardEdit.ESCAPE_FINISHES) {
                    IconTextField(card.rules, { v -> editor.edit("rules") { it.copy(rules = v) } }, icons, fills(), singleLine = false)
                }
            "flavor" ->
                panel("Flavour", 420.dp, finishedBy = OnCardEdit.ESCAPE_FINISHES) {
                    IconTextField(card.flavor, { v ->
                        editor.edit("flavor") { it.copy(flavor = v) }
                    }, icons, fills(), singleLine = false, symbols = false)
                }
            "pt" ->
                panel("P/T", 180.dp) {
                    PanelField(card.pt, { v ->
                        editor.edit("pt") { it.copy(pt = v) }
                    }, fills(), placeholder = "e.g. 2/2", onSubmit = onClose)
                }
            "pt:back", "flipside" -> otherFace(field, onClose)
            "loyalty" ->
                panel(if (layout == CardLayouts.BATTLE) "Defence" else "Loyalty", 180.dp) {
                    PanelField(card.loyalty, { v ->
                        editor.edit("loyalty") { it.copy(loyalty = v) }
                    }, fills(), placeholder = "e.g. 4", onSubmit = onClose)
                }
            "set", "info" -> collectorLine()
            "watermark" -> panel("Watermark", 380.dp, finishedBy = OnCardEdit.ESCAPE_FINISHES) { MarksGroup(session, card) }
            "color-indicator" ->
                panel("Colours", 360.dp, finishedBy = null) {
                    Unlabelled {
                        ColorsRow(card, icons) { v -> editor.edit("design:colors") { it.copy(design = it.design.copy(colors = v)) } }
                    }
                }
            else -> null
        }
    }

    private fun collectorLine() = panel("Set and collector line", 440.dp) {
        InfoSection(session, card)
        LegalRows(session, card)
    }

    // The second spell's fields (an adventure's, an omen's, a split card's other half).
    private fun adventure(property: String, onClose: () -> Unit): OnCardEdit? {
        val spell = card.adventure ?: Adventure()
        fun set(change: (Adventure) -> Adventure) =
            session.editor.edit(Parts.ADVENTURE + property) { it.copy(adventure = change(it.adventure ?: Adventure())) }
        return when (property) {
            "name" ->
                panel("Name", 320.dp) {
                    IconTextField(spell.name, { v -> set { it.copy(name = v) } }, icons, fills(), symbols = false, onSubmit = onClose)
                }
            "cost" ->
                panel("Mana cost", COST_WIDTH) {
                    ManaCostField(spell.cost, { v -> set { it.copy(cost = v) } }, icons, fills(), pickerInline = true)
                }
            "type" ->
                panel("Type line", 380.dp) {
                    Unlabelled {
                        TypeLineRow(spell.type, Parts.ADVENTURE + "type", icons, "e.g. Sorcery — Adventure") { v ->
                            set { it.copy(type = v) }
                        }
                    }
                }
            "rules" ->
                panel("Rules text", 420.dp, finishedBy = OnCardEdit.ESCAPE_FINISHES) {
                    IconTextField(spell.rules, { v -> set { it.copy(rules = v) } }, icons, fills(), singleLine = false)
                }
            else -> null
        }
    }

    // What a face prints of the other face: a transforming card's front, the back's power and toughness (the P/T row,
    // editing the back); a modal card, its tab telling what's on the other face (the Misc panel's group for it).
    private fun otherFace(field: String, onClose: () -> Unit): OnCardEdit? {
        val editor = session.editor
        return when (field) {
            "pt:back" ->
                panel("Back face's P/T", 180.dp) {
                    PanelField(editor.card.back?.pt.orEmpty(), { v ->
                        editor.edit("pt:back", whole = true) { it.copy(back = it.back?.copy(pt = v)) }
                    }, fills(), placeholder = "e.g. 2/2", onSubmit = onClose)
                }
            "flipside" -> panel("Other face's tab", 420.dp, finishedBy = OnCardEdit.ESCAPE_FINISHES) { FlipsideGroup(session, card, icons) }
            else -> null
        }
    }

    private companion object {
        val CARD_FIELDS =
            setOf(
                "name", "cost", "type", "rules", "flavor", "pt", "pt:back", "loyalty", "set", "info", "watermark", "color-indicator",
                "flipside",
            )
        val ADVENTURE_FIELDS = setOf("name", "cost", "type", "rules")
    }
}

/** What the Text panel calls the rules text on [layout]. */
private fun rulesLabel(layout: String): String = when {
    layout == CardLayouts.PLANESWALKER -> "Abilities"
    layout in CardLayouts.SAGAS -> "Chapters"
    layout == CardLayouts.CLASS -> "Levels"
    else -> "Rules text"
}

private fun panel(label: String, width: Dp, finishedBy: String? = OnCardEdit.ENTER_FINISHES, content: @Composable ColumnScope.() -> Unit) =
    OnCardEdit.Panel(label, finishedBy, width, content)

private fun fills(): Modifier = Modifier.fillMaxWidth()

// A mana cost's editor holds the mana symbols under its field: the symbol menu's width and the editor's padding.
private val COST_WIDTH = 340.dp
