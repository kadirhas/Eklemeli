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

    // ---- the second word back (design 7.33) ----

    // Since 0.24.0 a guess from two words before is of kind `next2`, and `next2-first` where it took
    // the first place: like `next` it is the table's, neither a guess of HeliBoard's nor a fill word.
    @Test
    fun aGuessFromTwoWordsBeforeIsReadAsTheTablesLikeAPairsGuess() {
        fun read(first: String, second: String) = places(
            head + typed("bir") + word("bir") +
                bar("gün" to first, "ama" to "heliboard", "şey" to second, "ve" to "heliboard", "yap" to "fill") + typed("gün") + word("gün"),
        ).kept.single { it.word == "gün" }
        val pairs = read("next", "next")
        val two = read("next2-first", "next2")
        assertEquals(listOf("ama", "ve"), pairs.stockBefore)
        assertEquals(pairs.stockBefore, two.stockBefore)
        assertEquals(pairs.fillBefore, two.fillBefore)
        assertEquals(pairs.barBefore!!.words, two.barBefore!!.words)
        assertEquals(listOf("next2-first", "heliboard", "next2"), two.barBefore!!.kinds.take(3))
    }

    // `next2-first-own2`: the guess that took the first place was HeliBoard's second guess. The
    // bench puts it back there, so that the bar of the pairs alone is the one 0.23.1 showed.
    @Test
    fun aMovedGuessThatWasHeliBoardsSecondIsPutBackAmongHeliBoardsGuesses() {
        fun read(vararg entries: Pair<String, String>) = places(
            head + typed("bir") + word("bir") + bar(*entries) + typed("gün") + word("gün"),
        ).kept.single { it.word == "gün" }
        val moved = read("gün" to "next2-first-own2", "ama" to "heliboard", "şey" to "next2", "ve" to "heliboard", "yap" to "fill")
        assertEquals(listOf("ama", "gün", "ve"), moved.stockBefore)
        assertEquals(listOf("next2-first-own2", "heliboard", "next2"), moved.barBefore!!.kinds.take(3))
        // HeliBoard had only one other guess: the moved one was its second all the same
        assertEquals(listOf("ama", "gün"), read("gün" to "next2-first-own2", "ama" to "heliboard", "şey" to "next2").stockBefore)
        // a guess that took the place without being HeliBoard's own stays out of its guesses
        assertEquals(listOf("ama", "ve"), read("gün" to "next2-first", "ama" to "heliboard", "şey" to "next2", "ve" to "heliboard").stockBefore)
    }

    @Test
    fun aPlaceKnowsTheSecondWordBack() {
        val lines = head + typed("have") + word("have") + typed("a") + word("a") + typed("nice") + word("nice") + typed("day") + word("day")
        val read = places(lines).kept
        assertEquals(listOf("have", "a", "nice", "day"), read.map { it.word })
        assertEquals("nice", read[3].before)
        assertEquals("a", read[3].twoBack)
        assertEquals(Sentences.START, read[1].twoBack) // a sentence's second word
        assertNull(read[0].twoBack) // its first: the word before is the start itself
        // in the made-up file: across the comma, behind a tapped word, behind a line break
        assertNull(place("bugün").twoBack)
        assertEquals(Sentences.START, place("çok").twoBack)
        assertEquals("bugün", place("güzel").twoBack)
        assertEquals("çok", place("geldi").twoBack)
        assertNull(place("very").twoBack)
        assertEquals(Sentences.START, place("good").twoBack)
    }

    @Test
    fun theSecondWordBackIsUnknownBehindANumberOrAMovedCursor() {
        val number = head + typed("in") + word("in") + key("2") + key("0") + key(" ") + typed("we") + word("we") + typed("go") + word("go") + typed("on") + word("on")
        val read = places(number).kept
        assertNull(read.single { it.word == "we" }.before)
        assertEquals("we", read.single { it.word == "go" }.before)
        assertNull(read.single { it.word == "go" }.twoBack) // a number stands before `we`
        assertEquals("we", read.single { it.word == "on" }.twoBack)
        val cursor = """{"e":"cursor","t":1,"from":3,"to":0,"selEnd":0,"before":"","after":""}"""
        val moved = places(head + typed("bir") + word("bir") + cursor + typed("gün") + word("gün") + typed("var") + word("var")).kept
        assertNull(moved.single { it.word == "gün" }.before)
        assertNull(moved.single { it.word == "var" }.twoBack)
        // behind a word that is not letters, and behind the typed letters of a fix that was taken back
        assertNull(place("var").twoBack)
        val undone = head + typed("bir") + word("bir") + typed("yaoacak") + word("yaoacak", "yapacak", "engine") + backspace("yapacak ", "word") +
            """{"e":"undo","t":1,"what":"fix","back":"yaoacak"}""" + typed("var") + word("var") + typed("mı") + word("mı")
        val after = places(undone).kept
        assertEquals("yaoacak", after.single { it.word == "var" }.before)
        assertNull(after.single { it.word == "var" }.twoBack)
        assertEquals("yaoacak", after.single { it.word == "mı" }.twoBack)
    }

    // ---- which sessions of which files are read (design 7.33) ----

    private fun session(at: String) = RecordingFile.read(lines().map { it.replace("2026-08-01T10:00:00", at) }.asSequence())

    @Test
    fun aSessionOfAnEarlierFileIsReadOnce() {
        val first = session("2026-08-01T10:00:00")
        val second = session("2026-08-02T10:00:00")
        val read = NextPlaces.ofFiles(listOf("a.txt" to first, "b.txt" to first + second))
        assertEquals(2, read.all.sessions)
        assertEquals(1, read.all.repeated)
        assertEquals(18, read.all.kept.size)
        assertEquals(listOf(0, 1), read.all.kept.map { it.session }.distinct())
        assertEquals(0, read.skipped)
        assertEquals(0, read.apart.sessions)
    }

    @Test
    fun sessionsAreSkippedOrSetApartByFileAndNumber() {
        val sessions = session("2026-08-01T10:00:00") + session("2026-08-02T10:00:00") + session("2026-08-03T10:00:00") + session("2026-08-04T10:00:00")
        val read = NextPlaces.ofFiles(
            listOf("/somewhere/a.txt" to sessions, "b.txt" to session("2026-08-01T10:00:00") + session("2026-08-05T10:00:00")),
            skip = listOf(NextPlaces.Chosen.parse("a.txt:0")), apart = listOf(NextPlaces.Chosen.parse("a.txt:2-3")),
        )
        assertEquals(2, read.skipped) // the session of a.txt and its copy in b.txt
        assertEquals(2, read.apart.sessions)
        assertEquals(2, read.all.sessions) // a.txt's second, b.txt's second
        assertEquals(0, read.all.repeated)
        // the halves are every other remaining session of each file: each file has one left, its first
        assertEquals(listOf(2, 0), read.halves.map { it.sessions })
        val whole = NextPlaces.ofFiles(listOf("a.txt" to sessions), skip = listOf(NextPlaces.Chosen.parse("a.txt:all")))
        assertEquals(0, whole.all.sessions)
        assertEquals(4, whole.skipped)
        val halves = NextPlaces.ofFiles(listOf("a.txt" to sessions), apart = listOf(NextPlaces.Chosen.parse("a.txt:1")))
        assertEquals(listOf(2, 1), halves.halves.map { it.sessions }) // of the three that remain: the first and third, the second
        assertEquals(1, NextPlaces.ofFiles(listOf("a.txt" to sessions), apart = listOf(NextPlaces.Chosen.parse("a.txt:1")), half = 1).all.sessions)
        assertEquals(1, NextPlaces.ofFiles(listOf("a.txt" to sessions), apart = listOf(NextPlaces.Chosen.parse("a.txt:1")), half = 1).apart.sessions)
    }

    @Test
    fun aChoiceOfSessionsIsAFileNameAndNumbers() {
        assertTrue(NextPlaces.Chosen.parse("a.txt:all").holds("a.txt", 7))
        assertFalse(NextPlaces.Chosen.parse("a.txt:all").holds("b.txt", 7))
        assertTrue(NextPlaces.Chosen.parse("a.txt:9-14").holds("a.txt", 9) && NextPlaces.Chosen.parse("a.txt:9-14").holds("a.txt", 14))
        assertFalse(NextPlaces.Chosen.parse("a.txt:9-14").holds("a.txt", 15))
        assertTrue(NextPlaces.Chosen.parse("a.txt:3").holds("a.txt", 3))
        assertFalse(NextPlaces.Chosen.parse("a.txt:3").holds("a.txt", 4))
        for (bad in listOf("a.txt", "a.txt:", "a.txt:x", "a.txt:5-2", ":3", "a.txt:-1")) {
            kotlin.test.assertFailsWith<IllegalArgumentException>(bad) { NextPlaces.Chosen.parse(bad) }
        }
    }

    // ---- what the twin report's cases need (design 7.34) ----

    private fun cursor(before: String, after: String) =
        """{"e":"cursor","t":1,"from":${before.length + after.length},"to":${before.length},"selEnd":${before.length},"before":"$before","after":"$after"}"""

    @Test
    fun aTappedWordIsListedOnlyWithTaps() {
        val sessions = RecordingFile.read(lines().asSequence())
        val lines = NextPlaces.written(sessions)
        val all = NextPlaces.written(sessions, withTaps = true)
        assertEquals(10, lines.size)
        assertTrue(lines.none { it.tapped })
        assertEquals(11, all.size)
        val tap = all.single { it.tapped }
        assertEquals("güzel", tap.written)
        assertTrue(tap.kept)
        assertEquals("pick", tap.by)
        assertEquals(lines.map { it.written }, all.filterNot { it.tapped }.map { it.written })
        // a word tapped as HeliBoard's own suggestion: its `word` line is the tap's
        val stock = head + typed("bir") + word("bir") + key("h") + key("e") + stockTap("hello") + tappedWord("he", "hello") + typed("var") + word("var")
        val read = RecordingFile.read(stock.asSequence())
        assertEquals(listOf("bir", "var"), NextPlaces.written(read).map { it.written })
        assertEquals(listOf("bir", "hello", "var"), NextPlaces.written(read, withTaps = true).map { it.written })
        assertEquals(listOf(false, true, false), NextPlaces.written(read, withTaps = true).map { it.tapped })
    }

    @Test
    fun theWordsLineNamesWhoDecided() {
        val lines = head + typed("bir") + word("bir") + typed("yaoacak") + word("yaoacak", "yapacak", "engine") + typed("ater") + word("ater", "åter", "heliboard")
        assertEquals(listOf("typed", "engine", "heliboard"), NextPlaces.written(RecordingFile.read(lines.asSequence())).map { it.by })
    }

    @Test
    fun aWordTakenBackIsFollowedByTheTapInItsPlace() {
        val lines = head + typed("bir") + word("bir") + typed("ater") + word("ater", "åter", "heliboard") +
            backspace("åter ", "word") + """{"e":"undo","t":1,"what":"fix","back":"ater"}""" +
            stockTap("äter") + tappedWord("ater", "äter") + typed("var") + word("var")
        val all = NextPlaces.written(RecordingFile.read(lines.asSequence()), withTaps = true)
        assertEquals(listOf("bir", "åter", "äter", "var"), all.map { it.written })
        assertEquals(listOf(true, false, true, true), all.map { it.kept })
        assertEquals(listOf(false, false, true, false), all.map { it.tapped })
    }

    @Test
    fun aCursorInsideAWordIsNoted() {
        val text = head + typed("ater") + word("ater", "åter", "heliboard") + typed("nu") + word("nu") + typed("bir") + word("bir")
        fun noted(vararg more: String) = NextPlaces.written(RecordingFile.read((text + more).asSequence())).map { it.cursorInside }
        assertEquals(listOf(false, false, false), noted())
        // inside the letters, and right behind them
        assertEquals(listOf(true, false, false), noted(cursor("å", "ter nu bir ")))
        assertEquals(listOf(true, false, false), noted(cursor("åter", " nu bir ")))
        assertEquals(listOf(false, true, false), noted(cursor("åter n", "u bir ")))
        // before the first letter, behind the space, and in a text that does not hold the word
        assertEquals(listOf(false, false, false), noted(cursor("", "åter nu bir ")))
        assertEquals(listOf(false, false, false), noted(cursor("åter ", "nu bir ")))
        assertEquals(listOf(false, false, false), noted(cursor("fåt", "er nu bir ")))
        // the words of another text box are not this cursor's
        val field = head[1]
        assertEquals(listOf(false, false, false), noted(field, cursor("å", "ter nu bir ")))
    }
}
