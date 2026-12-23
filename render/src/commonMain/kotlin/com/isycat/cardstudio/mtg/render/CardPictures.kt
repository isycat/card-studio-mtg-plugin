package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.kit.pictures.pictureName
import com.isycat.cardstudio.mtg.model.ArtLayer
import com.isycat.cardstudio.mtg.model.ArtPlacement
import com.isycat.cardstudio.mtg.model.CardElement
import com.isycat.cardstudio.mtg.model.CardLayouts
import com.isycat.cardstudio.mtg.render.frame.BattleLayout
import com.isycat.cardstudio.mtg.render.frame.CaseLayout
import com.isycat.cardstudio.mtg.render.frame.PlaneswalkerLayout
import com.isycat.cardstudio.mtg.render.frame.RoomLayout
import com.isycat.cardstudio.mtg.render.frame.SagaLayout
import com.isycat.cardstudio.mtg.render.frame.SeeThroughFrames
import com.isycat.cardstudio.mtg.render.frame.SplitLayout
import com.isycat.cardstudio.mtg.render.frame.StationLayout
import com.isycat.cardstudio.mtg.render.frame.TextBox
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect

/** Lays the card's own pictures out: where each goes on its layout, what it's clipped to and how far it's carried on. */
internal object CardPictures {
    // The layouts whose picture fits its art window and runs down from the window's top.
    private val WINDOWED = setOf(CardLayouts.PLANESWALKER, CardLayouts.STATION)

    // The layouts whose frame shows the picture round its boxes, past the art window an art crop covers.
    private val EXTENDED = setOf(CardLayouts.STATION, CardLayouts.BATTLE)

    /** The pictures placed at [placement], in the card's order. */
    fun add(scene: SceneParts, images: ImageSource, placement: ArtPlacement) = scene.card.art.forEachIndexed { i, a ->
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
        if (CardLayouts.of(scene.card) == CardLayouts.SPLIT) SplitLayout.of(scene.card).let { it.clip(it.of(a)) } else CardRenderer.FULL

    // A station's or a battle's picture under the frame that covers its window alone (an art crop) is carried on,
    // mirrored, over the whole card, where the frame shows it round its boxes, and so is one under a see-through frame
    // ([SeeThroughFrames]), which shows it.
    private fun extension(scene: SceneParts, placement: ArtPlacement, placed: ArtPlacer): Rect? {
        val under = CardLayouts.of(scene.card) in EXTENDED || SeeThroughFrames.applies(scene.card)
        val behind = under && placement == ArtPlacement.BEHIND_FRAME
        return if (behind) placed.extendTo(CardRenderer.FULL) else null
    }

    // Where [a]'s picture [image] goes. A room's, battle's or split card's picture reads with the card turned as its text
    // does (on its side, or an aftermath card's top half upright); a split card's picture of both halves shows its half's, the left
    // or right of it ([SplitLayout.Halves.cut]); a planeswalker's or station's runs down from the top of its art window.
    private fun placerOf(scene: SceneParts, a: ArtLayer, image: Image): ArtPlacer {
        val layout = CardLayouts.of(scene.card)
        val halves = SplitLayout.of(scene.card).takeIf { layout == CardLayouts.SPLIT }
        val turn =
            halves?.of(a)?.turn?.degrees ?: if (layout == CardLayouts.ROOM || layout == CardLayouts.BATTLE) -RoomLayout.QUARTER else 0f
        val (srcLeft, width) = halves?.takeIf { a.bothHalves }?.cut(a, image.width.toFloat()) ?: (0f to image.width.toFloat())
        return ArtPlacer(a, width, image.height.toFloat(), artBox(scene, a), turn, srcLeft, fromTop = layout in WINDOWED)
    }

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
}
