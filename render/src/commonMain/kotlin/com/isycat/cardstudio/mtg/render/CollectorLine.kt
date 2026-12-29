package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.kit.card.CardHitMap
import com.isycat.cardstudio.kit.text.inkOf
import com.isycat.cardstudio.mtg.model.Labels
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.TextStyle
import com.isycat.cardstudio.mtg.render.frame.M15Layout
import com.isycat.cardstudio.mtg.render.frame.TextBox
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Color
import org.jetbrains.skia.Font
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.PaintStrokeCap
import org.jetbrains.skia.PaintStrokeJoin
import org.jetbrains.skia.Rect

/**
 * The small print along the bottom of the modern frame, as printed cards set it: the rarity letter and collector number
 * over the set code and language, a note (a promo's `Promo Pack`) over the artist's brush, the artist's name in Beleren
 * small caps, and the legal line at the right (moved down past the power/toughness box, or a licence line over it). Cards numbered the older way
 * (`123/274`) print the number first, spread to the set code's width, and the letter over the brush. It's white with a
 * black outline, so it reads on the black border. A frame that prints it lower (a battle's) [drop]s it that far, in card
 * pixels.
 */
class CollectorLine(card: MtgCard, year: Int, hasPt: Boolean, style: TextStyle?, private val drop: Float = 0f) {
    // A font drawn [squash] as tall as it sets itself (squashed down onto the baseline), though as wide.
    private class Face(val font: Font, val squash: Float = 1f)

    private class Run(val text: String, face: Face, val x: Float, val baseline: Float, val row: String) {
        val line = Fonts.line(text, face.font)
        private val squash = face.squash
        val bounds: Rect get() = Rect.makeXYWH(x, baseline + line.ascent * squash, line.width, (line.descent - line.ascent) * squash)

        fun draw(canvas: Canvas, paint: Paint) {
            if (squash == 1f) {
                canvas.drawTextLine(line, x, baseline, paint)
                return
            }
            val n = canvas.save()
            canvas.translate(x, baseline)
            canvas.scale(1f, squash)
            canvas.drawTextLine(line, 0f, 0f, paint)
            canvas.restoreToCount(n)
        }
    }

    private val runs = mutableListOf<Run>()

    // The row of the editor that what's added next is edited in, as [InfoRows] names it.
    private var row = InfoRows.SET
    private val color = style?.color?.let(CardRenderer::parseColor) ?: Color.WHITE
    private val outline: Float? = if (style?.outline == false) null else M15Layout.INFO_OUTLINE
    private val outlineColor = style?.outlineColor?.let(CardRenderer::parseColor) ?: Color.BLACK

    /** Whether it's in black ink alone ([TextBox.blackInk]): black, with no outline or a black one. */
    val blackInk: Boolean get() = TextBox.isBlack(color) && (outline == null || TextBox.isBlack(outlineColor))

    init {
        val info = card.info
        val s = M15Layout.INFO_SIZE
        val gotham = Fonts.font(Fonts.GOTHAM, s)
        // Both lines are a little shorter than the font sets them (the font's numbers more so), though as wide.
        val numbers = Face(gotham, M15Layout.INFO_NUMBER_HEIGHT)
        val codes = Face(gotham, M15Layout.INFO_CODE_HEIGHT)
        val top = baseline(M15Layout.INFO_TOP, s, s) + drop
        val middle = baseline(M15Layout.INFO_MIDDLE, s, s) + drop

        // Middle line: the set code, the language at its own place with a bullet halfway between, two spaces, then the
        // brush and the artist.
        var x = M15Layout.INFO_X
        val set = info.set.trim().uppercase()
        val language = info.language.trim().uppercase()
        if (set.isNotEmpty()) x += add(set, codes, x, middle)
        row = InfoRows.LANGUAGE
        if (language.isNotEmpty()) x = if (set.isEmpty()) x + add(language, codes, x, middle) else language(language, codes, set, middle)
        val setLanguageWidth = x - M15Layout.INFO_X
        if (x > M15Layout.INFO_X) x += Fonts.line("  ", gotham).width
        val brushX = x
        var artistX = x
        row = InfoRows.ARTIST
        if (info.artist.isNotBlank()) {
            val bsc = Fonts.font(Fonts.BELEREN_SMALL_CAPS, s + M15Layout.BRUSH_GROWTH)
            x += add(BRUSH, Face(bsc), x, middle - M15Layout.BRUSH_RAISE)
            artistX = x
            // Quotes round a nickname curled, as printed (Kasia ‘Kafis’ Zielińska).
            add(CardText.curlyQuotes(info.artist.trim()), Face(bsc), x, middle)
        }

        val number = info.number.trim()
        val letter = info.rarityText?.trim() ?: info.rarity.letter
        val note = card.misc.note.trim()
        val space = Fonts.line(" ", gotham).width
        x = M15Layout.INFO_X
        if ('/' in number) {
            // The older way: the number spread to the set code's width, the letter over the brush, the note after it.
            row = InfoRows.NUMBER
            x += if (setLanguageWidth > 0f) spread(number, numbers, x, top, setLanguageWidth) else add(number, numbers, x, top)
            row = InfoRows.LETTER
            if (letter.isNotEmpty()) x = maxOf(x + space, brushX).let { at -> at + add(letter, numbers, at, top) }
            row = InfoRows.NOTE
            if (note.isNotEmpty()) add(note, numbers, maxOf(x + space, artistX), top)
        } else {
            // Today's way: the letter, then the number at its stop with its digits set a little apart, then the note over
            // the brush.
            row = InfoRows.LETTER
            if (letter.isNotEmpty()) x += add(letter, numbers, x, top) + M15Layout.INFO_NUMBER_GAP
            row = InfoRows.NUMBER
            if (number.isNotEmpty()) {
                x = maxOf(x, M15Layout.INFO_NUMBER_INK_X - numbers.font.inkOf(number.take(1)).left)
                x += tracked(number, numbers, x, top, M15Layout.NUMBER_TRACKING)
            }
            row = InfoRows.NOTE
            if (note.isNotEmpty()) add(note, numbers, maxOf(x + space, brushX), top)
        }

        legal(card, year, hasPt)
    }

    // The legal line at the right, moved down past the power/toughness box; a licence line takes its place over it
    // (starting where it starts, in small capitals for an owner who prints them) and moves it down the same.
    private fun legal(card: MtgCard, year: Int, hasPt: Boolean) {
        val labels = card.misc.labels
        val legal = (labels.legal ?: DEFAULT_LEGAL).replace(YEAR, year.toString()).trim()
        val licence = labels.licence.replace(YEAR, year.toString()).trim()
        val font = Fonts.font(Fonts.PLANTIN, M15Layout.LEGAL_SIZE).apply { scaleX = M15Layout.LEGAL_WIDTH }
        fun baseline(y: Float) = baseline(y, M15Layout.LEGAL_HEIGHT, M15Layout.LEGAL_SIZE) + drop
        var left = M15Layout.LEGAL_RIGHT
        row = InfoRows.LEGAL
        if (legal.isNotEmpty()) {
            val y = M15Layout.LEGAL_TOP + if (hasPt || licence.isNotEmpty()) M15Layout.LEGAL_PT_SHIFT else 0f
            left -= Fonts.line(legal, font).width
            add(legal, Face(font), left, baseline(y))
        }
        row = InfoRows.LICENCE
        if (licence.isNotEmpty()) {
            val size = M15Layout.LEGAL_SIZE * if (SMALL_CAPS_LICENCE.containsMatchIn(licence)) M15Layout.LICENCE_CAPS else 1f
            val face = Fonts.font(Fonts.PLANTIN, size).apply { scaleX = M15Layout.LEGAL_WIDTH }
            val x = if (legal.isEmpty()) left - Fonts.line(licence, face).width else left
            add(licence, Face(face), x, baseline(M15Layout.LEGAL_TOP))
        }
    }

    // The language after the set code: its ink where printed cards start it (or further on, after a long code), and
    // the bullet halfway between the code's ink and the language's. Where the language ends.
    private fun language(language: String, face: Face, set: String, baseline: Float): Float {
        val setInk = M15Layout.INFO_X + face.font.inkOf(set).right
        val bullet = face.font.inkOf(BULLET)
        val inkAt = maxOf(M15Layout.INFO_LANGUAGE_X, setInk + bullet.width + 2 * M15Layout.INFO_BULLET_SPACE)
        add(BULLET, face, (setInk + inkAt) / 2 - (bullet.left + bullet.right) / 2, baseline)
        val at = inkAt - face.font.inkOf(language).left
        return at + add(language, face, at, baseline)
    }

    /** The words printed, line by line from the top, each line left to right (a spaced-out number digit by digit). */
    internal fun lines(): List<List<String>> = boxes().map { line -> line.map { it.first } }

    /** The words printed with the boxes they're set in, line by line from the top, each line left to right. */
    internal fun boxes(): List<List<Pair<String, Rect>>> =
        runs.groupBy { it.baseline }.entries.sortedBy { it.key }.map { (_, line) -> line.sortedBy { it.x }.map { it.text to it.bounds } }

    /** Where each row of the editor is printed. */
    val rows: List<CardHitMap.Row> get() = runs.groupBy { it.row }.map { (row, its) ->
        InfoRows.row(row, its.map { it.bounds }.reduce(TextBox::union))
    }

    /** The box the print covers, or null when there's none. */
    val bounds: Rect? get() = runs.map { it.bounds }.reduceOrNull(TextBox::union)

    fun draw(canvas: Canvas) {
        outline?.let { w ->
            val stroke =
                Paint().apply {
                    color = outlineColor
                    mode = PaintMode.STROKE
                    strokeWidth = w
                    strokeJoin = PaintStrokeJoin.ROUND
                    strokeCap = PaintStrokeCap.ROUND
                }
            runs.forEach { it.draw(canvas, stroke) }
        }
        val fill = Paint().apply { color = this@CollectorLine.color }
        runs.forEach { it.draw(canvas, fill) }
    }

    private fun add(text: String, face: Face, x: Float, baseline: Float): Float {
        val run = Run(text, face, x, baseline, row)
        runs += run
        return run.line.width
    }

    // [text] with [tracking] more space after each character but the last.
    private fun tracked(text: String, face: Face, x: Float, baseline: Float, tracking: Float): Float {
        var at = x
        text.forEachIndexed { i, c ->
            at += add("$c", face, at, baseline) + if (i < text.lastIndex) tracking else 0f
        }
        return at - x
    }

    // A justified number: its characters spaced out so the number is as wide as [width].
    private fun spread(text: String, face: Face, x: Float, baseline: Float, width: Float): Float {
        val widths = text.map { Fonts.line("$it", face.font).width }
        val gap = if (text.length > 1) ((width - widths.sum()) / (text.length - 1)).coerceAtLeast(0f) else 0f
        var at = x
        text.forEachIndexed { i, c ->
            add("$c", face, at, baseline)
            at += widths[i] + gap
        }
        return at - gap - x
    }

    companion object {
        /** Beleren small caps draws the artist's paintbrush here. */
        const val BRUSH = "￮"
        private const val BULLET = "•"
        const val YEAR = Labels.YEAR
        const val DEFAULT_LEGAL = Labels.DEFAULT_LEGAL

        // Square Enix's mark prints in small capitals (FF© SQUARE ENIX); others' (© MARVEL, ©MEE) in the legal line's.
        private val SMALL_CAPS_LICENCE = Regex("""SQUARE\s+ENIX""", RegexOption.IGNORE_CASE)

        // A one-line text box's baseline, centred as the frame's text is: the line's top a little below the box's, the
        // baseline 0.7 of the size below that.
        private fun baseline(y: Float, height: Float, size: Float) =
            y + (height - size + size * TextBox.CENTER_ALLOWANCE) / 2 + size * TextBox.BASELINE
    }
}
