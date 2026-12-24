package suffixchain.engine

/**
 * A word of two or three letters typed with one key beside the meant one (design 7.27): one
 * function for the keyboard and for a replay on the PC. Such letters are too short for the
 * engine's own search and for the rule of the first suggestion, and they are often a word of
 * another enabled language, so the keyboard's own corrector leaves them alone.
 *
 * The conditions of the space itself stay with [SpaceRule.mayWrite], asked for [FixFor.SHORT_WORD].
 */
object ShortWord {
    /** The fewest and the most typed letters the rule is asked for. */
    const val SHORTEST = 2
    const val LONGEST = 3

    /**
     * What the keyboard knows about the typed letters besides the lists.
     *
     * @param leftAlone the letters were taken back before
     * @param keptAsTyped the engine keeps them as typed: a word the owner has written before
     * @param engineDecides the engine has a fix of its own for them, written or held back, or reads
     *     them as two words without deciding between them (design 7.17)
     */
    class Facts(val leftAlone: Boolean = false, val keptAsTyped: Boolean = false, val engineDecides: Boolean = false)

    /**
     * The word the space may write for [typed], in small letters, or null.
     *
     * Asked for two or three letters with no capital behind the first, which are no word of the
     * sentence's language. A candidate is the typed letters with one letter replaced by a key
     * beside it, where the touch of that letter speaks for the other key with at least
     * [FixRule.shortWordSupport] and the word is counted [FixRule.shortWordCount] or more. Of
     * several the most common is written, of equally common ones the one the touch speaks for more.
     *
     * @param count how common a word, spelled as it is given, is in the lists of the language the
     *     sentence is read as, 0 to 255; below 0 if it is no word there. Asked for the typed
     *     letters in small letters, for the typed letters as they are where they begin with a
     *     capital, and for each candidate in small letters
     */
    fun fix(typed: String, meant: Meant, facts: Facts, count: (String) -> Int): String? {
        val rule = meant.rule
        if (!rule.shortWord || typed.length !in SHORTEST..LONGEST) return null
        if (!typed.all { it.isLetter() } || (1 until typed.length).any { typed[it].isUpperCase() }) return null
        if (facts.leftAlone || facts.keptAsTyped || facts.engineDecides) return null
        // Typed with its capital, an entry the list has with a capital is that entry: a name ("Jim" is not read as "Him").
        if (typed[0].isUpperCase() && count(typed) >= 0) return null
        // Letter by letter and by no language's rules; a capital "I" is also the capital of the key of "ı".
        val small = CharArray(typed.length) { typed[it].lowercaseChar() }
        val forms = if (typed[0] == 'I') listOf(String(small), "\u0131" + String(small, 1, small.size - 1)) else listOf(String(small))
        if (forms.any { count(it) >= 0 }) return null
        var best: String? = null
        var bestCount = -1
        var bestSupport = 0.0
        for (index in typed.indices) {
            if (index < meant.keptLetters || !meant.hasTouch(index)) continue
            for (guess in WordReadings.guessesAt(index, typed[index], small[index], meant)) {
                if (guess.change != Change.NEIGHBOUR || guess.support < rule.shortWordSupport) continue
                val letters = small.copyOf().also { it[index] = guess.letter }
                val word = String(letters)
                val counted = count(word)
                if (counted < rule.shortWordCount) continue
                if (counted > bestCount || (counted == bestCount && guess.support > bestSupport)) {
                    best = word; bestCount = counted; bestSupport = guess.support
                }
            }
        }
        return best
    }
}
