package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.mtg.model.SagaChapters
import com.isycat.cardstudio.mtg.render.frame.Piece
import com.isycat.cardstudio.mtg.render.frame.SagaFrames
import com.isycat.cardstudio.mtg.render.frame.SagaLayout
import com.isycat.cardstudio.mtg.render.frame.TextBox
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Color
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect

/**
 * A saga's text as its frame sets it: the reminder at the top, then the chapters down the text box, each under a line
 * and centred in its band, all at one size, with its numerals in badges on the banner beside it, centred on it (a
 * chapter that two numerals share gets two badges, one above the other). The bands share the area as [Bands] stacks them.
 * The badges and lines are in print's colours where [grades] has measured them.
 */
class SagaText(private val pack: AssetPack, private val grades: FrameGrades = FrameGrades.BUNDLED) {
    /** One chapter's band, from [top] to [bottom], its [numerals] and its text laid out in it. */
    class Band(val numerals: List<String>, val top: Float, val bottom: Float, val laid: TextBox.Laid) {
        val center: Float get() = (top + bottom) / 2
    }

    /** The reminder laid out, and the chapters in their bands. */
    class Laid(val intro: TextBox.Laid?, val bands: List<Band>) {
        /** The box the chapters' text covers. */
        val bounds: Rect? get() = bands.mapNotNull { it.laid.bounds }.reduceOrNull(TextBox::union)
    }

    /**
     * Where a frame sets the reminder ([intro], at [introSize]) and the [chapters], with [padding] of the text size kept
     * above and below each chapter.
     */
    class Areas(val intro: Box, val introSize: Float, val chapters: Box, val padding: Float = SagaLayout.BAND_PADDING)

    /**
     * [saga] laid out in [areas], in boxes styled by [style], with its pieces from [pieces] and the chapters from [size]
     * down.
     */
    fun layout(
        saga: SagaChapters.Saga,
        size: Float,
        style: (TextBox) -> TextBox,
        areas: Areas = SAGA,
        pieces: (String) -> List<Piece>,
    ): Laid {
        val intro = saga.intro.ifBlank { null }?.let { style(TextBox(areas.intro, areas.introSize)).layout(pieces(it)) }
        val area = areas.chapters
        val parts = saga.chapters.map { pieces(it.text) }
        val fit = Bands.fit(parts.size, size, area.h, areas.padding) { i, s -> Bands.textHeight(parts[i], area.w, s) }
        var top = area.y
        val bands = parts.mapIndexed { i, chapter ->
            val bottom = top + fit.heights[i]
            val laid = style(TextBox(Box(area.x, top, area.w, bottom - top), fit.size)).layout(chapter)
            Band(saga.chapters[i].numerals, top, bottom, laid).also { top = bottom }
        }
        return Laid(intro, bands)
    }

    /** The lines over the chapters, and the chapters' badges. */
    fun drawBadges(c: Canvas, laid: Laid) {
        val divider = pack.image(SagaFrames.DIVIDER)
        val badge = pack.image(SagaFrames.CHAPTER)
        val dividerPaint = grades.of(SagaFrames.DIVIDER)?.let { Paint().apply { colorFilter = it } }
        val badgePaint = grades.of(SagaFrames.CHAPTER)?.let { Paint().apply { colorFilter = it } }
        laid.bands.forEach { band ->
            divider?.let {
                val r = Rect.makeXYWH(
                    SagaLayout.DIVIDER_X,
                    band.top - SagaLayout.DIVIDER_HEIGHT / 2,
                    SagaLayout.DIVIDER_WIDTH,
                    SagaLayout.DIVIDER_HEIGHT,
                )
                c.drawImageRect(it, Rect.makeWH(it.width.toFloat(), it.height.toFloat()), r, FrameCompositor.SAMPLING, dividerPaint, true)
            }
            badge?.let { image ->
                badgeTops(band).forEach { top ->
                    val r = Rect.makeXYWH(SagaLayout.BADGE.x, top, SagaLayout.BADGE.w, SagaLayout.BADGE.h)
                    c.drawImageRect(
                        image,
                        Rect.makeWH(image.width.toFloat(), image.height.toFloat()),
                        r,
                        FrameCompositor.SAMPLING,
                        badgePaint,
                        true,
                    )
                }
            }
        }
    }

    /** The box the lines and badges cover. */
    fun badgeBounds(laid: Laid): Rect? = laid.bands.flatMap { band ->
        badgeTops(band).map { Rect.makeXYWH(SagaLayout.BADGE.x, it, SagaLayout.BADGE.w, SagaLayout.BADGE.h) } +
            Rect.makeXYWH(
                SagaLayout.DIVIDER_X,
                band.top - SagaLayout.DIVIDER_HEIGHT,
                SagaLayout.DIVIDER_WIDTH,
                SagaLayout.DIVIDER_HEIGHT * 2,
            )
    }.reduceOrNull(TextBox::union)

    /** The numerals in the badges. */
    fun drawNumerals(c: Canvas, laid: Laid, color: Int = Color.BLACK) {
        val font = Fonts.font(Fonts.PLANTIN_SEMIBOLD, SagaLayout.NUMERAL_SIZE)
        val paint = Paint().apply { this.color = color }
        laid.bands.forEach { band ->
            badgeTops(band).zip(band.numerals).forEach { (top, numeral) ->
                val line = Fonts.line(numeral, font)
                c.drawTextLine(line, SagaLayout.NUMERAL_X - line.width / 2, top + SagaLayout.NUMERAL_BASELINE, paint)
            }
        }
    }

    /** The box the numerals cover. */
    fun numeralBounds(laid: Laid): Rect? = laid.bands.flatMap { band ->
        badgeTops(band).map { top -> Rect.makeXYWH(SagaLayout.BADGE.x, top, SagaLayout.BADGE.w, SagaLayout.BADGE.h) }
    }.reduceOrNull(TextBox::union)

    companion object {
        val SAGA = Areas(SagaLayout.INTRO, SagaLayout.INTRO_SIZE, SagaLayout.CHAPTERS)
        val CREATURE =
            Areas(SagaLayout.Creature.INTRO, SagaLayout.Creature.INTRO_SIZE, SagaLayout.Creature.CHAPTERS, SagaLayout.Creature.BAND_PADDING)
    }

    // The tops of a chapter's badges: one per numeral, the set of them centred on the chapter.
    private fun badgeTops(band: Band): List<Float> {
        val n = band.numerals.size
        return (0 until n).map { j -> band.center - SagaLayout.BADGE.h / 2 + (j - (n - 1) / 2f) * SagaLayout.BADGE_STEP }
    }
}
