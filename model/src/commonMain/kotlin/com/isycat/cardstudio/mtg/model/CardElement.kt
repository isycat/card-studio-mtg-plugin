package com.isycat.cardstudio.mtg.model

/**
 * The parts of a card that are drawn, picked in the preview and printed on layers. Each goes on its [defaultTags]
 * unless the card says otherwise ([MtgCard.layers]). The tags are cardSTUDIO's layer tags: every element with a tag
 * lands on that tag's image, so "White" is the white-ink layer and "Color" the colour print.
 *
 * The defaults put every text (the name, mana cost, type line, rules and flavour text, power/toughness, loyalty, a
 * modal card's tab and the collector line) and the set symbol on both layers, so they print bright over the white ink; the rest is colour
 * only. Black text is the exception the renderer makes: black ink needs no white under it, so it's on Color alone,
 * with white under just its symbols. A picture can go on its own layers ([ArtLayer.layers]).
 */
enum class CardElement(val id: String, val displayName: String, val defaultTags: List<String>) {
    BACKGROUND("background", "Background", COLOR_ONLY),
    ART("art", "Artwork", COLOR_ONLY),
    FRAME("frame", "Frame", COLOR_ONLY),
    NAME("name", "Name", WHITE_AND_COLOR),
    COST("cost", "Mana cost", WHITE_AND_COLOR),
    TYPE("type", "Type line", WHITE_AND_COLOR),
    COLOR_INDICATOR("color-indicator", "Colour indicator", COLOR_ONLY),
    SET("set", "Set symbol", WHITE_AND_COLOR),
    WATERMARK("watermark", "Watermark", COLOR_ONLY),
    RULES("rules", "Rules text", WHITE_AND_COLOR),
    FLAVOR("flavor", "Flavour text", WHITE_AND_COLOR),
    PT("pt", "Power/toughness", WHITE_AND_COLOR),
    LOYALTY("loyalty", "Loyalty", WHITE_AND_COLOR),
    FLIPSIDE("flipside", "Other face's tab", WHITE_AND_COLOR),
    INFO("info", "Collector line", WHITE_AND_COLOR),
    ;

    companion object {
        fun of(id: String): CardElement? = entries.firstOrNull { it.id == id }
    }
}

/** cardSTUDIO's built-in layer tag names, as the sheet shows them. */
object LayerTags {
    const val COLOR = "Color"
    const val WHITE = "White"
}

private val COLOR_ONLY = listOf(LayerTags.COLOR)
private val WHITE_AND_COLOR = listOf(LayerTags.WHITE, LayerTags.COLOR)
