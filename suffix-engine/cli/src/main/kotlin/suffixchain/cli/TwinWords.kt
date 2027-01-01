package suffixchain.cli

import suffixchain.engine.MarkedTwins
import suffixchain.engine.TwinOrder

internal const val TWIN_WORDS_USAGE = "twin-words --dict <main_sv.dict> --out <tsv>"

/**
 * The words the rule for marked twins can ask the Swedish table about (design 7.34): the words of
 * the Swedish list, in small letters and counted above 0, that share their plain spelling with
 * another such word. Those are the marked spellings (`här`, `hår`; `åter`, `äter`) and the plain
 * spelling where it is a list word itself (`har`). A word whose plain spelling has no second
 * reading (`hjälpa`) is none of them. The builder tool keeps the table's cut-away pairs for these
 * words and counts how often each stands in the text (`cli twin-words`, `build-next-words.sh`).
 */
object TwinWords {
    /** @param plain [word] with an `a` for every `å` and `ä`; @param count the list's count of [word], 1 to 255 */
    class Word(val plain: String, val word: String, val count: Int)

    /**
     * @param swedish the Swedish main list, every word as it is spelled there with its count
     * @return the words by their plain spelling and then by their own; only words the rule is asked
     *     about: letters alone, two or more, with at most [MarkedTwins.MOST_PLAIN] places for a mark
     */
    fun of(swedish: Map<String, Int>): List<Word> {
        val small = HashMap<String, Int>()
        for ((word, count) in swedish) if (count > 0) small.merge(word.lowercase(TwinBench.SWEDISH), count, ::maxOf)
        return small.entries
            .filter { (word, _) -> word.length >= MarkedTwins.SHORTEST && word.all { it.isLetter() } }
            .groupBy { TwinOrder.plainOf(it.key) }
            .filter { (plain, words) -> words.size >= 2 && plain.count { it == MarkedTwins.PLAIN } <= MarkedTwins.MOST_PLAIN }
            .flatMap { (plain, words) -> words.map { Word(plain, it.key, it.value) } }
            .sortedWith(compareBy<Word> { it.plain }.thenBy { it.word })
    }

    /** One line per word: the plain spelling, the word, its count, with tabs between them. */
    fun lines(words: List<Word>): List<String> = words.map { "${it.plain}\t${it.word}\t${it.count}" }

    fun read(lines: Sequence<String>): List<Word> = lines.filter { it.isNotEmpty() }.map { line ->
        val fields = line.split('\t')
        require(fields.size == 3 && fields[2].toIntOrNull() != null) { "not a line of twin words: $line" }
        Word(fields[0], fields[1], fields[2].toInt())
    }.toList()
}
