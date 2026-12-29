package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.kit.pictures.drawPart
import com.isycat.cardstudio.mtg.model.ManaSymbol
import com.isycat.cardstudio.mtg.render.Box
import com.isycat.cardstudio.mtg.render.Fonts
import com.isycat.cardstudio.mtg.render.FrameCompositor
import com.isycat.cardstudio.mtg.render.Svg
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Color
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.PaintStrokeCap
import org.jetbrains.skia.PaintStrokeJoin
import org.jetbrains.skia.Rect
import org.jetbrains.skia.TextLine
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import org.jetbrains.skia.Image as SkiaImage

/** How a run of words is set: the font (a [Fonts] name) and whether it's in italics. */
data class RunStyle(val font: String, val italic: Boolean = false)

/** A piece of card text, as it's laid out: words, the spaces between them, symbols, and breaks. */
sealed interface Piece {
    /** A word, with no spaces in it. */
    data class Word(val text: String, val style: RunStyle) : Piece

    /** A space, where a line may break. */
    data class Space(val style: RunStyle) : Piece

    /** A symbol, drawn from [svg] at its [symbol]'s size. */
    data class Symbol(val symbol: ManaSymbol, val svg: Svg) : Piece

    /**
     * A line break, with a [gap] after the line as a share of the text size and [pixels] more in card pixels: none
     * within a paragraph, [TextBox.PARAGRAPH_GAP] pixels between paragraphs, and [TextBox.MODE_GAP] of the size before a
     * modal spell's mode.
     */
    data class Break(val gap: Float = 0f, val pixels: Float = 0f) : Piece

    /** Where the paragraph's wrapped lines start, until the next break: under the text after a mode's bullet. */
    data object Hang : Piece

    /** The bar between the rules and the flavour text, at the top of a line of its own. */
    data class Bar(val image: SkiaImage) : Piece

    /** What follows belongs to group [id] (the flavour text, after the rules), so it can be drawn on its own. */
    data class Group(val id: Int) : Piece

    /** What follows is set at [scale] of the text size, lines and all, until the next scale: a class's reminder text. */
    data class Scale(val scale: Float) : Piece
}

/**
 * A box of text laid out as the frame sets it: lines [LINE_PITCH] of the [size] apart (and a little more
 * between paragraphs), the alphabetic baseline at 0.7 of the size below each line's top, symbols 0.78 of the size and
 * centred on 0.34 of it, the whole block centred in the box's height, and the size made smaller, a pixel at a time,
 * until the text fits.
 *
 * A symbol stays on the line of the word it's written against (`[tap]:` doesn't break before the
 * colon), a symbol that won't fit starts a new line rather than running out of the box, and a line ends before the
 * space that broke it, so centred and right-aligned lines sit where they should. After a [Piece.Hang], wrapped lines
 * start under it rather than at the left edge.
 */
class TextBox(
    val box: Box,
    /** The size to start from, in card pixels. */
    val size: Float,
    val color: Int = Color.BLACK,
    val align: Align = Align.LEFT,
    /** One line that shrinks to fit the box's width, rather than wrapping. */
    val oneLine: Boolean = false,
    val shadow: Shadow? = null,
    val outline: Outline? = null,
    val verticalCenter: Boolean = true,
    /** Extra space either side of every symbol, in card pixels. */
    val symbolSpacing: Float = 0f,
    /**
     * The holo stamp at the box's bottom, which the text keeps clear of: it shrinks to fit, and a block that would reach
     * the stamp when centred sits as low as it can instead.
     */
    val stamp: Stamp? = null,
    /**
     * Where a centred block's first and last baselines sit either side of, as a share of the box's height; when null,
     * the lines' boxes are centred instead (a little low, for the space under the last baseline).
     */
    val middle: Float? = null,
    /**
     * What's set in the box beside the text, at its end (a battle's back face's power and toughness, and its defence
     * shield): a line beside one ends short of it, as printed cards break their lines, and the lines after it move on.
     */
    val asides: List<Rect> = emptyList(),
    /**
     * What's set over the box's foot (a creature's power and toughness box): a word that reaches over one keeps its
     * baseline [UNDER_GAP] above it, as printed cards keep it, the block sitting higher (and smaller when it must).
     */
    val under: List<Rect> = emptyList(),
) {
    enum class Align { LEFT, CENTER, RIGHT }

    /**
     * The part of the box's bottom the holo stamp takes: [height] card pixels up from the bottom, between card x [left]
     * and [right]. A line reaching over it stays above it; a line that ends short of it, or starts past it, can go on
     * down to the box's bottom.
     */
    data class Stamp(val left: Float, val right: Float, val height: Float)

    /**
     * Whether it prints in black ink alone: black (or nearly) with no outline or shadow of another colour. Black ink
     * needs no white under it, so such text keeps off the white layer.
     */
    val blackInk: Boolean
        get() = isBlack(color) && outline?.let { isBlack(it.color) } != false && shadow?.let { isBlack(it.color) } != false

    data class Shadow(val dx: Float, val dy: Float, val color: Int = Color.BLACK)

    data class Outline(val width: Float, val color: Int = Color.BLACK)

    /** [pieces] laid out in the box, at the largest size (from [size] down) they fit at. */
    fun layout(pieces: List<Piece>): Laid {
        if (pieces.isEmpty()) return Laid(this, size, emptyList(), null)
        attempt(pieces, size)?.let { return it }
        // Text shrinks a pixel at a time until it fits; the first size that fits is found by halving.
        var lo = 1
        var hi = size.toInt()
        var best: Laid? = null
        while (lo <= hi) {
            val k = (lo + hi) / 2
            val laid = attempt(pieces, size - k)
            if (laid != null) {
                best = laid
                hi = k - 1
            } else {
                lo = k + 1
            }
        }
        return best ?: attempt(pieces, 1f, force = true)!!
    }

    // A line's [size] is its text's: the box's, or a share of it after a scale.
    private class Line(var size: Float, val items: MutableList<Item> = mutableListOf(), var width: Float = 0f, var top: Float = 0f)

    // [pieces] set at size [s], the lines beside the asides ending short of them. Which lines are beside one depends on
    // where the block sits, which depends on its lines: a line found running into one is set short and the block set
    // again, and a line set short that's no longer beside one set in full again, until the short lines are just those
    // beside one that would run into it.
    private fun attempt(pieces: List<Piece>, s: Float, force: Boolean = false): Laid? {
        var short = emptyMap<Int, Float>()
        repeat(ASIDE_PASSES) {
            val block = block(pieces, s, force, short) ?: return null
            val next = (short.keys.filter { it in block.beside } + block.crowded.keys).associateWith { line ->
                min(block.beside[line] ?: box.w, block.crowded[line] ?: box.w)
            }
            if (next == short || force) return block.laid
            short = next
        }
        return null
    }

    // A block of text as [block] sets it, with the lines (by their index) beside the asides and those that run into
    // one, each with the width it has short of them.
    private class Block(val laid: Laid, val beside: Map<Int, Float>, val crowded: Map<Int, Float>)

    // [pieces] set at size [s], the [short] lines (by their index) as wide as given; null when they don't fit.
    @Suppress("CyclomaticComplexMethod", "LongMethod")
    private fun block(pieces: List<Piece>, s: Float, force: Boolean, short: Map<Int, Float>): Block? {
        fun widthOf(line: Int) = short[line] ?: box.w
        // The size the text is being set at: the box's, or a share of it after a scale.
        var cur = s
        val lines = mutableListOf(Line(cur))
        var x = 0f
        var y = 0f
        var contentEnd = 0f
        var group = 0
        // Where a wrapped line starts: the left edge, or under a mode's text after its bullet.
        var indent = 0f
        var spacing = cur * SYMBOL_SPACING + symbolSpacing
        // Whether the line being set holds the flavour bar, which is its own height rather than a line of text.
        var barLine = false
        fun newLine(gap: Float) {
            lines.last().width = contentEnd
            y += (if (barLine) BAR_LINE else lines.last().size * LINE_PITCH) + gap
            barLine = false
            lines += Line(cur, top = y)
            x = 0f
            contentEnd = 0f
        }
        var i = 0
        while (i < pieces.size) {
            when (val p = pieces[i]) {
                is Piece.Break -> {
                    if (oneLine) {
                        x += spaceWidth(RunStyle(Fonts.PLANTIN), cur)
                    } else {
                        newLine(cur * p.gap + p.pixels)
                        if (y > box.h && !force) return null
                    }
                    indent = 0f
                    i++
                }
                is Piece.Hang -> {
                    indent = x
                    i++
                }
                is Piece.Bar -> {
                    val w = box.w * BAR_WIDTH
                    lines.last().items += Item.Picture(p.image, Rect.makeXYWH((box.w - w) / 2, 0f, w, BAR_HEIGHT), group)
                    barLine = true
                    i++
                }
                is Piece.Group -> {
                    group = p.id
                    i++
                }
                is Piece.Scale -> {
                    cur = s * p.scale
                    spacing = cur * SYMBOL_SPACING + symbolSpacing
                    lines.last().let { if (it.items.isEmpty()) it.size = cur }
                    i++
                }
                is Piece.Space -> {
                    if (x > 0f) x += spaceWidth(p.style, cur)
                    i++
                }
                else -> {
                    var end = i
                    while (end < pieces.size && (pieces[end] is Piece.Word || pieces[end] is Piece.Symbol)) end++
                    val chunk = pieces.subList(i, end)
                    val width = chunk.sumOf { width(it, cur, spacing).toDouble() }.toFloat()
                    if (x + width >= widthOf(lines.lastIndex) && !force) {
                        if (oneLine || x <= indent) return null
                        newLine(0f)
                        x = indent
                        if (y > box.h) return null
                        if (indent + width >= box.w) return null
                    }
                    // An italic opening quote at a line's start hangs a little into the margin, as printed.
                    if (x == 0f && align == Align.LEFT && hangs(chunk.first())) x = -cur * QUOTE_HANG
                    for (piece in chunk) {
                        when (piece) {
                            is Piece.Word -> {
                                val line = Fonts.line(piece.text, Fonts.font(piece.style.font, cur, piece.style.italic))
                                lines.last().items += Item.Text(line, x, cur * BASELINE, group)
                                x += line.width
                            }
                            is Piece.Symbol -> {
                                val w = piece.symbol.width * cur * SYMBOL_SIZE
                                val h = piece.symbol.height * cur * SYMBOL_SIZE
                                // A smaller picture (a pawprint) keeps an ordinary symbol's space, centred in it.
                                val k = piece.symbol.scale
                                val at = Rect.makeXYWH(x + spacing + w * (1 - k) / 2, cur * SYMBOL_CENTER - h * k / 2, w * k, h * k)
                                lines.last().items += Item.Symbol(piece.svg, at, group)
                                x += w + spacing * 2
                            }
                            else -> Unit
                        }
                    }
                    contentEnd = x
                    i = end
                }
            }
        }
        lines.last().width = contentEnd
        val total = y + lines.last().size
        // How far down the block can go: every line inside the box, above the stamp if it reaches over it, and its words
        // clear above what's under them.
        val lowest = lines.minOf { line -> min(bottomOf(line) - (line.top + line.size), roomOver(line)) }
        if (!oneLine && lowest < 0f && !force) return null
        val centred = middle?.let { box.h * it - lines.last().top / 2 - s * BASELINE } ?: ((box.h - total + s * CENTER_ALLOWANCE) / 2)
        val dy = if (verticalCenter) min(centred, lowest).coerceAtLeast(0f) else 0f
        val items = mutableListOf<Item>()
        val beside = mutableMapOf<Int, Float>()
        val crowded = mutableMapOf<Int, Float>()
        for ((i, line) in lines.withIndex()) {
            val dx = dxOf(line)
            val placed = line.items.map { it.moved(box.x + (if (it is Item.Picture) 0f else dx), box.y + dy + line.top) }
            items += placed
            shortOf(asides.filter { a -> placed.any { it.ink.top < a.bottom && it.ink.bottom > a.top } })?.let { beside[i] = it }
            shortOf(asides.filter { a -> placed.any { runsInto(it.ink, a) } })?.let { crowded[i] = it }
        }
        return Block(Laid(this, s, items, items.map { it.bounds }.reduceOrNull(::union), total, box.y + dy), beside, crowded)
    }

    // How wide a line ending short of [asides] is; null when there are none.
    private fun shortOf(asides: List<Rect>): Float? = asides.minOfOrNull { it.left - box.x - ASIDE_GAP }

    // Whether ink at [b] reaches [aside], or comes nearer its left than a line beside it may.
    private fun runsInto(b: Rect, aside: Rect) =
        b.left < aside.right && b.right + ASIDE_GAP > aside.left && b.top < aside.bottom && b.bottom > aside.top

    private fun hangs(piece: Piece) = piece is Piece.Word && piece.style.italic && piece.text.startsWith(OPENING_QUOTE)

    private fun dxOf(line: Line): Float = when (align) {
        Align.LEFT -> 0f
        Align.CENTER -> (box.w - line.width) / 2
        Align.RIGHT -> box.w - line.width
    }

    // The lowest a line's box can reach: the box's bottom, or the stamp's top when the line runs over the stamp.
    private fun bottomOf(line: Line): Float {
        val stamp = stamp ?: return box.h
        if (line.items.isEmpty()) return box.h
        val start = box.x + line.items.minOf { if (it is Item.Picture) it.bounds.left else it.bounds.left + dxOf(line) }
        val end = box.x + line.items.maxOf { if (it is Item.Picture) it.bounds.right else it.bounds.right + dxOf(line) }
        return if (start < stamp.right && end > stamp.left) box.h - stamp.height else box.h
    }

    // How far down [line] can go with each of its words (and symbols) that reaches over something [under] the box
    // still clear above it: no limit when none does.
    private fun roomOver(line: Line): Float {
        if (under.isEmpty()) return Float.MAX_VALUE
        val dx = box.x + dxOf(line)
        return line.items.filterNot { it is Item.Picture }.minOfOrNull { item ->
            val ink = item.ink
            under.filter { ink.left + dx < it.right && ink.right + dx > it.left }
                .minOfOrNull { it.top - UNDER_GAP - box.y - (line.top + ink.bottom) } ?: Float.MAX_VALUE
        } ?: Float.MAX_VALUE
    }

    private fun width(piece: Piece, s: Float, spacing: Float): Float = when (piece) {
        is Piece.Word -> Fonts.line(piece.text, Fonts.font(piece.style.font, s, piece.style.italic)).width
        is Piece.Symbol -> piece.symbol.width * s * SYMBOL_SIZE + spacing * 2
        else -> 0f
    }

    private fun spaceWidth(style: RunStyle, s: Float) = Fonts.line(" ", Fonts.font(style.font, s, style.italic)).width

    /** One drawn thing, placed on the card. */
    sealed interface Item {
        val bounds: Rect

        /** Where its ink is: a word's from its baseline up to the top of its capitals, a symbol's or picture's its box. */
        val ink: Rect get() = bounds

        /** The [Piece.Group] it was laid out in. */
        val group: Int

        fun moved(dx: Float, dy: Float): Item

        class Text(val line: TextLine, val x: Float, val baseline: Float, override val group: Int = 0) : Item {
            override val bounds: Rect get() = Rect.makeXYWH(x, baseline + line.ascent, line.width, line.descent - line.ascent)

            override val ink: Rect get() = Rect.makeLTRB(x, baseline - abs(line.capHeight), x + line.width, baseline)

            override fun moved(dx: Float, dy: Float) = Text(line, x + dx, baseline + dy, group)
        }

        class Symbol(val svg: Svg, val rect: Rect, override val group: Int = 0) : Item {
            override val bounds: Rect get() = rect

            override fun moved(dx: Float, dy: Float) = Symbol(svg, rect.offset(dx, dy), group)
        }

        class Picture(val image: SkiaImage, val rect: Rect, override val group: Int = 0) : Item {
            override val bounds: Rect get() = rect

            override fun moved(dx: Float, dy: Float) = Picture(image, rect.offset(dx, dy), group)
        }
    }

    /**
     * The text as laid out in the box [style] (with its colours): the [size] it fit at, what's drawn, the box it covers,
     * the [height] its lines take from their first line's top, and where that [top] is placed. A class of its own, not an
     * inner one, so the Compose compiler gives it the stability the classes holding it read.
     */
    class Laid(
        val style: TextBox,
        val size: Float,
        val items: List<Item>,
        val bounds: Rect?,
        val height: Float = 0f,
        val top: Float = 0f,
    ) {
        /** The middle of the lines, as centring in the box puts it: the box's middle when the text is centred in it. */
        val textMiddle: Float get() = top + (height - size * CENTER_ALLOWANCE) / 2

        /** The box group [id]'s items cover. */
        fun boundsOf(id: Int): Rect? = items.filter { it.group == id }.map { it.bounds }.reduceOrNull(::union)

        /** Where its ink is ([Item.ink]): what a line beside it keeps clear of, as one of [asides]. */
        val ink: Rect? get() = items.map { it.ink }.reduceOrNull(::union)

        /**
         * Draws the symbols among the text (or group [group]) and nothing else, as the white under them prints; null when
         * there are none. The bars between paragraphs are dark, as the words are, so they aren't among them.
         */
        fun symbols(group: Int? = null): ((Canvas) -> Unit)? {
            val marks = items.filter { it is Item.Symbol && (group == null || it.group == group) }
            if (marks.isEmpty()) return null
            return { canvas -> fill(canvas, marks, Paint()) }
        }

        /** Draws the text, or only group [group]'s items, in this box's colours. */
        fun draw(canvas: Canvas, group: Int? = null) = drawWith(style, canvas, group)

        /** Draws the text (or group [group]) in [style]'s colours, outline and shadow instead of this box's. */
        fun drawWith(style: TextBox, canvas: Canvas, group: Int? = null) {
            val items = if (group == null) items else items.filter { it.group == group }
            if (items.isEmpty()) return
            val shadow = style.shadow
            val outline = style.outline
            val n = canvas.save()
            shadow?.let {
                canvas.saveLayer(null, Paint().apply { imageFilter = ImageFilter.makeDropShadow(it.dx, it.dy, 0f, 0f, it.color) })
            }
            outline?.let { o ->
                val stroke =
                    Paint().apply {
                        color = o.color
                        mode = PaintMode.STROKE
                        strokeWidth = o.width
                        strokeJoin = PaintStrokeJoin.ROUND
                        strokeCap = PaintStrokeCap.ROUND
                    }
                val disc = Paint().apply { color = o.color }
                items.forEach { item ->
                    when (item) {
                        is Item.Text -> canvas.drawTextLine(item.line, item.x, item.baseline, stroke)
                        is Item.Symbol -> {
                            val r = max(item.rect.width, item.rect.height) / 2 + o.width / 2
                            canvas.drawCircle((item.rect.left + item.rect.right) / 2, (item.rect.top + item.rect.bottom) / 2, r, disc)
                        }
                        is Item.Picture -> Unit
                    }
                }
            }
            fill(canvas, items, Paint().apply { color = style.color })
            canvas.restoreToCount(n)
        }

        // The words in [paint], and the symbols and pictures as they are.
        private fun fill(canvas: Canvas, items: List<Item>, paint: Paint) = items.forEach { item ->
            when (item) {
                is Item.Text -> canvas.drawTextLine(item.line, item.x, item.baseline, paint)
                is Item.Symbol -> item.svg.draw(canvas, item.rect.left, item.rect.top, item.rect.width, item.rect.height)
                is Item.Picture ->
                    canvas.drawPart(
                        item.image,
                        Rect.makeWH(item.image.width.toFloat(), item.image.height.toFloat()),
                        item.rect,
                        FrameCompositor.SAMPLING,
                        null,
                    )
            }
        }
    }

    companion object {
        /** The text metrics, as fractions of the text size. */
        const val BASELINE = 0.7f
        const val SYMBOL_SIZE = 0.78f
        const val SYMBOL_CENTER = 0.34f
        const val SYMBOL_SPACING = 0.04f

        /** How far apart a paragraph's lines are: printed cards set them a little closer than the text size. */
        const val LINE_PITCH = 0.975f

        /** The gap printed cards leave between paragraphs, in card pixels: the same at every text size. */
        const val PARAGRAPH_GAP = 30f

        /** The smaller gap printed cards leave before each mode of a modal spell. */
        const val MODE_GAP = 0.15f

        /**
         * How tall the flavour bar's line is, in card pixels, whatever the text's size: printed cards start the flavour
         * text this far under the bar's line, so it sits a line's step and this much below the rules' last line.
         */
        const val BAR_LINE = 82f
        const val CENTER_ALLOWANCE = 0.15f

        // How far a line beside an aside stops short of it, in card pixels, and how many times a block is set again to
        // keep its lines clear of them before it's set smaller instead.
        const val ASIDE_GAP = 24f
        const val ASIDE_PASSES = 4

        /**
         * How far above what's [under] the box a word reaching over it keeps its baseline, in card pixels: printed cards
         * keep a last line over the power and toughness box about this far up (a baseline at card y 2480 at the lowest).
         */
        const val UNDER_GAP = 19f

        /** How far an italic opening quote starting a line hangs left of the margin, as a share of the size. */
        const val QUOTE_HANG = 0.08f
        private const val OPENING_QUOTE = '\u201C'

        /** The flavour bar: 0.96 of the box's width, 0.03 of the card's height. */
        const val BAR_WIDTH = 0.96f
        const val BAR_HEIGHT = 0.03f * 2814f

        /** The most a colour's red, green and blue can each be for it to print as black ink. */
        const val NEAR_BLACK = 0x20

        fun union(a: Rect, b: Rect) = Rect(min(a.left, b.left), min(a.top, b.top), max(a.right, b.right), max(a.bottom, b.bottom))

        /** Whether [color] prints as black ink ([NEAR_BLACK]). */
        fun isBlack(color: Int): Boolean =
            Color.getR(color) <= NEAR_BLACK && Color.getG(color) <= NEAR_BLACK && Color.getB(color) <= NEAR_BLACK

        /** Draws the symbols among all of [laid]'s text (or group [group]), as [Laid.symbols] does; null when there are none. */
        fun symbolsOf(laid: List<Laid>, group: Int? = null): ((Canvas) -> Unit)? {
            val each = laid.mapNotNull { it.symbols(group) }
            if (each.isEmpty()) return null
            return { canvas -> each.forEach { it(canvas) } }
        }
    }
}
