package suffixchain.cli

import suffixchain.engine.NextWordGuesses
import suffixchain.engine.NextWords
import suffixchain.engine.NextWordsWriter
import suffixchain.engine.Sentences
import suffixchain.engine.TwoWords
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PhraseReportTest {
    private fun table(language: String, pairs: List<Triple<String, String, Long>>, twoWords: List<TwoWords>, shown: Map<String, String> = emptyMap()): NextWords {
        val followers = pairs.groupBy({ it.first }, { it.second to it.third })
        return NextWords.open(ByteBuffer.wrap(ByteArrayOutputStream().also { NextWordsWriter.write(language, followers, shown, it, twoWords = twoWords) }.toByteArray()))
    }

    private val guesses = NextWordGuesses(
        listOf(
            table(
                "en",
                listOf(
                    Triple("nice", "to", 80L), Triple("nice", "day", 20L), Triple("a", "nice", 300L), Triple("have", "a", 100L),
                    Triple("difference", "is", 40L), Triple("difference", "between", 20L), Triple("the", "difference", 50L),
                    Triple(Sentences.START, "the", 90L), Triple(Sentences.START, "thank", 50L), Triple("thank", "you", 90L), Triple("thank", "god", 10L),
                    Triple("as", "you", 60L), Triple("as", "i", 50L), Triple("far", "as", 70L),
                ),
                listOf(
                    TwoWords("a", "nice", 100, listOf("day" to 60L)), TwoWords("the", "difference", 100, listOf("between" to 34L)),
                    TwoWords(Sentences.START, "thank", 50, listOf("you" to 45L)), TwoWords("far", "as", 100, listOf("i" to 55L)),
                ),
                shown = mapOf("i" to "I"),
            ),
            table("tr", listOf(Triple("teşekkür", "ederim", 60L), Triple("çok", "teşekkür", 50L)), listOf(TwoWords("çok", "teşekkür", 100, listOf("ederim" to 91L)))),
        ),
    )
    private val all = { _: String, _: String -> true }

    private fun line(phrase: String, share: Int = 100, known: (String, String) -> Boolean = all) =
        PhraseReport.lines("en", listOf("tr"), listOf(phrase), guesses, share, known).single()

    @Test
    fun aPhrasesLastWordIsFirstAndStrong() {
        val line = line("have a nice day")
        assertEquals("have a nice day", line.phrase)
        assertEquals(listOf("day", "to"), line.bar)
        assertTrue(line.first && line.strong)
        assertFalse(line.pairsFirst)
        // a word the table shows with its capital is the phrase's word
        assertTrue(line("as far as i").first)
        assertEquals(listOf("I", "you"), line("as far as i").bar)
    }

    @Test
    fun aWeakLastWordIsFirstButNotStrong() {
        val line = line("the difference between")
        assertTrue(line.first)
        assertFalse(line.strong)
        assertTrue(line("the difference between", share = 60).strong)
    }

    @Test
    fun aPhraseOfTwoWordsIsAskedBehindTheSentencesStart() {
        val line = line("thank you")
        assertEquals(listOf("you", "god"), line.bar)
        assertTrue(line.first && line.strong && line.pairsFirst)
    }

    @Test
    fun aPhraseTheTableCannotAnswerCountsAsNotFirst() {
        val line = line("zzz qqq www")
        assertEquals(emptyList(), line.bar)
        assertFalse(line.first || line.strong || line.pairsFirst)
        // and a last word the keyboard does not know is no guess
        val unknown = line("have a nice day") { word, _ -> word != "day" }
        assertEquals(listOf("to"), unknown.bar)
        assertFalse(unknown.first || unknown.strong)
    }

    @Test
    fun pairsFirstIsWhatThePairsAloneShow() {
        assertTrue(line("nice to").pairsFirst) // behind the start and `nice` the table has no two words: the pairs answer
        assertTrue(line("nice to").first)
        assertFalse(line("nice to").strong)
        assertFalse(line("the difference between").pairsFirst) // the pairs say `is`
    }

    @Test
    fun anotherLanguagesPhraseIsAnsweredByItsTable() {
        val line = PhraseReport.lines("tr", listOf("en"), listOf("çok teşekkür ederim"), guesses, 100, all).single()
        assertTrue(line.first && line.strong && line.pairsFirst)
    }

    @Test
    fun theReportCountsEveryPhraseAndSpellsOutItsLine() {
        val english = PhraseReport.lines("en", listOf("tr"), listOf("have a nice day", "the difference between", "thank you", "zzz qqq www"), guesses, 100, all)
        val turkish = PhraseReport.lines("tr", listOf("en"), listOf("çok teşekkür ederim"), guesses, 100, all)
        val text = PhraseReport.text(mapOf("en" to english, "tr" to turkish), 100, atLeast = 4)
        assertTrue("en: phrases 4 | first 3 | first with the pairs alone 1 | strong 2" in text, text)
        assertTrue("tr: phrases 1 | first 1 | first with the pairs alone 1 | strong 1" in text, text)
        assertTrue("all: phrases 5 | first 4 | first with the pairs alone 2 | strong 3" in text, text)
        // Turkish has as many first with the pairs alone: not more
        assertTrue("at least 4 of 5 first, and in each language more than with the pairs alone: NOT met" in text, text)
        assertTrue("have a nice day: day · to | first | strong" in text, text)
        val met = PhraseReport.text(mapOf("en" to english), 100, atLeast = 3)
        assertTrue("at least 3 of 4 first, and in each language more than with the pairs alone: met" in met, met)
        assertTrue("NOT met" in PhraseReport.text(mapOf("en" to english), 100, atLeast = 4))
    }
}
