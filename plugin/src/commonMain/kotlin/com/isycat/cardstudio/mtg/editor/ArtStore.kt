package com.isycat.cardstudio.mtg.editor

import com.isycat.cardstudio.kit.editor.PictureStore
import com.isycat.cardstudio.kit.pictures.SiteLoading
import com.isycat.cardstudio.mtg.model.ArtLayer
import com.isycat.cardstudio.mtg.model.CardCodec
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.render.AssetPack
import com.isycat.cardstudio.mtg.render.ImageSource
import kotlinx.coroutines.CoroutineScope
import toolkit.files.FileStore
import org.jetbrains.skia.Image as SkiaImage

/**
 * The pictures of a card's own, by their [ArtLayer.source] (see [PictureStore]), as the renderer asks for them
 * ([ImageSource]). The design's own come from the asset [pack], which the renderer reads itself.
 */
class ArtStore(val pack: AssetPack, files: FileStore, scope: CoroutineScope) :
    PictureStore<MtgCard>(CardCodec, files, scope),
    ImageSource {
    override fun image(src: String): SkiaImage? = picture(src)

    // Vector pictures are drawn too.
    override fun raster(name: String, bytes: ByteArray): SkiaImage? = AssetPack.pictureOf(name, bytes)

    /**
     * What [draw] makes of [card] with every picture it has: its own are read first, and it's drawn again until no design
     * picture is still on its way.
     */
    suspend fun <T> withAll(card: MtgCard, draw: suspend () -> T): T {
        load(card)
        var drawn = draw()
        while (SiteLoading.needed(pack::awaitFetches)) drawn = draw()
        return drawn
    }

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

    /** Every picture [card] names: its artwork, and its set symbol and watermark when they're pictures, on both faces. */
    override fun sources(card: MtgCard): List<String> = card.art.map { it.source } +
        listOfNotNull(card.misc.setSymbol, card.misc.watermark).filter(CardCodec::isPicture) + card.back?.let(::sources).orEmpty()
}
