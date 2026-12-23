package com.isycat.cardstudio.mtg.render.frame

import com.isycat.cardstudio.mtg.model.FrameColors
import com.isycat.cardstudio.mtg.model.MtgCard

/**
 * The 1993 frame's layers for a normal card, top first. Each colour's picture is the whole frame with its black border,
 * as the first sets printed it; a two-colour land lays its second colour's picture over its first through the dual
 * lands' rings, so its rules box is ringed in both. Gold cards, which the first sets didn't have, take the later gold
 * frame with a black border over it. It has no crown, stamp or power/toughness box.
 */
object OriginalFrames {
    private const val BASE = "img/frames/old/abu/"
    private const val GOLD = "img/frames/old/fourth/m.png"
    private const val GOLD_BORDER = "img/frames/old/fourth/borderBlack.png"
    private const val DUAL = BASE + "dualLand.png"

    /** The layers, top first. */
    fun layers(card: MtgCard): List<FrameLayer> {
        val p = FrameColors.lettersOf(card, SeventhFrames.STYLE)
        return buildList {
            p.rulesRight?.let { add(FrameLayer("$it Frame", BASE + "${pictureOf(it)}.png", listOf(DUAL))) }
            if (p.rules == "M") {
                add(FrameLayer("Border", GOLD_BORDER, outer = true))
                add(FrameLayer("M Frame", GOLD))
            } else {
                add(FrameLayer("${p.rules} Frame", BASE + "${pictureOf(p.rules)}.png"))
            }
        }
    }

    /**
     * Whether the text printed on [card]'s frame is black with no shadow: on the white frame, whose light parchment
     * shows grey text poorly. Every other frame prints it grey.
     */
    fun blackText(card: MtgCard): Boolean = FrameColors.lettersOf(card, SeventhFrames.STYLE).rules == "W"

    /**
     * Whether [card] prints a set symbol: not when it's from one of the first core sets, which printed none, unless the
     * card names a symbol of its own.
     */
    fun hasSetSymbol(card: MtgCard): Boolean = card.misc.setSymbol != null || card.info.set.lowercase() !in SYMBOLLESS_SETS

    // Alpha, Beta, Unlimited, Revised, Fourth and Fifth Edition, the collectors' editions and the summer printing.
    private val SYMBOLLESS_SETS = setOf("lea", "leb", "2ed", "3ed", "4ed", "5ed", "ced", "cei", "sum", "fbb", "4bb")

    // The pictures: the colours, artifact, land and the tinted lands. A colourless card's and a vehicle's is the
    // artifact's, and a gold land's the land's.
    private fun pictureOf(letter: String): String = when (letter) {
        "C", "V" -> "a"
        "ML" -> "l"
        else -> letter.lowercase()
    }
}
