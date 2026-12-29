package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.kit.card.CardHitMap
import com.isycat.cardstudio.mtg.model.Design
import com.isycat.cardstudio.mtg.model.Labels
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.render.frame.EighthFrames
import com.isycat.cardstudio.mtg.render.frame.EighthLayout
import com.isycat.cardstudio.mtg.render.frame.OriginalLayout
import com.isycat.cardstudio.mtg.render.frame.Piece
import com.isycat.cardstudio.mtg.render.frame.RunStyle
import com.isycat.cardstudio.mtg.render.frame.SeventhLayout
import com.isycat.cardstudio.mtg.render.frame.TextBox
import org.jetbrains.skia.Color

/**
 * The small print at the foot of a normal card on one of the older frames ([Design.OLDER_FRAMES]): the artist, and under
 * it the legal line and the collector number, each where and how its frame prints them. The modern frame's is a
 * [CollectorLine].
 */
internal class OlderInfo(private val text: CardText) {
    /** One line of small print: its part's [key] and [label], the line laid out, and where the editor's [rows] are in it. */
    class Line(val key: String, val label: String, val laid: TextBox.Laid, val rows: List<CardHitMap.Row>)

    /** The frame's text [color], and whether its text has a [shadow] (the 1997 and 1993 frames'). */
    class Ink(val color: Int, val shadow: Boolean)

    /**
     * [card]'s small print on its older frame, with [year] in the legal line, short of the power/toughness when [hasPt].
     * [ink] is the frame's text colour; [styled] lays the card's own text style over each line's box.
     */
    fun lines(card: MtgCard, year: Int, hasPt: Boolean, ink: Ink, styled: (TextBox) -> TextBox): List<Line> = when (card.design.frame) {
        Design.FRAME_2003 -> eighth(card, year, hasPt, styled)
        Design.FRAME_1997 -> seventh(card, year, hasPt, ink, styled)
        Design.FRAME_1993 -> original(card, year, ink, styled)
        else -> emptyList()
    }

    /**
     * The 2003 frame's small print, at the left of its foot: the artist's brush and name, and under them the legal line and
     * the collector number, short of the power/toughness box when the card has one. It's white on the frames whose foot
     * is dark ([EighthFrames.whiteInfo]), and black on the rest.
     */
    private fun eighth(card: MtgCard, year: Int, hasPt: Boolean, styled: (TextBox) -> TextBox): List<Line> = buildList {
        val color = if (EighthFrames.whiteInfo(card)) Color.WHITE else Color.BLACK
        fun box(area: Box, size: Float) =
            styled(TextBox(if (hasPt) area.withRight(EighthLayout.INFO_PT_RIGHT) else area, size, color, oneLine = true))
        val artist = card.info.artist.trim()
        if (artist.isNotEmpty()) {
            val brush = RunStyle(Fonts.BELEREN_SMALL_CAPS)
            val pieces = listOf(Piece.Word(CollectorLine.BRUSH, brush), Piece.Space(brush)) + text.line(artist, RunStyle(Fonts.MATRIX_BOLD))
            add(artist(box(EighthLayout.ARTIST, EighthLayout.ARTIST_SIZE).layout(pieces)))
        }
        legal(card, year)?.let { add(legal(card, box(EighthLayout.LEGAL, EighthLayout.LEGAL_SIZE), it)) }
    }

    /**
     * The 1997 frame's small print, centred on its foot: the artist after "Illus.", and under it the legal line and the
     * collector number, in the frame's text colour, clear of the power/toughness when the card has one.
     */
    private fun seventh(card: MtgCard, year: Int, hasPt: Boolean, ink: Ink, styled: (TextBox) -> TextBox) = buildList {
        fun box(area: Box, size: Float, shade: TextBox.Shadow): TextBox {
            val right = SeventhLayout.INFO_PT_RIGHT
            val clear = if (hasPt) area.withLeft(CardSize.WIDTH - right).withRight(right) else area
            return styled(TextBox(clear, size, ink.color, TextBox.Align.CENTER, oneLine = true, shadow = shade.takeIf { ink.shadow }))
        }
        illustrator(card)?.let {
            add(artist(box(SeventhLayout.ARTIST, SeventhLayout.ARTIST_SIZE, SeventhLayout.ARTIST_SHADOW).layout(it)))
        }
        legal(card, year)?.let { add(legal(card, box(SeventhLayout.LEGAL, SeventhLayout.LEGAL_SIZE, SeventhLayout.LEGAL_SHADOW), it)) }
    }

    /**
     * The 1993 frame's small print: the artist after "Illus." at the left of its foot and, only when the card gives them
     * (the first sets printed neither), a legal line and number under it, in the frame's text colour.
     */
    private fun original(card: MtgCard, year: Int, ink: Ink, styled: (TextBox) -> TextBox) = buildList {
        fun box(area: Box, size: Float, shade: TextBox.Shadow) =
            styled(TextBox(area, size, ink.color, oneLine = true, shadow = shade.takeIf { ink.shadow }))
        illustrator(card)?.let {
            add(artist(box(OriginalLayout.ARTIST, OriginalLayout.ARTIST_SIZE, OriginalLayout.ARTIST_SHADOW).layout(it)))
        }
        legal(card, year)?.let { add(legal(card, box(OriginalLayout.LEGAL, OriginalLayout.LEGAL_SIZE, OriginalLayout.LEGAL_SHADOW), it)) }
    }

    // The artist after "Illus.", as the 1997 and 1993 frames print it; null for a card with no artist.
    private fun illustrator(card: MtgCard): List<Piece>? =
        card.info.artist.trim().takeIf { it.isNotEmpty() }?.let { text.line("${SeventhLayout.ILLUSTRATOR} $it", RunStyle(Fonts.PLANTIN)) }

    private fun artist(laid: TextBox.Laid) = Line("info", "Artist", laid, listOfNotNull(row(InfoRows.ARTIST, laid.items)))

    // The collector number is the line's last words.
    private fun legal(card: MtgCard, box: TextBox, line: String): Line {
        val laid = box.layout(text.line(line, RunStyle(Fonts.PLANTIN)))
        val words = card.info.number.split(' ').count { it.isNotBlank() }
        val rows = listOfNotNull(
            row(InfoRows.LEGAL, laid.items.dropLast(words)),
            row(InfoRows.NUMBER, laid.items.takeLast(words)),
        )
        return Line("info:legal", "Legal line", laid, rows)
    }

    private fun row(name: String, items: List<TextBox.Item>) =
        items.map { it.bounds }.reduceOrNull(TextBox::union)?.let { InfoRows.row(name, it) }

    // The legal line with [year] in it, then the collector number; null when the card prints neither.
    private fun legal(card: MtgCard, year: Int): String? {
        val legal = (card.misc.labels.legal ?: Labels.legalOf(card.design.frame)).replace(Labels.YEAR, "$year").trim()
        return listOf(legal, card.info.number.trim()).filter { it.isNotEmpty() }.joinToString(" ").ifEmpty { null }
    }
}
