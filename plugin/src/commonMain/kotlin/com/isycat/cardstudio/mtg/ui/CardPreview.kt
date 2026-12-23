package com.isycat.cardstudio.mtg.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.isycat.cardstudio.kit.card.CardHitMap
import com.isycat.cardstudio.kit.ui.CardPreviewPane
import com.isycat.cardstudio.kit.ui.OnCardEditing
import com.isycat.cardstudio.kit.ui.OverlaySurface
import com.isycat.cardstudio.kit.ui.PreviewPart
import com.isycat.cardstudio.kit.ui.PreviewScene
import com.isycat.cardstudio.kit.ui.Segmented
import com.isycat.cardstudio.kit.ui.ZoomBarRoom
import com.isycat.cardstudio.kit.ui.rect
import com.isycat.cardstudio.mtg.editor.ArtLayers
import com.isycat.cardstudio.mtg.editor.CardEditor
import com.isycat.cardstudio.mtg.editor.CardLayers
import com.isycat.cardstudio.mtg.model.Face
import com.isycat.cardstudio.mtg.model.LayerTags
import com.isycat.cardstudio.mtg.plugin.EditorSession
import com.isycat.cardstudio.mtg.render.CardExport
import com.isycat.cardstudio.mtg.render.CardScene

/**
 * The card preview: the kit's [CardPreviewPane] showing the face being edited, editing its text fields where they're
 * printed ([CardFieldEdits]), with a hint when the frame pack is missing and a face switch for double-faced cards.
 */
@Composable
fun CardPreview(session: EditorSession, modifier: Modifier = Modifier) {
    val editor = session.editor
    val shown = editor.shown
    val onCard = remember(shown, session.icons) {
        shown?.let { OnCardEditing(editor, session.fields, CardFieldEdits(session, it, session.icons)) }
    }
    CardPreviewPane(
        document = editor,
        actions = session.actions,
        view = session.view,
        scenes = session.scenes,
        preview = { ScenePreview(it.scene) },
        pictures = ArtLayers,
        layers = editor.shown?.let(CardLayers::tags).orEmpty(),
        menuItems = session.menuItems,
        opens = "Opens .mtgcard files, and imports cards from Scryfall, Card Conjurer, or card text copied from anywhere.",
        exportScale = CardExport::scale,
        onFocus = { session.previewFocused = it },
        onDeletePicked = session.actions::deletePicked,
        modifier = modifier,
        onCard = onCard,
    ) {
        Column(
            Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = 12.dp, end = ZoomBarRoom),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (session.scenes.scene?.frameMissing == true) FramesHint()
            if (editor.faces.doubleFaced) FaceSwitch(editor)
        }
    }
}

/** An MTG [CardScene] as a [PreviewScene]. The White layer is drawn as a mask. */
private class ScenePreview(private val scene: CardScene) : PreviewScene {
    override val size: Size get() = scene.size
    override val cornerShare: Float = if (scene.clip == null) 0f else CORNER_SHARE
    override val hits: CardHitMap get() = scene.hits

    override fun partAt(at: Offset): PreviewPart? = scene.partAt(at)?.let { PreviewPart(it.key, it.bounds) }

    override fun boundsOf(key: String): Rect? = scene.boundsOf(key)

    /** A text field's box as its hit map gives it; anything else, its parts' bounds. */
    override fun printedBox(key: String): Rect? = scene.hits.of(key)?.rect() ?: scene.boundsOf(key)

    override fun draw(scope: DrawScope, layer: String?) = scene.draw(scope, layer, asMask = layer == LayerTags.WHITE)

    override val drawings: List<String> = scene.parts.map { it.key }

    override fun drawPart(scope: DrawScope, index: Int) = scene.drawPart(scope, scene.parts[index])
}

/** Under a double-faced card: which face the preview shows and the panels edit. */
@Composable
private fun FaceSwitch(editor: CardEditor, modifier: Modifier = Modifier) {
    OverlaySurface(modifier) {
        Segmented(
            options = listOf(Face.FRONT to "Front", Face.BACK to "Back"),
            selected = editor.showing,
            onSelect = editor.faces::show,
            modifier = Modifier.width(FACE_SWITCH_WIDTH).padding(4.dp),
        )
    }
}

private val FACE_SWITCH_WIDTH = 168.dp

/** Says, without getting in the way, that the frame pictures aren't installed, so the card is drawn without one. */
@Composable
private fun FramesHint(modifier: Modifier = Modifier) {
    OverlaySurface(modifier) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp).widthIn(max = 320.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Outlined.Info, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Text(
                "The frame pack isn't installed yet, so the card is drawn without its frame.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

// A card's 3mm corners on its 63mm width.
private const val CORNER_SHARE = 3f / 63f
