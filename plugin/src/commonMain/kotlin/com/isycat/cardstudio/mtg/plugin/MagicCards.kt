package com.isycat.cardstudio.mtg.plugin

import com.isycat.cardstudio.cards.Card
import com.isycat.cardstudio.kit.editor.CardEditorType
import com.isycat.cardstudio.kit.editor.CardPrefs
import com.isycat.cardstudio.kit.editor.CardSession
import com.isycat.cardstudio.kit.editor.CardStart
import com.isycat.cardstudio.kit.editor.FramesFolder
import com.isycat.cardstudio.kit.io.settingsFolder
import com.isycat.cardstudio.kit.pictures.sitePacksKnown
import com.isycat.cardstudio.kit.platform.pause
import com.isycat.cardstudio.kit.platform.singleThread
import com.isycat.cardstudio.mtg.editor.ArtStore
import com.isycat.cardstudio.mtg.editor.CardLayers
import com.isycat.cardstudio.mtg.editor.SceneRenderer
import com.isycat.cardstudio.mtg.editor.SitePack
import com.isycat.cardstudio.mtg.model.CardCodec
import com.isycat.cardstudio.mtg.model.Face
import com.isycat.cardstudio.mtg.model.MTG_FILES
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.importers.CardImporters
import com.isycat.cardstudio.mtg.render.AssetPack
import com.isycat.cardstudio.mtg.render.FrameCuts
import com.isycat.cardstudio.mtg.render.FrameGrades
import com.isycat.cardstudio.mtg.ui.ColorWheel
import com.isycat.cardstudio.mtg.ui.FieldIcons
import com.isycat.editormodule.extension.DocumentContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import toolkit.files.FilePath
import toolkit.files.FileStore

/**
 * Magic card files: `.mtgcard`, and cards from Scryfall, Card Conjurer or copied card text. [folder] is where the plugin
 * keeps its settings and the card frames; null in the browser, which keeps none.
 */
class MagicCards(folder: FilePath? = settingsFolder?.resolve("plugins/$ID")) : CardEditorType<MtgCard>() {
    override val id = ID
    override val name = "Magic card"
    override val icon = ColorWheel
    override val extensions = listOf(MtgCard.EXTENSION)
    override val imports = listOf("json", "txt")
    override val importedName = "Scryfall and Card Conjurer cards"
    override val codec = CardCodec
    override val pictureKinds = PICTURES + "svg"

    /** The thread every Magic card is laid out and drawn on. */
    internal val thread: CoroutineDispatcher by lazy { singleThread("mtg-cards") }

    internal val frames = FramesFolder(folder, holds = FrameCuts.DIR.removeSuffix("/"), variable = "MTG_ASSETS")

    /** The design pictures, for every open card and for printing. */
    internal val pack by lazy { AssetPack(AssetPack.roots(frames.folders()), SitePack.takeIf { sitePacksKnown }) }

    /** Reads the card frames from their folder, as it is now. */
    internal fun readFrames() = pack.use(AssetPack.roots(frames.folders()))

    /** The symbols the editor's text fields show. */
    internal val icons by lazy { FieldIcons.of(pack) }

    private var designs = false
    override val loaded: Boolean get() = designs && MTG_FILES.here

    override suspend fun load() {
        MTG_FILES.load()
        withContext(thread) {
            FrameGrades.BUNDLED
            pause()
            FrameCuts.Index.BUNDLED
            // The editor is laid out next.
            pause()
        }
        designs = true
    }

    /** A new card: blank, on the modern frame. */
    override fun starter(): MtgCard = MtgCard()

    override fun canImport(text: String): Boolean = CardImporters.canImport(text)

    override fun imported(text: String): CardStart<MtgCard> = CardImporters.import(text).let { importedStart(it.card, it.images) }

    override fun session(context: DocumentContext, start: CardStart<MtgCard>): CardSession<MtgCard> =
        EditorSession(context, CardPrefs(context.preferences, "mtg"), start, this)

    /** Both faces of a double-faced card, front first. */
    override suspend fun drawn(card: MtgCard, name: String, files: FileStore): List<Card> = coroutineScope {
        val art = ArtStore(pack, files, this)
        val renderer = SceneRenderer(art)
        (if (card.back == null) listOf(Face.FRONT) else Face.entries).map { face ->
            val scene = art.withAll(card) { withContext(thread) { renderer.build(card, face).scene } }
            CardLayers.printed(card.face(face), scene, if (face == Face.BACK) "$name (back)" else name, thread)
        }
    }

    companion object {
        const val ID = "com.isycat.cardstudio.mtg"
    }
}
