package suffixchain.cli

import suffixchain.engine.PersonalEngine
import suffixchain.engine.StemPack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class DemoTest {
    @Test
    fun theBarShowsTheCorrectionAndWhatTheSpaceWrites() {
        val line = Demo.bar(PersonalEngine(StemPack.engine(), slots = 3), "yaoacak")
        assertTrue(line.startsWith("[ yapacak ]"), line)
        assertTrue(line.endsWith("corrected; the space writes yapacak"), line)
    }

    private fun personal() = PersonalEngine(StemPack.engine(), slots = 3)

    @Test
    fun theNotationGivesLettersAndTaps() {
        val (letters, taps) = Demo.typed("yao/pa!n")
        assertEquals("yaoan", letters)
        assertEquals(listOf(false, false, true, true, false), taps.map { it != null })
        // o is at x 8.5 and p at 9.5: near the border, on o's side
        assertTrue(taps[2]!!.x > 8.9 && taps[2]!!.x < 9.0, "${taps[2]!!.x}")
        assertEquals(0.0, taps[2]!!.y, 1e-9)
        assertEquals(50.0 / 90, taps[3]!!.x, 1e-9)
        assertEquals(1.0, taps[3]!!.y, 1e-9)
    }

    @Test
    fun nearTheBorderMeansHalfTheSupportAcrossAndDown() {
        for ((typed, towards) in listOf('o' to 'p', 'o' to 'l', 'k' to 'm')) {
            val tap = Demo.typed("$typed/$towards").second[0]!!
            assertEquals(typed, TurkishQ.tapModel().keyAt(tap))
            assertEquals(0.5, TurkishQ.tapModel().guesses(typed, tap).first { it.letter == towards }.support, 1e-9, "$typed/$towards")
        }
    }

    @Test
    fun aMarkThatNamesNoKeyIsAnError() {
        for (text in listOf("yao/2", "yao/", "2!", "/p")) {
            val error = assertFailsWith<IllegalArgumentException> { Demo.typed(text) }
            assertTrue(text in error.message!!, error.message)
        }
    }

    @Test
    fun twoLettersTappedNearTheirBordersAreFixed() {
        val line = Demo.bar(personal(), "yao/pacakls/ar")
        assertTrue(line.endsWith("corrected; the space writes yapacaklar"), line)
    }

    @Test
    fun aLetterTappedInTheMiddleOfItsKeyIsOfferedButNotWritten() {
        val line = Demo.bar(personal(), "yao!acak")
        assertTrue(line.startsWith("[ yapacak ]"), line)
        assertTrue(line.endsWith("corrected"), line)
    }
}
