package com.isycat.cardstudio.mtg.editor

import com.isycat.cardstudio.cards.Card
import com.isycat.cardstudio.kit.editor.CardActions
import com.isycat.cardstudio.kit.editor.ExportedCard
import com.isycat.cardstudio.kit.editor.LayeredPicture
import com.isycat.cardstudio.layered.PixelLayer
import com.isycat.cardstudio.mtg.model.Face
import com.isycat.cardstudio.mtg.model.Markup
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.plugin.EditorSession
import com.isycat.cardstudio.mtg.plugin.MagicCards
import com.isycat.cardstudio.mtg.render.CardExport
import com.isycat.cardstudio.mtg.render.CardScene
import kotlinx.coroutines.withContext

/**
 * What the editor's menu items, buttons and shortcuts do: the kit's, for Magic's artwork, frames folder and drawing. An
 * export has the face shown; the card's file, which the sheet reads, has both.
 */
class EditorActions(session: EditorSession, private val cards: MagicCards) :
    CardActions<MtgCard>(session.editor, session.context, cards, session.prefs) {
    private val editor = session.editor
    private val art = session.art
    private val scenes = session.scenes

    override val pictureLayers = ArtLayers

    override val frames get() = cards.frames

    override fun readFrames() = cards.readFrames()

    /** A file name from the face shown's name: its words, no symbols, no characters files can't have. */
    override fun suggestedName(): String = fileNameFor(Markup.plainText(editor.shown.name))

    /** The face shown. */
    override fun exported(): ExportedCard = Exported(editor.card, editor.showing, suggestedName())

    /** [card]'s [face] as the exports draw it. */
    private inner class Exported(private val card: MtgCard, private val face: Face, private val name: String) : ExportedCard {
        private suspend fun scene(): CardScene = art.withAll(card) { scenes.withScene(card to face) { it.scene } }

        override suspend fun png(): ByteArray = scene().let { withContext(scenes.dispatcher) { CardExport.png(CardExport.draw(it)) } }

        override suspend fun layers(): LayeredPicture = scene().let { withContext(scenes.dispatcher) { layersOf(it) } }

        override suspend fun printed(): Card = CardLayers.printed(card.face(face), scene(), name, scenes.dispatcher)
    }

    // The card's parts as named layers, bottom first, on the scene thread.
    private fun layersOf(scene: CardScene): LayeredPicture {
        // Each layer named as the preview names its part (Frame, Picture 1, Name), as the other card plugins do, and a
        // part printed in white ink only says so.
        val parts = CardExport.parts(scene).map {
            val name = if (it.part.whiteOnly) "${it.part.label} (white ink)" else it.part.label
            PixelLayer(name, it.width, it.height, it.rgba, it.left, it.top)
        }
        return LayeredPicture(CardExport.width(), CardExport.HEIGHT, parts)
    }
}
