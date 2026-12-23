package com.isycat.cardstudio.mtg.model

import com.isycat.cardstudio.kit.text.MarkupToken

/**
 * One symbol card text can show: its [name] as a token writes it (`[white]`, `[2/blue]`, `[tap]`), its code in the
 * Oracle's own notation ([oracle], `W`, `2/U`, `T`), the name the editor shows, the picture it's drawn from ([file], a
 * mana symbol picture's name), the colours it gives a card's frame, its [width] relative to an ordinary symbol
 * (hybrids print a little larger), and how big its picture is drawn in that space ([scale]: a pawprint prints smaller).
 */
data class ManaSymbol(
    val name: String,
    val oracle: String,
    val displayName: String,
    val file: String,
    val group: SymbolGroup,
    val colors: String = "",
    val width: Float = 1f,
    val height: Float = 1f,
    val scale: Float = 1f,
) {
    /** The token that writes it: `[2/blue]`. */
    val token: String get() = "[$name]"
}

/** How the symbol menu groups the symbols. */
enum class SymbolGroup(val displayName: String) {
    MANA("Mana"),
    GENERIC("Generic mana"),
    HYBRID("Hybrid mana"),
    PHYREXIAN("Phyrexian mana"),
    ACTIONS("Tap, untap and others"),
}

/**
 * Every symbol the cards know, and what a cost's symbols say about its colours.
 *
 * A token names its symbol in words: `[white]`, `[colorless]`, `[2/white]`, `[white/blue]`, `[phyrexian white]`,
 * `[tap]`. The parts of a hybrid can come in either order, a name can be shortened as long as it's still clear
 * (`[blu]`, `[grn]`, `[phy white]`), and the Oracle's letters work too (`[W]`, `[w/u]`, `[T]`), as does the run-together
 * spelling (`[wu]`), so text copied from elsewhere draws; the editor writes the full words.
 */
object ManaSymbols {
    private const val HYBRID_SIZE = 1.2f

    /** The biggest generic number with a symbol of its own. */
    private const val GENERIC_MAX = 20

    /** A pawprint prints about 0.7 the size of an ordinary symbol, in an ordinary symbol's space. */
    private const val PAWPRINT_SCALE = 0.69f

    /** The fewest letters an abbreviation by a name's letters in order (`grn`) takes. */
    private const val SKELETON_MIN = 3

    const val WUBRG = "WUBRG"

    /** The five colours: their letter, and their name as tokens and the editor write it. */
    val COLORS: List<Pair<Char, String>> = listOf('W' to "white", 'U' to "blue", 'B' to "black", 'R' to "red", 'G' to "green")

    /** [color]'s name (`white`), or the letter itself when it's no colour. */
    fun nameOf(color: Char): String = COLORS.firstOrNull { it.first == color }?.second ?: "$color"

    /** The ten two-colour pairs, in the order (and the colour order) the Oracle writes their hybrid symbols. */
    val HYBRID_PAIRS: List<String> = listOf("WU", "UB", "BR", "RG", "GW", "WB", "UR", "BG", "RW", "GU")

    val ALL: List<ManaSymbol> =
        buildList {
            fun add(
                name: String,
                oracle: String,
                display: String,
                file: String,
                group: SymbolGroup,
                colors: String = "",
                w: Float = 1f,
                h: Float = 1f,
                scale: Float = 1f,
            ) {
                add(ManaSymbol(name, oracle, display, file, group, colors, w, h, scale))
            }
            fun title(s: String) = s.replaceFirstChar { it.uppercase() }
            COLORS.forEach { (c, name) -> add(name, "$c", title(name), c.lowercase(), SymbolGroup.MANA, "$c") }
            add("colorless", "C", "Colorless", "c", SymbolGroup.MANA)
            add("snow", "S", "Snow", "s", SymbolGroup.MANA)
            for (n in 0..GENERIC_MAX) add("$n", "$n", "$n generic", "$n", SymbolGroup.GENERIC)
            add("X", "X", "X", "x", SymbolGroup.GENERIC)
            add("Y", "Y", "Y", "y", SymbolGroup.GENERIC)
            add("Z", "Z", "Z", "z", SymbolGroup.GENERIC)
            add("half", "½", "Half", "half", SymbolGroup.GENERIC)
            add("infinity", "∞", "Infinity", "inf", SymbolGroup.GENERIC)
            HYBRID_PAIRS.forEach { pair ->
                val (a, b) = nameOf(pair[0]) to nameOf(pair[1])
                add(
                    "$a/$b",
                    "${pair[0]}/${pair[1]}",
                    "${title(a)}/$b hybrid",
                    pair.lowercase(),
                    SymbolGroup.HYBRID,
                    pair,
                    HYBRID_SIZE,
                    HYBRID_SIZE,
                )
            }
            COLORS.forEach { (c, name) ->
                add("2/$name", "2/$c", "Two or $name", "2${c.lowercase()}", SymbolGroup.HYBRID, "$c", HYBRID_SIZE, HYBRID_SIZE)
            }
            COLORS.forEach { (c, name) ->
                add(
                    "colorless/$name",
                    "C/$c",
                    "Colorless or $name",
                    "c${c.lowercase()}",
                    SymbolGroup.HYBRID,
                    "$c",
                    HYBRID_SIZE,
                    HYBRID_SIZE,
                )
            }
            COLORS.forEach { (c, name) ->
                add(
                    "phyrexian $name",
                    "$c/P",
                    "Phyrexian $name",
                    "${c.lowercase()}p",
                    SymbolGroup.PHYREXIAN,
                    "$c",
                    HYBRID_SIZE,
                    HYBRID_SIZE,
                )
            }
            HYBRID_PAIRS.forEach { pair ->
                val (a, b) = nameOf(pair[0]) to nameOf(pair[1])
                add(
                    "phyrexian $a/$b",
                    "${pair[0]}/${pair[1]}/P",
                    "Phyrexian $a/$b",
                    "${pair.lowercase()}p",
                    SymbolGroup.PHYREXIAN,
                    pair,
                    HYBRID_SIZE,
                    HYBRID_SIZE,
                )
            }
            add("tap", "T", "Tap", "t", SymbolGroup.ACTIONS)
            add("untap", "Q", "Untap", "untap", SymbolGroup.ACTIONS)
            add("energy", "E", "Energy", "e", SymbolGroup.ACTIONS)
            add("acorn", "A", "Acorn", "a", SymbolGroup.ACTIONS)
            // The Oracle's {P} on its own is a pawprint (an older `[phyrexian]` token drew it too).
            add("pawprint", "P", "Pawprint", "p", SymbolGroup.ACTIONS, scale = PAWPRINT_SCALE)
            add("ticket", "TK", "Ticket", "tk", SymbolGroup.ACTIONS, w = 0.8f)
            add("planeswalker", "PW", "Planeswalker", "planeswalker", SymbolGroup.ACTIONS, w = 0.6f, h = 1.2f)
            add("chaos", "CHAOS", "Chaos", "chaos", SymbolGroup.ACTIONS, w = 1.2f)
        }

    /** What each word or letter of a token stands for: a colour, a number, or a whole symbol's Oracle code. */
    private val PARTS: Map<String, String> =
        buildMap {
            COLORS.forEach { (c, name) ->
                put(name, "$c")
                put("$c".lowercase(), "$c")
            }
            putAll(
                mapOf(
                    "colorless" to "C", "colourless" to "C", "c" to "C", "snow" to "S", "s" to "S",
                    "phyrexian" to "P", "p" to "P", "pawprint" to "P", "paw" to "P", "x" to "X", "y" to "Y", "z" to "Z",
                    "half" to "½", "½" to "½", "infinity" to "∞", "inf" to "∞", "∞" to "∞",
                    "tap" to "T", "t" to "T", "untap" to "Q", "q" to "Q", "energy" to "E", "e" to "E",
                    "acorn" to "A", "a" to "A", "ticket" to "TK", "tk" to "TK", "planeswalker" to "PW", "pw" to "PW",
                    "chaos" to "CHAOS",
                ),
            )
            for (n in 0..GENERIC_MAX) put("$n", "$n")
        }

    // A symbol's parts in any order: `W/U` and `U/W` are the same symbol.
    private fun key(parts: List<String>): String = parts.sorted().joinToString("+")

    private val byKey: Map<String, ManaSymbol> = ALL.associateBy { key(it.oracle.split('/')) }

    private val WHITESPACE = Regex("\\s+")

    /**
     * The symbol a token's [name] writes, however it's spelled, cased or ordered (`white/blue`, `blue/white`, `W/U`,
     * `wu`), or null when it's no symbol.
     */
    fun of(name: String): ManaSymbol? {
        val clean = name.trim().lowercase().removePrefix("mana:").replace(WHITESPACE, " ")
        if (clean.isEmpty()) return null
        val words = clean.split('/', ' ').filter { it.isNotEmpty() }
        val parts = words.map { PARTS[it] ?: abbreviated(it) ?: lettersOf(it) ?: return null }.flatMap { it.split('/') }
        return byKey[key(parts)]
    }

    /** The words a token can abbreviate: the colours' and symbols' names. */
    private val NAMES: List<String> = PARTS.keys.filter { it.length > 2 && it.all(Char::isLetter) }

    /**
     * The part [word] abbreviates, when it's short for exactly one name: its start (`blu`, `wh`, `phy`), or its letters
     * in order from the first (`grn`, `blk`, `wht`). `bl` could be blue or black, so it's neither.
     */
    private fun abbreviated(word: String): String? {
        if (word.length < 2 || !word.all(Char::isLetter)) return null
        val starts = NAMES.filter { it.startsWith(word) }.map { PARTS.getValue(it) }.distinct()
        if (starts.size == 1) return starts.single()
        if (starts.size > 1 || word.length < SKELETON_MIN) return null
        val skeletons = NAMES.filter { it[0] == word[0] && isSubsequence(word, it) }.map { PARTS.getValue(it) }.distinct()
        return skeletons.singleOrNull()
    }

    private fun isSubsequence(short: String, long: String): Boolean {
        var i = 0
        for (c in long) if (i < short.length && short[i] == c) i++
        return i == short.length
    }

    // A hybrid's letters run together: `wu`, `2w`, `wup`.
    private fun lettersOf(word: String): String? =
        if (word.length in 2..3 && word.all { it.uppercaseChar() in "WUBRGCP2" }) word.uppercase().toList().joinToString("/") else null

    /** The colours (WUBRG letters, in that order) [text]'s symbols carry. */
    fun colorsOf(text: String): String {
        val found = Markup.tokens(text).mapNotNull { of(it.name) }.flatMap { it.colors.toList() }.toSet()
        return WUBRG.filter { it in found }
    }

    /** Whether [cost] has a symbol of two colours (a hybrid), so a two-colour card is drawn split rather than gold. */
    fun hasHybrid(cost: String): Boolean = Markup.tokens(cost).mapNotNull { of(it.name) }.any { it.colors.length == 2 }

    /** The editor's spelling of [token] (`[w/u]` → `[white/blue]`), or the token as it is when it's no symbol. */
    fun canonical(token: MarkupToken): String = of(token.name)?.token ?: token.source
}
