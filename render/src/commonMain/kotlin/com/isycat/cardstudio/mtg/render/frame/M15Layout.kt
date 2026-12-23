package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.render.Box
import com.isycat.cardstudio.mtg.render.CardSize

/**
 * Where everything sits on the modern frame, measured from printed cards: boxes in card pixels, and text sizes as
 * fractions of the card's height.
 */
object M15Layout {
    private const val H = CardSize.HEIGHT.toDouble()

    val ART = Box.of(0.0767, 0.1129, 0.8476, 0.4429)

    val NAME = Box(168f, 145f, (0.8292 * CardSize.WIDTH).toFloat(), (0.0543 * H).toFloat())
    val NAME_SIZE = (0.0381 * H).toFloat()

    /** The mana cost's box: its right edge is where the last symbol ends. */
    val COST = Box(0f, 176f, 1864f, (71.0 / 2100 * H).toFloat())
    val COST_SIZE = (70.5 / 1638 * H).toFloat()
    val COST_SHADOW_X = (-0.001 * CardSize.WIDTH).toFloat()
    val COST_SHADOW_Y = (0.0029 * H).toFloat()

    val TYPE = Box(168f, 1588f, (0.8292 * CardSize.WIDTH).toFloat(), (0.0543 * H).toFloat())
    val TYPE_SIZE = (0.0324 * H).toFloat()

    // A little shorter than the frame's box: printed cards end their text further from its bottom edge.
    val RULES = Box.of(0.086, 1780.0 / 2814, 0.828, 797.0 / 2814)
    val RULES_SIZE = (0.0362 * H).toFloat()

    /**
     * Printed cards centre their rules text on the middle between its first and last baselines, at this share of the
     * box's height (card y 2202, the median over 31 printed cards) whatever its size.
     */
    const val RULES_MIDDLE = 0.5295f

    /**
     * The holo stamp under the rules box, which the text keeps clear of as printed cards do: a line over it ends 29 up
     * from the box's bottom, and a line short of it can go lower. Printed cards bring a descender to within a few pixels
     * of the stamp's arch (a last baseline over it at card y 2521 at the most).
     */
    val STAMP = TextBox.Stamp(900f, 1110f, 29f)

    val PT = Box.of(0.7928, 0.902, 0.1367, 0.0372)

    /**
     * The power/toughness box as it shows over the rules box's bottom right corner (its rounded left end aside): the
     * rules text's words over it keep clear above it, as printed cards keep them.
     */
    val PT_BOX = Box(1565f, 2499f, 334f, 169f)
    val PT_SIZE = (0.0372 * H).toFloat()

    private val SET_SYMBOL_WIDTH = (0.1 * CardSize.WIDTH).toFloat()

    // Where a set symbol ends: printed cards end a wider one further right (1850 for one 87 wide, 1864 for one 201 wide).
    private const val SET_SYMBOL_RIGHT = 1841f
    private const val SET_SYMBOL_RIGHT_PER_WIDTH = 0.1163f

    /**
     * The set symbol is as big as fits in this box, centred on its middle. Printed cards keep a wide symbol to about a
     * tenth of the card's width.
     */
    val SET_SYMBOL =
        Box(
            setSymbolRight(SET_SYMBOL_WIDTH) - SET_SYMBOL_WIDTH,
            (0.5910 * H - 0.0410 * H / 2).toFloat(),
            SET_SYMBOL_WIDTH,
            (0.0410 * H).toFloat(),
        )

    /** Where a set symbol [width] wide ends. */
    fun setSymbolRight(width: Float): Float = SET_SYMBOL_RIGHT + SET_SYMBOL_RIGHT_PER_WIDTH * width

    /** The watermark fits in this box, centred. */
    val WATERMARK = Box.of(0.5 - 0.75 / 2, 0.7762 - 0.2305 / 2, 0.75, 0.2305)

    /** A basic land's big mana symbol fits in this box, centred in the rules box. */
    val LAND_SYMBOL = Box.of(0.3267, 0.6491, 0.3474, 0.2496)

    /** The collector line: two lines of small print at the bottom left, and the legal line at the right. */
    val INFO_X = (0.0647 * CardSize.WIDTH).toFloat()
    const val INFO_TOP = 2627f
    const val INFO_MIDDLE = 2680f
    val INFO_SIZE = (0.0171 * H).toFloat()

    /**
     * How tall the letter and number, and the set code and language, print against the font's own: printed cards set
     * them shorter, though as wide. Both come out the same height, so the font's taller numbers are squashed more.
     */
    const val INFO_NUMBER_HEIGHT = 0.92f
    const val INFO_CODE_HEIGHT = 0.96f

    /** Where a collector number's ink starts, whatever the rarity letter before it (an M sits closer), in card pixels. */
    const val INFO_NUMBER_INK_X = 192f

    /** The least space between the rarity letter and the number, for a letter (or text) that runs past their stop. */
    const val INFO_NUMBER_GAP = 16f

    /** Where the language's ink starts, whatever the set code before it: the bullet goes halfway between the two. */
    const val INFO_LANGUAGE_X = 291.5f

    /** The least room either side of the bullet, ink to ink, which moves the language on after a long set code. */
    const val INFO_BULLET_SPACE = 16f

    /** The legal line: its right edge, and the top of its box. */
    const val LEGAL_RIGHT = 1873f
    const val LEGAL_TOP = 2631f
    val LEGAL_HEIGHT = (0.0167 * H).toFloat()
    val LEGAL_SIZE = (0.0162 * H).toFloat()

    /** The legal line prints a little narrower than its font sets it. */
    const val LEGAL_WIDTH = 0.991f

    /** The legal line moves down past the power/toughness box. */
    const val LEGAL_PT_SHIFT = 46f
    val INFO_OUTLINE = (0.003 * H).toFloat()

    /** A licence line in small capitals prints them at this share of the legal line's size (FF© SQUARE ENIX). */
    const val LICENCE_CAPS = 0.78f

    /** The artist's brush is a little bigger than the line, and raised a pixel (whole pixels). */
    const val BRUSH_GROWTH = 2f

    /** The extra space between a collector number's digits, in card pixels. */
    const val NUMBER_TRACKING = 3f
    const val BRUSH_RAISE = 1f

    /** The collector number's letter spacing in the newer collector line. */
    const val NUMBER_KERNING = 3f
}
