package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.model.CardLayouts
import com.isycat.cardstudio.mtg.model.FrameColors
import com.isycat.cardstudio.mtg.model.FuseReminder
import com.isycat.cardstudio.mtg.model.ManaCost
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.render.Box

/**
 * The split frame's layers for a card, top first: the right half in its colour over the whole frame in the left half's.
 * Each half is the colour of its own cost (gold for two or more), as a room's doors are ([RoomFrames.doors]), and a half
 * whose cost is a two-colour hybrid is split between them, the first colour at the start of the half as it's read. A
 * fuse card ([FuseReminder]) has the fuse frame, whose bar across the foot of both halves runs from one half's colour
 * into the other's, and an aftermath card ([CardLayouts.isAftermath]) the aftermath frame, the top half in the card's
 * own spell's colour over the whole in the second's, and a rare's holo stamp at its foot ([AFTERMATH_STAMP]). The
 * frame has no border of its own to put a picture over, so none of it is [FrameLayer.outer].
 */
object SplitFrames {
    private const val BASE = "img/frames/m15/split/"
    private const val FUSE = BASE + "fuse/"
    private const val AFTERMATH = "img/frames/m15/aftermath/"
    private const val STUDIO = "img/frames/studio/"

    /** The layers, top first. */
    fun layers(card: MtgCard): List<FrameLayer> {
        val (left, right) = RoomFrames.doors(card)
        if (CardLayouts.isAftermath(card)) {
            return buildList {
                if (M15Frames.hasStamp(card)) addAll(AFTERMATH_STAMP)
                if (left != right) add(FrameLayer("$left Top half", aftermathSrc(left), listOf(AFTERMATH + "top.svg")))
                add(FrameLayer("$right Frame", aftermathSrc(right)))
            }
        }
        val own = card.design.colors == null && card.misc.pieces.frame == null
        val leftPair = hybridOf(card.cost).takeIf { own }
        val rightPair = hybridOf(card.adventure?.cost).takeIf { own }
        val leftFirst = leftPair?.first ?: left
        val rightFirst = rightPair?.first ?: right
        val fuse = FuseReminder.of(card) != null
        val src = if (fuse) ::fuseSrc else ::src
        val top = if (fuse) FUSE + "top.png" else BASE + "top.svg"
        return buildList {
            rightPair?.let { add(FrameLayer("${it.second} Right half's end", src(it.second), listOf(STUDIO + "split-hybrid-top.svg"))) }
            if (rightFirst != leftFirst || rightPair != null || leftPair != null) {
                add(FrameLayer("$rightFirst Right half", src(rightFirst), listOf(top)))
            }
            leftPair?.let { add(FrameLayer("${it.second} Left half's end", src(it.second), listOf(STUDIO + "split-hybrid-bottom.svg"))) }
            add(FrameLayer("$leftFirst Frame", src(leftFirst)))
        }
    }

    // Where the bottom half's type bar's end is drawn, and, in the middle of the pack's own end, its bevel and its trim.
    private val BAR_END = Box(920f, 2515f, 175f, 75f)
    private val PACK_BAR_END_BEVEL = Box(1000f, 2590.5f, 10f, 5f)
    private val PACK_BAR_END_TRIM = Box(1000f, 2606f, 10f, 10f)

    /**
     * An aftermath rare's holo stamp, top first, as printed (Dusk // Dawn): a room's, and the bottom half's type bar
     * (between the rules box and the picture) ending above it in an arch along the stamp's, a black outline with the
     * bar's bevel inside it and the pinline's trim between it and the stamp. The pack's bar ends in a curve bulging into
     * the border, as print has it without a stamp, under the stamp here; the arch's bevel and trim are in its colours.
     */
    private val AFTERMATH_STAMP = listOf(
        FrameLayer("Holo Stamp", RoomFrames.STAMP, bounds = RoomLayout.STAMP),
        FrameLayer("Bottom half's type bar's end", FrameLayer.BLACK, listOf(STUDIO + "aftermath-bar-end-outline.svg")),
        FrameLayer.patch("Bottom half's type bar's bevel", PACK_BAR_END_BEVEL, BAR_END, listOf(STUDIO + "aftermath-bar-end-bevel.svg")),
        FrameLayer.patch("Bottom half's type bar's trim", PACK_BAR_END_TRIM, BAR_END, listOf(STUDIO + "aftermath-bar-end-trim.svg")),
    )

    // A two-colour hybrid cost's colours, in the order the frame paints them; null for any other cost.
    private fun hybridOf(cost: String?): Pair<String, String>? {
        val c = cost.orEmpty()
        val colors = FrameColors.orderedPair(ManaCost.colorsOf(c))
        return if (ManaCost.hasHybrid(c) && colors.size == 2) colors[0] to colors[1] else null
    }

    // The frame comes in the five colours, gold, artifact, vehicle and land; a land's tint is its colour's, and colourless
    // frames use the artifact one.
    private fun src(letter: String): String = "$BASE${name(letter, "WUBRGMLV")}.png"

    // The fuse and aftermath frames come in the same but for a vehicle's, which has the artifact one.
    private fun fuseSrc(letter: String): String = "$FUSE${name(letter, "WUBRGML")}.png"

    private fun aftermathSrc(letter: String): String = "$AFTERMATH${name(letter, "WUBRGML")}.png"

    // [letter]'s frame's name among [kinds]: a land's tint is its colour's, and any other is the artifact frame.
    private fun name(letter: String, kinds: String): String {
        val solid = if (letter.length == 2 && letter.endsWith("L")) letter.first().toString() else letter
        return if (solid.length == 1 && solid in kinds) solid.lowercase() else "a"
    }
}
