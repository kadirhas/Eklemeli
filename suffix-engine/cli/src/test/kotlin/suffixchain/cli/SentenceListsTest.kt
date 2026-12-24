package suffixchain.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The sentence's language of a word on the bench (design 7.26), on a made-up session. */
class SentenceListsTest {
    private val typed = listOf(
        MadeUpReplay.TypedWord("wjst", bar = listOf("WJST" to "heliboard"), stock = true),
        MadeUpReplay.TypedWord("today"),
        MadeUpReplay.TypedWord("wjst"),
    )
    private val sessions = RecordingFile.read(MadeUpReplay.linesTyped(typed).asSequence())
    private val cases = MadeUpReplay.replayTyped(typed, mapOf("today" to 180)).cases.cases
    private val whole = cases.filter { it.sort == Sort.WHOLE }
    private val words = LanguageWords.of(sessions)

    @Test
    fun everyWholeWordIsTiedToItsOwnWordLine() {
        val ties = SentenceLists.tie(cases, words)
        assertEquals(listOf(0, 1, 2), whole.map { ties[it] })
        // the same letters typed twice are two lines: the one written in capitals, then the one left as typed
        assertEquals(listOf("WJST", "today", "wjst"), whole.map { words[ties.getValue(it)].written })
    }

    @Test
    fun aWordWithoutALineOfItsOwnIsNotTied() {
        val ties = SentenceLists.tie(cases, words.drop(1))
        assertNull(ties[whole[0]])
        assertEquals(listOf(0, 1), whole.drop(1).map { ties[it] })
    }

    @Test
    fun aSpellingIsAskedOfTheListOfTheLanguageTheSentenceWasReadAs() {
        val lists = mapOf("en" to mapOf("WJST" to 100), "tr" to mapOf("wjst" to 5))
        val sentence = SentenceLists(lists, listOf("en", "tr", null), words)
        assertEquals(true, sentence.has(cases, whole[0], "WJST"))
        assertEquals(false, sentence.has(cases, whole[1], "WJST"))
        // no language was read for the third word: nobody can say
        assertNull(sentence.has(cases, whole[2], "WJST"))
        // a language without a list here
        assertNull(SentenceLists(lists, listOf("sv", "sv", "sv"), words).has(cases, whole[0], "WJST"))
        assertEquals(3 to 2, sentence.tiedOf(cases))
    }

    @Test
    fun theLanguageOfAWordIsTheOneReadFromTheWordsBeforeIt() {
        // every word counts for English alone: the first is read under the keyboard's first language, the rest as English
        val counts = { _: String -> mapOf("en" to 200) }
        val read = SentenceLists.languages(words, counts, listOf("tr", "en"))
        assertEquals("tr", read[0])
        assertEquals("en", read.last())
    }

    @Test
    fun aWordsCountIsAskedOfTheListOfTheLanguageTheSentenceWasReadAs() {
        // design 7.27: how common a word is where the sentence is; below 0 where it is no word there
        val lists = mapOf("en" to mapOf("in" to 240, "Ib" to 90), "tr" to mapOf("in" to 3))
        val sentence = SentenceLists(lists, listOf("en", "tr", null), words, packLanguage = "tr", packKnows = { it == "ib" })
        assertEquals(240, sentence.count(cases, whole[0], "in"))
        // an entry with a capital is a name or an abbreviation: the small letters are no word
        assertEquals(-1, sentence.count(cases, whole[0], "ib"))
        assertEquals(3, sentence.count(cases, whole[1], "in"))
        // the pack knows a word that its language's list does not count: a word, and too rare to be written
        assertEquals(0, sentence.count(cases, whole[1], "ib"))
        assertNull(sentence.count(cases, whole[2], "in"))
    }
}
