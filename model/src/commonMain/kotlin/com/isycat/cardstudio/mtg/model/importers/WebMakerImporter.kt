package com.isycat.cardstudio.mtg.model.importers

import com.isycat.cardstudio.mtg.model.ArtLayer
import com.isycat.cardstudio.mtg.model.CardInfo
import com.isycat.cardstudio.mtg.model.Design
import com.isycat.cardstudio.mtg.model.FrameColors
import com.isycat.cardstudio.mtg.model.ManaSymbols
import com.isycat.cardstudio.mtg.model.Misc
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.Rarity
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Reads the saved cards of a web card maker: one card as it keeps it, or the first of a file of all its saved cards
 * (`[{key, data}]`). Its text boxes become the card's fields, with its formatting codes (`{i}`, `{lns}`,
 * `{fontsize-20}`) dropped and its mana codes (`{w}`, `{t}`) kept as symbols; the rules text splits at `{flavor}`.
 * The frame's colours come from its pinline pieces where they differ from the cost's, the Nyx and snow frames from
 * which frame pictures it stacks, and the artwork keeps its place when the picture is in the file.
 */
object WebMakerImporter : CardImporter {
    override val siteName = "Card Conjurer"

    override fun accepts(text: String): Boolean = cardOf(text) != null

    override fun import(text: String): ImportedCard {
        val card = requireNotNull(cardOf(text)) { "Not a Card Conjurer card" }
        val texts = card.obj("text")
        fun box(key: String): String = texts?.obj(key)?.string("text").orEmpty()
        val name = clean(box("title"), "").trim()
        val (rules, flavor) = splitFlavor(box("rules"), name)
        val pictures = Pictures()
        val frames = card.objects("frames")
        val info =
            CardInfo(
                set = card.string("infoSet").orEmpty().trim().uppercase(),
                number = card.string("infoNumber").orEmpty().trim(),
                rarity = rarityOf(card.string("infoRarity")),
                language = card.string("infoLanguage")?.trim()?.uppercase()?.ifEmpty { null } ?: "EN",
                artist = card.string("infoArtist").orEmpty().trim(),
            )
        val base =
            MtgCard(
                name = name,
                cost = symbols(clean(box("mana"), name)).trim(),
                type = clean(box("type"), name).trim(),
                rules = rules,
                flavor = flavor,
                pt = clean(box("pt"), name).trim(),
                loyalty = clean(box("loyalty").ifEmpty { box("defense") }, name).trim(),
                info = info,
                art = listOfNotNull(artOf(card, pictures)),
                misc =
                Misc(
                    setSymbol = setSymbolOf(card.string("setSymbolSource"), info.set, pictures),
                    watermark = watermarkOf(card.string("watermarkSource"), pictures),
                    watermarkOpacity = card.double("watermarkOpacity") ?: Misc().watermarkOpacity,
                    note = card.string("infoNote").orEmpty().trim(),
                    squareCorners = card.boolean("noCorners") == true,
                ),
            )
        val sources = frames.mapNotNull { it.string("src") }
        val design =
            Design(
                enchantment = if (sources.any { "/nyx/" in it }) true else null,
                snow = if (sources.any { "/snow/" in it }) true else null,
            )
        val withDesign = base.copy(design = design)
        val colors = pinlineColors(frames)
        val card2 = if (colors != null && colors != FrameColors.autoColors(withDesign)) {
            withDesign.copy(design = design.copy(colors = colors))
        } else {
            withDesign
        }
        return ImportedCard(card2, siteName, pictures.files)
    }

    /** The saved card in [text]: the card itself, or the first card of a file of saved cards. */
    private fun cardOf(text: String): JsonObject? {
        fun isCard(o: JsonObject?) = o != null && o["frames"] is JsonArray && o["text"] is JsonObject
        return when (val root = parseJson(text)) {
            is JsonObject -> root.takeIf(::isCard) ?: root.obj("data")?.takeIf(::isCard)
            is JsonArray -> root.filterIsInstance<JsonObject>().firstNotNullOfOrNull {
                it.obj("data")?.takeIf(::isCard)
                    ?: it.takeIf(::isCard)
            }
            else -> null
        }
    }

    /**
     * The rules box's text as rules and flavour: split at `{flavor}` (or `///`), each cleaned of the maker's codes. Its
     * `{cardname}` and `~` stand for the card's [name].
     */
    internal fun splitFlavor(text: String, name: String): Pair<String, String> {
        val at = listOf(text.indexOf("{flavor}"), text.indexOf("///")).filter { it >= 0 }.minOrNull()
        if (at == null) return symbols(clean(text, name)).trim() to ""
        val marker = if (text.startsWith("{flavor}", at)) "{flavor}" else "///"
        val rules = symbols(clean(text.substring(0, at), name)).trim()
        val flavor = clean(text.substring(at + marker.length).replace("{flavor}", ""), name).trim()
        return rules to flavor
    }

    /**
     * [text] with the maker's codes resolved: line codes become line breaks, `{-}` a dash, `{cardname}` and `~` the
     * card's [name], mana codes stay, and the formatting codes go.
     */
    internal fun clean(text: String, name: String): String {
        var t = text.replace("\r\n", "\n")
        t = t.replace(Regex("\\{(lns|line|linenospace|divider)}"), "\n")
        t = t.replace("{-}", "—").replace(Regex("\\{cardname}", RegexOption.IGNORE_CASE), name).replace("~", name)
        t = CODE.replace(t) { m -> if (isSymbol(m.groupValues[1])) m.value else "" }
        return t.lines().joinToString("\n") { it.trimEnd() }.replace(Regex("\n{3,}"), "\n\n")
    }

    private val CODE = Regex("\\{([^{}\\n]*)}")

    private fun rarityOf(code: String?): Rarity = when (code?.trim()?.uppercase()?.firstOrNull()) {
        'U' -> Rarity.UNCOMMON
        'R' -> Rarity.RARE
        'M' -> Rarity.MYTHIC
        'S', 'T' -> Rarity.SPECIAL
        'L' -> Rarity.LAND
        else -> Rarity.COMMON
    }

    /**
     * The artwork, placed where the maker had it. The maker draws the picture at its own size times `artZoom` from the
     * top-left corner `artX`, `artY` (fractions of the card), turned about that corner; this plugin scales a picture to
     * cover the art box and moves its centre. That needs the picture's size, so a picture by web address, whose size
     * isn't known here, is fitted to the art box instead.
     */
    private fun artOf(card: JsonObject, pictures: Pictures): ArtLayer? {
        val src = card.string("artSource")
        val source = pictures.add(src, "art") ?: return null
        val bytes = pictures.files[source]
        val size = bytes?.let(::pictureHeaderSize)
        val zoom = card.double("artZoom")
        if (size == null || zoom == null || zoom <= 0) return ArtLayer(source)
        val (w, h) = size.first.toDouble() to size.second.toDouble()
        val rotation = card.double("artRotate") ?: 0.0
        val dw = w * zoom
        val dh = h * zoom
        val turn = rotation * PI / 180
        val cx = (card.double("artX") ?: 0.0) * CARD_W + (dw / 2) * cos(turn) - (dh / 2) * sin(turn)
        val cy = (card.double("artY") ?: 0.0) * CARD_H + (dw / 2) * sin(turn) + (dh / 2) * cos(turn)
        val cover = max(ART_W * CARD_W / w, ART_H * CARD_H / h)
        return ArtLayer(
            source = source,
            x = (cx - (ART_X + ART_W / 2) * CARD_W) / CARD_W,
            y = (cy - (ART_Y + ART_H / 2) * CARD_H) / CARD_H,
            scale = zoom / cover,
            rotation = rotation,
        )
    }

    /** The set symbol, when it isn't the set's own: none, another set's (by its code), or a picture. */
    private fun setSymbolOf(src: String?, set: String, pictures: Pictures): String? {
        if (src.isNullOrBlank() || src.endsWith("/img/blank.png")) return "none"
        val official = OFFICIAL_SET.find(src)
        if (official != null) return official.groupValues[1].uppercase().takeUnless { it == set }
        return pictures.add(src, "set-symbol")
    }

    /** The watermark: one of the pack's (by name, `boros`), or a picture; null for none. */
    private fun watermarkOf(src: String?, pictures: Pictures): String? {
        if (src.isNullOrBlank() || src.endsWith("/img/blank.png")) return null
        WATERMARK.find(src)?.let { return it.groupValues[1] }
        OFFICIAL_SET.find(src)?.let { return it.groupValues[1].uppercase() }
        return pictures.add(src, "watermark")
    }

    /** The colours the frame's pinlines are painted in, when they're colours: `W`, or `WU` split. */
    private fun pinlineColors(frames: List<JsonObject>): String? {
        val pinlines = frames.filter { f -> f.objects("masks").any { it.string("name").equals("Pinline", ignoreCase = true) } }
        fun letter(f: JsonObject) = f.string("src")?.substringAfterLast('/')?.substringBefore('.')?.uppercase()
        fun isRight(f: JsonObject) = f.objects("masks").any { it.string("name").orEmpty().contains("Right", ignoreCase = true) }
        val left = pinlines.firstOrNull { !isRight(it) }?.let(::letter) ?: return null
        val letters = listOfNotNull(left, pinlines.firstOrNull(::isRight)?.let(::letter))
        val colors = letters.all { it.length == 1 && it[0] in ManaSymbols.WUBRG }
        return if (colors) ManaSymbols.WUBRG.filter { c -> letters.any { it[0] == c } } else null
    }

    private val OFFICIAL_SET = Regex("/setSymbols/official/([a-z0-9]+)-[a-z]+\\.svg", RegexOption.IGNORE_CASE)
    private val WATERMARK = Regex("/img/watermarks/(?:[a-z]+-)?([a-z0-9-]+)\\.svg", RegexOption.IGNORE_CASE)

    // The maker's card, and the art box this plugin covers at scale 1, as fractions of it.
    private const val CARD_W = 2010.0
    private const val CARD_H = 2814.0
    private const val ART_X = 0.0767
    private const val ART_Y = 0.1129
    private const val ART_W = 0.8476
    private const val ART_H = 0.4429
}
