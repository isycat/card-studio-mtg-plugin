package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.render.Box
import com.isycat.cardstudio.mtg.render.CardSize

/**
 * Where everything sits on the saga frame: the title bar as on the modern frame, the picture down the right half, the
 * reminder at the top of the left half and the chapters under it, each with its numerals in badges on the banner, and
 * the type line at the bottom. Boxes are in card pixels, text sizes fractions of the card's height.
 */
object SagaLayout {
    private const val H = CardSize.HEIGHT.toDouble()
    private const val W = CardSize.WIDTH.toDouble()

    val ART = Box.of(0.5, 0.1124, 0.4247, 0.7253)

    val TYPE = Box.of(0.0854, 0.8481, 0.8292, 0.0543)

    /** The set symbol's box, at the end of the type line. */
    val SET_SYMBOL_RIGHT = (0.9227 * W).toFloat()
    val SET_SYMBOL_MIDDLE = (0.8739 * H).toFloat()
    val SET_SYMBOL_HEIGHT = (0.0381 * H).toFloat()

    /** The reminder (and any keyword) above the chapters, in italics: printed sagas put its first baseline at card y 458. */
    val INTRO = Box.of(0.0867, 310.0 / 2814, 0.404, 0.1772)
    val INTRO_SIZE = (0.03 * H).toFloat()

    /** The area the chapters share, from under the reminder to the text box's bottom. */
    val CHAPTERS = Box.of(0.1334, 0.2896, 0.35, 0.548)
    val CHAPTER_SIZE = (0.0305 * H).toFloat()

    /**
     * The space kept above and below a chapter's text, as a share of the text size, before any spare: fitted to sagas as
     * first printed (The One Ring, LTR, whose chapters only just fit at the full size, comes within 15 pixels of print;
     * Three Blind Mice, WOE, and Awaken the Honored Dead, TDM, have room to spare either way). Reprints keep their first
     * printing's typesetting (Binding the Old Gods, ECC, set smaller as in 2021, its spare at the foot), which differs.
     */
    const val BAND_PADDING = 0.8f

    /** The line over each chapter: its left, width and thickness. */
    val DIVIDER_X = (0.1 * W).toFloat()
    val DIVIDER_WIDTH = (0.3947 * W).toFloat()
    val DIVIDER_HEIGHT = (0.0029 * H).toFloat()

    /** A chapter's badge on the banner, centred on its chapter, and a shared chapter's badges this far apart. */
    val BADGE = Box.of(0.0386, 0.0, 0.0787, 0.0629)
    val BADGE_STEP = (0.0716 * H).toFloat()

    /** The numeral in a badge: its centre across, its baseline down from the badge's top, and its size. */
    val NUMERAL_X = (0.078 * W).toFloat()
    val NUMERAL_BASELINE = (0.0429 * H).toFloat()
    val NUMERAL_SIZE = (0.0324 * H).toFloat()

    /** The watermark fits in this box, centred: the text half's. */
    val WATERMARK = Box.of(0.3027 - 0.3547 / 2, 0.4748 - 0.6767 / 2, 0.3547, 0.6767)

    /**
     * The saga creature frame: the reminder across the top, the chapters beside a shorter picture (with the badges and
     * lines where a saga's are), the type line under them, and a box across the bottom for its flavour, above the
     * power/toughness box.
     */
    object Creature {
        val ART = Box(1009f, 588f, 844f, 1533f)
        val INTRO = Box.of(0.0867, 0.116, 0.844, 0.0828)
        val INTRO_SIZE = (0.0312 * H).toFloat()
        val CHAPTERS = Box((0.1334 * W).toFloat(), (0.215 * H).toFloat(), (0.35 * W).toFloat(), (2121 - 0.215 * H).toFloat())

        /** A saga creature's chapters are packed closer than a saga's, set larger in their narrower column. */
        const val BAND_PADDING = 0.3f
        val TYPE = Box((0.0854 * W).toFloat(), 2151f, (0.8292 * W).toFloat(), (0.0543 * H).toFloat())
        const val SET_SYMBOL_MIDDLE = 2218f
        val FLAVOR = Box(160f, 2333f, 1692f, 257f)
        val WATERMARK = Box(CHAPTERS.centerX - CHAPTERS.w / 2, CHAPTERS.y, CHAPTERS.w, CHAPTERS.h)
    }
}
