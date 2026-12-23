package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.model.CardLayouts
import com.isycat.cardstudio.mtg.model.Design
import com.isycat.cardstudio.mtg.model.FrameColors
import com.isycat.cardstudio.mtg.model.FrameLetters
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.Rarity
import com.isycat.cardstudio.mtg.model.TypeLine
import com.isycat.cardstudio.mtg.render.Box
import com.isycat.cardstudio.mtg.render.CardSize

/**
 * One layer of a frame, as they're stacked: the picture [src] (a pack path), cut to its [masks] (each a
 * full-card picture whose opacity keeps that part, or with [masksInBounds] a picture drawn over [bounds] with it), drawn
 * over [bounds] (the whole card when null), in grey when [grey], multiplied by [tint] (ARGB) when there is one,
 * softened by [blur] card pixels when it's more than 0, and [alpha] opaque; with [linesOnly] more than 0, only its dark
 * lines are drawn, in black, the more of its mid-tones with them the more it is ([LINES], [DARK_LINES]). An [erase]
 * layer cuts what's under it away instead, and a layer
 * with a [copy] box (its picture [SELF]) draws the frame stacked under it, from that box, over [bounds]. [BLACK] is a
 * plain black box, and [fill] one of another colour.
 * [outer] layers are the border and the frame around the art, which a picture can sit over while staying under the boxes
 * ([M15Frames.split]). A layer of a frame printed on the card's side is drawn on the card turned as [turn] says: its
 * picture, masks and [bounds] are on the turned card, as wide as the card is tall ([BattleFrames]).
 */
data class FrameLayer(
    val name: String,
    val src: String,
    val masks: List<String> = emptyList(),
    val bounds: Box? = null,
    val erase: Boolean = false,
    val outer: Boolean = false,
    val masksInBounds: Boolean = false,
    val tint: Int? = null,
    val grey: Boolean = false,
    val blur: Float = 0f,
    val copy: Box? = null,
    val alpha: Float = 1f,
    val linesOnly: Float = 0f,
    val turn: Turn = Turn.UPRIGHT,
) {
    companion object {
        /** A picture's dark lines alone; and with its mid-tones, which a case's red pinline is. */
        const val LINES = 1.5f
        const val DARK_LINES = 3f

        const val BLACK = "black"
        const val SELF = "self"

        /** A layer that draws the frame stacked under it, from [from], over [to], cut to [masks]. */
        fun patch(name: String, from: Box, to: Box, masks: List<String> = emptyList()) = FrameLayer(name, SELF, masks, to, copy = from)
        const val FILL = "fill:"

        /** A plain box of [color] (ARGB), as a layer's [src]. */
        fun fill(color: Int): String = FILL + color.toUInt().toString(16)

        /** The colour a plain box's [src] fills it with, or null when it's a picture. */
        fun fillOf(src: String): Int? = when {
            src == BLACK -> org.jetbrains.skia.Color.BLACK
            src.startsWith(FILL) -> src.removePrefix(FILL).toLongOrNull(HEX)?.toInt()
            else -> null
        }

        private const val HEX = 16
        const val RIGHT_HALF = "img/frames/maskRightHalf.png"
    }
}

/**
 * The modern frame's layers for a card, top first: each piece in the colour its letter names, stacked as the printed
 * modern frame is.
 */
object M15Frames {
    private const val BASE = "img/frames/m15/"

    private val CROWN_BORDER_COVER = Box(0f, 0f, CardSize.WIDTH, 137f)
    private val CROWN = Box(44f, 53f, 1922f, 493f)
    private val INNER_CROWN = Box(329f, 70f, 1353f, 64f)
    val PT = Box.of(0.7573, 0.8848, 0.188, 0.0733)

    // Printed cards' stamps sit a little higher than the pack's place for them: the arch's top at 2546, the oval at 2573.
    private val HOLO_STAMP = Box.of(0.436, 2536.0 / 2814, 0.128, 0.0458)

    /** The frame styles this builder knows: the regular frame and its enchantment (Nyx) and snow variants. */
    enum class Style(val path: String?) { REGULAR(null), NYX("nyx"), SNOW("snow") }

    fun styleOf(card: MtgCard): Style {
        val d = card.design
        return when {
            d.snow ?: TypeLine.isSnow(card.type) -> Style.SNOW
            d.enchantment ?: TypeLine.isNyx(card.type) -> Style.NYX
            else -> Style.REGULAR
        }
    }

    /** The layers, top first. */
    fun layers(card: MtgCard): List<FrameLayer> {
        val p = FrameColors.lettersOf(card)
        val style = styleOf(card)
        return extras(card, p, style) + main(p, style, isInverted(card))
    }

    /** Whether [card] has the inverted text box ([InvertedFrame]): a normal card with one face, on the modern frame. */
    fun isInverted(card: MtgCard): Boolean = card.design.style == Design.STYLE_INVERTED && card.design.frame !in Design.OLDER_FRAMES &&
        CardLayouts.of(card) == CardLayouts.NORMAL

    /**
     * What sits over the frame's own pieces, top first: the legend crown, the holo stamp (unless [withStamp] is false)
     * and the power/toughness box (unless [withPt] is false), as [card] has them. Frames shaped like the modern one at the
     * top and bottom share them.
     */
    fun extras(card: MtgCard, p: FrameLetters, style: Style, withPt: Boolean = true, withStamp: Boolean = true): List<FrameLayer> {
        val frames = mutableListOf<FrameLayer>()
        val legendary = card.design.legendary ?: TypeLine.isLegendary(card.type)
        if (legendary) {
            val crown = card.misc.pieces.crown?.uppercase()
            val left = crown?.substring(0, 1) ?: p.pinline
            val right = if (crown != null) crown.getOrNull(1)?.toString() else p.pinlineRight
            if (style == Style.NYX) {
                right?.let { frames += innerCrown(it, true) }
                frames += innerCrown(left, false)
            }
            right?.let { frames += crown(it, true) }
            frames += crown(left, false)
            frames += FrameLayer("Legend Crown Border Cover", FrameLayer.BLACK, bounds = CROWN_BORDER_COVER, outer = true)
        }
        if (withStamp) frames += stamps(card, p)
        p.pt?.takeIf { withPt }?.let { frames += FrameLayer("Power/Toughness", BASE + "regular/m15PT${ptLetter(it)}.png", bounds = PT) }
        return frames
    }

    /**
     * [layers] (top first) as the outer frame (the border and the frame around the art) and the rest (the boxes, pinlines,
     * crown and stamp), each top first.
     */
    fun split(layers: List<FrameLayer>): Pair<List<FrameLayer>, List<FrameLayer>> = layers.partition { it.outer }

    /**
     * The layers that make the frame itself, below the crown and the boxes: pinline, type, title, rules, frame, border;
     * the bars darker and shaded and the rules box dark and lit when [inverted].
     */
    private fun main(p: FrameLetters, style: Style, inverted: Boolean = false): List<FrameLayer> = buildList {
        fun bar(layer: FrameLayer) = if (inverted) layer.copy(tint = InvertedFrame.BARS) else layer
        fun rules(letter: String, rightHalf: Boolean) =
            piece(letter, "Rules", rightHalf, style).let { if (inverted) it.copy(tint = InvertedFrame.darkOf(letter)) else it }
        p.pinlineRight?.let { add(piece(it, "Pinline", true, style)) }
        add(piece(p.pinline, "Pinline", false, style))
        if (inverted) add(InvertedFrame.TYPE_SHADE)
        add(bar(piece(p.typeTitle, "Type", false, style)))
        if (inverted) add(InvertedFrame.TITLE_SHADE)
        add(bar(piece(p.typeTitle, "Title", false, style)))
        if (inverted) add(InvertedFrame.LIGHT)
        if (p.pinlineRight != null) p.rulesRight?.let { add(rules(it, true)) }
        add(rules(p.rules, false))
        p.frameRight?.let { add(piece(it, "Frame", true, style)) }
        add(piece(p.frame, "Frame", false, style))
        add(piece(p.frame, "Border", false, style))
    }

    /**
     * The holo stamp's layers, top first, in the pinline's colours, when [card] (a double-faced card's [back]) has one:
     * the oval in its arch, or the [TriangleStamp].
     */
    fun stamps(card: MtgCard, p: FrameLetters, back: Boolean = false): List<FrameLayer> = when {
        !hasStamp(card, back) -> emptyList()
        card.misc.stamp.equals(TriangleStamp.NAME, ignoreCase = true) -> TriangleStamp.layers(card, p)
        else -> listOfNotNull(p.pinlineRight?.let { stamp(it, true) }, stamp(p.pinline, false))
    }

    /**
     * Rares and mythics carry the holo stamp on their front (a double-faced card's [back] has none); Misc can ask for it
     * or leave it off.
     */
    fun hasStamp(card: MtgCard, back: Boolean = false): Boolean = when (card.misc.stamp?.lowercase()) {
        null -> !back && (card.info.rarity == Rarity.RARE || card.info.rarity == Rarity.MYTHIC)
        "none" -> false
        else -> true
    }

    /** The regular modern frame's picture for [letter]: its title and type bars are the marble printed bars share. */
    fun picture(letter: String): String = BASE + "new/" + letterOf(letter) + ".png"

    private fun piece(letter: String, mask: String, rightHalf: Boolean, style: Style): FrameLayer {
        val l = letterOf(letter)
        // There are no enchantment land frames: those fall back to the regular frame.
        val folder = style.path?.takeUnless { style == Style.NYX && l.startsWith("l") }
        val src = BASE + "new/" + (folder?.let { "$it/" } ?: "") + "$l.png"
        val masks = listOf(BASE + "new/${mask.lowercase()}.png") + if (rightHalf) listOf(FrameLayer.RIGHT_HALF) else emptyList()
        return FrameLayer("$letter $mask", src, masks, outer = mask == "Frame" || mask == "Border")
    }

    private fun crown(letter: String, rightHalf: Boolean) =
        FrameLayer("$letter Legend Crown", BASE + "crowns/new/${solid(letter).lowercase()}.png", halfMask(rightHalf), CROWN)

    private fun innerCrown(letter: String, rightHalf: Boolean) =
        FrameLayer("$letter Inner Crown", BASE + "innerCrowns/new/nyx/${solid(letter).lowercase()}.png", halfMask(rightHalf), INNER_CROWN)

    private fun stamp(letter: String, rightHalf: Boolean) =
        FrameLayer("$letter Holo Stamp", BASE + "holoStamps/m15HoloStamp${solid(letter)}.png", halfMask(rightHalf), HOLO_STAMP)

    private fun halfMask(rightHalf: Boolean) = if (rightHalf) listOf(FrameLayer.RIGHT_HALF) else emptyList()

    // The pictures name a land's tint land first (`WL` is `lw.png`).
    private fun letterOf(letter: String): String = (if (letter.length == 2) letter.reversed() else letter).lowercase()

    // Crowns, stamps and boxes have no land tints: a tinted land's is its colour's.
    private fun solid(letter: String): String = if (letter.length == 2 && letter.endsWith("L")) letter.substring(0, 1) else letter

    private fun ptLetter(letter: String) = solid(letter)
}
