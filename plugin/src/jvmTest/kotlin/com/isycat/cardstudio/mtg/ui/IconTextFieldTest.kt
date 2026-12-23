package com.isycat.cardstudio.mtg.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.text.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class IconTextFieldTest {
    @Test
    fun `typing a token and moving the caret through it keeps the field whole`() = runSkikoComposeUiTest {
        var text by mutableStateOf("Add ")
        setContent {
            MaterialTheme {
                val current = remember { mutableStateOf(text) }
                IconTextField(text, {
                    text = it
                    current.value = it
                }, FieldIcons.DISCS, Modifier.testTag("field"))
            }
        }
        val field = onNodeWithTag("field")
        field.performClick()
        field.performTextInputSelection(TextRange(text.length))
        "[g] or [w/u] [t]".forEach { c ->
            field.performTextInput(c.toString())
            waitForIdle()
        }
        assertEquals("Add [g] or [w/u] [t]", text)
        // Through the icons and back, one step at a time.
        repeat(text.length + 2) {
            field.performKeyInput { pressKey(Key.DirectionLeft) }
            waitForIdle()
        }
        repeat(text.length + 2) {
            field.performKeyInput { pressKey(Key.DirectionRight) }
            waitForIdle()
        }
        // Every caret position, as clicking would put it.
        for (at in 0..text.length) {
            field.performTextInputSelection(TextRange(at))
            waitForIdle()
        }
        for (at in 0 until text.length) {
            field.performTextInputSelection(TextRange(at, text.length))
            waitForIdle()
        }
    }

    @Test
    fun `a suggestion is picked with the arrows and Enter, and Escape closes the list`() = runSkikoComposeUiTest {
        var text by mutableStateOf("")
        setContent {
            MaterialTheme {
                IconTextField(
                    text,
                    { text = it },
                    FieldIcons.DISCS,
                    Modifier.testTag("field"),
                    symbols = false,
                    suggest = { t, caret -> TypeSuggestions.at(t, caret) },
                )
            }
        }
        val field = onNodeWithTag("field")
        field.performClick()
        field.performTextInput("Cre")
        waitForIdle()
        onNodeWithText("Creature").assertExists()
        field.performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("Creature ", text)
        // The dash comes first after a type: down to the next and back up to it.
        field.performKeyInput {
            pressKey(Key.DirectionDown)
            pressKey(Key.DirectionUp)
            pressKey(Key.Enter)
        }
        waitForIdle()
        assertEquals("Creature — ", text)
        field.performTextInput("Gob")
        waitForIdle()
        onNodeWithText("Goblin").assertExists()
        field.performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        onNodeWithText("Goblin").assertDoesNotExist()
        field.performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("Creature — Gob", text)
    }
}
