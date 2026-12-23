package com.isycat.cardstudio.mtg.model

import com.isycat.cardstudio.kit.text.MarkupText
import com.isycat.cardstudio.kit.text.MarkupToken
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MarkupTest {
    @Test
    fun `square and curly tokens both parse`() {
        val parts = Markup.parse("[tap]: Add {G}.")
        assertEquals(listOf("tap", "G"), parts.filterIsInstance<MarkupToken>().map { it.name })
        assertEquals(": Add ", (parts[1] as MarkupText).text)
        assertEquals("{G}", (parts[2] as MarkupToken).source)
    }

    @Test
    fun `escapes and unclosed brackets are text`() {
        assertEquals("[not] a {token", Markup.plainText("\\[not\\] a {token"))
        assertEquals(listOf<String>(), Markup.tokens("a [ b").map { it.name })
        assertEquals(listOf<String>(), Markup.tokens("[a\nb]").map { it.name })
    }

    @Test
    fun `the caret inside a token finds it`() {
        val text = "Add [green]."
        assertEquals("green", Markup.tokenAround(text, 6)?.name)
        assertNull(Markup.tokenAround(text, 4))
        assertNull(Markup.tokenAround(text, 11))
    }

    @Test
    fun `tokens are rewritten the editor's way`() {
        assertEquals("[tap]: Add [white] or [white/blue]. [xyz]", Markup.canonical("{T}: Add [w] or {U/W}. [xyz]"))
    }
}
