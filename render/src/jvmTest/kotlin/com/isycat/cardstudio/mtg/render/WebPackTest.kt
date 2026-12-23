package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.kit.io.BasicsStore
import com.isycat.cardstudio.kit.io.BundledFiles
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WebPackTest {
    // What the plugin bundles, by its names in the pack: the pack has them too, the masks every frame needs among them.
    private val bundled: Set<String> =
        BasicsStore.shared.files(checkNotNull(BundledFiles.basics("mtg/"))).keys
            .filter { it.startsWith(ASSETS) }.map { it.removePrefix(ASSETS) }.toSet()

    // Pictures only the pack has.
    private val packOnly = setOf("img/frames/m15/new/w.png", "img/frames/m15/aftermath/w.png", "img/setSymbols/official/dsk-r.svg")

    // Every name the site could publish, as its staging finds them in the pack.
    private val published = bundled + packOnly

    @Test
    fun `the site is asked for just what's staged`() {
        val asked = mutableSetOf<String>()
        // The pack as the web app's designPictures makes it, its remote asking for what SitePack fetches.
        val pack =
            AssetPack(WebPack.roots, remote = { path, arrived ->
                asked += WebPack.asked(path)
                arrived(null)
            })
        published.forEach { name ->
            pack.read(name)
            pack.read("/$name")
        }
        val staged = published.filter { WebPack.requestable(it, published) }.toSet()
        assertEquals(staged, asked)
        assertEquals(packOnly, staged, "nothing the plugin bundles")
    }

    @Test
    fun `a mask the plugin bundles is never fetched from the site`() {
        val mask = "img/frames/maskRightHalf.png"
        assertTrue(mask in bundled && AssetPack.BUNDLED.has(mask))
        assertFalse(WebPack.requestable(mask, published))
        assertTrue(WebPack.requestable("img/frames/m15/new/w.png", published))
        assertFalse(WebPack.requestable("img/frames/m15/new/w.png", bundled), "the site can't be asked for what it doesn't publish")
    }

    private companion object {
        const val ASSETS = "mtg/assets/"
    }
}
