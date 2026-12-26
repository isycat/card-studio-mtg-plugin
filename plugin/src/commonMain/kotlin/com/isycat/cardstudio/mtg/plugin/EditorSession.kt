package com.isycat.cardstudio.mtg.plugin

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.isycat.cardstudio.kit.editor.CardPrefs
import com.isycat.cardstudio.kit.editor.CardSession
import com.isycat.cardstudio.kit.editor.CardStart
import com.isycat.cardstudio.kit.editor.SceneBuilder
import com.isycat.cardstudio.kit.ui.PanelOrder
import com.isycat.cardstudio.kit.ui.PartFields
import com.isycat.cardstudio.kit.ui.PicturePanelKeys
import com.isycat.cardstudio.mtg.editor.ArtStore
import com.isycat.cardstudio.mtg.editor.BuiltScene
import com.isycat.cardstudio.mtg.editor.CardEditor
import com.isycat.cardstudio.mtg.editor.EditorActions
import com.isycat.cardstudio.mtg.editor.SceneRenderer
import com.isycat.cardstudio.mtg.model.Face
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.render.AssetPack
import com.isycat.cardstudio.mtg.ui.CardEditorScreen
import com.isycat.cardstudio.mtg.ui.FieldIcons
import com.isycat.cardstudio.mtg.ui.Parts
import com.isycat.cardstudio.mtg.ui.Sections
import com.isycat.editormodule.extension.DocumentContext

/** Everything the editor of one open Magic card keeps: the card and its history, its pictures and how it's drawn. */
class EditorSession(context: DocumentContext, prefs: CardPrefs, start: CardStart<MtgCard>, private val cards: MagicCards) :
    CardSession<MtgCard>(context, prefs, PANELS) {
    /** The design pictures. */
    val pack: AssetPack = cards.pack
    val art = ArtStore(pack, context.files, context.scope)
    override val editor = CardEditor(start, art)

    /** Lays cards out and draws them. Made once the designs are loaded, when the editor shows. */
    private val renderer by lazy { SceneRenderer(art) }
    val scenes = SceneBuilder<Pair<MtgCard, Face>, BuiltScene>(
        cards.thread,
        prepare = { (card, face) -> renderer.prepare(card, face) },
    ) { (card, face) -> renderer.build(card, face) }
    override val actions = EditorActions(this, cards)
    override val fields = PartFields(editor, Parts)
    val icons: FieldIcons get() = cards.icons

    @Composable
    override fun Screen(modifier: Modifier) = CardEditorScreen(this, modifier)

    private companion object {
        val PANELS = PanelOrder(
            left = listOf(Sections.DESIGN) + PicturePanelKeys.ALL,
            right = listOf(Sections.CARD, Sections.INFO, Sections.MISC),
            folded = setOf(Sections.MISC),
        )
    }
}
