package suffixchain.engine

/**
 * A hand-made Turkish pack with names: a few ordinary words, a list of names, and the suffix
 * chains the names carry, with the apostrophe where it belongs. For everything that deals with
 * names. Every name is a well-known place, a common first name or made up.
 */
object NamePack {
    const val MARK = '\''
    val rule = StemPack.rule
    val turkish = mapOf('c' to "ç", 'g' to "ğ", 'i' to "ı", 'o' to "ö", 's' to "ş", 'u' to "ü")

    val names: List<Name> = listOf(
        Name("ankara", "Ankara", 600, false),
        Name("istanbul", "İstanbul", 1900, false),
        Name("ahmet", "Ahmet", 1300, false),
        Name("hayri", "Hayri", 90, false),
        Name("hayriye", "Hayriye", 60, false),
        Name("bill", "Bill", 500, false),
        Name("ng", "Ng", 80, false),
        Name("ban", "Ban", 70, false),
        Name("ana", "Ana", 40, false),
        Name("can", "Can", 700, true),
    )

    /** Ordinary words: "bana" is a form of "ben" and would also read as the name "Ban" with a suffix. */
    val words: List<PackEntry> = listOf(
        entry("masa", "masa", 500),
        entry("masa|Dat", "masaya", 100),
        entry("ben", "ben", 900),
        entry("ben|Dat", "bana", 800),
        entry("can", "can", 700),
        entry("can|Gen", "canın", 80),
        entry("can|Acc", "canı", 90),
        // The chains of a noun from outside the pack whose last vowel is "a" and that ends in a vowel.
        PackEntry(rule.nounMark(StemPack.A, StemPack.VOWEL).toString(), emptyList(), rule.nounMark(StemPack.A, StemPack.VOWEL).toString(), 1000),
        PackEntry(rule.nounMark(StemPack.A, StemPack.VOWEL).toString(), listOf("Dat"), rule.nounMark(StemPack.A, StemPack.VOWEL) + "ya", 400),
    )

    /** The chains of the names, one block a class. */
    val nameChains: List<PackEntry> =
        chains(
            StemPack.A, StemPack.VOWEL, 1000, // ankara, ana
            marked = listOf("Dat" to ("ya" to 400L), "Loc" to ("da" to 300L), "Loc|Rel" to ("daki" to 60L), "Acc" to ("yı" to 100L), "Gen" to ("nın" to 100L)),
            unmarked = listOf("A3pl" to ("lar" to 30L), "With" to ("lı" to 10L)),
            typed = listOf("P1sg" to ("m" to 20L), "P2sg" to ("n" to 10L)),
        ) + chains(
            StemPack.U, StemPack.OTHER, 1000, // istanbul
            marked = listOf("Dat" to ("a" to 300L), "Loc" to ("da" to 250L), "Acc" to ("u" to 100L)),
            unmarked = listOf("A3pl" to ("lar" to 20L)),
        ) + chains(
            StemPack.E, StemPack.VOICELESS, 1000, // ahmet
            marked = listOf("Gen" to ("in" to 300L), "Dat" to ("e" to 250L), "Loc" to ("te" to 100L)),
            unmarked = listOf("A3pl" to ("ler" to 40L)),
            typed = listOf("P1sg" to ("im" to 20L), "P2sg" to ("in" to 15L)),
        ) + chains(
            StemPack.E, StemPack.VOWEL, 1000, // hayri, hayriye
            marked = listOf("Dat" to ("ye" to 400L), "Loc" to ("de" to 300L)),
            unmarked = listOf("A3pl" to ("ler" to 50L)),
        ) + chains(
            StemPack.E, StemPack.OTHER, 1000, // bill
            marked = listOf("Gen" to ("in" to 300L), "Dat" to ("e" to 200L), "Acc" to ("i" to 100L)),
        ) + chains(
            StemPack.A, StemPack.OTHER, 1000, // can, ban, gökhan
            marked = listOf("Gen" to ("ın" to 300L), "Dat" to ("a" to 250L), "Acc" to ("ı" to 100L)),
            unmarked = listOf("A3pl" to ("lar" to 30L)),
        )

    /** The pack with its names, and [moreWords] beside the ordinary words. */
    fun pack(names: List<Name> = NamePack.names, moreWords: List<PackEntry> = emptyList()): LanguagePack =
        LanguagePack.of("tr", words + moreWords + nameChains, rule, turkish, Names(MARK, names))

    /** The same ordinary words with no names and none of their chains. */
    fun packWithoutNames(moreWords: List<PackEntry> = emptyList()): LanguagePack = LanguagePack.of("tr", words + moreWords, rule, turkish)

    fun word(word: String, count: Long): PackEntry = PackEntry(word, emptyList(), word, count)

    fun name(letters: String): Name = names.first { it.letters == letters }

    private fun chains(
        harmony: Int, ending: Int, bare: Long,
        marked: List<Pair<String, Pair<String, Long>>> = emptyList(),
        unmarked: List<Pair<String, Pair<String, Long>>> = emptyList(),
        typed: List<Pair<String, Pair<String, Long>>> = emptyList(),
    ): List<PackEntry> {
        val name = rule.nameMark(harmony, ending).toString()
        val typedName = rule.typedNameMark(harmony, ending).toString()
        return listOf(PackEntry(name, emptyList(), name, bare)) +
            marked.map { (ids, chain) -> PackEntry(name, ids.split('|'), name + MARK + chain.first, chain.second) } +
            unmarked.map { (ids, chain) -> PackEntry(name, ids.split('|'), name + chain.first, chain.second) } +
            typed.map { (ids, chain) -> PackEntry(typedName, ids.split('|'), typedName + MARK + chain.first, chain.second) }
    }

    private fun entry(key: String, surface: String, count: Long): PackEntry {
        val parts = key.split('|')
        return PackEntry(parts[0], parts.drop(1), surface, count)
    }
}
