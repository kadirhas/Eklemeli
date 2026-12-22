package suffixchain.cli

import suffixchain.engine.Sentences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NextPlacesTest {
    companion object {
        fun lines(): List<String> =
            NextPlacesTest::class.java.getResource("/made-up-recording-0.15.txt")!!.readText(Charsets.UTF_8).lines().filter { it.isNotEmpty() }

        fun places(lines: List<String> = lines()): NextPlaces.Places = NextPlaces.of(RecordingFile.read(lines.asSequence()))
    }

    private val all = places()
    private fun place(word: String) = all.kept.single { it.word == word }

    @Test
    fun thePlacesAreCounted() {
        assertEquals(11, all.wordLines)
        assertEquals(1, all.takenBack)
        assertEquals(1, all.notLetters)
        assertEquals(listOf("bugün", "çok", "güzel", "geldi", "var", "very", "good", "to", "see"), all.kept.map { it.word })
    }

    @Test
    fun theWordBeforeIsReadAsTheKeyboardWould() {
        assertEquals(Sentences.START, place("bugün").before)
        assertEquals("bugün", place("çok").before)
        assertEquals("çok", place("güzel").before) // across the comma
        assertNull(place("var").before) // behind a word with a digit
        assertEquals(Sentences.START, place("very").before) // behind the line break
        assertEquals("very", place("good").before)
    }

    @Test
    fun aWordTypedAgainCountsOnceWithTheBarOfItsFirstLetter() {
        val again = place("geldi")
        assertEquals("güzel", again.before)
        assertEquals(listOf("oldu", "olur", "ama"), again.barBefore!!.words)
        assertTrue(again.barAfter.isEmpty())
        assertTrue(again.behindTap)
    }

    @Test
    fun theBarsWhileTypingAreKeptForAWordTypedStraightThrough() {
        val first = place("bugün")
        assertEquals(listOf("bu", "bir", "ben"), first.barAfter.getValue(1).words)
        assertEquals("b", first.barAfter.getValue(1).typed)
        assertEquals(listOf("bunu", "bulut", "buna"), first.barAfter.getValue(2).words)
        assertEquals("bu", first.barAfter.getValue(2).typed)
        assertEquals(3, first.barAfter.getValue(1).places)
    }

    @Test
    fun theBarBeforeTheFirstLetterIsSplitByKind() {
        val first = place("bugün")
        assertEquals(listOf("Ben", "Bu", "Bir"), first.barBefore!!.words)
        assertEquals(listOf("Ben"), first.stockBefore)
        assertEquals(listOf("Bu", "Bir"), first.fillBefore)
        assertEquals(listOf("much", "well", "nice", "big"), place("good").stockBefore)
        assertEquals(listOf("much", "well", "nice"), place("good").barBefore!!.words)
        assertEquals(listOf("iyi", "da"), place("güzel").stockBefore) // the table's own entry is no guess of HeliBoard's
    }

    @Test
    fun aTappedWordHasNoEngineLine() {
        assertTrue(place("güzel").tapped)
        assertNull(place("güzel").packSentence)
        assertEquals(true, place("çok").packSentence)
        assertEquals(false, place("good").packSentence)
        assertFalse(place("good").tapped)
    }

    @Test
    fun theSessionsLanguagesAndTheBarsLanguageAreKept() {
        assertEquals(listOf("tr", "en"), place("good").languages)
        assertEquals("en", place("good").lang)
        assertEquals("tr", place("güzel").lang)
        val older = places(lines().map { it.replace(Regex(""","lang":"[a-z]+""""), "") })
        assertNull(older.kept.first().lang)
    }

    @Test
    fun theWordsBeforeAreTheKeptOnes() = assertEquals(listOf("güzel", "geldi", "var", "very"), place("good").wordsBefore)
}
