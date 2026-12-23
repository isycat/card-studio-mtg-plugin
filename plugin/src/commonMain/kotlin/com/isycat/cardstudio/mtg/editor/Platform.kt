package com.isycat.cardstudio.mtg.editor

import com.isycat.cardstudio.generator.GeneratorHost
import com.isycat.cardstudio.mtg.render.AssetPack

/**
 * The design pictures for an editor in [host]: on the desktop, better ones first (`assets-hq`), then the frame pack
 * (`assets`), both in the plugin's folder, then a folder `MTG_ASSETS` names, for working on the plugin; in the browser,
 * the web app's site's, fetched as they're needed.
 */
expect fun designPictures(host: GeneratorHost): AssetPack
