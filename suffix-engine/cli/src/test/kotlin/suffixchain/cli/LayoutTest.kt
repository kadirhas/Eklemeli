package suffixchain.cli

import suffixchain.engine.FixRule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LayoutTest {
    private val turkish = mapOf('c' to "ç", 'g' to "ğ", 'i' to "ı", 'o' to "ö", 's' to "ş", 'u' to "ü")

    @Test
    fun theTurkishLayoutIsTheOneOfTurkishQ() {
        assertEquals(TurkishQ.centres, Layout.TURKISH_Q.centres)
        assertEquals(TurkishQ.digits, Layout.TURKISH_Q.digits)
        assertEquals(TurkishQ.ROW_IN_KEY_WIDTHS, Layout.TURKISH_Q.rowInKeyWidths)
        // the numbers themselves: twelve keys 90 pixels wide, the second row eleven keys over the same width
        assertEquals(8.5 to 0.0, Layout.TURKISH_Q.centres['o'])
        assertEquals(50.0 / 90 to 1.0, Layout.TURKISH_Q.centres['a'])
        assertEquals(32, Layout.TURKISH_Q.centres.size)
    }

    @Test
    fun theUsLayoutHasTwentySixKeysHalfAKeyFurtherInEachRow() {
        assertEquals(26, Layout.US.centres.size)
        assertEquals(0.5 to 0.0, Layout.US.centres['q'])
        assertEquals(8.5 to 0.0, Layout.US.centres['o'])
        assertEquals(1.0 to 1.0, Layout.US.centres['a'])
        assertEquals(2.0 to 2.0, Layout.US.centres['z'])
        assertEquals(0.5 to -1.0, Layout.US.digits['1'])
        assertEquals(165.0 / 108, Layout.US.rowInKeyWidths)
    }

    @Test
    fun aPlainKeyboardTypesThePlainLetter() {
        assertEquals("ogrendim", Layout.US.typed("öğrendim", turkish))
        assertEquals("isik", Layout.US.typed("ışık", turkish))
        assertEquals("öğrendim", Layout.TURKISH_Q.typed("öğrendim", turkish))
        assertNull(Layout.US.typed("öğrendim", emptyMap()))
        assertNull(Layout.US.typed("naïve", turkish))
        assertEquals('o', Layout.US.keyFor('ö', turkish))
        assertEquals('o', Layout.US.keyFor('o', turkish))
        assertEquals('ö', Layout.TURKISH_Q.keyFor('ö', turkish))
        assertNull(Layout.TURKISH_Q.keyFor('ï', turkish))
    }

    @Test
    fun onlyWhatTheLayoutLacksIsRestored() {
        assertEquals("ö", Layout.US.tapModel(plainLetters = turkish).reading(emptyList(), FixRule.PLAIN).restoresOf('o'))
        assertEquals("", Layout.TURKISH_Q.tapModel(plainLetters = turkish).reading(emptyList(), FixRule.PLAIN).restoresOf('o'))
        assertEquals(FixRule.PLAIN, Layout.US.rule(turkish))
        assertEquals(FixRule.KEYBOARD, Layout.TURKISH_Q.rule(turkish))
        assertEquals(FixRule.KEYBOARD, Layout.US.rule(emptyMap()))
    }
}
