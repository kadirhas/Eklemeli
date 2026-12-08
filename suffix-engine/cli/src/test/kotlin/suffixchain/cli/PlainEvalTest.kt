package suffixchain.cli

import suffixchain.cli.PlainEval.Outcome
import suffixchain.engine.EngineOptions
import suffixchain.engine.LanguagePack
import suffixchain.engine.PackEntry
import suffixchain.engine.SuffixEngine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Every word here is made up or a common word of the language; none comes from a recording. */
class PlainEvalTest {
    private val turkish = mapOf('c' to "ç", 'g' to "ğ", 'i' to "ı", 'o' to "ö", 's' to "ş", 'u' to "ü")

    private fun engineOf(vararg words: Pair<String, Long>) = SuffixEngine(
        LanguagePack.of("tr", words.map { PackEntry(it.first, emptyList(), it.first, it.second) }, null, turkish), EngineOptions(slots = 6),
    )

    private val engine = engineOf(
        "işi" to 900, "isi" to 10, "oldu" to 370, "öldü" to 60, "gün" to 5000, "yaptım" to 350, "açık" to 400, "acık" to 300, "tamam" to 800,
    )

    private fun eval(vararg testWords: Pair<String, Long>) = PlainEval(engine, testWords.toList(), otherWords = setOf("gun"), ownList = setOf("isi", "Suna"))

    private val eval = eval()

    /** The lines of the report's section [number], heading included. */
    private fun section(report: String, number: Int): List<String> {
        val lines = report.lines()
        val from = lines.indexOfFirst { it.startsWith("## $number. ") }
        assertTrue(from >= 0, "no section $number in\n$report")
        val length = lines.drop(from + 1).indexOfFirst { it.startsWith("## ") }
        return if (length < 0) lines.drop(from) else lines.subList(from, from + 1 + length)
    }

    @Test
    fun everyOutcomeIsNamed() {
        assertEquals(Outcome.RIGHT, eval.outcome("yaptım", 3.0, true))
        assertEquals(Outcome.RIGHT, eval.outcome("işi", 3.0, true))
        assertEquals(Outcome.OTHER_WORD, eval.outcome("ısı", 3.0, true)) // "isi" becomes "işi"
        assertEquals(Outcome.LEFT_A_WORD, eval.outcome("öldü", 3.0, true))
        assertEquals(Outcome.LEFT_NO_WORD, eval.outcome("açık", 3.0, true)) // 400 is not 3 times 300
        assertEquals(Outcome.UNCHANGED, eval.outcome("tamam", 3.0, true))
        assertEquals(Outcome.UNCHANGED, eval.outcome("oldu", 3.0, true))
        assertEquals(Outcome.CHANGED, eval.outcome("isi", 3.0, true))
        assertEquals(Outcome.RIGHT, eval.outcome("gün", 3.0, true))
        assertEquals(Outcome.LEFT_NO_WORD, eval.outcome("gün", 3.0, false))
        assertNull(eval.outcome("naïve", 3.0, true))
    }

    @Test
    fun theMarginDecides() {
        assertEquals(Outcome.RIGHT, eval.outcome("açık", 1.0, true))
        assertEquals(Outcome.RIGHT, eval.outcome("işi", 10.0, true)) // 900 against 10
        assertEquals(Outcome.LEFT_A_WORD, eval.outcome("işi", 100.0, true))
    }

    @Test
    fun onALayoutWithTheLettersNothingIsRestored() {
        val turkishKeys = PlainEval(engine, emptyList(), setOf("gun"), setOf("isi", "Suna"), Layout.TURKISH_Q)
        for (word in listOf("yaptım", "işi", "isi", "öldü", "oldu", "tamam", "gün")) assertEquals(Outcome.UNCHANGED, turkishKeys.outcome(word, 3.0, true), word)
    }

    @Test
    fun theReportCountsByOccurrences() {
        val report = eval("yaptım" to 3, "öldü" to 1, "tamam" to 6).report(listOf(3.0, 5.0, 10.0), emptyList(), emptyList())
        assertTrue("3 forms, 10 occurrences" in report, report)
        assertTrue("4 occurrences (40.0%) need a letter restored" in report, report)
        val first = section(report, 1)
        // margin, right, another word, left as a word, left as no word; then of the words that need nothing: changed
        assertTrue("| 3 | 75.0% | 0.0% | 25.0% | 0.0% | 0.00% |" in first, first.joinToString("\n"))
        assertTrue("| 10 | 75.0% | 0.0% | 25.0% | 0.0% | 0.00% |" in first, first.joinToString("\n"))
        assertTrue(first.any { it.startsWith("| 1 letter restored | 75.0% | 100.0% |") }, first.joinToString("\n"))
        assertTrue(first.any { it.startsWith("| 2 letters restored | 25.0% | 0.0% | 0.0% | 100.0% |") }, first.joinToString("\n"))
    }

    @Test
    fun whatTheMostWrittenReadingWouldGiveIsSaid() {
        // Both are typed "acik" and left at margin 3; written margin or not, "açık" would be right and "acık" not.
        val report = eval("açık" to 4, "acık" to 1, "tamam" to 5).report(listOf(3.0), emptyList(), emptyList())
        val first = section(report, 1)
        assertTrue("| 3 | 0.0% | 0.0% | 0.0% | 100.0% | 0.00% |" in first, first.joinToString("\n"))
        assertTrue(first.any { "margin 3" in it && "right for 80.0%" in it && "another word for 20.0%" in it }, first.joinToString("\n"))
    }

    @Test
    fun aSentenceThatIsNotKnownToBeOfThePackLeavesWordsOfAnotherLanguage() {
        val report = eval("gün" to 1, "yaptım" to 1).report(listOf(3.0), emptyList(), emptyList())
        val first = section(report, 1)
        assertTrue("| 3 | 100.0% | 0.0% | 0.0% | 0.0% | 0.00% |" in first, first.joinToString("\n"))
        assertTrue("| 3, sentence not known | 50.0% | 0.0% | 0.0% | 50.0% | 0.00% |" in first, first.joinToString("\n"))
    }

    @Test
    fun rareWordsAreCountedByWhatTheyBecome() {
        // "isi" is a word of the pack: not counted. "gun" becomes "gün" (5000), "yaptim" "yaptım" (350); "zzz" stays.
        val report = eval().report(listOf(3.0), listOf("isi" to 2, "gun" to 2, "yaptim" to 1, "zzz" to 1), emptyList())
        val third = section(report, 3)
        assertTrue(third.any { "3 words, 4 occurrences" in it }, third.joinToString("\n"))
        assertTrue(third.any { it.startsWith("| all | 75.0% |") }, third.joinToString("\n"))
    }

    @Test
    fun theCollisionsAreListed() {
        val report = eval("yaptım" to 3, "işi" to 1).report(listOf(3.0), emptyList(), listOf("isi", "yaptim"))
        assertTrue("gun → gün (5000)" in section(report, 4), section(report, 4).joinToString("\n"))
        val fifth = section(report, 5)
        // one of four occurrences that need restoring is spelled plain like an entry of the list
        assertTrue(fifth.any { "25.0%" in it }, fifth.joinToString("\n"))
        assertTrue(fifth.any { it.startsWith("- isi: in the list") && it.endsWith("the space writes işi") }, fifth.joinToString("\n"))
        assertTrue(fifth.any { it.startsWith("- yaptim: not in the list") && it.endsWith("the space writes yaptım") }, fifth.joinToString("\n"))
    }

    @Test
    fun theCollisionsSayWhichAreWrittenOutsideASentenceToo() {
        // "gün" is counted 10,000 times or more, "süre" is not.
        val common = PlainEval(engineOf("gün" to 20_000, "süre" to 5_000, "yaptım" to 350), emptyList(), setOf("gun", "sure", "yap"), emptySet())
        val fourth = section(common.report(listOf(3.0), emptyList(), emptyList()), 4)
        val text = fourth.joinToString("\n")
        assertTrue(fourth.any { "2 are written as a word of the pack" in it }, text)
        assertTrue(fourth.any { "1 of them is written all the same" in it }, text)
        assertTrue(fourth.any { "counted 10000 times or more in the pack; the other 1 stays." in it }, text)
        assertTrue("Written outside a Turkish sentence too: gun → gün (20000)" in fourth, text)
        assertTrue("sure → süre (5000)" in fourth, text)
    }

    @Test
    fun aNameOfTheListThatARestoreWouldChangeIsListed() {
        val withSuna = PlainEval(engineOf("şuna" to 700, "isi" to 10, "işi" to 900), emptyList(), emptySet(), setOf("isi", "Suna", "Şule"))
        val fifth = section(withSuna.report(listOf(3.0), emptyList(), emptyList()), 5)
        assertTrue("Suna → şuna (700)" in fifth, fifth.joinToString("\n"))
        assertTrue(fifth.none { it.startsWith("isi →") }, fifth.joinToString("\n")) // the pack counts "isi"
    }

    @Test
    fun theReportHoldsEverySection() {
        val report = eval("yaptım" to 3, "öldü" to 1, "tamam" to 6).report(listOf(3.0, 5.0, 10.0), emptyList(), emptyList())
        for (number in listOf(1, 3, 4, 5, 7)) section(report, number)
        assertTrue(section(report, 7).any { Regex("median \\d+\\.\\d+ ms").containsMatchIn(it) }, section(report, 7).joinToString("\n"))
    }

    @Test
    fun theBarSavesTypingFromPlainLetters() {
        val oneReading = engineOf("öğrendim" to 900, "öğrendiğimiz" to 50)
        val eval = PlainEval(oneReading, listOf("öğrendim" to 10L, "öğrendiğimiz" to 2L), emptySet(), emptySet())
        val (all, long) = eval.barSaving(Layout.US)
        assertTrue(all > 0.0, "$all")
        assertTrue(long > 0.0, "$long")
        // one reading for every start: the bar is the one of a keyboard with the letters
        assertEquals(eval.barSaving(Layout.TURKISH_Q), eval.barSaving(Layout.US))
    }

    @Test
    fun aWordTheLayoutCannotTypeIsTypedWithItsOwnLettersForTheBar() {
        // "â" has no key on either layout and no plain letter: such a word is not left out of the bar's count
        val withHat = engineOf("kâğıt" to 900, "kâğıtlar" to 50)
        val eval = PlainEval(withHat, listOf("kâğıtlar" to 10L), emptySet(), emptySet())
        assertTrue(eval.barSaving(Layout.US).first > 0.0)
        assertNull(eval.outcome("kâğıt", 3.0, true)) // at the space it is left out
    }

    @Test
    fun theReportHoldsSectionTwo() {
        val second = section(eval("yaptım" to 3, "öldü" to 1, "tamam" to 6).report(listOf(3.0), emptyList(), emptyList()), 2)
        assertTrue(second.any { Regex("\\| US, typed plain \\| \\d+\\.\\d% \\|").containsMatchIn(it) }, second.joinToString("\n"))
        assertTrue(second.any { Regex("\\| Turkish Q \\| \\d+\\.\\d% \\|").containsMatchIn(it) }, second.joinToString("\n"))
    }
}
