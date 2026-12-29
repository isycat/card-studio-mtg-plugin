package com.isycat.cardstudio.mtg.render.frame

/**
 * The pictures no real card has, which a card can still ask for (a colourless frame with Nyx stars, a vehicle's crown):
 * each is drawn with the nearest one there is, so a card is never without a part of its frame.
 */
object NearestFrames {
    private class Nearest(val src: String, val name: String)

    private const val M15 = "img/frames/m15/"
    private const val EIGHTH = "img/frames/8th/"

    private val NEAREST: Map<String, Nearest> = buildMap {
        for (letter in listOf("c", "v")) {
            put("${M15}new/nyx/$letter.png", Nearest("${M15}new/nyx/a.png", "the artifact frame with Nyx stars"))
            put("${M15}new/snow/$letter.png", Nearest("${M15}new/snow/a.png", "the artifact snow frame"))
        }
        val crown = "the artifact crown"
        for (letter in listOf("c", "l", "v")) {
            put("${M15}innerCrowns/new/nyx/$letter.png", Nearest("${M15}innerCrowns/new/nyx/a.png", crown))
        }
        put("${M15}crowns/new/v.png", Nearest("${M15}crowns/new/a.png", crown))
        put("${EIGHTH}crowns/v.png", Nearest("${EIGHTH}crowns/a.png", crown))
        put("${EIGHTH}crowns/inner/nyx/v.png", Nearest("${EIGHTH}crowns/inner/nyx/a.png", crown))
        put("${M15}regular/m15PTL.png", Nearest("${M15}regular/m15PTC.png", "the colourless power and toughness box"))
    }

    /** The pictures the nearest frames are drawn with. */
    internal val pictures: Set<String> = NEAREST.values.mapTo(HashSet()) { it.src }

    /** [layers], each with a picture there is. */
    fun of(layers: List<FrameLayer>): List<FrameLayer> =
        layers.map { layer -> NEAREST[layer.src]?.let { layer.copy(src = it.src) } ?: layer }

    /** What [of] draws [layers] with that they did not ask for, in words; null when they are as asked. */
    fun borrowed(layers: List<FrameLayer>): String? =
        layers.mapNotNull { NEAREST[it.src]?.name }.distinct().takeIf { it.isNotEmpty() }?.joinToString(" and ")
}
