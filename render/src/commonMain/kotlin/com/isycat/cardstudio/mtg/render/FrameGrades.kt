package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.kit.io.BundledFiles
import com.isycat.cardstudio.mtg.render.frame.FrameLayer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.jetbrains.skia.ColorFilter
import org.jetbrains.skia.ColorMatrix

/**
 * How print's frame pieces differ from the pack's pictures of them, measured: for each piece (a frame layer's picture
 * and the mask it's cut with, or a picture drawn on its own, by [keyOf]), each channel's gain and offset that bring the
 * pack's colour and contrast to print's. A piece it doesn't name is drawn as the pack has it.
 *
 * Some pieces print differently from a day on (Foundations' blue bars and green pinlines, late 2024): [since] holds the
 * grades that replace these for cards printed from that day ([at]), and for new designs, which are today's.
 *
 * The bundled grades are `mtg/frame-grades.json`, which `tools/frame_grades.py` fits to the scans of printed cards
 * (from what `gradlew :render:frameAudit` records of each card's frame).
 */
class FrameGrades(private val grades: Map<String, Grade>, private val since: Era? = null) {
    /** One piece's grade: each channel (red, green, blue) times its [gain], plus its [offset] (of 255). */
    @Serializable
    data class Grade(val gain: List<Float>, val offset: List<Float>, val cards: List<String> = emptyList())

    /** The grades that replace the others' for cards printed from [date] (`2024-11-15`) on. */
    @Serializable
    data class Era(val date: String, val grades: Map<String, Grade>)

    @Serializable
    private data class GradesFile(val grades: Map<String, Grade>, val since: Era? = null)

    private val filters = grades.mapValues { (_, g) -> filterOf(g) }

    /** The grade for [layer], or null when it has none. */
    fun of(layer: FrameLayer): ColorFilter? = keyOf(layer)?.let(filters::get)

    /** The measured grade for [layer], or null when it has none ([of] as numbers). */
    fun gradeOf(layer: FrameLayer): Grade? = keyOf(layer)?.let(grades::get)

    /** The grade for the picture at [path] drawn on its own, or null when it has none. */
    fun of(path: String): ColorFilter? = filters[keyOf(path)]

    /** The era of a card printed on [released] (null for today's): [since]'s date when it's that late, or "". */
    fun eraOf(released: String?): String = since?.date?.takeIf { released == null || released >= it }.orEmpty()

    /** The grades for a card of [era] ([eraOf]'s): these, with [since]'s in place of theirs from its day on. */
    fun at(era: String): FrameGrades = if (since == null || era != since.date) FrameGrades(grades) else FrameGrades(grades + since.grades)

    companion object {
        private const val CHANNEL = 255f
        private val JSON = Json { ignoreUnknownKeys = true }

        /** No grades: every piece as the pack has it. */
        val NONE = FrameGrades(emptyMap())

        /** The grades measured on printed cards, bundled with the renderer. */
        val BUNDLED: FrameGrades by lazy {
            val text = BundledFiles.read("mtg/frame-grades.json")?.decodeToString()
            text?.let { JSON.decodeFromString<GradesFile>(it) }?.let { FrameGrades(it.grades, it.since) } ?: NONE
        }

        private fun filterOf(g: Grade) = ColorFilter.makeMatrix(
            ColorMatrix(
                g.gain[0], 0f, 0f, 0f, g.offset[0] / CHANNEL,
                0f, g.gain[1], 0f, 0f, g.offset[1] / CHANNEL,
                0f, 0f, g.gain[2], 0f, g.offset[2] / CHANNEL,
                0f, 0f, 0f, 1f, 0f,
            ),
        )

        /**
         * The piece [layer] draws: its picture, the mask it's first cut with, and whether it's made grey. A layer tinted
         * on purpose (the inverted bars), an erase layer, a patch or a plain box has none.
         */
        fun keyOf(layer: FrameLayer): String? = when {
            layer.tint != null || layer.erase || layer.copy != null || FrameLayer.fillOf(layer.src) != null -> null
            else -> layer.src + "|" + layer.masks.firstOrNull().orEmpty() + if (layer.grey) "|grey" else ""
        }

        /** The piece the picture at [path] is when it's drawn on its own (a saga's chapter badge). */
        fun keyOf(path: String): String = "$path|"
    }
}
