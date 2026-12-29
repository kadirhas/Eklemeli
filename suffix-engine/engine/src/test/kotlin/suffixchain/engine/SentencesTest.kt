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

    /** The second word back (design 7.33), read by the rules of the first. */
    @Test
    fun theSecondWordBack() {
        assertEquals("soon", Sentences.before("as soon as ")!!.twoBack)
        assertEquals("as", Sentences.before("as soon as ")!!.word)
        assertEquals("nice", Sentences.before("have a nice, day ")!!.twoBack) // across a comma
        assertEquals(Sentences.START, Sentences.before("Done. Thank ")!!.twoBack) // the sentence's first word
        assertEquals(Sentences.START, Sentences.before("thank ")!!.twoBack) // the text's start
        assertNull(Sentences.before("in 2024 we ")!!.twoBack) // a number between
        assertEquals("we", Sentences.before("in 2024 we ")!!.word)
        assertNull(Sentences.before("0nd then ")!!.twoBack) // a word that touches a digit
        assertNull(Sentences.before("a@b then ")!!.twoBack)
        assertNull(Sentences.before("yol/ then ")!!.twoBack)
        assertNull(Sentences.before("Done. ")!!.twoBack) // word is START
        assertEquals(Sentences.START, Sentences.before("Done. ")!!.word)
        assertNull(Sentences.before("win10 ")) // as wordBefore
    }

    @Test
    fun theSecondWordBackKeepsItsCapitalsAndItsApostrophe() {
        assertEquals("Thank", Sentences.before("Thank you")!!.twoBack)
        assertEquals("don't", Sentences.before("I don’t know ")!!.twoBack)
        assertEquals("Ankara'ya", Sentences.before("(Ankara'ya) gittim ")!!.twoBack)
        assertEquals(Sentences.START, Sentences.before("Geldim!\n'evet' ")!!.twoBack)
    }

    @Test
    fun theWordBeforeIsTheFirstOfTheTwo() {
        for (t in listOf("", "çok, ", "saat 5 ", "abc123 ", "Geldim. ", "I don’t ", "Bu IŞIK ", "a_b ", "in 2024 we ")) {
            assertEquals(Sentences.before(t)?.word, Sentences.wordBefore(t), t)
        }
    }
}
