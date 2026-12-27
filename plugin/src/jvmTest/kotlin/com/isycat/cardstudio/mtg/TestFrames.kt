package com.isycat.cardstudio.mtg

import com.isycat.cardstudio.kit.editor.FramesFolder
import com.isycat.cardstudio.mtg.editor.ArtStore
import com.isycat.cardstudio.mtg.editor.SceneRenderer
import com.isycat.cardstudio.mtg.model.Face
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.plugin.MagicCards
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import toolkit.files.systemFiles
import java.awt.BasicStroke
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** Drawn frame pictures in place of the real ones: a grey band round the card's edge for every picture a card asks for. */
internal object TestFrames {
    private const val W = 402
    private const val H = 563
    private const val BAND = 26f

    /** Writes the frame pictures [cards] ask [game] for into its [folder]. */
    fun write(game: MagicCards, folder: File, cards: List<MtgCard>) {
        val renderer = SceneRenderer(ArtStore(game.pack, systemFiles, CoroutineScope(Dispatchers.Unconfined)))
        for (card in cards) {
            for (face in Face.entries) {
                renderer.build(card, face).scene.missing.forEach { save(folder.resolve("${FramesFolder.FRAMES}/$it")) }
            }
        }
        game.readFrames()
    }

    private fun save(file: File) {
        file.parentFile.mkdirs()
        if (file.extension == "svg") {
            file.writeText("""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 $W $H"><rect width="$W" height="$BAND"/></svg>""")
            return
        }
        val image = BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB)
        image.createGraphics().apply {
            color = Color(0x6E6E78)
            stroke = BasicStroke(BAND)
            drawRect(0, 0, W, H)
            dispose()
        }
        ImageIO.write(image, "png", file)
    }
}
