package suffixchain.engine

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NextWordGuessesTest {
    private fun table(
        language: String, vararg pairs: Triple<String, String, Long>, heldBack: Set<String> = emptySet(), twoWords: List<TwoWords> = emptyList(),
        shown: Map<String, String> = emptyMap(),
    ): NextWords {
        val followers = pairs.groupBy({ it.first }, { it.second to it.third })
        return NextWords.open(ByteBuffer.wrap(ByteArrayOutputStream().also { NextWordsWriter.write(language, followers, shown, it, heldBack, twoWords) }.toByteArray()))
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
        assertEquals("en", guesses.table("en")!!.language)
        assertNull(guesses.table("de"))
    }

    @Test fun noWordBeforeNoAnswer() = assertNull(guesses.after("tr", listOf("en"), null, known = known))

    @Test fun typedLettersAreHandedOn() = assertEquals(listOf("güzel"), guesses.after("tr", emptyList(), "çok", letters = "g", known = known)!!.words)

    @Test fun theLimitCountsWhatIsLeft() = assertEquals(listOf("iyi"), guesses.after("tr", emptyList(), "pek", limit = 1, known = known)!!.words)

    @Test fun nothingLeftIsNoAnswer() = assertNull(guesses.after("tr", listOf("en"), "çok", letters = "x", known = known))

    // ---- two words before (design 7.33) ----

    private val englishPairs = arrayOf(
        Triple("nice", "to", 80L), Triple("nice", "and", 70L), Triple("nice", "of", 60L), Triple("nice", "day", 20L), Triple("nice", "guy", 10L),
        Triple("a", "nice", 300L), Triple("as", "i", 50L), Triple("as", "you", 40L), Triple("as", "soon", 30L), Triple("as", "possible", 10L),
        Triple("thank", "you", 90L), Triple("you", "are", 80L), Triple("you", "so", 5L), Triple("very", "very", 50L), Triple("very", "good", 40L),
        Triple("very", "best", 30L), Triple(Sentences.START, "thank", 20L), Triple(Sentences.START, "the", 60L),
    )
    private val englishTwo = listOf(
        TwoWords("a", "nice", 100, listOf("day" to 60L, "guy" to 25L)),
        TwoWords("soon", "as", 100, listOf("i" to 40L, "possible" to 30L)),
        TwoWords("thank", "you", 100, listOf("so" to 40L)),
        TwoWords(Sentences.START, "thank", 50, listOf("you" to 45L)),
        TwoWords("so", "very", 100, listOf("best" to 70L, "good" to 20L)),
        TwoWords("very", "very", 100, listOf("very" to 50L, "good" to 30L)),
    )
    private val turkishTwo = table(
        "tr", Triple("teşekkür", "ederim", 60L), Triple("teşekkür", "etmek", 30L), Triple("çok", "teşekkür", 50L),
        twoWords = listOf(TwoWords("çok", "teşekkür", 100, listOf("ederim" to 91L))),
    )
    private val phrases = NextWordGuesses(listOf(table("en", *englishPairs, twoWords = englishTwo, shown = mapOf("i" to "I")), turkishTwo))
    private val all = { _: String, _: String -> true }

    @Test
    fun theTwoWordsAnswerFirstAndThePairsFillUp() {
        val answer = phrases.after("en", emptyList(), "nice", twoBack = "a", known = all)!!
        assertEquals(listOf("day", "guy", "to"), answer.words)
        assertEquals(2, answer.fromTwo)
        assertEquals(120, answer.share)
        assertEquals("en", answer.language)
    }

    @Test
    fun aWordOfBothLevelsStandsOnce() {
        val answer = phrases.after("en", emptyList(), "nice", limit = 9, twoBack = "a", known = all)!!
        assertEquals(listOf("day", "guy", "to", "and", "of"), answer.words)
        assertEquals(2, answer.fromTwo)
        // and a limit that the two words' own guesses already fill
        val one = phrases.after("en", emptyList(), "nice", limit = 1, twoBack = "a", known = all)!!
        assertEquals(listOf("day"), one.words)
        assertEquals(1, one.fromTwo)
    }

    @Test
    fun withoutASecondWordBackThePairsAnswerAsBefore() {
        val answer = phrases.after("en", emptyList(), "nice", known = all)!!
        assertEquals(listOf("to", "and", "of"), answer.words)
        assertEquals(0, answer.fromTwo)
        assertEquals(0, answer.share)
    }

    @Test
    fun twoWordsTheTableLacksLeaveThePairs() {
        val answer = phrases.after("en", emptyList(), "nice", twoBack = "the", known = all)!!
        assertEquals(listOf("to", "and", "of"), answer.words)
        assertEquals(0, answer.fromTwo)
        assertEquals(0, answer.share)
        val unknownWord = phrases.after("en", emptyList(), "nice", twoBack = "zzzq", known = all)!!
        assertEquals(listOf("to", "and", "of"), unknownWord.words)
    }

    /** The share that decides the guess's place is the share of the word that is shown, not of a better one that is no guess. */
    @Test
    fun aHeldBackOrUnknownBestFollowerLeavesTheNextWithItsOwnShare() {
        val marked = NextWordGuesses(listOf(table("en", *englishPairs, twoWords = englishTwo, heldBack = setOf("best"))))
        val held = marked.after("en", emptyList(), "very", twoBack = "so", known = all)!!
        assertEquals("good", held.words[0])
        assertEquals(40, held.share)
        assertEquals(1, held.fromTwo)
        val asked = marked.after("en", emptyList(), "very", twoBack = "so", heldBack = true, known = all)!!
        assertEquals("best", asked.words[0])
        assertEquals(140, asked.share)
        assertEquals(2, asked.fromTwo)
        val unknown = phrases.after("en", emptyList(), "very", twoBack = "so") { word, _ -> word != "best" }!!
        assertEquals("good", unknown.words[0])
        assertEquals(40, unknown.share)
        // nothing of the two words is left: the pairs answer, and no share
        val none = phrases.after("en", emptyList(), "very", twoBack = "so") { word, _ -> word != "best" && word != "good" }
        assertNull(none)
        val pairsOnly = phrases.after("en", emptyList(), "you", twoBack = "thank") { word, _ -> word != "so" }!!
        assertEquals(listOf("are"), pairsOnly.words)
        assertEquals(0, pairsOnly.fromTwo)
        assertEquals(0, pairsOnly.share)
    }

    @Test
    fun theWordBeforeItselfIsNoGuessOnTheSecondLevel() {
        val answer = phrases.after("en", emptyList(), "Very", twoBack = "very", known = all)!!
        assertEquals(listOf("good", "best"), answer.words)
        assertEquals(1, answer.fromTwo)
        assertEquals(60, answer.share)
    }

    @Test
    fun typedLettersAskBothLevels() {
        assertEquals(listOf("I", "possible", "you"), phrases.after("en", emptyList(), "as", twoBack = "soon", known = all)!!.words)
        val typed = phrases.after("en", emptyList(), "as", letters = "p", twoBack = "soon", known = all)!!
        assertEquals(listOf("possible"), typed.words)
        assertEquals(1, typed.fromTwo)
        assertEquals(60, typed.share)
        val pairs = phrases.after("en", emptyList(), "as", letters = "y", twoBack = "soon", known = all)!!
        assertEquals(listOf("you"), pairs.words)
        assertEquals(0, pairs.fromTwo)
        assertEquals(0, pairs.share)
    }

    @Test
    fun theStartOfASentenceAsksNoSecondLevel() {
        val answer = phrases.after("en", emptyList(), Sentences.START, twoBack = "thank", known = all)!!
        assertEquals(listOf("the", "thank"), answer.words)
        assertEquals(0, answer.fromTwo)
    }

    @Test
    fun aFirstWordIsAskedWithTheSentencesStart() {
        val answer = phrases.after("en", emptyList(), "Thank", twoBack = Sentences.START, known = all)!!
        assertEquals(listOf("you"), answer.words)
        assertEquals(1, answer.fromTwo)
        assertEquals(180, answer.share)
    }

    @Test
    fun anotherLanguagesTableAnswersWithItsOwnTwoWords() {
        val answer = phrases.after("en", listOf("tr"), "teşekkür", twoBack = "çok", known = all)!!
        assertEquals("tr", answer.language)
        assertEquals(listOf("ederim", "etmek"), answer.words)
        assertEquals(1, answer.fromTwo)
        assertEquals(182, answer.share)
        assertNull(phrases.after("en", listOf("tr"), "teşekkür", otherTables = false, twoBack = "çok", known = all))
    }

    @Test
    fun capitalsInTheTwoWordsBeforeAreFound() {
        val answer = phrases.after("en", emptyList(), "You", twoBack = "Thank", known = all)!!
        assertEquals(listOf("so", "are"), answer.words)
        assertEquals(1, answer.fromTwo)
        assertEquals(80, answer.share)
        assertEquals(182, NextWordGuesses(listOf(turkishTwo)).after("tr", emptyList(), "TEŞEKKÜR", twoBack = "Çok", known = all)!!.share)
    }
}
