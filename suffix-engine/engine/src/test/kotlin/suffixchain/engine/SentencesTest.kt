package suffixchain.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SentencesTest {
    @Test
    fun aLineIsSplitIntoSentencesOfWords() = assertEquals(
        listOf(listOf("Ben", "geldim"), listOf("Sen", "de", "gel"), listOf("don't", "go")),
        Sentences.of("Ben geldim. Sen de, gel! - don’t go"),
    )

    @Test
    fun digitsAndMarksOnlySeparate() = assertEquals(listOf(listOf("saat", "te", "gel")), Sentences.of("saat 5'te (gel)"))

    @Test
    fun aLineWithoutWordsHasNoSentence() = assertEquals(emptyList(), Sentences.of("... 12 - ?!"))

    @Test
    fun theWordIsReadAcrossAComma() {
        for (t in listOf("çok, ", "çok: ", "çok; ", "çok \"", "(çok) ", "çok 🙂 ", "çok")) assertEquals("çok", Sentences.wordBefore(t), t)
    }

    @Test
    fun anEmptyFieldStartsASentence() {
        for (t in listOf("", "  ", "Geldim. ", "Geldim?\n", "geldim\n", "Geldim... ", "Geldim! \"", "Geldim… ")) {
            assertEquals(Sentences.START, Sentences.wordBefore(t), t)
        }
    }

    @Test
    fun aNumberBeforeTheCursorIsNoWord() {
        for (t in listOf("saat 5 ", "çok 12, ")) assertNull(Sentences.wordBefore(t), t)
    }

    @Test
    fun aWordGluedToADigitIsNoWord() {
        for (t in listOf("abc123 ", "ali@ornek ", "a_b ", "yol/iz ", "ornek@ ", "5'te ")) assertNull(Sentences.wordBefore(t), t)
    }

    @Test
    fun anApostropheStaysInsideTheWord() {
        assertEquals("don't", Sentences.wordBefore("I don’t "))
        assertEquals("Ankara'ya", Sentences.wordBefore("Ankara'ya "))
        assertEquals("geldim", Sentences.wordBefore("'geldim' "))
    }

    @Test
    fun theWordKeepsItsCapitals() = assertEquals("IŞIK", Sentences.wordBefore("Bu IŞIK "))
}
