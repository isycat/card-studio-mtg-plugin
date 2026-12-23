package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.mtg.model.ClassLevels
import com.isycat.cardstudio.mtg.render.frame.ClassLayout
import com.isycat.cardstudio.mtg.render.frame.Piece
import com.isycat.cardstudio.mtg.render.frame.RunStyle
import com.isycat.cardstudio.mtg.render.frame.TextBox
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Rect

/**
 * A class's levels as its frame sets them, down the rules half of the case frame: the reminder of how levels are gained
 * at the top, at a size of its own, with a rule under it; then each level's ability, each after the first under a bar
 * of its own with what gaining it costs at the bar's left and its number (`Level 2`) at its right. The abilities are set
 * at one size, the largest at which they all fit, and, as printed classes set them, share the room left over evenly,
 * each centred in its share.
 */
class ClassText(private val pack: AssetPack, private val text: CardText) {
    /** A level's bar from [top] down, with its [cost] and [level] laid out on it. */
    class Bar(val top: Float, val cost: TextBox.Laid, val level: TextBox.Laid) {
        val rect: Rect get() = Rect.makeXYWH(ClassLayout.BAR_X, top, ClassLayout.BAR_WIDTH, ClassLayout.BAR_HEIGHT)
        val texts: List<TextBox.Laid> get() = listOf(cost, level)
    }

    /** The reminder at the top, the levels' text laid out (a box each) and the bars between them. */
    class Laid(val reminder: TextBox.Laid?, val levels: List<TextBox.Laid>, val bars: List<Bar>) {
        /** The reminder and the levels' text, top to bottom. */
        val texts: List<TextBox.Laid> get() = listOfNotNull(reminder) + levels

        /** The box the text (or group [group]) covers. */
        fun bounds(group: Int? = null): Rect? =
            texts.mapNotNull { if (group == null) it.bounds else it.boundsOf(group) }.reduceOrNull(TextBox::union)

        /** The box the bars cover. */
        val barBounds: Rect? get() = bars.map { it.rect }.reduceOrNull(TextBox::union)

        /** The box the bars' costs and levels cover. */
        val barTextBounds: Rect? get() = bars.flatMap { it.texts }.mapNotNull { it.bounds }.reduceOrNull(TextBox::union)
    }

    /**
     * [levels] laid out from [size] down, in boxes styled by [style], under the [reminder]'s pieces (with its rule), each
     * level's text in the pieces [pieces] makes of it (given its index). The reminder is set at its own size, moved as
     * far as [size] is from the usual.
     */
    fun layout(
        levels: List<ClassLevels.Level>,
        size: Float,
        style: (TextBox) -> TextBox,
        reminder: List<Piece>? = null,
        pieces: (Int, String) -> List<Piece>,
    ): Laid {
        val area = ClassLayout.RULES
        val head = reminder?.let {
            val box = Box(area.x, area.y + ClassLayout.REMINDER_TOP, area.w, area.h - ClassLayout.REMINDER_TOP)
            style(TextBox(box, ClassLayout.REMINDER_SIZE + (size - ClassLayout.RULES_SIZE), verticalCenter = false)).layout(it)
        }
        // The levels' room starts at the reminder's rule.
        val top = head?.let(::ruleOf) ?: area.y
        val parts = levels.mapIndexed { i, level -> pieces(i, level.text) }
        val room = area.bottom - top - (levels.size - 1) * ClassLayout.BAR_HEIGHT
        val s = fittingSize(parts, size, room)
        val heights = heights(parts, s) ?: parts.map { 0f }
        val share = ((room - heights.sum()) / levels.size).coerceAtLeast(0f)
        var y = top
        val laidBars = mutableListOf<Bar>()
        val laid = levels.mapIndexed { i, level ->
            if (i > 0) {
                laidBars += bar(y, level, style)
                y += ClassLayout.BAR_HEIGHT
            }
            val box = Box(area.x, y, area.w, heights[i] + share)
            y += box.h
            style(TextBox(box, s)).layout(parts[i])
        }
        return Laid(head, laid, laidBars)
    }

    // Where the rule under [head] is drawn, or its foot when it has none.
    private fun ruleOf(head: TextBox.Laid): Float =
        head.items.filterIsInstance<TextBox.Item.Picture>().lastOrNull()?.bounds?.top?.plus(ClassLayout.RULE_LINE)
            ?: (head.top + head.height)

    /** The bars, from the frame's art. */
    fun drawBars(c: Canvas, laid: Laid) {
        val image = pack.image(ClassLayout.BAR) ?: return
        laid.bars.forEach { bar ->
            c.drawImageRect(
                image,
                Rect.makeWH(image.width.toFloat(), image.height.toFloat()),
                bar.rect,
                FrameCompositor.SAMPLING,
                null,
                true,
            )
        }
    }

    // A level's bar at [top]: its cost and a colon at the left, and its number in bold at the right.
    private fun bar(top: Float, level: ClassLevels.Level, style: (TextBox) -> TextBox): Bar {
        fun line(words: String, size: Float, align: TextBox.Align, font: String): TextBox.Laid {
            val box = Box(ClassLayout.RULES.x, top + ClassLayout.HEADER_INSET, ClassLayout.HEADER_WIDTH, size)
            return style(TextBox(box, size, align = align, oneLine = true)).layout(text.pieces(words, RunStyle(font)))
        }
        val cost = line("${level.cost.orEmpty()}:", ClassLayout.COST_SIZE, TextBox.Align.LEFT, Fonts.PLANTIN)
        return Bar(top, cost, line("Level ${level.number.orEmpty()}", ClassLayout.LEVEL_SIZE, TextBox.Align.RIGHT, Fonts.PLANTIN_BOLD))
    }

    // The largest size, from [size] down a pixel at a time, at which [parts] all fit in [room], one under another, each
    // with a little room around it.
    private fun fittingSize(parts: List<List<Piece>>, size: Float, room: Float): Float {
        fun fits(s: Float) = heights(parts, s)?.let { it.sum() + parts.size * s * MARGIN <= room } == true
        if (fits(size)) return size
        var lo = 1
        var hi = size.toInt() - 1
        var best = 1f
        while (lo <= hi) {
            val k = (lo + hi) / 2
            if (fits(size - k)) {
                best = size - k
                hi = k - 1
            } else {
                lo = k + 1
            }
        }
        return best
    }

    // Each part's height at [s], or null when one doesn't fit the box's width or height at it.
    private fun heights(parts: List<List<Piece>>, s: Float): List<Float>? = parts.map { part ->
        if (part.isEmpty()) return@map 0f
        val laid = TextBox(ClassLayout.RULES, s, verticalCenter = false).layout(part)
        if (laid.size < s) return null
        laid.height
    }

    private companion object {
        // The least room around each level's text, above and below it together, as a share of the text size: printed
        // classes keep 0.9 to 1.2 of it around each level when they're set smaller than the largest size.
        const val MARGIN = 0.95f
    }
}
