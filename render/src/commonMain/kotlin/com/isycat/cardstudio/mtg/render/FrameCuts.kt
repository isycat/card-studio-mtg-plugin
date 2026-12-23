package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.kit.io.BundledFiles
import com.isycat.cardstudio.kit.pictures.storedPixelsOf
import com.isycat.cardstudio.mtg.render.frame.FrameLayer
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo

/**
 * The frame layers cut ahead of time. Each layer a frame stacks is drawn once, offline, by the frame cutter
 * (`gradlew :render:frameCuts`): its picture cut to its masks, in its grade or tint, turned as it's turned, cropped to
 * the pixels it covers. The cuts are PNGs in the asset pack, under [DIR], named by their contents, so the same cut is
 * kept once. At run time a frame is only stacked from them ([FrameCompositor]).
 *
 * [Index] says which cut each layer draws, by its [keyOf]; the plugin bundles it, as `mtg/frame-cuts.tsv`.
 */
object FrameCuts {
    /** Where the cuts are in the asset pack. */
    const val DIR = "img/cuts/"

    /** The file of a layer that draws nothing: it's stacked as drawn, with no picture. */
    const val NOTHING = "-"

    /** The file of a layer whose pictures the pack didn't have when it was cut: it's missing. */
    const val UNCUT = "?"

    /** Where the plugin bundles the index. */
    const val INDEX = "mtg/frame-cuts.tsv"

    /**
     * What [layer] draws before it's stacked, as text: everything that decides its pixels, and [grades]' grade for it.
     * How it's stacked (its alpha, whether it erases) isn't part of it. Null for a patch, which copies the frame stacked
     * under it and so can't be cut ahead of time. Numbers are written as their bits, the same on every platform.
     */
    fun keyOf(layer: FrameLayer, grades: FrameGrades): String? {
        if (layer.copy != null) return null
        val grade = grades.gradeOf(layer)?.let { g -> (g.gain + g.offset).joinToString(",") { bits(it) } }
        return listOf(
            layer.src,
            layer.masks.joinToString(","),
            layer.bounds?.let { b -> listOf(b.x, b.y, b.w, b.h).joinToString(",") { bits(it) } }.orEmpty(),
            if (layer.masksInBounds) "in" else "",
            layer.tint?.toUInt()?.toString(HEX).orEmpty(),
            if (layer.grey) "grey" else "",
            bits(layer.blur),
            bits(layer.linesOnly),
            layer.turn.name,
            grade.orEmpty(),
        ).joinToString("|")
    }

    /** [key] ([keyOf]) shortened to 16 hex digits (64-bit FNV-1a of its UTF-8 bytes), as the index lists it. */
    fun idOf(key: String): String {
        var hash = FNV_OFFSET
        for (b in key.encodeToByteArray()) {
            hash = (hash xor (b.toLong() and BYTE)) * FNV_PRIME
        }
        return hash.toULong().toString(HEX).padStart(ID_DIGITS, '0')
    }

    private fun bits(f: Float): String = f.toRawBits().toUInt().toString(HEX)

    /**
     * A cut's file as its picture. The cutter writes each cut's premultiplied pixels into the PNG as they are, so they're
     * read back as they are: no conversion either way, which could round a pixel differently on another platform.
     */
    fun pictureOf(bytes: ByteArray): Image? = storedPixelsOf(bytes)

    /** [rgba] (premultiplied RGBA pixels, [width] × [height]) as a cut's file, written as they are ([pictureOf]). */
    fun fileOf(rgba: ByteArray, width: Int, height: Int): ByteArray {
        val image = Image.makeRaster(ImageInfo(width, height, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL), rgba, width * RGBA)
        return checkNotNull(image.encodeToData(EncodedImageFormat.PNG)) { "The cut couldn't be encoded" }.bytes
    }

    /** One cut: its [file] in the pack, and where its top left corner goes on the card. */
    data class Cut(val file: String, val left: Int, val top: Int)

    /** Which cut each layer draws, by [idOf] of its [keyOf]. */
    class Index(private val cuts: Map<String, Cut>) {
        /** The cut [layer] draws with [grades]' grade; null for a patch, or a layer that wasn't cut. */
        fun of(layer: FrameLayer, grades: FrameGrades): Cut? = entry(layer, grades)?.takeIf { it.file != UNCUT }

        /** [layer]'s entry, [UNCUT] ones too; null for a patch, or a layer the index doesn't list. */
        fun entry(layer: FrameLayer, grades: FrameGrades): Cut? = keyOf(layer, grades)?.let { cuts[idOf(it)] }

        /** The index as its file has it: one cut a line, `id`, `file`, `left`, `top`, tab separated, sorted by id. */
        fun text(): String = cuts.entries.sortedBy { it.key }.joinToString("") { (id, c) -> "$id\t${c.file}\t${c.left}\t${c.top}\n" }

        companion object {
            /** The index the plugin bundles; empty when it has none. */
            val BUNDLED: Index by lazy { BundledFiles.read(INDEX)?.decodeToString()?.let(::parse) ?: Index(emptyMap()) }

            /** The index in [text] ([Index.text]'s format). */
            fun parse(text: String): Index = Index(
                text.lineSequence().filter { it.isNotBlank() }.associate { line ->
                    val (id, file, left, top) = line.split('\t')
                    id to Cut(file, left.toInt(), top.toInt())
                },
            )
        }
    }

    private const val RGBA = 4
    private const val HEX = 16
    private const val ID_DIGITS = 16
    private const val BYTE = 0xFFL
    private const val FNV_OFFSET = -0x340d631b7bdddcdbL
    private const val FNV_PRIME = 0x100000001b3L
}
