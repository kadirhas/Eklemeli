package suffixchain.engine

import kotlin.test.Test
import kotlin.test.assertEquals

class TapModelTest {
    // x in key widths, y in rows; every key scatters 0.25 both ways
    private val model = TapModel.fromKeyCentres(mapOf('a' to (0.0 to 0.0), 'b' to (1.0 to 0.0), 'd' to (0.0 to 1.0), 'z' to (5.0 to 5.0)))

    private fun support(typed: Char, x: Double, y: Double, of: Char) = model.guesses(typed, Tap(x, y)).first { it.letter == of }.support

    @Test
    fun aTapInTheMiddleSpeaksForItsOwnKey() = assertEquals(3.35e-4, support('a', 0.0, 0.0, 'b'), 1e-6)

    @Test
    fun aTapAtTheBorderSpeaksForBothKeys() = assertEquals(1.0, support('a', 0.5, 0.0, 'b'), 1e-9)

    @Test
    fun aTapNearTheBorderIsInBetween() = assertEquals(0.2019, support('a', 0.4, 0.0, 'b'), 1e-4)

    @Test
    fun supportNeverExceedsOne() = assertEquals(1.0, support('a', 0.6, 0.0, 'b'), 1e-9)

    @Test
    fun downCountsLikeAcross() = assertEquals(0.2019, support('a', 0.0, 0.4, 'd'), 1e-4)

    @Test
    fun theBestSupportedComesFirst() = assertEquals(listOf('b', 'd'), model.guesses('a', Tap(0.4, 0.0)).map { it.letter })

    @Test
    fun onlyTheKeysAroundAKeyAreGuessed() = assertEquals(listOf('a'), model.guesses('b', Tap(1.0, 0.0)).map { it.letter })

    @Test
    fun aWiderKeyTakesMoreOfItsNeighbourhood() {
        val wide = TapModel(mapOf('a' to KeyPicture(0.0, 0.0, 0.25, 0.25), 'b' to KeyPicture(1.0, 0.0, 0.5, 0.5)))
        assertEquals(0.0338, wide.guesses('a', Tap(0.0, 0.0))[0].support, 1e-4)
    }

    @Test
    fun lettersWithoutATouchPointGetTheFixedNumber() {
        val meant = model.reading(listOf(Tap(0.0, 0.0), null))
        assertEquals(listOf(TapModel.NO_TAP, TapModel.NO_TAP), meant.at(1, 'a').map { it.support })
        assertEquals(listOf(TapModel.NO_TAP, TapModel.NO_TAP), meant.at(7, 'a').map { it.support }) // beyond the taps
        assertEquals(emptyList(), meant.at(-1, 'a'))
        assertEquals(listOf('b', 'd'), meant.at(1, 'a').map { it.letter })
    }

    @Test
    fun aLetterWithoutAKeyIsLeftAlone() {
        assertEquals(emptyList(), model.guesses('â', Tap(0.0, 0.0)))
        assertEquals(emptyList(), model.guesses('â', null))
    }

    @Test
    fun keptLettersAreNeverReplaced() {
        val meant = model.reading(listOf(Tap(0.5, 0.0), Tap(0.5, 0.0)), keptLetters = 1)
        assertEquals(emptyList(), meant.at(0, 'a'))
        assertEquals('b', meant.at(1, 'a')[0].letter)
    }

    @Test
    fun aReadingCarriesItsRule() {
        val rule = FixRule(floor = 7.0)
        assertEquals(7.0, model.reading(emptyList(), rule).rule.floor)
        assertEquals(FixRule.TAPS, model.reading(emptyList()).rule)
    }

    @Test
    fun theKeyUnderATap() {
        assertEquals('a', model.keyAt(Tap(0.4, 0.1)))
        assertEquals('b', model.keyAt(Tap(0.6, 0.1)))
        assertEquals(null, TapModel(emptyMap()).keyAt(Tap(0.0, 0.0)))
    }
}
