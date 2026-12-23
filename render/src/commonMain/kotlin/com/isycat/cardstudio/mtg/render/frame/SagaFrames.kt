package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.model.FrameColors
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.render.Box
import com.isycat.cardstudio.mtg.render.CardSize

/**
 * The saga and saga creature frames' layers for a card, top first: the pinline, title bar and type line, the text box
 * down the left (and across the top and bottom of a saga creature), the banner beside it in the frame's colour (a
 * two-colour gold card's in its two), and the frame and border, each in the colour its letter names. A saga's bars and
 * frame are the modern frame's, whose marble print shares.
 */
object SagaFrames {
    private const val BASE = "img/frames/saga/"
    private val HOLO_STAMP = Box.of(0.438, 0.912, 0.124, 0.0372)

    /** The badge each chapter's numeral sits in, and the line over each chapter. */
    const val CHAPTER = BASE + "sagaChapter.png"
    const val DIVIDER = BASE + "sagaDivider.png"

    private const val TITLE_MASK = "img/frames/m15/regular/m15MaskTitle.png"

    // Where the modern frame's picture is drawn for a saga's type bar: as far down as the saga's type bar is below the
    // modern one (its marble lines up with print's there, measured on Three Blind Mice, WOE).
    private val TYPE_BAR = Box(0f, 791f, CardSize.WIDTH, CardSize.HEIGHT)

    /**
     * The layers, top first: a saga creature's (its frame's own pieces, and the modern frame's power/toughness box) when
     * [creature], else a saga's.
     */
    fun layers(card: MtgCard, creature: Boolean = false): List<FrameLayer> {
        val p = FrameColors.lettersOf(card)
        val frame = if (creature) CREATURE else SAGA
        fun piece(letter: String, name: String, mask: String, rightHalf: Boolean) = FrameLayer(
            "$letter $name",
            frame.src(letter),
            listOf(frame.masks + mask + ".png") + if (rightHalf) listOf(FrameLayer.RIGHT_HALF) else emptyList(),
            outer = name == "Frame" || name == "Border",
        )
        val extras = when {
            creature -> M15Frames.extras(card, p, M15Frames.Style.REGULAR)
            M15Frames.hasStamp(card) -> listOf(FrameLayer("Holo Stamp", BASE + "stamp.png", bounds = HOLO_STAMP))
            else -> emptyList()
        }
        return extras + buildList {
            if (!creature) addAll(BLADE_TIP)
            p.pinlineRight?.let { add(piece(it, "Pinline", "sagaMaskPinline", true)) }
            add(piece(p.pinline, "Pinline", "sagaMaskPinline", false))
            if (creature) {
                add(piece(p.typeTitle, "Type", "sagaMaskType", false))
                add(FrameLayer("${p.typeTitle} Title", frame.src(p.typeTitle), listOf(TITLE_MASK)))
            } else {
                // A saga prints the modern frame's bars: its type bar is that frame's, moved down to the saga's foot.
                val bars = M15Frames.picture(p.typeTitle)
                add(FrameLayer("${p.typeTitle} Type", bars, listOf(BASE + "sagaMaskType.png"), TYPE_BAR))
                add(FrameLayer("${p.typeTitle} Title", bars, listOf(TITLE_MASK)))
            }
            // A saga's text box prints smooth (Three Blind Mice, WOE; Binding the Old Gods, ECC), where the saga picture's
            // is crackled: softened, the crackle goes and the box keeps its colour.
            fun text(letter: String, mask: String): FrameLayer {
                val layer = piece(letter, "Text", mask, false)
                return if (creature) layer else layer.copy(blur = TEXT_BLUR)
            }
            p.rulesRight?.let { if (p.pinlineRight != null && !creature) add(text(it, "sagaMaskTextRight")) }
            add(text(p.rules, "sagaMaskText"))
            // A two-colour gold saga's banner is in its two colours, as its pinline is (Binding the Old Gods).
            val twoGold = p.frame == "M" && p.pinlineRight != null
            (if (twoGold) p.pinlineRight else p.frameRight)?.let { add(piece(it, "Banner", "sagaMaskBannerRight", false)) }
            add(piece(if (twoGold) p.pinline else p.frame, "Banner", "sagaMaskBanner", false))
            if (creature) {
                p.frameRight?.let { add(piece(it, "Frame", "sagaMaskFrame", true)) }
                add(piece(p.frame, "Frame", "sagaMaskFrame", false))
            } else {
                p.frameRight?.let { addAll(modernFrame(it, true)) }
                addAll(modernFrame(p.frame, false))
            }
            add(piece(p.frame, "Border", "sagaMaskBorder", false))
            // The whole frame under its pieces: the masks leave the banner's curl and the line beside the picture out.
            add(FrameLayer("${p.frame} Frame base", frame.src(p.frame), outer = true))
        }
    }

    // A saga's frame round its art and boxes in [letter]'s colour (its right half's when [rightHalf]), top first: print's
    // is the modern frame's marble (on Three Blind Mice, WOE, where the saga picture's is a tan-gold of its own). It's the
    // modern frame's own where the two frames share their shape; its band over the title bar for the saga's band under
    // its type bar, which the modern frame hasn't got; and in the modern type bar's rows, whose ends that picture draws,
    // the modern frame's side from higher up.
    private fun modernFrame(letter: String, rightHalf: Boolean): List<FrameLayer> {
        val half = if (rightHalf) listOf(FrameLayer.RIGHT_HALF) else emptyList()
        val marble = M15Frames.picture(letter)
        val saga = listOf(BASE + "sagaMaskFrame.png")
        // The foot over the side: the side would bring the modern text box down into the saga's foot.
        return listOf(
            FrameLayer("$letter Frame", marble, saga + MODERN_FRAME_MASK + MODERN_FRAME_ROWS + half, outer = true),
            FrameLayer("$letter Frame foot", marble, saga + half, FRAME_FOOT, outer = true),
            FrameLayer("$letter Frame side", marble, saga + SIDE_ROWS + half, FRAME_SIDE, outer = true),
        )
    }

    /**
     * The banner's blade as print has it: its point 50 pixels higher than the saga picture's (at 2290, on
     * Three Blind Mice, Awaken the Honored Dead and Binding the Old Gods), where it narrows (from 2222 to 2342 in the
     * picture) moved up with the text box and frame beside it, and the strip under the point (the text box's outline,
     * its foot and the frame) stretched down to the text box's bottom edge (2357) to fill what that leaves.
     */
    // The point is moved before the strip under it is stretched over the rows it's moved from (layers draw bottom first);
    // that strip's text box, which has the old point's shadow on it, then takes the plain box from further right.
    private val BLADE_TIP = listOf(
        FrameLayer.patch("Text under the blade", from = Box(300f, 2292f, 82f, 65f), to = Box(154f, 2292f, 82f, 65f)),
        FrameLayer.patch("Under the blade", from = Box(80f, 2346f, 156f, 10f), to = Box(80f, 2292f, 156f, 65f)),
        FrameLayer.patch("Blade point", from = Box(80f, 2222f, 156f, 120f), to = Box(80f, 2172f, 156f, 120f)),
    )

    // How far a saga's text box is softened, in card pixels: past the crackle's few pixels, short of its shading.
    private const val TEXT_BLUR = 6f

    private const val MODERN_FRAME_MASK = "img/frames/m15/new/frame.png"
    private const val MODERN_FRAME_ROWS = "img/frames/studio/saga-frame-modern.svg"
    private const val SIDE_ROWS = "img/frames/studio/saga-frame-side.svg"

    // Where the modern frame's picture is drawn for the saga frame's sides beside the modern type bar (rows 1583 to 1747):
    // low enough that its side beside the art shows there.
    private val FRAME_SIDE = Box(0f, 200f, CardSize.WIDTH, CardSize.HEIGHT)

    // Where the modern frame's picture is drawn for a saga's band under its type bar: its band over the title bar (rows
    // 80 to 117) moved down onto it (rows 2556 to 2590).
    private val FRAME_FOOT = Box(0f, 2476f, CardSize.WIDTH, CardSize.HEIGHT)

    /** A saga frame's pictures: its [masks] folder, and the picture for a colour letter. */
    private class Frame(val masks: String, val src: (String) -> String)

    // The saga frame comes in the five colours, gold and land: a land's tint is its colour's, and the colourless frames
    // (artifacts, vehicles, colourless) use the land one.
    private val SAGA = Frame(BASE) { letter ->
        when (val solid = solid(letter)) {
            in COLOURED -> BASE + "regular/sagaFrame$solid.png"
            else -> BASE + "regular/l.png"
        }
    }

    // The saga creature frame comes in the five colours, gold, colourless and land; artifacts and vehicles use the
    // colourless one.
    private val CREATURE = Frame(BASE + "creature/masks/") { letter ->
        val name = when (val solid = solid(letter)) {
            in COLOURED, "L" -> solid.lowercase()
            else -> "c"
        }
        BASE + "creature/$name.png"
    }

    private fun solid(letter: String) = if (letter.length == 2 && letter.endsWith("L")) letter.first().toString() else letter

    private val COLOURED = setOf("W", "U", "B", "R", "G", "M")
}
