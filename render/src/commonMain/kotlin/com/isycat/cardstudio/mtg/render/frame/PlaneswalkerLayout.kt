package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.model.LoyaltyAbilities
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.render.Box
import com.isycat.cardstudio.mtg.render.CardSize

/**
 * Where everything sits on the planeswalker frame: its title bar and type line are higher than the modern frame's, the
 * art runs behind the abilities, and the abilities share the area under the type line in bands, each with its loyalty
 * cost in a badge at the left. Boxes are in card pixels, text sizes fractions of the card's height.
 */
object PlaneswalkerLayout {
    private const val H = CardSize.HEIGHT.toDouble()
    private const val W = CardSize.WIDTH.toDouble()

    val ART = Box.of(0.068, 0.101, 0.864, 0.8143)

    // The art window's edges, as the printed art shows in it (measured on Elspeth, Storm Slayer, TDM): its bottom is this
    // far above the type line.
    private const val WINDOW_LEFT = 144f
    private const val WINDOW_TOP = 288f
    private const val WINDOW_WIDTH = 1712f
    private const val WINDOW_GAP = 38f

    val NAME = Box.of(0.0867, 0.0372, 0.8267, 0.0548)

    /** The mana cost's box: its right edge is where the last symbol ends. */
    val COST = Box(0f, (0.0481 * H).toFloat(), (0.9292 * W).toFloat(), (71.0 / 2100 * H).toFloat())
    val TYPE = Box.of(0.0867, 0.5625, 0.8267, 0.0548)

    /** The set symbol's box: like the modern frame's, a little higher and smaller. */
    val SET_SYMBOL_RIGHT = (0.9227 * W).toFloat()
    val SET_SYMBOL_MIDDLE = (0.5891 * H).toFloat()
    val SET_SYMBOL_HEIGHT = (0.0381 * H).toFloat()

    /** The area the abilities share, from under the type line to the frame's bottom edge. */
    val ABILITIES = Box.of(0.1196, 0.6259, 0.8035, 0.2893)

    /**
     * An ability's text: right of its badge, or from further left when it has no loyalty cost, and ending as far in from
     * the ability area's black edge (x 240 to 1856 on both frames) as a static ability starts.
     */
    val ABILITY_LEFT = (0.18 * W).toFloat()
    val STATIC_LEFT = (0.136 * W).toFloat()
    val ABILITY_RIGHT = (0.907 * W).toFloat()
    val ABILITY_SIZE = (0.0353 * H).toFloat()

    /** The space kept above and below an ability's text in its band, as a share of the text size, before any spare. */
    const val BAND_PADDING = 0.3f

    /**
     * The bands over the art, both four-fifths opaque, so the art behind them colours them: the light ones a near white,
     * the dark ones a warm grey; and the torn edge where they meet (as tall as this, centred on the edge). Fitted to
     * printed white and colourless planeswalkers (Elspeth, Storm Slayer and Ugin, Eye of the Storms, TDM), whose bands
     * come out warm and blue over their art, to within about 10 of 255 over the foot of their art carried down behind
     * them (ArtPlacer.drawCarried).
     */
    const val LIGHT = 0xCCF4EEEE.toInt()
    const val DARK = 0xCCC3BABE.toInt()
    val BAND_EDGE = (0.0142 * H).toFloat()

    /** The loyalty badges: their left, and the cost's centre and size, in the white small capitals. */
    val BADGE_LEFT = (0.028 * W).toFloat()
    val BADGE_TEXT_X = (0.1027 * W).toFloat()
    val BADGE_TEXT_SIZE = (0.0286 * H).toFloat()

    /** The starting loyalty, in the shield at the bottom right. */
    val LOYALTY = Box.of(0.806, 0.902, 0.14, 0.0372)
    val LOYALTY_SIZE = (0.0372 * H).toFloat()

    /** The shield the starting loyalty sits in: an ability's lines keep clear of it. */
    val SHIELD = Box(1607f, 2474f, 307f, 192f)

    /** The fewest ability bands printed on the tall frame, whose type line is [TALL_RISE] higher to give them room. */
    const val TALL_BANDS = 4
    const val TALL_RISE = 183f

    /**
     * The boxes that move between the regular frame and the [tall] one: the type line, set symbol and ability area. On the
     * tall frame the abilities start right under the type line, as printed.
     */
    class Boxes(val tall: Boolean) {
        private val rise = if (tall) TALL_RISE else 0f
        val type = TYPE.copy(y = TYPE.y - rise)
        val setSymbolMiddle = SET_SYMBOL_MIDDLE - rise
        val abilities = if (tall) Box(ABILITIES.x, type.bottom, ABILITIES.w, ABILITIES.bottom - type.bottom) else ABILITIES

        /**
         * The art window above the type line, which a picture is fitted to as printed cards' art is: a picture as tall as
         * the card runs on down behind the abilities from its top.
         */
        val window = Box(WINDOW_LEFT, WINDOW_TOP, WINDOW_WIDTH, type.y - WINDOW_GAP - WINDOW_TOP)
    }

    val REGULAR = Boxes(tall = false)
    val TALL = Boxes(tall = true)

    /** The boxes for [card]: the tall frame's when its abilities (and flavour text) take [TALL_BANDS] bands or more. */
    fun of(card: MtgCard): Boxes {
        val bands = LoyaltyAbilities.bands(card.rules).size + if (card.flavor.isBlank()) 0 else 1
        return if (bands >= TALL_BANDS) TALL else REGULAR
    }
}
