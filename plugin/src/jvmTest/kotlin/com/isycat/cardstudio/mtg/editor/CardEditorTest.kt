package com.isycat.cardstudio.mtg.editor

import com.isycat.cardstudio.kit.editor.PluginPrefs
import com.isycat.cardstudio.mtg.model.CardCodec
import com.isycat.cardstudio.mtg.model.Face
import com.isycat.cardstudio.mtg.model.FaceIcons
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.render.AssetPack
import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CardEditorTest {
    private val dir: File = Files.createTempDirectory("mtg-editor").toFile()
    private val editor = CardEditor(PluginPrefs(File(dir, PluginPrefs.FILE_NAME)), ArtStore(AssetPack.of()))

    @Test
    fun `typing into one field is one step to undo, and redo brings it back`() {
        editor.newCard(MtgCard(name = ""))
        "Elf".forEachIndexed { i, _ -> editor.edit("name") { it.copy(name = "Elf".take(i + 1)) } }
        editor.edit("pt") { it.copy(pt = "1/1") }
        editor.undo()
        assertEquals("Elf", editor.card?.name)
        assertEquals("", editor.card?.pt)
        editor.undo()
        assertEquals("", editor.card?.name)
        editor.redo()
        assertEquals("Elf", editor.card?.name)
    }

    @Test
    fun `a saved card is clean until it's changed, and is remembered`() {
        val file = File(dir, "Llanowar Elves.mtgcard")
        CardCodec.write(MtgCard(name = "Llanowar Elves"), file)
        assertTrue(editor.open(file).isSuccess)
        assertFalse(editor.dirty)
        editor.edit { it.copy(pt = "1/1") }
        assertTrue(editor.dirty)
        assertTrue(editor.save().isSuccess)
        assertFalse(editor.dirty)
        assertEquals("1/1", CardCodec.read(file).pt)
        assertEquals(listOf(file.absoluteFile), editor.prefs.recentCards.map { it.absoluteFile })
    }

    @Test
    fun `the blank card the editor starts on is fresh, with nothing to save, until it's edited`() {
        editor.newCard(MtgCard(), blank = true)
        assertTrue(editor.fresh)
        assertFalse(editor.dirty)
        editor.edit("name") { it.copy(name = "Grizzly Bears") }
        assertFalse(editor.fresh)
        assertTrue(editor.dirty)
    }

    @Test
    fun `a back face is added, edited and taken away a face at a time, and each step undoes`() {
        editor.newCard(MtgCard(name = "Delver of Secrets", cost = "[blue]"))
        editor.faces.addBack()
        assertEquals(Face.BACK, editor.showing)
        editor.edit("name") { it.copy(name = "Insectile Aberration") }
        assertEquals("Delver of Secrets", editor.card?.name)
        assertEquals("Insectile Aberration", editor.shown?.name)
        // The same field on the other face is its own step.
        editor.faces.show(Face.FRONT)
        editor.edit("name") { it.copy(name = "Delver") }
        editor.undo()
        assertEquals("Delver of Secrets", editor.card?.name)
        assertEquals("Insectile Aberration", editor.card?.back?.name)
        // Whole-card edits change the front's design whichever face is shown.
        editor.faces.show(Face.BACK)
        editor.edit(whole = true) { it.copy(design = it.design.copy(faceIcons = FaceIcons.SPARK)) }
        assertEquals(FaceIcons.SPARK, editor.card?.design?.faceIcons)
        assertEquals(null, editor.shown?.design?.faceIcons)
        editor.faces.removeBack()
        assertEquals(Face.FRONT, editor.showing)
        assertEquals(null, editor.card?.back)
        editor.undo()
        assertEquals("Insectile Aberration", editor.card?.back?.name)
    }
}
