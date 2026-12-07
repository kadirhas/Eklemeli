package suffixchain.cli

import suffixchain.engine.StemPack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class FingerTest {
    @Test
    fun theSameWordIsTypedTheSameEveryRun() {
        val first = Finger(0.25).type("yapacaklar")!!
        val again = Finger(0.25).type("yapacaklar")!!
        assertEquals(first.letters, again.letters)
        assertEquals(first.taps.map { it.x to it.y }, again.taps.map { it.x to it.y })
        assertNotEquals(first.taps.map { it.x to it.y }, Finger(0.25).type("yapacaklar", attempt = 1)!!.taps.map { it.x to it.y })
    }

    @Test
    fun aSteadyFingerHitsEveryKey() {
        val typed = Finger(0.01).type("yapacak")!!
        assertEquals("yapacak", typed.letters)
        assertEquals(0, typed.wrong)
        assertEquals(7, typed.taps.size)
    }

    @Test
    fun aWrongLetterIsTheKeyUnderTheTap() {
        val model = TurkishQ.tapModel()
        var wrongLetters = 0
        for (word in StemPack.entries.map { it.surface }.distinct()) {
            val typed = Finger(0.6).type(word) ?: continue
            assertEquals(word.length, typed.letters.length)
            typed.letters.forEachIndexed { i, letter -> assertEquals(model.keyAt(typed.taps[i]), letter, word) }
            assertEquals(word.indices.count { word[it] != typed.letters[it] }, typed.wrong, word)
            wrongLetters += typed.wrong
        }
        assertTrue(wrongLetters > 0)
    }

    @Test
    fun theScatterIsAsWideAsAsked() {
        // the taps on one key, over many words: their spread across is the finger's, down it is narrower by the row height
        val taps = (0 until 4000).map { Finger(0.25).type("a", attempt = it)!!.taps[0] }
        val a = TurkishQ.centres.getValue('a')
        fun spread(values: List<Double>) = Math.sqrt(values.sumOf { it * it } / values.size)
        assertEquals(0.25, spread(taps.map { it.x - a.first }), 0.02)
        assertEquals(0.25 / TurkishQ.ROW_IN_KEY_WIDTHS, spread(taps.map { it.y - a.second }), 0.01)
    }

    @Test
    fun aShiftedKeyIsHitOffToOneSide() {
        val finger = Finger(0.01, mapOf('p' to (-0.6 to 0.0)))
        assertEquals("yao", finger.type("yap")!!.letters)
        assertEquals(1, finger.type("yap")!!.wrong)
        assertEquals(setOf('p'), finger.shiftedLetters)
    }

    @Test
    fun aWordWithALetterWithoutAKeyIsNotTyped() = assertEquals(null, Finger(0.25).type("yâp"))

    @Test
    fun aCleanDrawCanStartAtAnyAttempt() {
        val finger = Finger(0.30)
        val clean = (0 until 5).map { finger.typeCleanly("yapacaklar", attempts = 40, from = it * 40)!! }
        assertTrue(clean.all { it.wrong == 0 && it.letters == "yapacaklar" })
        assertTrue(clean.map { it.taps[0].x }.distinct().size > 1)
    }

    private val turkish = mapOf('c' to "ç", 'g' to "ğ", 'i' to "ı", 'o' to "ö", 's' to "ş", 'u' to "ü")

    @Test
    fun aFingerOnTheUsLayoutAimsAtThePlainKey() {
        val typed = Finger(0.0, layout = Layout.US, plainLetters = turkish).type("görüşürüz")!!
        assertEquals("gorusuruz", typed.letters)
        assertEquals(0, typed.wrong)
        assertEquals(Layout.US.centres.getValue('o'), typed.taps[1].x to typed.taps[1].y)
        // a wrong letter is a tap on another key than the one aimed at, not a letter that differs from the word
        val shaky = Finger(0.6, layout = Layout.US, plainLetters = turkish).type("görüşürüz")!!
        assertEquals("gorusuruz".indices.count { "gorusuruz"[it] != shaky.letters[it] }, shaky.wrong)
        assertEquals(null, Finger(0.25, layout = Layout.US).type("görüşürüz")) // no plain letters named: no key for "ö"
    }

    @Test
    fun theDefaultFingerTypesAsBefore() { // the numbers of the finger before it knew of layouts
        val typed = Finger(0.25).type("yapacaklar")!!
        assertEquals("yapacaklar", typed.letters)
        assertEquals(0, typed.wrong)
        assertEquals(5.3666823543357305, typed.taps[0].x, 1e-12)
        assertEquals(0.12261455213160193, typed.taps[0].y, 1e-12)
        assertEquals(3.783966822525111, typed.taps[9].x, 1e-12)
        assertEquals(-0.02315301467819662, typed.taps[9].y, 1e-12)
    }
}
