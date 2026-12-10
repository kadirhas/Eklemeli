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

    @Test
    fun nameChainsCarryTheMarkWhereItBelongs() {
        val entries = listOf(
            entry("masa#Noun", "masa", 100), entry("masa#Noun|Dat", "masaya", 40), entry("masa#Noun|A3pl", "masalar", 30),
            entry("masa#Noun|P1sg", "masam", 20), entry("masa#Noun|A3pl|Dat", "masalara", 6),
            entry("kasa#Noun", "kasa", 50), entry("kasa#Noun|Dat", "kasaya", 10), entry("kasa#Noun|A3pl", "kasalar", 8),
            entry("kasa#Noun|P1sg", "kasam", 4), entry("kasa#Noun|A3pl|Dat", "kasalara", 2),
            entry("araba#Noun", "araba", 70), entry("araba#Noun|Dat", "arabaya", 25), entry("araba#Noun|A3pl", "arabalar", 12),
            entry("araba#Noun|P1sg", "arabam", 9), entry("araba#Noun|A3pl|Dat", "arabalara", 3),
            entry("başla#Verb", "başla", 100), entry("başla#Verb|Past", "başladı", 50),
            entry("boşla#Verb", "boşla", 10), entry("boşla#Verb|Past", "boşladı", 5),
            entry("taşla#Verb", "taşla", 10), entry("taşla#Verb|Past", "taşladı", 5),
        )
        val kindOf = { ids: List<String> ->
            when (ids.firstOrNull()) {
                "A3pl" -> ChainKind.WITHOUT_MARK
                "P1sg" -> ChainKind.TYPED_MARK_ONLY
                else -> ChainKind.WITH_MARK
            }
        }
        val nouns = ClassChains.build(entries, classes, minLemmas = 3).filter { it.lemma == "${rule.nounMark(0, 0)}" }.associateBy { it.suffixIds }
        val name = rule.nameMark(0, 0)
        val typed = rule.typedNameMark(0, 0)
        val names = ClassChains.buildForNames(entries, classes, '\'', kindOf, minLemmas = 3)
        val byKey = names.associateBy { (listOf(it.lemma) + it.suffixIds).joinToString("|") }
        assertEquals(PackEntry("$name", listOf("Dat"), "$name'ya", 75), byKey["$name|Dat"])
        assertEquals(PackEntry("$name", listOf("A3pl"), "${name}lar", 50), byKey["$name|A3pl"])
        assertEquals(PackEntry("$name", listOf("A3pl", "Dat"), "${name}lara", 11), byKey["$name|A3pl|Dat"])
        assertEquals(PackEntry("$typed", listOf("P1sg"), "$typed'm", 33), byKey["$typed|P1sg"])
        // The name alone: the class's bare stem, with no mark behind it.
        assertEquals(PackEntry("$name", emptyList(), "$name", 220), byKey["$name"])
        assertEquals(5, names.size) // no verb chain
        assertEquals(5, nouns.size)
        for (entry in names) assertEquals(nouns.getValue(entry.suffixIds).count, entry.count, entry.toString())
        assertTrue(names.all { StemRule.isMark(it.surface[0]) && it.surface.drop(1).none(StemRule::isMark) })
        // Sorted by key, as every list of entries is.
        assertEquals(names.sortedBy { (listOf(it.lemma) + it.suffixIds).joinToString("|") }, names)
    }

    @Test
    fun aNameChainSeenWithTooFewLemmasIsDropped() {
        val entries = listOf(entry("masa#Noun|Dat", "masaya", 40), entry("kasa#Noun|Dat", "kasaya", 10), entry("masa#Noun|Loc", "masada", 9))
        val names = ClassChains.buildForNames(entries, classes, '\'', { ChainKind.WITH_MARK }, minLemmas = 2)
        assertEquals(listOf("${rule.nameMark(0, 0)}'ya"), names.map { it.surface })
    }
}
