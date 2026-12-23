package com.isycat.cardstudio.mtg.model.importers

import com.isycat.cardstudio.mtg.model.Adventure
import com.isycat.cardstudio.mtg.model.ArtLayer
import com.isycat.cardstudio.mtg.model.CardInfo
import com.isycat.cardstudio.mtg.model.CardLayouts
import com.isycat.cardstudio.mtg.model.Design
import com.isycat.cardstudio.mtg.model.FaceIcons
import com.isycat.cardstudio.mtg.model.FrameColors
import com.isycat.cardstudio.mtg.model.Labels
import com.isycat.cardstudio.mtg.model.ManaSymbols
import com.isycat.cardstudio.mtg.model.Misc
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.Rarity
import com.isycat.cardstudio.mtg.model.RoomReminder
import com.isycat.cardstudio.mtg.model.TypeLine
import kotlinx.serialization.json.JsonObject

/**
 * Reads Scryfall's card JSON (a card from its API, or the first card of a list): the name, cost, type line, rules and
 * flavour text, power and toughness, the set, number, rarity, language and artist, the watermark and security stamp,
 * and the artwork crop by its web address. A transforming or modal card's back face is read as its back, and an
 * adventurer's adventure (or an omen, a prepared spell, a room's right door or a split card's right half) as its
 * adventure; of other cards with two
 * faces, the front is read. The frame's colours are the card's own unless Scryfall's colours say otherwise (a colour
 * indicator, say).
 */
object ScryfallImporter : CardImporter {
    override val siteName = "Scryfall"

    override fun accepts(text: String): Boolean = cardOf(text) != null

    override fun import(text: String): ImportedCard {
        val card = requireNotNull(cardOf(text)) { "Not a Scryfall card" }
        val faces = card.objects("card_faces")
        val second = faces.getOrNull(1)
        val layout = card.string("layout")
        return when {
            layout == "split" && isRoom(faces) -> ImportedCard(roomOf(card, faces), siteName)
            layout == "split" && second != null -> ImportedCard(splitOf(card, faces), siteName)
            layout in TWO_SPELLS -> ImportedCard(twoSpellsOf(card, faces, layout), siteName)
            layout in DOUBLE_FACED && second != null -> {
                val front = faceOf(card, faces[0])
                val icons = if (layout == "modal_dfc") FaceIcons.MODAL else faceIconsOf(card.strings("frame_effects"))
                // The holo stamp is printed on the front face only, which a back face has by default.
                val back = faceOf(card, second).let { it.copy(misc = it.misc.copy(stamp = null)) }
                ImportedCard(front.copy(design = front.design.copy(faceIcons = icons), back = back), siteName)
            }
            else -> {
                val note = if (faces.size > 1 && card.obj("image_uris") == null) " (front face)" else ""
                ImportedCard(faceOf(card, faces.firstOrNull() ?: card), siteName + note)
            }
        }
    }

    // An adventurer, an omen or a card with a spell to prepare: its second face is its second spell. A card whose rules
    // don't say it's prepared still prints its spell on the prepare frame.
    private fun twoSpellsOf(card: JsonObject, faces: List<JsonObject>, layout: String?): MtgCard {
        val adventure = faces.getOrNull(1)?.let { adventureOf(Values(card, it)) }
        val imported = faceOf(card, faces.firstOrNull() ?: card, adventure)
        val prepare = layout == "prepare" && CardLayouts.ownOf(imported) != CardLayouts.PREPARE
        return if (prepare) imported.copy(design = imported.design.copy(layout = CardLayouts.PREPARE)) else imported
    }

    // A split card: its left half as the card, its right half as the second spell, printed on the split frame. Its art
    // crop holds both halves' pictures side by side, so each half shows its own.
    private fun splitOf(card: JsonObject, faces: List<JsonObject>): MtgCard {
        val imported = faceOf(card, faces[0], adventureOf(Values(card, faces[1])))
        val art = imported.art.flatMap { listOf(it.copy(bothHalves = true), it.copy(bothHalves = true, rightHalf = true)) }
        val split = CardLayouts.ownOf(imported) == CardLayouts.SPLIT
        val design = if (split) imported.design else imported.design.copy(layout = CardLayouts.SPLIT)
        return imported.copy(design = design, art = art)
    }

    private val TWO_SPELLS = setOf("adventure", "omen", "prepare")
    private val DOUBLE_FACED = setOf("transform", "modal_dfc")

    // A room is a split card whose halves are its doors.
    private fun isRoom(faces: List<JsonObject>) = faces.any { TypeLine.isRoom(it.string("type_line").orEmpty()) }

    // A room's left door as the card, its right door as the second spell. Each door's rules end with the room's
    // reminder, which the card prints once under its type line.
    private fun roomOf(card: JsonObject, faces: List<JsonObject>): MtgCard {
        val right = faces.getOrNull(1)?.let { adventureOf(Values(card, it)) }
        val left = faceOf(card, faces[0], right?.copy(rules = RoomReminder.strip(right.rules)))
        return left.copy(rules = RoomReminder.strip(left.rules))
    }

    /** One face of [card] (the card itself when it has one) as a card of its own, with an adventurer's [adventure]. */
    private fun faceOf(card: JsonObject, face: JsonObject, adventure: Adventure? = null): MtgCard {
        val v = Values(card, face)
        val type = v.printed("type_line").orEmpty()
        val rarity = rarityOf(card.string("rarity"), type)
        val set = card.string("set").orEmpty().uppercase()
        val art = (v.face.obj("image_uris") ?: card.obj("image_uris"))?.string("art_crop")
        // A Promo Pack card prints P for its rarity, and "Promo Pack" over the artist.
        val promoPack = "promopack" in card.strings("promo_types")
        val modern = card.string("frame") !in FRAMES
        val base =
            MtgCard(
                design = designOf(card, type),
                name = v.printed("name").orEmpty(),
                cost = symbols(v.either("mana_cost").orEmpty()),
                type = type,
                rules = symbols(v.printed("text") ?: v.printed("oracle_text").orEmpty()),
                flavor = v.either("flavor_text").orEmpty(),
                pt = ptOf(v),
                // A battle's defence prints in its shield, as a planeswalker's loyalty does.
                loyalty = (v.either("loyalty") ?: v.either("defense")).orEmpty(),
                adventure = adventure,
                info = infoOf(v, set, rarity).let { if (promoPack) it.copy(rarityText = PROMO_LETTER) else it },
                art = listOfNotNull(art?.let { ArtLayer(it) }),
                misc = Misc(
                    watermark = v.either("watermark")?.let { if (it == "set") set else WATERMARKS[it] ?: it },
                    colorIndicator = face.strings("color_indicator").joinToString("").ifEmpty { null },
                    stamp = stampOf(card.string("security_stamp"), rarity),
                    labels = Labels(legal = legalOf(card), licence = if (modern) licenceOf(card) else ""),
                    note = noteOf(card, promoPack),
                ),
            )
        val colors = ManaSymbols.WUBRG.filter { it in (v.face.strings("colors").ifEmpty { card.strings("colors") }).joinToString("") }
        return if (!TypeLine.isLand(type) && colors != FrameColors.autoColors(base)) {
            base.copy(design = base.design.copy(colors = colors))
        } else {
            base
        }
    }

    // A double-faced card's icons, by the frame effect that names them; null for the triangles.
    private fun faceIconsOf(effects: List<String>): String? = when {
        "sunmoondfc" in effects || "waxingandwaningmoondfc" in effects -> FaceIcons.SUN_MOON
        "mooneldrazidfc" in effects -> FaceIcons.MOON_ELDRAZI
        "compasslanddfc" in effects -> FaceIcons.COMPASS_LAND
        "originpwdfc" in effects -> FaceIcons.SPARK
        "fandfc" in effects -> FaceIcons.FAN
        else -> null
    }

    /**
     * A card's values: its front face's over the card's own, and for a card in another language the printed (translated)
     * ones over Oracle's.
     */
    private class Values(val card: JsonObject, val face: JsonObject) {
        private val english = card.string("lang").let { it == null || it == "en" }

        fun either(key: String): String? = face.string(key) ?: card.string(key)

        fun printed(key: String): String? = (if (english) null else either("printed_$key")) ?: either(key)

        /** The face's own value, printed over Oracle's as [printed] does, without the card's. */
        fun own(key: String): String? = (if (english) null else face.string("printed_$key")) ?: face.string(key)
    }

    // The adventure's own face: no value of the whole card's (which joins both spells') stands in for one it hasn't.
    private fun adventureOf(v: Values) = Adventure(
        name = v.own("name").orEmpty(),
        cost = symbols(v.face.string("mana_cost").orEmpty()),
        type = v.own("type_line").orEmpty(),
        rules = symbols(v.own("text") ?: v.own("oracle_text").orEmpty()),
    )

    private fun ptOf(v: Values): String {
        val power = v.either("power")
        val toughness = v.either("toughness")
        return if (power != null && toughness != null) "$power/$toughness" else ""
    }

    private fun infoOf(v: Values, set: String, rarity: Rarity) = CardInfo(
        set = set,
        number = numberOf(v.card, set),
        rarity = rarity,
        language = v.card.string("lang")?.uppercase() ?: "EN",
        artist = v.either("artist").orEmpty(),
        released = v.card.string("released_at"),
    )

    // The collector number as printed: four digits ("0118") since March of the Machine; before, out of the set's total
    // where it printed one ("023/271" on today's frame, "146/249" on the older ones).
    private fun numberOf(card: JsonObject, set: String): String {
        val n = card.string("collector_number").orEmpty()
        val total = SetTotals.of(set)
        return when {
            n.isEmpty() || !n.all(Char::isDigit) -> n
            newNumbers(card) -> n.padStart(NUMBER_DIGITS, '0')
            total == null -> n
            card.string("frame") in FRAMES -> "${n.trimStart('0').ifEmpty { "0" }}/$total"
            else -> "${n.padStart(OLD_DIGITS, '0')}/$total"
        }
    }

    // Whether the card is numbered today's way, with no total: those since March of the Machine.
    private fun newNumbers(card: JsonObject) = card.string("released_at").orEmpty() >= FOUR_DIGIT_NUMBERS

    // Words over the artist on the collector line: "Promo Pack", "Story Spotlight", or the game a Final Fantasy card's
    // from ("FFVII"), as the cards numbered today's way print them.
    private fun noteOf(card: JsonObject, promoPack: Boolean): String {
        val game = card.strings("promo_types").firstOrNull { FINAL_FANTASY.matches(it) }
        return when {
            promoPack -> PROMO_PACK
            !newNumbers(card) -> ""
            game != null -> game.uppercase()
            card.boolean("story_spotlight") == true -> STORY_SPOTLIGHT
            else -> ""
        }
    }

    // The licence line a Universes Beyond card prints over the legal line, with the year it came out.
    private fun licenceOf(card: JsonObject): String {
        val licence = LICENCES[card.string("set")] ?: return ""
        return yearOf(card)?.let { licence.replace(Labels.YEAR, "$it") } ?: licence
    }

    // The year the card came out, which its legal line prints.
    private fun yearOf(card: JsonObject): Int? = card.string("released_at")?.take(YEAR_DIGITS)?.toIntOrNull()

    // Scryfall's names for the older frames, and ours.
    private val FRAMES = mapOf("2003" to Design.FRAME_2003, "1997" to Design.FRAME_1997, "1993" to Design.FRAME_1993)
    private const val FIRST_YEAR = 1993
    private const val LLC_YEAR = 2009
    private const val FOUR_DIGIT_NUMBERS = "2023-04-21"
    private const val OLD_DIGITS = 3
    private const val PROMO_LETTER = "P"
    private const val PROMO_PACK = "Promo Pack"
    private const val STORY_SPOTLIGHT = "Story Spotlight"
    private val FINAL_FANTASY = Regex("^ff[ivx]+$")

    // The licence lines Universes Beyond sets print, by set code.
    private val LICENCES = mapOf(
        "fin" to "FF© SQUARE ENIX",
        "tla" to "©${Labels.YEAR} Viacom.",
        "tmt" to "©${Labels.YEAR} Viacom.",
        "spm" to "© MARVEL",
        "msh" to "© MARVEL",
        "hob" to "©MEE",
        "ltr" to "© MEE",
        "ltc" to "© MEE",
    )

    // Scryfall's names for the watermarks the pack names otherwise; the rest (`boros`, `abzan`) it finds as they are.
    private val WATERMARKS = mapOf(
        "airnomad" to "atla-air",
        "airnomads" to "atla-air",
        "earthkingdom" to "atla-earth",
        "firenation" to "atla-fire",
        "watertribe" to "atla-water",
        "agentsofsneak" to "faction-agents-of-sneak",
        "crossbreedlabs" to "faction-crossbreed-labs",
        "goblinexplosioneers" to "faction-goblin-explosioneers",
        "leagueofdastardlydoom" to "faction-league-of-dastardly-doom",
        "orderofthewidget" to "faction-order-of-the-widget",
        "desparked" to "desparked-planeswalker",
        "foretell" to "ability-foretell",
        "dci" to "misc-dci",
    )
    private const val NUMBER_DIGITS = 4
    private const val YEAR_DIGITS = 4

    // The frame the card was printed on (the 2003 or 1997 frame, or the modern one for the rest), and the extras its frame
    // effects ask for that its type line doesn't already: on the 2003 frame, the legend crown only the later legends have;
    // on the modern frame, a promo's inverted text box.
    private fun designOf(card: JsonObject, type: String): Design {
        val effects = card.strings("frame_effects")
        val frame = FRAMES[card.string("frame")] ?: Design.DEFAULT_FRAME
        return Design(
            frame = frame,
            style = if ("inverted" in effects && frame == Design.DEFAULT_FRAME) Design.STYLE_INVERTED else Design.DEFAULT_STYLE,
            legendary = if (frame == Design.FRAME_2003 && "legendary" in effects) true else null,
            enchantment = if ("enchantment" in effects || "nyxtouched" in effects) true else null,
            snow = if ("snow" in effects && !TypeLine.isSnow(type)) true else null,
        )
    }

    // The legal line with the year the card came out, in its frame's wording: the core sets on the older frames, which
    // reprinted the first sets' cards, gave the years since 1993, and the company was an LLC from 2009. The 1993 frame's
    // cards print none.
    private fun legalOf(card: JsonObject): String? {
        val year = yearOf(card) ?: return null
        if (card.string("frame") == "1993") return null
        if (card.string("frame") !in FRAMES) return Labels.DEFAULT_LEGAL.replace(Labels.YEAR, "$year")
        val years = if (card.string("set_type") == "core") "$FIRST_YEAR–$year" else "$year"
        val legal = if (year >= LLC_YEAR) Labels.OLDER_LEGAL_LLC else Labels.OLDER_LEGAL
        return legal.replace(Labels.YEAR, years)
    }

    // The holo stamp, where it differs from what the rarity gives (rares and mythics have the oval one, the rest none):
    // Universes Beyond cards' is a triangle.
    private fun stampOf(stamp: String?, rarity: Rarity): String? {
        val rare = rarity == Rarity.RARE || rarity == Rarity.MYTHIC
        return when {
            stamp == null -> if (rare) "none" else null
            stamp == TRIANGLE -> TRIANGLE
            rare -> null
            else -> "oval"
        }
    }

    private const val TRIANGLE = "triangle"

    /** The card object in [text]: a Scryfall card, or the first card of a Scryfall list. */
    private fun cardOf(text: String): JsonObject? {
        val root = parseJson(text) as? JsonObject ?: return null
        return when (root.string("object")) {
            "card" -> root
            "list" -> root.objects("data").firstOrNull { it.string("object") == "card" }
            else -> null
        }
    }

    private fun rarityOf(rarity: String?, type: String): Rarity = when {
        type.contains("Basic", ignoreCase = true) && TypeLine.isLand(type) -> Rarity.LAND
        rarity == "uncommon" -> Rarity.UNCOMMON
        rarity == "rare" -> Rarity.RARE
        rarity == "mythic" -> Rarity.MYTHIC
        rarity == "special" || rarity == "bonus" -> Rarity.SPECIAL
        else -> Rarity.COMMON
    }
}
