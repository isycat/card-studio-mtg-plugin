package com.isycat.cardstudio.mtg.editor

import com.isycat.cardstudio.generator.GeneratorHost
import com.isycat.cardstudio.kit.pictures.PictureFile
import com.isycat.cardstudio.kit.platform.SiteFiles
import com.isycat.cardstudio.mtg.render.AssetPack
import com.isycat.cardstudio.mtg.render.WebPack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Where the web app's site keeps the frame pack's files, under the paths the pack has them by. */
const val SITE_PACK = "assets/mtg/"

/**
 * The frame pack's files the web app's site has ([WebPack]): fetched the first time they're asked for, and asked again
 * while the site can't be reached (its server restarting), so a frame isn't missing for good.
 */
object SitePack : AssetPack.Remote {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun fetch(path: String, arrived: (PictureFile?) -> Unit) {
        scope.launch { arrived(SiteFiles.pictureWhenReachable(SITE_PACK + WebPack.asked(path))) }
    }
}

actual fun designPictures(host: GeneratorHost): AssetPack = AssetPack(WebPack.roots, SitePack)
