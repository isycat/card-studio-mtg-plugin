package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.kit.pictures.drawPart
import com.isycat.cardstudio.mtg.model.CardLayouts
import com.isycat.cardstudio.mtg.model.FrameColors
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.render.frame.AdventureFrames
import com.isycat.cardstudio.mtg.render.frame.AdventureLayout
import com.isycat.cardstudio.mtg.render.frame.CaseLayout
import com.isycat.cardstudio.mtg.render.frame.M15Layout
import com.isycat.cardstudio.mtg.render.frame.PlaneswalkerLayout
import com.isycat.cardstudio.mtg.render.frame.RoomLayout
import com.isycat.cardstudio.mtg.render.frame.SagaLayout
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import kotlin.math.min

/**
 * The marks a card carries: its set symbol and its watermark, each one of the [pack]'s or a picture of the card's own,
 * fitted in the box its frame gives it.
 */
class Marks(private val pack: AssetPack) {
    /** A symbol's or watermark's picture: its size, and how to draw it into a box. */
    private class Mark(val width: Float, val height: Float, val draw: (Canvas, Rect) -> Unit)

    /**
     * [card]'s set symbol: the set's own (by its code and the card's rarity), another set's, a picture, or none. It's as
     * big as fits in [box], centred on its middle, and ends where [right] says a symbol that wide ends: on the modern frame's
     * type line where one that wide ends, elsewhere at the box's right.
     */
    fun setSymbol(card: MtgCard, images: ImageSource, box: Box, right: (Float) -> Float = endOf(box)): Pair<Rect, (Canvas) -> Unit>? {
        val code = (card.misc.setSymbol ?: card.info.set).trim().takeIf { it.isNotEmpty() && !it.equals(NONE, ignoreCase = true) }
        val mark =
            when {
                code == null -> null
                CardRenderer.isSetCode(code) ->
                    pack.svg("${CardRenderer.SET_SYMBOLS}${code.lowercase()}-${card.info.rarity.symbolSuffix}.svg")?.let(::svgMark)
                else -> pictureMark(code, images)
            } ?: return null
        val fit = code?.takeIf(CardRenderer::isSetCode)?.let { SET_SYMBOL_FITS[it.lowercase()] } ?: SymbolFit()
        val scale = min(box.w / mark.width, box.h / mark.height) * fit.scale
        val w = mark.width * scale
        val r = Rect.makeXYWH(right(w) - w + fit.dx, box.centerY - mark.height * scale / 2, w, mark.height * scale)
        return r to { c -> mark.draw(c, r) }
    }

    /**
     * The set symbol's box: the frame's, or the modern frame's moved to the end of the layout's type line (a room's on the
     * turned card).
     */
    internal fun setSymbolBox(scene: SceneParts): Box {
        val m = M15Layout.SET_SYMBOL
        fun at(right: Float, middle: Float, height: Float) = Box(right - m.w, middle - height / 2, m.w, height)
        return when (CardLayouts.of(scene.card)) {
            CardLayouts.PLANESWALKER -> PlaneswalkerLayout.run { at(SET_SYMBOL_RIGHT, of(scene.card).setSymbolMiddle, SET_SYMBOL_HEIGHT) }
            // A case's and a class's type line is at the bottom, as a saga's.
            CardLayouts.SAGA, in CardLayouts.CASE_FRAME -> SagaLayout.run { at(SET_SYMBOL_RIGHT, SET_SYMBOL_MIDDLE, SET_SYMBOL_HEIGHT) }
            CardLayouts.SAGA_CREATURE -> SagaLayout.run { at(SET_SYMBOL_RIGHT, SagaLayout.Creature.SET_SYMBOL_MIDDLE, SET_SYMBOL_HEIGHT) }
            CardLayouts.ROOM -> RoomLayout.SET_SYMBOL
            else -> scene.geometry.setSymbol
        }
    }

    /**
     * The watermark ([Marks.watermark]) in the box behind the rules text, in the colour of the text box under it (split down
     * the middle on a two-colour card, on its own side's for a card with a second spell). A room or split card has no box
     * of its own to hold one, and a battle's turned box holds none.
     */
    internal fun watermark(scene: SceneParts, images: ImageSource): Pair<Rect, (Canvas) -> Unit>? {
        val card = scene.card
        val layout = CardLayouts.of(card)
        if (layout in CardLayouts.TURNED) return null
        val box = when (layout) {
            CardLayouts.SAGA -> SagaLayout.WATERMARK
            CardLayouts.SAGA_CREATURE -> SagaLayout.Creature.WATERMARK
            in CardLayouts.TWO_SPELLS -> AdventureLayout.of(layout).watermark
            in CardLayouts.CASE_FRAME -> CaseLayout.WATERMARK
            else -> scene.geometry.watermark
        }
        val letters = FrameColors.lettersOf(card)
        val colors = if (layout in CardLayouts.TWO_SPELLS) AdventureFrames.pages(card).own to null else letters.rules to letters.rulesRight
        return watermark(card, images, box, colors)
    }

    // Where a symbol [box] holds ends, for its width: on the modern frame's type line where one that wide ends, elsewhere
    // at the box's right.
    private fun endOf(box: Box): (Float) -> Float = if (box == M15Layout.SET_SYMBOL) M15Layout::setSymbolRight else { _ -> box.right }

    /** How a set's symbol picture is set against printed cards: [scale]d from fitting its box, and moved [dx] card px. */
    private class SymbolFit(val scale: Float = 1f, val dx: Float = 0f)

    /**
     * [card]'s watermark: one of the pack's (`boros`, `guild-boros`), a set's (`dsk`), or a picture, fitted in [box] and
     * centred, see-through, tinted in the watermark colour of [colors]' first letter and, when there's a second, its right
     * half in that one's. Null when the card has none.
     */
    fun watermark(card: MtgCard, images: ImageSource, box: Box, colors: Pair<String, String?>): Pair<Rect, (Canvas) -> Unit>? {
        val choice = card.misc.watermark?.trim()?.takeIf { it.isNotEmpty() && !it.equals(NONE, ignoreCase = true) }
        val mark = choice?.let { watermarkPicture(it, images) } ?: return null
        val scale = min(box.w / mark.width, box.h / mark.height)
        val r = Rect.makeXYWH(
            box.centerX - mark.width * scale / 2,
            box.centerY - mark.height * scale / 2,
            mark.width * scale,
            mark.height * scale,
        )
        val opacity = card.misc.watermarkOpacity.toFloat().coerceIn(0f, 1f)
        val (left, right) = colors
        return r to { c ->
            c.saveLayer(r, Paint().apply { alpha = (opacity * OPAQUE).toInt() })
            mark.draw(c, r)
            val tint = { color: Int ->
                Paint().apply {
                    this.color = color
                    blendMode = BlendMode.SRC_IN
                }
            }
            c.drawRect(r, tint(CardRenderer.watermarkColor(left)))
            right?.let { c.drawRect(Rect(CardSize.WIDTH / 2, r.top, r.right, r.bottom), tint(CardRenderer.watermarkColor(it))) }
            c.restore()
        }
    }

    /** A basic land's big mana symbol, the colour [letter]'s, as big as fits in [box] and centred; null when the pack hasn't it. */
    fun landSymbol(letter: Char, box: Box): Pair<Rect, (Canvas) -> Unit>? {
        val image = pack.image(landSymbolOf(letter)) ?: return null
        val w = image.width.toFloat()
        val h = image.height.toFloat()
        val scale = min(box.w / w, box.h / h)
        val r = Rect.makeXYWH(box.centerX - w * scale / 2, box.centerY - h * scale / 2, w * scale, h * scale)
        return r to { c -> c.drawPart(image, Rect.makeWH(w, h), r, FrameCompositor.SAMPLING, null) }
    }

    private fun svgMark(svg: Svg) = Mark(svg.width, svg.height) { c, r -> svg.draw(c, r.left, r.top, r.width, r.height) }

    private fun pictureMark(source: String, images: ImageSource): Mark? {
        val image = images.image(source) ?: return null
        val w = image.width.toFloat()
        val h = image.height.toFloat()
        return Mark(w, h) { c, r -> c.drawPart(image, Rect.makeWH(w, h), r, FrameCompositor.SAMPLING, null) }
    }

    // The pack's watermark or set watermark [choice] names, or the picture it is.
    private fun watermarkPicture(choice: String, images: ImageSource): Mark? {
        val name = choice.lowercase()
        val svg =
            if (WATERMARK_NAME.matches(name)) {
                (listOf("") + WATERMARK_FAMILIES.map { "$it-" }).firstNotNullOfOrNull { pack.svg("${CardRenderer.WATERMARKS}$it$name.svg") }
                    ?: pack.svg("${CardRenderer.SET_SYMBOLS}$name-wm.svg")
            } else {
                null
            }
        return svg?.let(::svgMark) ?: pictureMark(choice, images)
    }

    companion object {
        /** The picture of the colour [letter]'s big basic land symbol. */
        fun landSymbolOf(letter: Char) = "img/frames/m15/basics/${letter.lowercaseChar()}.png"

        /**
         * The sets whose symbol pictures print a different size (or place) from what fitting the box gives, measured on
         * printed cards of each set.
         */
        private val SET_SYMBOL_FITS =
            mapOf(
                "blb" to SymbolFit(scale = 1.08f),
                "fdn" to SymbolFit(scale = 1.09f),
                "dft" to SymbolFit(scale = 0.915f),
                "lci" to SymbolFit(scale = 1.05f),
                "tla" to SymbolFit(scale = 1.04f),
                "otj" to SymbolFit(scale = 1.03f),
                "mh3" to SymbolFit(scale = 1.03f),
                "msh" to SymbolFit(dx = -13f),
            )

        private const val NONE = "none"
        private const val OPAQUE = 255

        /** The pack's watermarks are named by family (`guild-boros`); a card can name just the watermark (`boros`). */
        private val WATERMARK_FAMILIES =
            listOf("guild", "clan", "school", "family", "polis", "faction", "ability", "atla", "misc", "desparked")
        private val WATERMARK_NAME = Regex("^[a-z0-9-]{1,40}$")
    }
}
