package com.isycat.cardstudio.mtg.model.importers

import com.isycat.cardstudio.mtg.model.ManaSymbols
import com.isycat.cardstudio.mtg.model.Markup
import com.isycat.cardstudio.mtg.model.MtgCard
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlin.io.encoding.Base64

/** Reads one source's cards into a [MtgCard]. */
interface CardImporter {
    /** Where the card came from, as the editor says it ("Imported from Scryfall"). */
    val siteName: String

    /** Whether [text] is one of this source's cards. */
    fun accepts(text: String): Boolean

    /** The card in [text], and the pictures it carried inside it. */
    fun import(text: String): ImportedCard
}

/** A card read from elsewhere, with where it came from and the pictures its file carried, by the names its art uses. */
data class ImportedCard(val card: MtgCard, val siteName: String, val images: Map<String, ByteArray> = emptyMap())

/** Every importer, and picking the one a file or a paste needs. */
object CardImporters {
    val all: List<CardImporter> = listOf(ScryfallImporter, WebMakerImporter, CardTextImporter)

    /** Whether [text] is a card one of the importers reads. */
    fun canImport(text: String): Boolean = all.any { it.accepts(text) }

    /** The card in [text]. Fails with a message naming what it is not. */
    fun import(text: String): ImportedCard {
        val importer = requireNotNull(all.firstOrNull { it.accepts(text) }) {
            "Not a Scryfall card, a Card Conjurer card or a card's text"
        }
        return importer.import(text)
    }
}

internal val json = Json { ignoreUnknownKeys = true }

/** [text] as JSON, or null when it isn't. */
internal fun parseJson(text: String): JsonElement? {
    val trimmed = text.trim()
    if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) return null
    return runCatching { json.parseToJsonElement(trimmed) }.getOrNull()
}

// Lenient readers: the sources write numbers as strings or numbers, and leave unset values null.

internal fun JsonObject.string(key: String): String? = (this[key] as? JsonPrimitive)?.takeUnless { it is JsonNull }?.contentOrNull

internal fun JsonObject.double(key: String): Double? =
    (this[key] as? JsonPrimitive)?.takeUnless { it is JsonNull }?.let { it.doubleOrNull ?: it.contentOrNull?.toDoubleOrNull() }

internal fun JsonObject.boolean(key: String): Boolean? = (this[key] as? JsonPrimitive)?.booleanOrNull

internal fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

internal fun JsonObject.objects(key: String): List<JsonObject> = (this[key] as? JsonArray)?.filterIsInstance<JsonObject>().orEmpty()

internal fun JsonObject.strings(key: String): List<String> =
    (this[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.takeUnless { p -> p is JsonNull }?.contentOrNull }.orEmpty()

/** [text] with its symbols written the editor's way (`{T}` as `[tap]`). */
internal fun symbols(text: String): String = Markup.canonical(text)

/** Whether [code] names a mana symbol, so `{W}` is kept while `{i}` (a formatting code) isn't. */
internal fun isSymbol(code: String): Boolean = ManaSymbols.of(code) != null

/**
 * The pictures a card file carries: each embedded one (a data URL) is kept under a file name of its own until the card
 * is saved beside them, and web addresses are kept as they are.
 */
internal class Pictures {
    val files = linkedMapOf<String, ByteArray>()

    /** The source a picture at [src] goes by: its file name for an embedded one, or null when there's none. */
    fun add(src: String?, suggested: String): String? {
        if (src.isNullOrBlank() || src.endsWith("/img/blank.png")) return null
        if (!src.startsWith("data:")) return src
        val bytes = runCatching { BASE64.decode(src.substringAfter("base64,", "")) }.getOrNull() ?: return null
        val ext = when {
            src.startsWith("data:image/jpeg") || src.startsWith("data:image/jpg") -> "jpg"
            src.startsWith("data:image/webp") -> "webp"
            src.startsWith("data:image/svg") -> "svg"
            else -> "png"
        }
        val name = uniqueName("$suggested.$ext")
        files[name] = bytes
        return name
    }

    private fun uniqueName(name: String): String {
        if (name !in files) return name
        val stem = name.substringBeforeLast('.')
        val ext = name.substringAfterLast('.', "png")
        return generateSequence(2) { it + 1 }.map { "$stem-$it.$ext" }.first { it !in files }
    }
}

/** Base64 as data URLs have it, the padding at the end optional. */
private val BASE64 = Base64.withPadding(Base64.PaddingOption.PRESENT_OPTIONAL)
