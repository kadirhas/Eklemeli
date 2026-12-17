package suffixchain.engine

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class KeyGridTest {
    private val tr = Locale.forLanguageTag("tr")

    // Two letter rows in pixels: keys 90 apart, rows 165 apart.
    private val keys = listOf(
        DrawnKey('q'.code, 45, 80), DrawnKey('w'.code, 135, 80), DrawnKey('e'.code, 225, 80),
        DrawnKey('a'.code, 50, 245), DrawnKey('s'.code, 148, 245),
    )

    // Digits 1 and 2 one row above: 1 lies over q, 2 over w and e.
    private val digitKeys = listOf(DrawnKey('1'.code, 54, -85), DrawnKey('2'.code, 162, -85))
    private val grid = KeyGrid.of(keys, tr)

    @Test
    fun unitsComeFromTheLetterKeys() {
        assertEquals(90.0, grid.across)
        assertEquals(165.0, grid.down)
    }

    @Test
    fun aTapAtTheBorderSpeaksForTheNeighbour() =
        assertEquals(1.0, grid.reading(intArrayOf(90), intArrayOf(80), 0, "q").at(0, 'q').first { it.letter == 'w' }.support, 1e-9)

    @Test
    fun aNegativePointIsNoPoint() =
        assertEquals(TapModel.NO_TAP, grid.reading(intArrayOf(-1), intArrayOf(-1), 0, "q").at(0, 'q')[0].support)

    @Test
    fun aPointFarFromItsOwnKeyIsNoPoint() = // 0.76 key gaps to the right of q's middle
        assertEquals(TapModel.NO_TAP, grid.reading(intArrayOf(114), intArrayOf(80), 0, "q").at(0, 'q')[0].support)

    @Test
    fun aCapitalIsItsSmallLetter() = assertEquals('w', grid.reading(intArrayOf(90), intArrayOf(80), 0, "Q").at(0, 'q')[0].letter)

    @Test
    fun keptLettersAreNotReplaced() = assertEquals(emptyList(), grid.reading(null, null, 1, "q").at(0, 'q'))

    @Test
    fun aShiftMovesTheMiddle() { // the scatter's middle 0.1 key gaps to the right: a tap there is a centre tap
        val shifted = KeyGrid.of(keys, tr, shiftAcross = 0.1)
        assertTrue(
            shifted.reading(intArrayOf(54), intArrayOf(80), 0, "q").at(0, 'q')[0].support <
                grid.reading(intArrayOf(54), intArrayOf(80), 0, "q").at(0, 'q')[0].support,
        )
    }

    @Test
    fun aShiftUpMovesTheMiddleTowardsTheRowAbove() { // a tap above a's middle speaks less for q once the scatter sits higher
        val shifted = KeyGrid.of(keys, tr, shiftUp = 0.1)
        fun q(grid: KeyGrid) = grid.reading(intArrayOf(50), intArrayOf(190), 0, "a").at(0, 'a').first { it.letter == 'q' }.support
        assertTrue(q(shifted) < q(grid))
    }

    @Test
    fun offsetsNameNoLetter() {
        assertEquals("0.50,0.00", grid.offsets(intArrayOf(90), intArrayOf(80), "q"))
        assertEquals("- -", grid.offsets(null, null, "qw"))
    }

    @Test
    fun neighboursAreTheKeysOneMayBeGuessedFor() {
        assertTrue(grid.areNeighbours('q', 'w'))
        assertTrue(grid.areNeighbours('w', 'q'))
        assertTrue(!grid.areNeighbours('q', 'e'))
        assertTrue(!grid.areNeighbours('q', 'q'))
        assertTrue(!grid.areNeighbours('q', 'x'))
    }

    @Test
    fun theLettersUnderADigit() {
        val withDigits = KeyGrid.of(keys + digitKeys, tr, withDigits = true)
        assertEquals(listOf('q'), withDigits.lettersUnder('1'))
        assertEquals(listOf('w', 'e'), withDigits.lettersUnder('2'))
        assertEquals(emptyList(), grid.lettersUnder('1'))
        assertEquals(emptyList(), KeyGrid.of(keys + digitKeys, tr).lettersUnder('1'))
        assertEquals(grid.down, withDigits.down)
        assertEquals(grid.across, withDigits.across)
    }

    @Test
    fun aGridWithoutLetterKeysAnswersNothing() {
        val empty = KeyGrid.of(listOf(DrawnKey(','.code, 10, 10)), tr)
        assertEquals(emptyList(), empty.reading(intArrayOf(10), intArrayOf(10), 0, "q").at(0, 'q'))
        assertEquals(1.0, empty.across)
    }

    // ---- digit keys in the picture ---------------------------------------------------------------

    // The same keys 200 pixels lower, the digit row above them: 1 over q, 2 over w and e.
    private val lowered = keys.map { DrawnKey(it.code, it.centreX, it.centreY + 200) } + listOf(DrawnKey('1'.code, 54, 115), DrawnKey('2'.code, 162, 115))
    private val withDigits = KeyGrid.of(lowered, tr, withDigits = true)

    @Test
    fun aDigitsTouchSaysHowFarBelowTheMiddleOfItsKeyItLies() {
        val quarter = (withDigits.down / 4).toInt()
        fun depth(y: Int, typed: String = "2") = withDigits.reading(intArrayOf(162), intArrayOf(y), 0, typed).digitDepth(0, typed[0])
        assertEquals(0.0, depth(115)!!, 1e-9)
        assertEquals(quarter / withDigits.down, depth(115 + quarter)!!, 1e-9)
        assertEquals(-quarter / withDigits.down, depth(115 - quarter)!!, 1e-9)
        // a letter has no such answer, nor a digit without a touch point or a grid without its digits
        assertNull(withDigits.reading(intArrayOf(54), intArrayOf(115 + 200), 0, "q").digitDepth(0, 'q'))
        assertNull(withDigits.reading(null, null, 0, "2").digitDepth(0, '2'))
        assertNull(KeyGrid.of(lowered, tr).reading(intArrayOf(162), intArrayOf(115), 0, "2").digitDepth(0, '2'))
    }

    @Test
    fun aDigitIsReadFromWhereItsKeyWasTouched() {
        // low on the 2 and to the right: over e
        val guesses = withDigits.reading(intArrayOf(190), intArrayOf(190), 0, "2").at(0, '2')
        assertEquals(listOf('e', 'w'), guesses.map { it.letter })
        assertTrue(guesses.all { it.change == Change.DIGIT })
        assertTrue(guesses[0].support > guesses[1].support)
        // in the middle of the 2 the tap speaks for the digit
        assertTrue(withDigits.reading(intArrayOf(162), intArrayOf(115), 0, "2").at(0, '2').all { it.support < 0.001 })
        // a grid without its digits knows no digit key
        assertEquals(emptyList(), KeyGrid.of(lowered, tr).reading(intArrayOf(190), intArrayOf(190), 0, "2").at(0, '2'))
    }

    @Test
    fun aDigitIsNeverGuessedForALetter() {
        val high = withDigits.reading(intArrayOf(45), intArrayOf(230), 0, "q").at(0, 'q') // near the upper edge of q
        assertTrue(high.isNotEmpty() && high.none { it.letter.isDigit() })
        val plain = KeyGrid.of(lowered, tr).reading(intArrayOf(45), intArrayOf(230), 0, "q").at(0, 'q')
        assertEquals(plain.map { it.letter to it.support }, high.map { it.letter to it.support })
    }

    @Test
    fun theOffsetOfADigitIsFromItsOwnKey() {
        assertEquals("0.00,0.00 0.50,0.00", withDigits.offsets(intArrayOf(162, 90), intArrayOf(115, 280), "2q"))
        assertEquals("- 0.50,0.00", KeyGrid.of(lowered, tr).offsets(intArrayOf(162, 90), intArrayOf(115, 280), "2q"))
    }

    @Test
    fun theGridHandsThePartnersToThePicture() {
        val rule = FixRule.TAPS.copy(mixUpSupport = 0.1)
        val withPartners = KeyGrid.of(keys, tr, partners = mapOf('q' to 'a', 'a' to 'q', 'e' to 's', 's' to 'e'))
        // a tap in the middle of e says nothing for s, a row below: the rule's number stands for it
        val guess = withPartners.reading(intArrayOf(225), intArrayOf(80), 0, "e", rule).at(0, 'e').first { it.letter == 's' }
        assertEquals(0.1 to Change.MIX_UP, guess.support to guess.change)
        assertTrue(grid.reading(intArrayOf(225), intArrayOf(80), 0, "e", rule).at(0, 'e').none { it.change == Change.MIX_UP })
        assertTrue(withPartners.reading(intArrayOf(225), intArrayOf(80), 0, "e").at(0, 'e').none { it.change == Change.MIX_UP })
    }

    private val turkish = mapOf('c' to "ç", 'g' to "ğ", 'i' to "ı", 'o' to "ö", 's' to "ş", 'u' to "ü")

    /** Rows of letter keys 108 pixels apart, each row half a key further in, rows 165 apart. */
    private fun rows(vararg rows: String): List<DrawnKey> = rows.flatMapIndexed { row, letters ->
        letters.mapIndexed { column, letter -> DrawnKey(letter.code, 54 + 54 * row + 108 * column, 80 + 165 * row) }
    }

    private fun restores(keys: List<DrawnKey>, rule: FixRule = FixRule.PLAIN): Map<Char, String> {
        val reading = KeyGrid.of(keys, tr, plainLetters = turkish).reading(null, null, 0, "", rule)
        return "abcdefghijklmnopqrstuvwxyzçğıöşü".associateWith { reading.restoresOf(it) }.filterValues { it.isNotEmpty() }
    }

    @Test
    fun onlyTheLettersWithoutAKeyAreHandedOver() {
        val us = rows("qwertyuiop", "asdfghjkl", "zxcvbnm")
        assertEquals(turkish, restores(us))
        assertEquals(emptyMap(), restores(rows("qwertyuıopğü", "asdfghjklşi", "zxcvbnmöç")))
        assertEquals(turkish - 'o', restores(us + DrawnKey('ö'.code, 1026, 245)))
        assertEquals(emptyMap(), restores(us, FixRule.KEYBOARD))
        // a grid that was told of no plain letters restores nothing
        assertEquals("", KeyGrid.of(us, tr).reading(null, null, 0, "", FixRule.PLAIN).restoresOf('o'))
        // a plain letter that has no key itself is not handed over: nothing can be typed for it
        assertEquals(mapOf('s' to "ş"), restores(rows("as")))
    }

    @Test
    fun aGridSaysWhichLettersItLacks() {
        val us = rows("qwertyuiop", "asdfghjkl", "zxcvbnm")
        assertEquals(turkish, KeyGrid.of(us, tr, plainLetters = turkish).lacking)
        assertEquals(emptyMap(), KeyGrid.of(rows("qwertyuıopğü", "asdfghjklşi", "zxcvbnmöç"), tr, plainLetters = turkish).lacking)
        assertEquals(emptyMap(), KeyGrid.of(us, tr).lacking)
        assertEquals(emptyMap(), KeyGrid.of(emptyList(), tr, plainLetters = turkish).lacking)
    }

    @Test
    fun aCapitalKeyCountsAsItsSmallLetter() { // the keyboard draws the capital of "i" as "İ" in Turkish
        assertEquals(turkish, restores(rows("QWERTYUİOP", "ASDFGHJKL", "ZXCVBNM")))
    }
}
