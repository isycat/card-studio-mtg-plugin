package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.mtg.model.CardCodec
import org.jetbrains.skia.Image
import toolkit.files.FilePath
import java.io.File

/** A card's own pictures from its [folder], and those of the asset [pack]. */
class FolderPictures(private val pack: AssetPack, private val folder: File) : ImageSource {
    private val pictures = HashMap<String, Image?>()

    override fun image(src: String): Image? = pack.cardImage(src) ?: pictures.getOrPut(src) {
        val file = CardCodec.fileFor(src, FilePath.of(folder.absolutePath))?.let { File(it.text) }?.takeIf { it.isFile }
        file?.let { AssetPack.pictureOf(it.name, it.readBytes()) }
    }
}
