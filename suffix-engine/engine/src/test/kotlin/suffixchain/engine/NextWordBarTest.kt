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

    // "ı" and "i" are two letters of Turkish: a word that starts with one does not start with the other.
    @Test
    fun aLearnedWordThatStartsWithTheOtherIIsNoGuess() {
        assertEquals("ısındı", NextWordBar.guess("ı", listOf("iyi"), listOf("ısındı"), word))
        assertEquals("iyi", NextWordBar.guess("i", listOf("ısındı"), listOf("iyi"), word))
        // capitals still do not count: each small letter is found under its own capital
        assertEquals("Işık", NextWordBar.guess("ı", listOf("Işık"), emptyList(), word))
        assertEquals("İyi", NextWordBar.guess("i", listOf("İyi"), emptyList(), word))
        assertEquals("Gelir", NextWordBar.guess("g", listOf("Gelir"), emptyList(), word))
    }

    // "sınır" and "sinir", "kır" and "kir" are different words: one on the bar does not stand for the other.
    @Test
    fun aWordThatDiffersOnlyInItsIIsAnotherWord() {
        assertEquals(
            listOf("sınır", "sinir", "b"),
            NextWordBar.whileTyping(listOf("sinir", "b"), "sınır", word, places = 2, kept = 0, guessFirst = true),
        )
        assertEquals(listOf("kır", "b", "kir", "c"), NextWordBar.beforeWord(listOf("kır", "b"), listOf("kir", "c"), word))
    }

    // The keyboard says how typed letters are compared: one without the Turkish letters lets an i stand for ı.
    @Test
    fun theGuessFollowsTheKeyboardsWayOfComparingTypedLetters() {
        val loose = { word: String, typed: String -> word.startsWith(typed, ignoreCase = true) }
        assertEquals("ısındı", NextWordBar.guess("i", listOf("ısındı"), listOf("iyi"), word, loose))
        assertEquals("iyi", NextWordBar.guess("i", listOf("ısındı"), listOf("iyi"), word))
    }

    // ---- a strong guess from two words before takes the first place (design 7.33) ----

    @Test
    fun aStrongGuessStandsFirstBeforeTwoStockGuesses() =
        assertEquals(listOf("x", "a", "b", "c", "y"), NextWordBar.beforeWord(listOf("a", "b", "c"), listOf("x", "y"), word, strong = true))

    @Test
    fun aStrongGuessThatIsTheSecondStockGuessMovesFirst() {
        assertEquals(listOf("x", "a", "y", "c"), NextWordBar.beforeWord(listOf("a", "x", "c"), listOf("x", "y"), word, strong = true))
        assertEquals(listOf("X", "a", "y", "c"), NextWordBar.beforeWord(listOf("a", "x", "c"), listOf("X", "y"), word, strong = true))
        assertEquals(listOf("x", "b", "y"), NextWordBar.beforeWord(listOf("x", "b"), listOf("x", "y"), word, strong = true))
    }

    // Nothing moves where the keyboard's own first guess is the strong guess already: its own
    // entry keeps the place (and its spelling), so a recording shows the bar as HeliBoard's.
    @Test
    fun aStrongGuessThatIsTheFirstStockGuessLeavesTheBarAsItIs() {
        assertEquals(listOf("X", "b", "y"), NextWordBar.beforeWord(listOf("X", "b"), listOf("x", "y"), word, strong = true))
        assertEquals(NextWordBar.beforeWord(listOf("X", "b", "c"), listOf("x", "y"), word), NextWordBar.beforeWord(listOf("X", "b", "c"), listOf("x", "y"), word, strong = true))
    }

    @Test
    fun thePlaceOfAGuessAmongTheKeptStockGuesses() {
        assertEquals(0, NextWordBar.ownPlace(listOf("X", "b", "c"), "x", word))
        assertEquals(1, NextWordBar.ownPlace(listOf("a", "x", "c"), "X", word))
        assertEquals(-1, NextWordBar.ownPlace(listOf("a", "b", "x"), "x", word)) // the third is not kept in front of the table's guess
        assertEquals(-1, NextWordBar.ownPlace(emptyList<String>(), "x", word))
    }

    @Test
    fun aStrongGuessWithoutStockIsFirstAsBefore() {
        assertEquals(listOf("x", "y", "z"), NextWordBar.beforeWord(emptyList(), listOf("x", "y", "z"), word, strong = true))
        assertEquals(listOf("a", "b"), NextWordBar.beforeWord(listOf("a", "b"), emptyList(), word, strong = true))
    }

    @Test
    fun aGuessThatIsNotStrongKeepsTheThirdPlace() {
        assertEquals(listOf("a", "b", "x", "c", "y"), NextWordBar.beforeWord(listOf("a", "b", "c"), listOf("x", "y"), word, strong = false))
        assertEquals(NextWordBar.beforeWord(listOf("a", "x", "c"), listOf("x", "y"), word), NextWordBar.beforeWord(listOf("a", "x", "c"), listOf("x", "y"), word, strong = false))
    }

    @Test
    fun strongNeedsAGuessOfTheSecondLevelAndTheShare() {
        assertFalse(NextWordBar.strong(0, 200))
        assertFalse(NextWordBar.strong(1, NextWordBar.STRONG_SHARE - 1))
        assertTrue(NextWordBar.strong(1, NextWordBar.STRONG_SHARE))
        assertTrue(NextWordBar.strong(1, 60, least = 60))
        assertFalse(NextWordBar.strong(1, 59, least = 60))
        assertTrue(NextWordBar.STRONG_SHARE >= 60, "the share is not under 30%")
    }
}
