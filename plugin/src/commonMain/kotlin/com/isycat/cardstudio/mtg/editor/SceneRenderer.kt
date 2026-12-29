package com.isycat.cardstudio.mtg.editor

import com.isycat.cardstudio.kit.platform.oneThread
import com.isycat.cardstudio.kit.platform.pause
import com.isycat.cardstudio.kit.platform.pauseWhenDue
import com.isycat.cardstudio.kit.ui.CardFrame
import com.isycat.cardstudio.mtg.model.Face
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.render.CardRenderer
import com.isycat.cardstudio.mtg.render.CardScene
import com.isycat.cardstudio.mtg.render.FrameCuts

/** A rendered face: the face as a card ([card]), its [scene], and what [frame] it is drawn with. */
class BuiltScene(val card: MtgCard, val scene: CardScene, val frame: CardFrame)

/** Renders card faces for the preview and exports. [build] must run on the scene thread (the kit's SceneBuilder). */
class SceneRenderer(private val art: ArtStore) {
    private val renderer = CardRenderer(art.pack)

    // The card and face [prepare] laid out last and their scene, until [build] takes it.
    private var prepared: Triple<MtgCard, Face, CardScene>? = null

    /**
     * Stacks [card]'s [face]'s frame, pausing between its layers, so [build], which comes next, doesn't have to; and lays
     * the face out for it where the app has one thread.
     */
    suspend fun prepare(card: MtgCard, face: Face) {
        renderer.prepare(card, face, ::pause)
        if (!oneThread) return
        pause()
        prepared = Triple(card, face, renderer.sceneInPieces(card, art, face, pauseWhenDue()))
    }

    /** [card]'s [face] laid out and drawn. */
    fun build(card: MtgCard, face: Face = Face.FRONT): BuiltScene {
        val scene = prepared?.takeIf { it.first === card && it.second == face }?.third ?: renderer.scene(card, art, face = face)
        prepared = null
        val shown = card.face(face)
        val missing = scene.missing.filter { it.startsWith(FRAMES) || it.startsWith(FrameCuts.DIR) }
        val frame = when {
            shown.misc.hideFrame -> CardFrame.Own
            missing.isNotEmpty() -> CardFrame.Missing(missing)
            else -> renderer.borrowed(card, face)?.let(CardFrame::Borrowed) ?: CardFrame.Own
        }
        return BuiltScene(shown, scene, frame)
    }

    private companion object {
        const val FRAMES = "img/frames/"
    }
}
