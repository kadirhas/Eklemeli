package suffixchain.engine

/**
 * Two neighbouring letters typed in the wrong order (design 7.29): one function for the keyboard
 * and for a replay on the PC. The engine's own search reads a wrong key, never the order of the
 * keys, and the keyboard's corrector rarely writes such a word while several languages are on.
 *
 * The conditions of the space itself stay with [SpaceRule.mayWrite], asked for [FixFor.UNKNOWN_LETTERS].
 */
object SwappedLetters {
    /** The fewest typed letters the rule is asked for. */
    const val SHORTEST = 4

    /**
     * The Turkish question word in its four forms. Written without its space it is one turned pair
     * from the ending "my" (`canmı`, `canım`), for every noun that ends in a consonant.
     */
    val QUESTION_WORDS = setOf("m\u0131", "mi", "mu", "m\u00fc")

    /**
     * What the keyboard knows about the typed letters and the sentence.
     *
     * @param leftAlone the letters were taken back before
     * @param engineKnows the engine knows something for them, as [FirstSuggestion.engineKnows] says,
     *     or has a fix of its own, written or held back
     * @param wordOfAList they are a word of a list of an enabled language, as typed or with a capital
     * @param sentenceInPackLanguage the language the bar goes by is the pack's
     * @param bySpellingAlone the engine keeps them as typed only as a word of another language's list
     *     with a chain behind it; [engineKnows] is then asked without that reading
     */
    class Facts(
        val leftAlone: Boolean = false, val engineKnows: Boolean = false, val wordOfAList: Boolean = false,
        val sentenceInPackLanguage: Boolean = true, val bySpellingAlone: Boolean = false,
    )

    /**
     * The word the space may write for [typed], in small letters, or null.
     *
     * Asked for four letters or more with no capital behind the first. A candidate is the typed
     * letters with two neighbouring, different letters in the other order, where the pack has that
     * word [FixRule.swappedCount] times or more. Letters one swap away from two such words stay.
     * Where the pack has the typed letters themselves, the word must be there
     * [FixRule.swappedTimes] times as often: a pack is counted on text that has slips in it, and a
     * rare word of its own is still a word. Letters that end in the question word ([QUESTION_WORDS])
     * behind a word of the pack stay: the space was left out, no pair was turned.
     * Where the letters read as a word of another language with a chain ([Facts.bySpellingAlone]),
     * the one word that is found must be there [FixRule.swappedSpellingCount] times as well.
     *
     * @param count how often the pack has exactly this word, given in small letters; 0 if it has it not
     */
    fun fix(typed: String, rule: FixRule, facts: Facts, count: (String) -> Long): String? {
        if (!rule.swappedLetters || typed.length < SHORTEST) return null
        if (!typed.all { it.isLetter() } || (1 until typed.length).any { typed[it].isUpperCase() }) return null
        if (facts.leftAlone || facts.engineKnows || facts.wordOfAList || !facts.sentenceInPackLanguage) return null
        // Letter by letter and by no language's rules; a capital "I" is also the capital of the key of "ı".
        val small = CharArray(typed.length) { typed[it].lowercaseChar() }
        val starts = if (typed[0] == 'I') charArrayOf('\u0131', 'i') else charArrayOf(small[0])
        var found: String? = null
        for (start in starts) {
            val asTyped = String(small.copyOf().also { it[0] = start })
            // "can mı" written without its space is not "canım" with a pair turned.
            if (asTyped.takeLast(2) in QUESTION_WORDS && count(asTyped.dropLast(2)) > 0) return null
            // Where the pack has the letters themselves, the turned word must be far more common.
            val needed = maxOf(rule.swappedCount, count(asTyped) * rule.swappedTimes)
            for (index in 0 until small.size - 1) {
                val letters = asTyped.toCharArray()
                if (letters[index] == letters[index + 1]) continue
                letters[index] = letters[index + 1].also { letters[index + 1] = letters[index] }
                val word = String(letters)
                if (count(word) < needed) continue
                if (found != null && found != word) return null
                found = word
            }
        }
        // Against a reading by spelling the one word must be one of the very common ones. Two words stay two
        // words: which letters stay is decided as everywhere else, so the keyboard's first question holds here too.
        if (found != null && facts.bySpellingAlone && count(found) < rule.swappedSpellingCount) return null
        return found
    }

    /**
     * True if the engine reads the typed letters it answered [answer] for as they are: as
     * [FirstSuggestion.engineKnows] says it, but for a name. There any name among the fixes
     * counts; here only a name the letters are with no letter changed. Letters typed with a
     * capital are also searched among the names a key away, and a guess the engine itself is not
     * sure enough to write must not hold back a rule that needs no changed letter at all.
     *
     * With [bySpellingAlone] the letters are kept as typed only as a word of another language's
     * list with a chain behind it (`PersonalEngine.keepsBySpellingAlone`), and that reading does
     * not count: the first letters of a Turkish word with a slip in it are often a word of English
     * or Swedish. Everything else the engine says holds as before.
     */
    fun engineKnows(answer: PersonalEngine.Answer, keepsAsTyped: Boolean, bySpellingAlone: Boolean = false): Boolean =
        (keepsAsTyped && !bySpellingAlone) || reads(answer.source, bySpellingAlone) ||
            answer.typedIsWord || answer.restored || answer.startIsKnown || answer.fixes.any { it.isNameReading }

    private fun reads(source: PersonalEngine.Source, bySpellingAlone: Boolean): Boolean = when (source) {
        PersonalEngine.Source.NONE, PersonalEngine.Source.CORRECTED -> false
        PersonalEngine.Source.GUESSED_PART -> !bySpellingAlone
        else -> true
    }
}
