package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.kit.card.CardHitMap
import com.isycat.cardstudio.kit.platform.getOrPut
import com.isycat.cardstudio.mtg.model.CardElement
import com.isycat.cardstudio.mtg.model.CardLayouts
import com.isycat.cardstudio.mtg.model.Design
import com.isycat.cardstudio.mtg.model.FaceIcons
import com.isycat.cardstudio.mtg.model.LayerTags
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.render.frame.FrameGeometry
import com.isycat.cardstudio.mtg.render.frame.M15Frames
import com.isycat.cardstudio.mtg.render.frame.OriginalFrames
import com.isycat.cardstudio.mtg.render.frame.SeventhFrames
import com.isycat.cardstudio.mtg.render.frame.TextBox
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Color
import org.jetbrains.skia.PictureRecorder
import org.jetbrains.skia.Rect
import kotlin.math.max
import kotlin.math.min

/**
 * A double-faced card's face being drawn: the [back] or the front, the card's [icons] ([FaceIcons]), and the back's
 * power and toughness, which a transforming card's front prints too. A [modal] card's faces each show the [other]
 * face in a tab at their foot.
 */
internal class Faces(val back: Boolean, val icons: String, val backPt: String, val modal: Boolean, val other: MtgCard)

/**
 * The parts of a card's scene as they're laid out, bottom first, each recorded as a picture. [faces] is set for a
 * face of a double-faced card, and [released] is the day the whole card came out (null for today's).
 */
internal class SceneParts(val card: MtgCard, val faces: Faces? = null, val released: String? = null) {
    /** The face is a double-faced card's back. */
    val back: Boolean get() = faces?.back == true

    /** The face is drawn on a double-faced card's own frames: the ones made for the normal layout. */
    val transform: Faces? get() = faces?.takeIf { CardLayouts.of(card) == CardLayouts.NORMAL }

    /**
     * The older frame the card is drawn on (the 2003 or 1997 frame, a [Design.OLDER_FRAMES] slug) when it's a normal
     * card with one face that asks for one, or null for the modern frame. Other layouts keep their modern frames.
     */
    val older: String? = card.design.frame.takeIf {
        faces == null && it in Design.OLDER_FRAMES && CardLayouts.of(card) == CardLayouts.NORMAL
    }

    /** The modern frame's inverted text box ([M15Frames.isInverted]): white words on the dark box and the bars. */
    val inverted: Boolean get() = older == null && transform == null && M15Frames.isInverted(card)

    val eighth: Boolean get() = older == Design.FRAME_2003
    val seventh: Boolean get() = older == Design.FRAME_1997
    val original: Boolean get() = older == Design.FRAME_1993

    /** Where a normal card's text and pictures sit on its frame. */
    val geometry: FrameGeometry get() = when (older) {
        Design.FRAME_2003 -> FrameGeometry.EIGHTH
        Design.FRAME_1997 -> FrameGeometry.SEVENTH
        Design.FRAME_1993 -> FrameGeometry.ORIGINAL
        else -> FrameGeometry.MODERN
    }

    // The 1997 and 1993 frames' white cards print the text on their frame black, with no shadow.
    private val blackOnFrame: Boolean
        get() = (seventh && SeventhFrames.blackText(card)) || (original && OriginalFrames.blackText(card))

    /** The colour of the name, type line and power/toughness, where the face doesn't say otherwise, and its shadow. */
    val barText: Int get() = if (blackOnFrame) Color.BLACK else geometry.barText
    val barShadow: TextBox.Shadow? get() = if (blackOnFrame) null else geometry.shadow

    val parts = mutableListOf<CardScene.Part>()
    val missing = mutableListOf<String>()

    /** Where fields are laid out, drawn or not, so an empty one can be clicked where it would print ([CardScene.slots]). */
    val slots = mutableListOf<CardHitMap.Field>()

    /** Where the rows of the collector line's editor are printed ([CardScene.infoRows]). */
    val infoRows = mutableListOf<CardHitMap.Row>()

    fun slot(key: String, element: CardElement, box: Box, label: String = element.displayName) {
        slots += CardHitMap.Field(key, label, box.x, box.y, box.right, box.bottom)
    }

    /** [slot], for a box given as a [Rect] (a turned layout's, turned onto the card). */
    fun slot(key: String, element: CardElement, box: Rect, label: String = element.displayName) {
        slots += CardHitMap.Field(key, label, box.left, box.top, box.right, box.bottom)
    }

    /**
     * A title bar's slots, keyed from [prefix] and labelled as [what]'s: an empty cost's at the right of [costBox], about
     * three symbols' room, and the name's ([name]), which stops short of an empty cost.
     */
    fun titleSlots(costBox: Box, costPrinted: Boolean, name: Box, prefix: String = "", what: String? = null) {
        val emptyCost = if (costPrinted) null else costBox.costRoom()
        emptyCost?.let { slot(prefix + "cost", CardElement.COST, it, what?.let { "$it mana cost" } ?: CardElement.COST.displayName) }
        val nameSlot = emptyCost?.let { name.withRight(min(name.right, it.x - CardRenderer.TITLE_GAP)) } ?: name
        slot(prefix + "name", CardElement.NAME, nameSlot, what?.let { "$it name" } ?: CardElement.NAME.displayName)
    }

    /**
     * The rules box's slots: the whole of [area] for the rules, and for flavour text the card hasn't got, the box's lower
     * third, or the room under the rules ([laid]) when they reach lower. Flavour text that's printed is found by its lines.
     */
    fun textSlots(area: Box, laid: TextBox.Laid) {
        slot("rules", CardElement.RULES, area)
        if (card.flavor.isNotBlank()) return
        val top = max(area.y + area.h * 2 / 3, laid.boundsOf(0)?.bottom ?: area.y)
        if (area.bottom - top >= MIN_FLAVOR_SLOT) slot("flavor", CardElement.FLAVOR, area.withTop(top))
    }

    /** Where a power/toughness box would print, for a creature or vehicle with none yet, on a layout that [printsPt]. */
    fun ptSlot(printsPt: Boolean) {
        val creature = PT_TYPES.any { card.type.contains(it, ignoreCase = true) }
        if (creature && card.pt.isBlank() && printsPt) slot("pt", CardElement.PT, geometry.pt)
    }

    private companion object {
        // The least room under the rules worth a slot for flavour text the card hasn't got: about a line.
        const val MIN_FLAVOR_SLOT = 60f

        // The card types that print a power/toughness box.
        val PT_TYPES = listOf("Creature", "Vehicle")
    }

    // The layers each element's text goes on unless the card chooses, as [text] finds them.
    private val defaults = mutableMapOf<CardElement, MutableSet<String>>()

    /** The layers each element's text goes on unless the card chooses, where they aren't the element's default. */
    fun layerDefaults(): Map<String, List<String>> = defaults.mapNotNull { (element, tags) ->
        val ordered = element.defaultTags.filter { it in tags }
        if (ordered == element.defaultTags) null else element.id to ordered
    }.toMap()

    fun add(
        element: CardElement,
        bounds: Rect?,
        key: String = element.id,
        label: String = element.displayName,
        tags: List<String> = card.tagsOf(element),
        draw: (Canvas) -> Unit,
    ) {
        val box = bounds?.intersect(CardRenderer.FULL) ?: return
        if (box.isEmpty) return
        val recorder = PictureRecorder()
        draw(recorder.beginRecording(CardRenderer.FULL))
        val picture = recorder.finishRecordingAsPicture()
        val composeBounds = androidx.compose.ui.geometry.Rect(box.left, box.top, box.right, box.bottom)
        parts += CardScene.Part.of(element, key, composeBounds, tags, picture, label)
    }

    /**
     * A text part, on the element's layers unless it's in black ink ([blackInk]): that needs no white under it, so
     * it goes on the rest alone, and its [symbols], which are coloured, get the white under them as a part of their
     * own. The card's own choice of the element's layers wins.
     */
    fun text(
        element: CardElement,
        bounds: Rect?,
        blackInk: Boolean,
        key: String = element.id,
        label: String = element.displayName,
        symbols: ((Canvas) -> Unit)? = null,
        draw: (Canvas) -> Unit,
    ) {
        val own = if (blackInk) element.defaultTags - LayerTags.WHITE else element.defaultTags
        defaults.getOrPut(element) { mutableSetOf() } += own
        if (own == element.defaultTags || element.id in card.layers) return add(element, bounds, key, label, draw = draw)
        add(element, bounds, key, label, own, draw)
        symbols?.let { add(element, bounds, key, "$label symbols", listOf(LayerTags.WHITE), draw = it) }
    }

    /** [laid] (or its group [group]) as a text part, drawn in [style]'s colours: see the other [text]. */
    fun text(
        element: CardElement,
        laid: TextBox.Laid,
        key: String = element.id,
        label: String = element.displayName,
        group: Int? = null,
        style: TextBox = laid.style,
    ) {
        val bounds = if (group == null) laid.bounds else laid.boundsOf(group)
        text(element, bounds, style.blackInk, key, label, laid.symbols(group)) { laid.drawWith(style, it, group) }
    }

    /** Text laid out in several boxes ([laid], a band each, or their group [group]) as one text part: see the first [text]. */
    fun text(element: CardElement, bounds: Rect?, laid: List<TextBox.Laid>, key: String, label: String, group: Int? = null) =
        text(element, bounds, laid.all { it.style.blackInk }, key, label, TextBox.symbolsOf(laid, group)) { c ->
            laid.forEach { it.draw(c, group) }
        }
}
