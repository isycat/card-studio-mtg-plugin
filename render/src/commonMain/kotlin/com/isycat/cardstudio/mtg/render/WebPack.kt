package com.isycat.cardstudio.mtg.render

/**
 * The frame pack as the web app has it: the renderer reads its [roots] first, what the plugin bundles, and asks the
 * site for the rest by the name [asked] says. What the site publishes is what's [requestable], so it carries nothing the
 * renderer never asks it for.
 */
object WebPack {
    /** Where the renderer looks before the site: what the plugin bundles. */
    val roots: List<AssetPack.Root> = listOf(AssetPack.BUNDLED)

    /** The name the site is asked for when the renderer reads [path] from it. */
    fun asked(path: String): String = path.removePrefix("/")

    /**
     * Whether the renderer can ask the site for [name], one of the names it publishes, [published]: when none of the
     * [roots] has it, as the pack reads them first ([AssetPack.read]). The renderer asks for no other name in a file's
     * place, so what else the site publishes doesn't change which it asks for.
     */
    fun requestable(name: String, published: Set<String>): Boolean = name in published && roots.none { it.has(asked(name)) }
}
