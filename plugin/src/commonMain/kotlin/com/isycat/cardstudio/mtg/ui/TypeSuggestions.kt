package com.isycat.cardstudio.mtg.ui

import com.isycat.compose.ditto.CaretOffer
import com.isycat.compose.ditto.Suggestion
import com.isycat.compose.ditto.matchScore

/**
 * What the type line offers as it's typed: before the dash, the supertypes and card types (and the dash itself once
 * there's a type with subtypes to follow); after it, the subtypes of the types before it, so the creature types after
 * `Creature —`. The word at the caret is matched as the app's other searches match ([matchScore]), best first, and words already
 * on the line aren't offered again.
 */
object TypeSuggestions {
    const val LIMIT = 8
    const val DASH = "—"

    /** The suggestions for the word at [caret] in [type], at most [limit] of them. */
    fun at(type: String, caret: Int, limit: Int = LIMIT): List<CaretOffer> {
        if (caret !in 0..type.length) return emptyList()
        var start = caret
        while (start > 0 && type[start - 1] !in BREAKS) start--
        var end = caret
        while (end < type.length && type[end] !in BREAKS) end++
        val word = type.substring(start, caret)
        val range = start until end
        val before = type.substring(0, start)
        val used = words(type.removeRange(range))
        val dash = DASHES.find(before)
        val offered = if (dash == null) TYPES else subtypesFor(before.substring(0, dash.range.first))
        val candidates = offered.filter { it.first.lowercase() !in used }
        return when {
            word.isNotEmpty() -> matches(word, candidates, range, limit)
            // Every subtype of a type is too many to be of use before a letter is typed.
            dash != null -> emptyList()
            else -> {
                val subtypesFollow = DASHES.find(type) == null && words(before).any { it in HAVE_SUBTYPES }
                val dashFirst = if (subtypesFollow) listOf(word(DASH, range, "Then the subtypes")) else emptyList()
                (dashFirst + candidates.map { (w, d) -> word(w, range, d) }).take(limit)
            }
        }
    }

    // The candidates [word] matches, best first; none when it's one of them typed in full, as it's written.
    private fun matches(word: String, candidates: List<Pair<String, String>>, range: IntRange, limit: Int): List<CaretOffer> =
        if (candidates.any { it.first == word }) {
            emptyList()
        } else {
            candidates.mapNotNull { offered -> matchScore(offered.first, word)?.let { offered to it } }
                .sortedByDescending { it.second }
                .take(limit)
                .map { (offered, _) -> word(offered.first, range, offered.second) }
        }

    // [text] in place of [range], with a space after it for the next word.
    private fun word(text: String, range: IntRange, detail: String) = CaretOffer(Suggestion(text, detail), range, "$text ")

    /** The subtypes the types in [types] (the line before its dash) can have, each with what kind it is. */
    fun subtypesFor(types: String): List<Pair<String, String>> {
        val present = words(types)
        return SUBTYPES.filterKeys { it.lowercase() in present }.flatMap { (cardType, list) ->
            val kind = if (cardType == "Kindred" || cardType == "Tribal") "Creature" else cardType
            list.map { it to "$kind type" }
        }.distinctBy { it.first }
    }

    private fun words(text: String): Set<String> = WORDS.findAll(text).map { it.value.lowercase() }.toSet()

    private val BREAKS = charArrayOf(' ', '—')
    private val WORDS = Regex("""[\p{L}'’-]+""")
    private val DASHES = Regex("""—|\s(--?|–)\s""")

    private const val SUPERTYPE = "Supertype"
    private const val CARD_TYPE = "Card type"

    /** The words before the dash, the likeliest first: supertypes, card types, and the ones tokens and other games print. */
    val TYPES: List<Pair<String, String>> =
        listOf(
            "Creature" to CARD_TYPE, "Legendary" to SUPERTYPE, "Instant" to CARD_TYPE, "Sorcery" to CARD_TYPE,
            "Enchantment" to CARD_TYPE, "Artifact" to CARD_TYPE, "Land" to CARD_TYPE, "Planeswalker" to CARD_TYPE,
            "Battle" to CARD_TYPE, "Basic" to SUPERTYPE, "Snow" to SUPERTYPE, "Kindred" to CARD_TYPE, "Token" to "Token",
            "World" to SUPERTYPE, "Ongoing" to SUPERTYPE, "Tribal" to "Card type (old)", "Conspiracy" to CARD_TYPE,
            "Dungeon" to CARD_TYPE, "Phenomenon" to CARD_TYPE, "Plane" to CARD_TYPE, "Scheme" to CARD_TYPE,
            "Vanguard" to CARD_TYPE,
        )

    private val CREATURE_TYPES =
        """
        Advisor Aetherborn Alien Ally Angel Antelope Ape Archer Archon Armadillo Army Artificer Assassin Assembly-Worker
        Astartes Atog Aurochs Avatar Azra Badger Balloon Barbarian Bard Basilisk Bat Bear Beast Beaver Beeble Beholder
        Berserker Bird Bison Blinkmoth Boar Bringer Brushwagg Camarid Camel Capybara Caribou Carrier Cat Centaur Child
        Chimera Citizen Cleric Cockatrice Construct Coward Coyote Crab Crocodile C’tan Custodes Cyberman Cyclops Dalek
        Dauthi Demigod Demon Deserter Detective Devil Dinosaur Djinn Doctor Dog Dragon Drake Dreadnought Drix Drone
        Druid Dryad Dwarf Efreet Egg Elder Eldrazi Elemental Elephant Elf Elk Eye Faerie Ferret Fish Flagbearer Fox
        Fractal Frog Fungus Gargoyle Germ Giant Gith Glimmer Gnoll Gnome Goat Goblin God Golem Gorgon Graveborn Gremlin
        Griffin Hag Halfling Hamster Harpy Hellion Hero Hippo Hippogriff Homarid Homunculus Horror Horse Human Hydra
        Hyena Illusion Imp Incarnation Inkling Inquisitor Insect Jackal Jellyfish Juggernaut Kangaroo Kavu Kirin
        Kithkin Knight Kobold Kor Kraken Llama Lamia Lammasu Leech Lemur Leviathan Lhurgoyf Licid Lizard Lobster
        Manticore Masticore Mercenary Merfolk Metathran Minion Minotaur Mite Mole Monger Mongoose Monk Monkey Moogle
        Moonfolk Mount Mouse Mutant Myr Mystic Nautilus Necron Nephilim Nightmare Nightstalker Ninja Noble Noggle Nomad
        Nymph Octopus Ogre Ooze Orb Orc Orgg Otter Ouphe Ox Oyster Pangolin Peasant Pegasus Pentavite Performer Pest
        Phelddagrif Phoenix Phyrexian Pilot Pincher Pirate Plant Porcupine Possum Praetor Primarch Prism Processor Qu
        Rabbit Raccoon Ranger Rat Rebel Reflection Rhino Rigger Robot Rogue Rukh Sable Salamander Samurai Sand
        Saproling Satyr Scarecrow Scientist Scion Scorpion Scout Sculpture Seal Serf Serpent Servo Shade Shaman
        Shapeshifter Shark Sheep Siren Skeleton Skunk Slith Sliver Sloth Slug Snail Snake Soldier Soltari Spawn Specter
        Spellshaper Sphinx Spider Spike Spirit Splinter Sponge Squid Squirrel Starfish Surrakar Survivor Synth Tentacle
        Tetravite Thalakos Thopter Thrull Tiefling Time_Lord Toy Treefolk Trilobite Triskelavite Troll Turtle Tyranid
        Unicorn Vampire Varmint Vedalken Volver Wall Walrus Warlock Warrior Wasp Weasel Weird Werewolf Whale Wizard Wolf
        Wolverine Wombat Worm Wraith Wurm Yeti Zombie Zubera
        """.words()

    private val PLANESWALKER_TYPES =
        """
        Ajani Aminatou Angrath Arlinn Ashiok Basri Bolas Calix Chandra Comet Dack Dakkon Daretti Davriel Dihada Domri
        Dovin Ellywick Elminster Elspeth Estrid Freyalise Garruk Gideon Grist Guff Huatli Jace Jared Jaya Jeska Kaito
        Karn Kasmina Kaya Kiora Koth Liliana Lolth Lukka Minsc Mordenkainen Nahiri Narset Niko Nissa Nixilis Oko
        Quintorius Ral Rowan Saheeli Samut Sarkhan Serra Sivitri Sorin Szat Tamiyo Tasha Teferi Teyo Tezzeret Tibalt
        Tyvar Ugin Urza Venser Vivien Vraska Vronos Will Windgrace Wrenn Xenagos Yanggu Yanling Zariel
        """.words()

    private val SPELL_TYPES = "Adventure Arcane Lesson Omen Trap".words()

    /** Each card type's subtypes. */
    val SUBTYPES: Map<String, List<String>> =
        mapOf(
            "Creature" to CREATURE_TYPES,
            "Kindred" to CREATURE_TYPES,
            "Tribal" to CREATURE_TYPES,
            "Land" to
                "Plains Island Swamp Mountain Forest Cave Cloud Desert Gate Lair Locus Mine Planet Power-Plant Sphere Tower Town Urza’s"
                    .words(),
            "Artifact" to
                (
                    "Equipment Vehicle Treasure Food Clue Blood Gold Map Powerstone Junk Incubator Attraction Bobblehead " +
                        "Contraption Fortification Lander Spacecraft"
                    ).words(),
            "Enchantment" to "Aura Saga Class Case Room Role Background Cartouche Curse Rune Shard Shrine".words(),
            "Planeswalker" to PLANESWALKER_TYPES,
            "Instant" to SPELL_TYPES,
            "Sorcery" to SPELL_TYPES,
            "Battle" to "Siege".words(),
        )

    private val HAVE_SUBTYPES = SUBTYPES.keys.map { it.lowercase() }.toSet()

    // A list of words; an underscore joins a two-word one (`Time_Lord`).
    private fun String.words(): List<String> = trim().split(Regex("""\s+""")).map { it.replace('_', ' ') }
}
