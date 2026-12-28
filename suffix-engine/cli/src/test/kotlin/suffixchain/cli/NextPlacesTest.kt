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

    // ---- found by reading the code in the night of 2026-12-23: each failed before its fix ----

    private val head = lines().take(2) // the session line and the field line
    private fun key(out: String) = """{"e":"key","t":1,"c":${out[0].code},"out":"$out","x":100,"y":100,"repeat":false,"popup":false}"""
    private fun typed(word: String) = "$word ".map { key(it.toString()) }
    private fun bar(vararg words: Pair<String, String>) =
        """{"e":"bar","t":1,"words":[${words.joinToString(",") { """{"w":"${it.first}","kind":"${it.second}","own":false}""" }}],"of":${words.size},""" +
            """"willWrite":-1,"stock":false,"ms":30,"shown":[${words.indices.filter { words[it].second != "typed" }.joinToString(",")}],"lang":"tr"}"""
    private fun word(typed: String, written: String = typed, by: String = "typed") =
        """{"e":"word","t":1,"typed":"$typed","written":"$written","by":"$by","sep":" "}"""
    private fun tap(form: String) = """{"e":"pick","t":1,"slot":0,"w":"$form","kind":"continuation","open":true,"autoSpace":true}"""
    private fun backspace(deleted: String, what: String = "letter") = """{"e":"backspace","t":1,"deleted":"$deleted","what":"$what","repeat":false}"""

    // A tapped word of the pack's language gets its space and is finished: the keyboard writes a
    // `pick` line and no `word` line for it (the made-up file once held a pair no phone writes).
    @Test
    fun aTappedFormWithItsSpaceIsAPlaceWithoutAWordLine() {
        assertTrue(lines().none { "\"by\":\"pick\"" in it && "\"written\":\"güzel\"" in it })
        val after = place("geldi")
        assertEquals("güzel", after.before)
        assertEquals(listOf("oldu", "olur", "ama"), after.barBefore!!.words)
        assertTrue(after.behindTap)
        assertFalse(after.tapped)
        assertEquals(listOf("iyi", "da", "güzel"), place("güzel").barBefore!!.words)
    }

    @Test
    fun lettersTypedBeforeATapBelongToTheTappedWord() {
        val lines = head + typed("bir") + word("bir") + bar("gün" to "heliboard") +
            key("g") + bar("g" to "typed", "gel" to "continuation") + key("e") + key("l") + tap("geliyorum") +
            bar("ama" to "heliboard", "ve" to "heliboard") + typed("var") + word("var")
        val read = places(lines)
        assertEquals(listOf("bir", "geliyorum", "var"), read.kept.map { it.word })
        val tapped = read.kept[1]
        assertEquals("bir", tapped.before)
        assertEquals(listOf("gün"), tapped.barBefore!!.words)
        assertFalse(tapped.tapped) // letters were typed first
        val after = read.kept[2]
        assertEquals("geliyorum", after.before)
        assertEquals(listOf("ama", "ve"), after.barBefore!!.words)
        assertTrue(after.behindTap)
    }

    // The automatic space deleted: the keyboard takes the tapped word up again, and its `word` line follows.
    @Test
    fun aTappedFormTypedOnAfterItsSpaceWasDeletedCountsOnce() {
        val lines = head + typed("bir") + word("bir") + bar("gün" to "heliboard") +
            key("y") + key("a") + key("p") + tap("yaptı") + backspace(" ") +
            """{"e":"undo","t":1,"what":"autospace","back":"yaptı"}""" + key("m") + key(" ") + word("yaptım") + typed("var") + word("var")
        val read = places(lines)
        assertEquals(listOf("bir", "yaptım", "var"), read.kept.map { it.word })
        assertEquals(1, read.takenBack)
        assertEquals("bir", read.kept[1].before)
        assertEquals(listOf("gün"), read.kept[1].barBefore!!.words)
        assertEquals("yaptım", read.kept[2].before)
        assertFalse(read.kept[2].behindTap)
    }

    // Since 0.22.0 a word tapped as HeliBoard's own suggestion gets its space at once too. The keyboard
    // writes a `pick` line that is not open, and a `word` line without a separator: the space is the tap's.
    private fun stockTap(form: String) = """{"e":"pick","t":1,"slot":0,"w":"$form","kind":"heliboard","open":false,"autoSpace":true}"""
    private fun tappedWord(typed: String, written: String) = """{"e":"word","t":1,"typed":"$typed","written":"$written","by":"pick","sep":""}"""

    @Test
    fun aStockWordTappedWithItsSpaceIsTheWordBeforeTheNext() {
        val lines = head + typed("bir") + word("bir") + key("h") + key("e") + stockTap("hello") + tappedWord("he", "hello") +
            typed("var") + word("var")
        val read = places(lines)
        assertEquals(listOf("bir", "hello", "var"), read.kept.map { it.word })
        assertEquals("hello", read.kept[2].before)
        assertTrue(read.kept[2].behindTap)
    }

    @Test
    fun aStockWordTypedOnAfterItsSpaceWasDeletedCountsOnce() {
        val lines = head + typed("bir") + word("bir") + key("h") + key("e") + stockTap("hello") + tappedWord("he", "hello") +
            backspace(" ") + """{"e":"undo","t":1,"what":"autospace","back":"hello"}""" + key("s") + key(" ") + word("hellos") +
            typed("var") + word("var")
        val read = places(lines)
        assertEquals(listOf("bir", "hellos", "var"), read.kept.map { it.word })
        assertEquals("bir", read.kept[1].before)
        assertEquals("hellos", read.kept[2].before)
    }

    // The whole tapped word deleted with its space: the word before it is still the word before the next.
    @Test
    fun aStockWordDeletedWithItsSpaceLeavesTheWordBefore() {
        val lines = head + typed("bir") + word("bir") + key("h") + key("e") + stockTap("hello") + tappedWord("he", "hello") +
            backspace(" ") + """{"e":"undo","t":1,"what":"autospace","back":"hello"}""" + (1..5).map { backspace("x") } +
            typed("var") + word("var")
        val read = places(lines)
        assertEquals(listOf("bir", "var"), read.kept.map { it.word })
        assertEquals("bir", read.kept[1].before)
    }

    // Behind a tapped form the bar holds its longer forms: a tap on one replaces the word.
    @Test
    fun aLongerFormTappedBehindATappedFormReplacesIt() {
        val lines = head + typed("bir") + word("bir") + bar("gün" to "heliboard") +
            key("g") + key("e") + key("l") + tap("geliyor") + bar("geliyorum" to "continuation", "ama" to "heliboard") + tap("geliyorum") +
            typed("var") + word("var")
        val read = places(lines)
        assertEquals(listOf("bir", "geliyorum", "var"), read.kept.map { it.word })
        assertEquals("bir", read.kept[1].before)
        assertEquals(listOf("gün"), read.kept[1].barBefore!!.words)
        assertEquals("geliyorum", read.kept[2].before)
    }

    // A tapped word is no `word` line: the reading of the sentence's language keeps to those.
    @Test
    fun aTappedFormIsNoWordLine() {
        val written = NextPlaces.written(RecordingFile.read(lines().asSequence()))
        assertEquals(10, written.size)
        assertTrue(written.none { it.written == "güzel" })
    }

    // A number is written straight into the box, with no `word` line: its digits are no letters of the next word.
    @Test
    fun aNumberBeforeAWordIsNoLetterOfIt() {
        val lines = head + typed("bir") + word("bir") +
            bar("gün" to "heliboard", "de" to "heliboard", "ve" to "continuation") +
            key("2") + bar("ve" to "continuation") +
            key("0") + bar("ve" to "continuation") +
            key(" ") + bar("bu" to "continuation", "ne" to "continuation") +
            key("g") + bar("g" to "typed", "gel" to "continuation", "git" to "continuation") +
            key("ü") + bar("gü" to "typed", "gün" to "continuation") +
            key("n") + bar("gün" to "typed") +
            key(" ") + word("gün")
        val place = places(lines).kept.single { it.word == "gün" }
        assertNull(place.before)
        assertEquals(listOf("bu", "ne"), place.barBefore!!.words)
        assertEquals("g", place.barAfter.getValue(1).typed)
        assertEquals("gü", place.barAfter.getValue(2).typed)
    }

    @Test
    fun aNumberDeletedAgainLeavesTheWordBeforeIt() {
        val lines = head + typed("bir") + word("bir") + key("2") + key("0") + backspace("0") + backspace("2") + typed("gün") + word("gün")
        assertEquals("bir", places(lines).kept.single { it.word == "gün" }.before)
    }

    @Test
    fun aDigitInsideAWordIsALetterOfIt() {
        val lines = head + key("b") + bar("b" to "typed", "bir" to "continuation") + key("2") + bar("b2" to "typed") + key("b") + key(" ") + word("b2b")
        val read = places(lines)
        assertEquals(1, read.notLetters)
        assertEquals(1, read.wordLines)
    }

    // One backspace behind a fix takes it back: the typed letters stand in the box again, with no `word` line.
    @Test
    fun behindAFixTakenBackTheWordBeforeIsTheTypedLettersThatCameBack() {
        val lines = head + typed("bir") + word("bir") +
            typed("yaoacak") + word("yaoacak", "yapacak", "engine") +
            backspace("yapacak ", "word") +
            """{"e":"undo","t":1,"what":"fix","back":"yaoacak"}""" +
            typed("var") + word("var")
        val read = places(lines)
        assertEquals(1, read.takenBack)
        assertEquals("yaoacak", read.kept.single { it.word == "var" }.before)
    }
}
