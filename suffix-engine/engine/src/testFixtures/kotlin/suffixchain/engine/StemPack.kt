package suffixchain.engine

/**
 * A hand-made Turkish pack with a stem rule and class chains, for everything that deals with
 * stems from outside the pack. The Turkish rule is repeated here so that the engine's tests do
 * not depend on the builder.
 */
object StemPack {
    const val A = 0 // a ı
    const val E = 1 // e i
    const val U = 2 // o u
    const val UE = 3 // ö ü
    const val VOWEL = 0
    const val VOICELESS = 1
    const val OTHER = 2

    val rule = StemRule(
        harmony = letters("aı" to A, "ei" to E, "ou" to U, "öü" to UE),
        alternate = listOf(E, A, UE, U),
        ending = letters("aıeioöuü" to VOWEL, "pçtkfhsş" to VOICELESS),
        otherEnding = OTHER,
        verbLink = listOf("la", "le", "la", "le"),
        verbExample = listOf("ladım", "ledim", "ladım", "ledim"),
    )

    val entries: List<PackEntry> = listOf(
        entry("gönder", "gönder", 500),
        entry("gönder|Past", "gönderdi", 300),
        entry("gönder|Past|A1sg", "gönderdim", 200),
        entry("gönder|Aor", "gönderir", 150),
        entry("gönder|Prog", "gönderiyor", 250),
        entry("gönder|Opt", "göndere", 5),
        entry("gönder|Opt|A1sg", "göndereyim", 40),
        entry("yap", "yap", 1000),
        entry("yap|Past", "yaptı", 400),
        entry("yap|Past|A1sg", "yaptım", 350),
        entry("yap|Fut", "yapacak", 300), // the word ends here 300 of 500 times
        entry("yap|Fut|A3pl", "yapacaklar", 80),
        entry("yap|Fut|A1sg", "yapacağım", 120),
        entry("ben", "ben", 900),
        entry("bir", "bir", 800),
        entry("ve", "ve", 700),
    ) + noun(E, VOICELESS, "" to 1000, "Dat" to 400, "Acc" to 300, "Loc" to 200, "Abl" to 150, "A3pl" to 250, "A3pl|Acc" to 100,
        spell = mapOf("Dat" to "e", "Acc" to "i", "Loc" to "te", "Abl" to "ten", "A3pl" to "ler", "A3pl|Acc" to "leri")) +
        noun(A, VOICELESS, "" to 1000, "Dat" to 400, "Acc" to 300, "Loc" to 200, "A3pl" to 250,
            spell = mapOf("Dat" to "a", "Acc" to "ı", "Loc" to "ta", "A3pl" to "lar")) +
        noun(U, VOICELESS, "" to 500, "Acc" to 200, "Dat" to 150, "A3pl" to 100,
            spell = mapOf("Acc" to "u", "Dat" to "a", "A3pl" to "lar")) +
        noun(UE, VOICELESS, "" to 100, "Acc" to 50, "Dat" to 40, spell = mapOf("Acc" to "ü", "Dat" to "e")) +
        verb(A, "" to 300, "Past" to 200, "Past|A1sg" to 150, spell = mapOf("" to "la", "Past" to "ladı", "Past|A1sg" to "ladım")) +
        verb(E, "" to 300, "Past" to 200, "Past|A1sg" to 150, spell = mapOf("" to "le", "Past" to "ledi", "Past|A1sg" to "ledim")) +
        verb(U, "" to 300, "Past" to 200, "Past|A1sg" to 250, "Prog" to 100, "Inf" to 80,
            spell = mapOf("" to "la", "Past" to "ladı", "Past|A1sg" to "ladım", "Prog" to "luyor", "Inf" to "lamak")) +
        verb(UE, "" to 30, "Past" to 20, spell = mapOf("" to "le", "Past" to "ledi"))

    fun pack(): LanguagePack = LanguagePack.of("tr", entries, rule)

    fun engine(options: EngineOptions = EngineOptions(slots = 6)): SuffixEngine = SuffixEngine(pack(), options)

    private fun letters(vararg groups: Pair<String, Int>): Map<Char, Int> =
        groups.flatMap { (text, group) -> text.map { it to group } }.toMap()

    private fun noun(harmony: Int, ending: Int, vararg chains: Pair<String, Long>, spell: Map<String, String>): List<PackEntry> =
        chains(rule.nounMark(harmony, ending), chains, spell)

    private fun verb(harmony: Int, vararg chains: Pair<String, Long>, spell: Map<String, String>): List<PackEntry> =
        chains(rule.verbMark(harmony), chains, spell)

    private fun chains(mark: Char, chains: Array<out Pair<String, Long>>, spell: Map<String, String>): List<PackEntry> =
        chains.map { (ids, count) ->
            PackEntry(mark.toString(), if (ids.isEmpty()) emptyList() else ids.split('|'), mark + (spell[ids] ?: ""), count)
        }

    private fun entry(key: String, surface: String, count: Long): PackEntry {
        val parts = key.split('|')
        return PackEntry(parts[0], parts.drop(1), surface, count)
    }
}
