package com.isycat.cardstudio.mtg.model.importers

import com.isycat.cardstudio.mtg.model.Adventure
import com.isycat.cardstudio.mtg.model.CardLayouts
import com.isycat.cardstudio.mtg.model.Design
import com.isycat.cardstudio.mtg.model.Face
import com.isycat.cardstudio.mtg.model.FaceIcons
import com.isycat.cardstudio.mtg.model.Flipside
import com.isycat.cardstudio.mtg.model.FrameColors
import com.isycat.cardstudio.mtg.model.Labels
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.Rarity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CardImportersTest {
    private val scryfall =
        """
        {"object":"card","name":"Sheoldred, the Apocalypse","lang":"en","layout":"normal",
         "image_uris":{"art_crop":"https://cards.scryfall.io/art_crop/front/d/6/d67be074.jpg"},
         "mana_cost":"{2}{B}{B}","type_line":"Legendary Creature — Phyrexian Praetor",
         "oracle_text":"Deathtouch\nWhenever you draw a card, you gain 2 life.\nWhenever an opponent draws a card, they lose 2 life.",
         "power":"4","toughness":"5","colors":["B"],"frame_effects":["legendary"],"security_stamp":"oval",
         "set":"dmu","collector_number":"107","rarity":"mythic","artist":"Chris Rahn",
         "flavor_text":"\"Life is a series of losses.\""}
        """.trimIndent()

    @Test
    fun `a Scryfall card comes in whole`() {
        val imported = CardImporters.import(scryfall)
        val card = imported.card
        assertEquals("Scryfall", imported.siteName)
        assertEquals("Sheoldred, the Apocalypse", card.name)
        assertEquals("[2][black][black]", card.cost)
        assertEquals("Legendary Creature — Phyrexian Praetor", card.type)
        assertTrue(card.rules.startsWith("Deathtouch\nWhenever you draw"))
        assertEquals("4/5", card.pt)
        assertEquals("DMU", card.info.set)
        // Before March of the Machine, cards printed their number out of the set's total.
        assertEquals("107/281", card.info.number)
        assertEquals(Rarity.MYTHIC, card.info.rarity)
        assertEquals("Chris Rahn", card.info.artist)
        assertEquals("https://cards.scryfall.io/art_crop/front/d/6/d67be074.jpg", card.art.single().source)
        // Its colours are its cost's, and a mythic's stamp is the design's own.
        assertNull(card.design.colors)
        assertNull(card.misc.stamp)
    }

    @Test
    fun `a Scryfall card's legal line has its own year, and its number is printed as its set printed it`() {
        fun card(released: String, number: String, set: String = "dsk") = CardImporters.import(
            """{"object":"card","name":"X","type_line":"Instant","set":"$set","rarity":"rare",
               "collector_number":"$number","released_at":"$released"}""",
        ).card
        val recent = card("2024-09-27", "136")
        assertEquals("0136", recent.info.number)
        assertEquals("™ & © 2024 Wizards of the Coast", recent.misc.labels.legal)
        // The day it came out is kept, for the print's colours.
        assertEquals("2024-09-27", recent.info.released)
        assertEquals("12a", card("2024-09-27", "12a").info.number)
        // Before March of the Machine, cards printed their number out of the set's total.
        assertEquals("0001", card("2023-04-21", "1", "mom").info.number)
        assertEquals("023/271", card("2023-02-10", "23", "one").info.number)
        assertEquals("107/281", card("2022-09-09", "107", "dmu").info.number)
        assertEquals("7", card("2022-09-09", "7", "xyz").info.number)
    }

    @Test
    fun `promo, story spotlight and Universes Beyond cards bring their labels, licence line and stamp`() {
        fun card(extra: String, set: String = "fra", released: String = "2026-10-02") = CardImporters.import(
            """{"object":"card","name":"X","type_line":"Instant","set":"$set","rarity":"uncommon",
               "collector_number":"432","released_at":"$released",$extra}""",
        ).card
        val promo = card("\"promo_types\":[\"promopack\"],\"security_stamp\":\"oval\"")
        assertEquals("P", promo.info.rarityText)
        assertEquals("Promo Pack", promo.misc.note)
        assertEquals("Story Spotlight", card("\"story_spotlight\":true", "mkm", "2024-02-09").misc.note)
        assertEquals("", card("\"story_spotlight\":true", "eld", "2019-10-04").misc.note)
        val fin = card("\"promo_types\":[\"universesbeyond\",\"ffvii\"],\"security_stamp\":\"triangle\"", "fin", "2025-06-13")
        assertEquals("FFVII", fin.misc.note)
        assertEquals("FF© SQUARE ENIX", fin.misc.labels.licence)
        assertEquals("triangle", fin.misc.stamp)
        assertEquals("©2025 Viacom.", card("\"promo_types\":[\"universesbeyond\"]", "tla", "2025-11-21").misc.labels.licence)
        assertEquals("© MEE", card("\"security_stamp\":\"triangle\"", "ltr", "2023-06-23").misc.labels.licence)
        assertEquals("", promo.misc.labels.licence)
    }

    @Test
    fun `a card printed on the 2003 frame comes in on it, with the frame's legal line and a later legend's crown`() {
        fun card(set: String, setType: String, released: String, effects: String = "") = CardImporters.import(
            """{"object":"card","name":"X","type_line":"Legendary Creature — Angel","set":"$set","set_type":"$setType",
               "rarity":"rare","collector_number":"43","released_at":"$released","frame":"2003",
               "frame_effects":[$effects]}""",
        ).card
        val core = card("8ed", "core", "2003-07-28")
        assertEquals(Design.FRAME_2003, core.design.frame)
        assertNull(core.design.legendary)
        assertEquals("™ & © 1993–2003 Wizards of the Coast, Inc.", core.misc.labels.legal)
        assertEquals("43/350", core.info.number)
        val legend = card("lrw", "expansion", "2007-10-12", "\"legendary\"")
        assertEquals(true, legend.design.legendary)
        assertEquals("™ & © 2007 Wizards of the Coast, Inc.", legend.misc.labels.legal)
        // From 2009 the company was an LLC; the core sets kept the years since 1993.
        assertEquals("™ & © 1993–2009 Wizards of the Coast LLC", card("m10", "core", "2009-07-17").misc.labels.legal)
        assertEquals("™ & © 2010 Wizards of the Coast LLC", card("roe", "expansion", "2010-04-23").misc.labels.legal)
        // A modern card stays on the modern frame, with its own legal line.
        assertEquals(Design.DEFAULT_FRAME, CardImporters.import(scryfall).card.design.frame)
    }

    @Test
    fun `a card printed on the 1997 frame comes in on it, with the older frames' legal line and no crown`() {
        val card = CardImporters.import(
            """{"object":"card","name":"Serra Angel","type_line":"Creature — Angel","set":"7ed","set_type":"core",
               "rarity":"uncommon","collector_number":"43","released_at":"2001-04-11","frame":"1997",
               "frame_effects":["legendary"]}""",
        ).card
        assertEquals(Design.FRAME_1997, card.design.frame)
        assertNull(card.design.legendary)
        assertEquals("™ & © 1993–2001 Wizards of the Coast, Inc.", card.misc.labels.legal)
        assertEquals(Labels.OLDER_LEGAL, Labels.legalOf(Design.FRAME_1997))
    }

    @Test
    fun `a card printed on the 1993 frame comes in on it, with no legal line`() {
        val card = CardImporters.import(
            """{"object":"card","name":"Black Lotus","type_line":"Artifact","set":"lea","set_type":"core",
               "rarity":"rare","collector_number":"232","released_at":"1993-08-05","frame":"1993"}""",
        ).card
        assertEquals(Design.FRAME_1993, card.design.frame)
        assertNull(card.misc.labels.legal)
        assertEquals("", Labels.legalOf(Design.FRAME_1993))
    }

    @Test
    fun `a Scryfall card's symbols are written the editor's way`() {
        val card = CardImporters.import(
            """{"object":"card","name":"Llanowar Elves","mana_cost":"{G}","type_line":"Creature — Elf Druid",
               "oracle_text":"{T}: Add {G}.","power":"1","toughness":"1","colors":["G"],"set":"fdn","rarity":"common"}""",
        ).card
        assertEquals("[green]", card.cost)
        assertEquals("[tap]: Add [green].", card.rules)
    }

    @Test
    fun `a web card maker's codes are cleaned and its flavour split off`() {
        val saved =
            """
            [{"key":"Bolt","data":{"frames":[
                {"name":"Red Frame","src":"/img/frames/m15/new/r.png","masks":[{"src":"/img/frames/m15/new/pinline.png","name":"Pinline"}]}],
              "text":{"title":{"text":"Lightning Bolt"},"mana":{"text":"{r}"},"type":{"text":"Instant"},
                      "rules":{"text":"{cardname} deals 3 damage to any target.{flavor}The sparkmage shrieked,{lns}{i}calling on the rage.{/i}"},
                      "pt":{"text":""}},
              "infoSet":"m10","infoNumber":"146","infoRarity":"C","infoArtist":"Christopher Moeller",
              "artSource":"https://example.com/bolt.jpg","artX":0.1,"artY":0.1,"artZoom":1,
              "setSymbolSource":"/img/setSymbols/official/m10-c.svg","watermarkSource":"/img/watermarks/guild-izzet.svg"}}]
            """.trimIndent()
        val imported = CardImporters.import(saved)
        val card = imported.card
        assertEquals("Card Conjurer", imported.siteName)
        assertEquals("Lightning Bolt", card.name)
        assertEquals("[red]", card.cost)
        assertEquals("Lightning Bolt deals 3 damage to any target.", card.rules)
        assertEquals("The sparkmage shrieked,\ncalling on the rage.", card.flavor)
        assertEquals("M10", card.info.set)
        assertNull(card.misc.setSymbol)
        assertEquals("izzet", card.misc.watermark)
        assertNull(card.design.colors)
        assertEquals("https://example.com/bolt.jpg", card.art.single().source)
    }

    @Test
    fun `a card's copied text comes in`() {
        val card = CardImporters.import("Llanowar Elves {G}\nCreature — Elf Druid\n{T}: Add {G}.\n1/1").card
        assertEquals("Llanowar Elves", card.name)
        assertEquals("[green]", card.cost)
        assertEquals("Creature — Elf Druid", card.type)
        assertEquals("[tap]: Add [green].", card.rules)
        assertEquals("1/1", card.pt)
    }

    @Test
    fun `ordinary text isn't taken for a card`() {
        assertFalse(CardImporters.canImport("Hello there\nhow are you"))
        assertFalse(CardImporters.canImport("""{"name":"not a card"}"""))
        assertTrue(CardImporters.canImport("Opt {U}\nInstant\nScry 1.\nDraw a card."))
    }

    @Test
    fun `a transforming card comes in with its back face, and its face icons`() {
        val delver =
            """
            {"object":"card","name":"Delver of Secrets // Insectile Aberration","lang":"en","layout":"transform",
             "frame_effects":["sunmoondfc"],"set":"isd","collector_number":"51","rarity":"common","colors":["U"],
             "card_faces":[
              {"name":"Delver of Secrets","mana_cost":"{U}","type_line":"Creature — Human Wizard",
               "oracle_text":"At the beginning of your upkeep, look at the top card of your library.","power":"1","toughness":"1",
               "colors":["U"],"image_uris":{"art_crop":"https://cards.scryfall.io/art_crop/front/1.jpg"}},
              {"name":"Insectile Aberration","mana_cost":"","type_line":"Creature — Human Insect","oracle_text":"Flying",
               "power":"3","toughness":"2","colors":["U"],"color_indicator":["U"],
               "image_uris":{"art_crop":"https://cards.scryfall.io/art_crop/back/1.jpg"}}]}
            """.trimIndent()
        val imported = CardImporters.import(delver)
        val card = imported.card
        assertEquals("Scryfall", imported.siteName)
        assertEquals("Delver of Secrets", card.name)
        assertEquals("1/1", card.pt)
        assertEquals(FaceIcons.SUN_MOON, card.design.faceIcons)
        assertEquals("https://cards.scryfall.io/art_crop/front/1.jpg", card.art.single().source)
        val back = assertNotNull(card.back)
        assertEquals("Insectile Aberration", back.name)
        assertEquals("", back.cost)
        assertEquals("3/2", back.pt)
        assertEquals("U", back.misc.colorIndicator)
        // No cost to colour it: its colour indicator does.
        assertNull(back.design.colors)
        assertEquals("U", FrameColors.colorsOf(back))
        assertEquals("https://cards.scryfall.io/art_crop/back/1.jpg", back.art.single().source)
        assertEquals(back, card.face(Face.BACK))
    }

    @Test
    fun `a double-faced card's holo stamp is on its front only, as printed`() {
        val sephiroth =
            """
            {"object":"card","name":"Sephiroth, Fabled SOLDIER // Sephiroth, One-Winged Angel","lang":"en","layout":"transform",
             "set":"fin","collector_number":"115","rarity":"mythic","security_stamp":"triangle","colors":["B"],
             "card_faces":[
              {"name":"Sephiroth, Fabled SOLDIER","mana_cost":"{2}{B}","type_line":"Legendary Creature — Human Avatar Soldier",
               "oracle_text":"","power":"3","toughness":"3","colors":["B"]},
              {"name":"Sephiroth, One-Winged Angel","mana_cost":"","type_line":"Legendary Creature — Angel Nightmare Avatar",
               "oracle_text":"Flying","power":"5","toughness":"5","colors":["B"],"color_indicator":["B"]}]}
            """.trimIndent()
        val card = CardImporters.import(sephiroth).card
        assertEquals("triangle", card.misc.stamp)
        assertNull(assertNotNull(card.back).misc.stamp)
    }

    @Test
    fun `a modal card comes in with its back face, on the modal frames`() {
        val banner =
            """
            {"object":"card","name":"Bruce Banner // The Incredible Hulk","lang":"en","layout":"modal_dfc",
             "frame_effects":["legendary"],"set":"msh","collector_number":"49","rarity":"mythic",
             "card_faces":[
              {"name":"Bruce Banner","mana_cost":"{U}","type_line":"Legendary Creature — Human Scientist Hero",
               "oracle_text":"Draw a card.","power":"1","toughness":"1","colors":["U"]},
              {"name":"The Incredible Hulk","mana_cost":"{2}{R}{R}{G}{G}","type_line":"Legendary Creature — Gamma Berserker Hero",
               "oracle_text":"Trample","power":"8","toughness":"8","colors":["R","G"]}]}
            """.trimIndent()
        val card = CardImporters.import(banner).card
        assertEquals(FaceIcons.MODAL, card.design.faceIcons)
        assertTrue(FaceIcons.isModal(card))
        assertEquals("Bruce Banner", card.name)
        val back = assertNotNull(card.back)
        assertEquals("[2][red][red][green][green]", back.cost)
        assertEquals("8/8 Creature", Flipside.typeOf(back))
        assertEquals("[2][red][red][green][green]", Flipside.textOf(back))
        assertEquals("1/1 Creature", Flipside.typeOf(card))
    }

    @Test
    fun `a modal card's land face shows its mana ability in the other face's tab`() {
        val land = MtgCard(type = "Land", rules = "As this land enters, you may pay 3 life.\n[tap]: Add [white].")
        assertEquals("Land", Flipside.typeOf(land))
        assertEquals("[tap]: Add [white].", Flipside.textOf(land))
        assertEquals("Sorcery", Flipside.typeOf(MtgCard(type = "Sorcery", cost = "[x][red][red]")))
    }

    @Test
    fun `an adventurer comes in with its adventure on the left page`() {
        val giant =
            """
            {"object":"card","name":"Bonecrusher Giant // Stomp","lang":"en","layout":"adventure","mana_cost":"{2}{R} // {1}{R}",
             "type_line":"Creature — Giant // Instant — Adventure","power":"4","toughness":"3","colors":["R"],
             "set":"eld","collector_number":"115","rarity":"rare",
             "image_uris":{"art_crop":"https://cards.scryfall.io/art_crop/front/2.jpg"},
             "card_faces":[
              {"name":"Bonecrusher Giant","mana_cost":"{2}{R}","type_line":"Creature — Giant",
               "oracle_text":"Whenever Bonecrusher Giant becomes the target of a spell, it deals 2 damage to that spell's controller."},
              {"name":"Stomp","mana_cost":"{1}{R}","type_line":"Instant — Adventure",
               "oracle_text":"Damage can't be prevented this turn. Stomp deals 2 damage to any target."}]}
            """.trimIndent()
        val card = CardImporters.import(giant).card
        assertEquals("Bonecrusher Giant", card.name)
        assertEquals("[2][red]", card.cost)
        assertEquals("Creature — Giant", card.type)
        assertEquals("4/3", card.pt)
        assertEquals(
            Adventure(
                "Stomp",
                "[1][red]",
                "Instant — Adventure",
                "Damage can't be prevented this turn. Stomp deals 2 damage to any target.",
            ),
            card.adventure,
        )
        assertNull(card.back)
        assertEquals(CardLayouts.ADVENTURE, CardLayouts.of(card))
    }

    @Test
    fun `a prepare card comes in with its spell as its second spell, on the prepare frame`() {
        val composer =
            """
            {"object":"card","name":"Campus Composer // Aqueous Aria","lang":"en","layout":"prepare","mana_cost":"{3}{U} // {4}{U}",
             "type_line":"Creature — Merfolk Bard // Sorcery","power":"3","toughness":"4","colors":["U"],
             "set":"sos","collector_number":"40","rarity":"uncommon",
             "image_uris":{"art_crop":"https://cards.scryfall.io/art_crop/front/5.jpg"},
             "card_faces":[
              {"name":"Campus Composer","mana_cost":"{3}{U}","type_line":"Creature — Merfolk Bard",
               "oracle_text":"Ward {2}\nThis creature enters prepared. (While it's prepared, you may cast a copy of its spell. Doing so unprepares it.)"},
              {"name":"Aqueous Aria","mana_cost":"{4}{U}","type_line":"Sorcery",
               "oracle_text":"Create a 3/3 blue and red Elemental creature token with flying."}]}
            """.trimIndent()
        val card = CardImporters.import(composer).card
        assertEquals("Campus Composer", card.name)
        assertEquals("3/4", card.pt)
        assertEquals("Aqueous Aria", card.adventure?.name)
        assertEquals(CardLayouts.PREPARE, CardLayouts.of(card))
        assertNull(card.design.layout)
    }

    @Test
    fun `a room comes in with its right door as its second spell, and the reminder left to the frame`() {
        val reminder = "(You may cast either half. That door unlocks on the battlefield. As a sorcery, you may pay the mana " +
            "cost of a locked door to unlock it.)"
        val pool =
            """
            {"object":"card","name":"Bottomless Pool // Locker Room","lang":"en","layout":"split","mana_cost":"{U} // {4}{U}",
             "type_line":"Enchantment — Room // Enchantment — Room","colors":["U"],
             "set":"dsk","collector_number":"43","rarity":"uncommon",
             "image_uris":{"art_crop":"https://cards.scryfall.io/art_crop/front/4.jpg"},
             "card_faces":[
              {"name":"Bottomless Pool","mana_cost":"{U}","type_line":"Enchantment — Room",
               "oracle_text":"When you unlock this door, return up to one target creature to its owner's hand.\n$reminder"},
              {"name":"Locker Room","mana_cost":"{4}{U}","type_line":"Enchantment — Room",
               "oracle_text":"Whenever one or more creatures you control deal combat damage to a player, draw a card.\n$reminder"}]}
            """.trimIndent()
        val card = CardImporters.import(pool).card
        assertEquals("Bottomless Pool", card.name)
        assertEquals("[blue]", card.cost)
        assertEquals("Enchantment — Room", card.type)
        assertEquals("When you unlock this door, return up to one target creature to its owner's hand.", card.rules)
        assertEquals(
            Adventure(
                "Locker Room",
                "[4][blue]",
                "Enchantment — Room",
                "Whenever one or more creatures you control deal combat damage to a player, draw a card.",
            ),
            card.adventure,
        )
        assertEquals(CardLayouts.ROOM, CardLayouts.of(card))
        assertEquals(1, card.art.size)
    }

    @Test
    fun `a split card comes in with its right half as its second spell, on the split frame`() {
        val fireIce =
            """
            {"object":"card","name":"Fire // Ice","lang":"en","layout":"split","mana_cost":"{1}{R} // {1}{U}",
             "type_line":"Instant // Instant","colors":["R","U"],
             "set":"dmr","collector_number":"215","rarity":"uncommon",
             "image_uris":{"art_crop":"https://cards.scryfall.io/art_crop/front/f.jpg"},
             "card_faces":[
              {"name":"Fire","mana_cost":"{1}{R}","type_line":"Instant",
               "oracle_text":"Fire deals 2 damage divided as you choose among one or two targets."},
              {"name":"Ice","mana_cost":"{1}{U}","type_line":"Instant",
               "oracle_text":"Tap target permanent.\nDraw a card."}]}
            """.trimIndent()
        val card = CardImporters.import(fireIce).card
        assertEquals("Fire", card.name)
        assertEquals("[1][red]", card.cost)
        assertEquals("Instant", card.type)
        assertEquals(Adventure("Ice", "[1][blue]", "Instant", "Tap target permanent.\nDraw a card."), card.adventure)
        assertEquals(CardLayouts.SPLIT, CardLayouts.of(card))
        assertNull(card.design.layout)
    }

    @Test
    fun `a battle comes in with its defence, which it prints in its shield as a planeswalker's loyalty`() {
        val ikoria =
            """
            {"object":"card","name":"Invasion of Ikoria // Zilortha, Apex of Ikoria","lang":"en","layout":"transform",
             "set":"mom","collector_number":"190","rarity":"rare",
             "card_faces":[
              {"name":"Invasion of Ikoria","mana_cost":"{X}{G}{G}","type_line":"Battle — Siege","oracle_text":"Reach","defense":"6",
               "colors":["G"]},
              {"name":"Zilortha, Apex of Ikoria","mana_cost":"","type_line":"Legendary Creature — Dinosaur","oracle_text":"Reach",
               "power":"8","toughness":"8","colors":["G"],"color_indicator":["G"]}]}
            """.trimIndent()
        val card = CardImporters.import(ikoria).card
        assertEquals("6", card.loyalty)
        assertEquals(CardLayouts.BATTLE, CardLayouts.of(card))
        assertEquals("8/8", assertNotNull(card.back).pt)
        assertEquals("", assertNotNull(card.back).loyalty)
    }
}
