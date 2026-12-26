package com.isycat.cardstudio.mtg.plugin

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import com.isycat.cardstudio.generator.GeneratorHost
import com.isycat.cardstudio.kit.editor.SessionGenerator
import com.isycat.cardstudio.kit.platform.pause
import com.isycat.cardstudio.kit.ui.WhenMTG_FILESReady
import com.isycat.cardstudio.mtg.editor.EditorActions
import com.isycat.cardstudio.mtg.model.CardCodec
import com.isycat.cardstudio.mtg.model.MTG_FILES
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.render.FrameCuts
import com.isycat.cardstudio.mtg.render.FrameGrades
import com.isycat.cardstudio.mtg.ui.CardEditorScreen
import com.isycat.cardstudio.mtg.ui.ColorWheel

/** The card editor: a tab of cardSTUDIO's, on the desktop through [MtgPlugin] and in the web app. */
class MtgGenerator(newSession: (GeneratorHost) -> EditorSession = { EditorSession(it) }) :
    SessionGenerator<MtgCard, EditorSession>(newSession, CardCodec::decode) {
    override val id = ID
    override val title = "Magic: The Gathering Card"
    override val cardFiles = EditorActions.CARDS

    @Composable
    override fun Icon() = Icon(ColorWheel, null)

    override val tabIcon get() = ColorWheel

    // The fonts, symbols, masks and frame grades the editor starts with are the platform's to have ready first.
    @Composable
    override fun WhenReady(content: @Composable () -> Unit) = WhenMTG_FILESReady("mtg/", ::parse, content)

    private suspend fun parse() {
        pause()
        FrameGrades.BUNDLED
        pause()
        FrameCuts.Index.BUNDLED
        pause()
    }

    @Composable
    override fun Screen(session: EditorSession) = CardEditorScreen(session)

    companion object {
        const val ID = "com.isycat.cardstudio.mtg"
    }
}
