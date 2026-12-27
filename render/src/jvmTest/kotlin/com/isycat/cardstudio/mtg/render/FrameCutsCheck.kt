package com.isycat.cardstudio.mtg.render

import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Surface
import org.junit.jupiter.api.Tag
import toolkit.files.FilePath
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Holds the frames stacked from the cuts ([FrameCompositor]) to the frames drawn the old way from the pack's own
 * pictures ([FrameCutter]): every frame [FrameCombinations] finds, with no artwork, must match pixel for pixel. Run with
 * `gradlew :render:frameCutsCheck` after `frameCuts`, with `MTG_ASSETS` naming the frame pack; skipped when it isn't set.
 * Each frame that differs is written to `mtg.cutsCheckOut`: the old frame, the new one and their difference (each
 * channel's difference times 32) side by side.
 */
@Tag("cutsCheck")
class FrameCutsCheck {
    @Test
    fun cutFramesMatch() {
        val cutsDir = System.getProperty("mtg.cutsOut")?.let(::File)?.takeIf { it.isDirectory } ?: return
        val out = System.getProperty("mtg.cutsCheckOut")?.let(::File) ?: return
        val assets = System.getenv("MTG_ASSETS")?.let(::File)?.takeIf { it.isDirectory } ?: return
        val seedDirs = listOfNotNull(System.getProperty("mtg.samplesDir"), System.getProperty("mtg.cutsSeeds")).map(::File)
        out.deleteRecursively()
        out.mkdirs()
        val index = FrameCuts.Index.parse(File(cutsDir, "frame-cuts.tsv").readText())
        val original = AssetPack.of(FilePath.of(assets.path))
        val cut = AssetPack.of(FilePath.of(cutsDir.path))
        val frames = FrameCombinations.frames(FrameCombinations.seeds(seedDirs)).sortedBy { it.toString() }
        val stride = System.getProperty("mtg.cutsCheckStride")?.toInt() ?: 1
        val checked = frames.filterIndexed { i, _ -> i % stride == 0 }
        val cutters = HashMap<String, FrameCutter>()
        val eras = checked.map { it.era }.distinct()
        eras.forEach { era -> cutters[era] = FrameCutter(original, FrameGrades.BUNDLED.at(era)) }
        val done = AtomicInteger()
        val differing = AtomicInteger()
        val started = System.currentTimeMillis()
        // Each frame's pictures are closed once compared: their pixels are native memory, which the garbage collector
        // would otherwise free only on its next run, and 16 threads fill tens of gigabytes before that.
        checked.parallelStream().forEach { frame ->
            val old = cutters.getValue(frame.era).stack(frame.layers)
            val new = FrameCompositor(cut, FrameGrades.BUNDLED.at(frame.era), index).compose(frame.layers)
            val pixels = differingPixels(old, new)
            if (pixels != 0) {
                val n = differing.incrementAndGet()
                val name = "frame-$n"
                File(out, "$name.txt").writeText(
                    "$pixels pixels differ\nera ${frame.era}\n" + frame.layers.joinToString("\n") {
                        it.toString()
                    },
                )
                if (old != null && new != null) File(out, "$name.png").writeBytes(sideBySide(old, new))
            }
            old?.close()
            new?.close()
            val d = done.incrementAndGet()
            if (d % PROGRESS ==
                0
            ) {
                println("checked $d of ${checked.size}, ${differing.get()} differ (${System.currentTimeMillis() - started} ms)")
            }
        }
        println("checked ${checked.size} of ${frames.size} frames, ${differing.get()} differ")
        assertEquals(0, differing.get(), "frames that differ are in $out")
    }

    // [old], [new] and their difference, amplified, side by side, as a PNG.
    private fun sideBySide(old: Image, new: Image): ByteArray {
        val w = old.width
        val h = old.height
        val pa = pixelsOf(old)
        val pb = pixelsOf(new)
        val diff = ByteArray(pa.size)
        for (i in pa.indices step RGBA) {
            for (ch in 0 until ALPHA) {
                val d = kotlin.math.abs((pa[i + ch].toInt() and BYTE) - (pb[i + ch].toInt() and BYTE)) + kotlin.math.abs(
                    (pa[i + ALPHA].toInt() and BYTE) - (pb[i + ALPHA].toInt() and BYTE),
                )
                diff[i + ch] = (d * AMPLIFY).coerceAtMost(BYTE).toByte()
            }
            diff[i + ALPHA] = BYTE.toByte()
        }
        Image.makeRaster(ImageInfo(w, h, ColorType.RGBA_8888, ColorAlphaType.PREMUL), diff, w * RGBA).use { diffImage ->
            Surface.makeRasterN32Premul(w * 3, h).use { surface ->
                surface.canvas.drawImage(old, 0f, 0f)
                surface.canvas.drawImage(new, w.toFloat(), 0f)
                surface.canvas.drawImage(diffImage, 2f * w, 0f)
                return surface.makeImageSnapshot().use { checkNotNull(it.encodeToData(EncodedImageFormat.PNG)).bytes }
            }
        }
    }

    private companion object {
        const val RGBA = 4
        const val ALPHA = 3
        const val BYTE = 255
        const val AMPLIFY = 32
        const val PROGRESS = 500
    }
}
