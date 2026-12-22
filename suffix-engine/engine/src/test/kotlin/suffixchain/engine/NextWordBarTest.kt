package suffixchain.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NextWordBarTest {
    private val word = { it: String -> it }

    @Test fun theTablesBestTakesTheThirdPlace() = assertEquals(listOf("a", "b", "x", "c", "y"), NextWordBar.beforeWord(listOf("a", "b", "c"), listOf("x", "y"), word))

    @Test fun aWordOfBothListsStandsOnce() = assertEquals(listOf("a", "b", "y", "x"), NextWordBar.beforeWord(listOf("a", "b"), listOf("a", "y", "x"), word))

    @Test fun withoutStockTheTableFillsTheBar() = assertEquals(listOf("x", "y", "z"), NextWordBar.beforeWord(emptyList(), listOf("x", "y", "z"), word))

    @Test fun withOneStockGuessTheTableFollows() = assertEquals(listOf("a", "x", "y"), NextWordBar.beforeWord(listOf("a"), listOf("x", "y"), word))

    @Test fun withoutATableTheStockStays() = assertEquals(listOf("a", "b", "c"), NextWordBar.beforeWord(listOf("a", "b", "c"), emptyList(), word))

    @Test
    fun behindAFormTheTablesWordComesFirst() {
        assertEquals(listOf("x", "a", "b"), NextWordBar.behindForm(listOf("x", "y"), listOf("a", "b"), word))
        assertEquals(listOf("a"), NextWordBar.behindForm(emptyList(), listOf("a"), word))
        assertEquals(listOf("a", "b"), NextWordBar.behindForm(listOf("a"), listOf("a", "b"), word))
    }

    @Test
    fun aLearnedPairComesBeforeTheTables() {
        assertEquals("Gelir", NextWordBar.guess("g", listOf("ev", "Gelir"), listOf("güzel"), word))
        assertEquals("güzel", NextWordBar.guess("g", listOf("ev", "g"), listOf("güzel"), word))
        assertNull(NextWordBar.guess("g", listOf("ev"), emptyList(), word))
    }

    @Test
    fun theGuessStandsBesideTodaysFirst() =
        assertEquals(listOf("a", "x", "b", "c"), NextWordBar.whileTyping(listOf("a", "b", "c"), "x", word, places = 2, kept = 0, guessFirst = false))

    @Test
    fun theGuessCanStandFirst() =
        assertEquals(listOf("x", "a", "b", "c"), NextWordBar.whileTyping(listOf("a", "b", "c"), "x", word, places = 2, kept = 0, guessFirst = true))

    @Test
    fun aKeptEntryKeepsItsPlace() {
        assertEquals(listOf("fix", "x", "a"), NextWordBar.whileTyping(listOf("fix", "a"), "x", word, 2, kept = 1, guessFirst = true))
        assertEquals(listOf("fix", "a"), NextWordBar.whileTyping(listOf("fix", "a"), "x", word, 2, kept = 1, guessFirst = false))
    }

    @Test
    fun withOnePlaceTheOrderDecides() {
        assertEquals(listOf("a", "b"), NextWordBar.whileTyping(listOf("a", "b"), "x", word, places = 1, kept = 0, guessFirst = false))
        assertEquals(listOf("x", "a", "b"), NextWordBar.whileTyping(listOf("a", "b"), "x", word, places = 1, kept = 0, guessFirst = true))
    }

    @Test
    fun aFreePlaceTakesTheGuess() {
        assertEquals(listOf("x"), NextWordBar.whileTyping(emptyList(), "x", word, 2, 0, false))
        assertEquals(listOf("fix", "x"), NextWordBar.whileTyping(listOf("fix"), "x", word, 2, 1, false))
    }

    @Test
    fun aGuessAlreadyShownChangesNothing() {
        assertEquals(listOf("a", "x", "b"), NextWordBar.whileTyping(listOf("a", "x", "b"), "x", word, 2, 0, true))
        assertEquals(listOf("a", "X", "b"), NextWordBar.whileTyping(listOf("a", "X", "b"), "x", word, 2, 0, true))
    }

    @Test fun aGuessFurtherBackMovesUp() = assertEquals(listOf("a", "x", "b"), NextWordBar.whileTyping(listOf("a", "b", "x"), "x", word, 2, 0, false))

    @Test
    fun noPlaceNoGuess() {
        assertEquals(listOf("fix", "a"), NextWordBar.whileTyping(listOf("fix", "a"), "x", word, places = 1, kept = 1, guessFirst = true))
        assertEquals(listOf("a"), NextWordBar.whileTyping(listOf("a"), null, word, 2, 0, true))
    }

    @Test
    fun theOrderTurnsWithTheTypedLetters() {
        assertFalse(NextWordBar.guessFirst(NextWordBar.GUESS_FIRST_FROM - 1))
        assertTrue(NextWordBar.guessFirst(NextWordBar.GUESS_FIRST_FROM))
    }
}
