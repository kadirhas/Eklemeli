package suffixchain.engine

import java.util.Locale

/**
 * The tables of word pairs of every language that has one, and the rule for which of them
 * answers (design 7.21): the table of the sentence's language where it has the word before,
 * else that of another enabled language that has it. The word before says more about the next
 * word than the count of the sentence so far. A language without a table of its own gets no
 * answer at all.
 */
class NextWordGuesses(tables: List<NextWords>) {
    private val byLanguage: Map<String, NextWords> = tables.associateBy { it.language }

    /** The languages that have a table. */
    val languages: Set<String> get() = byLanguage.keys

    /** The table of [language], null where it has none. For the reports on the PC. */
    fun table(language: String): NextWords? = byLanguage[language]

    /** True if the table of [language] has words that follow [word]. */
    fun has(language: String, word: String): Boolean = byLanguage[language]?.has(word) == true

    /** The weight of the pair [before] and [next] in the table of [language] ([NextWords.weight]); 0 for a language without a table. */
    fun weight(language: String, before: String, next: String): Int = byLanguage[language]?.weight(before, next) ?: 0

    /**
     * [words]: the guesses, best first, as the table of [language] spells them. Never empty.
     * [fromTwo]: how many of them, at the front, come from the two words before (design 7.33).
     * [share]: of the times the two words before stood in a row, the share in which `words[0]`
     * followed, 0 to [NextWords.SHARE_FULL], where it is one of those; else 0.
     */
    class Answer(val language: String, val words: List<String>, val fromTwo: Int = 0, val share: Int = 0)

    /**
     * The words that may follow [before], best first, at most [limit].
     *
     * @param language the language the sentence is taken to be in
     * @param others the other enabled languages, in the keyboard's order
     * @param before the word before, as [Sentences.wordBefore] gives it; null where none can be told
     * @param letters the letters typed so far: a guess starts with them and is longer
     * @param otherTables false: only the table of [language] is asked
     * @param heldBack true where "Block offensive words" is off: the words the tables mark as
     *     held back are guesses too
     * @param twoBack the word before [before] in the same sentence, as [Sentences.before] gives
     *     it ([Sentences.START] where [before] is the sentence's first word); null where it cannot
     *     be told. The table is chosen by [before] alone; in it the words that follow the two
     *     words come first and the words that follow [before] fill up behind them.
     * @param known whether the keyboard has a word in the language of the table that names it,
     *     and does not hold it back; a word it denies is no guess
     * @return null if [language] has no table, no table has [before] or nothing is left of its
     *     words. The start of a sentence is answered by the sentence's own table only.
     */
    fun after(
        language: String, others: List<String>, before: String?, letters: String = "", limit: Int = 3, otherTables: Boolean = true,
        heldBack: Boolean = false, twoBack: String? = null, known: (word: String, language: String) -> Boolean,
    ): Answer? {
        if (before == null) return null
        // A sentence in a language without a table gets no guess: the words of another language do not belong in it.
        val own = byLanguage[language] ?: return null
        val table = own.takeIf { it.has(before) }
            ?: (if (otherTables && before != Sentences.START) others.firstNotNullOfOrNull { other -> byLanguage[other]?.takeIf { it.has(before) } } else null)
            ?: return null
        val locale = Locale.forLanguageTag(table.language)
        val small = before.lowercase(locale)
        val two = if (twoBack != null && before != Sentences.START) table.afterTwo(twoBack, before, ASKED, letters, heldBack) else emptyList()
        val words = ArrayList<String>(minOf(limit, ASKED).coerceAtLeast(0))
        val taken = HashSet<String>()
        var fromTwo = 0
        for (list in listOf(two, table.after(before, ASKED, letters, heldBack))) {
            for (word in list) {
                if (words.size >= limit) break
                val lowered = word.lowercase(locale)
                if (lowered == small || lowered in taken || !known(word, table.language)) continue
                taken.add(lowered)
                words.add(word)
                if (list === two) fromTwo++
            }
        }
        if (words.isEmpty()) return null
        return Answer(table.language, words, fromTwo, if (fromTwo > 0) table.share(twoBack!!, before, words[0]) else 0)
    }

    companion object {
        /** How many of a table's words are looked at for the few that are shown. */
        const val ASKED = 12
    }
}
