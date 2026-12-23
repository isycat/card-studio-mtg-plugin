package com.isycat.cardstudio.mtg.editor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.isycat.cardstudio.mtg.model.Design
import com.isycat.cardstudio.mtg.model.Face
import com.isycat.cardstudio.mtg.model.MtgCard

/**
 * The faces of the card [editor] has open. A double-faced card is edited a face at a time: [showing] is the face the
 * panels and the preview show, and the editor's edits change it.
 */
class CardFaces(private val editor: CardEditor) {
    /** The face asked for: the back only shows while the card has one, see [showing]. */
    private var asked by mutableStateOf(Face.FRONT)

    /** The face being shown and edited: the back of a double-faced card when it's picked, else the front. */
    val showing: Face get() = if (asked == Face.BACK && editor.card?.back != null) Face.BACK else Face.FRONT

    /** True when the open card has a back face. */
    val doubleFaced: Boolean get() = editor.card?.back != null

    /** Shows and edits [face] of a double-faced card. */
    fun show(face: Face) {
        if (face == showing) return
        asked = face
        editor.picked = null
    }

    /**
     * Gives the card a back face, as one undoable edit, and shows it: a blank card on the front's frame, with the
     * front's set and collector line.
     */
    fun addBack() {
        editor.edit(whole = true, name = "Add back face") { card ->
            card.back?.let { return@edit card }
            card.copy(back = MtgCard(design = Design(frame = card.design.frame, style = card.design.style), info = card.info))
        }
        show(Face.BACK)
    }

    /** Takes the back face away, as one undoable edit, and shows the front. */
    fun removeBack() {
        editor.edit(whole = true, name = "Remove back face") { it.copy(back = null) }
        show(Face.FRONT)
    }

    /** Goes back to the front, as for a card just opened. */
    fun reset() {
        asked = Face.FRONT
    }
}
