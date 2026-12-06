package suffixchain.cli

import suffixchain.engine.Tap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TurkishQTest {
    @Test
    fun oMayHaveBeenMeantAsTheKeysAroundIt() = assertEquals(setOf('ı', 'p', 'k', 'l'), TurkishQ.swaps.of('o').toSet())

    @Test
    fun eMayHaveBeenMeantAsTheKeysAroundIt() = assertEquals(setOf('w', 'r', 'd', 's'), TurkishQ.swaps.of('e').toSet())

    @Test
    fun twoRowsApartIsNotANeighbour() = assertTrue('m' !in TurkishQ.swaps.of('o'))

    @Test
    fun aTapBetweenOAndPSpeaksForBoth() = // o is at x 8.5, p at 9.5
        assertEquals(1.0, TurkishQ.tapModel().guesses('o', Tap(9.0, 0.0)).first { it.letter == 'p' }.support, 1e-9)

    @Test
    fun theTapModelGuessesTheSameKeysAsTheLetterTable() {
        for (letter in TurkishQ.centres.keys) {
            assertEquals(TurkishQ.swaps.of(letter).toSet(), TurkishQ.tapModel().guesses(letter, null).map { it.letter }.toSet(), "$letter")
        }
    }

    @Test
    fun theScatterIsRoundOnTheGlass() {
        // Rows are 165 pixels apart where keys are 90 wide, so the same scatter is narrower counted in rows.
        assertEquals(165.0 / 90, TurkishQ.ROW_IN_KEY_WIDTHS, 1e-9)
        val g = TurkishQ.centres.getValue('g')
        val v = TurkishQ.centres.getValue('v')
        val down = 0.25 / TurkishQ.ROW_IN_KEY_WIDTHS
        fun distance(dx: Double, dy: Double) = (dx / 0.25) * (dx / 0.25) + (dy / down) * (dy / down)
        val expected = Math.exp(-(distance(g.first - v.first, 0.6) - distance(0.0, 0.4)) / 2)
        assertEquals(expected, TurkishQ.tapModel().guesses('g', Tap(g.first, 1.4)).first { it.letter == 'v' }.support, 1e-9)
    }

    @Test
    fun theDigitRowSitsOverTheFirstLetterRow() {
        val model = TurkishQ.tapModel()
        assertEquals(listOf('q'), model.lettersUnder('1'))
        assertEquals(listOf('y'), model.lettersUnder('5'))
        assertEquals(listOf('o', 'p'), model.lettersUnder('8'))
        assertEquals(listOf('ü'), model.lettersUnder('0'))
        // low on the 8 and to the right
        assertEquals('p', model.guesses('8', Tap(9.3, -0.6)).first().letter)
    }

    @Test
    fun thePictureKnowsThePartners() {
        val rule = suffixchain.engine.FixRule.TAPS.copy(mixUpSupport = 0.1)
        for ((letter, partner) in TurkishQ.partners) {
            val guess = TurkishQ.tapModel().reading(emptyList(), rule).at(0, letter).first { it.letter == partner }
            assertEquals(0.1 to suffixchain.engine.Change.MIX_UP, guess.support to guess.change, "$letter")
        }
    }
}
