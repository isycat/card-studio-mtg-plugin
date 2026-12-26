package com.isycat.cardstudio.mtg.editor

import com.isycat.cardstudio.mtg.model.Face
import com.isycat.cardstudio.mtg.model.FaceIcons
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.session
import kotlin.test.Test
import kotlin.test.assertEquals

class CardEditorTest {
    @Test
    fun `a back face is added, edited and taken away a face at a time, and each step undoes`() {
        val editor = MtgCard(name = "Delver of Secrets", cost = "[blue]").session().editor
        editor.faces.addBack()
        assertEquals(Face.BACK, editor.showing)
        editor.edit("name") { it.copy(name = "Insectile Aberration") }
        assertEquals("Delver of Secrets", editor.card.name)
        assertEquals("Insectile Aberration", editor.shown.name)
        // The same field on the other face is its own step.
        editor.faces.show(Face.FRONT)
        editor.edit("name") { it.copy(name = "Delver") }
        editor.history.undo()
        assertEquals("Delver of Secrets", editor.card.name)
        assertEquals("Insectile Aberration", editor.card.back?.name)
        // Whole-card edits change the front's design whichever face is shown.
        editor.faces.show(Face.BACK)
        editor.edit(whole = true, name = "Face icons") { it.copy(design = it.design.copy(faceIcons = FaceIcons.SPARK)) }
        assertEquals(FaceIcons.SPARK, editor.card.design.faceIcons)
        assertEquals(null, editor.shown.design.faceIcons)
        editor.faces.removeBack()
        assertEquals(Face.FRONT, editor.showing)
        assertEquals(null, editor.card.back)
        editor.history.undo()
        assertEquals("Insectile Aberration", editor.card.back?.name)
    }
}
