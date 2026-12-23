package com.isycat.cardstudio.mtg.plugin

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.KeyEvent
import com.isycat.cardstudio.generator.GeneratorHost
import com.isycat.cardstudio.generator.GeneratorMenuItem
import com.isycat.cardstudio.kit.editor.CardEditorSession
import com.isycat.cardstudio.kit.editor.PluginPrefs
import com.isycat.cardstudio.kit.editor.SceneBuilder
import com.isycat.cardstudio.kit.ui.PartFields
import com.isycat.cardstudio.kit.ui.PreviewView
import com.isycat.cardstudio.kit.ui.SectionStates
import com.isycat.cardstudio.mtg.editor.ArtStore
import com.isycat.cardstudio.mtg.editor.BuiltScene
import com.isycat.cardstudio.mtg.editor.CardEditor
import com.isycat.cardstudio.mtg.editor.EditorActions
import com.isycat.cardstudio.mtg.editor.SceneRenderer
import com.isycat.cardstudio.mtg.editor.designPictures
import com.isycat.cardstudio.mtg.model.Face
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.render.AssetPack
import com.isycat.cardstudio.mtg.ui.FieldIcons
import com.isycat.cardstudio.mtg.ui.Parts
import com.isycat.cardstudio.mtg.ui.Sections
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Everything the card editor tab keeps while cardSTUDIO runs, for one [host]: the card and its history, its pictures,
 * the preview's view and the panels' state. It lives as long as the tab, so switching tabs loses nothing.
 */
class EditorSession(override val host: GeneratorHost, scope: CoroutineScope? = null) : CardEditorSession<MtgCard> {
    val scope: CoroutineScope = scope ?: CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** The design pictures ([designPictures]). */
    val pack: AssetPack = designPictures(host)
    val prefs = PluginPrefs.of(host, MtgGenerator.ID, "cardSTUDIO MTG plugin preferences")
    val art = ArtStore(pack)
    val editor = CardEditor(prefs, art)
    val renderer = SceneRenderer(art)
    val scenes = SceneBuilder<Pair<MtgCard, Face>, BuiltScene>(
        "mtg-cards",
        prepare = { (card, face) -> renderer.prepare(card, face) },
    ) { (card, face) -> renderer.build(card, face) }
    override val actions = EditorActions(editor, scenes, host, this.scope)
    val icons = FieldIcons.of(pack)
    val view = PreviewView()
    val sections = SectionStates(startCollapsed = setOf(Sections.MISC))
    val fields = PartFields(editor, Parts)

    /** True while the preview has keyboard focus, so Delete removes the picked picture rather than text. */
    var previewFocused by mutableStateOf(false)

    init {
        editor.newCard(actions.starter(), blank = true)
    }

    /** The card's file commands, for the shell's menu and the preview's file menu: the kit's. */
    override val menuItems: List<GeneratorMenuItem> get() = actions.menuItems()

    /** The tab's shortcuts, for keys no field took (the kit's). */
    override fun onKeyEvent(event: KeyEvent): Boolean = actions.onKey(event, view, previewFocused)
}
