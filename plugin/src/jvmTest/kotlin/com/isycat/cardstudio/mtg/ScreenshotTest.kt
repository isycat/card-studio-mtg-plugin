package com.isycat.cardstudio.mtg

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.runSkikoComposeUiTest
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.Density
import com.isycat.cardstudio.kit.desktop.GeneratorMicroApp
import com.isycat.cardstudio.kit.desktop.asGeneratorHost
import com.isycat.cardstudio.kit.dev.DevHost
import com.isycat.cardstudio.kit.dev.DevShell
import com.isycat.cardstudio.kit.dev.DevTheme
import com.isycat.cardstudio.kit.ui.PREVIEW_TAG
import com.isycat.cardstudio.kit.ui.rect
import com.isycat.cardstudio.mtg.model.Adventure
import com.isycat.cardstudio.mtg.model.ArtLayer
import com.isycat.cardstudio.mtg.model.CardCodec
import com.isycat.cardstudio.mtg.model.CardInfo
import com.isycat.cardstudio.mtg.model.Design
import com.isycat.cardstudio.mtg.model.Face
import com.isycat.cardstudio.mtg.model.FaceIcons
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.Rarity
import com.isycat.cardstudio.mtg.plugin.EditorSession
import com.isycat.cardstudio.mtg.plugin.MtgGenerator
import com.isycat.cardstudio.mtg.ui.Sections
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.jupiter.api.Tag
import java.awt.AlphaComposite
import java.awt.Color
import java.awt.GradientPaint
import java.awt.RadialGradientPaint
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.random.Random
import kotlin.test.Test

/**
 * Renders the editor's screens into `build/screenshots`, inside the stand-in for cardSTUDIO, for reviewing how a
 * change looks. Run with `gradlew :plugin:screenshots` (with `MTG_ASSETS` naming the frame pack); the normal test run
 * skips these.
 */
@Tag("screenshots")
@OptIn(ExperimentalTestApi::class)
class ScreenshotTest {
    private val out = File(System.getProperty("mtg.screenshotsDir") ?: "build/screenshots").apply { mkdirs() }

    /** A fresh editor in a folder of its own, with three cards saved in it to open. */
    class Scene {
        val dir: File = Files.createTempDirectory("mtg-shots").toFile()
        val host = DevHost(File(dir, "config"))
        val session = EditorSession(host.asGeneratorHost(), scope = CoroutineScope(Dispatchers.Unconfined))
        val app = GeneratorMicroApp(MtgGenerator { session })
        val editor get() = session.editor
        val cards = File(dir, "Cards").apply { mkdirs() }
        val elves = File(cards, "Llanowar Elves.mtgcard")
        val archivist = File(cards, "Isycat, Ink Archivist.mtgcard")
        val strike = File(cards, "Lightning Strike.mtgcard")

        init {
            Art.write(File(cards, "forest.png"), Art.FOREST)
            Art.write(File(cards, "study.png"), Art.COSMIC)
            Art.write(File(cards, "storm.png"), Art.WARM)
            CardCodec.write(Cards.elves(File(cards, "forest.png")), elves)
            CardCodec.write(Cards.archivist(File(cards, "study.png")), archivist)
            CardCodec.write(Cards.strike(File(cards, "storm.png")), strike)
        }

        fun open(file: File) = check(editor.open(file).isSuccess) { "Couldn't open $file" }
    }

    private fun shoot(
        name: String,
        widthDp: Int = 1400,
        heightDp: Int = 900,
        arrange: Scene.() -> Unit = {},
        act: SkikoComposeUiTest.(Scene) -> Unit = {},
    ) = runSkikoComposeUiTest(Size(widthDp * DENSITY, heightDp * DENSITY), Density(DENSITY)) {
        val scene = Scene().apply(arrange)
        setContent { DevTheme { DevShell(scene.app, scene.host) } }
        settle(scene)
        act(scene)
        settle(scene)
        ImageIO.write(captureToImage().toAwtImage(), "png", File(out, "$name.png"))
    }

    private fun SkikoComposeUiTest.settle(scene: Scene) {
        repeat(SETTLE_ROUNDS) {
            waitForIdle()
            waitUntil(timeoutMillis = SCENE_TIMEOUT_MS) {
                scene.editor.card == null ||
                    (!scene.session.scenes.busy && scene.session.scenes.scene != null)
            }
            Thread.sleep(PAUSE_MS)
            mainClock.advanceTimeBy(ANIMATION_MS)
        }
        waitForIdle()
    }

    /** The field whose text contains [text]. */
    private fun SkikoComposeUiTest.field(text: String): SemanticsNodeInteraction =
        onAllNodes(hasSetTextAction() and hasText(text, substring = true)).onFirst()

    /** Focuses the field holding [whole] with the caret [offset] characters into [at] within it. */
    private fun SkikoComposeUiTest.caret(whole: String, at: String, offset: Int) {
        val node = field(whole.take(FIELD_MATCH))
        node.performScrollTo()
        node.performSemanticsAction(SemanticsActions.RequestFocus)
        node.performTextInputSelection(TextRange(whole.indexOf(at) + offset))
    }

    @Test
    fun `01 start prompt with recent cards`() = shoot("01-start-recent", arrange = {
        editor.prefs.rememberCard(strike)
        editor.prefs.rememberCard(elves)
    })

    @Test
    fun `02 a creature`() = shoot("02-creature", arrange = { open(elves) })

    @Test
    fun `03 a gold legend`() = shoot("03-gold-legend", arrange = { open(archivist) })

    @Test
    fun `04 misc expanded`() = shoot("04-misc", arrange = {
        open(archivist)
        session.sections.expand(Sections.MISC)
    }, act = { onNodeWithText("Symbols and marks").performScrollTo() })

    @Test
    fun `05 misc text colours and print layers`() = shoot("05-misc-layers", arrange = {
        open(archivist)
        session.sections.expand(Sections.MISC)
        editor.edit { it.copy(layers = mapOf("name" to listOf("Color"))) }
    }, act = { onNodeWithText("Print layers").performScrollTo() })

    @Test
    fun `06 editing rules, caret outside the icons`() = shoot("06-rules-caret-outside", arrange = { open(archivist) }, act = {
        caret(Cards.ARCHIVIST_RULES, "Draw a card", 0)
    })

    @Test
    fun `07 editing rules, caret inside an icon`() = shoot("07-rules-caret-inside", arrange = { open(archivist) }, act = {
        caret(Cards.ARCHIVIST_RULES, "[t]", 2)
    })

    @Test
    fun `08 a part picked in the preview, another pointed at`() = shoot("08-preview-picked", arrange = { open(elves) }, act = { scene ->
        scene.editor.pick("rules")
        waitForIdle()
        val built = scene.session.scenes.scene!!.scene
        val name = scene.session.view.toScreen(built.boundsOf("name")!!)
        onNodeWithTag(PREVIEW_TAG).performMouseInput {
            moveTo(Offset(name.center.x - HOVER_NUDGE, name.center.y))
            moveTo(Offset(name.center.x, name.center.y))
        }
    })

    @Test
    fun `09 unsaved changes`() = shoot("09-unsaved-dialog", arrange = {
        open(elves)
        editor.edit { it.copy(pt = "2/2") }
        session.actions.newCard()
    })

    @Test
    fun `10 frame piece picker`() = shoot("10-piece-picker", arrange = {
        open(archivist)
        session.sections.expand(Sections.MISC)
    }, act = {
        onNodeWithText("Rules box").performScrollTo()
        onAllNodes(hasText("Card's own", substring = true) and hasClickAction())[2].performClick()
    })

    @Test
    fun `11 symbols menu`() = shoot("11-symbols-menu", arrange = { open(archivist) }, act = {
        field(Cards.ARCHIVIST_RULES.take(FIELD_MATCH)).performScrollTo()
        onAllNodes(hasContentDescription("Insert a symbol")).onFirst().performClick()
    })

    @Test
    fun `12 file menu`() = shoot("12-file-menu", arrange = { open(elves) }, act = {
        onNodeWithContentDescription("File").performClick()
    })

    @Test
    fun `13 artwork picked`() = shoot("13-art-picked", arrange = {
        open(strike)
        editor.pick("art:0")
    })

    @Test
    fun `14 recent cards dialog`() = shoot("14-recent-dialog", arrange = {
        editor.prefs.rememberCard(strike)
        open(elves)
        session.actions.showingRecent = true
    })

    @Test
    fun `15 a cost typed the quick way`() = shoot("15-cost-typed", arrange = { open(archivist) }, act = {
        val cost = field("[1][w]")
        cost.performSemanticsAction(SemanticsActions.RequestFocus)
        cost.performTextReplacement("2whiteu")
    })

    @Test
    fun `16 short window`() = shoot("16-short-window", widthDp = 1280, heightDp = 720, arrange = { open(archivist) })

    @Test
    fun `17 sent to the sheet`() = shoot("17-sent-to-sheet", arrange = { open(elves) }, act = { scene ->
        scene.session.actions.sendToSheet()
        waitUntil(timeoutMillis = SCENE_TIMEOUT_MS) { scene.host.cards.isNotEmpty() }
        check(scene.host.cards.single().layers.map { it.tag } == listOf("White", "Color")) { "Unexpected layers" }
    })

    @Test
    fun `18 export menu`() = shoot("18-export-menu", arrange = { open(strike) }, act = {
        onNodeWithContentDescription("More ways to export").performClick()
    })

    @Test
    fun `19 colours picked, split`() = shoot("19-colours-split", arrange = {
        open(strike)
        editor.edit { it.copy(design = it.design.copy(colors = "RG", hybrid = true)) }
    })

    @Test
    fun `20 a new blank card`() = shoot("20-new-card", act = { scene ->
        // As the prompt's "new" does.
        scene.editor.fresh = false
        scene.editor.pick("name")
    })

    @Test
    fun `21 a white ink picture picked`() = shoot("21-white-ink", arrange = {
        open(strike)
        val ink = File(cards, "storm-white.png").apply { Art.write(this, Art.COSMIC) }
        editor.edit { it.copy(art = it.art + ArtLayer(ink.absolutePath, layers = listOf("White"))) }
        editor.pick("art:1")
    }, act = { onNodeWithText("Drag the picture", substring = true).performScrollTo() })

    @Test
    fun `22 type line suggestions`() = shoot("22-type-suggestions", arrange = { open(elves) }, act = {
        val type = field("Creature — Elf")
        type.performSemanticsAction(SemanticsActions.RequestFocus)
        type.performTextReplacement("Legendary Creature — Go")
    })

    @Test
    fun `23 a modal promo`() = shoot("23-modal-promo", arrange = {
        open(strike)
        editor.edit {
            it.copy(
                name = "Isycat's Charm",
                cost = "[w][u]",
                rules = Cards.CHARM_RULES,
                flavor = "",
                info = it.info.copy(rarityText = "P"),
                misc = it.misc.copy(note = "Promo Pack"),
            )
        }
    }, act = { onNodeWithText("Note").performScrollTo() })

    @Test
    fun `24 a planeswalker`() = shoot("24-planeswalker", arrange = {
        open(archivist)
        editor.edit {
            it.copy(
                name = "Isycat, Tide Scholar",
                cost = "[2][u][u]",
                type = "Legendary Planeswalker — Isycat",
                rules = Cards.WALKER_RULES,
                flavor = "",
                pt = "",
                loyalty = "4",
                info = it.info.copy(rarity = Rarity.MYTHIC),
            )
        }
    }, act = { onNodeWithText("Loyalty").performScrollTo() })

    @Test
    fun `25 the layout picker`() = shoot("25-layout-picker", arrange = { open(elves) }, act = {
        onNodeWithText("Auto: Normal").performClick()
    })

    @Test
    fun `26 a saga`() = shoot("26-saga", arrange = {
        open(strike)
        editor.edit {
            it.copy(
                name = "The Storm Chronicle",
                cost = "[1][r][r]",
                type = "Enchantment — Saga",
                rules = Cards.SAGA_RULES,
                flavor = "",
                info = it.info.copy(rarity = Rarity.RARE),
            )
        }
    }, act = { onNodeWithText("Chapters").performScrollTo() })

    @Test
    fun `27 an adventurer`() = shoot("27-adventure", arrange = {
        open(elves)
        editor.edit {
            it.copy(
                name = "Mossback Wanderer",
                cost = "[2][g]",
                type = "Creature — Giant Druid",
                rules = "Reach\nWhenever another creature you control enters, put a +1/+1 counter on Mossback Wanderer.",
                flavor = "",
                pt = "4/4",
                adventure = Adventure(
                    "Root and Ramble",
                    "[1][g]",
                    "Sorcery — Adventure",
                    "Search your library for a basic land card, put it onto the battlefield tapped, then shuffle.",
                ),
            )
        }
    }, act = { onNodeWithText("Root and Ramble").performScrollTo() })

    @Test
    fun `28 a double-faced card, back shown`() = shoot("28-double-faced-back", arrange = {
        open(archivist)
        editor.edit(whole = true) { it.copy(design = it.design.copy(faceIcons = FaceIcons.SUN_MOON)) }
        editor.faces.addBack()
        editor.edit {
            it.copy(
                name = "Isycat, Night Archivist",
                type = "Legendary Creature — Cat Horror",
                rules = "Flying\nAt the beginning of your upkeep, transform Isycat, Night Archivist unless you cast two spells last turn.",
                pt = "4/4",
                art = editor.card!!.art,
                misc = it.misc.copy(colorIndicator = "UB"),
            )
        }
    })

    @Test
    fun `29 the face icons picker`() = shoot("29-face-icons", arrange = {
        open(archivist)
        editor.faces.addBack()
        editor.faces.show(Face.FRONT)
    }, act = { onNodeWithText("Triangles").performClick() })

    @Test
    fun `30 an omen`() = shoot("30-omen", arrange = {
        open(archivist)
        editor.edit {
            it.copy(
                name = "Isycat, Storm Wyrm",
                cost = "[4][u]",
                type = "Legendary Creature — Cat Dragon",
                rules = "Flying\nWard [2]",
                flavor = "",
                pt = "4/4",
                adventure = Adventure(
                    "Tidal Glimpse",
                    "[1][u]",
                    "Instant — Omen",
                    "Scry 2, then draw a card.\n(Then shuffle this card into its owner's library.)",
                ),
            )
        }
    }, act = { onNodeWithText("Tidal Glimpse").performScrollTo() })

    @Test
    fun `31 a station`() = shoot("31-station", arrange = {
        open(archivist)
        editor.edit {
            it.copy(
                name = "Isycat's Survey Ship",
                cost = "[2][u]",
                type = "Artifact — Spacecraft",
                rules = Cards.STATION_RULES,
                flavor = "",
                pt = "3/5",
            )
        }
    })

    @Test
    fun `32 a room`() = shoot("32-room", arrange = {
        open(archivist)
        editor.edit {
            it.copy(
                name = "Isycat's Study",
                cost = "[1][u]",
                type = "Enchantment — Room",
                rules = "When you unlock this door, draw two cards.",
                flavor = "",
                pt = "",
                adventure = Adventure(
                    "Hall of Echoes",
                    "[3][r]",
                    "Enchantment — Room",
                    "Whenever you cast an instant or sorcery spell, copy it. You may choose new targets for the copy.",
                ),
            )
        }
    }, act = { onNodeWithText("Hall of Echoes").performScrollTo() })

    // A modal card: Isycat, Ink Archivist, with a land on the back.
    private fun Scene.modal() {
        open(archivist)
        editor.faces.addBack()
        editor.edit(whole = true) { it.copy(design = it.design.copy(faceIcons = FaceIcons.MODAL)) }
        editor.edit {
            it.copy(
                name = "Isycat's Inkwell",
                cost = "",
                type = "Land",
                rules = "As Isycat's Inkwell enters, you may pay 3 life. If you don't, it enters tapped.\n[tap]: Add [u].",
                pt = "",
                art = editor.card!!.art,
            )
        }
        editor.faces.show(Face.FRONT)
    }

    @Test
    fun `33 a modal card`() = shoot("33-modal", arrange = { modal() })

    @Test
    fun `34 a modal card's tab`() = shoot("34-modal-tab", arrange = {
        modal()
        session.sections.expand(Sections.MISC)
    }, act = { onNodeWithText("Empty, they show", substring = true).performScrollTo() })

    @Test
    fun `35 a class`() = shoot("35-class", arrange = {
        open(archivist)
        editor.edit {
            it.copy(
                name = "Isycat's Tutelage",
                cost = "[1][u]",
                type = "Enchantment — Class",
                rules = Cards.CLASS_RULES,
                flavor = "",
                pt = "",
            )
        }
    }, act = { onNodeWithText("before each level after the first", substring = true).performScrollTo() })

    @Test
    fun `36 a split card, its second picture picked`() = shoot("36-split", arrange = {
        open(strike)
        val ice = File(cards, "storm-ice.png").apply { Art.write(this, Art.COSMIC) }
        editor.edit {
            it.copy(
                name = "Isycat's Spark",
                cost = "[1][r]",
                type = "Instant",
                rules = "Isycat's Spark deals 2 damage to any target.",
                flavor = "",
                pt = "",
                adventure = Adventure("Isycat's Frost", "[1][u]", "Instant", "Tap target permanent.\nDraw a card."),
                art = it.art + ArtLayer(ice.absolutePath, rightHalf = true),
            )
        }
        editor.pick("art:1")
    })

    @Test
    fun `37 a creature on the 2003 frame, the frame picker open`() = shoot("37-frame-2003", arrange = {
        open(elves)
        editor.edit { it.copy(design = it.design.copy(frame = Design.FRAME_2003)) }
    }, act = { onNodeWithText("2003").performClick() })

    @Test
    fun `38 a creature on the 1997 frame, the Design panel saying what it has`() = shoot("38-frame-1997", arrange = {
        open(elves)
        editor.edit { it.copy(design = it.design.copy(frame = Design.FRAME_1997)) }
    })

    @Test
    fun `39 a creature on the 1993 frame, the frame picker open`() = shoot("39-frame-1993", arrange = {
        open(elves)
        editor.edit { it.copy(design = it.design.copy(frame = Design.FRAME_1993)) }
    }, act = { onNodeWithText("1993").performClick() })

    @Test
    fun `40 a promo with the dark text box`() = shoot("40-inverted", arrange = {
        open(strike)
        editor.edit {
            it.copy(
                name = "Isycat's Charm",
                cost = "[w][u]",
                rules = Cards.CHARM_RULES,
                flavor = "",
                design = it.design.copy(style = Design.STYLE_INVERTED),
                info = it.info.copy(rarityText = "P"),
                misc = it.misc.copy(note = "Promo Pack"),
            )
        }
    }, act = { onNodeWithText("Text box").performScrollTo() })

    @Test
    fun `41 a hybrid split card, one picture for both halves`() = shoot("41-split-both-halves", arrange = {
        open(strike)
        val wide = File(cards, "storm-wide.png").apply { Art.write(this, Art.COSMIC) }
        editor.edit {
            it.copy(
                name = "Isycat's Push",
                cost = "[1][wb]",
                type = "Sorcery",
                rules = "Destroy target tapped creature.",
                flavor = "",
                pt = "",
                adventure = Adventure(
                    "Isycat's Pull",
                    "[4][br][br]",
                    "Sorcery",
                    "Return up to two target creature cards from your graveyard to the battlefield.",
                ),
                art = listOf(
                    ArtLayer(wide.absolutePath, bothHalves = true),
                    ArtLayer(wide.absolutePath, rightHalf = true, bothHalves = true),
                ),
            )
        }
        editor.pick("art:0")
    })

    @Test
    fun `42 a colourless planeswalker on the tall frame`() = shoot("42-planeswalker-tall", arrange = {
        open(archivist)
        editor.edit {
            it.copy(
                name = "Isycat, Eye of the Void",
                cost = "[7]",
                type = "Legendary Planeswalker — Isycat",
                rules = "Whenever you cast a colorless spell, draw a card.\n" + Cards.WALKER_RULES,
                flavor = "",
                pt = "",
                loyalty = "7",
                info = it.info.copy(rarity = Rarity.MYTHIC),
            )
        }
    }, act = { onNodeWithText("Loyalty").performScrollTo() })

    /** Clicks the middle of [field]'s box on the card, the way a person clicks the thing they want to change. */
    private fun SkikoComposeUiTest.clickOnCard(scene: Scene, field: String) {
        val box = scene.session.scenes.scene!!.scene.hits.of(field) ?: error("The card doesn't print $field")
        val at = scene.session.view.toScreen(box.rect()).center
        onNodeWithTag(PREVIEW_TAG).performMouseInput {
            moveTo(at)
            press()
            release()
        }
        waitForIdle()
        check(scene.editor.onCard.field == field) { "Clicking $field opened ${scene.editor.onCard.field ?: "nothing"} instead" }
    }

    /** Points at the middle of [field]'s box on the card, as a person does on their way to clicking it. */
    private fun SkikoComposeUiTest.pointAtOnCard(scene: Scene, field: String) {
        val box = scene.session.scenes.scene!!.scene.hits.of(field) ?: error("The card doesn't print $field")
        val at = scene.session.view.toScreen(box.rect()).center
        onNodeWithTag(PREVIEW_TAG).performMouseInput {
            moveTo(Offset(at.x - HOVER_NUDGE, at.y))
            moveTo(at)
        }
    }

    @Test
    fun `43 the name edited where it's printed`() = shoot("43-on-card-name", arrange = { open(elves) }, act = { scene ->
        clickOnCard(scene, "name")
    })

    @Test
    fun `44 the mana cost edited on the card`() = shoot("44-on-card-cost", arrange = { open(archivist) }, act = { scene ->
        clickOnCard(scene, "cost")
    })

    @Test
    fun `45 the type line edited on the card`() = shoot("45-on-card-type", arrange = { open(elves) }, act = { scene ->
        clickOnCard(scene, "type")
    })

    @Test
    fun `46 the rules text edited on the card`() = shoot("46-on-card-rules", arrange = { open(archivist) }, act = { scene ->
        clickOnCard(scene, "rules")
    })

    @Test
    fun `47 the power and toughness edited on the card`() = shoot("47-on-card-pt", arrange = { open(elves) }, act = { scene ->
        clickOnCard(scene, "pt")
    })

    @Test
    fun `48 pointing at the flavour text`() = shoot("48-hover-flavour", arrange = { open(elves) }, act = { scene ->
        pointAtOnCard(scene, "flavor")
    })

    @Test
    fun `49 the collector line edited on the card`() = shoot("49-on-card-info", arrange = { open(elves) }, act = { scene ->
        clickOnCard(scene, "info")
    })

    // "We can't click on ... mana costs ... when they are currently empty". Each empty field is
    // clicked where the layout puts it, and opens its editor, empty.
    private fun emptied(change: (MtgCard) -> MtgCard): Scene.() -> Unit = {
        open(elves)
        editor.edit { change(it) }
    }

    @Test
    fun `50 an empty name edited where it would print`() = shoot("50-on-card-empty-name", arrange = emptied { it.copy(name = "") }, act = {
        clickOnCard(it, "name")
    })

    @Test
    fun `51 an empty mana cost edited where it would print`() =
        shoot("51-on-card-empty-cost", arrange = emptied { it.copy(cost = "") }, act = { clickOnCard(it, "cost") })

    @Test
    fun `52 an empty type line edited where it would print`() =
        shoot("52-on-card-empty-type", arrange = emptied { it.copy(type = "") }, act = { clickOnCard(it, "type") })

    @Test
    fun `53 empty rules text edited in the empty rules box`() =
        shoot("53-on-card-empty-rules", arrange = emptied { it.copy(rules = "", flavor = "") }, act = { clickOnCard(it, "rules") })

    @Test
    fun `54 flavour text the card hasn't got, edited under the rules`() =
        shoot("54-on-card-empty-flavour", arrange = emptied { it.copy(flavor = "") }, act = { clickOnCard(it, "flavor") })

    @Test
    fun `55 a creature's empty power and toughness edited where the box would print`() =
        shoot("55-on-card-empty-pt", arrange = emptied { it.copy(pt = "") }, act = { clickOnCard(it, "pt") })

    @Test
    fun `56 a planeswalker's empty loyalty edited in its shield`() = shoot("56-on-card-empty-loyalty", arrange = {
        open(archivist)
        editor.edit { it.copy(type = "Legendary Planeswalker — Isycat", rules = Cards.WALKER_RULES, flavor = "", pt = "", loyalty = "") }
    }, act = { clickOnCard(it, "loyalty") })

    @Test
    fun `57 the set symbol and its rarity edited on the card, not the frame`() =
        shoot("57-on-card-set-symbol", arrange = { open(elves) }, act = { clickOnCard(it, "set") })

    // Clicks the middle of the part drawn as [key] (a piece of a field, such as a planeswalker's ability costs), and checks
    // that [field]'s editor opens on the card.
    private fun SkikoComposeUiTest.clickPart(scene: Scene, key: String, field: String) {
        val box =
            scene.session.scenes.scene!!.scene.parts.filter { it.key == key }.map { it.bounds }.firstOrNull()
                ?: error("The card doesn't draw $key")
        val at = scene.session.view.toScreen(box).center
        onNodeWithTag(PREVIEW_TAG).performMouseInput { click(at) }
        waitForIdle()
        check(scene.editor.onCard.field == field) { "Clicking $key opened ${scene.editor.onCard.field ?: "nothing"} instead of $field" }
    }

    @Test
    fun `58 a planeswalker's ability costs edited with the rules`() = shoot("58-on-card-loyalty-costs", arrange = {
        open(archivist)
        editor.edit { it.copy(type = "Legendary Planeswalker — Isycat", rules = Cards.WALKER_RULES, flavor = "", pt = "", loyalty = "5") }
    }, act = { clickPart(it, "loyalty:costs", "rules") })

    @Test
    fun `59 a saga's chapter numerals edited with the rules`() = shoot("59-on-card-saga-numerals", arrange = {
        open(strike)
        editor.edit { it.copy(type = "Enchantment — Saga", rules = Cards.SAGA_RULES, flavor = "") }
    }, act = { clickPart(it, "rules:numerals", "rules") })

    @Test
    fun `60 the back face's power and toughness edited where the front prints them`() = shoot("60-on-card-back-pt", arrange = {
        open(archivist)
        editor.edit(whole = true) { it.copy(design = it.design.copy(faceIcons = FaceIcons.SUN_MOON)) }
        editor.faces.addBack()
        editor.edit { it.copy(name = "Isycat, Night Archivist", type = "Legendary Creature — Cat Horror", pt = "4/4") }
        editor.faces.show(Face.FRONT)
    }, act = { clickOnCard(it, "pt:back") })

    @Test
    fun `61 a modal card's tab edited where it's printed`() = shoot("61-on-card-flipside", arrange = { modal() }, act = {
        clickOnCard(it, "flipside")
    })

    @Test
    fun `62 a saga's empty chapters edited in their box`() = shoot("62-on-card-empty-saga", arrange = {
        open(strike)
        editor.edit { it.copy(type = "Enchantment — Saga", rules = "", flavor = "") }
    }, act = { clickOnCard(it, "rules") })

    @Test
    fun `63 a room's empty door name edited where it would print`() = shoot("63-on-card-empty-room-name", arrange = {
        open(archivist)
        editor.edit {
            it.copy(
                name = "",
                cost = "[1][u]",
                type = "Enchantment — Room",
                rules = "",
                flavor = "",
                pt = "",
                adventure = Adventure("", "", "Enchantment — Room", ""),
            )
        }
    }, act = { clickOnCard(it, "name") })

    @Test
    fun `64 a room's other door's empty cost edited where it would print`() = shoot("64-on-card-empty-room-cost", arrange = {
        open(archivist)
        editor.edit {
            it.copy(
                name = "Study",
                cost = "[1][u]",
                type = "Enchantment — Room",
                rules = "",
                flavor = "",
                pt = "",
                adventure = Adventure("Hall", "", "Enchantment — Room", ""),
            )
        }
    }, act = { clickOnCard(it, "adventure:cost") })

    /** The cards the screenshots show. */
    object Cards {
        const val CLASS_RULES =
            "(Gain the next level as a sorcery to add its ability.)\n" +
                "Whenever you cast an instant or sorcery spell, scry 1.\n" +
                "[2][u]: Level 2\n" +
                "When this Class becomes level 2, draw two cards.\n" +
                "[3][u]: Level 3\n" +
                "Instant and sorcery spells you cast cost [1] less to cast."

        const val CHARM_RULES =
            "Choose one —\n" +
                "• Draw a card. Scry 2.\n" +
                "• Return target spell or creature to its owner's hand.\n" +
                "• Creatures you control get +1/+2 until end of turn."

        const val SAGA_RULES =
            "(As this Saga enters and after your draw step, add a lore counter. Sacrifice after III.)\n" +
                "I, II — Lightning Strike deals 1 damage to each opponent.\n" +
                "III — Create two 1/1 red Elemental creature tokens with haste. Exile them at the beginning of the next end step."

        const val STATION_RULES =
            "Station (Tap another creature you control: Put charge counters equal to its power on this Spacecraft. Station only " +
                "as a sorcery. It's an artifact creature at 8+.)\n" +
                "STATION 2+\n" +
                "Whenever you cast an instant or sorcery spell, scry 1.\n" +
                "STATION 8+\n" +
                "Flying\n" +
                "Whenever this Spacecraft attacks, draw a card."

        const val WALKER_RULES =
            "+1: Draw a card, then discard a card.\n" +
                "−2: Return target nonland permanent to its owner's hand.\n" +
                "−7: You get an emblem with \"Whenever you cast an instant or sorcery spell, copy it.\""

        const val ARCHIVIST_RULES =
            "Flying\n" +
                "Whenever you cast an instant or sorcery spell, scry 1. (Look at the top card of your library. You may put " +
                "that card on the bottom.)\n" +
                "[1][u], [t]: Draw a card, then discard a card."

        fun elves(art: File) = MtgCard(
            name = "Llanowar Elves",
            cost = "[g]",
            type = "Creature — Elf Druid",
            rules = "[t]: Add [g].",
            flavor = "One bone broken for every twig snapped underfoot.\n—Llanowar penalty for trespassing",
            pt = "1/1",
            info = CardInfo(set = "FDN", number = "0227", rarity = Rarity.COMMON, artist = "isycat"),
            art = listOf(ArtLayer(art.absolutePath)),
        )

        fun archivist(art: File) = MtgCard(
            name = "Isycat, Ink Archivist",
            cost = "[1][w][u]",
            type = "Legendary Creature — Cat Wizard",
            rules = ARCHIVIST_RULES,
            pt = "2/3",
            info = CardInfo(set = "DSK", number = "0212", rarity = Rarity.MYTHIC, artist = "isycat"),
            art = listOf(ArtLayer(art.absolutePath)),
        )

        fun strike(art: File) = MtgCard(
            name = "Lightning Strike",
            cost = "[1][r]",
            type = "Instant",
            rules = "Lightning Strike deals 3 damage to any target.",
            flavor = "The sky has a temper all its own.",
            info = CardInfo(set = "FDN", number = "0204", rarity = Rarity.UNCOMMON, artist = "isycat"),
            art = listOf(ArtLayer(art.absolutePath)),
        )
    }

    /** Made-up artwork, so the screenshots need no pictures of their own. */
    private object Art {
        val COSMIC = listOf(Color(0x2A0E4F), Color(0x7B3FC4), Color(0xF3C6FF))
        val FOREST = listOf(Color(0x0F2A14), Color(0x3F7A3A), Color(0xD8F0B0))
        val WARM = listOf(Color(0x4A2311), Color(0xD9823B), Color(0xFFE8B0))

        fun write(file: File, palette: List<Color>) {
            val w = 1500
            val h = 2100
            val image = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
            image.createGraphics().apply {
                setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
                paint = GradientPaint(0f, 0f, palette[0], w.toFloat(), h.toFloat(), palette[1])
                fillRect(0, 0, w, h)
                val random = Random(palette.hashCode())
                composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.8f)
                repeat(STARS) {
                    color = palette[2]
                    val r = random.nextInt(2, 7)
                    fillOval(random.nextInt(w), random.nextInt(h), r, r)
                }
                composite = AlphaComposite.SrcOver
                paint =
                    RadialGradientPaint(
                        w / 2f,
                        h * 0.36f,
                        w * 0.42f,
                        floatArrayOf(0f, 0.55f, 1f),
                        arrayOf(palette[2], Color(palette[1].red, palette[1].green, palette[1].blue, 160), Color(0, 0, 0, 0)),
                    )
                fillOval((w * 0.08f).toInt(), (h * 0.06f).toInt(), (w * 0.84f).toInt(), (w * 0.84f).toInt())
                dispose()
            }
            ImageIO.write(image, "png", file)
        }
    }

    private companion object {
        const val DENSITY = 1.25f
        const val SETTLE_ROUNDS = 3
        const val SCENE_TIMEOUT_MS = 60_000L
        const val ANIMATION_MS = 600L
        const val PAUSE_MS = 150L
        const val STARS = 260
        const val HOVER_NUDGE = 20f
        const val FIELD_MATCH = 20
    }
}
