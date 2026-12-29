package com.isycat.cardstudio.mtg

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.isycat.cardstudio.kit.testing.EditorWindow
import com.isycat.cardstudio.kit.ui.CardFrame
import com.isycat.cardstudio.kit.ui.PREVIEW_TAG
import com.isycat.cardstudio.mtg.model.Adventure
import com.isycat.cardstudio.mtg.model.ArtLayer
import com.isycat.cardstudio.mtg.model.Design
import com.isycat.cardstudio.mtg.model.Face
import com.isycat.cardstudio.mtg.model.Labels
import com.isycat.cardstudio.mtg.model.Misc
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.plugin.EditorSession
import com.isycat.cardstudio.mtg.render.InfoRows
import com.isycat.cardstudio.mtg.ui.Sections
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** The editor in a window. Each test saves how it looks into `build/screenshots`. */
@OptIn(ExperimentalTestApi::class)
class EditorTest {
    @Test
    fun `Tab hides the panels after a click on the card, and F6 goes round them`() = TestCards.elves.inEditor { checkPanelKeys() }

    @Test
    fun `panels hidden for want of room come back with a wider window, and a button shows hidden ones`() =
        TestCards.elves.inEditor(opensAt = 800) {
            checkPanelRoom()
        }

    @Test
    fun `Tab after a field edited on the card goes to the next one, and hiding the panels doesn't move the card`() =
        TestCards.elves.inEditor { checkTabAfterField("name") }

    @Test
    fun `Tab goes round the fields of the panels`() = TestCards.elves.inEditor { checkTabInPanels("Name") }

    @Test
    fun `Escape puts back what the name said`() = TestCards.elves.inEditor { checkEscape("Name") }

    @Test
    fun `the edge of a floating panel leaves the columns as wide as they are`() = TestCards.elves.inEditor {
        checkFloatingEdge(Sections.CARD)
    }

    @Test
    fun `a double click on a printed field gives its editor the keyboard`() = TestCards.elves.inEditor { checkDoubleClick("name") }

    @Test
    fun `no field is too narrow for its value in the narrowest columns`() = TestCards.elves.inEditor(height = 2400) {
        assertEquals(emptyList(), crampedFields())
        screenshot("narrowest-panels")
    }

    @Test
    fun `the symbols open beside their panel`() = TestCards.elves.inEditor {
        checkSymbolPicker("Insert a symbol")
        screenshot("symbols")
    }

    @Test
    fun `a card is shown as it's printed, and typing in a panel changes it`() = TestCards.elves.withArt().inEditor { session ->
        screenshot("creature")
        onAllNodes(hasSetTextAction() and hasText("Llanowar Elves")).onFirst().performTextReplacement("Fyndhorn Elves")
        drawn()
        assertEquals("Fyndhorn Elves", session.editor.card.name)
        assertEquals("Fyndhorn Elves", session.scenes.scene?.card?.name)
        assertTrue(session.editor.dirty)
    }

    @Test
    fun `a new card is drawn`() = TestCards.game.starter().inEditor {
        assertTrue(drawn().scene.parts.isNotEmpty())
        screenshot("new")
    }

    @Test
    fun `a click on a printed field edits it there`() {
        TestCards.elves.inEditor { opensEach("flavor") }
        TestCards.archivist.inEditor { session ->
            opensEach("name", "cost", "type", "rules", "pt", "set", "info")
            clickOnCard("cost")
            screenshot("on-card-cost")
        }
    }

    /** The collector line's rows, by a text that each prints. */
    @Test
    fun `a click on the collector line puts the caret in what was clicked`() {
        val info = TestCards.archivist.info.copy(artist = "Inkwell")
        val labels = Labels(legal = "Legal words", licence = "Licence words")
        val modern = TestCards.archivist.copy(info = info, misc = Misc(note = "Promo", labels = labels))
        val rows = mapOf(
            InfoRows.SET to info.set,
            InfoRows.NUMBER to info.number,
            InfoRows.LANGUAGE to info.language,
            InfoRows.ARTIST to info.artist,
            InfoRows.NOTE to "Promo",
            InfoRows.LEGAL to "Legal words",
            InfoRows.LICENCE to "Licence words",
        )
        val olderRows = setOf(InfoRows.NUMBER, InfoRows.ARTIST, InfoRows.LEGAL)
        val older = modern.copy(design = modern.design.copy(frame = Design.FRAME_2003))
        for ((card, its) in listOf(modern to rows, older to rows.filterKeys { it in olderRows })) {
            card.inEditor { session ->
                val printed = checkNotNull(drawn().scene.hits.of("info")).rows.associate { it.id to it.box }
                assertEquals(its.keys, printed.keys - InfoRows.LETTER)
                for ((row, text) in its) {
                    clickAt(printed.getValue(row).run { Offset((left + right) / 2, (top + bottom) / 2) })
                    assertEquals("info" to text, session.editor.onCard.field to typing(), row)
                    if (row == InfoRows.LEGAL) screenshot("on-card-legal-${card.design.frame}")
                    session.editor.onCard.close()
                    waitForIdle()
                }
            }
        }
    }

    /** "We can't click on ... mana costs ... when they are currently empty". */
    @Test
    fun `an empty field is edited where it would print`() {
        TestCards.elves.copy(name = "", cost = "", type = "", rules = "", flavor = "", pt = "").inEditor {
            opensEach("name", "cost", "type", "rules")
        }
        TestCards.elves.copy(pt = "").inEditor { opensEach("pt") }
        TestCards.elves.copy(flavor = "").inEditor { opensEach("flavor") }
        TestCards.walker.copy(loyalty = "").inEditor { opensEach("loyalty") }
        TestCards.saga.copy(rules = "").inEditor { opensEach("rules") }
        val doors = TestCards.room.copy(name = "", rules = "", adventure = Adventure("", "", "Enchantment — Room", ""))
        doors.inEditor { opensEach("name", "adventure:name", "adventure:cost") }
    }

    @Test
    fun `a planeswalker's costs and a saga's numerals are edited with the rules`() {
        TestCards.walker.withArt().inEditor { session ->
            screenshot("planeswalker")
            clickPart(session, "loyalty:costs", "rules")
        }
        TestCards.saga.withArt().inEditor { session ->
            screenshot("saga")
            clickPart(session, "rules:numerals", "rules")
        }
    }

    @Test
    fun `each face of a double-faced card is shown and edited on its own`() = TestCards.doubleFaced.inEditor { session ->
        onNodeWithText("Back").performClick()
        assertEquals("Isycat, Night Archivist", drawn().card.name)
        assertEquals(Face.BACK, session.editor.showing)
        screenshot("back-face")
        onAllNodes(hasSetTextAction() and hasText("Isycat, Night Archivist")).onFirst().performTextReplacement("Night Cat")
        waitForIdle()
        assertEquals("Night Cat", session.editor.card.back?.name)
        assertEquals(TestCards.doubleFaced.name, session.editor.card.name)
    }

    @Test
    fun `what a face prints of the other is edited there`() {
        TestCards.doubleFaced.inEditor { opensEach("pt:back") }
        TestCards.modal.inEditor {
            opensEach("flipside")
            clickOnCard("flipside")
            screenshot("modal-tab")
        }
    }

    @Test
    fun `a room and a split card have their second spell's fields`() {
        TestCards.room.withArt().inEditor {
            onNodeWithText("Right door").assertExists()
            screenshot("room")
        }
        val art = TestCards.split.withArt().let { it.copy(art = it.art + ArtLayer(it.art.single().source, rightHalf = true)) }
        art.inEditor(height = 1400) { session ->
            session.editor.pick("art:1")
            drawn()
            for (label in listOf("Half", "Holds", "Placement", "Print on", "Greyscale")) onNodeWithText(label).assertExists()
            screenshot("split")
        }
    }

    @Test
    fun `the colours are the cost's until one is picked`() = TestCards.elves.inEditor { session ->
        onNodeWithText("From the mana cost", substring = true).assertExists()
        session.editor.edit("design:colors") { it.copy(design = Design(colors = "RG")) }
        waitForIdle()
        screenshot("colours")
        onNodeWithText("Card's own").performClick()
        waitForIdle()
        assertEquals(null, session.editor.card.design.colors)
    }

    @Test
    fun `misc unfolds`() = TestCards.archivist.copy(misc = Misc(watermark = "guild-azorius")).inEditor(height = 2600) {
        onNodeWithContentDescription("Misc").performClick()
        waitForIdle()
        screenshot("misc")
        onNodeWithText("Reset all overrides").performScrollTo().performClick()
        assertEquals(Misc(), it.editor.card.misc)
    }

    @Test
    fun `without frames the editor says so and asks for their directory`() {
        val old = TestCards.elves.copy(design = Design(frame = Design.FRAME_1997))
        old.inEditor {
            assertIs<CardFrame.Missing>(drawn().frame)
            onNodeWithText("Frames directory…").assertExists()
            screenshot("no-frames")
        }
        TestCards.elves.inEditor { assertTrue(onAllNodesWithText("Frames directory…").fetchSemanticsNodes().isEmpty()) }
    }

    /** Clicks the middle of the part drawn as [key], and checks that [field]'s editor opens on the card. */
    private fun EditorWindow<MtgCard, *>.clickPart(session: EditorSession, key: String, field: String) {
        val box = checkNotNull(session.scenes.scene).scene.parts.first { it.key == key }.bounds
        onNodeWithTag(PREVIEW_TAG).performMouseInput { click(session.view.toScreen(box).center) }
        waitForIdle()
        assertEquals(field, session.editor.onCard.field, "the field a click on $key opened")
    }
}
