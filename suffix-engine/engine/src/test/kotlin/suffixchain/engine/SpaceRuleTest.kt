package suffixchain.engine

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SpaceRuleTest {
    private fun facts(
        correctionOn: Boolean = true,
        stockCorrection: Boolean = false,
        composing: Boolean = true,
        reopened: Boolean = false,
        digits: Boolean = false,
        mostlyCapitals: Boolean = false,
        endsWithQuote: Boolean = false,
        pack: Boolean = false,
        other: Boolean = false,
    ) = SpaceFacts(correctionOn, stockCorrection, composing, reopened, digits, mostlyCapitals, endsWithQuote, pack, other)

    /** With these facts today's fix is written. */
    private val ok = facts()

    /** [this] with a suggestion that continues the typed letters in the pack's language, in another, or with a digit in the word. */
    private fun SpaceFacts.with(pack: Boolean = continuedInPackLanguage, other: Boolean = continuedInOtherLanguage, digits: Boolean = hasDigits) =
        SpaceFacts(correctionOn, stockCorrection, composing, reopened, digits, mostlyCapitals, endsWithQuote, pack, other)

    @Test
    fun writtenWhenNothingHoldsItBack() {
        for (fixFor in listOf(FixFor.UNKNOWN_LETTERS, FixFor.START_OF_A_WORD)) {
            for (packSentence in listOf(false, true)) assertTrue(SpaceRule.mayWrite(ok, fixFor, packSentence), "$fixFor")
        }
    }

    @Test
    fun eachOfHeliBoardsConditionsHoldsItBack() {
        val held = mapOf(
            "the correction is off" to facts(correctionOn = false),
            "HeliBoard has a correction of its own" to facts(stockCorrection = true),
            "no word is being typed" to facts(composing = false),
            "the word was reopened" to facts(reopened = true),
            "mostly capitals" to facts(mostlyCapitals = true),
            "a quote mark at the end" to facts(endsWithQuote = true),
        )
        for ((what, facts) in held) for (fixFor in FixFor.values()) for (packSentence in listOf(false, true)) {
            // A restore, a name and a twin are the fixes that HeliBoard's own correction does not hold back (below).
            if ((fixFor == FixFor.RESTORED || fixFor == FixFor.NAME || fixFor == FixFor.TWIN) && facts.stockCorrection) continue
            assertFalse(SpaceRule.mayWrite(facts, fixFor, packSentence, fixReplacesEveryDigit = true), "$what, $fixFor")
        }
    }

    /** Design 7.31: a twin is written as a restored word is, over the keyboard's own correction and over a continuation. */
    @Test
    fun aTwinIsHeldBackByNeitherACorrectionNorAContinuation() {
        assertTrue(SpaceRule.mayWrite(ok, FixFor.TWIN, false))
        assertTrue(SpaceRule.mayWrite(facts(stockCorrection = true), FixFor.TWIN, false))
        assertTrue(SpaceRule.mayWrite(ok.with(pack = true, other = true), FixFor.TWIN, false))
        assertFalse(SpaceRule.mayWrite(facts(digits = true), FixFor.TWIN, false))
    }

    @Test
    fun aContinuationHoldsBackAFixForUnknownLetters() {
        for (packSentence in listOf(false, true)) {
            assertFalse(SpaceRule.mayWrite(ok.with(pack = true), FixFor.UNKNOWN_LETTERS, packSentence))
            assertFalse(SpaceRule.mayWrite(ok.with(other = true), FixFor.UNKNOWN_LETTERS, packSentence))
        }
    }

    @Test
    fun aStartFixYieldsOnlyToAnotherLanguageOutsideAPackSentence() {
        assertTrue(SpaceRule.mayWrite(ok.with(pack = true), FixFor.START_OF_A_WORD, false))
        assertFalse(SpaceRule.mayWrite(ok.with(other = true), FixFor.START_OF_A_WORD, false))
        assertFalse(SpaceRule.mayWrite(ok.with(pack = true, other = true), FixFor.START_OF_A_WORD, false))
        assertTrue(SpaceRule.mayWrite(ok.with(other = true), FixFor.START_OF_A_WORD, true))
    }

    @Test
    fun aFixForAWordAsTypedIsNeverWritten() {
        // offered on the bar instead: the owner's decision of 2026-12-07
        assertTrue(SpaceRule.mayWrite(ok, FixFor.UNKNOWN_LETTERS, true))
        assertFalse(SpaceRule.mayWrite(ok, FixFor.A_WORD, true))
        assertFalse(SpaceRule.mayWrite(ok, FixFor.A_WORD, false))
        assertFalse(SpaceRule.mayWrite(ok.with(pack = true, other = true), FixFor.A_WORD, true))
    }

    @Test
    fun aDigitHoldsItBackUnlessTheFixReplacesEveryDigit() {
        assertFalse(SpaceRule.mayWrite(ok.with(digits = true), FixFor.UNKNOWN_LETTERS, false))
        assertTrue(SpaceRule.mayWrite(ok.with(digits = true), FixFor.UNKNOWN_LETTERS, false, fixReplacesEveryDigit = true))
        assertTrue(SpaceRule.mayWrite(ok, FixFor.UNKNOWN_LETTERS, false, fixReplacesEveryDigit = true))
    }

    // ---- a word with letters restored that the keyboard has no key for -------------------------

    @Test
    fun aRestoreIsWrittenAlthoughTheKeyboardHasACorrectionOrAContinuation() {
        val facts = facts(stockCorrection = true, pack = true, other = true)
        for (packSentence in listOf(false, true)) assertTrue(SpaceRule.mayWrite(facts, FixFor.RESTORED, packSentence))
        assertTrue(SpaceRule.mayWrite(ok, FixFor.RESTORED, false))
        // The other kinds are held back by the same facts, as before.
        for (fixFor in listOf(FixFor.UNKNOWN_LETTERS, FixFor.START_OF_A_WORD, FixFor.A_WORD)) assertFalse(SpaceRule.mayWrite(facts, fixFor, true), "$fixFor")
    }

    @Test
    fun aRestoreNeedsTheKeyboardsConditionsForACorrection() {
        val held = mapOf(
            "the correction is off" to facts(correctionOn = false),
            "no word is being typed" to facts(composing = false),
            "the word was reopened" to facts(reopened = true),
            "mostly capitals" to facts(mostlyCapitals = true),
            "a quote mark at the end" to facts(endsWithQuote = true),
            "a digit in the word" to facts(digits = true),
        )
        for ((why, facts) in held) assertFalse(SpaceRule.mayWrite(facts, FixFor.RESTORED, true), why)
    }

    // ---- a name of the pack as the typist wrote it ----------------------------------------------

    @Test
    fun aNameIsWrittenAlthoughTheKeyboardHasACorrectionOrAContinuation() {
        val facts = facts(stockCorrection = true, pack = true, other = true)
        for (packSentence in listOf(false, true)) assertTrue(SpaceRule.mayWrite(facts, FixFor.NAME, packSentence))
        assertTrue(SpaceRule.mayWrite(ok, FixFor.NAME, false))
    }

    @Test
    fun aNameNeedsTheKeyboardsConditionsForACorrection() {
        val held = mapOf(
            "the correction is off" to facts(correctionOn = false),
            "no word is being typed" to facts(composing = false),
            "the word was reopened" to facts(reopened = true),
            "mostly capitals" to facts(mostlyCapitals = true),
            "a quote mark at the end" to facts(endsWithQuote = true),
            "a digit in the word" to facts(digits = true),
        )
        for ((why, facts) in held) assertFalse(SpaceRule.mayWrite(facts, FixFor.NAME, true), why)
    }

    // design 7.26: the keyboard's own correction does not hold a fix back where the caller says it yields (it only respells the typed letters)
    @Test
    fun theKeyboardsOwnCorrectionYieldsToAFixForLettersThatAreNoWord() {
        val stock = facts(stockCorrection = true)
        for (fixFor in listOf(FixFor.UNKNOWN_LETTERS, FixFor.START_OF_A_WORD)) {
            assertFalse(SpaceRule.mayWrite(stock, fixFor, packSentence = true), "$fixFor")
            assertTrue(SpaceRule.mayWrite(stock, fixFor, packSentence = true, stockYields = true), "$fixFor")
        }
        // a fix for letters that are a word is never written, and the other conditions hold as before
        assertFalse(SpaceRule.mayWrite(stock, FixFor.A_WORD, packSentence = true, stockYields = true))
        assertFalse(SpaceRule.mayWrite(stock.with(pack = true), FixFor.UNKNOWN_LETTERS, packSentence = true, stockYields = true))
        assertFalse(SpaceRule.mayWrite(facts(stockCorrection = true, reopened = true), FixFor.UNKNOWN_LETTERS, packSentence = true, stockYields = true))
        assertFalse(SpaceRule.mayWrite(facts(stockCorrection = true, correctionOn = false), FixFor.UNKNOWN_LETTERS, packSentence = true, stockYields = true))
    }

    // design 7.27: every two letters begin some word, so a suggestion that continues them says nothing about a short word
    @Test
    fun aShortWordIsWrittenWhereASuggestionContinuesTheLetters() {
        assertTrue(SpaceRule.mayWrite(ok.with(pack = true, other = true), FixFor.SHORT_WORD, packSentence = false))
        assertFalse(SpaceRule.mayWrite(facts(stockCorrection = true), FixFor.SHORT_WORD, packSentence = false))
        assertTrue(SpaceRule.mayWrite(facts(stockCorrection = true), FixFor.SHORT_WORD, packSentence = false, stockYields = true))
        assertFalse(SpaceRule.mayWrite(facts(reopened = true), FixFor.SHORT_WORD, packSentence = false))
        assertFalse(SpaceRule.mayWrite(facts(correctionOn = false), FixFor.SHORT_WORD, packSentence = false))
    }
}
