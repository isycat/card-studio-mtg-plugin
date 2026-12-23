package com.isycat.cardstudio.mtg.render

import androidx.compose.ui.geometry.Size
import com.isycat.cardstudio.kit.io.LocalFile
import com.isycat.cardstudio.kit.pictures.pictureName
import com.isycat.cardstudio.kit.platform.ConcurrentMap
import com.isycat.cardstudio.kit.platform.currentYear
import com.isycat.cardstudio.kit.platform.getOrPut
import com.isycat.cardstudio.kit.platform.toRadians
import com.isycat.cardstudio.mtg.model.Adventure
import com.isycat.cardstudio.mtg.model.ArtLayer
import com.isycat.cardstudio.mtg.model.ArtPlacement
import com.isycat.cardstudio.mtg.model.BasicLands
import com.isycat.cardstudio.mtg.model.CardElement
import com.isycat.cardstudio.mtg.model.CardLayouts
import com.isycat.cardstudio.mtg.model.ClassLevels
import com.isycat.cardstudio.mtg.model.Face
import com.isycat.cardstudio.mtg.model.FaceIcons
import com.isycat.cardstudio.mtg.model.Flipside
import com.isycat.cardstudio.mtg.model.FrameColors
import com.isycat.cardstudio.mtg.model.LoyaltyAbilities
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.SagaChapters
import com.isycat.cardstudio.mtg.model.StationThresholds
import com.isycat.cardstudio.mtg.render.frame.AdventureFrames
import com.isycat.cardstudio.mtg.render.frame.AdventureLayout
import com.isycat.cardstudio.mtg.render.frame.BattleFrames
import com.isycat.cardstudio.mtg.render.frame.BattleLayout
import com.isycat.cardstudio.mtg.render.frame.CaseFrames
import com.isycat.cardstudio.mtg.render.frame.CaseLayout
import com.isycat.cardstudio.mtg.render.frame.ClassLayout
import com.isycat.cardstudio.mtg.render.frame.ColorIndicator
import com.isycat.cardstudio.mtg.render.frame.EighthFrames
import com.isycat.cardstudio.mtg.render.frame.FrameLayer
import com.isycat.cardstudio.mtg.render.frame.M15Frames
import com.isycat.cardstudio.mtg.render.frame.M15Layout
import com.isycat.cardstudio.mtg.render.frame.ModalFrames
import com.isycat.cardstudio.mtg.render.frame.ModalLayout
import com.isycat.cardstudio.mtg.render.frame.OriginalFrames
import com.isycat.cardstudio.mtg.render.frame.PlaneswalkerFrames
import com.isycat.cardstudio.mtg.render.frame.PlaneswalkerLayout
import com.isycat.cardstudio.mtg.render.frame.RoomFrames
import com.isycat.cardstudio.mtg.render.frame.RoomLayout
import com.isycat.cardstudio.mtg.render.frame.RunStyle
import com.isycat.cardstudio.mtg.render.frame.SagaFrames
import com.isycat.cardstudio.mtg.render.frame.SagaLayout
import com.isycat.cardstudio.mtg.render.frame.SeeThroughFrames
import com.isycat.cardstudio.mtg.render.frame.SeventhFrames
import com.isycat.cardstudio.mtg.render.frame.SplitFrames
import com.isycat.cardstudio.mtg.render.frame.SplitLayout
import com.isycat.cardstudio.mtg.render.frame.SpreeFrames
import com.isycat.cardstudio.mtg.render.frame.StationFrames
import com.isycat.cardstudio.mtg.render.frame.StationLayout
import com.isycat.cardstudio.mtg.render.frame.TextBox
import com.isycat.cardstudio.mtg.render.frame.TransformFrames
import com.isycat.cardstudio.mtg.render.frame.TransformLayout
import com.isycat.cardstudio.mtg.render.frame.Turn
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.Color
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Matrix33
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PathBuilder
import org.jetbrains.skia.PathDirection
import org.jetbrains.skia.RRect
import org.jetbrains.skia.Rect
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Lays a card out on its frame and records each element as a part of a [CardScene]: the artwork, the stacked frame,
 * the watermark, the name, cost and type line, the set symbol, the rules and flavour text, power/toughness and the
 * collector line, each placed where the printed modern frame places them.
 *
 * Where a layout could leave something to chance, the card is drawn the way printed cards are: the name stops short of the
 * mana cost and the type line short of the set symbol (both shrink instead of running under them), and the watermark
 * takes the colour of the text box it sits in.
 */
class CardRenderer(private val pack: AssetPack, private val grades: FrameGrades = FrameGrades.BUNDLED) {
    // A compositor for each era's grades ([FrameGrades.eraOf]).
    private val compositors = ConcurrentMap<String, FrameCompositor>()
    private val text = CardText(pack)
    private val oldText = CardText(pack, oldSymbols = true)
    private val olderInfo = OlderInfo(text)
    private val abilities = PlaneswalkerAbilities(pack)
    private val chapters = SagaText(pack, grades)
    private val stations = StationText(pack)
    private val classes = ClassText(pack, text)
    private val rooms = RoomText(text)
    private val battles = BattleText(text)
    private val marks = Marks(pack)

    /**
     * [card]'s [face] laid out, with its own pictures read relative to [cardDir], and the legal line's year [year].
     */
    fun scene(card: MtgCard, cardDir: LocalFile? = null, year: Int = currentYear(), face: Face = Face.FRONT): CardScene =
        scene(card, ImageSource { pack.cardImage(it, cardDir) }, year, face)

    /**
     * [whole]'s [face] laid out (the back face of a double-faced card on the back's frame), with its own pictures (art,
     * and a set symbol or watermark of its own) from [images].
     */
    fun scene(whole: MtgCard, images: ImageSource, year: Int = currentYear(), face: Face = Face.FRONT): CardScene {
        val scene = partsOf(whole, face)
        val card = scene.card
        card.misc.background?.let(::parseColor)?.let { color ->
            scene.add(CardElement.BACKGROUND, FULL) { it.drawRect(FULL, Paint().apply { this.color = color }) }
        }
        art(scene, images, ArtPlacement.BEHIND_FRAME)
        // A planeswalker's abilities and a station's thresholds are laid out first: a planeswalker's bands go over the
        // art, under the frame, and a station's over the frame's see-through text box.
        val walker = if (isPlaneswalker(card)) abilities(card) else null
        val station = if (CardLayouts.of(card) == CardLayouts.STATION) thresholds(card) else null
        bands(scene, walker)
        frame(scene, images)
        stationBands(scene, station)
        art(scene, images, ArtPlacement.ABOVE_FRAME)
        marks.watermark(scene, images)?.let { (bounds, draw) -> scene.add(CardElement.WATERMARK, bounds, draw = draw) }
        title(scene, images)
        val hasPt = layoutText(scene, walker, station)
        if (hasPt && walker == null) pt(scene) else scene.ptSlot(printsPt(card))
        info(scene, year, hasPt)
        art(scene, images, ArtPlacement.ABOVE_TEXT)
        val clip = if (card.misc.squareCorners) null else PathBuilder().addRRect(CORNERS, PathDirection.CLOCKWISE, 0).detach()
        return CardScene(
            Size(CardSize.WIDTH, CardSize.HEIGHT),
            scene.parts,
            clip,
            scene.missing.distinct(),
            scene.layerDefaults(),
            scene.slots,
        )
    }

    /** Stacks [whole]'s [face]'s frame a little at a time ([FrameCompositor.prepare]), so [scene] finds it stacked. */
    suspend fun prepare(whole: MtgCard, face: Face, pause: suspend () -> Unit) {
        val scene = partsOf(whole, face)
        val (outer, boxes) = stacksOf(scene.card, layersOf(scene))
        val frames = framesOf(scene)
        frames.prepare(outer, pause)
        frames.prepare(boxes, pause)
    }

    // The frame's [layers] as they're stacked: the border and the frame around the art, then the boxes over the pictures
    // put between them; or, with no such picture, nothing, then all of them.
    private fun stacksOf(card: MtgCard, layers: List<FrameLayer>): Pair<List<FrameLayer>, List<FrameLayer>> =
        if (splits(card)) M15Frames.split(layers) else emptyList<FrameLayer>() to layers

    private fun splits(card: MtgCard): Boolean = card.art.any { it.placement == ArtPlacement.ABOVE_BORDER && !it.hidden }

    /** The layers [whole]'s [face]'s frame is stacked from, top first, as [scene] draws it. */
    internal fun frameLayers(whole: MtgCard, face: Face = Face.FRONT): List<FrameLayer> = layersOf(partsOf(whole, face))

    // [whole]'s [face] to lay out: a double-faced card's on its own frames.
    private fun partsOf(whole: MtgCard, face: Face): SceneParts {
        val card = whole.face(face)
        val faces = whole.back?.let { back ->
            val onBack = face == Face.BACK && card === back
            Faces(onBack, FaceIcons.of(whole), back.pt, FaceIcons.isModal(whole), if (onBack) whole else back)
        }
        return SceneParts(card, faces, whole.info.released)
    }

    // The compositor for [scene]'s card: with the grades of the print it came out in.
    private fun framesOf(scene: SceneParts): FrameCompositor {
        val era = grades.eraOf(scene.released)
        return compositors.getOrPut(era) { FrameCompositor(pack, grades.at(era)) }
    }

    /**
     * The text [scene]'s card's layout sets under the title bar: the rules box's, a planeswalker's abilities ([walker]),
     * a saga's chapters, an adventurer's or omen's two sides or a station's thresholds ([station]); a room's are set with
     * its title. True when the card has
     * a power/toughness box, or a loyalty shield in its place, at the frame's bottom right.
     */
    private fun layoutText(scene: SceneParts, walker: PlaneswalkerAbilities.Laid?, station: StationText.Laid?): Boolean {
        val card = scene.card
        val layout = CardLayouts.of(card)
        when {
            walker != null -> planeswalker(scene, walker)
            station != null -> station(scene, station)
            layout in CardLayouts.SAGAS -> saga(scene, creature = layout == CardLayouts.SAGA_CREATURE)
            layout in CardLayouts.TWO_SPELLS -> adventure(scene, layout)
            layout == CardLayouts.CASE -> caseRules(scene)
            layout == CardLayouts.CLASS -> classLevels(scene)
            // A room's doors, a split card's halves and a battle's text are set with the title (see room, split and battle).
            layout in CardLayouts.TURNED -> Unit
            // A modal card's rules box stops above the tab at its foot, clear of the holo stamp, its text centred as printed.
            scene.transform?.modal == true -> rules(scene, ModalLayout.RULES, clearStamp = false, middle = ModalLayout.RULES_MIDDLE)
            landSymbol(scene) -> Unit
            else -> rules(scene)
        }
        scene.transform?.takeIf { it.modal }?.let { flipside(scene, it) }
        backPtOf(scene)?.let { scene.text(CardElement.PT, it, "pt:back", "Back face's power/toughness") }
        // A planeswalker's loyalty shield takes the power/toughness box's place, and the legal line moves past it the same.
        return walker != null || hasPtBox(card)
    }

    // Whether [card] prints a power/toughness box at the frame's bottom right.
    private fun hasPtBox(card: MtgCard): Boolean = printsPt(card) && card.pt.isNotBlank()

    // Whether [card]'s layout has a power/toughness box at the frame's bottom right, when the card has numbers for it.
    private fun printsPt(card: MtgCard): Boolean {
        val layout = CardLayouts.of(card)
        return layout in CardLayouts.MODERN || layout == CardLayouts.SAGA_CREATURE || layout in CardLayouts.TWO_SPELLS
    }

    /** The pictures placed at [placement], in the card's order. */
    private fun art(scene: SceneParts, images: ImageSource, placement: ArtPlacement) = scene.card.art.forEachIndexed { i, a ->
        if (a.placement != placement || a.hidden) return@forEachIndexed
        val image = images.image(a.source) ?: return@forEachIndexed
        val placed = placerOf(scene, a, image)
        val carried = carried(scene, placement, placed)
        val extended = extension(scene, placement, placed)
        val tags = a.layers ?: scene.card.tagsOf(CardElement.ART)
        val clip = clipOf(scene, a)
        val reach = extended ?: carried?.let { TextBox.union(placed.bounds, it) } ?: placed.bounds
        val bounds = reach.intersect(clip) ?: return@forEachIndexed
        scene.add(CardElement.ART, bounds, key = "art:$i", label = pictureName(i, scene.card.art.size), tags = tags) { c ->
            val n = c.save()
            c.clipRect(clip)
            extended?.let { placed.drawExtended(c, image, it) }
            placed.draw(c, image)
            carried?.let { placed.drawCarried(c, image, it) }
            c.restoreToCount(n)
        }
    }

    // A planeswalker's picture under the frame that ends above the abilities (the window's art alone) is carried on down
    // behind them from its foot.
    private fun carried(scene: SceneParts, placement: ArtPlacement, placed: ArtPlacer) =
        if (CardLayouts.of(scene.card) == CardLayouts.PLANESWALKER && placement == ArtPlacement.BEHIND_FRAME) {
            placed.carryTo(PlaneswalkerLayout.ART.bottom)
        } else {
            null
        }

    // A split card's picture keeps to its half.
    private fun clipOf(scene: SceneParts, a: ArtLayer) =
        if (CardLayouts.of(scene.card) == CardLayouts.SPLIT) SplitLayout.of(scene.card).let { it.clip(it.of(a)) } else FULL

    // A station's or a battle's picture under the frame that covers its window alone (an art crop) is carried on,
    // mirrored, over the whole card, where the frame shows it round its boxes, and so is one under a see-through frame
    // ([SeeThroughFrames]), which shows it.
    private fun extension(scene: SceneParts, placement: ArtPlacement, placed: ArtPlacer): Rect? {
        val under = CardLayouts.of(scene.card) in EXTENDED || SeeThroughFrames.applies(scene.card)
        val behind = under && placement == ArtPlacement.BEHIND_FRAME
        return if (behind) placed.extendTo(FULL) else null
    }

    // Where [a]'s picture [image] goes. A room's, battle's or split card's picture reads with the card turned as its text
    // does (on its side, or an aftermath card's top half upright); a split card's picture of both halves shows its half's, the left
    // or right of it ([SplitLayout.Halves.cut]); a planeswalker's or station's runs down from the top of its art window.
    private fun placerOf(scene: SceneParts, a: ArtLayer, image: org.jetbrains.skia.Image): ArtPlacer {
        val layout = CardLayouts.of(scene.card)
        val halves = SplitLayout.of(scene.card).takeIf { layout == CardLayouts.SPLIT }
        val turn =
            halves?.of(a)?.turn?.degrees ?: if (layout == CardLayouts.ROOM || layout == CardLayouts.BATTLE) -RoomLayout.QUARTER else 0f
        val (srcLeft, width) = halves?.takeIf { a.bothHalves }?.cut(a, image.width.toFloat()) ?: (0f to image.width.toFloat())
        return ArtPlacer(a, width, image.height.toFloat(), artBox(scene, a), turn, srcLeft, fromTop = layout in WINDOWED)
    }

    /**
     * The stacked frame, and the pictures that sit over its border but under its boxes. With any such picture, the frame
     * is two parts: the border and the frame around the art under the picture, the boxes, crown and stamp over it.
     */
    private fun frame(scene: SceneParts, images: ImageSource) {
        val card = scene.card
        val layers = layersOf(scene)
        val frames = framesOf(scene)
        scene.missing += frames.missing(layers)
        val (outer, boxes) = stacksOf(card, layers)
        fun add(stack: List<FrameLayer>, label: String) {
            if (stack.isEmpty()) return
            val image = frames.compose(stack) ?: return
            scene.add(CardElement.FRAME, FULL, label = label) { c ->
                c.drawImageRect(image, FULL, FULL, FrameCompositor.SAMPLING, null, true)
            }
        }
        add(outer, "Frame border")
        art(scene, images, ArtPlacement.ABOVE_BORDER)
        add(boxes, if (splits(card)) "Frame boxes" else CardElement.FRAME.displayName)
    }

    // The layers of [scene]'s card's frame, top first, as its layout has them (glass, for a see-through frame).
    private fun layersOf(scene: SceneParts): List<FrameLayer> {
        val card = scene.card
        val layers = when {
            card.misc.hideFrame -> emptyList()
            else -> when (CardLayouts.of(card)) {
                CardLayouts.PLANESWALKER -> PlaneswalkerFrames.layers(card)
                CardLayouts.SAGA -> SagaFrames.layers(card)
                CardLayouts.SAGA_CREATURE -> SagaFrames.layers(card, creature = true)
                in CardLayouts.TWO_SPELLS -> AdventureFrames.layers(card)
                CardLayouts.STATION -> StationFrames.layers(card)
                in CardLayouts.CASE_FRAME -> CaseFrames.layers(card)
                CardLayouts.SPREE -> SpreeFrames.layers(card)
                CardLayouts.ROOM -> RoomFrames.layers(card)
                CardLayouts.SPLIT -> SplitFrames.layers(card)
                CardLayouts.BATTLE -> BattleFrames.layers(card)
                else -> normalFrames(scene)
            }
        }
        val glass = scene.older == null && scene.transform == null && SeeThroughFrames.applies(card)
        return if (glass) SeeThroughFrames.of(layers, devoid = Regex("\\bDevoid\\b").containsMatchIn(card.rules)) else layers
    }

    // The card's text set with the 1993 frame's old mana symbols on that frame, and today's elsewhere.
    private fun textOf(scene: SceneParts): CardText = if (scene.original) oldText else text

    // A normal card's frame: the modern frame, the 2003, 1997 or 1993 frame, or a double-faced card's own.
    private fun normalFrames(scene: SceneParts): List<FrameLayer> {
        if (scene.eighth) return EighthFrames.layers(scene.card)
        if (scene.seventh) return SeventhFrames.layers(scene.card)
        if (scene.original) return OriginalFrames.layers(scene.card)
        val faces = scene.transform ?: return M15Frames.layers(scene.card)
        return if (faces.modal) {
            ModalFrames.layers(scene.card, faces.back, faces.other)
        } else {
            TransformFrames.layers(scene.card, faces.back, faces.icons)
        }
    }

    /**
     * A planeswalker's abilities in their bands, each loyalty cost in its badge, and the starting loyalty in the shield.
     * The bands and badges are part of the frame; the abilities print as the rules text, the costs and loyalty as loyalty.
     */
    private fun planeswalker(scene: SceneParts, laid: PlaneswalkerAbilities.Laid) {
        val card = scene.card
        if (!card.misc.hideFrame) {
            scene.add(CardElement.FRAME, abilities.badgeBounds(laid), key = "frame:badges", label = "Loyalty badges") { c ->
                abilities.drawBadges(c, laid)
            }
        }
        scene.text(CardElement.RULES, laid.bounds, laid.bands.map { it.laid }, CardElement.RULES.id, CardElement.RULES.displayName)
        val costStyle = styled(card, "loyalty", TextBox(PlaneswalkerLayout.LOYALTY, PlaneswalkerLayout.BADGE_TEXT_SIZE, Color.WHITE))
        val costBounds = abilities.costBounds(laid)
        scene.text(CardElement.LOYALTY, costBounds, TextBox.isBlack(costStyle.color), "loyalty:costs", "Loyalty costs") { c ->
            abilities.drawCosts(c, laid, costStyle.color)
        }
        scene.slot("loyalty", CardElement.LOYALTY, PlaneswalkerLayout.LOYALTY)
        if (card.loyalty.isNotBlank()) {
            val loyalty =
                styled(
                    card,
                    "loyalty",
                    TextBox(PlaneswalkerLayout.LOYALTY, PlaneswalkerLayout.LOYALTY_SIZE, Color.WHITE, TextBox.Align.CENTER, oneLine = true),
                ).layout(text.line(card.loyalty, RunStyle(Fonts.BELEREN_SMALL_CAPS)))
            scene.text(CardElement.LOYALTY, loyalty)
        }
    }

    /** [card]'s abilities laid out in their bands, at the rules text's size. */
    private fun abilities(card: MtgCard): PlaneswalkerAbilities.Laid {
        val m = card.misc
        val size = PlaneswalkerLayout.ABILITY_SIZE + m.rulesSizeOffset.toFloat()
        // Flavour text, rare on a planeswalker, gets a band of its own at the bottom.
        val flavor = card.flavor.takeIf { it.isNotBlank() }?.let { LoyaltyAbilities.Ability(null, it) }
        val bands = LoyaltyAbilities.bands(card.rules) + listOfNotNull(flavor)
        return abilities.layout(bands, size, { styled(card, "rules", it) }, PlaneswalkerLayout.of(card)) { ability ->
            if (ability === flavor) {
                text.rules("", ability.text, m.italicReminders, m.hideReminders, flavorBar = false)
            } else {
                text.rules(ability.text, "", m.italicReminders, m.hideReminders, m.flavorBar)
            }
        }
    }

    // A planeswalker's ability bands, shaded over the art, under the frame.
    private fun bands(scene: SceneParts, laid: PlaneswalkerAbilities.Laid?) {
        if (laid == null || scene.card.misc.hideFrame) return
        scene.add(CardElement.FRAME, laid.boxes.abilities.rect, key = "frame:bands", label = "Ability bands") { c ->
            abilities.drawBands(c, laid)
        }
    }

    /**
     * A saga's reminder at the top and its chapters down the text box, the lines and badges over the banner (part of the
     * frame), and the numerals in them (printed as the rules text).
     */
    private fun saga(scene: SceneParts, creature: Boolean) {
        val card = scene.card
        val m = card.misc
        val size = SagaLayout.CHAPTER_SIZE + m.rulesSizeOffset.toFloat()
        val areas = if (creature) SagaText.CREATURE else SagaText.SAGA
        val saga = SagaChapters.of(card.rules, creature)
        val laid = chapters.layout(saga, size, { styled(card, "rules", it) }, areas) { paragraph ->
            text.rules(paragraph, "", m.italicReminders, m.hideReminders, m.flavorBar)
        }
        scene.slot("rules", CardElement.RULES, if (creature) SagaLayout.Creature.CHAPTERS else SagaLayout.CHAPTERS)
        // A saga creature's keywords and flavour go in the box across the bottom, centred.
        if (creature && (saga.keywords.isNotBlank() || card.flavor.isNotBlank())) {
            val area = SagaLayout.Creature.FLAVOR
            val box = styled(card, "rules", TextBox(area, size, align = TextBox.Align.CENTER))
            val bottom = box.layout(text.rules(saga.keywords, card.flavor, m.italicReminders, m.hideReminders, m.flavorBar))
            scene.text(CardElement.RULES, bottom, "rules:keywords", "Keywords", group = 0)
            val flavorStyle = styled(card, "flavor", TextBox(area, size, align = TextBox.Align.CENTER))
            scene.text(CardElement.FLAVOR, bottom, group = CardText.FLAVOR, style = flavorStyle)
        }
        if (!m.hideFrame) {
            scene.add(CardElement.FRAME, chapters.badgeBounds(laid), key = "frame:chapters", label = "Chapter badges") { c ->
                chapters.drawBadges(c, laid)
            }
        }
        val rules = styled(card, "rules", TextBox(areas.chapters, size))
        scene.text(CardElement.RULES, laid.bounds, laid.bands.map { it.laid }, "rules", "Chapters")
        laid.intro?.let { intro -> scene.text(CardElement.RULES, intro, "rules:intro", "Reminder") }
        val numerals = chapters.numeralBounds(laid)
        scene.text(CardElement.RULES, numerals, TextBox.isBlack(rules.color), "rules:numerals", "Chapter numerals") { c ->
            chapters.drawNumerals(c, laid, rules.color)
        }
    }

    /** [card]'s thresholds laid out in their bands, at the rules text's size. */
    private fun thresholds(card: MtgCard): StationText.Laid {
        val m = card.misc
        val size = StationLayout.TEXT_SIZE + m.rulesSizeOffset.toFloat()
        val lastRight = when {
            card.pt.isNotBlank() -> StationLayout.PT_TEXT_RIGHT
            card.type.contains("Spacecraft") -> StationLayout.SPACECRAFT_TEXT_RIGHT
            else -> StationLayout.TEXT_RIGHT
        }
        return stations.layout(StationThresholds.of(card.rules), size, lastRight, { styled(card, "rules", it) }) { paragraph ->
            text.rules(paragraph, "", m.italicReminders, m.hideReminders, m.flavorBar)
        }
    }

    // A station's bands, shading the frame's see-through text box.
    private fun stationBands(scene: SceneParts, laid: StationText.Laid?) {
        if (laid == null || scene.card.misc.hideFrame) return
        val shade = StationFrames.bandShade(scene.card)
        scene.add(CardElement.FRAME, laid.bandBounds, key = "frame:bands", label = "Threshold bands") { c ->
            stations.drawBands(c, laid, shade)
        }
    }

    /**
     * A station's text: what it always has at the top, each threshold's abilities in its band (printed as the rules
     * text), the badges and power/toughness box (part of the frame), the charges in the badges and the power/toughness.
     */
    private fun station(scene: SceneParts, laid: StationText.Laid) {
        val card = scene.card
        if (!card.misc.hideFrame) {
            scene.add(CardElement.FRAME, stations.badgeBounds(laid), key = "frame:badges", label = "Threshold badges") { c ->
                stations.drawBadges(c, laid, StationFrames.badge(card))
            }
        }
        laid.intro?.let { intro -> scene.text(CardElement.RULES, intro, "rules:intro", "Rules text") }
        scene.text(CardElement.RULES, laid.bounds, laid.bands.map { it.laid }, "rules", "Thresholds")
        scene.slot("rules", CardElement.RULES, StationLayout.TEXT_AREA)
        val charges = styled(card, "rules", TextBox(StationLayout.TEXT_AREA, StationLayout.BADGE_TEXT_SIZE, Color.WHITE))
        val badges = stations.badgeBounds(laid)
        scene.text(CardElement.RULES, badges, TextBox.isBlack(charges.color), "rules:charges", "Threshold charges") { c ->
            stations.drawCharges(c, laid, charges.color)
        }
        val ptRect = stations.ptRect(laid)
        if (card.pt.isBlank() || ptRect == null) return
        if (!card.misc.hideFrame) {
            scene.add(CardElement.FRAME, ptRect, key = "frame:pt", label = "Power/toughness box") { c ->
                stations.drawPtBox(c, laid, StationFrames.pt(card))
            }
        }
        val box = Box(ptRect.left, ptRect.top, ptRect.width, ptRect.height)
        val pt =
            styled(card, "pt", TextBox(box, StationLayout.PT_TEXT_SIZE, Color.WHITE, TextBox.Align.CENTER, oneLine = true))
                .layout(text.line(card.pt, RunStyle(Fonts.BELEREN_SMALL_CAPS)))
        scene.text(CardElement.PT, pt)
    }

    /**
     * A class's levels down the rules half: the bars between them (part of the frame), the levels' text (the last with
     * the flavour text), and each bar's cost and level.
     */
    private fun classLevels(scene: SceneParts) {
        val card = scene.card
        val m = card.misc
        val levels = ClassLevels.of(card.rules)
        val size = ClassLayout.RULES_SIZE + m.rulesSizeOffset.toFloat()
        val reminder = levels.firstOrNull()?.let { text.classReminder(it.text, m.italicReminders, m.hideReminders) }
        val laid = classes.layout(levels, size, { styled(card, "rules", it) }, reminder?.first) { i, rules ->
            val flavor = if (i == levels.lastIndex) card.flavor else ""
            text.rules(if (i == 0 && reminder != null) reminder.second else rules, flavor, m.italicReminders, m.hideReminders, m.flavorBar)
        }
        if (!m.hideFrame) {
            scene.add(CardElement.FRAME, laid.barBounds, key = "frame:levels", label = "Level bars") { c -> classes.drawBars(c, laid) }
        }
        scene.text(CardElement.RULES, laid.bounds(0), laid.texts, "rules", "Levels", group = 0)
        scene.slot("rules", CardElement.RULES, ClassLayout.RULES)
        laid.levels.lastOrNull()?.let { last ->
            scene.text(CardElement.FLAVOR, last, group = CardText.FLAVOR, style = styled(card, "flavor", last.style))
        }
        scene.text(CardElement.RULES, laid.barTextBounds, laid.bars.flatMap { it.texts }, "rules:levels", "Level costs")
    }

    /**
     * An adventurer's book, or an omen's or a prepared spell's two boxes: the second spell on one side (its name and cost
     * in the top band, its type line in the one under it, both in white, and its rules under them), and the card's own
     * rules and flavour on the other.
     */
    private fun adventure(scene: SceneParts, layout: String) {
        val boxes = AdventureLayout.of(layout)
        val what = when (layout) {
            CardLayouts.OMEN -> "Omen"
            CardLayouts.PREPARE -> "Prepared spell"
            else -> "Adventure"
        }
        val card = scene.card
        val m = card.misc
        val adventure = card.adventure ?: Adventure()
        val costBox = TextBox(
            boxes.cost,
            AdventureLayout.COST_SIZE,
            Color.WHITE,
            TextBox.Align.RIGHT,
            oneLine = true,
            shadow = TextBox.Shadow(M15Layout.COST_SHADOW_X, M15Layout.COST_SHADOW_Y),
        )
        val cost = styled(card, "cost", costBox).layout(text.cost(adventure.cost))
        scene.add(CardElement.COST, cost.bounds, key = ADVENTURE + "cost", label = "$what mana cost") { cost.draw(it) }
        val nameBox = boxes.name
        val nameRight = cost.bounds?.let { min(nameBox.right, it.left - TITLE_GAP) } ?: nameBox.right
        val name =
            styled(card, "name", TextBox(nameBox.withRight(nameRight), AdventureLayout.NAME_SIZE, Color.WHITE, oneLine = true))
                .layout(text.line(adventure.name, RunStyle(Fonts.BELEREN)))
        scene.text(CardElement.NAME, name, ADVENTURE + "name", "$what name")
        scene.titleSlots(boxes.cost, cost.bounds != null, nameBox.withRight(nameRight), ADVENTURE, what)
        val type =
            styled(card, "type", TextBox(boxes.type, AdventureLayout.TYPE_SIZE, Color.WHITE, oneLine = true))
                .layout(text.line(adventure.type, RunStyle(Fonts.BELEREN)))
        scene.text(CardElement.TYPE, type, ADVENTURE + "type", "$what type line")
        scene.slot(ADVENTURE + "type", CardElement.TYPE, boxes.type, "$what type line")
        val spellText = text.rules(adventure.rules, "", m.italicReminders, m.hideReminders, m.flavorBar)
        fun spell(size: Float) = styled(card, "rules", TextBox(boxes.spellRules, size)).layout(spellText)
        // An adventure's or omen's right side ends well above the holo stamp; a prepare frame's left box runs down beside it.
        val clear = layout == CardLayouts.PREPARE
        val most = boxes.rulesSize + m.rulesSizeOffset.toFloat()
        val ownFit = ownRules(scene, boxes.rules, most, clear, boxes.rulesMiddle).first.size
        val (spellSize, ownSize) = AdventureLayout.sides(spell(most).size, ownFit)
        val rules = spell(spellSize)
        scene.text(CardElement.RULES, rules, ADVENTURE + "rules", "$what rules text")
        scene.slot(ADVENTURE + "rules", CardElement.RULES, boxes.spellRules, "$what rules text")
        rules(scene, boxes.rules, ownSize, clearStamp = clear, middle = boxes.rulesMiddle)
    }

    private fun isPlaneswalker(card: MtgCard) = CardLayouts.of(card) == CardLayouts.PLANESWALKER

    // The box [a] is fitted to: a split card's half's, or the layout's. A planeswalker's or station's picture fits its art
    // window, as printed, and one as tall as the card runs on down from its top.
    private fun artBox(scene: SceneParts, a: ArtLayer) = when (CardLayouts.of(scene.card)) {
        CardLayouts.SPLIT -> SplitLayout.of(scene.card).of(a).art
        CardLayouts.PLANESWALKER -> PlaneswalkerLayout.of(scene.card).window
        CardLayouts.SAGA -> SagaLayout.ART
        CardLayouts.SAGA_CREATURE -> SagaLayout.Creature.ART
        CardLayouts.STATION -> StationLayout.WINDOW
        in CardLayouts.CASE_FRAME -> CaseLayout.ART
        CardLayouts.ROOM -> RoomLayout.ART
        CardLayouts.BATTLE -> BattleLayout.ART
        else -> scene.geometry.art
    }

    /** The title bar's mana cost and name, and the type line's set symbol and type. */
    private fun title(scene: SceneParts, images: ImageSource) {
        val card = scene.card
        when (CardLayouts.of(card)) {
            CardLayouts.ROOM -> return room(scene, images)
            CardLayouts.SPLIT -> return split(scene, images)
            CardLayouts.BATTLE -> return battle(scene, images)
        }
        val walker = isPlaneswalker(card)
        val g = scene.geometry
        // A double-faced card's back prints its title and type in white on its darker bars; a transforming card's stops
        // short of its icon, which a modal card has at the start of both faces' title bars.
        val back = scene.transform?.back == true
        val modal = scene.transform?.modal == true
        val barText = if (back || scene.inverted) Color.WHITE else scene.barText
        // The cost first: the name stops short of it.
        val costBox = TextBox(
            when {
                walker -> PlaneswalkerLayout.COST
                back && !modal -> M15Layout.COST.withRight(TransformFrames.BACK_ICON.x - TITLE_GAP)
                else -> g.cost
            },
            g.costSize,
            align = TextBox.Align.RIGHT,
            oneLine = true,
            shadow = TextBox.Shadow(M15Layout.COST_SHADOW_X, M15Layout.COST_SHADOW_Y),
        )
        val cost = styled(card, "cost", costBox).layout(textOf(scene).cost(card.cost))
        scene.add(CardElement.COST, cost.bounds) { cost.draw(it) }
        val nameBox = when {
            walker -> PlaneswalkerLayout.NAME
            modal -> M15Layout.NAME.withLeft(ModalLayout.NAME_LEFT)
            back -> M15Layout.NAME.withRight(TransformLayout.BACK_NAME_RIGHT)
            scene.transform != null -> M15Layout.NAME.withLeft(TransformLayout.FRONT_NAME_LEFT)
            else -> g.name
        }
        val nameRight = cost.bounds?.let { min(nameBox.right, it.left - TITLE_GAP) } ?: nameBox.right
        val name =
            styled(card, "name", TextBox(nameBox.withRight(nameRight), g.nameSize, barText, oneLine = true, shadow = scene.barShadow))
                .layout(text.line(card.name, RunStyle(g.titleFont)))
        scene.text(CardElement.NAME, name)
        scene.titleSlots(costBox.box, cost.bounds != null, nameBox.withRight(nameRight))

        // The first core sets and a double-faced card's back print no set symbol, unless the card names one.
        val noSymbol = (scene.original && !OriginalFrames.hasSetSymbol(card)) || (scene.back && card.misc.setSymbol == null)
        typeLine(scene, if (noSymbol) null else setSymbolPart(scene, images), barText)
    }

    // The set symbol, and its slot, which is there without a symbol to print; where the symbol is drawn.
    private fun setSymbolPart(scene: SceneParts, images: ImageSource): Rect? {
        val box = marks.setSymbolBox(scene)
        scene.slot("set", CardElement.SET, box)
        val (bounds, draw) = marks.setSymbol(scene.card, images, box) ?: return null
        scene.add(CardElement.SET, bounds, draw = draw)
        return bounds
    }

    // The type line, which stops short of the set symbol at [symbol] and starts after a colour indicator.
    private fun typeLine(scene: SceneParts, symbol: Rect?, color: Int) {
        val card = scene.card
        val g = scene.geometry
        val typeBox = when (CardLayouts.of(card)) {
            CardLayouts.PLANESWALKER -> PlaneswalkerLayout.of(card).type
            CardLayouts.SAGA, in CardLayouts.CASE_FRAME -> SagaLayout.TYPE
            CardLayouts.SAGA_CREATURE -> SagaLayout.Creature.TYPE
            else -> g.type
        }
        val typeRight = symbol?.let { min(typeBox.right, it.left - TITLE_GAP) } ?: typeBox.right
        // A colour indicator sits at the type line's start, which moves past it.
        val typeLeft = if (colorIndicator(scene, typeBox.y - M15Layout.TYPE.y)) {
            typeBox.x + ColorIndicator.TYPE_LEFT - M15Layout.TYPE.x
        } else {
            typeBox.x
        }
        val box = TextBox(typeBox.withLeft(typeLeft).withRight(typeRight), g.typeSize, color, oneLine = true, shadow = scene.barShadow)
        scene.text(CardElement.TYPE, styled(card, "type", box).layout(text.line(card.type, RunStyle(g.typeFont))))
        scene.slot("type", CardElement.TYPE, box.box)
    }

    /**
     * A room's doors, type line, reminder and set symbol ([RoomText]), set on the card turned on its side and drawn back
     * onto it.
     */
    private fun room(scene: SceneParts, images: ImageSource) {
        val card = scene.card
        val symbol = marks.setSymbol(card, images, marks.setSymbolBox(scene))
        symbol?.let { (bounds, draw) -> scene.add(CardElement.SET, RoomLayout.toCard(bounds), draw = turned(draw)) }
        rooms.parts(card, symbol?.first) { part, box -> styled(card, part, box) }.forEach { sideways(scene, it) }
    }

    /**
     * A split card's halves, turned as they're printed ([SplitLayout.of]): each one's title bar, type line with its set
     * symbol, and rules.
     */
    private fun split(scene: SceneParts, images: ImageSource) {
        val card = scene.card
        val halves = SplitLayout.of(card)
        val symbols = listOf(halves.own, halves.second).mapIndexed { i, half ->
            val symbol = half.setSymbol?.let { marks.setSymbol(card, images, it) }
            symbol?.let { (bounds, draw) ->
                val key = if (i == 0) CardElement.SET.id else "${CardElement.SET.id}:right"
                scene.add(CardElement.SET, half.turn.toCard(bounds), key, "${half.what} set symbol", draw = turned(draw, half.turn))
            }
            symbol?.first
        }
        rooms.split(card, symbols[0] to symbols[1]) { part, box -> styled(card, part, box) }.forEach { sideways(scene, it) }
    }

    /**
     * A battle's front's text and set symbol ([BattleText]), set on the card turned on its side and drawn back onto it,
     * with the back face's power and toughness (or the card's own, for a battle without a back).
     */
    private fun battle(scene: SceneParts, images: ImageSource) {
        val card = scene.card
        val symbol = marks.setSymbol(card, images, BattleLayout.SET_SYMBOL)
        symbol?.let { (bounds, draw) -> scene.add(CardElement.SET, Turn.UP.toCard(bounds), draw = turned(draw)) }
        val backPt = scene.faces?.takeUnless { it.back }?.backPt ?: card.pt
        battles.parts(card, symbol?.first, backPt) { part, box -> styled(card, part, box) }.forEach { sideways(scene, it) }
    }

    // [part], laid out on the card turned as it's printed, onto the card.
    private fun sideways(scene: SceneParts, part: RoomText.Part) {
        scene.text(
            part.element,
            part.bounds?.let(part.turn::toCard),
            part.blackInk,
            part.key,
            part.label,
            part.symbols?.let { turned(it, part.turn) },
            turned(part.draw, part.turn),
        )
        part.slot?.let { scene.slot(part.key, part.element, part.turn.toCard(it), part.label) }
    }

    // [draw], turned to draw on the card turned [turn] (a room's, on its side, unless it says otherwise).
    private fun turned(draw: (Canvas) -> Unit, turn: Turn = Turn.UP): (Canvas) -> Unit = { c ->
        val n = c.save()
        turn.apply(c)
        draw(c)
        c.restoreToCount(n)
    }

    /** The colour indicator, moved down [dy] from the modern frame's type line; false when the card has none. */
    private fun colorIndicator(scene: SceneParts, dy: Float): Boolean {
        val layers = ColorIndicator.layers(scene.card.misc.colorIndicator.orEmpty())
        val frames = framesOf(scene)
        val image = frames.compose(layers) ?: return false
        scene.missing += frames.missing(layers)
        val bounds = ColorIndicator.RING.rect.offset(0f, dy)
        scene.add(CardElement.COLOR_INDICATOR, bounds) { c ->
            c.drawImageRect(image, FULL, FULL.offset(0f, dy), FrameCompositor.SAMPLING, null, true)
        }
        return true
    }

    // The rules and the flavour text share one box and one size, but are separate parts, each with its own print layers.
    // The older frames have no holo stamp, and no bar over the flavour text.
    private fun rules(
        scene: SceneParts,
        area: Box = scene.geometry.rules,
        size: Float = scene.geometry.rulesSize + scene.card.misc.rulesSizeOffset.toFloat(),
        clearStamp: Boolean = true,
        middle: Float? = null,
    ) {
        val (laid, flavorStyle) = ownRules(scene, area, size, clearStamp, middle)
        scene.text(CardElement.RULES, laid, group = 0)
        scene.text(CardElement.FLAVOR, laid, group = CardText.FLAVOR, style = flavorStyle)
        scene.textSlots(area, laid)
    }

    // The card's own rules and flavour laid out in [area] from [size] down, centred on [middle] (see TextBox.middle) when
    // given, and the style its flavour is drawn in.
    private fun ownRules(scene: SceneParts, area: Box, size: Float, clearStamp: Boolean, middle: Float?): Pair<TextBox.Laid, TextBox> {
        val card = scene.card
        val m = card.misc
        // The text keeps clear of the holo stamp, when the card has one.
        val stamp = if (clearStamp && scene.older == null && M15Frames.hasStamp(card, scene.back)) M15Layout.STAMP else null
        // The modern frame's box is centred where printed cards centre it, its words clear of the power/toughness box,
        // and a line beside the back face's power and toughness (on a transforming card's front) ends short of them.
        val centre = middle ?: M15Layout.RULES_MIDDLE.takeIf { area == M15Layout.RULES }
        val under = listOfNotNull(M15Layout.PT_BOX.rect.takeIf { scene.older == null && hasPtBox(card) })
        val asides = listOfNotNull(backPtOf(scene)?.ink)
        val ink = if (scene.inverted) Color.WHITE else Color.BLACK
        val box = styled(card, "rules", TextBox(area, size, ink, stamp = stamp, middle = centre, asides = asides, under = under))
        val caseBars = CardLayouts.of(card) == CardLayouts.CASE
        val bar = m.flavorBar && scene.geometry.flavorBar
        val pieces = textOf(scene).rules(card.rules, card.flavor, m.italicReminders, m.hideReminders, bar, caseBars)
        return box.layout(pieces) to styled(card, "flavor", TextBox(area, size, ink))
    }

    // A case's rules down the right half, spread over it as printed cases spread them (see CaseText).
    private fun caseRules(scene: SceneParts) {
        val card = scene.card
        val m = card.misc
        val ink = if (scene.inverted) Color.WHITE else Color.BLACK
        val size = CaseLayout.RULES_SIZE + m.rulesSizeOffset.toFloat()
        val bar = m.flavorBar && scene.geometry.flavorBar
        val laid = CaseText.layout(size, ink, { styled(card, "rules", it) }) { spread ->
            textOf(scene).rules(card.rules, card.flavor, m.italicReminders, m.hideReminders, bar, caseBars = true, caseSpread = spread)
        }
        scene.text(CardElement.RULES, laid, group = 0)
        scene.text(CardElement.FLAVOR, laid, group = CardText.FLAVOR, style = styled(card, "flavor", TextBox(CaseLayout.RULES, size, ink)))
        scene.textSlots(CaseLayout.RULES, laid)
    }

    /**
     * A basic land's big mana symbol in its rules box, when it shows one ([BasicLands.symbolOf]) on the modern frame. It
     * prints as the rules text. True when it's drawn.
     */
    private fun landSymbol(scene: SceneParts): Boolean {
        val letter = BasicLands.symbolOf(scene.card)?.takeIf { scene.older == null && scene.transform == null } ?: return false
        val (bounds, draw) = marks.landSymbol(letter, M15Layout.LAND_SYMBOL)
            ?: return false.also { scene.missing += Marks.landSymbolOf(letter) }
        scene.add(CardElement.RULES, bounds, label = "Mana symbol", draw = draw)
        return true
    }

    /**
     * A modal card's tab at the foot of the face, telling what's on the other face: its power/toughness and card type at
     * the left, which stops short of its mana cost (or a land's mana ability) at the right.
     */
    private fun flipside(scene: SceneParts, faces: Faces) {
        val card = scene.card
        val own = card.misc.flipside
        val box = ModalLayout.FLIPSIDE
        val color = ModalLayout.flipsideColor(faces.back)
        val right =
            styled(card, "flipside", TextBox(box, ModalLayout.FLIPSIDE_TEXT_SIZE, color, TextBox.Align.RIGHT, oneLine = true))
                .layout(text.rules(own.text ?: Flipside.textOf(faces.other), "", italicReminders = false))
        val typeRight = right.bounds?.let { min(box.right, it.left - ModalLayout.FLIPSIDE_GAP) } ?: box.right
        val left =
            styled(card, "flipside", TextBox(box.withRight(typeRight), ModalLayout.FLIPSIDE_TYPE_SIZE, color, oneLine = true))
                .layout(text.line(own.type ?: Flipside.typeOf(faces.other), RunStyle(Fonts.BELEREN)))
        scene.text(CardElement.FLIPSIDE, left, "flipside:type", "Other face's type")
        scene.text(CardElement.FLIPSIDE, right, "flipside:text", "Other face's cost")
    }

    /**
     * The back face's power and toughness as a transforming card's front prints them, in grey at the foot of its rules
     * box; null on any other face.
     */
    private fun backPtOf(scene: SceneParts): TextBox.Laid? {
        val faces = scene.transform?.takeIf { !it.modal && !it.back && it.backPt.isNotBlank() } ?: return null
        val box = TextBox(
            TransformLayout.BACK_PT,
            TransformLayout.BACK_PT_SIZE,
            TransformLayout.BACK_PT_COLOR,
            TextBox.Align.RIGHT,
            oneLine = true,
        )
        return styled(scene.card, "pt", box).layout(text.line(faces.backPt, RunStyle(Fonts.BELEREN_SMALL_CAPS)))
    }

    private fun pt(scene: SceneParts) {
        val card = scene.card
        // A vehicle's brown box, and a double-faced card's back's dark one, print their numbers in white. The 2003 frame's
        // boxes are all light, and the 1997 frame has none: its numbers are white on the frame.
        val vehicle = FrameColors.lettersOf(card).pt == "V" && scene.older == null
        val g = scene.geometry
        val color = if (vehicle || scene.transform?.back == true) Color.WHITE else scene.barText
        val pt =
            styled(card, "pt", TextBox(g.pt, g.ptSize, color, TextBox.Align.CENTER, oneLine = true, shadow = scene.barShadow))
                .layout(text.line(card.pt, RunStyle(g.ptFont)))
        scene.text(CardElement.PT, pt)
    }

    // The small print along the bottom: an older frame's ([OlderInfo]), or the modern frame's collector line.
    private fun info(scene: SceneParts, year: Int, hasPt: Boolean) {
        val card = scene.card
        if (scene.older != null) {
            olderInfo.lines(card, year, hasPt, OlderInfo.Ink(scene.barText, scene.barShadow != null)) { styled(card, "info", it) }
                .forEach { scene.text(CardElement.INFO, it.laid, it.key, it.label) }
            return
        }
        val drop = if (CardLayouts.of(card) == CardLayouts.BATTLE) BattleLayout.INFO_DROP else 0f
        val line = CollectorLine(card, year, hasPt, StyledText.styleOf(card, "info"), drop)
        scene.text(CardElement.INFO, line.bounds, line.blackInk) { line.draw(it) }
    }

    /** [box] with the card's text style for [part] (and for every part) laid over it. */
    private fun styled(card: MtgCard, part: String, box: TextBox): TextBox = StyledText.of(card, part, box)

    companion object {
        const val SET_SYMBOLS = "img/setSymbols/official/"

        /** The adventure's parts are keyed `adventure:name`, `adventure:rules`… */
        const val ADVENTURE = "adventure:"
        const val WATERMARKS = "img/watermarks/"

        /** The gap kept between the name and the mana cost, and the type line and the set symbol. */
        const val TITLE_GAP = 24f

        /** The card's corners: a 3 mm radius on a 63 mm card. */
        const val CORNER_RADIUS = CardSize.WIDTH * 3f / 63f

        private val SET_CODE = Regex("^[A-Za-z0-9-]{2,12}$")

        fun isSetCode(text: String) = SET_CODE.matches(text)

        /** The watermark colours, by the colour letter of the text box under it. */
        fun watermarkColor(letter: String): Int = when (letter.firstOrNull()) {
            'W' -> 0xFFB79D58.toInt()
            'U' -> 0xFF8CACC5.toInt()
            'B' -> 0xFF5E5E5E.toInt()
            'R' -> 0xFFC66D39.toInt()
            'G' -> 0xFF598C52.toInt()
            'M' -> 0xFFCAB34D.toInt()
            'L' -> 0xFF5E5448.toInt()
            else -> 0xFF647D86.toInt()
        }

        /** `#RRGGBB` or `#RRGGBBAA` as a colour, or null when it isn't one. */
        fun parseColor(text: String): Int? {
            val hex = text.trim().removePrefix("#")
            val v = hex.toLongOrNull(HEX) ?: return null
            return when (hex.length) {
                RGB_DIGITS -> (OPAQUE_ALPHA or v).toInt()
                RGBA_DIGITS -> (((v and BYTE_MASK) shl ALPHA_SHIFT) or (v shr BYTE_BITS)).toInt()
                else -> null
            }
        }

        private const val HEX = 16
        private const val RGB_DIGITS = 6
        private const val RGBA_DIGITS = 8
        private const val BYTE_BITS = 8
        private const val ALPHA_SHIFT = 24
        private const val OPAQUE_ALPHA = 0xFF000000
        private const val BYTE_MASK = 0xFFL

        internal val FULL = Rect.makeWH(CardSize.WIDTH, CardSize.HEIGHT)

        // The layouts whose picture fits its art window and runs down from the window's top.
        private val WINDOWED = setOf(CardLayouts.PLANESWALKER, CardLayouts.STATION)

        // The layouts whose frame shows the picture round its boxes, past the art window an art crop covers.
        private val EXTENDED = setOf(CardLayouts.STATION, CardLayouts.BATTLE)
        private val CORNERS = RRect.makeXYWH(0f, 0f, CardSize.WIDTH, CardSize.HEIGHT, CORNER_RADIUS)
    }
}

/**
 * A turn of [deg] degrees (clockwise), as `Matrix33.makeRotate` makes it. skiko 0.150.2's makeRotate converts degrees to
 * radians the wrong way round (by 180/π, not π/180), so it turns by the wrong angle.
 */
internal fun turnOf(deg: Float): Matrix33 {
    val rad = toRadians(deg.toDouble())
    // makeRotate's own snapping: a sine or cosine this close to 0 is 0, so a quarter turn is exact.
    val s = sin(rad).takeIf { abs(it) > ROTATION_SNAP } ?: 0.0
    val c = cos(rad).takeIf { abs(it) > ROTATION_SNAP } ?: 0.0
    return Matrix33(c.toFloat(), (-s).toFloat(), 0f, s.toFloat(), c.toFloat(), 0f, 0f, 0f, 1f)
}

private const val ROTATION_SNAP = 1.0 / 4096

/**
 * Where a picture on the card goes: covering the art box at scale 1, its centre moved from the box's by the layer's
 * [ArtLayer.x] and [ArtLayer.y] (fractions of the card), turned about its centre and optionally mirrored. The layout can
 * [turn] every picture first (in degrees, clockwise), as a room's are; a picture turned a quarter covers the box the other
 * way round. The picture is the part of the image [width] wide from [srcLeft], all of it unless it says otherwise.
 */
class ArtPlacer(
    private val art: ArtLayer,
    private val width: Float,
    private val height: Float,
    private val box: Box = M15Layout.ART,
    private val turn: Float = 0f,
    private val srcLeft: Float = 0f,
    private val fromTop: Boolean = false,
) {
    private val quarter = turn % HALF_TURN != 0f
    private val fit = if (quarter) max(box.w / height, box.h / width) else max(box.w / width, box.h / height)
    private val cover = fit * art.scale.toFloat()
    private val cx = box.centerX + art.x.toFloat() * CardSize.WIDTH

    // Centred on the box, or [fromTop], with its top at the box's (a picture taller than the box runs on down past it).
    private val cy = (if (fromTop) box.y + height * fit / 2 else box.centerY) + art.y.toFloat() * CardSize.HEIGHT

    private val matrix: Matrix33
        get() =
            Matrix33.makeTranslate(cx, cy)
                .makeConcat(turnOf(art.rotation.toFloat() + turn))
                .makeConcat(Matrix33.makeScale(cover * if (art.mirrored) -1f else 1f, cover))

    /** The box the picture covers, turned and all. */
    val bounds: Rect
        get() {
            val corners = floatArrayOf(-width / 2, -height / 2, width / 2, -height / 2, width / 2, height / 2, -width / 2, height / 2)
            val m = matrix.mat
            val xs = (0 until 4).map { i -> m[0] * corners[2 * i] + m[1] * corners[2 * i + 1] + m[2] }
            val ys = (0 until 4).map { i -> m[3] * corners[2 * i] + m[4] * corners[2 * i + 1] + m[5] }
            return Rect(xs.min(), ys.min(), xs.max(), ys.max())
        }

    /** Where the picture's foot carries on down to [bottom] ([drawCarried]), or null when it already reaches that far. */
    fun carryTo(bottom: Float): Rect? = bounds.let { b -> if (b.bottom >= bottom) null else Rect(b.left, b.bottom, b.right, bottom) }

    /** [around], when the picture doesn't already cover it, for [drawExtended]. */
    fun extendTo(around: Rect): Rect? = around.takeUnless {
        bounds.let { b ->
            b.left <= it.left && b.top <= it.top && b.right >= it.right &&
                b.bottom >= it.bottom
        }
    }

    /**
     * The picture's foot (its bottom [CARRY_FOOT]) stretched down over [below] ([carryTo]'s) and softened, as the art
     * behind the abilities: printed cards show the illustration's lower part there, which a picture of the art window
     * alone hasn't got, and its foot has that part's colours.
     */
    fun drawCarried(c: Canvas, image: org.jetbrains.skia.Image, below: Rect) {
        val edge = below.top
        val foot = bounds.height * CARRY_FOOT
        val n = c.save()
        c.clipRect(below)
        c.saveLayer(below, Paint().apply { imageFilter = ImageFilter.makeBlur(CARRY_BLUR, CARRY_BLUR, FilterTileMode.CLAMP) })
        c.translate(0f, edge)
        c.scale(1f, below.height / foot)
        c.translate(0f, foot - edge)
        draw(c, image)
        c.restoreToCount(n)
    }

    /**
     * The picture carried on past its edges over [around], mirrored at each and softened: the art under a station's
     * frame and text box, where the art crop stops.
     */
    fun drawExtended(c: Canvas, image: org.jetbrains.skia.Image, around: Rect) {
        val n = c.save()
        c.clipRect(around)
        c.saveLayer(around, Paint().apply { imageFilter = ImageFilter.makeBlur(MIRROR_BLUR, MIRROR_BLUR, FilterTileMode.CLAMP) })
        c.concat(matrix)
        val paint =
            Paint().apply {
                alpha = (art.opacity.coerceIn(0.0, 1.0) * 255).toInt()
                colorFilter = Filters.of(art)
                shader = image.makeShader(
                    FilterTileMode.MIRROR,
                    FilterTileMode.MIRROR,
                    FrameCompositor.SAMPLING,
                    Matrix33.makeTranslate(-width / 2 - srcLeft, -height / 2),
                )
            }
        c.drawRect(Rect(-width * REACH, -height * REACH, width * REACH, height * REACH), paint)
        c.restoreToCount(n)
    }

    fun draw(c: Canvas, image: org.jetbrains.skia.Image) {
        val n = c.save()
        c.concat(matrix)
        val paint =
            Paint().apply {
                alpha = (art.opacity.coerceIn(0.0, 1.0) * 255).toInt()
                colorFilter = Filters.of(art)
                if (art.blur >
                    0
                ) {
                    imageFilter = ImageFilter.makeBlur((art.blur / cover).toFloat(), (art.blur / cover).toFloat(), FilterTileMode.DECAL)
                }
            }
        c.drawImageRect(
            image,
            Rect.makeXYWH(srcLeft, 0f, width, height),
            Rect.makeXYWH(-width / 2, -height / 2, width, height),
            FrameCompositor.SAMPLING,
            paint,
            true,
        )
        c.restoreToCount(n)
    }

    private companion object {
        const val HALF_TURN = 180f

        // The share of the picture's height that's carried on down behind a planeswalker's abilities, and how far it's
        // softened there, in card pixels.
        const val CARRY_FOOT = 0.15f
        const val CARRY_BLUR = 48f

        // How far the mirrored art past a window's edges is softened, in card pixels, and how many of the picture's sizes
        // it reaches out on each side (the card at the smallest picture that covers a window).
        const val MIRROR_BLUR = 14f
        const val REACH = 3f
    }
}
