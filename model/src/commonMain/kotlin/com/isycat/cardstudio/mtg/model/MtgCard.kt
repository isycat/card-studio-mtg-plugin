package com.isycat.cardstudio.mtg.model

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A Magic: The Gathering card as the editor makes it, and as a `.mtgcard` file stores it (YAML, see [CardCodec]). Only
 * what differs from these defaults is written, so a file reads like the card: its frame, name, cost, type line, rules
 * text and numbers, and anything unusual.
 *
 * Every text may hold symbol markup ([Markup]), each symbol named in square brackets: `[white]`, `[2/blue]`, `[tap]`. The
 * frame is picked by [design]; the rare things real cards never vary (the legal line, the frame's colours) are null or
 * default here and live under Misc in the editor.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class MtgCard(
    /** The file's shape; see [CardCodec]. */
    val version: Int = CURRENT_VERSION,
    /** Always written, so the heart of every card is spelled out whatever the defaults. */
    @EncodeDefault val design: Design = Design(),
    val name: String = "",
    /** The mana cost, in symbols: `[2][white][blue]`. */
    val cost: String = "",
    /** The type line: `Legendary Creature — Human Wizard`. */
    val type: String = "",
    /** The rules text: one paragraph per line, with symbols (`[tap]: Add [green].`). Reminder text in brackets is set in italics. */
    val rules: String = "",
    /** The flavour text, set in italics under a bar below the rules. */
    val flavor: String = "",
    /** Power and toughness as printed: `4/5`, or with stars for the counted ones. Blank for no box. */
    val pt: String = "",
    /** A planeswalker's starting loyalty, or a battle's defence. */
    val loyalty: String = "",
    /** The adventure printed on the left page of an adventurer's text box, or null for none. */
    val adventure: Adventure? = null,
    /**
     * A double-faced card's back face: a card of its own (its name, type line, rules, pictures and the rest), drawn on
     * the back face's frame. Null for a card with one face.
     */
    val back: MtgCard? = null,
    val info: CardInfo = CardInfo(),
    /** Pictures, bottom to top. The first is usually the artwork. */
    val art: List<ArtLayer> = emptyList(),
    /** The rare overrides real cards never need: the frame's colour pieces, the fixed wording, sizes and colours. */
    val misc: Misc = Misc(),
    /**
     * Which printed layers each element goes on, where it differs from the default ([CardElement.defaultTags]): an
     * element's id to its tags, e.g. `name: [Color]` to keep the name off the white layer.
     */
    val layers: Map<String, List<String>> = emptyMap(),
) {
    /** The tags [element] is printed on: this card's choice, or the element's default. */
    fun tagsOf(element: CardElement): List<String> = layers[element.id] ?: element.defaultTags

    /** The card's [face]: itself for the front, its back face for the back (itself when it has none). */
    fun face(face: Face): MtgCard = if (face == Face.BACK) back ?: this else this

    companion object {
        /**
         * 2 prints the flavour text on White too (1 had it on Color only) and lets a picture pick its own print layers;
         * 3 adds modal double-faced cards ([FaceIcons.MODAL], [Misc.flipside]), classes ([CardLayouts.CLASS]), spree
         * cards ([CardLayouts.SPREE]) and split cards ([CardLayouts.SPLIT], [ArtLayer.rightHalf]); 4 adds the basic land
         * symbol's switch ([Misc.landSymbol]), the licence line ([Labels.licence]) and a split card's picture of both
         * halves ([ArtLayer.bothHalves]); 5 adds the day a printed card came out ([CardInfo.released]).
         */
        const val CURRENT_VERSION = 5
        const val EXTENSION = "mtgcard"
    }
}

/** A double-faced card's two faces. */
enum class Face { FRONT, BACK }

/**
 * The icons a double-faced card prints in the circle in each face's title bar, by their slugs: a pair for the front and
 * the back. [TRIANGLES] is what transforming cards print now; the others are older sets' and special ones'. [MODAL]
 * makes the card a modal one, on its own frames: either face can be cast, and each shows the other in a tab at its foot.
 */
object FaceIcons {
    const val TRIANGLES = "triangles"
    const val SUN_MOON = "sun-moon"
    const val MOON_ELDRAZI = "moon-eldrazi"
    const val COMPASS_LAND = "compass-land"
    const val SPARK = "spark"
    const val FAN = "fan"
    const val MODAL = "modal"

    /** The slugs, in the order the editor offers them. */
    val ALL = listOf(TRIANGLES, SUN_MOON, MOON_ELDRAZI, COMPASS_LAND, SPARK, FAN, MODAL)

    /** [card]'s icons: the ones its design picks, or the triangles. */
    fun of(card: MtgCard): String = card.design.faceIcons?.takeIf { it in ALL } ?: TRIANGLES

    /** Whether [card] (the whole card, front first) is a modal double-faced card. */
    fun isModal(card: MtgCard): Boolean = card.back != null && of(card) == MODAL
}

/**
 * An adventure: the second spell an adventurer can be cast as, printed on the left page of its text box with its own
 * [name], [cost] (in symbols, as the card's), [type] line and [rules].
 */
@Serializable
data class Adventure(val name: String = "", val cost: String = "", val type: String = "", val rules: String = "") {
    val isBlank: Boolean get() = name.isBlank() && cost.isBlank() && type.isBlank() && rules.isBlank()
}

/**
 * Which frame the card is drawn on: a [frame] family (the modern frame, `m15`, since 2015, the 2003 frame, `eighth`,
 * first printed in Eighth Edition, the 1997 frame, `seventh`, from Mirage to Seventh Edition, or the 1993 frame,
 * `original`, the first sets' own), its [style] (regular,
 * extended art, borderless…), and the [colors] it's painted in. Each is a slug from the design catalogue, so new designs
 * need no new code. [colors] null paints the frame the way the card's cost (or a land's rules) says, as real cards are.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class Design(
    @EncodeDefault val frame: String = DEFAULT_FRAME,
    /**
     * The frame's style: [DEFAULT_STYLE], or [STYLE_INVERTED], the dark text box with white words some promos print (on
     * the modern frame's normal cards).
     */
    @EncodeDefault val style: String = DEFAULT_STYLE,
    /**
     * The frame's colours, as WUBRG letters (`WU`), or null for the card's own, worked out from its cost (a land's from
     * the mana it makes). Empty is colourless.
     */
    @EncodeDefault val colors: String? = null,
    /** Two colours drawn split down the middle (hybrid) rather than gold: null for the card's own (hybrid symbols in its cost). */
    val hybrid: Boolean? = null,
    /**
     * The legendary crown: null for the card's own (its type line says Legendary; on the 2003 frame, which most legends
     * printed without one, none).
     */
    val legendary: Boolean? = null,
    /** The enchantment starfield (Nyx): null for the card's own (an enchantment creature or artifact). */
    val enchantment: Boolean? = null,
    /** The snow frame: null for the card's own (its type line says Snow). */
    val snow: Boolean? = null,
    /**
     * How the card's text is laid out on the frame, a [CardLayouts] slug: null for the card's own (a planeswalker's
     * abilities for a Planeswalker type line), or any other to force it.
     */
    val layout: String? = null,
    /** A double-faced card's face icons, a [FaceIcons] slug: null for the triangles most cards print. */
    val faceIcons: String? = null,
) {
    companion object {
        const val DEFAULT_FRAME = "m15"

        /**
         * The 2003 frame, from Eighth Edition until the modern frame: normal cards only (other layouts keep their modern
         * frames), with no holo stamp and, unless [legendary] asks for one, no legend crown.
         */
        const val FRAME_2003 = "eighth"

        /**
         * The 1997 frame, from Mirage until Eighth Edition: normal cards only, as the 2003 frame, with the name, type line
         * and power/toughness in white on the frame itself, and no crown, stamp or power/toughness box.
         */
        const val FRAME_1997 = "seventh"

        /**
         * The 1993 frame, the first sets' (Alpha to Unlimited, in black borders): normal cards only, with the name, type
         * line and power/toughness in grey on the frame, the old painted mana symbols, a large rules text, the artist at
         * the bottom left, and no legal line, number, crown, stamp or power/toughness box.
         */
        const val FRAME_1993 = "original"

        /** The frames from before the modern one, which only normal cards with one face are drawn on. */
        val OLDER_FRAMES = setOf(FRAME_2003, FRAME_1997, FRAME_1993)
        const val DEFAULT_STYLE = "regular"
        const val STYLE_INVERTED = "inverted"
    }
}

/**
 * The small print along the bottom and the set symbol: the [set] code, [number] and [rarity], the [language] and the
 * [artist]; and the day the card was [released], which prints change with.
 */
@Serializable
data class CardInfo(
    /** The set's code: `DSK`. It picks the set symbol and is printed in the collector line. */
    val set: String = "",
    /** The collector number as printed: `0123` or `123/274`. */
    val number: String = "",
    val rarity: Rarity = Rarity.COMMON,
    /**
     * What the collector line prints where the rarity letter goes: null for [rarity]'s letter, blank for nothing, or
     * words of its own, as promos print `Promo Pack`. The rarity still colours the set symbol.
     */
    val rarityText: String? = null,
    val language: String = "EN",
    val artist: String = "",
    /**
     * The day the printed card came out (`2024-11-15`), as an import gives it, so it's drawn with that print's colours;
     * null for a card of today, as a new design is.
     */
    val released: String? = null,
)

@Serializable
enum class Rarity(val letter: String, val displayName: String) {
    @SerialName("common")
    COMMON("C", "Common"),

    @SerialName("uncommon")
    UNCOMMON("U", "Uncommon"),

    @SerialName("rare")
    RARE("R", "Rare"),

    @SerialName("mythic")
    MYTHIC("M", "Mythic rare"),

    @SerialName("special")
    SPECIAL("S", "Special"),

    @SerialName("land")
    LAND("L", "Basic land"),
    ;

    /** The rarity's set symbol file suffix, as the set symbol files are named (`dsk-m.svg`). */
    val symbolSuffix: String
        get() = when (this) {
            COMMON, LAND -> "c"
            UNCOMMON -> "u"
            RARE -> "r"
            MYTHIC -> "m"
            SPECIAL -> "s"
        }
}

/**
 * A picture on the card: an image file, placed over the card. [source] is a path (relative to the card file when it's
 * near it) or a web address. Where it sits: [x] and [y] move its centre from the art box's centre, as fractions of the
 * card's width and height; [scale] 1 covers the art box.
 */
@Serializable
data class ArtLayer(
    val source: String,
    val placement: ArtPlacement = ArtPlacement.BEHIND_FRAME,
    val x: Double = 0.0,
    val y: Double = 0.0,
    val scale: Double = 1.0,
    val rotation: Double = 0.0,
    val mirrored: Boolean = false,
    val opacity: Double = 1.0,
    /** A hue turn, in degrees. */
    val hue: Double = 0.0,
    /** Multipliers: 1 leaves the picture as it is. */
    val saturation: Double = 1.0,
    val brightness: Double = 1.0,
    val contrast: Double = 1.0,
    /** A blur radius, in card pixels. */
    val blur: Double = 0.0,
    /** Paints the picture in one hue ([hue], [saturation]) keeping its light and dark. */
    val colorize: Boolean = false,
    /** Draws the picture in greys. */
    val grayscale: Boolean = false,
    /**
     * The print layers this picture goes on, `[White]` for one printed in white ink only; null for the artwork's
     * ([MtgCard.layers] under `art`, Color unless changed).
     */
    val layers: List<String>? = null,
    /** On a split card, the picture is the right half's (the second spell's) rather than the left's. */
    val rightHalf: Boolean = false,
    /**
     * On a split card, the picture holds both halves' pictures side by side (the left half's first), as an imported
     * split card's does, and this layer shows the one for its half.
     */
    val bothHalves: Boolean = false,
    /** Left out of the preview and every export. */
    val hidden: Boolean = false,
)

/** Where a picture sits in the card's stack, bottom to top. */
@Serializable
enum class ArtPlacement(val displayName: String, val detail: String) {
    @SerialName("behind-frame")
    BEHIND_FRAME("Under the frame", "Seen through the art box, as on most cards"),

    /** Over the black border and the coloured frame around the art, under the title, type and rules boxes. */
    @SerialName("above-border")
    ABOVE_BORDER("Over the border", "Under the boxes and the text, for full-art cards"),

    @SerialName("above-frame")
    ABOVE_FRAME("Over the frame", "Over the boxes too, under the text"),

    @SerialName("above-text")
    ABOVE_TEXT("Over everything", "Over the text as well"),
}

/**
 * What real cards never change, kept out of the way. Every value is null (or its default) for the design's own, which
 * is right for nearly every card.
 */
@Serializable
data class Misc(
    /** The frame's pieces by their own colour letters, over what [Design.colors] makes them. */
    val pieces: FramePieces = FramePieces(),
    /** The set symbol: null for the set's own, `none`, another set's code, or a picture. */
    val setSymbol: String? = null,
    /** A watermark behind the rules text: null or `none` for none, a set's code, or a picture. */
    val watermark: String? = null,
    /** The watermark's strength, 0 to 1. */
    val watermarkOpacity: Double = 0.4,
    /** The colour indicator dot before the type line, as WUBRG letters; null for none. */
    val colorIndicator: String? = null,
    /** The security stamp at the bottom: null for the design's own (rares and mythics), `none`, `oval` or `triangle`. */
    val stamp: String? = null,
    /** Sets reminder text (in brackets) in italics, as printed cards do. */
    val italicReminders: Boolean = true,
    /** Leaves reminder text (in brackets) out. */
    val hideReminders: Boolean = false,
    /** Draws the bar between the rules and the flavour text. */
    val flavorBar: Boolean = true,
    /**
     * Shows a basic land's big mana symbol in its rules box, in place of its mana ability's reminder text, as printed
     * basic lands do. Only a basic land with no other text shows it, on the modern frame.
     */
    val landSymbol: Boolean = true,
    /** Makes the rules text bigger or smaller than the design's, in card pixels; it still shrinks to fit its box. */
    val rulesSizeOffset: Double = 0.0,
    /** Words over the artist's brush in the collector line, as promos print `Promo Pack`. */
    val note: String = "",
    /** The wording every card of a design prints the same way. */
    val labels: Labels = Labels(),
    /** A modal double-faced card's tab at the foot of this face, which tells what's on the other face. */
    val flipside: Flipside = Flipside(),
    /** Leaves the frame out, for artwork that brings its own. */
    val hideFrame: Boolean = false,
    /** Squares the card's corners instead of rounding them, for printing with bleed. */
    val squareCorners: Boolean = false,
    /** A colour behind everything, `#RRGGBB` or `#RRGGBBAA`; none (see-through) when null. */
    val background: String? = null,
    /** Text colours, outlines and shadows by part ([TextStyles.PARTS]), and `all` for every text. */
    val textStyles: Map<String, TextStyle> = emptyMap(),
) {
    val isDefault: Boolean get() = this == Misc()
}

/**
 * The colour letters of each piece of the frame, over the ones the card's colours make: each null is the card's own.
 * A letter is a colour (`W`, `U`, `B`, `R`, `G`), `M` gold, `A` artifact, `C` colourless, `L` land or `V` vehicle,
 * and two of them (`WU`) split the piece down the middle.
 */
@Serializable
data class FramePieces(
    val frame: String? = null,
    val title: String? = null,
    val rules: String? = null,
    val pinline: String? = null,
    val pt: String? = null,
    val crown: String? = null,
) {
    val isDefault: Boolean get() = this == FramePieces()
}

/**
 * The words a design prints the same on every card. Each is null for the design's own wording, which is right for
 * nearly every card.
 */
@Serializable
data class Labels(
    /** The legal line at the bottom: the frame's own ([legalOf]) when null; [YEAR] stands for this year. */
    val legal: String? = null,
    /**
     * A licence line over the legal line, where Universes Beyond cards print their owner's copyright (`©2025 Viacom.`);
     * empty for none. [YEAR] stands for this year.
     */
    val licence: String = "",
) {
    val isDefault: Boolean get() = this == Labels()

    companion object {
        const val YEAR = "[year]"
        const val DEFAULT_LEGAL = "™ & © [year] Wizards of the Coast"

        /** The older frames' legal line (the 2003 and 1997 frames'), which the collector number follows. */
        const val OLDER_LEGAL = "™ & © [year] Wizards of the Coast, Inc."

        /** The 2003 frame's legal line from 2009 on, when the company had become an LLC. */
        const val OLDER_LEGAL_LLC = "™ & © [year] Wizards of the Coast LLC"

        /** The legal line the frame family [frame] prints when the card doesn't say: none on the 1993 frame. */
        fun legalOf(frame: String): String = when (frame) {
            Design.FRAME_1993 -> ""
            in Design.OLDER_FRAMES -> OLDER_LEGAL
            else -> DEFAULT_LEGAL
        }
    }
}

/**
 * The tab at the foot of a modal double-faced card's face, which tells what's on the other face: [type] at its left (the
 * other face's power/toughness and card type, `8/8 Creature`) and [text] at its right (its mana cost, or a land's mana
 * ability). Each null is the other face's own.
 */
@Serializable
data class Flipside(val type: String? = null, val text: String? = null) {
    val isDefault: Boolean get() = this == Flipside()

    companion object {
        /** What the tab says of [other] at its left: its power/toughness, then its card types without supertypes. */
        fun typeOf(other: MtgCard): String {
            val types = TypeLine.tidy(other.type).substringBefore(" — ").split(' ')
                .filter { it.isNotBlank() && it.lowercase() !in SUPERTYPES }
            return (listOf(other.pt.trim()).filter { it.isNotEmpty() } + types).joinToString(" ")
        }

        /** What the tab says of [other] at its right: its mana cost, or for a land without one, its mana ability. */
        fun textOf(other: MtgCard): String {
            if (other.cost.isNotBlank() || !TypeLine.isLand(other.type)) return other.cost.trim()
            return other.rules.lines().map { it.trim() }.firstOrNull { MANA_ABILITY.containsMatchIn(it) }.orEmpty()
        }

        private val SUPERTYPES = setOf("legendary", "basic", "snow", "world", "ongoing", "elite", "host")
        private val MANA_ABILITY = Regex("""^(\[(t|tap)]|\{T}):\s*Add\b""", RegexOption.IGNORE_CASE)
    }
}

/** A text's colour, outline and shadow, overriding the design's. Each null keeps the design's own. */
@Serializable
data class TextStyle(
    /** `#RRGGBB` or `#RRGGBBAA`. */
    val color: String? = null,
    /** True draws an outline, false removes the design's. */
    val outline: Boolean? = null,
    val outlineColor: String? = null,
    /** True draws a shadow, false removes the design's. */
    val shadow: Boolean? = null,
    val shadowColor: String? = null,
) {
    val isEmpty: Boolean get() = this == TextStyle()
}

/** The parts of a card whose text styles can be changed, by the keys [Misc.textStyles] uses. */
object TextStyles {
    const val ALL = "all"

    /** Every part of the card, with the name the editor shows. */
    val PARTS: Map<String, String> =
        linkedMapOf(
            "name" to "Name",
            "cost" to "Mana cost",
            "type" to "Type line",
            "rules" to "Rules text",
            "flavor" to "Flavour text",
            "pt" to "Power/toughness",
            "flipside" to "Other face's tab",
            "info" to "Collector line",
        )
}
