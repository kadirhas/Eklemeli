package suffixchain.engine

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NextWordGuessesTest {
    private fun table(language: String, vararg pairs: Triple<String, String, Long>, heldBack: Set<String> = emptySet()): NextWords {
        val followers = pairs.groupBy({ it.first }, { it.second to it.third })
        return NextWords.open(ByteBuffer.wrap(ByteArrayOutputStream().also { NextWordsWriter.write(language, followers, emptyMap(), it, heldBack) }.toByteArray()))
    }

    /** With "Block offensive words" off the keyboard asks for the held-back words too. */
    @Test
    fun heldBackWordsAreGuessesOnlyWhereTheKeyboardAsksForThem() {
        val marked = NextWordGuesses(listOf(table("tr", Triple("çok", "iyi", 40L), Triple("çok", "güzel", 30L), heldBack = setOf("iyi"))))
        assertEquals(listOf("güzel"), marked.after("tr", emptyList(), "çok", known = known)!!.words)
        assertEquals(listOf("iyi", "güzel"), marked.after("tr", emptyList(), "çok", heldBack = true, known = known)!!.words)
    }

    private val guesses = NextWordGuesses(
        listOf(
            table(
                "tr", Triple("çok", "iyi", 40L), Triple("çok", "güzel", 30L), Triple("çok", "çok", 20L), Triple("çok", "zzz", 10L),
                Triple("pek", "zzz", 9L), Triple("pek", "iyi", 8L), Triple(Sentences.START, "bu", 7L), Triple(Sentences.START, "ben", 6L),
            ),
            table("en", Triple("very", "good", 9L), Triple("very", "much", 8L), Triple("the", "end", 7L), Triple(Sentences.START, "the", 6L)),
        ),
    )
    private val known = { word: String, _: String -> word != "zzz" }

    @Test
    fun theSentencesTableAnswers() {
        val answer = guesses.after("tr", listOf("en"), "çok", known = known)!!
        assertEquals("tr", answer.language)
        assertEquals(listOf("iyi", "güzel"), answer.words)
        assertEquals(setOf("tr", "en"), guesses.languages)
    }

    @Test
    fun theWordBeforeItselfIsNoGuess() {
        assertFalse("çok" in guesses.after("tr", emptyList(), "çok", known = known)!!.words)
        assertFalse("çok" in guesses.after("tr", emptyList(), "ÇOK", known = known)!!.words)
    }

    @Test
    fun anUnknownWordIsNoGuess() {
        assertFalse("zzz" in guesses.after("tr", emptyList(), "çok", limit = 9, known = known)!!.words)
        assertTrue("zzz" in guesses.after("tr", emptyList(), "çok", limit = 9) { _, _ -> true }!!.words)
    }

    @Test
    fun theKnownQuestionNamesTheTablesLanguage() {
        val asked = ArrayList<String>()
        guesses.after("tr", listOf("en"), "very") { _, language -> asked.add(language) }
        assertEquals(setOf("en"), asked.toSet())
    }

    @Test
    fun anotherLanguagesTableAnswersWhereTheSentencesHasNothing() {
        val answer = guesses.after("tr", listOf("en"), "very", known = known)!!
        assertEquals("en", answer.language)
        assertEquals(listOf("good", "much"), answer.words)
        assertNull(guesses.after("tr", listOf("en"), "very", otherTables = false, known = known))
        assertNull(guesses.after("tr", listOf("en"), "nowhere", known = known))
    }

    @Test
    fun theStartOfASentenceIsTheSentencesOwn() {
        val answer = guesses.after("tr", listOf("en"), Sentences.START, known = known)!!
        assertEquals("tr", answer.language)
        assertEquals(listOf("bu", "ben"), answer.words)
    }

    /** A sentence in a language that has no table gets no guess: another language's words do not belong in it. */
    @Test
    fun aLanguageWithoutATableGetsNoGuess() {
        assertNull(guesses.after("de", listOf("en"), "very", known = known))
        assertNull(guesses.after("de", listOf("en", "tr"), "çok", letters = "g", known = known))
        assertNull(guesses.after("de", emptyList(), "very", known = known))
        assertNull(guesses.after("de", listOf("en"), Sentences.START, known = known))
        // while a language with a table still gets the other table's answer for a word its own lacks
        assertEquals("en", guesses.after("tr", listOf("en"), "very", known = known)!!.language)
    }

    @Test
    fun aTableIsAskedWhetherItHasAWord() {
        assertTrue(guesses.has("en", "Very"))
        assertFalse(guesses.has("tr", "very"))
        assertFalse(guesses.has("de", "very"))
    }

    @Test fun noWordBeforeNoAnswer() = assertNull(guesses.after("tr", listOf("en"), null, known = known))

    @Test fun typedLettersAreHandedOn() = assertEquals(listOf("güzel"), guesses.after("tr", emptyList(), "çok", letters = "g", known = known)!!.words)

    @Test fun theLimitCountsWhatIsLeft() = assertEquals(listOf("iyi"), guesses.after("tr", emptyList(), "pek", limit = 1, known = known)!!.words)

    @Test fun nothingLeftIsNoAnswer() = assertNull(guesses.after("tr", listOf("en"), "çok", letters = "x", known = known))
}
