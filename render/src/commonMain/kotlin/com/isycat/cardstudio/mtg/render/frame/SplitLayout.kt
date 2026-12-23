package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.model.ArtLayer
import com.isycat.cardstudio.mtg.model.CardLayouts
import com.isycat.cardstudio.mtg.model.FuseReminder
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.render.Box
import com.isycat.cardstudio.mtg.render.CardSize
import org.jetbrains.skia.Rect

/**
 * Where everything sits on the split frame, which is printed on its side as the room frame is ([RoomLayout.turn]): two
 * small cards side by side, the card's own spell on the left and the second on the right, each with its name and mana
 * cost in its title bar, its picture, its type line ending in the set symbol, and its rules. The text boxes are on the
 * turned card; the pictures' boxes are on the card as it's printed. Text sizes are fractions of the card's height. A
 * fuse card's halves are shorter, over the Fuse bar across their foot, and an aftermath card's are set as
 * [AftermathLayout]'s.
 */
object SplitLayout {
    private const val H = CardSize.HEIGHT.toDouble()

    /** The text sizes in a half: its name's, its type line's, and its rules' largest. */
    class Sizes(val name: Float, val type: Float, val rules: Float)

    /**
     * One half: its name and mana cost, type line and rules on the card turned as they're printed ([turn]), its picture
     * on the card as printed, what it's called, its text [sizes], and the box its set symbol fits in (null for a half
     * without one).
     */
    class Half(
        val door: RoomLayout.Door,
        val type: Box,
        val art: Box,
        val what: String,
        val turn: Turn = Turn.UP,
        val sizes: Sizes = SIZES,
        val setSymbol: Box? = symbolAt(type),
    )

    /** A card's halves, its own spell's and its second's, and where they meet down the card as it's printed. */
    class Halves(val own: Half, val second: Half, val middle: Float) {
        /** The part of the card [half] is on, above or below where the halves meet. */
        fun clip(half: Half): Rect =
            if (half.art.centerY < middle) Rect(0f, 0f, CardSize.WIDTH, middle) else Rect(0f, middle, CardSize.WIDTH, CardSize.HEIGHT)

        /** The half [a]'s picture is on: the second spell's when it's the right half's. */
        fun of(a: ArtLayer): Half = if (a.rightHalf) second else own

        /**
         * How much of the width of one picture of both halves, side by side and each reading as printed (an art crop of
         * the card), is the own half's: its window's share, as that reads, of both windows' widths at one height. A split
         * card's halves share it evenly; an aftermath card's top half's wide window has more of it.
         */
        val ownShare: Float
            get() = reads(own) / (reads(own) + reads(second))

        /** Where [a]'s half's picture starts in a picture of both halves [width] wide, and how wide it is. */
        fun cut(a: ArtLayer, width: Float): Pair<Float, Float> {
            val ownWidth = width * ownShare
            return if (a.rightHalf) ownWidth to width - ownWidth else 0f to ownWidth
        }

        // A half's window's width for its height, as the half reads.
        private fun reads(half: Half) = if (half.turn == Turn.UPRIGHT) half.art.w / half.art.h else half.art.h / half.art.w
    }

    /** Where the halves meet, down the card as it's printed: the right half above, the left below. */
    val MIDDLE = (1000.0 / 2100 * H).toFloat()

    /** A half's name, a little smaller than a normal card's, as printed. */
    val NAME_SIZE = (0.0362 * H).toFloat()
    val COST_SIZE = (71.0 / 1638 * H).toFloat()

    /** A half's type line, smaller than a normal card's to sit in its narrower bar, as printed. */
    val TYPE_SIZE = (0.0249 * H).toFloat()

    /** Each half's largest rules size: a two-box card's ([AdventureLayout.RULES_SIZE]). */
    val RULES_SIZE = AdventureLayout.RULES_SIZE

    private val SIZES = Sizes(NAME_SIZE, TYPE_SIZE, RULES_SIZE)

    private val SET_SYMBOL_W = M15Layout.SET_SYMBOL.w
    private val SET_SYMBOL_H = (0.0228 * H).toFloat()
    private const val SET_SYMBOL_INSET = 6f

    // A fuse card's halves' rules boxes' height, a fraction of the card's height.
    private const val FUSED_RULES_H = 0.1986

    val LEFT = half(0.8943, 0.8896, 0.5096, "Left half")
    val RIGHT = half(0.4381, 0.4334, 0.0534, "Right half")

    /** A fuse card's halves, as [LEFT] and [RIGHT] but for their rules boxes, short of the Fuse bar across their foot. */
    val LEFT_FUSED = half(0.8943, 0.8896, 0.5096, "Left half", FUSED_RULES_H)
    val RIGHT_FUSED = half(0.4381, 0.4334, 0.0534, "Right half", FUSED_RULES_H)

    /** A fuse card's Fuse paragraph, centred in the bar across the foot of both halves, a little smaller than its type lines. */
    val FUSE = RoomLayout.turned(0.9067, 0.8943, 1.1754, 0.0286)
    val FUSE_SIZE = (0.0268 * H).toFloat()

    private val PLAIN = Halves(LEFT, RIGHT, MIDDLE)
    private val FUSED = Halves(LEFT_FUSED, RIGHT_FUSED, MIDDLE)

    /** [card]'s halves: an aftermath card's ([AftermathLayout]), a fuse card's ([FuseReminder]), or a split card's. */
    fun of(card: MtgCard): Halves = when {
        CardLayouts.isAftermath(card) -> AftermathLayout.HALVES
        FuseReminder.of(card) != null -> FUSED
        else -> PLAIN
    }

    // The set symbol fits in this box, against its right edge and centred on the type bar [type], just short of the bar's
    // end: about three quarters of the bar's height, as printed, and no wider than the modern frame's.
    private fun symbolAt(type: Box) =
        Box(type.right - SET_SYMBOL_INSET - SET_SYMBOL_W, type.y + type.h / 2 - SET_SYMBOL_H / 2, SET_SYMBOL_W, SET_SYMBOL_H)

    // A half from its title bar's place across the card ([y]), its rules box's and its picture's top, what it's called and
    // its rules box's height.
    private fun half(y: Double, rulesY: Double, artY: Double, what: String, rulesH: Double = 0.2443) = Half(
        RoomLayout.Door(
            name = RoomLayout.turned(0.072, y, 0.5367, 0.0543),
            cost = RoomLayout.turned(0.0847, y, 0.5367, 71.0 / 2100),
            rules = RoomLayout.rules(0.6087, rulesY, 0.5174, rulesH),
        ),
        type = RoomLayout.turned(0.55, y, 0.5367, 0.0286),
        art = Box.of(0.158, artY, 0.3734, 0.3886),
        what = what,
    )
}
