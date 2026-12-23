package com.isycat.cardstudio.mtg.editor

import com.isycat.cardstudio.kit.editor.PictureStore
import com.isycat.cardstudio.mtg.model.ArtLayer
import com.isycat.cardstudio.mtg.model.CardCodec
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.render.AssetPack
import com.isycat.cardstudio.mtg.render.ImageSource
import org.jetbrains.skia.Image as SkiaImage

/**
 * Every picture a card draws, as the renderer asks for them ([ImageSource]): the design's own from the asset [pack], and
 * the card's own by their [ArtLayer.source] (see [PictureStore]).
 */
class ArtStore(val pack: AssetPack) :
    // Scryfall asks every client to say who it is.
    PictureStore<MtgCard>(CardCodec, userAgent = "cardSTUDIO-mtg-plugin"),
    ImageSource {
    init {
        // A design picture the web app's site sends later is drawn when it arrives.
        pack.onArrival = ::changed
    }

    override fun image(src: String): SkiaImage? = picture(src)

    override fun stored(src: String): SkiaImage? = pack.cardImage(src, cardDir)

    override fun forgetStored(source: String) = pack.forget(source, cardDir)

    /**
     * [card] with every source in [renames] replaced: its artwork's, and a set symbol or watermark picture's, on both
     * faces.
     */
    override fun rename(card: MtgCard, renames: Map<String, String>): MtgCard {
        fun ArtLayer.renamed() = renames[source]?.let { copy(source = it) } ?: this
        val misc = card.misc
        return card.copy(
            art = card.art.map { it.renamed() },
            misc = misc.copy(
                setSymbol = misc.setSymbol?.let { renames[it] ?: it },
                watermark = misc.watermark?.let { renames[it] ?: it },
            ),
            back = card.back?.let { rename(it, renames) },
        )
    }

    override fun without(card: MtgCard, sources: Set<String>): MtgCard {
        val misc = card.misc
        return card.copy(
            art = card.art.filterNot { it.source in sources },
            misc = misc.copy(setSymbol = misc.setSymbol?.takeIf { it !in sources }, watermark = misc.watermark?.takeIf { it !in sources }),
            back = card.back?.let { without(it, sources) },
        )
    }

    // A set symbol or watermark named by a set's code (or none) isn't a picture of the user's: it goes with a link.
    override fun linkable(source: String): Boolean =
        super.linkable(source) || (!paths.isEmbedded(source) && source.none { it == '.' || it == '/' || it == '\\' })

    /** Every picture [card] names: its artwork, and its set symbol and watermark when they're pictures, on both faces. */
    override fun sources(card: MtgCard): List<String> =
        card.art.map { it.source } + listOfNotNull(card.misc.setSymbol, card.misc.watermark) + card.back?.let(::sources).orEmpty()
}
