package com.isycat.cardstudio.mtg.render

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.skiaCanvas
import com.isycat.cardstudio.kit.card.CardHitMap
import com.isycat.cardstudio.mtg.model.CardElement
import com.isycat.cardstudio.mtg.model.LayerTags
import org.jetbrains.skia.ClipMode
import org.jetbrains.skia.Path
import org.jetbrains.skia.Picture

/**
 * A card laid out and ready to draw, in card units ([size]; 2010 × 2814). Each [Part] is one element's
 * drawing with the box it covers, bottom to top, so the preview can draw it at any zoom and pick what's under the
 * pointer, and the export can draw just the parts on one layer. Everything is cut to [clip], the card's rounded
 * corners.
 *
 * [missing] lists the pictures the design needs that the asset pack doesn't have, so the editor can say so.
 * [layerDefaults] holds the layers an element's text goes on when the card doesn't choose them, by element id, where
 * that isn't the element's [CardElement.defaultTags] (black text keeps off the white layer). [slots] are where the
 * layout puts fields, whether they're printed or empty, named as the [hits] name them. [infoRows] are where the rows of the
 * collector line's editor are printed.
 */
class CardScene(
    val size: Size,
    val parts: List<Part>,
    val clip: Path? = null,
    val missing: List<String> = emptyList(),
    val layerDefaults: Map<String, List<String>> = emptyMap(),
    val slots: List<CardHitMap.Field> = emptyList(),
    val infoRows: List<CardHitMap.Row> = emptyList(),
) {
    /** The layers [element] goes on when the card doesn't choose them. */
    fun layerDefaultsOf(element: CardElement): List<String> = layerDefaults[element.id] ?: element.defaultTags

    /**
     * Where the card's fields are, for editing them on the card: one box per field, its slot in the layout taken together
     * with what's printed of it, cut to the card. An empty field has its slot alone. Fields are named as the panels name
     * them (`name`, `rules`, `adventure:name`).
     */
    val hits: CardHitMap by lazy {
        val card = Rect(Offset.Zero, size)
        val inked = parts.groupBy { hitField(it.key) }.filterKeys { it in HIT_FIELDS }
        // The watermark is printed under the rules box's text, which is clicked there while it has any.
        val printed = if ("rules" in inked || "flavor" in inked) inked - "watermark" else inked
        val laidOut = slots.filter { it.id in HIT_FIELDS }.associateBy { it.id }
        CardHitMap(
            (printed.keys + laidOut.keys).flatMap { id ->
                val pieces = printed[id].orEmpty().map { it.bounds }
                val slot = laidOut[id]?.let { Rect(it.left, it.top, it.right, it.bottom) }
                // Pieces apart from each other keep a box each, so nothing between them is covered.
                val boxes = if (id in APART) pieces + listOfNotNull(slot) else listOf((pieces + listOfNotNull(slot)).reduce(::merged))
                val label = printed[id]?.first()?.label ?: laidOut.getValue(id).label
                val rows = if (id == "info") infoRows else emptyList()
                boxes.map { it.intersect(card) }.filter { it.width > 0f && it.height > 0f }
                    .map { CardHitMap.Field(id, label, it.left, it.top, it.right, it.bottom, rows = rows) }
            },
        )
    }

    /**
     * One drawn piece: [element] says which part of the card it is, [key] which one when there are several (`art:0`),
     * and [tags] which layers it's printed on. [label] names it, as the preview and a layered export's layers do
     * (`Picture 1`, `Frame border`).
     */
    class Part(
        val element: CardElement,
        val key: String,
        val bounds: Rect,
        val tags: List<String>,
        val label: String = element.displayName,
        val draw: DrawScope.() -> Unit,
    ) {
        /** Whether it's printed in white ink and nothing else. */
        val whiteOnly: Boolean get() = tags == listOf(LayerTags.WHITE)

        companion object {
            /** A part drawn from a recorded picture, which any thread can draw. */
            fun of(
                element: CardElement,
                key: String,
                bounds: Rect,
                tags: List<String>,
                picture: Picture,
                label: String = element.displayName,
            ) = Part(element, key, bounds, tags, label) { drawIntoCanvas { it.skiaCanvas.drawPicture(picture, null, null) } }
        }
    }

    /**
     * Draws the card at the scope's own scale (one card unit per pixel: scale the scope first). [tag] draws only the
     * parts on that layer; [asMask] draws them as solid white where they're opaque, as a white-ink layer prints. With no
     * [tag] it draws the card as it looks, without the parts printed in white ink only, which sit under the colour.
     */
    fun draw(scope: DrawScope, tag: String? = null, asMask: Boolean = false) = clipped(scope) { canvas ->
        val shown = if (tag == null) parts.filterNot { it.whiteOnly } else parts.filter { tag in it.tags }
        val card = this@CardScene.size
        if (asMask) {
            // Drawn into a layer of their own, then everything drawn is painted white with its own coverage.
            canvas.saveLayer(Rect(Offset.Zero, card), Paint())
            shown.forEach { it.draw(this) }
            drawRect(Color.White, size = card, blendMode = BlendMode.SrcIn)
            canvas.restore()
        } else {
            shown.forEach { it.draw(this) }
        }
    }

    /** Draws [part] alone, cut to the card as the whole card is, at the scope's own scale. */
    fun drawPart(scope: DrawScope, part: Part) = clipped(scope) { part.draw(this) }

    // Runs [block] with the canvas cut to the card and its corners.
    private fun clipped(scope: DrawScope, block: DrawScope.(androidx.compose.ui.graphics.Canvas) -> Unit) = with(scope) {
        val card = this@CardScene.size
        drawIntoCanvas { canvas ->
            val native = canvas.skiaCanvas
            val n = native.save()
            native.clipRect(org.jetbrains.skia.Rect.makeWH(card.width, card.height))
            clip?.let { native.clipPath(it, ClipMode.INTERSECT, true) }
            block(canvas)
            native.restoreToCount(n)
        }
    }

    /**
     * The part under [point] (in card units) to pick: the smallest box there, so the frame and full-card artwork, which
     * cover everything, are only picked where nothing else is.
     */
    fun partAt(point: Offset): Part? = parts.filter { it.bounds.contains(point) }.minByOrNull { it.bounds.width * it.bounds.height }

    /** Every part drawn for [key] (a part's key, or an element's id for all of its parts), merged into one box. */
    fun boundsOf(key: String): Rect? = parts.filter { it.key == key || it.element.id == key }.map { it.bounds }
        .reduceOrNull { a, b -> Rect(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom)) }

    private companion object {
        // The fields printed in pieces apart from each other.
        val APART = setOf("set")

        fun merged(a: Rect, b: Rect) = Rect(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom))

        // The fields edited on the card, and the pieces drawn apart from their field.
        val HIT_FIELDS =
            setOf(
                "name", "cost", "type", "rules", "flavor", "pt", "pt:back", "loyalty", "set", "info", "watermark", "color-indicator",
                "flipside",
            ) +
                setOf("name", "cost", "type", "rules").map { CardRenderer.ADVENTURE + it }

        // The field a part is edited with: every piece of the rules box (a saga's reminder and numerals, a station's
        // charges, a class's level costs) and a planeswalker's ability costs with the rules, both sides of a modal card's
        // tab with the tab, both halves' set symbols with the set, and every piece of the small print with the collector
        // line.
        fun hitField(key: String): String = when {
            key.startsWith("rules:") || key == "loyalty:costs" -> "rules"
            key.startsWith("flipside:") -> "flipside"
            key == "set:right" -> "set"
            key.startsWith("info") -> "info"
            else -> key
        }
    }
}
