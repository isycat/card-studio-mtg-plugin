package com.isycat.cardstudio.mtg.render

import com.isycat.cardstudio.mtg.model.Adventure
import com.isycat.cardstudio.mtg.model.CardCodec
import com.isycat.cardstudio.mtg.model.Design
import com.isycat.cardstudio.mtg.model.Face
import com.isycat.cardstudio.mtg.model.FramePieces
import com.isycat.cardstudio.mtg.model.MtgCard
import com.isycat.cardstudio.mtg.model.importers.CardImporters
import com.isycat.cardstudio.mtg.render.frame.ColorIndicator
import com.isycat.cardstudio.mtg.render.frame.FrameLayer
import java.io.File

/**
 * Every frame a card can be drawn with, as the frame picker sets them: each seed card (the sample and verify cards, and
 * a few made here for each kind of type line) on every frame and style, in every mix of colours, gold or split, with
 * and without the crown, the starfield and snow, each holo stamp, each piece in each letter the picker offers, printed
 * before and after the grades change; and every colour indicator. Each frame is its layers (top first) and the grades'
 * era it's drawn in ([FrameGrades.eraOf]).
 */
object FrameCombinations {
    data class Frame(val layers: List<FrameLayer>, val era: String)

    /** The seed cards: those under [dirs] (`.mtgcard`, and `.json` the importers read), and one for each type line here. */
    fun seeds(dirs: List<File>): List<MtgCard> {
        val files = dirs.filter { it.isDirectory }.flatMap { dir ->
            dir.walk().filter { it.isFile && (it.extension == "mtgcard" || it.extension == "json") }.sortedBy { it.path }.toList()
        }
        val read = files.mapNotNull { f ->
            runCatching {
                if (f.extension ==
                    "json"
                ) {
                    CardImporters.import(f.readText()).card
                } else {
                    CardCodec.decode(f.readText())
                }
            }.getOrNull()
        }
        val made = TYPES.flatMap { type -> listOf(MtgCard(type = type), MtgCard(type = type, pt = "2/2")) }
        return read + made
    }

    /** Every frame the [seeds] can be drawn with ([FrameCombinations]). */
    fun frames(seeds: List<MtgCard>, grades: FrameGrades = FrameGrades.BUNDLED): Set<Frame> {
        val frames = Frames(CardRenderer(AssetPack(emptyList()), grades), ERAS.associateWith(grades::eraOf))
        val designed = seeds.distinctBy(::shapeOf).parallelStream().map(frames::designed).toList()
        // Two spells and rooms take each half's colour from its own cost.
        val halves = (
            TWO_SPELLS + seeds.filter {
                it.adventure != null
            }
            ).distinctBy(::shapeOf).parallelStream().map(frames::halves).toList()
        val indicators = COLORS.filterNotNull().flatMap { c -> frames.eras.values.map { Frame(ColorIndicator.layers(c), it) } }
        return (designed.flatten() + halves.flatten() + indicators).filter { it.layers.isNotEmpty() }.toSet()
    }

    // The frames of the cards made from a seed, on each face, printed before and after the grades change.
    private class Frames(private val renderer: CardRenderer, val eras: Map<String?, String>) {
        // Every design, holo stamp and piece letter on [seed].
        fun designed(seed: MtgCard): Set<Frame> {
            val out = HashSet<Frame>()
            for (design in designs()) for (stamp in STAMPS) add(out, seed.designed(design).stamped(stamp))
            // Pieces are letters, so gold or split doesn't matter; the starfield and snow are tried one at a time.
            for (design in designs(PIECE_COLORS, listOf(false), PIECE_STYLES)) {
                for (letter in LETTERS) PIECES.forEach { piece -> add(out, seed.designed(design).withPieces(piece(letter))) }
            }
            return out
        }

        // [seed] with every pair of costs on its two halves, in the card's own colours.
        fun halves(seed: MtgCard): Set<Frame> {
            val out = HashSet<Frame>()
            val looks = STYLES.flatMap { style -> FLAGS.flatMap { legendary -> STAMPS.map { Triple(style, legendary, it) } } }
            for ((left, right) in COSTS.flatMap { l -> COSTS.map { l to it } }) {
                val costed = seed.copy(cost = left, adventure = seed.adventure?.copy(cost = right))
                looks.forEach { (style, legendary, stamp) ->
                    add(out, costed.designed { it.copy(style = style, colors = null, hybrid = null, legendary = legendary) }.stamped(stamp))
                }
            }
            return out
        }
        private fun add(out: MutableSet<Frame>, card: MtgCard) {
            val faces = if (card.back != null) Face.entries else listOf(Face.FRONT)
            for ((released, era) in eras) {
                val dated = card.copy(info = card.info.copy(released = released))
                for (face in faces) out += Frame(renderer.frameLayers(dated, face), era)
            }
        }
    }

    // The design changes tried on each seed: frame, style, colours, gold or split, crown, starfield and snow.
    private fun designs(
        colors: List<String?> = COLORS,
        hybrids: List<Boolean> = HYBRID,
        starfieldAndSnow: List<Pair<Boolean, Boolean>> = FLAGS.flatMap { e -> FLAGS.map { e to it } },
    ): Sequence<(Design) -> Design> = sequence {
        for (frame in FRAMES) {
            for (style in STYLES) {
                for (c in colors) {
                    for (hybrid in hybrids) {
                        for (legendary in FLAGS) {
                            for ((enchantment, snow) in starfieldAndSnow) {
                                yield { d: Design ->
                                    d.copy(
                                        frame = frame,
                                        style = style,
                                        colors = c,
                                        hybrid = hybrid,
                                        legendary = legendary,
                                        enchantment = enchantment,
                                        snow = snow,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // A card with [change] made to its design, on both faces.
    private fun MtgCard.designed(change: (Design) -> Design): MtgCard =
        copy(design = change(design), back = back?.let { it.copy(design = change(it.design)) })

    private fun MtgCard.stamped(stamp: String?): MtgCard =
        copy(misc = misc.copy(stamp = stamp), back = back?.let { it.copy(misc = it.misc.copy(stamp = stamp)) })

    private fun MtgCard.withPieces(pieces: FramePieces): MtgCard =
        copy(misc = misc.copy(pieces = pieces), back = back?.let { it.copy(misc = it.misc.copy(pieces = pieces)) })

    // What decides a seed's frames apart from its design: cards alike in these have the same frames.
    private fun shapeOf(card: MtgCard): List<Any?> = listOf(
        card.type, card.pt.isNotBlank(), card.loyalty.isNotBlank(), card.rules, card.adventure?.type, card.adventure?.cost,
        card.cost, card.misc.colorIndicator, card.design.layout, card.design.faceIcons, card.info.rarity,
        card.back?.let(::shapeOf),
    )

    private val FRAMES = listOf(Design.DEFAULT_FRAME) + Design.OLDER_FRAMES
    private val STYLES = listOf(Design.DEFAULT_STYLE, Design.STYLE_INVERTED)
    private const val WUBRG = "WUBRG"
    private val COLORS: List<String?> =
        listOf<String?>(null) + (0 until (1 shl WUBRG.length)).map { bits -> WUBRG.filterIndexed { i, _ -> bits and (1 shl i) != 0 } }
    private val PIECE_COLORS = listOf(null, "", "W", "WU", "WUB")
    private val HYBRID = listOf(false, true)
    private val FLAGS = listOf(false, true)
    private val PIECE_STYLES = listOf(false to false, true to false, false to true)
    private val STAMPS = listOf(null, "none", "oval", "triangle")
    private val ERAS = listOf(null, "2020-01-01")
    private val LETTERS = listOf("W", "U", "B", "R", "G", "M", "A", "C", "L", "V", "WL", "UL", "BL", "RL", "GL", "ML")
    private val PIECES = listOf<(String) -> FramePieces>(
        { FramePieces(frame = it) },
        { FramePieces(title = it) },
        { FramePieces(rules = it) },
        { FramePieces(pinline = it) },
        { FramePieces(pt = it) },
        { FramePieces(crown = it) },
    )
    private val COSTS = listOf("", "{2}") + WUBRG.map { "{$it}" } + listOf("WU", "UB", "BR", "RG", "GW", "WB", "UR", "BG", "RW", "GU")
        .flatMap { listOf("{${it[0]}}{${it[1]}}", "{${it[0]}/${it[1]}}") }
    private const val FUSE = "Fuse (You may cast one or both halves of this card from your hand.)"
    private val TWO_SPELLS = listOf(
        MtgCard(type = "Instant", adventure = Adventure(type = "Sorcery")),
        MtgCard(type = "Instant", rules = FUSE, adventure = Adventure(type = "Instant", rules = FUSE)),
        MtgCard(type = "Sorcery", adventure = Adventure(type = "Sorcery", rules = "Aftermath (Cast this spell only from your graveyard.)")),
        MtgCard(type = "Creature — Elf", pt = "2/2", adventure = Adventure(type = "Instant — Adventure")),
        MtgCard(type = "Creature — Elf", pt = "2/2", adventure = Adventure(type = "Sorcery — Omen")),
        MtgCard(type = "Creature — Elf", pt = "2/2", rules = "This creature enters prepared.", adventure = Adventure(type = "Sorcery")),
        MtgCard(type = "Enchantment — Room", adventure = Adventure(type = "Enchantment — Room")),
    )
    private val TYPES = listOf(
        "Creature — Elf", "Legendary Creature — Elf", "Artifact", "Artifact Creature — Golem", "Artifact — Vehicle",
        "Land", "Legendary Land", "Snow Land", "Enchantment Creature — Spirit", "Enchantment", "Instant", "Sorcery",
        "Legendary Planeswalker — Jace", "Enchantment — Saga", "Battle — Siege", "Snow Creature — Yeti",
    )
}
