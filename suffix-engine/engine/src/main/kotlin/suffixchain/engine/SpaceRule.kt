package suffixchain.engine

/**
 * What the keyboard knows when it decides whether the space may write the engine's fix.
 *
 * @param correctionOn the setting and the field allow a correction
 * @param stockCorrection the keyboard's own corrector has a correction that it will write
 * @param composing a word is being typed
 * @param reopened the word was reopened by the cursor, and not kept open by a tapped form
 * @param hasDigits the typed word has a digit
 * @param mostlyCapitals mostly capitals and not all capitals
 * @param endsWithQuote the typed word ends with a quote mark
 * @param continuedInPackLanguage a suggestion from a dictionary of the pack's language continues the typed letters
 * @param continuedInOtherLanguage a suggestion from another dictionary continues them
 */
class SpaceFacts(
    val correctionOn: Boolean,
    val stockCorrection: Boolean,
    val composing: Boolean,
    val reopened: Boolean,
    val hasDigits: Boolean,
    val mostlyCapitals: Boolean,
    val endsWithQuote: Boolean,
    val continuedInPackLanguage: Boolean,
    val continuedInOtherLanguage: Boolean,
)

/** What the typed letters were when the engine found its fix. */
enum class FixFor {
    /** They begin nothing known. */
    UNKNOWN_LETTERS,

    /** They begin a known word but are not one. */
    START_OF_A_WORD,

    /** They are a word. */
    A_WORD,

    /** They are the plain letters of a word: only letters the keyboard has no key for were restored. */
    RESTORED,

    /** They are a name of the pack as the typist wrote it: the capital and the mark are added, no letter is taken for a mistake. */
    NAME,

    /** They are two or three letters and no word of the sentence's language (design 7.27, [ShortWord]). */
    SHORT_WORD,

    /** They are a word with a plain `a` where the word before speaks for a Swedish `å` or `ä` (design 7.31, [MarkedTwins]). */
    TWIN,
}

/** Whether the space writes the engine's fix: one function for the keyboard and for a replay on the PC. */
object SpaceRule {
    /**
     * True if the space may write the engine's fix for the typed letters.
     *
     * A suggestion that continues the typed letters says the word may be unfinished ("grea" for
     * "great") and holds a fix for unknown letters back. Letters that begin a word of the pack's
     * language are continued by that language's dictionaries as a matter of course: there only
     * a continuation in another language holds the fix back, and not even that once the words
     * before show the sentence to be in the pack's language. A fix for typed letters that are
     * a word is never written: it is offered on the bar, and the space leaves the word (the
     * owner's decision of 2026-12-07).
     *
     * A word with letters restored that the keyboard has no key for is no guess about a
     * mistake: the typist had no other key, ended the word, and the engine knows a word for
     * these letters. Neither the keyboard's own correction nor a continuation holds it back,
     * only the keyboard's conditions for any correction (design 7.14). A name of the pack read
     * from the letters as they were typed is written under the same conditions (design 7.16).
     *
     * The keyboard's own correction holds every other fix back. Since 0.20.0 one that only
     * respells the typed letters ([StockRule.respelling]) yields (design 7.26): the engine read
     * where the keys were touched, the keyboard's corrector only found the same letters in a word list.
     *
     * @param packSentence the words before show a sentence of the pack's language
     * @param fixReplacesEveryDigit the fix has no digit left; without it a word with a digit is never changed
     * @param stockYields the keyboard's own correction does not hold the fix back: it only respells the typed letters
     */
    fun mayWrite(
        facts: SpaceFacts, fixFor: FixFor, packSentence: Boolean, fixReplacesEveryDigit: Boolean = false, stockYields: Boolean = false,
    ): Boolean {
        if (!facts.correctionOn || !facts.composing || facts.reopened) return false
        if (facts.mostlyCapitals || facts.endsWithQuote) return false
        if (facts.hasDigits && !fixReplacesEveryDigit) return false
        // A twin is written as a restored word is: the typist had no other key (design 7.31).
        if (fixFor == FixFor.RESTORED || fixFor == FixFor.NAME || fixFor == FixFor.TWIN) return true
        if (facts.stockCorrection && !stockYields) return false
        return when (fixFor) {
            // Every two letters begin some word: a suggestion that continues them says nothing here.
            FixFor.SHORT_WORD -> true
            FixFor.UNKNOWN_LETTERS -> !facts.continuedInPackLanguage && !facts.continuedInOtherLanguage
            FixFor.START_OF_A_WORD -> packSentence || !facts.continuedInOtherLanguage
            FixFor.A_WORD, FixFor.RESTORED, FixFor.NAME, FixFor.TWIN -> false
        }
    }
}
