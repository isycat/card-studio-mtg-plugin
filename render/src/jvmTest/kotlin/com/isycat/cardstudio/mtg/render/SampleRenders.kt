package com.isycat.cardstudio.mtg.render

import androidx.compose.ui.graphics.asSkiaBitmap
import com.isycat.cardstudio.mtg.model.CardCodec
import com.isycat.cardstudio.mtg.model.Face
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.importers.CardImporters
import java.io.File
import kotlin.test.BeforeTest
import kotlin.test.Test
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import org.junit.jupiter.api.Tag
import toolkit.files.FilePath

/**
 * Draws every card under `mtg.samplesDir` to a PNG in `mtg.samplesOut`, with the asset pack at `MTG_ASSETS`, for checking
 * renders by eye and against scans. Skipped when any of them isn't set.
 *
 * A card is a `.mtgcard` file, or a card database's card (`.json`, read as an import is). A web picture the card names is
 * read from a file beside it named for the card instead (`<name>-art.jpg` or `.png`). A scan beside it
 * (`<name>-scan.jpg` or `.png`) gets a side-by-side `<name>-compare.png` as well: the scan left, the render right.
 * A double-faced card's back is drawn to `<name>-back.png`, its pictures and scan named `<name>-back-art` and
 * `<name>-back-scan` (and the front's may be named `-front-art` and `-front-scan`).
 */
@Tag("samples")
class SampleRenders {
    @BeforeTest
    fun graphics() = useComposeGraphics()

    @Test
    fun renderSamples() {
        val dir = System.getProperty("mtg.samplesDir")?.let(::File)?.takeIf { it.isDirectory } ?: return
        val out = System.getProperty("mtg.samplesOut")?.let(::File) ?: return
        val assets = System.getenv("MTG_ASSETS")?.let(::File) ?: return
        out.mkdirs()
        val pack = AssetPack.of(FilePath.of(assets.path))
        val renderer = CardRenderer(pack)
        dir.walk().filter { it.isFile && (it.extension == "mtgcard" || it.extension == "json") }.sortedBy { it.path }.forEach { f ->
            val card = runCatching { cardOf(f) }.getOrElse {
                println("${f.name}: couldn't read it: ${it.message}")
                return@forEach
            }
            for (face in if (card.back != null) Face.entries else listOf(Face.FRONT)) {
                val name = f.nameWithoutExtension + if (face == Face.BACK) "-back" else ""
                val t0 = System.nanoTime()
                val scene = renderer.scene(card, FolderPictures(pack, f.parentFile), YEAR, face)
                val t1 = System.nanoTime()
                val image = CardExport.draw(scene, height = SAMPLE_HEIGHT)
                val t2 = System.nanoTime()
                File(out, "$name.png").writeBytes(CardExport.png(image))
                val scan = if (face == Face.BACK) beside(f, "back-scan") else beside(f, "scan") ?: beside(f, "front-scan")
                scan?.let { compare(it, Image.makeFromBitmap(image.asSkiaBitmap()), File(out, "$name-compare.png")) }
                println("$name: scene ${(t1 - t0) / MS} ms, draw ${(t2 - t1) / MS} ms, missing ${scene.missing}")
            }
        }
    }

    // The card in [f], each face's web artwork swapped for the picture saved beside it.
    private fun cardOf(f: File): MtgCard {
        val card = if (f.extension == "json") CardImporters.import(f.readText()).card else CardCodec.decode(f.readText())
        fun MtgCard.withArt(art: File?) = if (art == null) {
            this
        } else {
            copy(art = this.art.map { if (CardCodec.isWeb(it.source)) it.copy(source = art.absolutePath) else it })
        }
        return card.withArt(beside(f, "art") ?: beside(f, "front-art")).copy(back = card.back?.withArt(beside(f, "back-art")))
    }

    private fun beside(f: File, suffix: String): File? =
        listOf("jpg", "jpeg", "png").map { File(f.parentFile, "${f.nameWithoutExtension}-$suffix.$it") }.firstOrNull { it.isFile }

    // [scan] and [render] side by side at the same height, the scan left.
    private fun compare(scan: File, render: Image, to: File) {
        val scanned = Image.makeFromEncoded(scan.readBytes())
        val h = COMPARE_HEIGHT.toFloat()
        val scanW = scanned.width * h / scanned.height
        val renderW = render.width * h / render.height
        val surface = Surface.makeRasterN32Premul((scanW + GAP + renderW).toInt(), COMPARE_HEIGHT)
        surface.canvas.clear(BACKDROP)
        surface.canvas.drawImageRect(scanned, whole(scanned), Rect.makeXYWH(0f, 0f, scanW, h), FrameCompositor.SAMPLING, null, true)
        surface.canvas.drawImageRect(
            render,
            whole(render),
            Rect.makeXYWH(scanW + GAP, 0f, renderW, h),
            FrameCompositor.SAMPLING,
            null,
            true,
        )
        surface.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)?.bytes?.let(to::writeBytes)
    }

    private fun whole(image: Image) = Rect.makeWH(image.width.toFloat(), image.height.toFloat())

    private companion object {
        const val YEAR = 2026
        const val SAMPLE_HEIGHT = 2814
        const val COMPARE_HEIGHT = 1400
        const val GAP = 24f
        const val BACKDROP = 0xFF202020.toInt()
        const val MS = 1_000_000
    }
}
