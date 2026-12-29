package com.isycat.cardstudio.mtg.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.isycat.cardstudio.kit.ui.CardEditorScreen
import com.isycat.cardstudio.kit.ui.CardFrame
import com.isycat.cardstudio.kit.ui.ChipChoice
import com.isycat.cardstudio.kit.ui.FramesNotice
import com.isycat.cardstudio.kit.ui.rememberPart
import com.isycat.cardstudio.mtg.model.Face
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.plugin.EditorSession
import com.isycat.compose.ditto.PanelSpec

/**
 * The card editor: the kit's screen with the face shown's design and artwork at the left and its words at the right, and
 * a switch between the faces of a double-faced card.
 */
@Composable
fun CardEditorScreen(session: EditorSession, modifier: Modifier = Modifier) {
    val editor = session.editor
    val faces = editor.faces
    val arrivals by session.pack.arrivals.collectAsState()
    LaunchedEffect(session) { session.scenes.follow({ editor.card to editor.showing }, { session.art.version to arrivals }) }
    val card = editor.shown
    val words = rememberPart(card.words())
    val icons = session.icons
    val pictures = remember(session) { ArtPanels(session) }
    CardEditorScreen(
        session,
        remember(session) { cardView(session) },
        listOf(PanelSpec(Sections.DESIGN, "Design") { DesignSection(session, words, icons) }) + pictures.of(card) +
            listOf(
                PanelSpec(Sections.CARD, "Card") { CardSection(session, words, icons) },
                PanelSpec(Sections.INFO, "Set and collector line") { InfoSection(session, words) },
                PanelSpec(Sections.MISC, "Misc") { MiscSection(session, card, icons) },
            ),
        modifier,
        notice = { FramesNotice(session.actions, session.scenes.scene?.frame ?: CardFrame.Own, it) },
        chips = { if (faces.doubleFaced) ChipChoice(FACES, editor.showing, faces::show) },
    )
}

/** This card without its pictures and the numbers under Misc: all that the panels of its design and words show. */
private fun MtgCard.words(): MtgCard =
    copy(art = emptyList(), misc = misc.copy(watermarkOpacity = 0.0, rulesSizeOffset = 0.0, textStyles = emptyMap()))

private val FACES = listOf(Face.FRONT to "Front", Face.BACK to "Back")
