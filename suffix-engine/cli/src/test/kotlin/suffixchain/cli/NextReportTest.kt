package suffixchain.cli

import suffixchain.engine.NextWordGuesses
import suffixchain.engine.NextWords
import suffixchain.engine.NextWordsWriter
import suffixchain.engine.Sentences
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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
}
