package com.isycat.cardstudio.mtg.editor

import com.isycat.cardstudio.kit.pictures.PictureFile
import com.isycat.cardstudio.kit.pictures.sitePicture
import com.isycat.cardstudio.mtg.render.AssetPack
import com.isycat.cardstudio.mtg.render.WebPack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** The frame pack from where the web app's packs are ([WebPack]), for the browser. */
internal object SitePack : AssetPack.Remote {
    private const val PACK = "mtg"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun fetch(path: String, arrived: (PictureFile?) -> Unit) {
        scope.launch { arrived(sitePicture(PACK, WebPack.asked(path))) }
    }
}
