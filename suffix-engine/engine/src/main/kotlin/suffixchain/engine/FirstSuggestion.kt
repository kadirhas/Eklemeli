package suffixchain.engine

import kotlin.math.ln

/**
 * Whether the space may write the first suggestion of the keyboard's own list for typed letters
 * that are no word (design 7.20): one function for the keyboard and for a replay on the PC, as
 * [SpaceRule] is for the engine's fixes. It decides on the letters, the touches and the word's
 * count; the conditions of the space itself (correction on, no continuing suggestion) stay with
 * [SpaceRule.mayWrite], asked for [FixFor.UNKNOWN_LETTERS].
 */
object FirstSuggestion {
    /**
     * What the keyboard knows about the typed letters and the sentence.
     *
     * @param typedIsWordOfAList the letters are a word of a list of an enabled language, as typed or with a capital
     * @param engineKnowsTyped the engine knows something for them: a word of the pack or of the
     *     user's, a form of a learned stem, a name, a reading it keeps or a fix of its own
     * @param leftAlone the letters were taken back before
     * @param packSentence the words before show a sentence of the pack's language
     * @param barInPackLanguage the language the bar goes by is the pack's
     * @param typedCount the count of the typed letters in the lists of the other languages; 0 if they are no word there
     * @param behindRespelling the keyboard's own correction respells the typed letters, and the candidate is the
     *     suggestion behind it (design 7.26): the score must reach [FixRule.respellingFloor]
     */
    class Facts(
        val typedIsWordOfAList: Boolean,
        val engineKnowsTyped: Boolean,
        val leftAlone: Boolean,
        val packSentence: Boolean,
        val barInPackLanguage: Boolean,
        val typedCount: Int = 0,
        val behindRespelling: Boolean = false,
    )

    /**
     * The count of a word, lowered by what the touches leave open: each factor of
     * [FixRule.suggestionPoint] that the support lies below 1 takes one point off. A common word
     * needs less from the touches than a rare one.
     */
    fun score(reading: WordReading, count: Int, rule: FixRule): Double = count + ln(reading.support) / ln(rule.suggestionPoint)

    /**
     * True if the engine knows something for the typed letters it answered [answer] for: a word of
     * the pack or of the user's, a form of a learned stem, a word of another language with a
     * suffix chain, a name, a reading with letters restored, letters that begin a known word, or
     * letters it keeps as typed ([keepsAsTyped], `PersonalEngine.keepsAsTyped`). A search for a
     * wrong key that found nothing knows nothing.
     */
    fun engineKnows(answer: PersonalEngine.Answer, keepsAsTyped: Boolean): Boolean =
        keepsAsTyped || (answer.source != PersonalEngine.Source.NONE && answer.source != PersonalEngine.Source.CORRECTED) ||
            answer.typedIsWord || answer.restored || answer.startIsKnown || answer.fixes.any { it.isName }

    /**
     * True if the rule may be asked about [typed] at all: everything [writes] looks at before it
     * looks at a suggestion. Where this holds and nobody can name the suggestion, a replay cannot
     * say what the space would have written.
     */
    fun asks(typed: String, rule: FixRule, facts: Facts): Boolean {
        if (!rule.firstSuggestion || typed.length < rule.suggestionShortest) return false
        if (!typed.all { it.isLetterOrDigit() } || typed.none { it.isLetter() }) return false
        if (facts.engineKnowsTyped || facts.leftAlone) return false
        if (!rule.suggestionAnySentence) {
            if (facts.packSentence) return false
            if (facts.barInPackLanguage && !rule.suggestionBarSentence) return false
        }
        return !facts.typedIsWordOfAList || rule.suggestionOverWords
    }

    /**
     * The reading of [typed] as [candidate] if the space may write [candidate], else null.
     *
     * @param candidate the first suggestion of the keyboard's own list that is not the typed
     *     word, or the one behind a respelling ([Facts.behindRespelling]); the caller has made sure it is a word of a list of a language other than the pack's
     * @param count how common [candidate] is in those lists, 0 to 255; 0: no word there
     * @param second the suggestion behind it with its count, looked at only under a rule with [FixRule.suggestionAhead]
     */
    fun writes(typed: String, candidate: String, count: Int, meant: Meant, facts: Facts, second: Pair<String, Int>? = null): WordReading? {
        val rule = meant.rule
        if (count <= 0 || !asks(typed, rule, facts)) return null
        if (facts.typedIsWordOfAList && count - facts.typedCount < rule.otherLanguageAhead) return null
        val reading = WordReadings.of(typed, candidate, meant) ?: return null
        // The same letters, capitals aside, are no fix; an apostrophe the typist left out is one.
        if (reading.wrong < 1 && candidate.none(WordReadings::isApostrophe)) return null
        val score = score(reading, count, rule)
        if (score < (if (facts.behindRespelling) maxOf(rule.suggestionFloor, rule.respellingFloor) else rule.suggestionFloor)) return null
        if (rule.suggestionAhead > 0.0 && second != null) {
            val other = WordReadings.of(typed, second.first, meant)
            if (other != null && score < score(other, second.second, rule) + rule.suggestionAhead) return null
        }
        return reading
    }
}
