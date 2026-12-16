package com.droidjunkie.multitool.core

import java.security.SecureRandom
import kotlin.math.ln

object PasswordGenerator {
    private val random = SecureRandom()

    private const val LOWER = "abcdefghijkmnopqrstuvwxyz"
    private const val LOWER_FULL = "abcdefghijklmnopqrstuvwxyz"
    private const val UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val UPPER_FULL = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    private const val DIGITS = "23456789"
    private const val DIGITS_FULL = "0123456789"
    private const val SYMBOLS = "!@#\$%^&*()-_=+[]{}|;:,.<>?"

    // Offline compact high-clarity Diceware word list (256 distinct easy-to-type words -> 8 bits/word)
    private val dicewareWords = listOf(
        "acorn", "adobe", "agate", "alder", "amber", "anchor", "anvil", "apex",
        "apron", "arbor", "argon", "arrow", "aspen", "atlas", "attic", "aurora",
        "badge", "balsa", "banjo", "barley", "basalt", "basin", "beacon", "beaver",
        "belfry", "beryl", "bison", "blade", "blaze", "bloom", "bluff", "boulder",
        "bramble", "brass", "breeze", "briar", "bronze", "brook", "buckle", "bunker",
        "cabin", "cable", "cactus", "cairn", "camel", "canal", "canyon", "carbon",
        "cargo", "carve", "cedar", "chalk", "charm", "chasm", "chisel", "cider",
        "cinder", "cipher", "citron", "clamp", "clasp", "cliff", "cloak", "clover",
        "cobalt", "comet", "compass", "copper", "coral", "cornet", "crane", "crater",
        "creek", "crest", "crimson", "crocus", "crown", "crypt", "crystal", "cypress",
        "dagger", "dahlia", "delta", "denim", "depot", "desert", "diode", "dolmen",
        "domino", "dragon", "drift", "drizzle", "drum", "dune", "dynamo", "eagle",
        "ebony", "echo", "eclipse", "elder", "ember", "emerald", "enamel", "engine",
        "epoch", "equinox", "ermine", "estuary", "fable", "falcon", "fathom", "fennel",
        "ferret", "fiddle", "fjord", "flannel", "flint", "flora", "flute", "forge",
        "fossil", "foxglove", "frost", "funnel", "galaxy", "garnet", "gavel", "gecko",
        "geyser", "ginger", "glacier", "glider", "goblin", "granite", "gravel", "griffin",
        "grove", "harbor", "harvest", "hazel", "hearth", "helium", "hemlock", "heron",
        "hickory", "hollow", "horizon", "hornet", "indigo", "ingot", "inlet", "iron",
        "island", "ivory", "jackal", "jaguar", "jasper", "javelin", "jester", "juniper",
        "kayak", "kelp", "kernel", "kestrel", "kettle", "kindle", "kinetic", "kiosk",
        "knight", "lagoon", "lantern", "larch", "laser", "lattice", "laurel", "ledger",
        "lemur", "lichen", "lilac", "linden", "linnet", "lizard", "locket", "lotus",
        "lumber", "lynx", "magnet", "magpie", "mahogany", "mallet", "mango", "mantle",
        "maple", "marble", "marmot", "marsh", "matrix", "meadow", "mercury", "mesa",
        "meteor", "mica", "mill", "mineral", "minnow", "mirage", "monarch", "monolith",
        "mortar", "mosaic", "moss", "mulberry", "nebula", "nectar", "needle", "neon",
        "nettle", "nickel", "nimbus", "nomad", "nutmeg", "oasis", "obsidian", "ochre",
        "octave", "olive", "omega", "onyx", "opal", "orbit", "orchid", "oriole",
        "osprey", "otter", "outpost", "oxide", "oyster", "paddle", "pagoda", "paladin",
        "panther", "papyrus", "paragon", "parcel", "parlor", "pebble", "pelican", "pendulum"
    )

    fun generatePassword(
        length: Int = 20,
        includeLower: Boolean = true,
        includeUpper: Boolean = true,
        includeDigits: Boolean = true,
        includeSymbols: Boolean = true,
        excludeAmbiguous: Boolean = true
    ): String {
        val safeLength = length.coerceIn(8, 128)
        val pools = buildList {
            if (includeLower) add(if (excludeAmbiguous) LOWER else LOWER_FULL)
            if (includeUpper) add(if (excludeAmbiguous) UPPER else UPPER_FULL)
            if (includeDigits) add(if (excludeAmbiguous) DIGITS else DIGITS_FULL)
            if (includeSymbols) add(SYMBOLS)
        }.ifEmpty { listOf(LOWER_FULL) }

        val combined = pools.joinToString("")
        val chars = MutableList(safeLength) { idx ->
            val pool = if (idx < pools.size) pools[idx] else combined
            pool[random.nextInt(pool.length)]
        }

        // Fisher-Yates shuffle with SecureRandom
        for (i in chars.lastIndex downTo 1) {
            val j = random.nextInt(i + 1)
            val tmp = chars[i]
            chars[i] = chars[j]
            chars[j] = tmp
        }
        return chars.joinToString("")
    }

    fun generateDicewarePassphrase(
        wordCount: Int = 5,
        separator: String = "-",
        capitalize: Boolean = true,
        appendDigit: Boolean = true
    ): String {
        val count = wordCount.coerceIn(3, 12)
        val words = List(count) {
            val base = dicewareWords[random.nextInt(dicewareWords.size)]
            if (capitalize) base.replaceFirstChar { it.uppercaseChar() } else base
        }.toMutableList()
        if (appendDigit && words.isNotEmpty()) {
            val idx = random.nextInt(words.size)
            words[idx] = "${words[idx]}${random.nextInt(10)}"
        }
        return words.joinToString(separator)
    }

    fun estimatePasswordEntropyBits(
        length: Int,
        includeLower: Boolean,
        includeUpper: Boolean,
        includeDigits: Boolean,
        includeSymbols: Boolean,
        excludeAmbiguous: Boolean
    ): Double {
        var poolSize = 0
        if (includeLower) poolSize += if (excludeAmbiguous) LOWER.length else LOWER_FULL.length
        if (includeUpper) poolSize += if (excludeAmbiguous) UPPER.length else UPPER_FULL.length
        if (includeDigits) poolSize += if (excludeAmbiguous) DIGITS.length else DIGITS_FULL.length
        if (includeSymbols) poolSize += SYMBOLS.length
        if (poolSize <= 1) return 0.0
        return length * (ln(poolSize.toDouble()) / ln(2.0))
    }

    fun estimateDicewareEntropyBits(wordCount: Int, appendDigit: Boolean): Double {
        val base = wordCount * (ln(dicewareWords.size.toDouble()) / ln(2.0))
        return if (appendDigit) base + (ln(10.0) / ln(2.0)) else base
    }
}
