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
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class NextReportTest {
    private fun table(language: String, vararg pairs: Triple<String, String, Long>): NextWords {
        val followers = pairs.groupBy({ it.first }, { it.second to it.third })
        return NextWords.open(ByteBuffer.wrap(ByteArrayOutputStream().also { NextWordsWriter.write(language, followers, emptyMap(), it) }.toByteArray()))
    }

    private val tables = NextWordGuesses(
        listOf(
            table(
                "tr", Triple(Sentences.START, "bugün", 70L), Triple(Sentences.START, "ben", 60L), Triple("bugün", "çok", 50L), Triple("bugün", "hava", 40L),
                Triple("çok", "zzzq", 99L), Triple("çok", "güzel", 90L), Triple("çok", "iyi", 80L), Triple("güzel", "geldi", 30L), Triple("geldi", "var", 20L),
            ),
            table(
                "en", Triple(Sentences.START, "the", 90L), Triple(Sentences.START, "very", 20L), Triple("very", "good", 90L), Triple("very", "much", 80L),
                Triple("good", "to", 50L), Triple("to", "see", 40L), Triple("to", "be", 30L),
            ),
        ),
    )
    private val none = NextWordGuesses(listOf(table("tr", Triple("xx", "yy", 5L)), table("en", Triple("xx", "yy", 5L))))
    private val lists = mapOf(
        "tr" to listOf("bugün", "ben", "çok", "hava", "güzel", "iyi", "geldi", "var").associateWith { 100 },
        "en" to listOf("the", "very", "good", "much", "to", "see", "be").associateWith { 100 },
    )
    private val places = NextPlacesTest.places()

    private fun rows(guesses: NextWordGuesses = tables, settings: List<NextSetting> = NextReport.SETTINGS) =
        NextReport.rows(places.kept, listOf("made-up" to guesses), lists, { false }, "tr", settings)

    private fun List<NextReport.Row>.of(setting: String, moment: String, group: String = "all") =
        single { it.setting == setting && it.moment == moment && it.group == group }

    private val main = NextReport.SETTINGS.first().name

    @Test
    fun beforeTheFirstLetterTheTablesWordCounts() {
        val row = rows().of(main, NextReport.BEFORE)
        assertEquals(9, row.places)
        assertEquals(2, row.today) // the tapped word and one of HeliBoard's own
        assertEquals(8, row.right) // every word but the one behind a digit
        assertEquals(6, row.newlyRight)
        assertEquals(0, row.newlyWrong)
    }

    @Test
    fun theRowsAreSplitByTheSentencesLanguage() {
        assertEquals(5, rows().of(main, NextReport.BEFORE, "pack").places)
        assertEquals(4, rows().of(main, NextReport.BEFORE, "other").places)
        assertEquals(4, rows().of(main, NextReport.BEFORE, "other").right)
    }

    @Test
    fun afterOneLetterTheGuessTakesAPlace() {
        val row = rows().of(main, NextReport.AFTER_ONE)
        assertEquals(7, row.places)
        assertEquals(1, row.today)
        assertEquals(5, row.right)
        assertEquals(1, rows().of(main, NextReport.AFTER_ONE, "pack").right)
    }

    @Test
    fun afterTwoLettersOnlyLongerWordsCount() = assertEquals(6, rows().of(main, NextReport.AFTER_TWO).places) // every word typed straight through but the one of two letters

    @Test
    fun aWordTheKeyboardDoesNotKnowIsNoGuess() {
        val unasked = NextReport.SETTINGS.single { !it.askKnown }.name
        assertEquals(7, rows().of(unasked, NextReport.BEFORE).right) // the unknown word takes the place
    }

    @Test
    fun withOnePlaceTheTablesFirstIsCompared() {
        val row = rows().of(main, NextReport.ONE_PLACE)
        assertEquals(9, row.places)
        assertEquals(0, row.today)
        assertTrue(row.right >= 5)
    }

    @Test
    fun aTableWithoutTheWordsLeavesTheBarAsItWas() {
        // the English places: their recorded bars hold no entry of a table
        val row = rows(none).of(main, NextReport.BEFORE, "other")
        assertEquals(row.today, row.right)
        assertEquals(0, row.newlyRight + row.newlyWrong)
    }

    @Test
    fun theGateIsSpelledOut() {
        val met = NextReport.of(places, listOf("made-up" to tables), lists, { false }, "tr")
        assertTrue("gate: met" in met, met)
        val missed = NextReport.of(places, listOf("made-up" to none), lists, { false }, "tr")
        assertTrue("NOT MET" in missed)
        assertFalse("gate: met" in missed)
    }

    @Test
    fun theReportPrintsNoWordOfTheRecording() {
        val report = NextReport.of(places, listOf("made-up" to tables), lists, { false }, "tr")
        for (word in listOf("bugün", "çok", "güzel", "geldi", "var", "very", "good", "see")) assertFalse(Regex("""\b$word\b""").containsMatchIn(report), word)
        assertTrue("word lines 11" in report && "taken back 1" in report && "not letters 1" in report && "kept 9" in report, report)
    }

    @Test
    fun anOlderRecordingsLanguageIsReadFromItsEngineLines() {
        val older = NextPlacesTest.places(NextPlacesTest.lines().map { it.replace(Regex(""","lang":"[a-z]+""""), "") })
        val rows = NextReport.rows(older.kept, listOf("made-up" to tables), lists, { false }, "tr", NextReport.SETTINGS)
        assertEquals(5, rows.of(main, NextReport.BEFORE, "pack").places)
        assertEquals(8, rows.of(main, NextReport.BEFORE).right)
        val report = NextReport.of(older, listOf("made-up" to tables), lists, { false }, "tr")
        assertTrue("from the engine line 8" in report && "from the word before 1" in report, report)
    }

    // ---- two words before (design 7.33) ----

    private fun table(language: String, pairs: List<Triple<String, String, Long>>, twoWords: List<TwoWords>): NextWords {
        val followers = pairs.groupBy({ it.first }, { it.second to it.third })
        return NextWords.open(ByteBuffer.wrap(ByteArrayOutputStream().also { NextWordsWriter.write(language, followers, emptyMap(), it, twoWords = twoWords) }.toByteArray()))
    }

    private val englishPairs = listOf(
        Triple("nice", "to", 80L), Triple("nice", "and", 70L), Triple("nice", "of", 60L), Triple("nice", "day", 20L), Triple("a", "nice", 300L),
        Triple("difference", "is", 40L), Triple("difference", "in", 30L), Triple("difference", "between", 20L), Triple("the", "difference", 50L),
        Triple("as", "i", 50L), Triple("as", "you", 40L), Triple("as", "people", 20L), Triple("as", "possible", 10L), Triple("soon", "as", 90L),
    )
    private val phrases = NextWordGuesses(
        listOf(
            table(
                "en", englishPairs,
                listOf(
                    TwoWords("a", "nice", 100, listOf("day" to 60L)), TwoWords("the", "difference", 100, listOf("between" to 34L)),
                    TwoWords("soon", "as", 100, listOf("i" to 40L, "possible" to 30L)),
                ),
            ),
        ),
    )
    private val english = mapOf(
        "en" to listOf("nice", "to", "and", "of", "day", "a", "difference", "is", "in", "between", "the", "as", "i", "you", "people", "possible", "soon", "please").associateWith { 100 },
    )

    private fun place(
        word: String, before: String?, twoBack: String?, stock: List<String>, behindTap: Boolean = false, bar: BarSeen? = null, after: Map<Int, BarSeen> = emptyMap(),
    ) = Place(
        0, listOf("en"), word, before, emptyList(),
        bar ?: BarSeen(stock.take(3), stock.take(3).map { "heliboard" }, null, 3, 0, null, "en"), stock, emptyList(), behindTap, after, false, false, twoBack,
    )

    private fun phraseRows(places: List<Place>, vararg settings: NextSetting) = NextReport.rows(places, listOf("made-up" to phrases), english, { false }, "tr", settings.toList())

    @Test
    fun thePairsAloneRowIsTheOldBar() {
        val turkishPairs = listOf(
            Triple(Sentences.START, "bugün", 70L), Triple(Sentences.START, "ben", 60L), Triple("bugün", "çok", 50L), Triple("bugün", "hava", 40L),
            Triple("çok", "zzzq", 99L), Triple("çok", "güzel", 90L), Triple("çok", "iyi", 80L), Triple("güzel", "geldi", 30L), Triple("geldi", "var", 20L),
        )
        val two = listOf(TwoWords("bugün", "çok", 100, listOf("iyi" to 90L)), TwoWords(Sentences.START, "bugün", 100, listOf("hava" to 80L)))
        val withSecondLevel = NextWordGuesses(listOf(table("tr", turkishPairs, two)))
        val without = NextWordGuesses(listOf(table("tr", turkishPairs, emptyList())))
        fun numbers(guesses: NextWordGuesses, setting: NextSetting) =
            NextReport.rows(places.kept, listOf("made-up" to guesses), lists, { false }, "tr", listOf(setting))
                .map { listOf(it.moment, it.group, it.places, it.today, it.right, it.newlyRight, it.newlyWrong, it.first, it.moved, it.movedRight, it.lostRight) }
        assertEquals(numbers(without, NextSetting("x")), numbers(withSecondLevel, NextSetting("x", twoWords = false)))
        // and the second level does change that bar: the word behind `bugün çok` loses its place to the two words' guess
        assertTrue(numbers(without, NextSetting("x")) != numbers(withSecondLevel, NextSetting("x", strongShare = 100)))
        assertEquals(NextReport.PAIRS_ALONE, NextReport.SETTINGS.single { !it.twoWords }.name)
    }

    @Test
    fun aStrongGuessIsCountedAsMovedRightOrAsLost() {
        val places = listOf(
            place("day", "nice", "a", listOf("to", "and", "of")), // moved, and right
            place("to", "nice", "a", listOf("to", "and", "of")), // moved while HeliBoard's first was the word
            place("between", "difference", "the", listOf("is", "in", "of")), // 34%: under half
        )
        val half = phraseRows(places, NextSetting("half", strongShare = 100)).of("half", NextReport.BEFORE)
        assertEquals(listOf(3, 3, 1, 2, 1, 1), listOf(half.places, half.right, half.first, half.moved, half.movedRight, half.lostRight))
        val third = phraseRows(places, NextSetting("third", strongShare = 60)).of("third", NextReport.BEFORE)
        assertEquals(listOf(3, 3, 2, 3, 2, 1), listOf(third.places, third.right, third.first, third.moved, third.movedRight, third.lostRight))
        val never = phraseRows(places, NextSetting("never", strongShare = null)).of("never", NextReport.BEFORE)
        assertEquals(listOf(3, 3, 1, 0, 0, 0), listOf(never.places, never.right, never.first, never.moved, never.movedRight, never.lostRight))
        val pairs = phraseRows(places, NextSetting("pairs", twoWords = false)).of("pairs", NextReport.BEFORE)
        assertEquals(listOf(3, 2, 1, 0, 0, 0), listOf(pairs.places, pairs.right, pairs.first, pairs.moved, pairs.movedRight, pairs.lostRight))
        // without a guess of HeliBoard's the table's word is first anyway: nothing is moved
        val alone = phraseRows(listOf(place("day", "nice", "a", emptyList())), NextSetting("half", strongShare = 100)).of("half", NextReport.BEFORE)
        assertEquals(listOf(1, 1, 1, 0), listOf(alone.places, alone.right, alone.first, alone.moved))
        // the rows of the sentence's language
        assertEquals(3, phraseRows(places, NextSetting("half", strongShare = 100)).of("half", NextReport.BEFORE, "en").right)
        assertEquals(0, phraseRows(places, NextSetting("half", strongShare = 100)).of("half", NextReport.BEFORE, "sv").places)
    }

    /** The count of design 7.33 was made on the bars of 0.15.0 and later, whose line names the bar's language: they are a group of their own. */
    @Test
    fun thePlacesWhoseBarLineNamesItsLanguageAreAGroup() {
        val named = rows().of(main, NextReport.BEFORE, NextReport.NAMED)
        assertEquals(places.kept.count { it.lang != null }, named.places)
        assertEquals(9, named.places)
        assertEquals(rows().of(main, NextReport.BEFORE).right, named.right)
        val older = NextPlacesTest.places(NextPlacesTest.lines().map { it.replace(Regex(""","lang":"[a-z]+\""""), "") })
        val olderRows = NextReport.rows(older.kept, listOf("made-up" to tables), lists, { false }, "tr", NextReport.SETTINGS)
        assertEquals(0, olderRows.of(main, NextReport.BEFORE, NextReport.NAMED).places)
        // the recorded bar's own first place is counted beside the rebuilt bar's
        val all = rows().of(main, NextReport.BEFORE)
        assertEquals(places.kept.count { p -> p.barBefore?.words?.firstOrNull()?.let { it.equals(p.word, ignoreCase = true) } == true }, all.todayFirst)
    }

    @Test
    fun aPairsGuessIsMovedOnlyWhereTheRowAsksForIt() {
        // `nice` is followed by `to` in about a third of its stored followers' times
        val places = listOf(place("to", "nice", null, listOf("and", "of", "a")))
        val asked = phraseRows(places, NextSetting("pairs too", pairShare = 60)).of("pairs too", NextReport.BEFORE)
        assertEquals(listOf(1, 1, 1, 1), listOf(asked.right, asked.first, asked.moved, asked.movedRight))
        val high = phraseRows(places, NextSetting("pairs too", pairShare = 100)).of("pairs too", NextReport.BEFORE)
        assertEquals(listOf(1, 0, 0), listOf(high.right, high.first, high.moved))
        val built = phraseRows(places, NextSetting("built", strongShare = 60)).of("built", NextReport.BEFORE)
        assertEquals(listOf(1, 0, 0), listOf(built.right, built.first, built.moved))
    }

    @Test
    fun aGuessBehindATappedFormIsNeverMoved() {
        val bar = BarSeen(listOf("nicer", "nicest", "to"), listOf("continuation", "continuation", "heliboard"), null, 3, 0, null, "en")
        val places = listOf(place("day", "nice", "a", listOf("to"), behindTap = true, bar = bar))
        val row = phraseRows(places, NextSetting("half", strongShare = 60)).of("half", NextReport.BEFORE)
        assertEquals(listOf(1, 1, 0, 0), listOf(row.places, row.right, row.first, row.moved)) // the guess is asked with two words and keeps the third place
        assertEquals(0, phraseRows(places, NextSetting("pairs", twoWords = false)).of("pairs", NextReport.BEFORE).right)
    }

    @Test
    fun whileTypingTheTwoWordsGuessComesBehindALearnedPair() {
        val typing = mapOf(1 to BarSeen(listOf("pa", "pb"), listOf("heliboard", "heliboard"), "p", 2, 0, null, "en"))
        val learned = listOf(place("possible", "as", "soon", listOf("please", "i"), after = typing))
        assertEquals(0, phraseRows(learned, NextSetting("two")).of("two", NextReport.AFTER_ONE).right) // `please` takes the place
        val free = listOf(place("possible", "as", "soon", listOf("i", "you"), after = typing))
        assertEquals(1, phraseRows(free, NextSetting("two")).of("two", NextReport.AFTER_ONE).right)
        assertEquals(0, phraseRows(free, NextSetting("pairs", twoWords = false)).of("pairs", NextReport.AFTER_ONE).right) // the pairs say `people`
    }

    @Test
    fun skippedSessionsAreInNoCountAndSessionsApartInTheirOwn() {
        fun session(at: String) = RecordingFile.read(NextPlacesTest.lines().map { it.replace("2026-08-01T10:00:00", at) }.asSequence())
        val sessions = session("2026-08-01T10:00:00") + session("2026-08-02T10:00:00") + session("2026-08-03T10:00:00")
        val read = NextPlaces.ofFiles(
            listOf("a.txt" to sessions), skip = listOf(NextPlaces.Chosen.parse("a.txt:0")), apart = listOf(NextPlaces.Chosen.parse("a.txt:2")),
        )
        val report = NextReport.of(read.all, listOf("made-up" to tables), lists, { false }, "tr", apart = read.apart, skipped = read.skipped)
        assertTrue("sessions 1 |" in report && "kept 9 |" in report, report)
        assertTrue("left out: 1" in report, report)
        assertTrue("==== the sessions set apart: sessions 1 | kept 9" in report, report)
        // the rows of the sessions apart follow under their heading, and are the rows of those sessions alone
        val apartRows = NextReport.rows(read.apart.kept, listOf("made-up" to tables), lists, { false }, "tr", NextReport.SETTINGS)
        assertEquals(9, apartRows.of(main, NextReport.BEFORE).places)
        assertEquals(2, Regex("== ${Regex.escape(main)} ").findAll(report).count())
    }

    @Test
    fun theProofChoosesTheLowestShareThatPasses() {
        val m = { moved: Int, right: Int, lost: Int -> NextProof.Moved(moved, right, lost) }
        val c30 = NextProof.Candidate("seen100", 60, m(39, 13, 1), m(20, 7, 1), m(19, 6, 0))
        val c50 = NextProof.Candidate("seen100", 100, m(14, 6, 0), m(7, 3, 0), m(7, 3, 0))
        val bad = NextProof.Candidate("seen50", 60, m(48, 14, 5), m(24, 7, 2), m(24, 7, 3)) // 14 < 3 * 5
        val half = NextProof.Candidate("seen50", 80, m(30, 9, 3), m(15, 1, 2), m(15, 8, 1)) // a half with right < lost
        assertSame(c30, NextProof.choose(listOf(bad, half, c50, c30)))
        assertNull(NextProof.choose(listOf(bad, half)))
        assertFalse(NextProof.passes(NextProof.Candidate("x", 60, m(5, 0, 0), m(3, 0, 0), m(2, 0, 0)))) // nothing right
        assertEquals(listOf(60, 80, 100, 140), NextProof.SHARES)
        // between two folders at the same share: the larger gain, and at the same gain the tables named later
        val a = NextProof.Candidate("seen50", 60, m(40, 14, 2), m(20, 7, 1), m(20, 7, 1))
        val b = NextProof.Candidate("seen100", 60, m(39, 13, 1), m(20, 7, 1), m(19, 6, 0))
        assertSame(b, NextProof.choose(listOf(a, b)))
        val more = NextProof.Candidate("seen50", 60, m(40, 15, 2), m(20, 8, 1), m(20, 7, 1))
        assertSame(more, NextProof.choose(listOf(more, b)))
        // a folder's lowest passing share is its candidate, and the lower share wins between folders
        val low = NextProof.Candidate("seen50", 80, m(30, 12, 1), m(15, 6, 1), m(15, 6, 0))
        assertSame(c30, NextProof.choose(listOf(low, c30, c50)))
    }

    @Test
    fun theProofIsSpelledOutForTheChoice() {
        val places = NextPlaces.Places(
            listOf(
                place("day", "nice", "a", listOf("to", "and", "of")), place("day", "nice", "a", listOf("to", "and", "of")),
                place("between", "difference", "the", listOf("is", "in", "of")),
            ),
            3, 0, 0, 1,
        )
        val halves = listOf(NextPlaces.Places(places.kept.take(1), 1, 0, 0, 1), NextPlaces.Places(places.kept.drop(1), 2, 0, 0, 1))
        val report = NextReport.of(places, listOf("made-up" to phrases), english, { false }, "tr", halves = halves)
        assertTrue("candidates" in report, report)
        assertTrue("chosen: the tables of made-up, moved from 30%" in report, report)
        assertTrue(Regex("""among the three, all places.*: met""").containsMatchIn(report), report)
        assertTrue(Regex("""in the first place before the first letter.*: met""").containsMatchIn(report), report)
        assertFalse("NOT met" in report, report)
        for (word in listOf("day", "difference", "nice")) assertFalse(Regex("""\b$word\b""").containsMatchIn(report), word)
        // without the halves there is no proof
        assertFalse("candidates" in NextReport.of(places, listOf("made-up" to phrases), english, { false }, "tr"))
    }
}
