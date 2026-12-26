package com.isycat.cardstudio.mtg.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.isycat.cardstudio.kit.card.CardHitMap
import com.isycat.cardstudio.kit.ui.CardView
import com.isycat.cardstudio.kit.ui.OnCardEditing
import com.isycat.cardstudio.kit.ui.PreviewPart
import com.isycat.cardstudio.kit.ui.PreviewScene
import com.isycat.cardstudio.kit.ui.rect
import com.isycat.cardstudio.mtg.editor.ArtLayers
import com.isycat.cardstudio.mtg.editor.CardLayers
import com.isycat.cardstudio.mtg.model.LayerTags
import com.isycat.cardstudio.mtg.plugin.EditorSession
import com.isycat.cardstudio.mtg.render.CardExport
import com.isycat.cardstudio.mtg.render.CardScene

/** The card as the editor shows it: laid out as it's printed, its text fields edited where they're printed. */
internal fun cardView(session: EditorSession) = CardView(
    scenes = session.scenes,
    pictures = ArtLayers,
    layers = CardLayers::tags,
    exportScale = CardExport::scale,
    onCard = OnCardEditing(session.editor, session.fields, CardFieldEdits(session)),
) { ScenePreview(it.scene) }

/** A Magic [CardScene] as a [PreviewScene]. The White layer is drawn as a mask. */
private class ScenePreview(private val scene: CardScene) : PreviewScene {
    override val size: Size get() = scene.size

    override val cornerShare: Float = if (scene.clip == null) 0f else CORNER_SHARE

    override fun partAt(at: Offset): PreviewPart? = scene.partAt(at)?.let { PreviewPart(it.key, it.bounds) }

    override val hits: CardHitMap get() = scene.hits

    override fun boundsOf(key: String): Rect? = scene.boundsOf(key)

    override fun nameOf(key: String): String? = scene.parts.firstOrNull { it.key == key }?.label

    /** A text field's box as its hit map gives it; anything else, its parts' bounds. */
    override fun printedBox(key: String): Rect? = scene.hits.of(key)?.rect() ?: scene.boundsOf(key)

    override fun draw(scope: DrawScope, layer: String?) = scene.draw(scope, layer, asMask = layer == LayerTags.WHITE)

    override val drawings: List<String> = scene.parts.map { it.key }

    override fun drawPart(scope: DrawScope, index: Int) = scene.drawPart(scope, scene.parts[index])
}

// A card's 3mm corners on its 63mm width.
private const val CORNER_SHARE = 3f / 63f
