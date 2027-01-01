// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import helium314.keyboard.latin.WordComposer
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.common.CoordinateUtils
import helium314.keyboard.latin.common.StringUtils
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import suffixchain.engine.FixRule
import suffixchain.engine.LetterGuess
import suffixchain.engine.Tap
import suffixchain.engine.TapModel
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class KeyboardLettersTest {
    private val turkish = Locale.forLanguageTag("tr")
    private val letters = TurkishKeys.rows.joinToString("")

    /** The same keys in key widths and rows, as the terminal tools give them, round on the glass. */
    private val terminal = TapModel.fromKeyCentres(
        TurkishKeys.rows.flatMapIndexed { row, keys -> keys.mapIndexed { n, letter -> letter to (TurkishKeys.x(row, n) / 90.0 to row.toDouble()) } }.toMap(),
        0.25, 0.25 * 90 / 165,
    )

    /** What [picture] says about [letter] typed alone and touched at ([x], [y]). */
    private fun guesses(picture: KeyboardPicture, letter: Char, x: Int, y: Int): List<LetterGuess> =
        picture.reading(TouchPoints(intArrayOf(x), intArrayOf(y), 0), letter.toString()).at(0, letter)

    private fun assertSame(expected: List<LetterGuess>, actual: List<LetterGuess>, what: String) {
        assertEquals(expected.map { it.letter }, actual.map { it.letter }, what)
        expected.zip(actual).forEach { (a, b) -> assertEquals(a.support, b.support, 1e-9, "$what: ${a.letter}") }
    }

    /** [picture] reads a touch 40 pixels right of every key's centre as the terminal's picture does. */
    private fun assertTerminalPicture(picture: KeyboardPicture) {
        for (letter in letters) {
            val (x, y) = TurkishKeys.centre(letter)
            val row = TurkishKeys.rowY.indexOf(y)
            assertSame(terminal.guesses(letter, Tap((x + 40) / 90.0, row.toDouble())), guesses(picture, letter, x + 40, y), "guesses for $letter")
        }
    }

    @Test fun `the Turkish layout in pixels gives the terminal's picture`() = assertTerminalPicture(TurkishKeys.picture)

    @Test fun aKeyboardWithoutTheLettersRestoresThem() {
        assertEquals(FixRule.PLAIN.withNames().withOtherLanguageDigits().withFirstSuggestion().withShortWords().withSwappedLetters().withSwapsOverSpelling().withMarkedTwins().withTwinsOfNoWord(), UsKeys.picture.rule)
        assertEquals(TestPack.plainLetters, UsKeys.picture.lacking)
        val reading = UsKeys.picture.reading(null, "yaptim")
        assertEquals("ı", reading.restoresOf('i'))
        assertEquals("", reading.restoresOf('y'))
        assertEquals(FixRule.PLAIN.withNames().withOtherLanguageDigits().withFirstSuggestion().withShortWords().withSwappedLetters().withSwapsOverSpelling().withMarkedTwins().withTwinsOfNoWord(), reading.rule)
    }

    @Test fun aKeyboardWithEveryLetterAsksAsBefore() {
        // The pack's pairs are handed over, and a Turkish layout has a key for each of their letters.
        val picture = KeyboardLetters.pictureOf(TurkishKeys.keys, turkish, TestPack.plainLetters)
        assertEquals(FixRule.KEYBOARD.withNames().withOtherLanguageDigits().withFirstSuggestion().withShortWords().withSwappedLetters().withSwapsOverSpelling().withMarkedTwins().withTwinsOfNoWord(), picture.rule)
        assertEquals(emptyMap(), picture.lacking)
        val reading = picture.reading(null, "yaptim")
        assertEquals(FixRule.KEYBOARD.withNames().withOtherLanguageDigits().withFirstSuggestion().withShortWords().withSwappedLetters().withSwapsOverSpelling().withMarkedTwins().withTwinsOfNoWord(), reading.rule)
        assertEquals("", reading.restoresOf('i'))
        // And a keyboard that was told of no pairs, as with a pack built before them.
        assertEquals(FixRule.KEYBOARD.withNames().withOtherLanguageDigits().withFirstSuggestion().withShortWords().withSwappedLetters().withSwapsOverSpelling().withMarkedTwins().withTwinsOfNoWord(), KeyboardLetters.pictureOf(UsKeys.keys, turkish).rule)
    }

    @Test fun aKeyboardOfAnotherLanguageKeepsThatLanguagesWords() {
        val rule = UsKeys.pictureOfAnotherLanguage.rule
        assertEquals(Long.MAX_VALUE, rule.restoreOtherFrom)
        assertEquals(3.0, rule.restoreMargin)
        assertEquals(FixRule.PLAIN.withNames().withOtherLanguageDigits().withFirstSuggestion().withShortWords().withSwappedLetters().withSwapsOverSpelling().withMarkedTwins().withTwinsOfNoWord(), rule.copy(restoreOtherFrom = FixRule.PLAIN.restoreOtherFrom))
        // With every key it is the old rule, whatever the keyboard's language.
        assertEquals(FixRule.KEYBOARD.withNames().withOtherLanguageDigits().withFirstSuggestion().withShortWords().withSwappedLetters().withSwapsOverSpelling().withMarkedTwins().withTwinsOfNoWord(), KeyboardLetters.pictureOf(TurkishKeys.keys, turkish, TestPack.plainLetters, ownLanguage = false).rule)
    }

    @Test fun `capital keys give the picture of their small letters`() =
        assertTerminalPicture(KeyboardLetters.pictureOf(TurkishKeys.keys(listOf("QWERTYUIOPĞÜ", "ASDFGHJKLŞİ", "ZXCVBNMÖÇ")), turkish))

    @Test fun `keys that are not letters are left out`() =
        assertTerminalPicture(KeyboardLetters.pictureOf(TurkishKeys.keys + LetterKey(','.code, 215, 2180) + LetterKey(' '.code, 540, 2180), turkish))

    @Test fun `a tap at the border speaks equally for both keys`() {
        val points = TurkishKeys.points("yaoan")
        points.xs[2] = 810 // the border between o and p
        val first = TurkishKeys.picture.reading(points, "yaoan").at(2, 'o').first()
        assertEquals('p', first.letter)
        assertTrue(first.support > 0.99, "support ${first.support}")
    }

    @Test fun `a tap in the middle of a key hardly speaks for its neighbour`() {
        val p = TurkishKeys.picture.reading(TurkishKeys.points("yaoan"), "yaoan").at(2, 'o').first { it.letter == 'p' }
        assertTrue(p.support < 0.001, "support ${p.support}")
    }

    private fun assertNoTouchPoint(guesses: List<LetterGuess>) {
        assertTrue(guesses.isNotEmpty())
        guesses.forEach { assertEquals(TapModel.NO_TAP, it.support, 0.0, "support for ${it.letter}") }
    }

    @Test fun `a point far from its letter's key is no touch point`() {
        val (x, y) = TurkishKeys.centre('p')
        assertNoTouchPoint(guesses(TurkishKeys.picture, 'o', x, y))
    }

    @Test fun `a letter without a point is no touch point`() {
        assertNoTouchPoint(guesses(TurkishKeys.picture, 'o', Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE))
        val one = TurkishKeys.points("o")
        assertNoTouchPoint(TurkishKeys.picture.reading(one, "oo").at(1, 'o')) // a word longer than its points
        assertNoTouchPoint(TurkishKeys.picture.reading(null, "oo").at(1, 'o'))
    }

    @Test fun `a reopened word has no touch points`() {
        val composer = WordComposer()
        val codePoints = StringUtils.toCodePointArray("geliyor")
        composer.setComposingWord(codePoints, CoordinateUtils.newCoordinateArray(codePoints.size, 100, 100))
        assertNull(TouchPoints.of(composer))
        composer.setKeptOpenAfterTap()
        assertEquals(7, assertNotNull(TouchPoints.of(composer)).keptLetters)
    }

    @Test fun `the letters of a tapped form are never replaced`() {
        val reading = TurkishKeys.picture.reading(TurkishKeys.points("yapacak", keptLetters = 3), "yapacak")
        for (index in 0..2) assertTrue(reading.at(index, "yapacak"[index]).isEmpty(), "letter $index")
        assertTrue(reading.at(3, 'a').isNotEmpty())
    }

    @Test fun `small letters that do not match the typed letters one to one give no touch points`() {
        val picture = KeyboardLetters.pictureOf(TurkishKeys.keys, Locale.ROOT)
        val (x, y) = TurkishKeys.centre('s')
        val points = TouchPoints(intArrayOf(x, x), intArrayOf(y, y), 0)
        assertNoTouchPoint(picture.reading(points, "İs").at(1, 's')) // "İ" is two characters in small letters without Turkish rules
    }

    @Test fun `the number row joins the picture`() {
        val low = TurkishKeys.points("geli5or", low = setOf(4))
        val first = TurkishKeys.pictureWithNumberRow.reading(low, "geli5or").at(4, '5').first()
        assertEquals('y', first.letter)
        assertTrue(first.support > 0.2, "support ${first.support}")
        // touched in its middle the digit hardly speaks for a letter under it
        val middle = TurkishKeys.pictureWithNumberRow.reading(TurkishKeys.points("geli5or"), "geli5or").at(4, '5')
        assertTrue(middle.isNotEmpty() && middle.all { it.support < 0.01 }, "supports ${middle.map { it.support }}")
        // a keyboard without a number row: a digit has no key in the picture and says nothing
        assertTrue(TurkishKeys.picture.reading(low, "geli5or").at(4, '5').isEmpty())
    }

    // ------- Swedish å and ä from a plain a (design 7.31) ---------

    @Test fun `keys without the Swedish letters lack both, and keys with one of them the other`() {
        assertEquals("åä", TurkishKeys.picture.twinLetters)
        assertTrue(TurkishKeys.picture.rule.markedTwins)
        assertEquals("åä", UsKeys.picture.twinLetters)
        assertEquals("å", KeyboardLetters.pictureOf(TwinFacts.keysWith("ä"), turkish).twinLetters)
        assertEquals("ä", KeyboardLetters.pictureOf(TwinFacts.keysWith("å"), turkish).twinLetters)
        assertEquals("", KeyboardLetters.pictureOf(TwinFacts.keysWith("åä"), turkish).twinLetters)
    }

    @Test fun `capital keys count as their small letters`() {
        val shifted = TurkishKeys.keys.map { LetterKey(String(Character.toChars(it.code)).uppercase(turkish).codePointAt(0), it.centreX, it.centreY) }
        assertEquals("åä", KeyboardLetters.pictureOf(shifted, turkish).twinLetters)
        val swedish = TwinFacts.keysWith("ÅÄ").map { if (it.code == 'a'.code) LetterKey('A'.code, it.centreX, it.centreY) else it }
        assertEquals("", KeyboardLetters.pictureOf(swedish, turkish).twinLetters)
    }

    @Test fun `keys without an a lack neither letter`() {
        assertEquals("", KeyboardLetters.pictureOf(TurkishKeys.numberRow, turkish).twinLetters)
        assertEquals("", KeyboardLetters.pictureOf(TurkishKeys.keys.filter { it.code != 'a'.code }, turkish).twinLetters)
    }

    @Test fun `the distances of the touch points are given without the letters`() {
        val text = TurkishKeys.picture.offsets(TurkishKeys.points("yao", 2 to 'p'), "yao")
        assertEquals("0.00,0.00 0.00,0.00 0.46,0.00", text)
        assertEquals("- -", TurkishKeys.picture.offsets(null, "ya"))
    }
}
