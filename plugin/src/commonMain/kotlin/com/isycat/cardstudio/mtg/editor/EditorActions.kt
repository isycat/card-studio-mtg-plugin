package com.isycat.cardstudio.mtg.editor

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import com.isycat.cardstudio.generator.GeneratorCard
import com.isycat.cardstudio.generator.GeneratorHost
import com.isycat.cardstudio.kit.editor.CardActions
import com.isycat.cardstudio.kit.editor.ExportedCard
import com.isycat.cardstudio.kit.editor.LayeredPicture
import com.isycat.cardstudio.kit.editor.SceneBuilder
import com.isycat.cardstudio.kit.io.LocalFile
import com.isycat.cardstudio.kit.io.hasWholePath
import com.isycat.cardstudio.kit.io.name
import com.isycat.cardstudio.kit.io.parentFile
import com.isycat.cardstudio.kit.io.path
import com.isycat.cardstudio.kit.io.writeBytes
import com.isycat.cardstudio.kit.platform.FileDialogs
import com.isycat.cardstudio.kit.platform.LayeredPart
import com.isycat.cardstudio.kit.platform.ioDispatcher
import com.isycat.cardstudio.kit.platform.openExported
import com.isycat.cardstudio.kit.platform.writeLayered
import com.isycat.cardstudio.mtg.model.ArtLayer
import com.isycat.cardstudio.mtg.model.Face
import com.isycat.cardstudio.mtg.model.Markup
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.importers.CardImporters
import com.isycat.cardstudio.mtg.plugin.MtgGenerator
import com.isycat.cardstudio.mtg.render.CardExport
import com.isycat.cardstudio.mtg.render.CardScene
import com.isycat.compose.ui.FileTypeFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * What the editor's menu items, buttons and shortcuts do beyond the kit's new, open, save, import, paste and drop: the
 * card's artwork, the exports and sending the card to cardSTUDIO, both faces of a double-faced card.
 */
@Suppress("TooManyFunctions") // One entry point per menu item, button and shortcut.
class EditorActions(
    val editor: CardEditor,
    private val scenes: SceneBuilder<Pair<MtgCard, Face>, BuiltScene>,
    host: GeneratorHost,
    scope: CoroutineScope,
) : CardActions<MtgCard>(editor, host, scope) {
    override val cardFiles = CARDS
    override val importedFiles = WEB_CARDS

    /** A new card: blank, on the modern frame. */
    override fun starter(): MtgCard = MtgCard()

    override val generatorId = MtgGenerator.ID

    override fun canImport(text: String): Boolean = CardImporters.canImport(text)

    override fun importText(text: String, fileName: String?) {
        runCatching { CardImporters.import(text) }
            .onSuccess { imported ->
                editor.openImported(imported.card, imported.images)
                host.showStatus("Imported from ${imported.siteName}")
            }.onFailure { report(fileName?.let { "Couldn't import $it" } ?: "Couldn't import the card", it) }
    }

    /** A file name from the face shown's name. */
    override fun suggestedName(): String = nameFor(editor.shown)

    /** A file name from [card]'s name: its words, no symbols, no characters files can't have. */
    private fun nameFor(card: MtgCard?): String = fileNameFor(Markup.plainText(card?.name.orEmpty()))

    // Pictures and exports.

    override val pictureLayers = ArtLayers

    /** The face shown. */
    override fun exported(): ExportedCard? = editor.card?.let { Exported(it, editor.showing) }

    /** Both faces of a double-faced card, front first. */
    override fun sheetCardsOf(card: MtgCard): List<ExportedCard> =
        (if (card.back != null) Face.entries else listOf(Face.FRONT)).map { Exported(card, it) }

    /** [card]'s [face] as the exports draw it. */
    private inner class Exported(private val card: MtgCard, private val face: Face) : ExportedCard {
        override suspend fun png(): ByteArray = scenes.withScene(card to face) { CardExport.png(CardExport.draw(it.scene)) }

        override suspend fun layers(): LayeredPicture = scenes.withScene(card to face) { layersOf(it.scene) }

        override suspend fun sheetCard(source: String?): GeneratorCard =
            scenes.withScene(card to face) { CardLayers.generatorCard(card.face(face), it.scene, nameFor(card.face(face)), source) }
    }

    // The card's parts as named layers, bottom first, on the scene thread.
    private fun layersOf(scene: CardScene): LayeredPicture {
        val height = CardExport.HEIGHT
        val width = CardExport.width(height)
        val parts = CardExport.parts(scene, height)
        // Each layer named as the preview names its part (Frame, Picture 1, Name), as the other card plugins do, and a
        // part printed in white ink only says so.
        return LayeredPicture(
            width,
            height,
            parts.map {
                val name = if (it.part.whiteOnly) "${it.part.label} (white ink)" else it.part.label
                LayeredPart(name, it.width, it.height, it.rgba, it.left, it.top)
            },
        )
    }

    companion object {
        val CARDS = FileTypeFilter("Magic cards", MtgCard.EXTENSION)
        val WEB_CARDS = FileTypeFilter("Scryfall and Card Conjurer cards", "json", "txt")
    }
}
