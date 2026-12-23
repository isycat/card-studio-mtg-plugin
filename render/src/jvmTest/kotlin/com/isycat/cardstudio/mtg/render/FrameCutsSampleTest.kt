package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.mtg.render.frame.FrameLayer
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.junit.jupiter.api.Tag
import java.io.File
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Holds the stacking of cut layers ([FrameCompositor]) to the old drawing ([FrameCutter]) on a sample of the frames the
 * frame picker can make ([FrameCombinations]) that has every kind of layer in every era, and every frame family: each frame drawn the old way
 * must match the same frame stacked from its layers' cuts, pixel for pixel. The pictures are made up, small, from each
 * path's name (noise, partly transparent; vector ones too), so no frame pack is needed; the cuts are made from them as
 * the frame cutter makes them ([FrameCutter.cut], [cropped]). The full check on the real pack is [FrameCutsCheck].
 *
 * Run with `gradlew :render:frameCutsSample` (about 7 minutes on 4 cores) after changing how frames are cut or stacked.
 */
@Tag("cutsSample")
class FrameCutsSampleTest {
    @Test
    fun `every kind of frame stacked from its cuts matches the old drawing`() {
        val started = System.currentTimeMillis()
        // Every frame is let go once the sample is taken: only the sample is kept.
        val (sample, total, eras) = FrameCombinations.frames(FrameCombinations.seeds(listOf(File("../samples")))).let { frames ->
            Triple(sampleOf(frames), frames.size, frames.map { it.era }.toSet())
        }
        println("${sample.size} of $total frames in the sample (${System.currentTimeMillis() - started} ms)")
        val pack = AssetPack(listOf(MadeUp))
        val cutters = sample.map { it.era }.distinct().associateWith { FrameCutter(pack, FrameGrades.BUNDLED.at(it)) }
        // Each frame is checked with its own layers' cuts alone, so only a few frames' cuts are in memory at once.
        val differing = sample.parallelStream().map { frame ->
            val cutter = cutters.getValue(frame.era)
            val cuts = HashMap<String, FrameCuts.Cut>()
            val files = HashMap<String, ByteArray>()
            frame.layers.forEach { layer ->
                val key = FrameCuts.keyOf(layer, cutter.grades) ?: return@forEach
                val image = cutter.cut(layer)
                val cut = image?.let { cropped(it) }
                image?.close()
                cuts[FrameCuts.idOf(key)] = when {
                    image == null -> FrameCuts.Cut(FrameCuts.UNCUT, 0, 0)
                    cut == null -> FrameCuts.Cut(FrameCuts.NOTHING, 0, 0)
                    else -> {
                        val file = FrameCuts.DIR + FrameCuts.idOf(key) + ".png"
                        files[file] = cut.first
                        FrameCuts.Cut(file, cut.second, cut.third)
                    }
                }
            }
            val cutPack = AssetPack(listOf(AssetPack.Root { files[it] }, MadeUp))
            val old = cutter.stack(frame.layers)
            val new = FrameCompositor(cutPack, cutter.grades, FrameCuts.Index(cuts)).compose(frame.layers)
            val pixels = differingPixels(old, new)
            old?.close()
            new?.close()
            frame to pixels
        }.toList().filter { it.second != 0 }
        println("${sample.size} of $total frames checked, ${differing.size} differ (${System.currentTimeMillis() - started} ms)")
        assertTrue(sample.map { it.era }.toSet() == eras, "every era is in the sample")
        assertEquals(emptyList(), differing.map { (f, n) -> "$n pixels: ${f.era} ${f.layers.map(FrameLayer::name)}" })
    }

    // A few frames, taken in a fixed order, that between them have, in each era, every kind of layer [frames] have (what
    // decides how it's cut and stacked: [kindOf]), and every frame family's pictures (the folders the layers are from).
    private fun sampleOf(frames: Set<FrameCombinations.Frame>): List<FrameCombinations.Frame> {
        val covered = HashSet<String>()
        val grades = HashMap<String, FrameGrades>()
        return frames.map { it.toString() to it }.sortedBy { it.first }.map { it.second }.filter { frame ->
            val graded = grades.getOrPut(frame.era) { FrameGrades.BUNDLED.at(frame.era) }
            val ids = frame.layers.flatMap { layer ->
                val folders = (listOf(layer.src) + layer.masks).map { "from " + it.substringBeforeLast('/') }
                listOf(frame.era + "|" + kindOf(layer, graded)) + folders
            }
            ids.any { it !in covered }.also { if (it) covered += ids }
        }
    }

    // What decides how [layer] is cut and stacked, its pictures aside.
    private fun kindOf(layer: FrameLayer, grades: FrameGrades): String = listOf(
        when {
            layer.copy != null -> "patch"
            FrameLayer.fillOf(layer.src) != null -> "fill"
            else -> layer.src.substringAfterLast('.')
        },
        layer.masks.joinToString(",") { it.substringAfterLast('.') },
        layer.bounds != null,
        layer.masksInBounds,
        layer.erase,
        layer.alpha < 1f,
        layer.tint != null,
        layer.grey,
        layer.blur > 0f,
        layer.linesOnly > 0f,
        layer.turn,
        grades.gradeOf(layer) != null,
    ).joinToString("|")

    // Made-up pictures for every path: noise with partly transparent pixels, the same for the same path each time.
    private object MadeUp : AssetPack.Root {
        override fun read(path: String): ByteArray {
            val random = Random(path.hashCode())
            return if (path.endsWith(".svg")) svg(random) else png(random)
        }

        private fun png(random: Random): ByteArray {
            val px = ByteArray(W * H * RGBA)
            for (i in px.indices step RGBA) {
                val a = if (random.nextInt(4) == 0) 0 else random.nextInt(256)
                // Premultiplied: no colour brighter than its alpha.
                for (c in 0 until ALPHA) px[i + c] = (if (a == 0) 0 else random.nextInt(a + 1)).toByte()
                px[i + ALPHA] = a.toByte()
            }
            return Image.makeRaster(ImageInfo(W, H, ColorType.RGBA_8888, ColorAlphaType.PREMUL), px, W * RGBA).use {
                checkNotNull(it.encodeToData(EncodedImageFormat.PNG)).bytes
            }
        }

        private fun svg(random: Random): ByteArray {
            val rects = (0 until SVG_RECTS).joinToString("") {
                val x = random.nextInt(W)
                val y = random.nextInt(H)
                "<rect x=\"$x\" y=\"$y\" width=\"${random.nextInt(1, W - x + 1)}\" height=\"${random.nextInt(1, H - y + 1)}\" " +
                    "fill=\"#%06x\" fill-opacity=\"%.2f\"/>".format(random.nextInt(0x1000000), random.nextFloat())
            }
            return "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 $W $H\">$rects</svg>".encodeToByteArray()
        }

        const val W = 67
        const val H = 94
        const val RGBA = 4
        const val ALPHA = 3
        const val SVG_RECTS = 12
    }
}
