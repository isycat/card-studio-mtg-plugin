package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.kit.io.BundledFiles
import com.isycat.cardstudio.kit.io.LocalFile
import com.isycat.cardstudio.kit.io.canonicalPath
import com.isycat.cardstudio.kit.io.isAbsolutePath
import com.isycat.cardstudio.kit.io.isFile
import com.isycat.cardstudio.kit.io.localFile
import com.isycat.cardstudio.kit.io.readBytes
import com.isycat.cardstudio.kit.pictures.PictureCache
import com.isycat.cardstudio.kit.pictures.PictureFile
import com.isycat.cardstudio.kit.pictures.decodePicture
import com.isycat.cardstudio.kit.pictures.rasterOf
import com.isycat.cardstudio.kit.pictures.storedPixelsOf
import com.isycat.cardstudio.kit.platform.ConcurrentMap
import com.isycat.cardstudio.kit.platform.concurrentSet
import com.isycat.cardstudio.kit.platform.getOrPut
import com.isycat.cardstudio.kit.platform.locked
import com.isycat.cardstudio.kit.platform.set
import org.jetbrains.skia.Data
import org.jetbrains.skia.svg.SVGDOM
import org.jetbrains.skia.Image as SkiaImage

/**
 * Where card pictures come from: the frame pack's files, under its own paths (`img/frames/m15/new/w.png`,
 * `img/manaSymbols/w.svg`, `img/setSymbols/official/dsk-r.svg`). [roots] hold copies under those paths, first root
 * first, so a folder of better pictures put before the full pack replaces just those. The plugin bundles the mana
 * symbols and the few masks every frame needs; the frames themselves come from the pack folder.
 *
 * Every picture is decoded once, into its pixels ([rasterOf]), and kept while it's among those used last, up to
 * [cacheBytes] of pixels ([PictureCache]). An image made straight from the file is decoded again on a later draw
 * whenever Skia's own cache has let its pixels go, which a frame's 2010 × 2814 layers do on most draws. One that isn't
 * found is null, and the card is drawn without it. Where the roots don't have a file and there's a [remote] (the web
 * app's site), it's fetched in the background: null until it arrives, when [onArrival] is told, so the card can be drawn
 * again.
 */
class AssetPack(private val roots: List<Root>, private val remote: Remote? = null, cacheBytes: Long = CACHE_BYTES) {
    /** Somewhere the pack's files are: a folder, or the plugin's own resources. */
    fun interface Root {
        fun read(path: String): ByteArray?

        /** Whether the root has [path], as the pack [read]s it. */
        fun has(path: String): Boolean = found(path) != null
    }

    /** Somewhere the pack's files are fetched from, taking a while: the web app's site. */
    fun interface Remote {
        /** Fetches the file at [path] in the background, and hands it to [arrived] (null when there's none). */
        fun fetch(path: String, arrived: (PictureFile?) -> Unit)
    }

    private class Loaded<T>(val value: T?)

    private val images = PictureCache(cacheBytes)
    private val svgs = ConcurrentMap<String, Loaded<Svg>>()

    // The files the remote has fetched, and those it's fetching, by their paths.
    private val fetched = ConcurrentMap<String, Loaded<PictureFile>>()
    private val fetching = concurrentSet<String>()

    // The pictures being decoded in the background, by their keys.
    private val decoding = concurrentSet<String>()

    /** Told whenever a file the remote fetched arrives. */
    var onArrival: () -> Unit = {}

    /** The file at [path] in the pack, from the first root that has it, or else as the [remote] fetched it. */
    fun read(path: String): ByteArray? = file(path)?.bytes

    private fun file(path: String): PictureFile? =
        roots.firstNotNullOfOrNull { it.found(path) }?.let(::PictureFile) ?: remote?.let { fetch(path, it) }

    /** Whether some root has [path]. */
    fun has(path: String): Boolean = image(path) != null

    /** Whether [path] is being fetched or decoded, so it isn't missing, just not here yet. */
    fun isFetching(path: String): Boolean = path in fetching || path in decoding

    /**
     * The raster picture at [path] in the pack. A vector one (a frame's mask, an icon) is drawn at the card's scale, as
     * the pack draws its pictures for a card [PACK_CARD_HEIGHT] tall.
     */
    fun image(path: String): SkiaImage? = if (path.endsWith(".svg")) {
        picture(path, { read(path) }) { bytes ->
            Svg.of(bytes)?.let { it.toImage((it.height * CardSize.HEIGHT / PACK_CARD_HEIGHT).toInt().coerceAtLeast(1)) }
        }
    } else {
        raster(path, { file(path) }, stored = false)
    }

    /** The frame layer cut at [path] in the pack ([FrameCuts.pictureOf]). */
    fun cut(path: String): SkiaImage? = raster(path, { file(path) }, stored = true)

    /** The vector picture at [path] in the pack. */
    fun svg(path: String): Svg? = kept(svgs, path, { read(path) }, Svg::of)

    /**
     * A card's own picture: a file, relative to the card's folder when it isn't absolute, or a pack path
     * (`img/…`). Vector pictures (`.svg`) are drawn into a picture of their own size.
     */
    fun cardImage(src: String, cardDir: LocalFile? = null): SkiaImage? {
        val file = localFile(src, cardDir)
        val key = file?.let(::canonicalPath) ?: src
        val read = { file?.takeIf { it.isFile }?.readBytes()?.let(::PictureFile) ?: file(src) }
        return if (src.endsWith(".svg", ignoreCase = true)) {
            picture(key, { read()?.bytes }) { Svg.of(it)?.toImage(SVG_ART_HEIGHT) }
        } else {
            raster(key, read, stored = false)
        }
    }

    /** Forgets [src] (a card's own picture that changed on disk), so it's read again. */
    fun forget(src: String, cardDir: LocalFile? = null) {
        images.remove(localFile(src, cardDir)?.let(::canonicalPath) ?: src)
    }

    // The picture [make] makes of the file [read] reads, kept under [key] for next time; but nothing's kept for a file
    // the remote is still fetching, so it's made when it arrives.
    private inline fun picture(key: String, read: () -> ByteArray?, make: (ByteArray) -> SkiaImage?): SkiaImage? {
        images[key]?.let { return it.image }
        val bytes = read()
        if (bytes == null && key in fetching) return null
        return images.getOrPut(key) { bytes?.let(make) }
    }

    // The raster picture in the file [read] reads ([rasterOf], or [storedPixelsOf] when [stored]), kept under [key] for
    // next time; null while the remote is still fetching it. With a remote (the web app, whose one thread also runs the
    // UI) it's decoded in the background ([decodePicture]): null until it's ready, when [onArrival] is told.
    private inline fun raster(key: String, read: () -> PictureFile?, stored: Boolean): SkiaImage? {
        images[key]?.let { return it.image }
        val file = if (key in decoding) null else read()
        when {
            file == null && (key in decoding || key in fetching) -> Unit
            file == null || remote == null -> images.getOrPut(key) { file?.bytes?.let { if (stored) storedPixelsOf(it) else rasterOf(it) } }
            decoding.add(key) -> decodePicture(file, stored) { image ->
                images.put(key, image)
                decoding.remove(key)
                onArrival()
            }
        }
        return images[key]?.image
    }

    // What [make] makes of the file [read] reads, kept under [key] for next time; but nothing's kept for a file the
    // remote is still fetching, so it's made when it arrives.
    private inline fun <T> kept(
        cache: ConcurrentMap<String, Loaded<T>>,
        key: String,
        read: () -> ByteArray?,
        make: (ByteArray) -> T?,
    ): T? {
        cache[key]?.let { return it.value }
        val bytes = read()
        if (bytes == null && key in fetching) return null
        return cache.getOrPut(key) { Loaded(bytes?.let(make)) }.value
    }

    // [path] as the remote fetched it: null until it arrives, fetched the first time it's asked for.
    private fun fetch(path: String, remote: Remote): PictureFile? {
        fetched[path]?.let { return it.value }
        if (fetching.add(path)) {
            remote.fetch(path) { file ->
                fetched[path] = Loaded(file)
                fetching.remove(path)
                onArrival()
            }
        }
        return null
    }

    private fun localFile(src: String, cardDir: LocalFile?): LocalFile? {
        if (src.contains("://") || src.startsWith("img/")) return null
        return if (isAbsolutePath(src) || cardDir == null) localFile(src) else localFile(cardDir, src)
    }

    companion object {
        /** How many bytes of pixels a pack keeps by default ([PictureCache.DEFAULT_LIMIT]). */
        const val CACHE_BYTES = PictureCache.DEFAULT_LIMIT

        /** How tall a vector picture used as artwork is drawn: tall enough for a full-card print. */
        private const val SVG_ART_HEIGHT = 4000

        /** The card height the pack's vector frame pictures are drawn for. */
        const val PACK_CARD_HEIGHT = 2100f

        /** What the plugin bundles: the mana symbols and the masks every frame needs. */
        val BUNDLED: Root = Root { path -> BundledFiles.read("mtg/assets/$path") }

        /**
         * The pack: [folders] (better pictures, then the frame pack), then what the plugin bundles.
         */
        fun of(vararg folders: LocalFile?): AssetPack = AssetPack(folders.filterNotNull().map(::folder) + BUNDLED)

        /** A folder of pack files. */
        fun folder(dir: LocalFile): Root = Root { path ->
            val inside = canonicalPath(dir) ?: return@Root null
            localFile(dir, path)?.takeIf { it.isFile && canonicalPath(it)?.startsWith(inside) == true }?.readBytes()
        }
    }
}

// The file at [path] in the root, a leading `/` left off, or null when it has none or it can't be read.
private fun AssetPack.Root.found(path: String): ByteArray? = runCatching { read(path.removePrefix("/")) }.getOrNull()

/**
 * An SVG picture. Skia's SVG document isn't safe to draw from two threads at once, so drawing it is serialised; the
 * scenes record it into pictures, which are.
 */
class Svg private constructor(private val dom: SVGDOM, val width: Float, val height: Float) {
    /** Draws the picture stretched over [x], [y], [w] × [h]. */
    fun draw(canvas: org.jetbrains.skia.Canvas, x: Float, y: Float, w: Float, h: Float) = locked(dom) {
        if (width <= 0f || height <= 0f) return@locked
        val n = canvas.save()
        canvas.translate(x, y)
        canvas.scale(w / width, h / height)
        dom.setContainerSize(width, height)
        dom.render(canvas)
        canvas.restoreToCount(n)
    }

    /** The picture as a raster [height] pixels tall. */
    fun toImage(height: Int): SkiaImage? {
        if (width <= 0f || this.height <= 0f) return null
        val w = (width / this.height * height).toInt().coerceAtLeast(1)
        val surface = org.jetbrains.skia.Surface.makeRasterN32Premul(w, height)
        draw(surface.canvas, 0f, 0f, w.toFloat(), height.toFloat())
        return surface.makeImageSnapshot()
    }

    companion object {
        fun of(bytes: ByteArray): Svg? = runCatching {
            val text = bytes.decodeToString()
            val styled = SvgStyles.inline(text)
            val dom = SVGDOM(Data.makeFromBytes(if (styled === text) bytes else styled.encodeToByteArray()))
            val root = dom.root ?: return null
            val box = root.viewBox
            val (w, h) =
                if (box != null && box.width > 0f && box.height > 0f) {
                    box.width to box.height
                } else {
                    root.width.value to root.height.value
                }
            // With a view box, the document fills whatever it's given; the size it's drawn at is ours to choose.
            if (box != null) {
                root.width = org.jetbrains.skia.svg.SVGLength(w)
                root.height = org.jetbrains.skia.svg.SVGLength(h)
            }
            Svg(dom, w, h)
        }.getOrNull()
    }
}
