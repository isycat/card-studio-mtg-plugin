package com.isycat.cardstudio.mtg.model

import com.charleskorn.kaml.SingleLineStringStyle
import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlConfiguration
import com.charleskorn.kaml.YamlMap
import com.charleskorn.kaml.YamlScalar
import com.isycat.cardstudio.kit.card.CardFiles
import com.isycat.cardstudio.kit.io.LocalFile
import com.isycat.cardstudio.kit.io.localFile
import com.isycat.cardstudio.kit.io.readText
import com.isycat.cardstudio.kit.io.writeThroughTemp
import com.isycat.cardstudio.kit.pictures.PictureSources

/**
 * Reads and writes `.mtgcard` files: YAML of a [MtgCard], with only what differs from the defaults written (the
 * design is always written in full).
 *
 * Because a file leaves defaults out, the defaults are part of the format: a format version's defaults never change.
 * `CardFormatTest` pins every default of the current version against a snapshot. To change a default (or rename or
 * reshape a field), bump [MtgCard.CURRENT_VERSION] and add a step to [MIGRATIONS] that rewrites a file of the old
 * version into the new one, writing the old default out where the file relied on it. Only what a design draws for
 * itself ("the design's own" rule text, marks and layout) is meant to change under old files.
 *
 * Pictures are named as [PictureSources] says: by their files' whole paths, or by web addresses.
 */
object CardCodec :
    PictureSources(),
    CardFiles<MtgCard> {
    private val yaml =
        Yaml(
            configuration =
            YamlConfiguration(
                encodeDefaults = false,
                strictMode = false,
                breakScalarsAt = Int.MAX_VALUE,
                // Quotes only where YAML needs them, so the file reads like the card.
                singleLineStringStyle = SingleLineStringStyle.PlainExceptAmbiguous,
            ),
        )

    override fun encode(card: MtgCard): String = yaml.encodeToString(MtgCard.serializer(), card.copy(version = MtgCard.CURRENT_VERSION))
        // The version is the file's first line even though it's the default, so every file says what it is.
        .let { text -> if (text.startsWith("version:")) text else "version: ${MtgCard.CURRENT_VERSION}\n$text" }
        .let { text -> if (text.endsWith("\n")) text else text + "\n" }

    override fun decode(text: String): MtgCard {
        // Check the version before the shape, so a file from a newer plugin fails with a clear message, not a parse error.
        val root = runCatching { yaml.parseToYamlNode(text) }.getOrNull() as? YamlMap
        val version = root?.get<YamlScalar>("version")?.toInt()
        requireNotNull(version) { "Not a Magic card file: it has no version" }
        require(version <= MtgCard.CURRENT_VERSION) {
            "This card was saved by a newer MTG plugin (format $version); update the plugin to open it"
        }
        require(version >= 1) { "Not a Magic card file: format $version" }
        var card = yaml.decodeFromString(MtgCard.serializer(), text)
        for (v in version until MtgCard.CURRENT_VERSION) card = MIGRATIONS.getValue(v)(card)
        return card.copy(version = MtgCard.CURRENT_VERSION)
    }

    /**
     * How a card of each older format becomes the next one: format n's step takes the card as read and returns what
     * format n + 1 writes for it. Fields have kept their shapes so far; a step that reshapes one will need to work on the
     * file's tree instead.
     */
    private val MIGRATIONS: Map<Int, (MtgCard) -> MtgCard> =
        mapOf(
            // Format 1 printed the flavour text on Color only; format 2 prints it on White too.
            1 to { card ->
                val flavor = CardElement.FLAVOR.id
                if (flavor in card.layers) card else card.copy(layers = card.layers + (flavor to listOf(LayerTags.COLOR)))
            },
            // Format 3 only adds modal double-faced cards.
            2 to { card -> card },
            // Format 4 only adds the switch for a basic land's big symbol (the design's own) and the licence line.
            3 to { card -> card },
            // Format 5 only adds the day a printed card came out; a card without one is drawn as today's.
            4 to { card -> card },
        )

    /** [card] with every field written, defaults too: what the current format means by a file that leaves them out. */
    fun encodeWithDefaults(card: MtgCard): String = Yaml(
        configuration =
        YamlConfiguration(
            encodeDefaults = true,
            breakScalarsAt = Int.MAX_VALUE,
            singleLineStringStyle = SingleLineStringStyle.PlainExceptAmbiguous,
        ),
    ).encodeToString(MtgCard.serializer(), card)

    override fun read(file: LocalFile): MtgCard = decode(file.readText())

    /** Writes [card] to [file] through a temporary file beside it, so a failed write never leaves half a card. */
    override fun write(card: MtgCard, file: LocalFile) = writeThroughTemp(file, encode(card).encodeToByteArray())

    /**
     * [card] with every picture path that's relative to [cardDir] (written by hand) made whole: the artwork's, and a set
     * symbol's or watermark's when it's a picture rather than a set's code, on both faces.
     */
    override fun withWholePaths(card: MtgCard, cardDir: LocalFile): MtgCard {
        fun whole(path: String) = if (isFile(path) && !isWhole(path)) localFile(cardDir, path)?.let(::pathFor) ?: path else path
        fun picture(value: String?) = value?.let { if (PICTURE.containsMatchIn(it)) whole(it) else it }
        return card.copy(
            art = card.art.map { it.copy(source = whole(it.source)) },
            misc = card.misc.copy(setSymbol = picture(card.misc.setSymbol), watermark = picture(card.misc.watermark)),
            back = card.back?.let { withWholePaths(it, cardDir) },
        )
    }

    private val PICTURE = Regex("""\.(png|jpe?g|webp|bmp|gif|svg)$""", RegexOption.IGNORE_CASE)
}
