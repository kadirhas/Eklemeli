package suffixchain.cli

import suffixchain.engine.StemPack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TypoEvalTest {
    @Test
    fun aTypoChangesExactlyOneLetterToANeighbourAndIsTheSameEveryRun() {
        val eval = TypoEval(StemPack.engine(), TurkishQ.swaps, emptyList())
        val (typo, at) = eval.typoOf("yapacak")!!
        assertEquals(typo, eval.typoOf("yapacak")!!.first)
        assertEquals("yapacak".removeRange(at, at + 1), typo.removeRange(at, at + 1))
        assertTrue(typo[at] in TurkishQ.swaps.of("yapacak"[at]))
    }

    @Test
    fun theReportNamesItsDenominator() {
        val report = TypoEval(StemPack.engine(), TurkishQ.swaps, listOf("yapacak" to 10L, "gönderdim" to 5L)).report(listOf(TypoEval.Setting(3.0, 0)))
        assertTrue("15 occurrences" in report, report)
    }

    @Test
    fun theRiskIsSplitByWordLength() {
        val report = TypoEval(StemPack.engine(), TurkishQ.swaps, listOf("yapacak" to 10L))
            .report(listOf(TypoEval.Setting(3.0, 0)), listOf("bwn" to 2L, "yaoacakmış" to 1L))
        assertTrue("| 3-4 letters | 2 |" in report, report)
        assertTrue("| 10+ letters | 1 |" in report, report)
    }
}
