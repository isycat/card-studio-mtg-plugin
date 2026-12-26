package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.mtg.model.CardCodec
import com.isycat.cardstudio.mtg.model.Face
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.importers.CardImporters
import com.isycat.cardstudio.mtg.render.frame.FrameLayer
import com.isycat.cardstudio.mtg.render.frame.SagaFrames
import java.io.File
import kotlin.test.BeforeTest
import kotlin.test.Test
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.junit.jupiter.api.Tag
import toolkit.files.FilePath

/**
 * Records, for every card under `mtg.auditDir` that has a scan beside it, which frame piece shows at each pixel of its
 * frame, for `tools/frame_grades.py` to measure print's colours of each piece against the pack's. Run with
 * `gradlew :render:frameAudit -PauditDir=<cards>` (and `MTG_ASSETS` naming the frame pack); skipped when they aren't set.
 *
 * For each card face it writes to `mtg.auditOut`: `<name>.png`, the card drawn without grades; `<name>.owner.png`, a grey
 * picture whose value at each pixel is the piece showing there (0 for none: the art, the text and anything else drawn
 * over the frame); and `<name>.keys.txt`, the pieces' keys ([FrameGrades.keyOf]), the first for value 1. A piece owns
 * only the pixels it covers fully, with nothing over it.
 */
@Tag("calibration")
class FrameAudit {
    @BeforeTest
    fun graphics() = useComposeGraphics()

    @Test
    fun auditFrames() {
        val dir = System.getProperty("mtg.auditDir")?.let(::File)?.takeIf { it.isDirectory } ?: return
        val out = System.getProperty("mtg.auditOut")?.let(::File) ?: return
        val assets = System.getenv("MTG_ASSETS")?.let(::File) ?: return
        out.mkdirs()
        val pack = AssetPack.of(FilePath.of(assets.path))
        val auditor = Auditor(pack, CardRenderer(pack, FrameGrades.NONE), FrameCutter(pack, FrameGrades.NONE))
        dir.walk().filter { it.isFile && (it.extension == "mtgcard" || it.extension == "json") }.sortedBy { it.path }.forEach { f ->
            val card = runCatching { cardOf(f) }.getOrNull() ?: return@forEach
            facesOf(card).filter { scanOf(f, it) != null }.forEach { face ->
                val name = f.nameWithoutExtension + if (face == Face.BACK) "-back" else ""
                auditor.audit(card, face, f.parentFile, File(out, name))
                println("$name: audited")
            }
        }
    }

    /** Draws a card's face without grades and works out which frame piece shows where. */
    private class Auditor(private val pack: AssetPack, private val renderer: CardRenderer, private val frames: FrameCutter) {
        fun audit(card: MtgCard, face: Face, cardDir: File, to: File) {
            val scene = renderer.scene(card, FolderPictures(pack, cardDir), YEAR, face)
            File(to.path + ".png").writeBytes(CardExport.png(CardExport.draw(scene, height = H)))
            val owners = Owners()
            // What's drawn over the frame, top first: the chapter badges own what they cover, the rest only hides the frame.
            val parts = CardExport.parts(scene, height = H)
            val frameAt = parts.indexOfLast { it.part.key == "frame" || it.part.label in FRAME_LABELS }
            parts.drop(frameAt + 1).asReversed().forEach { p ->
                val key = if (p.part.key == "frame:chapters") FrameGrades.keyOf(SagaFrames.CHAPTER) else null
                val alpha = { x: Int, y: Int -> if (x in 0 until p.width && y in 0 until p.height) alphaAt(p, x, y) else 0 }
                owners.claim(key, alpha, Offset(p.left, p.top))
            }
            // The frame's pieces, top first: each owns what it covers fully that nothing above it touches.
            renderer.frameLayers(card, face).forEach { layer -> claimLayer(owners, layer) }
            File(to.path + ".owner.png").writeBytes(owners.png())
            File(to.path + ".keys.txt").writeText(owners.keys.joinToString("\n"))
        }

        private fun claimLayer(owners: Owners, layer: FrameLayer) {
            val alpha = alphaOf(frames.stack(listOf(layer)) ?: return)
            owners.claim(FrameGrades.keyOf(layer), { x, y -> alpha[y * W + x].toInt() and BYTE }, Offset(0, 0))
        }

        // [p]'s alpha at ([x], [y]) in its own picture.
        private fun alphaAt(p: PartPicture, x: Int, y: Int) = p.rgba[(y * p.width + x) * RGBA + 3].toInt() and BYTE
    }

    /** Where a picture sits on the card: its top left corner. */
    private data class Offset(val left: Int, val top: Int)

    /** The pieces that own the card's pixels so far, claimed top first, and what's already covered. */
    private class Owners {
        val keys = mutableListOf<String>()
        private val owner = ByteArray(W * H)
        private val covered = BooleanArray(W * H)

        // [key]'s piece (or something with none) drawn with [alpha] at each card pixel: it owns what it covers fully and
        // nothing above touches, and hides everything under what it touches at all.
        fun claim(key: String?, alpha: (Int, Int) -> Int, at: Offset) {
            val index = key?.let { k -> (keys.indexOf(k).takeIf { it >= 0 } ?: keys.size.also { keys += k }) + 1 }
            for (i in 0 until W * H) {
                val a = alpha(i % W - at.left, i / W - at.top)
                if (index != null && a >= OPAQUE && !covered[i]) owner[i] = index.toByte()
                if (a > CLEAR) covered[i] = true
            }
        }

        fun png(): ByteArray {
            val bitmap = Bitmap()
            bitmap.installPixels(ImageInfo(W, H, ColorType.GRAY_8, ColorAlphaType.OPAQUE), owner, W)
            return checkNotNull(Image.makeFromBitmap(bitmap).encodeToData(EncodedImageFormat.PNG)).bytes
        }
    }

    private fun facesOf(card: MtgCard) = if (card.back != null) Face.entries else listOf(Face.FRONT)

    private fun scanOf(f: File, face: Face): File? =
        if (face == Face.BACK) beside(f, "back-scan") else beside(f, "scan") ?: beside(f, "front-scan")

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

    private companion object {
        const val YEAR = 2026
        const val W = 2010
        const val H = 2814
        const val RGBA = 4
        const val BYTE = 0xFF
        const val OPAQUE = 250
        const val CLEAR = 4
        val FRAME_LABELS = setOf("Frame", "Frame boxes")

        fun alphaOf(image: Image): ByteArray {
            val bitmap = Bitmap.makeFromImage(image)
            val info = ImageInfo(W, H, ColorType.ALPHA_8, ColorAlphaType.PREMUL)
            return checkNotNull(bitmap.readPixels(info, W, 0, 0)) { "The frame piece couldn't be read" }
        }
    }
}
