// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import helium314.keyboard.latin.NgramContext
import helium314.keyboard.latin.common.ComposedData
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.settings.SettingsValuesForSuggestion
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import suffixchain.engine.EngineOptions
import suffixchain.engine.LanguagePack
import suffixchain.engine.Name
import suffixchain.engine.Names
import suffixchain.engine.PackEntry
import suffixchain.engine.PackWriter
import suffixchain.engine.StemRule
import suffixchain.engine.SuffixEngine
import suffixchain.engine.TwoWords
import suffixchain.engine.NextWords
import suffixchain.engine.NextWordsWriter
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer

/**
 * A hand-made Turkish pack for tests. End shares, which decide the automatic space:
 * yap 0.40, gel 0.09, geliyor 0.20, iste 0.33 stay open; yapacak 0.60, yaptı 0.53, kitap 0.71 and every
 * form with nothing built on it (yapar, yaptım, geliyorum, kitabı ...) get the space.
 *
 * It also has the Turkish stem rule and a few class chains, so that "branch" and "push" can be
 * continued: nouns ending in a voiceless consonant after a (a, ı, ta, lar), after e (e, i, te,
 * ten, ler) and after u (u, a), and verbs in "-la" after a and u, in "-le" after e.
 */
object TestPack {
    /** The letters a plain keyboard lacks, under the plain letter typed instead, as the Turkish pack names them. */
    val plainLetters = mapOf('c' to "ç", 'g' to "ğ", 'i' to "ı", 'o' to "ö", 's' to "ş", 'u' to "ü")

    val rule = StemRule(
        harmony = "aı".associateWith { 0 } + "ei".associateWith { 1 } + "ou".associateWith { 2 } + "öü".associateWith { 3 },
        alternate = listOf(1, 0, 3, 2),
        ending = "aıeioöuü".associateWith { 0 } + "pçtkfhsş".associateWith { 1 },
        otherEnding = 2,
        verbLink = listOf("la", "le", "la", "le"),
        verbExample = listOf("ladım", "ledim", "ladım", "ledim"),
    )

    private fun chains(mark: Char, vararg chains: Triple<String, String, Long>): List<PackEntry> =
        chains.map { (ids, letters, count) -> PackEntry("$mark", if (ids.isEmpty()) emptyList() else ids.split('|'), mark + letters, count) }

    private val classChains =
        chains(rule.nounMark(0, 1), Triple("", "", 1000), Triple("Dat", "a", 400), Triple("Acc", "ı", 300), Triple("Loc", "ta", 200), Triple("A3pl", "lar", 250)) +
            chains(rule.nounMark(1, 1), Triple("", "", 1000), Triple("Dat", "e", 400), Triple("Acc", "i", 300), Triple("Loc", "te", 200),
                Triple("Abl", "ten", 150), Triple("A3pl", "ler", 250)) +
            chains(rule.nounMark(2, 1), Triple("", "", 500), Triple("Acc", "u", 200), Triple("Dat", "a", 150)) +
            chains(rule.verbMark(0), Triple("", "la", 300), Triple("Past", "ladı", 200), Triple("Past|A1sg", "ladım", 150)) +
            chains(rule.verbMark(1), Triple("", "le", 300), Triple("Past", "ledi", 200), Triple("Past|A1sg", "ledim", 150)) +
            chains(rule.verbMark(2), Triple("", "la", 300), Triple("Past", "ladı", 200), Triple("Past|A1sg", "ladım", 250))

    private val entries = classChains + listOf(
        entry("yap", "yap", 1000),
        entry("yap|Fut", "yapacak", 300),
        entry("yap|Fut|A3pl", "yapacaklar", 80),
        entry("yap|Fut|A1sg", "yapacağım", 120),
        entry("yap|Aor", "yapar", 250),
        entry("yap|Past", "yaptı", 400),
        entry("yap|Past|A1sg", "yaptım", 350),
        entry("kitap", "kitap", 500),
        entry("kitap|Acc", "kitabı", 200),
        entry("ışık", "ışık", 60),
        entry("ışık|Acc", "ışığı", 20),
        entry("gel", "gel", 50),
        entry("gel|Prog", "geliyor", 100),
        entry("gel|Prog|A1sg", "geliyorum", 400),
        entry("iyi", "iyi", 300),
        entry("iyi|A1sg", "iyiyim", 50),
        entry("in", "in", 200),
        entry("iste", "iste", 100),
        entry("iste|Prog", "istiyor", 200),
        // Rare on purpose: "bie" begins "bienal" and is one key away from "bir".
        entry("bir", "bir", 40),
        entry("bienal", "bienal", 2),
        // A word and a far more common one a neighbouring key away ("m" for "n"): typed with the
        // tap towards the other key, the common one is offered on the bar.
        entry("kalın", "kalın", 30),
        entry("kalım", "kalım", 2),
        // "gek" begins this word, which is too many steps away to be offered: a start without continuations.
        entry("gekko|Prog|A1sg|Acc", "gekkolarımda", 2),
    )

    /**
     * More words, for typing without the Turkish letters: "gun" and "super" are English, the
     * first restored word is counted 10,000 times or more and the second is not; "bug" is
     * English; "kus" stands for a word of English that "kusu" reads as with a suffix; "oldu" has two
     * readings, neither three times the other. They are far more common than the words above, so they have a pack of their own.
     */
    private val plainEntries = listOf(
        entry("gün", "gün", 20_000),
        entry("bugün", "bugün", 8_000),
        entry("kuş", "kuş", 500),
        entry("kuş|Acc", "kuşu", 300),
        entry("süper", "süper", 2_000),
        entry("ol|Past", "oldu", 5_000),
        entry("öl|Past", "öldü", 3_000),
        entry("yap|Fut|A3pl|Acc", "yapacakları", 40),
        // Built on "geliyor", which stays open after a tap: plain letters typed after a tapped form.
        entry("gel|Prog|Evid", "geliyormuş", 60),
        // "gub" begins this once its "u" is restored, and is one key away from "gun".
        entry("gübre", "gübre", 300),
        // With its last two letters turned it reads as "sat", a word of English in some tests, with an ending.
        entry("saat", "saat", 4_000),
    )

    fun engine(): SuffixEngine = SuffixEngine(LanguagePack.of("tr", entries, rule, plainLetters), EngineOptions(slots = 6))

    /** The mark between a name and its suffixes in the pack of [engineForNames]. */
    const val MARK = '\''

    /**
     * The names of the engine's own test pack (`NamePack`, which the app's tests do not see), and
     * three more: "mike" and "kitty" stand for names that are words of English, "gökhan" needs
     * letters restored on a plain keyboard. "can" is a double word: a name only behind a typed mark.
     */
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
        Name("mike", "Mike", 300, false),
        Name("gökhan", "Gökhan", 200, false),
        Name("kitty", "Kitty", 100, false),
    )

    /**
     * The ordinary words that go with the names: "bana" is a form of "ben" and would also read as
     * the name "Ban" with a suffix; "canın" is a form of "can"; "ama" is one key away from the
     * name "Ana"; "kitap" of [entries] begins like the name "Kitty".
     */
    private val nameWords = listOf(
        entry("masa", "masa", 500),
        entry("masa|Dat", "masaya", 100),
        entry("ben", "ben", 900),
        entry("ben|Dat", "bana", 800),
        entry("can", "can", 700),
        entry("can|Gen", "canın", 80),
        entry("can|Acc", "canı", 90),
        entry("ama", "ama", 2000),
    ) + chains(rule.nounMark(0, 0), Triple("", "", 1000), Triple("Dat", "ya", 400))

    /** The chains of one class of names: spelled with the mark, without it, and those read only behind a typed mark. */
    private fun nameChains(
        harmony: Int, ending: Int, marked: List<Triple<String, String, Long>>, unmarked: List<Triple<String, String, Long>> = emptyList(),
        typed: List<Triple<String, String, Long>> = emptyList(),
    ): List<PackEntry> =
        chains(rule.nameMark(harmony, ending), Triple("", "", 1000)) +
            chains(rule.nameMark(harmony, ending), *marked.map { Triple(it.first, MARK + it.second, it.third) }.toTypedArray()) +
            chains(rule.nameMark(harmony, ending), *unmarked.toTypedArray()) +
            chains(rule.typedNameMark(harmony, ending), *typed.map { Triple(it.first, MARK + it.second, it.third) }.toTypedArray())

    private val nameChains =
        nameChains( // ankara, ana
            0, 0,
            marked = listOf(Triple("Dat", "ya", 400), Triple("Loc", "da", 300), Triple("Loc|Rel", "daki", 60), Triple("Acc", "yı", 100), Triple("Gen", "nın", 100)),
            unmarked = listOf(Triple("A3pl", "lar", 30), Triple("With", "lı", 10)),
            typed = listOf(Triple("P1sg", "m", 20), Triple("P2sg", "n", 10)),
        ) + nameChains( // istanbul
            2, 2, marked = listOf(Triple("Dat", "a", 300), Triple("Loc", "da", 250), Triple("Acc", "u", 100)), unmarked = listOf(Triple("A3pl", "lar", 20)),
        ) + nameChains( // ahmet
            1, 1, marked = listOf(Triple("Gen", "in", 300), Triple("Dat", "e", 250), Triple("Loc", "te", 100)), unmarked = listOf(Triple("A3pl", "ler", 40)),
            typed = listOf(Triple("P1sg", "im", 20), Triple("P2sg", "in", 15)),
        ) + nameChains( // hayri, hayriye, mike
            1, 0, marked = listOf(Triple("Dat", "ye", 400), Triple("Loc", "de", 300)), unmarked = listOf(Triple("A3pl", "ler", 50)),
        ) + nameChains( // bill, kitty
            1, 2, marked = listOf(Triple("Gen", "in", 300), Triple("Dat", "e", 200), Triple("Acc", "i", 100)),
        ) + nameChains( // can, ban, gökhan
            0, 2, marked = listOf(Triple("Gen", "ın", 300), Triple("Dat", "a", 250), Triple("Acc", "ı", 100)), unmarked = listOf(Triple("A3pl", "lar", 30)),
        )

    /**
     * The pack of [engineForNames] as the text of a pack file. The bench on the PC reads it from
     * its test resources (`made-up-pack-0.11.txt`) to replay the made-up recording of 0.11.0:
     * the app's tests and the bench's do not see each other's code, so the pack is shared as text.
     */
    fun namesPackText(): String {
        val bytes = java.io.ByteArrayOutputStream()
        PackWriter.write("tr", (entries + nameWords + nameChains).asSequence(), bytes, rule, plainLetters, Names(MARK, names))
        return java.util.zip.GZIPInputStream(bytes.toByteArray().inputStream()).readBytes().toString(Charsets.UTF_8)
    }

    /** [engine] with names: the pack a keyboard gets since 0.11.0, small enough to read. */
    fun engineForNames(): SuffixEngine =
        SuffixEngine(LanguagePack.of("tr", entries + nameWords + nameChains, rule, plainLetters, Names(MARK, names)), EngineOptions(slots = 6))

    /** [engine] with the words for typing without the Turkish letters. */
    fun engineForPlainTyping(): SuffixEngine = SuffixEngine(LanguagePack.of("tr", entries + plainEntries, rule, plainLetters), EngineOptions(slots = 6))

    /**
     * A made-up table of word pairs: each triple is a word before ("" for the start of a sentence), a next word and how often.
     * [twoWords] is its second level (design 7.33): two words in a row and what follows them.
     */
    fun nextWords(
        language: String, vararg pairs: Triple<String, String, Long>, shown: Map<String, String> = emptyMap(), heldBack: Set<String> = emptySet(),
        twoWords: List<TwoWords> = emptyList(),
    ): NextWords = NextWords.open(ByteBuffer.wrap(nextWordsBytes(language, *pairs, shown = shown, heldBack = heldBack, twoWords = twoWords)))

    fun nextWordsBytes(
        language: String, vararg pairs: Triple<String, String, Long>, shown: Map<String, String> = emptyMap(), heldBack: Set<String> = emptySet(),
        twoWords: List<TwoWords> = emptyList(),
    ): ByteArray =
        ByteArrayOutputStream().also { out ->
            NextWordsWriter.write(language, pairs.groupBy({ it.first }, { it.second to it.third }), shown, out, heldBack, twoWords)
        }.toByteArray()

    /**
     * The Turkish table of the tests: `iyi` and `kitap` are words of the made-up pack, `güzel`, `geldim` and `bu` are not, `zzzq` is no word.
     * Its second level (design 7.33): behind `çok yapacak` comes `iyi`, 91 times of 100.
     */
    fun turkishNextWords(): NextWords = nextWords(
        "tr",
        Triple("çok", "güzel", 90L), Triple("çok", "iyi", 80L), Triple("çok", "zzzq", 70L),
        Triple("ben", "geldim", 50L), Triple("yapacak", "kitap", 40L),
        Triple("", "bu", 60L), Triple("", "iyi", 30L),
        twoWords = listOf(TwoWords("çok", "yapacak", 100, listOf("iyi" to 91L))),
    )

    /**
     * The English table of the tests; `I` is shown with its capital. Its second level (design
     * 7.33): behind `a nice` comes `day` 60 times of 100 and `guy` 20, behind `the difference`
     * `between` 34 of 100 (under the share of a strong guess), behind `soon as` `i` 40 and
     * `possible` 30. The pairs behind `nice`, `difference` and `as` name other words.
     */
    fun englishNextWords(): NextWords = nextWords(
        "en",
        Triple("very", "good", 90L), Triple("when", "i", 80L), Triple("", "in", 70L), Triple("", "the", 60L),
        Triple("nice", "one", 40L), Triple("nice", "day", 10L), Triple("difference", "is", 30L), Triple("as", "people", 50L),
        shown = mapOf("i" to "I"),
        twoWords = listOf(
            TwoWords("a", "nice", 100, listOf("day" to 60L, "guy" to 20L)),
            TwoWords("the", "difference", 100, listOf("between" to 34L)),
            TwoWords("soon", "as", 100, listOf("i" to 40L, "possible" to 30L)),
        ),
    )

    /** The words of the second level of [englishNextWords] and of its new pairs, as a list of English would count them. */
    val phraseWords = mapOf("en day" to 100, "en guy" to 60, "en one" to 150, "en between" to 90, "en is" to 240, "en people" to 130, "en possible" to 110)

    private fun entry(key: String, surface: String, count: Long): PackEntry {
        val parts = key.split('|')
        return PackEntry(parts[0], parts.drop(1), surface, count)
    }
}

/** A dictionary for tests that only says which language its suggestions belong to. */
class LanguageOnly(locale: java.util.Locale) : Dictionary("test", locale) {
    override fun getSuggestions(
        composedData: ComposedData, ngramContext: NgramContext, proximityInfoHandle: Long,
        settingsValuesForSuggestion: SettingsValuesForSuggestion, sessionId: Int, weightForLocale: Float,
        inOutWeightOfLangModelVsSpatialModel: FloatArray,
    ): ArrayList<SuggestedWordInfo>? = null

    override fun isInDictionary(word: String) = false
}
