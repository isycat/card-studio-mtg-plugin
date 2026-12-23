package com.isycat.cardstudio.mtg.model

import com.isycat.cardstudio.kit.text.MarkupText
import com.isycat.cardstudio.kit.text.MarkupToken
import kotlin.test.Test
import kotlin.test.assertEquals

class CostWordsTest {
    // Each part as the editor shows it: a symbol word in angle brackets, plain text as it is.
    private fun shown(text: String) = CostWords.parse(text).joinToString("") { part ->
        when (part) {
            is MarkupToken -> "<${text.substring(part.range.first, part.range.last + 1)}>"
            is MarkupText -> part.text
        }
    }

    @Test
    fun `words split where they read as symbols`() {
        assertEquals("<2><w><u>", shown("2wu"))
        assertEquals("<white><blue>", shown("whiteblue"))
        assertEquals("<2> <white> <blue>", shown("2 white blue"))
        assertEquals("<10><g>", shown("10g"))
        assertEquals("<w/u> <w/u>", shown("w/u w/u"))
        assertEquals("<phyrexian green>", shown("phyrexian green"))
    }

    @Test
    fun `a word being typed shows what it reads as so far`() {
        // "bl" could be blue or black, so only its first letter reads yet.
        assertEquals("<b>l", shown("bl"))
        assertEquals("<blu>", shown("blu"))
        assertEquals("<wh>", shown("wh"))
    }

    @Test
    fun `tokens stay tokens, and what isn't a symbol stays text`() {
        assertEquals("<{2}><{W}>", shown("{2}{W}"))
        assertEquals("hello", shown("hello"))
        assertEquals("<2>, <g>", shown("2, g"))
    }

    @Test
    fun `bare words mean only mana`() {
        assertEquals(null, CostWords.symbolOf(MarkupToken("tap", 0..2, bare = true)))
        assertEquals("tap", CostWords.symbolOf(MarkupToken("tap", 0..4))?.name)
    }
}
