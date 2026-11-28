package suffixchain.builder

import suffixchain.engine.PackEntry
import suffixchain.engine.StemRule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ClassChainsTest {
    private val rule = StemRule(
        harmony = mapOf('a' to 0, 'ı' to 0, 'e' to 1, 'i' to 1, 'o' to 2, 'u' to 2, 'ö' to 3, 'ü' to 3),
        alternate = listOf(1, 0, 3, 2),
        ending = "aıeioöuü".associateWith { 0 } + "pçtkfhsş".associateWith { 1 },
        otherEnding = 2,
        verbLink = listOf("la", "le", "la", "le"),
    )
    private val classes = StemClasses(rule, nounPos = setOf("Noun", "Adj"), verbPos = setOf("Verb"))

    private fun entry(key: String, surface: String, count: Long): PackEntry {
        val parts = key.split('|')
        return PackEntry(parts[0], parts.drop(1), surface, count)
    }

    private fun build(vararg entries: PackEntry, minLemmas: Int = 1): Map<String, PackEntry> =
        ClassChains.build(entries.toList(), classes, minLemmas).associateBy { (listOf(it.lemma) + it.suffixIds).joinToString("|") }

    @Test
    fun formsOfNounsOfOneClassAddUp() {
        val mark = rule.nounMark(1, 2) // last vowel e or i, ends in a voiced consonant
        val chains = build(
            entry("ev#Noun", "ev", 100), entry("ev#Noun|Acc", "evi", 30), entry("ev#Noun|A3pl", "evler", 20),
            entry("el#Noun", "el", 50), entry("el#Noun|Acc", "eli", 10),
            entry("güzel#Adj", "güzel", 40), entry("güzel#Adj|Acc", "güzeli", 5),
        )
        assertEquals(PackEntry("$mark", emptyList(), "$mark", 190), chains["$mark"])
        assertEquals(PackEntry("$mark", listOf("Acc"), "${mark}i", 45), chains["$mark|Acc"])
        assertEquals(PackEntry("$mark", listOf("A3pl"), "${mark}ler", 20), chains["$mark|A3pl"])
        assertEquals(3, chains.size)
    }

    @Test
    fun aFormInWhichTheStemChangesGivesNothing() {
        val mark = rule.nounMark(0, 1)
        val chains = build(entry("kitap#Noun", "kitap", 100), entry("kitap#Noun|Acc", "kitabı", 60), entry("kitap#Noun|Loc", "kitapta", 20))
        assertEquals(setOf("$mark", "$mark|Loc"), chains.keys)
        assertEquals("${mark}ta", chains.getValue("$mark|Loc").surface)
    }

    @Test
    fun verbsInTheVerbLinkGiveTheVerbChainsOfTheirBase() {
        val mark = rule.verbMark(0)
        val chains = build(
            entry("başla#Verb", "başla", 100), entry("başla#Verb|Past", "başladı", 50), entry("başla#Verb|Prog", "başlıyor", 30),
            entry("yap#Verb", "yap", 500), entry("yap#Verb|Past", "yaptı", 300),
            entry("temizle#Verb|Past", "temizledi", 20),
        )
        assertEquals(PackEntry("$mark", emptyList(), "${mark}la", 100), chains["$mark"])
        assertEquals("${mark}ladı", chains.getValue("$mark|Past").surface)
        assertEquals("${mark}lıyor", chains.getValue("$mark|Prog").surface)
        assertEquals("${rule.verbMark(1)}ledi", chains.getValue("${rule.verbMark(1)}|Past").surface)
        assertEquals(4, chains.size) // nothing from "yap"
    }

    @Test
    fun otherWordTypesStemsWithoutAVowelAndRarerSpellingsAreLeftOut() {
        val chains = build(
            entry("ve#Conj", "ve", 900),
            entry("tv#Noun", "tv", 10), entry("tv#Noun|Acc", "tvyi", 3),
            entry("bura#Noun|Loc~burda", "burda", 40),
        )
        assertTrue(chains.isEmpty(), chains.toString())
    }

    @Test
    fun aChainSeenWithTooFewLemmasIsDropped() {
        val mark = rule.nounMark(1, 2)
        val chains = build(
            entry("ev#Noun|Acc", "evi", 30), entry("el#Noun|Acc", "eli", 10), entry("ev#Noun|Loc", "evde", 9),
            minLemmas = 2,
        )
        assertEquals(setOf("$mark|Acc"), chains.keys)
    }

    @Test
    fun aVeryFrequentLemmaCountsOnlyUpToTheCap() {
        val mark = rule.nounMark(1, 2)
        val chains = ClassChains.build(
            listOf(entry("ev#Noun", "ev", 600), entry("ev#Noun|Acc", "evi", 400), entry("el#Noun|Acc", "eli", 30)),
            classes, minLemmas = 1, lemmaCap = 100,
        ).associateBy { it.suffixIds }
        // "ev" has 1000 occurrences and counts as 100: 60 bare and 40 with the suffix.
        assertEquals(PackEntry("$mark", emptyList(), "$mark", 60), chains[emptyList()])
        assertEquals(PackEntry("$mark", listOf("Acc"), "${mark}i", 70), chains[listOf("Acc")])
    }

    @Test
    fun theMostFrequentSpellingOfAChainWins() {
        val mark = rule.nounMark(0, 0)
        val chains = build(entry("su#Noun|Acc", "suyu", 5), entry("araba#Noun|Acc", "arabayı", 50), entry("masa#Noun|Acc", "masayı", 40))
        assertEquals("${rule.nounMark(2, 0)}yu", chains.getValue("${rule.nounMark(2, 0)}|Acc").surface)
        assertEquals(PackEntry("$mark", listOf("Acc"), "${mark}yı", 90), chains["$mark|Acc"])
    }
}
