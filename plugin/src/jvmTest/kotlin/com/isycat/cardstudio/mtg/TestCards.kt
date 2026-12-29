package com.isycat.cardstudio.mtg

import com.isycat.cardstudio.kit.editor.CardPrefs
import com.isycat.cardstudio.kit.editor.CardStart
import com.isycat.cardstudio.kit.testing.EditorWindow
import com.isycat.cardstudio.kit.testing.TestProgram
import com.isycat.cardstudio.kit.testing.editorWindow
import com.isycat.cardstudio.kit.testing.useComposeGraphics
import com.isycat.cardstudio.mtg.editor.BuiltScene
import com.isycat.cardstudio.mtg.model.Adventure
import com.isycat.cardstudio.mtg.model.ArtLayer
import com.isycat.cardstudio.mtg.model.CardInfo
import com.isycat.cardstudio.mtg.model.Design
import com.isycat.cardstudio.mtg.model.FaceIcons
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.Rarity
import com.isycat.cardstudio.mtg.plugin.EditorSession
import com.isycat.cardstudio.mtg.plugin.MagicCards
import com.isycat.cardstudio.mtg.ui.cardView
import kotlinx.coroutines.runBlocking
import toolkit.files.FilePath
import java.awt.Color
import java.awt.GradientPaint
import java.awt.image.BufferedImage
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO

/** Made-up cards that print every kind of field. */
internal object TestCards {
    const val SAGA_RULES =
        "(As this Saga enters and after your draw step, add a lore counter. Sacrifice after III.)\n" +
            "I, II — Lightning Strike deals 1 damage to each opponent.\n" +
            "III — Create two 1/1 red Elemental creature tokens with haste."

    private const val WALKER_RULES =
        "+1: Draw a card, then discard a card.\n" +
            "−2: Return target nonland permanent to its owner's hand.\n" +
            "−7: You get an emblem with \"Whenever you cast an instant or sorcery spell, copy it.\""

    val elves = MtgCard(
        name = "Llanowar Elves",
        cost = "[g]",
        type = "Creature — Elf Druid",
        rules = "[t]: Add [g].",
        flavor = "One bone broken for every twig snapped underfoot.\n—Llanowar penalty for trespassing",
        pt = "1/1",
        info = CardInfo(set = "FDN", number = "0227", rarity = Rarity.COMMON, artist = "isycat"),
    )

    val archivist = MtgCard(
        name = "Isycat, Ink Archivist",
        cost = "[1][w][u]",
        type = "Legendary Creature — Cat Wizard",
        rules = "Flying\nWhenever you cast an instant or sorcery spell, scry 1. (Look at the top card of your library. You may put " +
            "that card on the bottom.)\n[1][u], [t]: Draw a card, then discard a card.",
        pt = "2/3",
        info = CardInfo(set = "DSK", number = "0212", rarity = Rarity.MYTHIC, artist = "isycat"),
    )

    val walker = archivist.copy(
        name = "Isycat, Tide Scholar",
        cost = "[2][u][u]",
        type = "Legendary Planeswalker — Isycat",
        rules = WALKER_RULES,
        pt = "",
        loyalty = "4",
    )

    val saga = elves.copy(
        name = "The Storm Chronicle",
        cost = "[1][r][r]",
        type = "Enchantment — Saga",
        rules = SAGA_RULES,
        flavor = "",
        pt = "",
    )

    val room = archivist.copy(
        name = "Isycat's Study",
        cost = "[1][u]",
        type = "Enchantment — Room",
        rules = "When you unlock this door, draw two cards.",
        pt = "",
        adventure = Adventure("Hall of Echoes", "[3][r]", "Enchantment — Room", "Whenever you cast an instant or sorcery spell, copy it."),
    )

    val split = elves.copy(
        name = "Isycat's Spark",
        cost = "[1][r]",
        type = "Instant",
        rules = "Isycat's Spark deals 2 damage to any target.",
        flavor = "",
        pt = "",
        adventure = Adventure("Isycat's Frost", "[1][u]", "Instant", "Tap target permanent.\nDraw a card."),
    )

    /** A transforming card, its back a creature too. */
    val doubleFaced = archivist.copy(
        design = Design(faceIcons = FaceIcons.SUN_MOON),
        back = archivist.copy(
            name = "Isycat, Night Archivist",
            cost = "",
            type = "Legendary Creature — Cat Horror",
            rules = "Flying",
            pt = "4/4",
        ),
    )

    /** A card either face of which can be cast, a land on its back. */
    val modal = archivist.copy(
        design = Design(faceIcons = FaceIcons.MODAL),
        back = archivist.copy(name = "Isycat's Inkwell", cost = "", type = "Land", rules = "[tap]: Add [u].", pt = ""),
    )

    /**
     * The game's files, its designs loaded once for all the tests. It keeps its settings in a folder of the tests' own,
     * with [TestFrames] for these cards; every other has no frame.
     */
    val game: MagicCards by lazy {
        useComposeGraphics()
        val folder = Files.createTempDirectory("mtg-tests").toFile()
        MagicCards(FilePath.of(folder.path)).also { game ->
            runBlocking { game.load() }
            TestFrames.write(game, folder, listOf(elves, archivist, walker, saga, room, split, doubleFaced, modal, elves.copy(pt = "")))
        }
    }
}

/** A picture file of a violet gradient, in a folder of its own. */
internal fun picture(): String {
    val file: File = Files.createTempDirectory("mtg-art").resolve("study.png").toFile()
    val image = BufferedImage(750, 1050, BufferedImage.TYPE_INT_ARGB)
    image.createGraphics().apply {
        paint = GradientPaint(0f, 0f, Color(0x2A0E4F), 750f, 1050f, Color(0xF3C6FF))
        fillRect(0, 0, 750, 1050)
        dispose()
    }
    ImageIO.write(image, "png", file)
    return file.path
}

/** This card with a picture. */
internal fun MtgCard.withArt(): MtgCard = copy(art = listOf(ArtLayer(picture())))

/** The editor of this card, open from a file, in a [program]. */
internal fun MtgCard.session(program: TestProgram = TestProgram(), game: MagicCards = TestCards.game): EditorSession {
    val start = CardStart(this, FilePath.of("${name.ifEmpty { "card" }}.mtgcard"), untitled = false)
    return EditorSession(program, CardPrefs(program.preferences, "mtg"), start, game)
}

/** Runs [test] on this card's editor in a window. */
internal fun MtgCard.inEditor(height: Int = 900, opensAt: Int = 1440, test: EditorWindow<MtgCard, BuiltScene>.(EditorSession) -> Unit) {
    val session = session()
    editorWindow(session, cardView(session), height = height, opensAt = opensAt) { test(session) }
}
