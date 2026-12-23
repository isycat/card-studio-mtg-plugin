package com.isycat.cardstudio.mtg.editor

import com.isycat.cardstudio.kit.platform.pause
import com.isycat.cardstudio.mtg.model.Face
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.render.CardRenderer
import com.isycat.cardstudio.mtg.render.CardScene

/** A rendered face: the face as a card ([card]), its [scene], and whether the frame pack is missing ([frameMissing]). */
class BuiltScene(val card: MtgCard, val scene: CardScene, val frameMissing: Boolean)

/** Renders card faces for the preview and exports. [build] must run on the scene thread (the kit's SceneBuilder). */
class SceneRenderer(private val art: ArtStore) {
    private val renderer = CardRenderer(art.pack)

    /** Stacks [card]'s [face]'s frame, pausing between its layers, so [build] doesn't have to. */
    suspend fun prepare(card: MtgCard, face: Face) = renderer.prepare(card, face, ::pause)

    /** [card]'s [face] laid out and drawn. */
    fun build(card: MtgCard, face: Face = Face.FRONT): BuiltScene {
        val scene = renderer.scene(card, art, face = face)
        val shown = card.face(face)
        val frameMissing = !shown.misc.hideFrame && scene.missing.any { it.startsWith(FRAMES) }
        return BuiltScene(shown, scene, frameMissing)
    }

    private companion object {
        const val FRAMES = "img/frames/"
    }
}
