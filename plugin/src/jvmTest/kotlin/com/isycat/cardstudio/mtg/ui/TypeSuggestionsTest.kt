package com.isycat.cardstudio.mtg.ui

import com.isycat.cardstudio.kit.testing.putInto
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TypeSuggestionsTest {
    private fun at(type: String, caret: Int = type.length) = TypeSuggestions.at(type, caret)

    private fun words(type: String, caret: Int = type.length) = at(type, caret).map { it.offer.text }

    @Test
    fun `an empty line offers the likeliest types first`() {
        assertEquals(listOf("Creature", "Legendary", "Instant", "Sorcery"), words("").take(4))
        assertEquals(TypeSuggestions.LIMIT, at("").size)
    }

    @Test
    fun `before the dash, the word being typed is matched against the supertypes and card types`() {
        val first = at("Legendary Cre").first()
        assertEquals("Creature", first.offer.text)
        assertEquals(10 until 13, first.replaces)
        assertEquals("Card type", first.offer.detail)
        assertEquals("Enchantment", words("Legendary enc").first())
        assertFalse("Legendary" in words("Legendary L"), "a word already on the line isn't offered again")
    }

    @Test
    fun `after a type with subtypes, the dash is offered first`() {
        assertEquals(TypeSuggestions.DASH, words("Creature ").first())
        assertFalse(TypeSuggestions.DASH in words("Legendary "), "a supertype alone has no subtypes")
    }

    @Test
    fun `after the dash, the subtypes of the types before it`() {
        assertEquals("Goblin", words("Creature — Gob").first())
        assertEquals("Creature type", at("Creature — Gob").first().offer.detail)
        assertTrue("Equipment" in words("Artifact Creature — Equ"))
        assertEquals("Adventure", words("Instant — Adv").first())
        assertEquals("Goblin", words("Kindred Instant — Gob").first())
        assertEquals("Aura", words("Enchantment - Au").first(), "a typed hyphen is the dash too")
        assertTrue(words("Land — Gob").none { it == "Goblin" }, "a land's subtypes aren't creature types")
        assertFalse("Human" in words("Creature — Human Hu"))
        assertEquals(emptyList(), words("Creature — "), "nothing until a letter is typed")
    }

    @Test
    fun `a word typed in full needs nothing, but one typed in the wrong case is offered as written`() {
        assertEquals(emptyList(), words("Creature"))
        assertEquals("Creature", words("creature").first())
    }

    @Test
    fun `the word at the caret is the one matched, and a pick replaces all of it`() {
        val type = "Cre — Elf"
        val first = at(type, 2).first()
        assertEquals("Creature", first.offer.text)
        assertEquals("Creature — Elf", first.putInto(type))
        assertEquals("Legendary Creature ", at("Legendary Cre").first().putInto("Legendary Cre"))
    }
}
