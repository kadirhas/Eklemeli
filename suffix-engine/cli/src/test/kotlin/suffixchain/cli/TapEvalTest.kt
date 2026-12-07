package suffixchain.cli

import suffixchain.engine.SuffixEngine
import suffixchain.engine.PackEntry
import suffixchain.engine.LanguagePack
import suffixchain.engine.EngineOptions
import suffixchain.engine.FixRule
import suffixchain.engine.StemPack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TapEvalTest {
    private val words = listOf("yapacak" to 10L, "gönderdim" to 5L)
    private fun eval() = TapEval(StemPack.engine(), words)

    @Test
    fun theReportNamesItsDenominator() {
        val report = eval().report(listOf(Finger(0.25)), listOf(FixRule.TAPS), emptyList())
        assertTrue("15 occurrences" in report, report)
    }

    @Test
    fun aSteadyFingerMakesNoTypos() {
        val report = eval().report(listOf(Finger(0.01)), listOf(FixRule.TAPS), emptyList())
        assertTrue("no wrong letter: 100.0%" in report, report)
    }

    @Test
    fun aShakyFingerMakesTypos() {
        val counts = eval().wrongLetters(Finger(0.6))
        assertEquals(15L, counts.sum())
        assertTrue(counts[0] < 15L, counts.toList().toString())
    }

    @Test
    fun everyFingerAndEveryRuleHasItsRow() {
        val rules = listOf(FixRule.TAPS, FixRule(floor = 30.0, twoWrongFrom = 6), FixRule(floor = 10.0, twoWrongFrom = 6, startSupport = 0.5))
        val report = eval().report(listOf(Finger(0.20), Finger(0.25), Finger(0.25, mapOf('p' to (-0.4 to 0.0)))), rules, listOf("yaoacakmış" to 1L))
        assertTrue("Finger: scatter 0.20 of a key width" in report, report)
        assertTrue("Finger: scatter 0.25 of a key width\n" in report, report)
        assertTrue("Finger: scatter 0.25 of a key width, p hit -0.40 key widths off" in report, report)
        assertEquals(3, report.lines().count { it.startsWith("| floor ") }, report)
        assertTrue("| floor 30, two wrong letters from 6, three never, starts never, margin 3.0 |" in report, report)
        assertTrue("| floor 10, two wrong letters from 6, three never, starts from support 0.50, margin 3.0 |" in report, report)
    }

    @Test
    fun theRiskCountsCorrectWordsThePackLacks() {
        val report = eval().report(listOf(Finger(0.01)), listOf(FixRule.TAPS), listOf("yaoacakmış" to 2L, "yapacak" to 7L, "ab" to 9L))
        assertTrue("(2 occurrences)" in report, report) // "yapacak" is in the pack, "ab" is too short
    }

    @Test
    fun aFrequentWordIsTypedManyTimes() {
        // one draw would put all its occurrences on one side
        val counts = TapEval(StemPack.engine(), listOf("yapacak" to 100_000L)).wrongLetters(Finger(0.30))
        assertEquals(100_000L, counts.sum())
        assertTrue(counts[0] in 20_000L..80_000L, counts.toList().toString())
    }

    @Test
    fun aRuleWithNewKindsIsSearchedWithThem() {
        // a correct word the pack lacks, which is a word of the pack with one letter doubled
        val tooMany = FixRule.TAPS.copy(digits = true, extraSupport = 0.025, extraNearSupport = 0.1, lengthChangeFrom = 5)
        val report = eval().report(listOf(Finger(0.01)), listOf(FixRule.TAPS, tooMany), listOf("yapacaak" to 2L))
        fun changed(label: String) = report.lines().first { it.startsWith("| $label |") }.split('|').map { it.trim() }[8] // "correct unknown words changed"
        val today = "floor 0.5, two wrong letters from 4, three from 8, starts from support 0.30, margin 3.0"
        assertEquals("0.0%", changed(today))
        assertEquals("100.0%", changed("$today, digits, a letter too many from 5"))
    }

    private val turkish = mapOf('c' to "ç", 'g' to "ğ", 'i' to "ı", 'o' to "ö", 's' to "ş", 'u' to "ü")

    private fun usEval(vararg words: Pair<String, Long>) = TapEval(
        SuffixEngine(LanguagePack.of("tr", words.map { PackEntry(it.first, emptyList(), it.first, it.second) }, null, turkish), EngineOptions(slots = 6)),
        words.toList(), Layout.US, turkish, FixRule.PLAIN,
    )

    private fun usFinger(spread: Double) = Finger(spread, layout = Layout.US, plainLetters = turkish)

    @Test
    fun theUsFingerIsJudgedOnTheWordWithItsLetters() {
        val report = usEval("görüşürüz" to 5000L).plainReport(listOf(usFinger(0.0)), emptyList())
        // every tap on its key: the typed letters differ from the word, and the space writes the word
        assertTrue("| none | 5000 | 100.0% | 0.0% | 0.0% |" in report.lines(), report)
        assertTrue("US layout" in report, report)
    }

    @Test
    fun aWrongKeyOnTheUsLayoutIsFixedToTheWordWithItsLetters() {
        val report = usEval("görüşürüz" to 100_000L).plainReport(listOf(usFinger(0.30)), listOf("zzzzzz" to 2L))
        val one = report.lines().first { it.startsWith("| one |") }.split('|').map { it.trim() }
        assertTrue(one[2].toLong() > 0, report)
        assertTrue(one[3] != "0.0%", report) // the only word of the pack: fixed right at least sometimes
        assertTrue("(2 occurrences)" in report, report)
    }

    @Test
    fun theDefaultEvalIsTheTurkishLayoutUnderTheTapsRule() {
        val today = eval().report(listOf(Finger(0.25)), listOf(FixRule.TAPS), listOf("yaoacakmış" to 1L))
        val spelledOut = TapEval(StemPack.engine(), words, Layout.TURKISH_Q, emptyMap(), FixRule.TAPS)
            .report(listOf(Finger(0.25)), listOf(FixRule.TAPS), listOf("yaoacakmış" to 1L))
        fun untimed(report: String) = report.lines().filter { "µs" !in it }
        assertEquals(untimed(today), untimed(spelledOut))
    }
}
