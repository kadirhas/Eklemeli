package suffixchain.cli

import suffixchain.engine.EngineOptions
import suffixchain.engine.LanguagePack
import suffixchain.engine.PackEntry
import suffixchain.engine.PersonalEngine
import suffixchain.engine.StemPack
import suffixchain.engine.SuffixEngine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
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

    @Test
    fun aWordTappedTowardsAFarCommonerWordIsOfferedAndNotWritten() {
        // as the keyboard answers since 0.8.0
        val words = listOf(PackEntry("geldim", emptyList(), "geldim", 2000), PackEntry("geldin", emptyList(), "geldin", 100))
        val engine = SuffixEngine(LanguagePack.of("tr", StemPack.entries + words, StemPack.rule), EngineOptions(slots = 3))
        val line = Demo.bar(PersonalEngine(engine, slots = 3), "geldin/m")
        assertTrue(line.endsWith("the bar offers geldim, the space leaves geldin"), line)
        assertFalse("the space writes" in line, line)
        // tapped in the middle of its key, the word gets no offer
        assertFalse("offers" in Demo.bar(PersonalEngine(engine, slots = 3), "geldin!"))
    }

    private val turkish = mapOf('c' to "ç", 'g' to "ğ", 'i' to "ı", 'o' to "ö", 's' to "ş", 'u' to "ü")

    @Test
    fun theUsLayoutShowsTheRestoredWord() {
        val line = Demo.bar(personal(), "yaptim", Layout.US, turkish)
        assertTrue(line.startsWith("[ yaptım ]"), line)
        assertTrue(line.endsWith("; the space writes yaptım"), line)
        // the same letters on the Turkish layout are not restored
        assertFalse("yaptım" in Demo.bar(personal(), "yaptim"), Demo.bar(personal(), "yaptim"))
    }

    @Test
    fun theUsLayoutSaysWhatIsOnlyOffered() {
        val words = listOf("oldu" to 370L, "öldü" to 60L).map { PackEntry(it.first, emptyList(), it.first, it.second) }
        val personal = PersonalEngine(SuffixEngine(LanguagePack.of("tr", words), EngineOptions(slots = 3)), slots = 3)
        val line = Demo.bar(personal, "oldu", Layout.US, turkish)
        assertTrue(line.endsWith("; the space leaves it; offered: öldü"), line)
    }

    @Test
    fun theNotationWorksOnTheUsLayout() {
        val (letters, taps) = Demo.typed("o/pg!", Layout.US)
        assertEquals("og", letters)
        assertTrue(taps[0]!!.x > 8.9 && taps[0]!!.x < 9.0, "${taps[0]!!.x}")
        assertEquals(5.0 to 1.0, taps[1]!!.x to taps[1]!!.y)
        val error = assertFailsWith<IllegalArgumentException> { Demo.typed("ö!", Layout.US) }
        assertTrue("US layout" in error.message!!, error.message)
    }
}
