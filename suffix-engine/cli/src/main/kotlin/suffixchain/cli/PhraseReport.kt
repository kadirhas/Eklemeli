package suffixchain.cli

import suffixchain.engine.Capitals
import suffixchain.engine.NextWordBar
import suffixchain.engine.NextWordGuesses
import suffixchain.engine.NextWords
import suffixchain.engine.Sentences

/**
 * The report of design 7.33 on a list of common phrases: for each phrase, what the tables put on
 * the bar behind the words before its last word, with no guess of HeliBoard's on it. The phrases
 * are made up and kept in the repository, so the report may print them.
 */
object PhraseReport {
    /** The line of design 7.33: the last word is the first entry for at least this many of the 70 phrases. */
    const val AT_LEAST = 48

    /**
     * @param bar the table's three words with no guess of HeliBoard's
     * @param first the phrase's last word is `bar[0]`
     * @param strong it would also stand first before two other guesses: it comes from the two words before, with the share
     * @param pairsFirst it is first with the pairs alone
     */
    class Line(val phrase: String, val bar: List<String>, val first: Boolean, val strong: Boolean, val pairsFirst: Boolean)

    /**
     * A phrase's last word is the word to guess; the word before it is the word before, and the
     * one before that the second word back, the sentence's start for a phrase of two words.
     * Every phrase gets a line, also one no table can answer.
     *
     * @param language the language of [phrases], [others] the other languages of the keyboard
     * @param strongShare the share from which a guess from two words before takes the first place
     * @param known whether the keyboard has a word in a language, and does not hold it back
     */
    fun lines(
        language: String, others: List<String>, phrases: List<String>, guesses: NextWordGuesses, strongShare: Int, known: (String, String) -> Boolean,
    ): List<Line> = phrases.map { phrase ->
        val words = Sentences.of(phrase).flatten()
        val last = words.lastOrNull()
        val before = if (words.size >= 2) words[words.size - 2] else Sentences.START
        val twoBack = when {
            words.size >= 3 -> words[words.size - 3]
            words.size == 2 -> Sentences.START
            else -> null
        }
        val answer = guesses.after(language, others, before, limit = NextWordBar.SLOTS, twoBack = twoBack, known = known)
        val pairs = guesses.after(language, others, before, limit = NextWordBar.SLOTS, known = known)
        fun isLast(word: String?) = word != null && last != null && Capitals.same(word, last)
        val first = isLast(answer?.words?.firstOrNull())
        Line(
            phrase, answer?.words ?: emptyList(), first,
            first && answer != null && NextWordBar.strong(answer.fromTwo, answer.share, strongShare), isLast(pairs?.words?.firstOrNull()),
        )
    }

    /** True if at least [atLeast] phrases have their last word first, and each language more than with the pairs alone. */
    fun met(byLanguage: Map<String, List<Line>>, atLeast: Int = AT_LEAST): Boolean =
        byLanguage.values.sumOf { lines -> lines.count { it.first } } >= atLeast &&
            byLanguage.values.all { lines -> lines.count { it.first } > lines.count { it.pairsFirst } }

    /** The report: a line per phrase, the counts per language and in all, and the line of design 7.33. */
    fun text(byLanguage: Map<String, List<Line>>, strongShare: Int, atLeast: Int = AT_LEAST): String {
        val out = StringBuilder()
        out.appendLine(
            "common phrases behind the words before their last word (design 7.33): the bar with no guess of HeliBoard's; " +
                "strong: a share of at least ${strongShare * 100 / NextWords.SHARE_FULL}%, the word stands first also before other guesses",
        )
        fun counts(name: String, lines: List<Line>) =
            "$name: phrases ${lines.size} | first ${lines.count { it.first }} | first with the pairs alone ${lines.count { it.pairsFirst }} | strong ${lines.count { it.strong }}"
        for ((language, lines) in byLanguage) {
            out.appendLine()
            for (line in lines) {
                out.appendLine(
                    "  ${line.phrase}: ${if (line.bar.isEmpty()) "-" else line.bar.joinToString(" · ")} | ${if (line.first) "first" else "not first"}" +
                        (if (line.strong) " | strong" else "") + (if (line.pairsFirst) " | first with the pairs alone" else ""),
                )
            }
            out.appendLine(counts(language, lines))
        }
        val all = byLanguage.values.flatten()
        out.appendLine()
        out.appendLine(counts("all", all))
        out.appendLine("at least $atLeast of ${all.size} first, and in each language more than with the pairs alone: ${if (met(byLanguage, atLeast)) "met" else "NOT met"}")
        return out.toString()
    }
}
