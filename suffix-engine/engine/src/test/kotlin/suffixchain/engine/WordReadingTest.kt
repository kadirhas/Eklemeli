package suffixchain.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Made-up keys for the tests of design 7.20: the three letter rows of a QWERTY keyboard, one key
 * gap between neighbouring keys and one row gap between rows, and ten digit keys above them, each
 * over the gap between two letters (the 4 over r and t).
 */
internal object MadeUpKeys {
    private val rows = listOf("qwertyuiop" to 0.0, "asdfghjkl" to 0.5, "zxcvbnm" to 1.5)
    val letters: Map<Char, Pair<Double, Double>> =
        rows.flatMapIndexed { row, (keys, start) -> keys.mapIndexed { column, key -> key to (start + column to row + 1.0) } }.toMap()
    val digits: Map<Char, Pair<Double, Double>> = "1234567890".mapIndexed { column, digit -> digit to (column + 0.5 to 0.0) }.toMap()
    val model = TapModel.fromKeyCentres(letters, digits = digits)

    /** The same keys as a Turkish keyboard has them where it matters: "ı" where "i" was, and "i" at the right of "l". */
    val dotless = TapModel.fromKeyCentres(letters - 'i' + ('ı' to (7.0 to 1.0)) + ('i' to (9.5 to 2.0)), digits = digits)

    val rule = FixRule.KEYBOARD.withNames().withOtherLanguageDigits().withFirstSuggestion()

    private fun middle(key: Char) = letters[key] ?: digits.getValue(key)

    /** A touch on the key of [from], this [share] of the way to the middle of [to]'s key: 0.5 is the border between two keys. */
    fun towards(from: Char, to: Char, share: Double = 0.48): Pair<Double, Double> =
        (middle(to).first - middle(from).first) * share to (middle(to).second - middle(from).second) * share

    /**
     * What the touches say for [typed]: every letter touched in the middle of its key, but for
     * those in [touches], which names how far from the middle (across, down).
     */
    fun meantOf(
        typed: String, touches: Map<Int, Pair<Double, Double>> = emptyMap(), rule: FixRule = this.rule, kept: Int = 0,
        model: TapModel = this.model, keys: Map<Char, Pair<Double, Double>> = letters + digits, keyOf: (Char) -> Char = { it.lowercaseChar() },
    ): Meant = model.reading(
        typed.mapIndexed { index, letter ->
            val key = keys[keyOf(letter)] ?: return@mapIndexed null
            val off = touches[index] ?: (0.0 to 0.0)
            Tap(key.first + off.first, key.second + off.second)
        },
        rule, kept,
    )
}

class WordReadingTest {
    private fun towards(from: Char, to: Char, share: Double = 0.48) = MadeUpKeys.towards(from, to, share)
    private fun read(typed: String, word: String, vararg touches: Pair<Int, Pair<Double, Double>>, kept: Int = 0) =
        WordReadings.of(typed, word, MadeUpKeys.meantOf(typed, mapOf(*touches), kept = kept))

    @Test
    fun theSameLettersReadWithFullSupport() {
        val reading = assertNotNull(read("what", "what"))
        assertEquals(1.0, reading.support)
        assertEquals(0, reading.wrong)
        assertEquals(emptySet(), reading.changes)
    }

    @Test
    fun aLetterTouchedTowardsItsNeighbourIsRead() {
        val reading = assertNotNull(read("wjst", "what", 1 to towards('j', 'h'), 2 to towards('s', 'a')))
        assertEquals(2, reading.wrong)
        assertTrue(reading.support > 0.2, "support ${reading.support}")
        assertEquals(setOf(Change.NEIGHBOUR), reading.changes)
    }

    @Test
    fun lettersTouchedInTheMiddleOfTheirKeysAreNoReading() {
        val reading = read("wjst", "what")
        assertTrue(reading == null || reading.support < 0.001, "support ${reading?.support}")
    }

    @Test
    fun aLetterThatIsNoNeighbourIsNoReading() = assertNull(read("wpat", "what", 1 to towards('p', 'o')))

    @Test
    fun anApostropheCostsNothing() {
        val whole = assertNotNull(read("dont", "don't"))
        assertEquals(1.0, whole.support)
        assertEquals(0, whole.wrong)
        assertEquals(1, assertNotNull(read("dpnt", "don't", 1 to towards('p', 'o'))).wrong)
    }

    @Test
    fun oneLetterTooManyAndOneMissing() {
        val doubled = assertNotNull(read("whaat", "what"))
        assertEquals(0.2, doubled.support, 1e-9)
        assertEquals(1, doubled.wrong)
        assertEquals(setOf(Change.DROPPED), doubled.changes)
        // "p" is no neighbour of "h" or of "a"; "s" is one of "a"
        assertEquals(0.05, assertNotNull(read("whpat", "what")).support, 1e-9)
        assertEquals(0.2, assertNotNull(read("whsat", "what")).support, 1e-9)
        val missing = assertNotNull(read("wht", "what"))
        assertEquals(0.02, missing.support, 1e-9)
        assertEquals(1, missing.wrong)
        assertEquals(setOf(Change.ADDED), missing.changes)
        assertNull(read("wt", "what"))
        assertNull(read("whaaat", "what"))
    }

    @Test
    fun aDigitIsReadOnlyBelowItsKeyAndWithSupport() {
        val low = towards('4', 't', 0.5) // half a row below the middle of the 4, on the side of "t"
        val reading = assertNotNull(read("toge4jer", "together", 4 to low, 5 to towards('j', 'h')))
        assertEquals(2, reading.wrong)
        assertEquals(setOf(Change.DIGIT, Change.NEIGHBOUR), reading.changes)
        assertNull(read("toge4jer", "together", 5 to towards('j', 'h')))
        // below its key, but on the side of "r": the touch does not speak for "t"
        assertNull(read("toge4jer", "together", 4 to towards('4', 'r', 0.5).let { it.first - 0.2 to it.second }, 5 to towards('j', 'h')))
        // far to the side of "t", so that the touch speaks for it, but not below its own key
        assertNull(read("toge4jer", "together", 4 to (0.45 to 0.35), 5 to towards('j', 'h')))
        assertNull(read("toge4her", "toge4her", 4 to low))
    }

    @Test
    fun aDigitIsNeverDroppedAsALetterTooMany() {
        // touched in the middle of its key the digit is no letter, and it is not left out either
        assertNull(read("wha4t", "what"))
        // touched towards "t" it is read as that letter, and the "t" behind it is the one too many
        val reading = assertNotNull(read("wha4t", "what", 3 to towards('4', 't', 0.5)))
        assertEquals(2, reading.wrong)
        assertEquals(setOf(Change.DIGIT, Change.DROPPED), reading.changes)
    }

    @Test
    fun theLettersOfATappedFormAreNeverRead() {
        assertNotNull(read("ehat", "what", 0 to towards('e', 'w')))
        assertNull(read("ehat", "what", 0 to towards('e', 'w'), kept = 2))
        assertNull(read("wwhat", "what", kept = 2))
        assertNull(read("wat", "what", kept = 2))
        assertNotNull(read("wha", "what", kept = 2))
    }

    @Test
    fun moreWrongLettersThanTheRuleAllows() {
        assertNull(read("esr", "wat", 0 to towards('e', 'w'), 1 to towards('s', 'a'), 2 to towards('r', 't')))
        assertEquals(3, assertNotNull(read("ejst", "what", 0 to towards('e', 'w'), 1 to towards('j', 'h'), 2 to towards('s', 'a'))).wrong)
        assertNull(read("ejsr", "what", 0 to towards('e', 'w'), 1 to towards('j', 'h'), 2 to towards('s', 'a'), 3 to towards('r', 't')))
        // a change of length is one of the wrong letters
        assertNull(read("ejs", "what", 0 to towards('e', 'w'), 1 to towards('j', 'h'), 2 to towards('s', 'a')))
    }

    @Test
    fun aCapitalIIsTheIOfTheWord() {
        val whole = assertNotNull(read("Into", "into"))
        assertEquals(1.0, whole.support)
        assertEquals(0, whole.wrong)
        assertEquals(1, assertNotNull(read("In4o", "into", 2 to towards('4', 't', 0.5))).wrong)
        assertEquals(1.0, assertNotNull(read("what", "What")).support)
    }

    @Test
    fun aCapitalIFromTheKeyOfTheDotlessLetterIsReadFromThatKey() {
        fun read(typed: String, word: String, vararg touches: Pair<Int, Pair<Double, Double>>) = WordReadings.of(
            typed, word,
            MadeUpKeys.meantOf(
                typed, mapOf(*touches), model = MadeUpKeys.dotless,
                keys = MadeUpKeys.letters + MadeUpKeys.digits + ('ı' to (7.0 to 1.0)) + ('i' to (9.5 to 2.0)),
                keyOf = { if (it == 'I') 'ı' else it.lowercaseChar() },
            ),
        )
        assertEquals(1.0, assertNotNull(read("Into", "into")).support)
        // "l" lies beside the key of "i" and far from the key that was touched
        assertNull(read("Iike", "like"))
        assertEquals(1, assertNotNull(read("Iut", "out", 0 to (0.48 to 0.0))).wrong)
    }

    @Test
    fun lettersOutsideThePacksAlphabetAreRead() =
        assertEquals(1, assertNotNull(read("qyick", "quick", 1 to towards('y', 'u'))).wrong)

    @Test
    fun aWordWithAnythingButLettersAndApostrophesIsNoReading() {
        assertNull(read("what", "wh at"))
        assertNull(read("what", "wh-at"))
        assertNull(read("what", ""))
    }

    @Test
    fun ofSeveralWaysToReadTheBestSupportedIsReturned() {
        // "whhat": either "h" may be the one too many; both stand beside their like
        assertEquals(0.2, assertNotNull(read("whhat", "what")).support, 1e-9)
        // "j" for "h": read as that neighbour when it was touched towards it, whatever else could be tried
        assertTrue(assertNotNull(read("wjat", "what", 1 to towards('j', 'h'))).support > 0.5)
    }
}
