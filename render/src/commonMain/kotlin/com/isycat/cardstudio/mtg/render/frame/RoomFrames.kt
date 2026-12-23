package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.model.FrameColors
import com.isycat.cardstudio.mtg.model.ManaCost
import com.isycat.cardstudio.mtg.model.MtgCard

/**
 * The room frame's layers for a card, top first: the holo stamp, then the right door's half in its colour over the whole
 * frame in the left door's. Each door is the colour of its own cost (gold for two or more), unless the design picks the
 * card's colours. The frame has no border of its own to put a picture over, so none of it is [FrameLayer.outer].
 */
object RoomFrames {
    private const val BASE = "img/frames/m15/room/"

    /** The holo stamp, an oval on the black border at the card's foot ([RoomLayout.STAMP]). */
    const val STAMP = BASE + "stamp.png"

    /**
     * The colour letters of the left and right doors: the design's colours or frame when it picks them, else each door's
     * cost's (a door without colours takes the other's, and with neither the card's).
     */
    fun doors(card: MtgCard): Pair<String, String> {
        val letters = FrameColors.lettersOf(card)
        if (card.design.colors != null || card.misc.pieces.frame != null) return letters.frame to (letters.frameRight ?: letters.frame)
        fun letterOf(cost: String?): String? {
            val colors = ManaCost.colorsOf(cost.orEmpty())
            return when (colors.length) {
                0 -> null
                1 -> colors
                else -> "M"
            }
        }
        val left = letterOf(card.cost)
        val right = letterOf(card.adventure?.cost)
        return (left ?: right ?: letters.frame) to (right ?: left ?: letters.frame)
    }

    /** The layers, top first. */
    fun layers(card: MtgCard): List<FrameLayer> {
        val (left, right) = doors(card)
        return buildList {
            if (M15Frames.hasStamp(card)) add(FrameLayer("Holo Stamp", STAMP, bounds = RoomLayout.STAMP))
            if (right != left) add(FrameLayer("$right Right door", src(right), listOf(BASE + "maskRight.png")))
            add(FrameLayer("$left Frame", src(left)))
        }
    }

    // The frame comes in the five colours, gold, artifact and land; a land's tint is its colour's, and colourless frames
    // and vehicles use the artifact one.
    private fun src(letter: String): String {
        val solid = if (letter.length == 2 && letter.endsWith("L")) letter.first().toString() else letter
        val name = when (solid) {
            "W", "U", "B", "R", "G", "M", "L" -> solid.lowercase()
            else -> "a"
        }
        return "$BASE$name.png"
    }
}
