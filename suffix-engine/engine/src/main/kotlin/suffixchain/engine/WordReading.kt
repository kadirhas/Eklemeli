package suffixchain.engine

import kotlin.math.abs

/**
 * Typed letters read as one given word (design 7.20).
 *
 * @param support how strongly the touches speak for this reading against the letters as typed:
 *     1 where nothing had to be changed, never above 1
 * @param wrong how many letters were changed, dropped or added
 * @param changes the kinds of those changes
 */
class WordReading(val support: Double, val wrong: Int, val changes: Set<Change>)

/**
 * Says how strongly the touches speak for reading typed letters as a word someone else names.
 * It holds no word data and no state: the word comes from the keyboard's own list of suggestions,
 * the evidence from [Meant], the numbers from its [FixRule].
 */
object WordReadings {
    /** Up to this many typed characters [FixRule.suggestionWrongShort] letters may be wrong, above it [FixRule.suggestionWrongLong]. */
    private const val SHORT = 3

    /**
     * [typed] read as [word], or null if it cannot be read so.
     *
     * Capitals do not count, and an apostrophe of [word] costs nothing. A typed letter that
     * differs counts with what its touch says for the word's letter: a key beside it (only for a
     * letter that has a touch point: [Meant.hasTouch]), the letter
     * it is mixed up with, or for a digit a letter under it, and a digit only when its touch speaks
     * for the letter with [FixRule.otherLanguageSupport] and lies [FixRule.otherLanguageDepth]
     * below its own key. At most one typed letter is dropped or one letter added. A digit is
     * always read as a letter, and the letters of a tapped form ([Meant.keptLetters]) are never
     * read as anything else. Of all ways to read, the best supported is returned.
     */
    fun of(typed: String, word: String, meant: Meant): WordReading? {
        val rule = meant.rule
        val letters = StringBuilder(word.length)
        for (letter in word) {
            if (isApostrophe(letter)) continue
            if (!letter.isLetter()) return null
            letters.append(letter.lowercaseChar())
        }
        val length = typed.length
        if (length == 0 || letters.isEmpty() || abs(length - letters.length) > 1) return null
        // Letter by letter and by no language's rules: the small letter of "I" is "i" here.
        val small = CharArray(length) { typed[it].lowercaseChar() }
        val mostWrong = if (length <= SHORT) rule.suggestionWrongShort else rule.suggestionWrongLong
        val kept = meant.keptLetters.coerceIn(0, length)

        val asked = arrayOfNulls<List<LetterGuess>>(length)
        fun guesses(index: Int): List<LetterGuess> = asked[index] ?: guessesAt(index, typed[index], small[index], meant).also { asked[index] = it }

        /** What the touch of the letter at [index] says for [wanted]; null if nothing that counts. */
        fun guessFor(index: Int, wanted: Char): LetterGuess? {
            val guess = guesses(index).firstOrNull { it.letter == wanted } ?: return null
            return when (guess.change) {
                // Without a touch point nothing speaks for the key beside: every key around counts the same there.
                Change.NEIGHBOUR -> guess.takeIf { meant.hasTouch(index) }
                Change.MIX_UP -> guess
                Change.DIGIT -> {
                    val depth = meant.digitDepth(index, typed[index]) ?: return null
                    if (guess.support >= rule.otherLanguageSupport && depth >= rule.otherLanguageDepth) guess else null
                }
                else -> null
            }
        }

        fun isBesideItsLike(at: Int): Boolean {
            val letter = small[at]
            for (beside in intArrayOf(at - 1, at + 1)) {
                if (beside !in 0 until length) continue
                if (small[beside] == letter) return true
                if (guesses(beside).any { it.letter == letter && it.change == Change.NEIGHBOUR }) return true
            }
            return false
        }

        var best: WordReading? = null

        /**
         * One way to read: the typed letter at [dropped] is left out, or the word's letter at
         * [added] has no typed letter (-1: neither); every other letter stands for the word's
         * letter at its place.
         */
        fun tryReading(dropped: Int, added: Int, lengthSupport: Double, lengthChange: Change?) {
            var support = lengthSupport
            var wrong = if (lengthChange == null) 0 else 1
            var kinds = if (lengthChange == null) 0 else 1 shl lengthChange.ordinal
            if (support <= 0.0 || wrong > mostWrong) return
            for (index in 0 until length) {
                if (index == dropped) continue
                val place = when {
                    dropped in 0 until index -> index - 1
                    added in 0..index -> index + 1
                    else -> index
                }
                val wanted = letters[place]
                if (small[index] == wanted) continue
                if (index < kept) return
                val guess = guessFor(index, wanted) ?: return
                support *= guess.support
                wrong++
                kinds = kinds or (1 shl guess.change.ordinal)
                if (support <= 0.0 || wrong > mostWrong) return
            }
            val current = best
            if (current == null || support > current.support || (support == current.support && wrong < current.wrong)) {
                best = WordReading(support, wrong, Change.entries.filterTo(LinkedHashSet()) { kinds and (1 shl it.ordinal) != 0 })
            }
        }

        when (length - letters.length) {
            0 -> tryReading(-1, -1, 1.0, null)
            1 -> for (dropped in kept until length) {
                // A digit is read as a letter, never as one key too many.
                if (small[dropped].isDigit()) continue
                tryReading(dropped, -1, if (isBesideItsLike(dropped)) rule.suggestionExtraNear else rule.suggestionExtra, Change.DROPPED)
            }
            else -> for (added in kept..length) tryReading(-1, added, rule.suggestionMissing, Change.ADDED)
        }
        return best
    }

    /** True for the marks a word list writes an apostrophe with. */
    fun isApostrophe(letter: Char): Boolean = letter == '\'' || letter == '\u2019'

    /**
     * What the touch says for the keys around the typed letter. A capital "I" comes from the key
     * of "ı" on a keyboard that has one, and from the key of "i" elsewhere: the first of the two
     * that answers is the key that was touched.
     */
    internal fun guessesAt(index: Int, typed: Char, small: Char, meant: Meant): List<LetterGuess> =
        if (typed == 'I') meant.at(index, '\u0131').ifEmpty { meant.at(index, small) } else meant.at(index, small)
}
