package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.model.FrameColors
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.render.Box
import com.isycat.cardstudio.mtg.render.CardSize

/**
 * A battle's front's frame layers, top first, printed on its side ([BattleLayout]): the holo stamp on the border at its
 * foot, then the pinline, the type and title bars and the rules box each in its colour, as the modern frame picks them
 * (a two-colour card's pinline and rules box split down the middle), over the whole frame in the frame's colour, with
 * its border, the front's icon at the title bar's start and the defence shield. Every layer is on the turned card.
 */
object BattleFrames {
    private const val BASE = "img/frames/m15/battle/"

    /** How far print's frame reaches past the pack's at its far end, and the band there that's moved, in card pixels. */
    const val END_SHIFT = 12f
    private const val END_BAND = 340f
    private const val RIGHT_HALF = BASE + "maskRightHalf.png"

    /** The layers, top first. */
    fun layers(card: MtgCard): List<FrameLayer> {
        val p = FrameColors.lettersOf(card)
        return buildList {
            add(FAR_END)
            if (M15Frames.hasStamp(card)) add(FrameLayer("Holo Stamp", BASE + "holostamp.png", bounds = BattleLayout.STAMP, turn = Turn.UP))
            p.pinlineRight?.let { add(piece(it, "Pinline", rightHalf = true)) }
            add(piece(p.pinline, "Pinline"))
            add(piece(p.typeTitle, "Type"))
            add(piece(p.typeTitle, "Title"))
            if (p.pinlineRight != null) p.rulesRight?.let { add(piece(it, "Rules", rightHalf = true)) }
            add(piece(p.rules, "Rules"))
            p.frameRight?.let { add(FrameLayer("$it Frame", src(it), listOf(RIGHT_HALF), turn = Turn.UP)) }
            add(FrameLayer("${p.frame} Frame", src(p.frame), turn = Turn.UP))
        }
    }

    /**
     * Print's battle frame reaches 12 card pixels further at its far end (the top of the card as it's printed) than the
     * pack's picture: the bars' and rules box's ends and the defence shield, on all seven MOM battles measured, while the
     * near end lines up. The band at that end is moved up to meet it.
     */
    private val FAR_END =
        FrameLayer.patch("Far end", from = Box(0f, END_SHIFT, CardSize.WIDTH, END_BAND), to = Box(0f, 0f, CardSize.WIDTH, END_BAND))

    private fun piece(letter: String, mask: String, rightHalf: Boolean = false) = FrameLayer(
        "$letter $mask",
        src(letter),
        listOf(BASE + "mask$mask.png") + if (rightHalf) listOf(RIGHT_HALF) else emptyList(),
        turn = Turn.UP,
    )

    // The frame comes in the five colours, gold, artifact, colourless and land; a land's tint is its colour's, and
    // vehicles use the artifact one.
    private fun src(letter: String): String {
        val solid = if (letter.length == 2 && letter.endsWith("L")) letter.first().toString() else letter
        val name = when (solid) {
            "W", "U", "B", "R", "G", "M", "C", "L" -> solid.lowercase()
            else -> "a"
        }
        return "$BASE$name.png"
    }
}
