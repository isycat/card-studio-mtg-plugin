package com.isycat.cardstudio.mtg.model

import com.isycat.cardstudio.mtg.model.LoyaltyAbilities.Ability
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CardLayoutsTest {
    @Test
    fun `a planeswalker's type line picks its layout, and the design can force any`() {
        val walker = MtgCard(type = "Legendary Planeswalker — Jace")
        assertEquals(CardLayouts.PLANESWALKER, CardLayouts.of(walker))
        assertEquals(CardLayouts.NORMAL, CardLayouts.of(MtgCard(type = "Creature — Elf")))
        assertEquals(CardLayouts.NORMAL, CardLayouts.of(walker.copy(design = Design(layout = CardLayouts.NORMAL))))
        val forced = MtgCard(type = "Creature — Elf", design = Design(layout = CardLayouts.PLANESWALKER))
        assertEquals(CardLayouts.PLANESWALKER, CardLayouts.of(forced))
        // A layout this plugin doesn't know (from a newer one) falls back to the card's own.
        assertEquals(CardLayouts.PLANESWALKER, CardLayouts.of(walker.copy(design = Design(layout = "attraction"))))
    }

    @Test
    fun `a second spell makes an adventure, or an omen when its type line says Omen`() {
        val giant = MtgCard(type = "Creature — Giant", adventure = Adventure("Stomp", "[1][r]", "Instant — Adventure"))
        assertEquals(CardLayouts.ADVENTURE, CardLayouts.of(giant))
        val dragon = giant.copy(type = "Creature — Dragon", adventure = Adventure("Skimming Strike", "[1][u]", "Instant — Omen"))
        assertEquals(CardLayouts.OMEN, CardLayouts.of(dragon))
        assertEquals(CardLayouts.ADVENTURE, CardLayouts.of(dragon.copy(design = Design(layout = CardLayouts.ADVENTURE))))
    }

    @Test
    fun `each paragraph is an ability, with its loyalty cost as printed`() {
        val abilities =
            LoyaltyAbilities.of(
                """
                Spells you cast cost [1] less.
                +1: Draw a card.
                -2: Return target creature to its owner's hand.
                −X: Mill X cards.
                0: Untap target land.

                –8: You get an emblem.
                """.trimIndent(),
            )
        assertEquals(
            listOf(
                Ability(null, "Spells you cast cost [1] less."),
                Ability("+1", "Draw a card."),
                Ability("−2", "Return target creature to its owner's hand."),
                Ability("−X", "Mill X cards."),
                Ability("0", "Untap target land."),
                Ability("−8", "You get an emblem."),
            ),
            abilities,
        )
        assertEquals(
            listOf(null, LoyaltyAbilities.Kind.PLUS, LoyaltyAbilities.Kind.MINUS, LoyaltyAbilities.Kind.MINUS, LoyaltyAbilities.Kind.ZERO),
            abilities.take(5).map { it.kind },
        )
    }

    @Test
    fun `a colon later in a paragraph isn't a cost`() {
        assertEquals(listOf(Ability(null, "[tap]: Add [green].")), LoyaltyAbilities.of("[tap]: Add [green]."))
        assertEquals(listOf(Ability(null, "Ward—Pay 2 life: x")), LoyaltyAbilities.of("Ward—Pay 2 life: x"))
    }
}

class SagaChaptersTest {
    @Test
    fun `a saga's type line picks its layout`() {
        assertEquals(CardLayouts.SAGA, CardLayouts.of(MtgCard(type = "Enchantment — Saga")))
        assertEquals(CardLayouts.NORMAL, CardLayouts.of(MtgCard(type = "Creature — Sagacious Elf")))
    }

    @Test
    fun `the reminder goes above the chapters, and chapters may share their text`() {
        val saga =
            SagaChapters.of(
                """
                Read ahead (Choose a chapter and start with that many lore counters.)
                (As this Saga enters and after your draw step, add a lore counter. Sacrifice after IV.)
                I — Draw a card.
                II, III — Create a 1/1 white Spirit creature token.
                It has flying.
                IV - Exile this Saga, then return it.
                """.trimIndent(),
            )
        assertEquals(
            "Read ahead (Choose a chapter and start with that many lore counters.)\n" +
                "(As this Saga enters and after your draw step, add a lore counter. Sacrifice after IV.)",
            saga.intro,
        )
        assertEquals(
            listOf(
                SagaChapters.Chapter(listOf("I"), "Draw a card."),
                SagaChapters.Chapter(listOf("II", "III"), "Create a 1/1 white Spirit creature token.\nIt has flying."),
                SagaChapters.Chapter(listOf("IV"), "Exile this Saga, then return it."),
            ),
            saga.chapters,
        )
    }

    @Test
    fun `a saga creature's keywords after its last chapter go under its type line`() {
        val rules = "(As this Saga enters, add a lore counter.)\nI — Draw a card.\nII — Mega Flare — Deal 2 damage.\nFlying, haste"
        val creature = SagaChapters.of(rules, creature = true)
        assertEquals("Flying, haste", creature.keywords)
        assertEquals("Mega Flare — Deal 2 damage.", creature.chapters.last().text)
        assertEquals("", SagaChapters.of(rules).keywords)
        // A sentence or a mode after the last chapter still belongs to it.
        assertEquals("", SagaChapters.of("I — Draw a card.\nIt has flying.", creature = true).keywords)
        assertEquals("", SagaChapters.of("I — Choose one —\n• Draw a card.\n• Gain 2 life.", creature = true).keywords)
    }

    @Test
    fun `chapters are numbered in Roman numerals`() {
        assertEquals(listOf("I", "II", "III", "IV", "V", "VI", "IX", "X"), listOf(1, 2, 3, 4, 5, 6, 9, 10).map(SagaChapters::roman))
    }
}

class StationThresholdsTest {
    private val reminder = "Station (Tap another creature you control: Put charge counters equal to its power on this Spacecraft.)"

    @Test
    fun `thresholds on lines of their own take the lines under them, and what comes before goes at the top`() {
        val station = StationThresholds.of("$reminder\nSTATION 3+\nDraw a card.\nSTATION 12+\nFlying\nTrample")
        assertEquals(reminder, station.intro)
        assertEquals(
            listOf(StationThresholds.Threshold("3+", "Draw a card."), StationThresholds.Threshold("12+", "Flying\nTrample")),
            station.thresholds,
        )
    }

    @Test
    fun `a threshold can share its line with its abilities, after a bar`() {
        val station = StationThresholds.of("$reminder\n3+ | Flying, haste\nThis deals 3 damage when it attacks.")
        assertEquals(listOf(StationThresholds.Threshold("3+", "Flying, haste\nThis deals 3 damage when it attacks.")), station.thresholds)
    }

    @Test
    fun `a threshold, a Spacecraft or a Planet picks the station layout, but the Station reminder alone doesn't`() {
        assertEquals(CardLayouts.STATION, CardLayouts.of(MtgCard(type = "Artifact", rules = "STATION 5+\nFlying")))
        assertEquals(CardLayouts.STATION, CardLayouts.of(MtgCard(type = "Land — Planet")))
        assertEquals(CardLayouts.NORMAL, CardLayouts.of(MtgCard(type = "Artifact", rules = reminder)))
        assertEquals(
            CardLayouts.PLANESWALKER,
            CardLayouts.of(MtgCard(type = "Legendary Planeswalker — Tezzeret", rules = "+1: Draw a card.")),
        )
        assertEquals(CardLayouts.CASE, CardLayouts.of(MtgCard(type = "Enchantment — Case")))
    }

    @Test
    fun `a Class type or a level line picks the class layout, its levels split at each level's line`() {
        val rules = "(Gain the next level as a sorcery to add its ability.)\nYou have no maximum hand size.\n" +
            "[2][blue]: Level 2\nWhen this Class becomes level 2, draw two cards.\n" +
            "{4}{U}: Level 3\nWhenever you draw a card, put a +1/+1 counter on target creature you control."
        assertEquals(CardLayouts.CLASS, CardLayouts.of(MtgCard(type = "Enchantment — Class")))
        assertEquals(CardLayouts.CLASS, CardLayouts.of(MtgCard(type = "Enchantment", rules = rules)))
        assertEquals(CardLayouts.NORMAL, CardLayouts.of(MtgCard(type = "Enchantment", rules = "Gain a level of 2.")))
        val levels = ClassLevels.of(rules)
        assertEquals(listOf(null, "[2][blue]", "{4}{U}"), levels.map { it.cost })
        assertEquals(listOf(null, "2", "3"), levels.map { it.number })
        assertEquals("(Gain the next level as a sorcery to add its ability.)\nYou have no maximum hand size.", levels[0].text)
        assertEquals("When this Class becomes level 2, draw two cards.", levels[1].text)
    }

    @Test
    fun `a second spell on a card that's no creature, when neither says Adventure, picks the split frame`() {
        val ice = Adventure("Ice", "[1][u]", "Instant", "Tap target permanent.\nDraw a card.")
        assertEquals(CardLayouts.SPLIT, CardLayouts.of(MtgCard(type = "Instant", adventure = ice)))
        assertEquals(CardLayouts.ADVENTURE, CardLayouts.of(MtgCard(type = "Creature — Giant", adventure = ice)))
        assertEquals(
            CardLayouts.ADVENTURE,
            CardLayouts.of(MtgCard(type = "Enchantment", adventure = ice.copy(type = "Sorcery — Adventure"))),
        )
    }

    @Test
    fun `rules that start with Spree pick the spree frame`() {
        val rules = "Spree (Choose one or more additional costs.)\n+ [1] — Draw a card."
        assertEquals(CardLayouts.SPREE, CardLayouts.of(MtgCard(type = "Instant", rules = rules)))
        assertEquals(CardLayouts.NORMAL, CardLayouts.of(MtgCard(type = "Instant", rules = "Draw a card. Spree is a word.")))
    }

    @Test
    fun `either door's Room type picks the room layout, over an adventure's`() {
        assertEquals(CardLayouts.ROOM, CardLayouts.of(MtgCard(type = "Enchantment — Room")))
        val door = Adventure("Locker Room", "[4][u]", "Enchantment — Room", "Draw a card.")
        assertEquals(CardLayouts.ROOM, CardLayouts.of(MtgCard(type = "Enchantment", adventure = door)))
        assertEquals(CardLayouts.OMEN, CardLayouts.of(MtgCard(adventure = door.copy(type = "Instant — Omen"))))
    }

    @Test
    fun `a second spell that isn't an adventure or omen, on a card its rules prepare, picks the prepare frame`() {
        val spell = Adventure("Heroic Stanza", "[1][w/b]", "Sorcery", "Put a +1/+1 counter on target creature.")
        val rules = "Flying\nWhenever you cast a creature spell, Abigale becomes prepared."
        assertEquals(
            CardLayouts.PREPARE,
            CardLayouts.of(MtgCard(type = "Legendary Creature — Bird Bard", rules = rules, adventure = spell)),
        )
        assertEquals(CardLayouts.ADVENTURE, CardLayouts.of(MtgCard(type = "Creature — Bird", rules = "Flying", adventure = spell)))
        assertEquals(CardLayouts.ADVENTURE, CardLayouts.of(MtgCard(rules = rules, adventure = spell.copy(type = "Sorcery — Adventure"))))
    }

    @Test
    fun `a fuse card's Fuse paragraph comes out of both halves' rules, to print once`() {
        val fuse = "Fuse (You may cast one or both halves of this card from your hand.)"
        val card =
            MtgCard(
                rules = "Destroy target artifact.\n$fuse",
                adventure = Adventure("Tear", "[w]", "Instant", "Destroy target enchantment.\n$fuse"),
            )
        assertEquals(fuse, FuseReminder.of(card))
        assertEquals("Destroy target artifact.", FuseReminder.strip(card.rules))
        assertEquals("Fuse", FuseReminder.of(card.copy(rules = "Destroy target artifact.\nFuse", adventure = null)))
        assertEquals(null, FuseReminder.of(card.copy(rules = "Fused to the spot.", adventure = null)))
    }

    @Test
    fun `a split card whose second spell has aftermath is an aftermath card`() {
        val dawn =
            Adventure("Dawn", "[3][w][w]", "Sorcery", "Aftermath (Cast this spell only from your graveyard. Then exile it.)\nReturn …")
        val dusk = MtgCard(name = "Dusk", type = "Sorcery", rules = "Destroy all creatures with power 3 or greater.", adventure = dawn)
        assertTrue(CardLayouts.isAftermath(dusk))
        assertFalse(CardLayouts.isAftermath(dusk.copy(adventure = dawn.copy(rules = "Return …"))))
        assertFalse(CardLayouts.isAftermath(dusk.copy(type = "Creature — Human", adventure = dawn.copy(type = "Sorcery — Adventure"))))
    }

    @Test
    fun `a Battle type picks the battle layout`() {
        assertEquals(CardLayouts.BATTLE, CardLayouts.of(MtgCard(type = "Battle — Siege")))
        assertEquals(CardLayouts.NORMAL, CardLayouts.of(MtgCard(type = "Creature — Human", rules = "Battle cry")))
    }

    @Test
    fun `a door's rules lose the room's reminder, which the card prints once`() {
        val rules = "When you unlock this door, draw a card.\n${RoomReminder.TEXT}"
        assertEquals("When you unlock this door, draw a card.", RoomReminder.strip(rules))
        assertEquals("Flying", RoomReminder.strip("Flying"))
    }
}
