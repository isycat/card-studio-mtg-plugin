package com.isycat.cardstudio.mtg.render

import org.junit.jupiter.api.Tag
import toolkit.files.FilePath
import java.io.File
import java.security.MessageDigest
import kotlin.test.Test

/**
 * The frame cutter: draws every layer a frame can have ([FrameCombinations]) once, from the pack's own pictures
 * ([FrameCutter]), cropped to the pixels it covers, into `mtg.cutsOut`: the cuts as `img/cuts/<hash>.png` (each
 * picture once, named by its contents), and the index, `frame-cuts.tsv` ([FrameCuts.Index]), which the plugin bundles.
 * Run with `gradlew :render:frameCuts` and `MTG_ASSETS` naming the frame pack; skipped when it isn't set. The seeds are
 * the sample cards and the cards under `mtg.cutsSeeds`.
 */
@Tag("cuts")
class FrameCutsTool {
    @Test
    fun cutFrames() {
        val out = System.getProperty("mtg.cutsOut")?.let(::File) ?: return
        val assets = System.getenv("MTG_ASSETS")?.let(::File)?.takeIf { it.isDirectory } ?: return
        val seedDirs = listOfNotNull(System.getProperty("mtg.samplesDir"), System.getProperty("mtg.cutsSeeds")).map(::File)
        val started = System.currentTimeMillis()
        val frames = FrameCombinations.frames(FrameCombinations.seeds(seedDirs))
        val layers = frames.flatMap { f -> f.layers.map { it to f.era } }.toSet()
        val keyed = layers.mapNotNull { (layer, era) ->
            FrameCuts.keyOf(layer, FrameGrades.BUNDLED.at(era))?.let { Triple(it, layer, era) }
        }
            .distinctBy { it.first }
        val patches = layers.map { it.first }.filter { it.copy != null }.distinct()
        println(
            "frames: ${frames.size}, layers: ${keyed.size} to cut, patches: ${patches.size} (${System.currentTimeMillis() - started} ms)",
        )
        patches.forEach { println("  patch: ${it.name}, masks ${it.masks}") }
        if (System.getProperty("mtg.cutsCount") != null) return

        val dir = File(out, FrameCuts.DIR).apply { mkdirs() }
        val pack = AssetPack.of(FilePath.of(assets.path))
        val cutters = HashMap<String, FrameCutter>()
        val cuts = HashMap<String, FrameCuts.Cut>()
        val missing = mutableListOf<String>()
        var empty = 0
        keyed.forEachIndexed { i, (key, layer, era) ->
            val cutter = cutters.getOrPut(era) { FrameCutter(pack, FrameGrades.BUNDLED.at(era)) }
            val image = cutter.cut(layer)
            if (image == null) {
                missing += layer.name + " (" + (listOf(layer.src) + layer.masks).joinToString() + ")"
                cuts[FrameCuts.idOf(key)] = FrameCuts.Cut(FrameCuts.UNCUT, 0, 0)
                return@forEachIndexed
            }
            val cropped = cropped(image)
            cuts[FrameCuts.idOf(key)] = if (cropped == null) {
                empty++
                FrameCuts.Cut(FrameCuts.NOTHING, 0, 0)
            } else {
                val (png, left, top) = cropped
                val name = FrameCuts.DIR + sha(png) + ".png"
                File(out, name).takeUnless { it.exists() }?.writeBytes(png)
                FrameCuts.Cut(name, left, top)
            }
            if (i % PROGRESS == 0) println("cut ${i + 1} of ${keyed.size}")
        }
        File(out, "frame-cuts.tsv").writeText(FrameCuts.Index(cuts).text())
        val files = dir.listFiles().orEmpty()
        println("cuts: ${cuts.size}, empty: $empty, files: ${files.size}, ${files.sumOf { it.length() } / MB} MB")
        println("not in the pack: ${missing.size}")
        missing.distinct().sorted().forEach { println("  missing: $it") }
    }

    private fun sha(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).take(HASH_BYTES).joinToString("") { "%02x".format(it) }

    private companion object {
        const val HASH_BYTES = 12
        const val PROGRESS = 200
        const val MB = 1024 * 1024
    }
}
