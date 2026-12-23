package com.isycat.cardstudio.mtg.editor

import com.isycat.cardstudio.kit.editor.CardDocument
import com.isycat.cardstudio.kit.editor.PluginPrefs
import com.isycat.cardstudio.mtg.model.CardCodec
import com.isycat.cardstudio.mtg.model.Face
import com.isycat.cardstudio.mtg.model.MtgCard

/**
 * The card being edited, and everything about it that isn't the card itself (see [CardDocument]), with the pictures it
 * uses in [art]. A double-faced card is edited a face at a time: [shown] is the face the panels and the preview show,
 * and [edit] changes it unless it's asked to change the whole card.
 */
class CardEditor(prefs: PluginPrefs, val art: ArtStore) : CardDocument<MtgCard>(prefs, art, CardCodec) {
    /** The card's faces: which one is shown and edited, and adding or taking away a back face. */
    val faces = CardFaces(this)

    /** The face being shown and edited: the back of a double-faced card when it's picked, else the front. */
    val showing: Face get() = faces.showing

    /** The face being shown and edited, as a card of its own. */
    override val shown: MtgCard? get() = card?.face(showing)

    // The back face while it's shown, kept apart in undo so typing on each face is its own step.
    override fun applied(card: MtgCard, change: (MtgCard) -> MtgCard, whole: Boolean, key: Any?): Pair<MtgCard, Any?> {
        val back = card.back?.takeIf { !whole && showing == Face.BACK } ?: return change(card) to key
        return card.copy(back = change(back)) to key?.let { "back:$it" }
    }

    override fun replaced() = faces.reset()

    override fun stepName(key: Any?): String = StepNames.of(key) ?: super.stepName(key)
}
