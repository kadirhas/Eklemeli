// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import helium314.keyboard.latin.NgramContext
import helium314.keyboard.latin.common.ComposedData
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.settings.SettingsValuesForSuggestion
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import suffixchain.engine.EngineOptions
import suffixchain.engine.LanguagePack
import suffixchain.engine.PackEntry
import suffixchain.engine.StemRule
import suffixchain.engine.SuffixEngine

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
    )

    fun engine(): SuffixEngine = SuffixEngine(LanguagePack.of("tr", entries, rule, plainLetters), EngineOptions(slots = 6))

    /** [engine] with the words for typing without the Turkish letters. */
    fun engineForPlainTyping(): SuffixEngine = SuffixEngine(LanguagePack.of("tr", entries + plainEntries, rule, plainLetters), EngineOptions(slots = 6))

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
