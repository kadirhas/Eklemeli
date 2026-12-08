package suffixchain.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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

    // ---- a digit key one row above ---------------------------------------------------------------

    /** The 8 sits over a and b, one row above them. */
    private val withDigit = TapModel.fromKeyCentres(
        mapOf('a' to (0.0 to 0.0), 'b' to (1.0 to 0.0), 'd' to (0.0 to 1.0), 'z' to (5.0 to 5.0)), digits = mapOf('8' to (0.5 to -1.0)),
    )

    @Test
    fun aDigitsGuessesAreTheLettersUnderIt() {
        // low on the digit key and to the right: the tap speaks for b
        val guesses = withDigit.guesses('8', Tap(0.7, -0.6))
        assertEquals(listOf('b', 'a'), guesses.map { it.letter })
        assertTrue(guesses.all { it.change == Change.DIGIT })
        assertTrue(guesses[0].support > 10 * guesses[1].support)
        assertEquals(listOf('a', 'b'), withDigit.guesses('8', Tap(0.3, -0.6)).map { it.letter })
        // in the middle of the digit key the tap speaks for the digit
        assertTrue(withDigit.guesses('8', Tap(0.5, -1.0)).all { it.support < 0.001 })
        // without a touch point
        // without a touch point nothing says the digit was not meant: it came from a popup, or the word was reopened
        assertEquals(emptyList(), withDigit.guesses('8', null))
    }

    @Test
    fun aDigitIsNeverGuessedForALetter() {
        assertTrue(withDigit.guesses('a', Tap(0.2, -0.4)).none { it.letter.isDigit() })
        assertEquals(model.guesses('a', Tap(0.2, -0.4)).map { it.letter to it.support }, withDigit.guesses('a', Tap(0.2, -0.4)).map { it.letter to it.support })
        assertTrue(withDigit.guesses('a', Tap(0.2, -0.4)).all { it.change == Change.NEIGHBOUR })
    }

    @Test
    fun withoutDigitKeysADigitHasNoGuesses() = assertEquals(emptyList(), model.guesses('8', Tap(0.5, -1.0)))

    @Test
    fun theLettersUnderADigitNearestFirst() {
        val model = TapModel.fromKeyCentres(mapOf('a' to (0.0 to 0.0), 'b' to (1.0 to 0.0), 'd' to (0.0 to 1.0)), digits = mapOf('1' to (0.1 to -1.0), '2' to (0.6 to -1.0), '9' to (3.0 to -1.0)))
        assertEquals(listOf('a'), model.lettersUnder('1'))
        assertEquals(listOf('b', 'a'), model.lettersUnder('2'))
        assertEquals(emptyList(), model.lettersUnder('9'))
        assertEquals(emptyList(), model.lettersUnder('a'))
    }

    // ---- a letter and the letter it is mixed up with ---------------------------------------------

    /** The keys of [model], with letters that are mixed up with each other: a and z lie far apart, a and b are neighbours. */
    private fun withPartners(vararg pairs: Pair<Char, Char>) = TapModel.fromKeyCentres(
        mapOf('a' to (0.0 to 0.0), 'b' to (1.0 to 0.0), 'd' to (0.0 to 1.0), 'z' to (5.0 to 5.0)),
        partners = pairs.flatMap { (a, b) -> listOf(a to b, b to a) }.toMap(),
    )

    private val mixUp = FixRule.TAPS.copy(mixUpSupport = 0.1)

    @Test
    fun aPartnerIsGuessedWithTheRulesNumber() {
        val guesses = withPartners('a' to 'z').reading(listOf(Tap(0.0, 0.0)), mixUp).at(0, 'a')
        val partner = guesses.first { it.letter == 'z' }
        assertEquals(0.1, partner.support)
        assertEquals(Change.MIX_UP, partner.change)
        // the tap in the middle of the key speaks less for the keys around it: the partner comes first
        assertEquals(listOf('z', 'b', 'd'), guesses.map { it.letter })
        assertEquals(listOf('a'), withPartners('a' to 'z').reading(emptyList(), mixUp).at(0, 'z').map { it.letter })
    }

    @Test
    fun withoutTheSwitchNoPartner() {
        val model = withPartners('a' to 'z')
        assertTrue(model.reading(listOf(Tap(0.0, 0.0))).at(0, 'a').none { it.letter == 'z' })
        assertTrue(model.guesses('a', Tap(0.0, 0.0)).none { it.letter == 'z' })
        assertTrue(this.model.reading(listOf(Tap(0.0, 0.0)), mixUp).at(0, 'a').none { it.letter == 'z' })
    }

    @Test
    fun aPartnerThatIsANeighbourKeepsTheBetterOfTheTwo() {
        val model = withPartners('a' to 'b')
        // at the border the tap speaks for b by itself
        val atBorder = model.reading(listOf(Tap(0.5, 0.0)), mixUp).at(0, 'a').filter { it.letter == 'b' }
        assertEquals(listOf(1.0 to Change.NEIGHBOUR), atBorder.map { it.support to it.change })
        // in the middle of a it does not
        val inMiddle = model.reading(listOf(Tap(0.0, 0.0)), mixUp).at(0, 'a').filter { it.letter == 'b' }
        assertEquals(listOf(0.1 to Change.MIX_UP), inMiddle.map { it.support to it.change })
    }

    @Test
    fun aKeptLetterHasNoPartner() = assertEquals(emptyList(), withPartners('a' to 'z').reading(emptyList(), mixUp, keptLetters = 1).at(0, 'a'))

    @Test
    fun restoresAreOnlyNamedUnderARuleThatRestores() {
        val model = TapModel.fromKeyCentres(mapOf('o' to (8.5 to 0.0), 'p' to (9.5 to 0.0)), restores = mapOf('o' to "ö"))
        assertEquals("ö", model.reading(emptyList(), FixRule.PLAIN).restoresOf('o'))
        assertEquals("", model.reading(emptyList(), FixRule.PLAIN).restoresOf('p'))
        assertEquals("", model.reading(emptyList(), FixRule.KEYBOARD).restoresOf('o'))
        // the taps' own guesses do not change
        assertEquals(
            model.reading(emptyList(), FixRule.KEYBOARD).at(0, 'o').map { it.letter },
            model.reading(emptyList(), FixRule.PLAIN).at(0, 'o').map { it.letter },
        )
    }

    @Test
    fun onlyTheRuleForAPlainKeyboardRestores() {
        for (rule in listOf(FixRule.ONE_LETTER, FixRule.TAPS, FixRule.MISSED, FixRule.KEYBOARD)) assertEquals(false, rule.restores)
        assertEquals(true, FixRule.PLAIN.restores)
        assertEquals(3.0, FixRule.PLAIN.restoreMargin)
        assertEquals(10_000L, FixRule.PLAIN.restoreOtherFrom)
        // Apart from its two numbers for restoring it is the keyboard's rule.
        assertEquals(FixRule.KEYBOARD, FixRule.PLAIN.copy(restoreMargin = Double.POSITIVE_INFINITY, restoreOtherFrom = Long.MAX_VALUE))
        assertEquals(5, Change.RESTORED.ordinal) // appended last: the bits of the others stay
    }
}
