package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.mtg.model.Adventure
import com.isycat.cardstudio.mtg.model.ArtLayer
import com.isycat.cardstudio.mtg.model.CardElement
import com.isycat.cardstudio.mtg.model.CardInfo
import com.isycat.cardstudio.mtg.model.CardLayouts
import com.isycat.cardstudio.mtg.model.ClassLevels
import com.isycat.cardstudio.mtg.model.Design
import com.isycat.cardstudio.mtg.model.Face
import com.isycat.cardstudio.mtg.model.FaceIcons
import com.isycat.cardstudio.mtg.model.LayerTags
import com.isycat.cardstudio.mtg.model.LoyaltyAbilities
import com.isycat.cardstudio.mtg.model.Misc
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.Rarity
import com.isycat.cardstudio.mtg.model.RoomReminder
import com.isycat.cardstudio.mtg.model.StationThresholds
import com.isycat.cardstudio.mtg.render.frame.AdventureFrames
import com.isycat.cardstudio.mtg.render.frame.AdventureLayout
import com.isycat.cardstudio.mtg.render.frame.AftermathLayout
import com.isycat.cardstudio.mtg.render.frame.BattleFrames
import com.isycat.cardstudio.mtg.render.frame.CaseLayout
import com.isycat.cardstudio.mtg.render.frame.ClassLayout
import com.isycat.cardstudio.mtg.render.frame.EighthFrames
import com.isycat.cardstudio.mtg.render.frame.EighthLayout
import com.isycat.cardstudio.mtg.render.frame.FrameGeometry
import com.isycat.cardstudio.mtg.render.frame.FrameLayer
import com.isycat.cardstudio.mtg.render.frame.M15Layout
import com.isycat.cardstudio.mtg.render.frame.ModalFrames
import com.isycat.cardstudio.mtg.render.frame.ModalLayout
import com.isycat.cardstudio.mtg.render.frame.OriginalFrames
import com.isycat.cardstudio.mtg.render.frame.OriginalLayout
import com.isycat.cardstudio.mtg.render.frame.PlaneswalkerLayout
import com.isycat.cardstudio.mtg.render.frame.RoomFrames
import com.isycat.cardstudio.mtg.render.frame.RoomLayout
import com.isycat.cardstudio.mtg.render.frame.SagaFrames
import com.isycat.cardstudio.mtg.render.frame.SagaLayout
import com.isycat.cardstudio.mtg.render.frame.SeventhFrames
import com.isycat.cardstudio.mtg.render.frame.SeventhLayout
import com.isycat.cardstudio.mtg.render.frame.SplitFrames
import com.isycat.cardstudio.mtg.render.frame.SplitLayout
import com.isycat.cardstudio.mtg.render.frame.SpreeFrames
import com.isycat.cardstudio.mtg.render.frame.StationLayout
import com.isycat.cardstudio.mtg.render.frame.TextBox
import com.isycat.cardstudio.mtg.render.frame.Turn
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PlaneswalkerTest {
    private val square = Surface.makeRasterN32Premul(4, 4).apply { canvas.clear(0xFF808080.toInt()) }.makeImageSnapshot()
    private val pack =
        AssetPack(
            listOf(
                AssetPack.Root { path ->
                    if (path.endsWith(".png")) square.encodeToData(EncodedImageFormat.PNG)?.bytes else null
                },
            ),
        )
    private val text = CardText(pack)
    private val abilities = PlaneswalkerAbilities(pack)

    private val rules =
        """
        +1: Draw a card.
        −2: Return target nonland permanent to its owner's hand, then that player discards a card at random.
        −8: You get an emblem.
        """.trimIndent()

    private fun laid(rules: String = this.rules) =
        abilities.layout(LoyaltyAbilities.of(rules), PlaneswalkerLayout.ABILITY_SIZE, { it }) { text.rules(it.text, "") }

    @Test
    fun `the bands share the ability area from top to bottom, a longer ability's taller`() {
        val bands = laid().bands
        assertEquals(3, bands.size)
        val area = PlaneswalkerLayout.ABILITIES
        assertEquals(area.y, bands.first().top)
        assertEquals(area.bottom, bands.last().bottom, 0.5f)
        bands.zipWithNext().forEach { (a, b) -> assertEquals(a.bottom, b.top) }
        val heights = bands.map { it.bottom - it.top }
        assertTrue(heights[1] > heights[0], "the two-line ability's band is taller: $heights")
    }

    @Test
    fun `every ability is set at one size, smaller when they don't fit at full size`() {
        assertEquals(PlaneswalkerLayout.ABILITY_SIZE, laid().size)
        val long = (1..6).joinToString("\n") { "+$it: Return target nonland permanent to its owner's hand, then draw a card." }
        val small = laid(long)
        assertTrue(small.size < PlaneswalkerLayout.ABILITY_SIZE)
        small.bands.forEach { assertEquals(small.size, it.laid.size) }
    }

    @Test
    fun `each ability's text is centred in its band, right of its badge`() {
        laid().bands.forEach { band ->
            val b = band.laid.bounds!!
            assertTrue(b.top >= band.top && b.bottom <= band.bottom + 1f, "text in its band")
            assertEquals(band.center, (b.top + b.bottom) / 2, band.laid.size * 0.3f)
            assertTrue(b.left >= PlaneswalkerLayout.ABILITY_LEFT)
        }
    }

    @Test
    fun `a planeswalker draws its bands under the frame, and its loyalty in the shield`() {
        val card = MtgCard(name = "Vessa", cost = "[2][u]", type = "Legendary Planeswalker — Vessa", rules = rules, loyalty = "4")
        val parts = CardRenderer(pack).scene(card, ImageSource { square }).parts
        val labels = parts.map { it.label }
        assertTrue(labels.indexOf("Ability bands") < labels.indexOf("Frame"), "$labels")
        assertTrue("Loyalty badges" in labels && "Loyalty costs" in labels, "$labels")
        val loyalty = parts.last { it.element == CardElement.LOYALTY }
        assertTrue(
            PlaneswalkerLayout.LOYALTY.rect.intersect(
                org.jetbrains.skia.Rect(loyalty.bounds.left, loyalty.bounds.top, loyalty.bounds.right, loyalty.bounds.bottom),
            ) !=
                null,
        )
        assertTrue(parts.none { it.element == CardElement.PT })
    }
}

class SagaTest {
    private val square = Surface.makeRasterN32Premul(4, 4).apply { canvas.clear(0xFF808080.toInt()) }.makeImageSnapshot()
    private val pack =
        AssetPack(
            listOf(
                AssetPack.Root { path ->
                    if (path.endsWith(".png")) square.encodeToData(EncodedImageFormat.PNG)?.bytes else null
                },
            ),
        )
    private val text = CardText(pack)

    private val rules =
        """
        (As this Saga enters and after your draw step, add a lore counter. Sacrifice after III.)
        I, II — Draw a card.
        III — Return up to one target creature to its owner's hand, then scry 2.
        """.trimIndent()

    @Test
    fun `chapters share the area under the reminder, each badge centred on its chapter`() {
        val laid =
            SagaText(pack).layout(com.isycat.cardstudio.mtg.model.SagaChapters.of(rules), SagaLayout.CHAPTER_SIZE, { it }) {
                text.rules(it, "")
            }
        assertTrue(laid.intro != null)
        assertEquals(2, laid.bands.size)
        assertEquals(SagaLayout.CHAPTERS.y, laid.bands.first().top)
        assertEquals(SagaLayout.CHAPTERS.bottom, laid.bands.last().bottom, 0.5f)
        assertEquals(listOf("I", "II"), laid.bands.first().numerals)
        assertTrue(laid.bands[1].bottom - laid.bands[1].top > laid.bands[0].bottom - laid.bands[0].top)
    }

    @Test
    fun `a saga creature puts its reminder across the top, its chapters beside the picture and its power and toughness in the box`() {
        val card = MtgCard(name = "Summon", cost = "[3][u]", type = "Enchantment Creature — Saga Elemental", rules = rules, pt = "4/5")
        assertEquals(CardLayouts.SAGA_CREATURE, CardLayouts.of(card))
        val parts = CardRenderer(pack).scene(card, ImageSource { square }).parts
        val intro = parts.single { it.key == "rules:intro" }.bounds
        assertTrue(intro.right > SagaLayout.Creature.ART.x, "the reminder runs across the top: $intro")
        val chapters = parts.single { it.key == "rules" }.bounds
        assertTrue(chapters.top >= SagaLayout.Creature.CHAPTERS.y && chapters.right <= SagaLayout.Creature.ART.x, "$chapters")
        assertTrue(parts.any { it.element == CardElement.PT })
        assertTrue(SagaFrames.layers(card, creature = true).any { it.src == "img/frames/saga/creature/u.png" })
    }

    @Test
    fun `a saga draws its art on the right, its chapters and badges, and no power or toughness box`() {
        val card = MtgCard(name = "Archive", cost = "[2][u]", type = "Enchantment — Saga", rules = rules, pt = "2/2")
        val parts = CardRenderer(pack).scene(card, ImageSource { square }).parts
        val labels = parts.map { it.label }
        assertTrue("Chapter badges" in labels && "Chapters" in labels && "Chapter numerals" in labels && "Reminder" in labels, "$labels")
        assertTrue(parts.none { it.element == CardElement.PT })
    }
}

class TwoSpellsAndTwoFacesTest {
    private val square = Surface.makeRasterN32Premul(4, 4).apply { canvas.clear(0xFF808080.toInt()) }.makeImageSnapshot()
    private val pack =
        AssetPack(
            listOf(
                AssetPack.Root { path ->
                    if (path.endsWith(".png")) square.encodeToData(EncodedImageFormat.PNG)?.bytes else null
                },
            ),
        )
    private val renderer = CardRenderer(pack)

    private val delver =
        MtgCard(
            name = "Delver of Secrets",
            cost = "[blue]",
            type = "Creature — Human Wizard",
            rules = "At the beginning of your upkeep, look at the top card of your library.",
            pt = "1/1",
            back =
            MtgCard(
                name = "Insectile Aberration",
                type = "Creature — Human Insect",
                rules = "Flying",
                pt = "3/2",
                misc = Misc(colorIndicator = "U"),
            ),
        )

    @Test
    fun `an adventurer prints its adventure's name, type and rules on the left page`() {
        val card =
            MtgCard(
                name = "Bonecrusher Giant",
                cost = "[2][red]",
                type = "Creature — Giant",
                rules = "Whenever this becomes the target of a spell, it deals 2 damage to that spell's controller.",
                pt = "4/3",
                adventure = Adventure("Stomp", "[1][red]", "Instant — Adventure", "Stomp deals 2 damage to any target."),
            )
        val parts = renderer.scene(card, ImageSource { square }).parts
        val keys = parts.map { it.key }
        // The test pack has no mana symbols, so neither cost draws.
        assertTrue(listOf("adventure:name", "adventure:type", "adventure:rules").all { it in keys }, "$keys")
        val left = parts.single { it.key == "adventure:rules" }.bounds
        val right = parts.first { it.key == "rules" }.bounds
        assertTrue(left.right <= right.left, "$left $right")
    }

    @Test
    fun `an omen is drawn on the omen frame, its box on the left`() {
        val card =
            MtgCard(
                name = "Dirgur Island Dragon",
                cost = "[5][blue]",
                type = "Creature — Dragon",
                rules = "Flying",
                pt = "4/4",
                adventure = Adventure("Skimming Strike", "[1][blue]", "Instant — Omen", "Tap up to one target creature."),
            )
        val layers = AdventureFrames.layers(card)
        assertTrue(
            layers.any {
                it.src == "img/frames/omen/regular/u.png" && it.masks.first().endsWith("omen/regular/omen.png")
            },
            "$layers",
        )
        val parts = renderer.scene(card, ImageSource { square }).parts
        assertTrue(parts.any { it.label == "Omen name" }, "${parts.map { it.label }}")
        val box = AdventureLayout.OMEN.spellRules
        val omen = parts.single { it.key == "adventure:rules" }.bounds
        assertTrue(omen.top >= box.y - 1 && omen.bottom <= box.bottom + 1 && omen.right <= box.right + 1, "$omen")
    }

    @Test
    fun `a prepared spell is drawn on the prepare frame, its box on the right and the card's rules on the left`() {
        val card =
            MtgCard(
                name = "Campus Composer",
                cost = "[3][blue]",
                type = "Creature — Merfolk Bard",
                rules = "Ward [2]\nThis creature enters prepared.",
                pt = "3/4",
                adventure = Adventure(
                    "Aqueous Aria",
                    "[4][blue]",
                    "Sorcery",
                    "Create a 3/3 blue and red Elemental creature token with flying.",
                ),
            )
        assertEquals(CardLayouts.PREPARE, CardLayouts.of(card))
        val layers = AdventureFrames.layers(card)
        assertTrue(layers.any { it.masks.firstOrNull().orEmpty().endsWith("prepare/regular/prepare.png") }, "$layers")
        assertTrue(layers.any { it.masks.firstOrNull().orEmpty().endsWith("prepare/regular/frame.png") }, "$layers")
        val parts = renderer.scene(card, ImageSource { square }).parts
        assertTrue(parts.any { it.label == "Prepared spell name" }, "${parts.map { it.label }}")
        val spell = parts.single { it.key == "adventure:rules" }.bounds
        val own = parts.single { it.key == "rules" }.bounds
        assertTrue(
            spell.left >= AdventureLayout.PREPARE.spellRules.x - 1 && own.right <= AdventureLayout.PREPARE.rules.right + 1,
            "$spell $own",
        )
        assertTrue(parts.any { it.element == CardElement.PT })
    }

    @Test
    fun `a two-box card's own side is set at most a tenth larger than its spell, and the spell never larger than it`() {
        val (spell, own) = AdventureLayout.sides(70f, 90f)
        assertEquals(70f, spell)
        assertEquals(77f, own, 0.01f)
        assertEquals(AdventureLayout.sides(80f, 84f), 80f to 84f)
        assertEquals(AdventureLayout.sides(90f, 70f), 70f to 70f)
    }

    @Test
    fun `a front face prints its back's power and toughness, and the back its colour indicator`() {
        val front = renderer.scene(delver, ImageSource { square }).parts
        assertTrue(front.any { it.key == "pt:back" }, "${front.map { it.key }}")
        assertTrue(front.none { it.element == CardElement.COLOR_INDICATOR })
        val back = renderer.scene(delver, ImageSource { square }, face = Face.BACK).parts
        assertTrue(back.any { it.element == CardElement.COLOR_INDICATOR }, "${back.map { it.label }}")
        assertTrue(back.none { it.key == "pt:back" })
    }

    private val banner =
        MtgCard(
            design = delver.design.copy(faceIcons = FaceIcons.MODAL),
            name = "Bruce Banner",
            cost = "[blue]",
            type = "Legendary Creature — Human Scientist Hero",
            pt = "1/1",
            back = MtgCard(
                name = "The Incredible Hulk",
                cost = "[2][red][red][green][green]",
                type = "Legendary Creature — Gamma Hero",
                pt = "8/8",
            ),
        )

    @Test
    fun `a modal card is drawn on the modal frames, each face's tab in the other face's colour`() {
        val front = ModalFrames.layers(banner, back = false, other = banner.back!!)
        assertTrue(front.any { it.name == "M Flipside" && it.src == "img/frames/modal/regular/m.png" }, "${front.map { it.name }}")
        assertTrue(front.any { it.name == "U Title" && it.src == "img/frames/modal/regular/u.png" })
        val back = ModalFrames.layers(banner.back!!, back = true, other = banner)
        assertTrue(back.any { it.name == "U Flipside" && it.src == "img/frames/modal/regular/back/u.png" }, "${back.map { it.name }}")
        assertTrue(back.any { it.name.endsWith("Legend Crown") && it.src.startsWith("img/frames/modal/crowns/") })
    }

    @Test
    fun `a modal card's faces each print the other's type and cost in their tab, with no grey power and toughness`() {
        val front = renderer.scene(banner, ImageSource { square }).parts
        val type = front.single { it.key == "flipside:type" }
        val cost = front.single { it.key == "flipside:text" }
        assertTrue(ModalLayout.FLIPSIDE.rect.let { it.left <= type.bounds.left && type.bounds.right < cost.bounds.left })
        assertTrue(front.none { it.key == "pt:back" })
        // The name starts after the face icon's tab.
        assertTrue(front.single { it.element == CardElement.NAME }.bounds.left >= ModalLayout.NAME_LEFT)
        val back = renderer.scene(banner, ImageSource { square }, face = Face.BACK).parts
        assertTrue(back.any { it.key == "flipside:type" } && back.any { it.key == "flipside:text" })
        // The back's name is white, so it prints on White too; the back's tab is black, so it doesn't.
        assertTrue(LayerTags.WHITE in back.single { it.element == CardElement.NAME }.tags)
        assertEquals(listOf(LayerTags.COLOR), back.single { it.key == "flipside:type" }.tags)
    }
}

class StationTest {
    private val square = Surface.makeRasterN32Premul(4, 4).apply { canvas.clear(0xFF808080.toInt()) }.makeImageSnapshot()
    private val pack =
        AssetPack(
            listOf(
                AssetPack.Root { path ->
                    if (path.endsWith(".png")) square.encodeToData(EncodedImageFormat.PNG)?.bytes else null
                },
            ),
        )

    private val craft =
        MtgCard(
            name = "Research Craft",
            cost = "[2][u]",
            type = "Artifact — Spacecraft",
            rules = "Station (Tap another creature you control: Put charge counters equal to its power on this.)\n" +
                "STATION 3+\nWhenever you cast an artifact spell, draw a card.\nSTATION 12+\nFlying",
            pt = "0/8",
        )

    @Test
    fun `two thresholds stack up from the box's bottom, the last one leaving room for the power and toughness`() {
        val laid =
            StationText(pack).layout(StationThresholds.of(craft.rules), StationLayout.TEXT_SIZE, StationLayout.PT_TEXT_RIGHT, { it }) {
                CardText(pack).rules(it, "")
            }
        assertEquals(listOf("3+", "12+"), laid.bands.map { it.badge })
        assertEquals(StationLayout.TEXT_AREA.bottom, laid.bands.last().bottom)
        assertEquals(laid.bands[0].bottom, laid.bands[1].top)
        assertTrue(laid.bands[0].bottom - laid.bands[0].top >= StationLayout.BAND, "${laid.bands[0].top}")
        assertTrue(laid.bands[1].bottom - laid.bands[1].top >= StationLayout.LAST_BAND, "${laid.bands[1].top}")
        assertTrue(laid.intro!!.bounds!!.bottom <= laid.bands[0].top, "${laid.intro.bounds}")
        assertTrue(laid.bands.last().laid.bounds!!.right <= StationLayout.PT_X, "${laid.bands.last().laid.bounds}")
    }

    @Test
    fun `a station shades its bands over the frame, draws its badges and its power and toughness in the last band`() {
        val parts = CardRenderer(pack).scene(craft, ImageSource { square }).parts
        val labels = parts.map { it.label }
        assertTrue(labels.indexOf("Threshold bands") > labels.indexOf("Frame"), "$labels")
        assertTrue("Threshold badges" in labels && "Threshold charges" in labels && "Power/toughness box" in labels, "$labels")
        val pt = parts.single { it.element == CardElement.PT }.bounds
        assertTrue(pt.left >= StationLayout.PT_X && pt.top > StationLayout.TEXT_AREA.y, "$pt")
    }
}

class ClassTest {
    private val square = Surface.makeRasterN32Premul(4, 4).apply { canvas.clear(0xFF808080.toInt()) }.makeImageSnapshot()

    // Grey squares for the frame pack's pictures, and the plugin's own (the section rule).
    private val pack =
        AssetPack(
            listOf(
                AssetPack.Root { path ->
                    if (path.endsWith(".png")) square.encodeToData(EncodedImageFormat.PNG)?.bytes else null
                },
                AssetPack.BUNDLED,
            ),
        )

    private val wizard =
        MtgCard(
            name = "Wizard Class",
            cost = "[u]",
            type = "Enchantment — Class",
            rules = "(Gain the next level as a sorcery to add its ability.)\nYou have no maximum hand size.\n" +
                "[2][u]: Level 2\nWhen this Class becomes level 2, draw two cards.\n" +
                "[4][u]: Level 3\nWhenever you draw a card, put a +1/+1 counter on target creature you control.",
        )

    private fun laid(card: MtgCard, size: Float = ClassLayout.RULES_SIZE): ClassText.Laid {
        val levels = ClassLevels.of(card.rules)
        val reminder = CardText(pack).classReminder(levels.first().text, italicReminders = true, hideReminders = false)
        return ClassText(pack, CardText(pack)).layout(levels, size, { it }, reminder?.first) { i, rules ->
            CardText(pack).rules(if (i == 0 && reminder != null) reminder.second else rules, "")
        }
    }

    @Test
    fun `each level after the first sits under its bar, the levels filling the rules half from top to bottom`() {
        val laid = laid(wizard)
        assertEquals(3, laid.levels.size)
        assertEquals(2, laid.bars.size)
        val area = ClassLayout.RULES
        laid.levels.zipWithNext().zip(laid.bars) { (above, below), bar ->
            assertTrue(above.bounds!!.bottom <= bar.top, "${above.bounds} over ${bar.rect}")
            assertTrue(below.bounds!!.top >= bar.rect.bottom, "${below.bounds} under ${bar.rect}")
        }
        laid.levels.forEach { level ->
            val b = level.bounds!!
            assertTrue(b.top >= area.y && b.bottom <= area.bottom && b.right <= area.right, "$b")
        }
        assertEquals(1, laid.levels.map { it.size }.distinct().size)
        assertEquals(ClassLayout.RULES_SIZE, laid.levels.first().size)
    }

    @Test
    fun `a class's reminder keeps a size of its own, and every level shares the room left over evenly`() {
        val laid = laid(wizard)
        assertEquals(ClassLayout.REMINDER_SIZE, laid.reminder!!.size)
        val spare = laid.levels.map { it.style.box.h - it.height }
        assertTrue(spare.max() - spare.min() < 1f, "$spare")
        assertTrue(laid.levels.first().bounds!!.top > laid.reminder.bounds!!.bottom)
    }

    @Test
    fun `a case with room to spare spreads its sections from the first baseline printed cases have to the last`() {
        val case = MtgCard(
            name = "Case of the Ransacked Lab",
            cost = "[u][u]",
            type = "Enchantment — Case",
            rules = "Instant and sorcery spells you cast cost [1] less to cast.\nTo solve — You've cast four or more " +
                "instant and sorcery spells this turn.\nSolved — Whenever you cast an instant or sorcery spell, draw a card.",
        )
        val rules = CardRenderer(pack).scene(case, ImageSource { square }).parts.first { it.key == CardElement.RULES.id }.bounds
        val s = CaseLayout.RULES_SIZE
        assertTrue(rules.top < CaseLayout.FIRST_BASELINE - s / 2 && rules.top > CaseLayout.FIRST_BASELINE - s, "$rules")
        assertTrue(rules.bottom > CaseLayout.LAST_BASELINE && rules.bottom < CaseLayout.LAST_BASELINE + s / 2, "$rules")
    }

    @Test
    fun `the levels shrink together when they don't fit at full size`() {
        val long = wizard.copy(rules = wizard.rules + " " + "Draw a card, then discard a card. ".repeat(12))
        val laid = laid(long)
        assertEquals(1, laid.levels.map { it.size }.distinct().size)
        assertTrue(laid.levels.first().size < ClassLayout.RULES_SIZE)
        assertTrue(laid.levels.last().bounds!!.bottom <= ClassLayout.RULES.bottom)
    }

    @Test
    fun `a class draws its level bars over the frame, with each bar's cost and level`() {
        val parts = CardRenderer(pack).scene(wizard, ImageSource { square }).parts
        val labels = parts.map { it.label }
        assertTrue(labels.indexOf("Frame") < labels.indexOf("Level bars"), "$labels")
        assertTrue("Levels" in labels && "Level costs" in labels, "$labels")
        val costs = parts.single { it.label == "Level costs" }.bounds
        assertTrue(costs.left >= ClassLayout.RULES.x - 1 && costs.right <= ClassLayout.RULES.right, "$costs")
        assertTrue(parts.none { it.element == CardElement.PT })
    }
}

class SpreeTest {
    private val square = Surface.makeRasterN32Premul(4, 4).apply { canvas.clear(0xFF808080.toInt()) }.makeImageSnapshot()
    private val pack =
        AssetPack(
            listOf(
                AssetPack.Root { path ->
                    if (path.endsWith(".png")) square.encodeToData(EncodedImageFormat.PNG)?.bytes else null
                },
            ),
        )

    @Test
    fun `a spree card is drawn on the spree frame in its colours, and an artifact's on the modern frame's pictures`() {
        val card = MtgCard(
            name = "Three Steps Ahead",
            cost = "[u]",
            type = "Instant",
            rules = "Spree (Choose one or more additional costs.)\n" +
                "+ [1][u] — Counter target spell.\n+ [3] — Draw two cards, then discard a card.",
        )
        val sources = SpreeFrames.layers(card).map { it.src }
        assertTrue(sources.all { it == "img/frames/m15/spree/u.png" || !it.startsWith("img/frames/m15/spree/") }, "$sources")
        assertTrue("img/frames/m15/spree/u.png" in sources)
        val artifact = SpreeFrames.layers(card.copy(cost = "[3]", type = "Artifact")).map { it.src }
        assertTrue("img/frames/m15/new/a.png" in artifact, "$artifact")
        val parts = CardRenderer(pack).scene(card, ImageSource { square }).parts
        assertTrue(parts.any { it.element == CardElement.RULES })
    }
}

class SplitTest {
    private val square = Surface.makeRasterN32Premul(4, 4).apply { canvas.clear(0xFF808080.toInt()) }.makeImageSnapshot()
    private val pack =
        AssetPack(
            listOf(
                AssetPack.Root { path ->
                    if (path.endsWith(".png")) square.encodeToData(EncodedImageFormat.PNG)?.bytes else null
                },
            ),
        )

    private val fireIce =
        MtgCard(
            name = "Fire",
            cost = "[1][r]",
            type = "Instant",
            rules = "Fire deals 2 damage divided as you choose among one or two targets.",
            info = CardInfo(set = "dmr"),
            adventure = Adventure("Ice", "[1][u]", "Instant", "Tap target permanent.\nDraw a card."),
            art = listOf(ArtLayer("fire.png"), ArtLayer("ice.png", rightHalf = true)),
        )

    @Test
    fun `each half is the colour of its own cost, the right half over the left's frame`() {
        val layers = SplitFrames.layers(fireIce)
        assertEquals(listOf("img/frames/m15/split/u.png", "img/frames/m15/split/r.png"), layers.map { it.src })
        assertEquals(listOf("img/frames/m15/split/top.svg"), layers.first().masks)
        assertEquals(1, SplitFrames.layers(fireIce.copy(adventure = fireIce.adventure!!.copy(cost = "[3][r]"))).size)
    }

    @Test
    fun `the halves are set on the card's side, each picture in its own half`() {
        val parts = CardRenderer(pack).scene(fireIce, ImageSource { square }).parts
        val labels = parts.map { it.label }
        listOf(
            "Left half name",
            "Right half name",
            "Left half type line",
            "Right half type line",
            "Left half rules text",
            "Right half rules text",
        )
            .forEach { assertTrue(it in labels, "$it in $labels") }
        // Turned, the left half is the card's bottom and the right half its top.
        val leftName = parts.single { it.label == "Left half name" }.bounds
        val rightName = parts.single { it.label == "Right half name" }.bounds
        assertTrue(leftName.top > SplitLayout.MIDDLE && rightName.bottom < SplitLayout.MIDDLE, "$leftName $rightName")
        assertTrue(leftName.height > leftName.width, "the name runs up the card: $leftName")
        val fire = parts.single { it.key == "art:0" }.bounds
        val ice = parts.single { it.key == "art:1" }.bounds
        assertTrue(fire.top >= SplitLayout.MIDDLE && ice.bottom <= SplitLayout.MIDDLE, "$fire $ice")
        assertTrue(parts.none { it.element == CardElement.PT })
    }

    private val wearTear =
        MtgCard(
            name = "Wear",
            cost = "[1][r]",
            type = "Instant",
            rules = "Destroy target artifact.\nFuse (You may cast one or both halves of this card from your hand.)",
            info = CardInfo(set = "dgm"),
            adventure = Adventure(
                "Tear",
                "[w]",
                "Instant",
                "Destroy target enchantment.\nFuse (You may cast one or both halves of this card from your hand.)",
            ),
        )

    @Test
    fun `a fuse card prints its Fuse paragraph once, in the bar across both halves of the fuse frame`() {
        val layers = SplitFrames.layers(wearTear)
        assertEquals(listOf("img/frames/m15/split/fuse/w.png", "img/frames/m15/split/fuse/r.png"), layers.map { it.src })
        assertEquals(listOf("img/frames/m15/split/fuse/top.png"), layers.first().masks)
        val parts = CardRenderer(pack).scene(wearTear, ImageSource { square }).parts
        val fuse = parts.single { it.label == "Fuse" }.bounds
        // Turned, the bar runs down the card's right edge, past where the halves meet.
        assertTrue(fuse.left > CardSize.WIDTH * 0.85f && fuse.top < SplitLayout.MIDDLE && fuse.bottom > SplitLayout.MIDDLE, "$fuse")
        for (label in listOf("Left half rules text", "Right half rules text")) {
            assertTrue(parts.single { it.label == label }.bounds.right < fuse.left, "$label clear of the Fuse bar")
        }
    }

    private val duskDawn =
        MtgCard(
            name = "Dusk",
            cost = "[2][w][w]",
            type = "Sorcery",
            rules = "Destroy all creatures with power 3 or greater.",
            info = CardInfo(set = "akh", rarity = Rarity.RARE),
            adventure = Adventure(
                "Dawn",
                "[3][w][w]",
                "Sorcery",
                "Aftermath (Cast this spell only from your graveyard. Then exile it.)\n" +
                    "Return all creature cards with power 2 or less from your graveyard to your hand.",
            ),
            art = listOf(ArtLayer("dusk.png", bothHalves = true), ArtLayer("dusk.png", rightHalf = true, bothHalves = true)),
        )

    @Test
    fun `an aftermath card's own spell is upright on top and the second turned to read down the bottom half`() {
        val layers = SplitFrames.layers(duskDawn)
        assertEquals(
            listOf("stamp.png", "aftermath-bar-end-outline.svg", "aftermath-bar-end-bevel.svg", "aftermath-bar-end-trim.svg", "w.png"),
            layers.map { (it.masks.firstOrNull() ?: it.src).substringAfterLast('/') },
            "one colour, and a rare's stamp, with the bottom half's type bar ending above it",
        )
        val uncommon = duskDawn.copy(info = duskDawn.info.copy(rarity = Rarity.UNCOMMON))
        assertEquals(listOf("img/frames/m15/aftermath/w.png"), SplitFrames.layers(uncommon).map { it.src }, "the pack's own bar end")
        val parts = CardRenderer(pack).scene(duskDawn, ImageSource { square }).parts
        val dusk = parts.single { it.label == "Top half name" }.bounds
        val dawn = parts.single { it.label == "Bottom half name" }.bounds
        assertTrue(dusk.bottom < AftermathLayout.MIDDLE && dusk.width > dusk.height, "upright on top: $dusk")
        assertTrue(dawn.top > AftermathLayout.MIDDLE && dawn.height > dawn.width, "down the bottom half: $dawn")
        // The bottom half's title bar is down the card's right edge, its rules down the left.
        val dawnRules = parts.single { it.label == "Bottom half rules text" }.bounds
        assertTrue(dawn.left > CardSize.WIDTH * 0.8f && dawnRules.right < CardSize.WIDTH / 2, "$dawn $dawnRules")
        assertEquals(null, AftermathLayout.BOTTOM.setSymbol, "the top half's set symbol alone")
        val top = parts.single { it.key == "art:0" }.bounds
        val bottom = parts.single { it.key == "art:1" }.bounds
        assertTrue(top.bottom <= AftermathLayout.MIDDLE && bottom.top >= AftermathLayout.MIDDLE, "$top $bottom")
    }

    @Test
    fun `a picture of both halves is cut where their windows meet, as each reads`() {
        val even = SplitLayout.of(fireIce).ownShare
        assertEquals(0.5f, even, 0.001f)
        // The top half's window is wide (1704 by 629), the bottom's tall (573 by 993), turned to read 993 by 573.
        val aftermath = SplitLayout.of(duskDawn).ownShare
        assertEquals((1704f / 629) / (1704f / 629 + 993f / 573), aftermath, 0.01f)
    }
}

class BattleTest {
    private val square = Surface.makeRasterN32Premul(4, 4).apply { canvas.clear(0xFF808080.toInt()) }.makeImageSnapshot()
    private val pack =
        AssetPack(
            listOf(
                AssetPack.Root { path ->
                    if (path.endsWith(".png")) square.encodeToData(EncodedImageFormat.PNG)?.bytes else null
                },
            ),
        )

    private val ikoria =
        MtgCard(
            name = "Invasion of Ikoria",
            cost = "[x][g][g]",
            type = "Battle — Siege",
            rules = "(As a Siege enters, choose an opponent to protect it. You and others can attack it. When it's defeated, exile it, " +
                "then cast it transformed.)\nWhen Invasion of Ikoria enters the battlefield, search your library and/or graveyard " +
                "for a non-Human creature card with mana value X or less and put it onto the battlefield. If you search your " +
                "library this way, shuffle.",
            loyalty = "6",
            info = CardInfo(set = "mom", rarity = Rarity.RARE),
            art = listOf(ArtLayer("ikoria.png")),
            back = MtgCard(name = "Zilortha, Apex of Ikoria", type = "Legendary Creature — Dinosaur", rules = "Reach", pt = "8/8"),
        )

    @Test
    fun `a battle's type line picks the battle frame, every layer of it turned on its side`() {
        assertEquals(CardLayouts.BATTLE, CardLayouts.of(ikoria))
        val all = BattleFrames.layers(ikoria)
        // On top, the far end's patch: on the card as it's printed, moving that end up to where print's frame reaches.
        val patch = all.first()
        assertEquals(BattleFrames.END_SHIFT, assertNotNull(patch.copy).y - assertNotNull(patch.bounds).y)
        val layers = all.drop(1)
        assertTrue(layers.all { it.turn == Turn.UP }, "$layers")
        assertEquals("img/frames/m15/battle/holostamp.png", layers.first().src, "a rare's stamp on top")
        assertEquals("img/frames/m15/battle/g.png", layers.last().src)
        assertTrue(BattleFrames.layers(ikoria.copy(info = CardInfo(set = "mom"))).none { "holostamp" in it.src })
    }

    @Test
    fun `a battle's front is set on its side, its defence in the shield and the back's power and toughness by the rules`() {
        val parts = CardRenderer(pack).scene(ikoria, ImageSource { square }).parts
        fun bounds(key: String) = parts.single { it.key == key }.bounds
        // Turned, the title bar runs up the card's left edge, and the rules box up its right half.
        val name = bounds("name")
        assertTrue(name.right < CardSize.WIDTH * 0.15f && name.height > name.width, "$name")
        assertTrue(bounds("rules").left > CardSize.WIDTH / 2, "${bounds("rules")}")
        // The shield is at the rules box's end: the card's top right corner.
        val defence = bounds("loyalty")
        assertTrue(defence.left > CardSize.WIDTH * 0.85f && defence.bottom < CardSize.HEIGHT * 0.12f, "$defence")
        val backPt = bounds("pt:back")
        assertTrue(backPt.bottom < CardSize.HEIGHT * 0.15f, "$backPt")
        assertTrue(parts.none { it.key == "pt" }, "no power/toughness box of its own")
        // The collector line stays upright along the foot.
        val info = parts.single { it.element == CardElement.INFO }.bounds
        assertTrue(info.top > CardSize.HEIGHT * 0.9f && info.width > info.height, "$info")
    }

    @Test
    fun `the rules lines beside the back face's power and toughness end short of it`() {
        val parts = CardRenderer(pack).scene(ikoria, ImageSource { square }).parts
        val rules = parts.single { it.key == "rules" }.bounds
        val backPt = parts.single { it.key == "pt:back" }.bounds
        // Turned back, the lines run up the card: none beside the power and toughness reaches up to them.
        assertTrue(rules.top < backPt.bottom, "the rules run past the power and toughness: $rules $backPt")
        // And beside the defence shield too: each line ends short of whatever it's beside.
        val asides = listOf(Rect(900f, 150f, 1000f, 210f), Rect(850f, 300f, 1000f, 400f))
        val box = TextBox(Box(0f, 0f, 1000f, 400f), 60f, asides = asides)
        val laid = box.layout(CardText(pack).rules("word ".repeat(80).trim(), ""))
        for (aside in asides) {
            val beside = laid.items.filter { it.ink.top < aside.bottom && it.ink.bottom > aside.top }
            assertTrue(beside.isNotEmpty(), "no line beside $aside")
            beside.forEach { assertTrue(it.ink.right + TextBox.ASIDE_GAP <= aside.left, "${it.ink} beside $aside") }
        }
    }
}

class RoomTest {
    private val square = Surface.makeRasterN32Premul(4, 4).apply { canvas.clear(0xFF808080.toInt()) }.makeImageSnapshot()
    private val pack =
        AssetPack(
            listOf(
                AssetPack.Root { path ->
                    if (path.endsWith(".png")) square.encodeToData(EncodedImageFormat.PNG)?.bytes else null
                },
            ),
        )

    private val pool =
        MtgCard(
            name = "Bottomless Pool",
            cost = "[u]",
            type = "Enchantment — Room",
            rules = "When you unlock this door, return up to one target creature to its owner's hand.\n${RoomReminder.TEXT}",
            adventure = Adventure(
                "Locker Room",
                "[4][u]",
                "Enchantment — Room",
                "Whenever one or more creatures you control deal combat damage to a player, draw a card.",
            ),
        )

    @Test
    fun `a room is set on its side, the left door along the card's bottom half and the right door's along its top`() {
        val parts = CardRenderer(pack).scene(pool, ImageSource { square }).parts
        fun bounds(key: String) = parts.single { it.key == key }.bounds
        val left = bounds("name")
        val right = bounds("adventure:name")
        // A name runs up the card's left edge, so it's taller than it's wide.
        assertTrue(left.right < RoomLayout.TYPE.y && left.height > left.width, "$left")
        assertTrue(left.top > CardSize.HEIGHT / 2 && right.bottom < CardSize.HEIGHT / 2, "$left $right")
        // The type line once and the reminder across both doors, between the picture and the rules boxes.
        val type = parts.single { it.element == CardElement.TYPE }.bounds
        val reminder = bounds("rules:reminder")
        assertTrue(type.center.x in RoomLayout.TYPE.y..RoomLayout.TYPE.bottom && type.top > CardSize.HEIGHT / 2, "$type")
        assertTrue(reminder.left >= type.right && reminder.right <= RoomLayout.LEFT.rules.y, "$reminder")
        assertTrue(bounds("rules").left >= RoomLayout.LEFT.rules.y && bounds("rules").top > CardSize.HEIGHT / 2)
        assertTrue(bounds("adventure:rules").bottom < CardSize.HEIGHT / 2)
    }

    @Test
    fun `the reminder prints once, and not when reminders are left out`() {
        val renderer = CardRenderer(pack)
        assertEquals(1, renderer.scene(pool, ImageSource { square }).parts.count { it.key == "rules:reminder" })
        val hidden = pool.copy(misc = Misc(hideReminders = true))
        assertTrue(renderer.scene(hidden, ImageSource { square }).parts.none { it.key == "rules:reminder" })
    }

    @Test
    fun `each door takes its own cost's colour, and a door without one the other's`() {
        assertEquals("U" to "U", RoomFrames.doors(pool))
        assertEquals("W" to "M", RoomFrames.doors(pool.copy(cost = "[w]", adventure = pool.adventure!!.copy(cost = "[3][u][r]"))))
        assertEquals("R" to "R", RoomFrames.doors(pool.copy(cost = "", adventure = pool.adventure!!.copy(cost = "[4][r]"))))
        assertTrue(RoomFrames.layers(pool).none { "Right door" in it.name })
        assertTrue(RoomFrames.layers(pool.copy(cost = "[w]")).any { "Right door" in it.name })
    }

    @Test
    fun `a room's picture is turned to read with its text, and a wide picture covers the art box`() {
        val placed = ArtPlacer(ArtLayer("wide.png"), 2000f, 800f, RoomLayout.ART, -RoomLayout.QUARTER)
        val b = placed.bounds
        assertEquals(RoomLayout.ART.w, b.width, 1f)
        assertTrue(b.height >= RoomLayout.ART.h, "$b")
    }
}

class EighthTest {
    private val square = Surface.makeRasterN32Premul(4, 4).apply { canvas.clear(0xFF808080.toInt()) }.makeImageSnapshot()
    private val pack =
        AssetPack(
            listOf(
                AssetPack.Root { path ->
                    if (path.endsWith(".png")) square.encodeToData(EncodedImageFormat.PNG)?.bytes else null
                },
            ),
        )

    // A pack with no pictures: every frame piece a scene asks for is listed as missing.
    private val empty = AssetPack(listOf(AssetPack.Root { null }))

    private val serra =
        MtgCard(
            design = Design(frame = Design.FRAME_2003),
            name = "Serra Angel",
            cost = "[3][w][w]",
            type = "Legendary Creature — Angel",
            rules = "Flying\nAttacking doesn't cause Serra Angel to tap.",
            flavor = "Her sword sings more beautifully than any choir.",
            pt = "4/4",
            info = CardInfo(set = "8ed", number = "43/350", rarity = Rarity.RARE, artist = "Greg Staples"),
            art = listOf(ArtLayer("serra.png")),
        )

    @Test
    fun `the 2003 frame has its box, and a crown only when the card asks, never a stamp`() {
        val layers = EighthFrames.layers(serra)
        assertEquals("img/frames/8th/pt/w.png", layers.first().src)
        assertTrue(layers.none { "crowns" in it.src || "Stamp" in it.name }, "$layers")
        assertEquals(listOf("img/frames/8th/pinline.png"), layers[1].masks)
        val crowned = EighthFrames.layers(serra.copy(design = serra.design.copy(legendary = true)))
        assertEquals("img/frames/8th/crowns/w.png", crowned.first().src)
        // A land's tint is named colour first, and the looks have pictures for some pieces only.
        val forest = MtgCard(design = Design(frame = Design.FRAME_2003), type = "Snow Land", rules = "[tap]: Add [g].")
        assertTrue(EighthFrames.layers(forest).any { it.src == "img/frames/8th/snow/gl.png" })
        val eidolon = serra.copy(cost = "[2][g][g]", type = "Enchantment Creature — Spirit")
        assertTrue(EighthFrames.layers(eidolon).any { it.src == "img/frames/8th/nyx/g.png" })
        assertTrue(EighthFrames.layers(eidolon).any { it.src == "img/frames/8th/pt/g.png" })
    }

    @Test
    fun `a normal card is set in the frame's own places, with its small print at the left of its foot`() {
        val parts = CardRenderer(pack).scene(serra, ImageSource { square }).parts
        val art = parts.single { it.key == "art:0" }.bounds
        // The picture covers the frame's art box, centred on it.
        val middle = (art.top + art.bottom) / 2
        assertTrue(art.width >= EighthLayout.ART.w && abs(middle - EighthLayout.ART.centerY) < 1f, "$art")
        val artist = parts.single { it.label == "Artist" }.bounds
        val legal = parts.single { it.label == "Legal line" }.bounds
        assertTrue(artist.top > EighthLayout.RULES.bottom && legal.top > artist.top, "$artist $legal")
        assertTrue(legal.left < EighthLayout.ART.x && legal.right <= EighthLayout.INFO_PT_RIGHT, "$legal")
    }

    @Test
    fun `other layouts and double-faced cards keep their modern frames`() {
        fun pictures(card: MtgCard) = CardRenderer(empty).frameLayers(card).flatMap { listOf(it.src) + it.masks }
        assertTrue(pictures(serra).all { it.startsWith("img/frames/8th/") || it == FrameLayer.BLACK }, "${pictures(serra)}")
        val walker = serra.copy(type = "Legendary Planeswalker — Serra", loyalty = "4", pt = "")
        assertTrue(pictures(walker).none { it.startsWith("img/frames/8th/") }, "${pictures(walker)}")
        val flip = serra.copy(back = MtgCard(name = "Back", type = "Creature — Angel"))
        assertTrue(pictures(flip).none { it.startsWith("img/frames/8th/") }, "${pictures(flip)}")
    }
}

class SeventhTest {
    private val square = Surface.makeRasterN32Premul(4, 4).apply { canvas.clear(0xFF808080.toInt()) }.makeImageSnapshot()
    private val pack =
        AssetPack(
            listOf(
                AssetPack.Root { path ->
                    if (path.endsWith(".png")) square.encodeToData(EncodedImageFormat.PNG)?.bytes else null
                },
            ),
        )

    private val shivan =
        MtgCard(
            design = Design(frame = Design.FRAME_1997),
            name = "Shivan Dragon",
            cost = "[4][r][r]",
            type = "Legendary Creature — Dragon",
            rules = "Flying\n[r]: Shivan Dragon gets +1/+0 until end of turn.",
            pt = "5/5",
            info = CardInfo(set = "7ed", number = "220/350", rarity = Rarity.RARE, artist = "Donato Giancola"),
            art = listOf(ArtLayer("shivan.png")),
        )

    private fun part(card: MtgCard, key: String) =
        CardRenderer(pack).scene(card, ImageSource { square }).parts.single { it.key == key || it.label == key }

    @Test
    fun `the 1997 frame is cut from one picture per colour, with no crown, stamp or power-toughness box`() {
        val layers = SeventhFrames.layers(shivan)
        assertTrue(layers.all { it.src == "img/frames/seventh/regular/r.png" }, "$layers")
        assertEquals(
            listOf("pinline", "rules", "frame", "trim", "border"),
            layers.map { it.masks.single().substringAfterLast('/').removeSuffix(".svg") },
        )
        // A gold card is gold all over; a two-colour land splits its rules box and keeps the land's frame.
        assertTrue(SeventhFrames.layers(shivan.copy(cost = "[r][w]")).all { it.src.endsWith("/m.png") })
        val land = MtgCard(design = Design(frame = Design.FRAME_1997), type = "Land", rules = "[tap]: Add [r] or [g].")
        val pieces = SeventhFrames.layers(land).map { it.name }
        assertEquals(listOf("L Pinline", "GL Rules", "RL Rules", "L Frame", "L Trim", "L Border"), pieces)
    }

    @Test
    fun `its name, type and numbers are white on the frame, but black on the white frame`() {
        val g = FrameGeometry.SEVENTH
        val name = part(shivan, "name")
        assertTrue(abs(name.bounds.left - g.name.x) < 2f && name.bounds.bottom <= g.name.bottom + 10f, "${name.bounds}")
        // White text needs the white ink; black text keeps off it.
        assertTrue(LayerTags.WHITE in name.tags, "${name.tags}")
        val serra = shivan.copy(name = "Serra Angel", cost = "[3][w][w]", pt = "4/4")
        assertFalse(LayerTags.WHITE in part(serra, "name").tags)
        assertFalse(LayerTags.WHITE in part(serra, "pt").tags)
    }

    @Test
    fun `its small print is centred under the rules box, clear of the power and toughness`() {
        val artist = part(shivan, "Artist").bounds
        val legal = part(shivan, "Legal line").bounds
        assertTrue(artist.top > SeventhLayout.RULES.bottom && legal.top > artist.top, "$artist $legal")
        assertEquals(CardSize.WIDTH / 2, (artist.left + artist.right) / 2, 2f)
        assertTrue(legal.right <= SeventhLayout.INFO_PT_RIGHT, "$legal")
    }
}

class OriginalTest {
    private val square = Surface.makeRasterN32Premul(4, 4).apply { canvas.clear(0xFF808080.toInt()) }.makeImageSnapshot()
    private val asked = mutableListOf<String>()
    private val pack =
        AssetPack(
            listOf(
                AssetPack.Root { path ->
                    asked += path
                    if (path.endsWith(".png")) square.encodeToData(EncodedImageFormat.PNG)?.bytes else null
                },
            ),
        )

    private val bolt =
        MtgCard(
            design = Design(frame = Design.FRAME_1993),
            name = "Lightning Bolt",
            cost = "[r]",
            type = "Instant",
            rules = "Lightning Bolt does 3 damage to one target.",
            info = CardInfo(set = "lea", rarity = Rarity.COMMON, artist = "Christopher Rush"),
            art = listOf(ArtLayer("bolt.png")),
        )

    private fun scene(card: MtgCard) = CardRenderer(pack).scene(card, ImageSource { square })

    @Test
    fun `the 1993 frame is one picture per colour, ringed in both colours for a dual land`() {
        assertEquals(listOf("img/frames/old/abu/r.png"), OriginalFrames.layers(bolt).map { it.src })
        val land = MtgCard(design = Design(frame = Design.FRAME_1993), type = "Land", rules = "[tap]: Add [r] or [u].")
        val dual = OriginalFrames.layers(land)
        assertEquals(listOf("img/frames/old/abu/rl.png", "img/frames/old/abu/ul.png"), dual.map { it.src })
        assertEquals(listOf("img/frames/old/abu/dualLand.png"), dual.first().masks)
        val gold = OriginalFrames.layers(bolt.copy(cost = "[r][w]"))
        assertEquals(listOf("img/frames/old/fourth/borderBlack.png", "img/frames/old/fourth/m.png"), gold.map { it.src })
    }

    @Test
    fun `its cost takes the old painted symbols, and the first core sets print no set symbol or legal line`() {
        val parts = scene(bolt).parts
        assertTrue("img/manaSymbols/old/oldr.svg" in asked, "$asked")
        assertTrue(parts.none { it.element == CardElement.SET }, "${parts.map { it.key }}")
        assertTrue(parts.none { it.label == "Legal line" })
        val artist = parts.single { it.label == "Artist" }.bounds
        assertTrue(artist.left < OriginalLayout.RULES.x && artist.top > OriginalLayout.RULES.bottom, "$artist")
        // The name is grey on the red frame, so it needs the white ink.
        assertTrue(LayerTags.WHITE in parts.single { it.key == "name" }.tags)
    }
}

class BasicLandTest {
    private val square = Surface.makeRasterN32Premul(4, 4).apply { canvas.clear(0xFF808080.toInt()) }.makeImageSnapshot()
    private val pack =
        AssetPack(
            listOf(
                AssetPack.Root { path ->
                    if (path.endsWith(".png")) square.encodeToData(EncodedImageFormat.PNG)?.bytes else null
                },
            ),
        )

    private val forest =
        MtgCard(
            name = "Forest",
            type = "Basic Land — Forest",
            rules = "([tap]: Add [g].)",
            info = CardInfo(set = "fdn", rarity = Rarity.LAND, artist = "Alayna Danner"),
        )

    private fun parts(card: MtgCard) = CardRenderer(pack).scene(card, ImageSource { square }).parts

    @Test
    fun `a basic land shows its big mana symbol in the rules box instead of its reminder text`() {
        val symbol = parts(forest).single { it.element == CardElement.RULES }
        assertEquals("Mana symbol", symbol.label)
        assertEquals(M15Layout.LAND_SYMBOL.centerX, symbol.bounds.center.x, 1f)
        assertEquals(M15Layout.LAND_SYMBOL.centerY, symbol.bounds.center.y, 1f)
        assertTrue(LayerTags.WHITE in symbol.tags)
        // With no rules at all it's the same.
        assertEquals("Mana symbol", parts(forest.copy(rules = "")).single { it.element == CardElement.RULES }.label)
    }

    @Test
    fun `other text, flavour text, an older frame or the card's own choice keep the text`() {
        val text = forest.copy(rules = "[tap]: Add [g].")
        val cards = listOf(
            text,
            forest.copy(flavor = "Where the wild things grow."),
            forest.copy(design = Design(frame = Design.FRAME_2003)),
            forest.copy(misc = Misc(landSymbol = false)),
            forest.copy(type = "Land — Forest"),
        )
        cards.forEach { card -> assertTrue(parts(card).none { it.label == "Mana symbol" }, card.toString()) }
    }
}
