package com.isycat.cardstudio.mtg

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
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
import com.isycat.cardstudio.mtg.model.Misc
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.plugin.EditorSession
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** The editor in a window. Each test saves how it looks into `build/screenshots`. */
@OptIn(ExperimentalTestApi::class)
class EditorTest {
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
        TestCards.elves.inEditor { opensEach(it, "flavor") }
        TestCards.archivist.inEditor { session ->
            opensEach(session, "name", "cost", "type", "rules", "pt", "set", "info")
            clickOnCard("cost")
            screenshot("on-card-cost")
        }
    }

    /** "We can't click on ... mana costs ... when they are currently empty". */
    @Test
    fun `an empty field is edited where it would print`() {
        TestCards.elves.copy(name = "", cost = "", type = "", rules = "", flavor = "", pt = "").inEditor {
            opensEach(it, "name", "cost", "type", "rules")
        }
        TestCards.elves.copy(pt = "").inEditor { opensEach(it, "pt") }
        TestCards.elves.copy(flavor = "").inEditor { opensEach(it, "flavor") }
        TestCards.walker.copy(loyalty = "").inEditor { opensEach(it, "loyalty") }
        TestCards.saga.copy(rules = "").inEditor { opensEach(it, "rules") }
        val doors = TestCards.room.copy(name = "", rules = "", adventure = Adventure("", "", "Enchantment — Room", ""))
        doors.inEditor { opensEach(it, "name", "adventure:name", "adventure:cost") }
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
        TestCards.doubleFaced.inEditor { opensEach(it, "pt:back") }
        TestCards.modal.inEditor {
            opensEach(it, "flipside")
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
        onAllNodesWithContentDescription("Open").onLast().performClick()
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

    private fun EditorWindow<*, *>.opensEach(session: EditorSession, vararg fields: String) = fields.forEach {
        clickOnCard(it)
        assertEquals(it, session.editor.onCard.field, "the field a click on $it opened")
        session.editor.onCard.close()
        waitForIdle()
    }
}
