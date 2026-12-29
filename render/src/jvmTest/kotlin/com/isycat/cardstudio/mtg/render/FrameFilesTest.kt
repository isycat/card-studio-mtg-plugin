package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.mtg.model.CardLayouts
import com.isycat.cardstudio.mtg.model.Design
import com.isycat.cardstudio.mtg.model.FaceIcons
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.render.frame.FrameLayer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * Every frame the editor's pickers can ask for (frame, layout, faces, their kind and icons, colours, looks) is drawn from
 * files the frame pack has. `frame-files.txt` lists the pack's frames and cut layers; nothing is drawn here.
 */
class FrameFilesTest {
    private val files = checkNotNull(javaClass.getResource("/frame-files.txt")).readText().lines().toSet()
    private val renderer = CardRenderer(AssetPack(emptyList()))

    private fun missing(frame: FrameCombinations.Frame): List<String> {
        val grades = FrameGrades.BUNDLED.at(frame.era)
        return frame.layers.flatMap { layer ->
            val cut = FrameCuts.Index.BUNDLED.of(layer, grades)?.takeIf { layer.copy == null }
            val pictures = if (layer.copy != null || FrameLayer.fillOf(layer.src) != null) layer.masks else layer.masks + layer.src
            if (cut != null) listOf(cut.file).filter { it != FrameCuts.NOTHING } else pictures
        }.filter { it !in files && !AssetPack.BUNDLED.has(it) }
    }

    @Test
    fun `every choice in every picker has its files`() {
        val types = listOf("Creature", "Artifact", "Land", "Artifact — Vehicle")
        val faces = types.flatMap { type -> listOf(FaceIcons.TRIANGLES, FaceIcons.MODAL).map { twoFaced(type, it) } } +
            FaceIcons.ALL.map { twoFaced("Creature", it) }
        val layouts = CardLayouts.ALL.map { MtgCard(design = Design(layout = it), type = "Creature", pt = "2/2") }
        val frames = FrameCombinations.frames(faces + layouts)
        assertEquals(emptyMap(), frames.flatMap(::missing).groupingBy { it }.eachCount())
    }

    @Test
    fun `a frame there is no picture of names the one shown`() {
        val plain = MtgCard(type = "Creature", cost = "[1]", pt = "1/1")
        assertNull(renderer.borrowed(plain))
        assertEquals(
            "the artifact frame with Nyx stars",
            renderer.borrowed(
                plain.copy(type = "Artifact — Vehicle").with {
                    copy(enchantment = true)
                },
            ),
        )
        assertNotNull(renderer.borrowed(plain.with { copy(layout = CardLayouts.SAGA, snow = true) }))
        assertNull(renderer.borrowed(plain.with { copy(frame = Design.FRAME_1997, snow = true) }))
    }

    private fun MtgCard.with(change: Design.() -> Design) = copy(design = design.change())

    private fun twoFaced(type: String, icons: String) =
        MtgCard(design = Design(faceIcons = icons), type = type, pt = "2/2", back = MtgCard(type = type, pt = "2/2"))
}
