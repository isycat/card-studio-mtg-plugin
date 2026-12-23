package com.isycat.cardstudio.mtg.editor

import com.isycat.cardstudio.generator.GeneratorHost
import com.isycat.cardstudio.mtg.render.AssetPack
import java.io.File

actual fun designPictures(host: GeneratorHost): AssetPack {
    val dir = host.configDir
    return AssetPack.of(dir?.let { File(it, "assets-hq") }, dir?.let { File(it, "assets") }, System.getenv("MTG_ASSETS")?.let(::File))
}
