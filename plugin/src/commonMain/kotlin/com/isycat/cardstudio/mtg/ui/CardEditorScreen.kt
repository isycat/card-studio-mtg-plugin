package com.isycat.cardstudio.mtg.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.unit.dp
import com.isycat.cardstudio.kit.ui.CardEditorScreen
import com.isycat.cardstudio.kit.ui.EditorPanes
import com.isycat.cardstudio.kit.ui.LocalLabelWidth
import com.isycat.cardstudio.mtg.plugin.EditorSession

/** The card editor tab: the kit's screen with the face shown's design and artwork, the face, and its words. */
@Composable
fun CardEditorScreen(session: EditorSession) {
    val editor = session.editor
    LaunchedEffect(session) { session.scenes.follow({ editor.card?.let { it to editor.showing } }, { session.art.version }) }
    CompositionLocalProvider(LocalLabelWidth provides LabelColumnWidth) {
        CardEditorScreen(editor, session.actions, session.fields, session.sections) { card ->
            EditorPanes(
                left = { DesignPanel(session, card, session.icons, it) },
                preview = { CardPreview(session, it) },
                right = { TextPanel(session, card, session.icons, it) },
            )
        }
    }
}

// The panels' labels take less room than the kit's default, leaving more for the fields.
private val LabelColumnWidth = 92.dp
