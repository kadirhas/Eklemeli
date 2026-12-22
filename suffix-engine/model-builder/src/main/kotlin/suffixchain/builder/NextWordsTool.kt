package suffixchain.builder

import suffixchain.engine.NextWordsWriter
import suffixchain.engine.Sentences
import java.io.File
import java.util.Locale
import java.util.zip.GZIPInputStream
import kotlin.system.exitProcess

/**
 * Counts the word pairs of a text, one sentence or several a line, and writes them as the table
 * the keyboard guesses the next word from (design 7.21). Two steps, so that a table with other
 * limits is made without reading the text again: `next-count` reads the text and writes every
 * pair seen often enough, with the words it takes for names; `next-pack` writes a table from them.
 */
object NextWordsTool {
    /**
     * @param pairs a word in small letters, a word that followed it, and how often; the start of
     *     a sentence is [Sentences.START]
     * @param names the words that are written with a capital inside a sentence more often than not
     * @param words how many words were read
     */
    class Counted(val pairs: List<Triple<String, String, Long>>, val names: Set<String>, val words: Long)

    /** Per language, the words that are written with a capital wherever they stand: small letters to their spelling. They are no names. */
    val SHOWN: Map<String, Map<String, String>> = mapOf(
        "en" to mapOf("i" to "I", "i'm" to "I'm", "i'll" to "I'll", "i've" to "I've", "i'd" to "I'd"),
    )

    private const val START_SIGN = "<s>"
    private const val RARE = -1

    /**
     * Reads the text twice: the words first, then the pairs among the words seen at least
     * [minCount] times. Each reading stops after the line with which [maxWords] words are read.
     * Words are lowered by the rules of [language]. Every pair seen at least [minCount] times is
     * returned.
     */
    fun count(lines: () -> Sequence<String>, language: String, maxWords: Long, minCount: Int): Counted {
        val locale = Locale.forLanguageTag(language)
        // per word: how often, how often not first in its sentence, and how often with a capital there
        val seen = HashMap<String, IntArray>()
        var words = 0L
        var sentences = 0L
        for (line in lines()) {
            for (sentence in Sentences.of(line)) {
                sentences++
                sentence.forEachIndexed { index, word ->
                    val counts = seen.getOrPut(word.lowercase(locale)) { IntArray(3) }
                    counts[0]++
                    if (index > 0) {
                        counts[1]++
                        if (word[0].isUpperCase()) counts[2]++
                    }
                }
                words += sentence.size
            }
            if (words >= maxWords) break
        }
        val shown = SHOWN[language] ?: emptyMap()
        val names = HashSet<String>()
        val ids = HashMap<String, Int>()
        val spelled = ArrayList<String>()
        spelled.add(Sentences.START) // number 0 is the start of a sentence
        for ((word, counts) in seen) {
            if (counts[0] < minCount) continue
            ids[word] = spelled.size
            spelled.add(word)
            if (counts[2] * 2 > counts[1] && word !in shown) names.add(word)
        }
        seen.clear()

        // the text again, as numbers: 0 starts a sentence, RARE is a word seen too rarely
        val stream = IntArray(Math.toIntExact(words + sentences))
        var at = 0
        var read = 0L
        for (line in lines()) {
            for (sentence in Sentences.of(line)) {
                stream[at++] = 0
                for (word in sentence) stream[at++] = ids[word.lowercase(locale)] ?: RARE
                read += sentence.size
            }
            if (read >= maxWords) break
        }
        check(at == stream.size) { "the text changed between the two readings" }

        // the next words of every word, side by side: counted per word before, then filled in
        val starts = IntArray(spelled.size + 1)
        for (i in 1 until stream.size) if (stream[i] > 0 && stream[i - 1] >= 0) starts[stream[i - 1] + 1]++
        for (i in 1 until starts.size) starts[i] += starts[i - 1]
        val next = IntArray(starts[spelled.size])
        val filled = starts.copyOf()
        for (i in 1 until stream.size) if (stream[i] > 0 && stream[i - 1] >= 0) next[filled[stream[i - 1]]++] = stream[i]

        val pairs = ArrayList<Triple<String, String, Long>>()
        for (before in spelled.indices) {
            val from = starts[before]
            val to = starts[before + 1]
            if (to - from < minCount) continue
            next.sort(from, to)
            var run = from
            for (i in from + 1..to) {
                if (i < to && next[i] == next[run]) continue
                if (i - run >= minCount) pairs.add(Triple(spelled[before], spelled[next[run]], (i - run).toLong()))
                run = i
            }
        }
        return Counted(pairs, names, words)
    }

    /**
     * The table's content: for every word before its next words seen at least [minCount] times,
     * most frequent first, at most [maxPerWord]. Without [keepNames] a word of [names] is no next
     * word (it stays a word before), except the words of [SHOWN].
     */
    fun table(
        language: String, pairs: Sequence<Triple<String, String, Long>>, names: Set<String>, minCount: Int, maxPerWord: Int, keepNames: Boolean,
    ): Map<String, List<Pair<String, Long>>> {
        val shown = SHOWN[language] ?: emptyMap()
        val followers = HashMap<String, ArrayList<Pair<String, Long>>>()
        for ((before, next, count) in pairs) {
            if (count < minCount) continue
            if (!keepNames && next in names && next !in shown) continue
            followers.getOrPut(before) { ArrayList() }.add(next to count)
        }
        return followers.mapValues { (_, list) -> list.sortedWith(compareByDescending<Pair<String, Long>> { it.second }.thenBy { it.first }).take(maxPerWord) }
    }

    private const val COUNT_USAGE = """usage: next-count --text <file> --language <tag> --pairs-out <tsv> --names-out <file> [--words N] [--min-count N]

  --text        the text, one sentence or several a line, plain or .gz
  --language    whose rules make small letters: tr, en, sv ...
  --pairs-out   every pair seen min-count times or more: word, next word, count; <s> is the start of a sentence
  --names-out   the words written with a capital inside a sentence more often than not
  --words       stop after this many words (default 150000000)
  --min-count   default 20
"""

    private const val PACK_USAGE = """usage: next-pack --pairs <tsv> --names <file> --language <tag> --out <table> [--held-back <file>] [--min-count N] [--max-per-word N] [--keep-names true]

  --pairs, --names  what next-count wrote
  --out             the table the keyboard reads
  --held-back       words the keyboard holds back while "Block offensive words" is on, one a line
                    (the bench's `held-back` writes it): they get a mark in the table, and the
                    keyboard guesses them only with that setting off
  --min-count       leave out pairs seen fewer times (default 20)
  --max-per-word    keep this many next words per word (default 100)
  --keep-names      names stay next words (default false)
"""

    fun countCommand(args: List<String>) {
        val options = parseOptions(args.toTypedArray())
        val text = options?.get("text")?.let(::File)
        val language = options?.get("language")
        val pairsOut = options?.get("pairs-out")?.let(::File)
        val namesOut = options?.get("names-out")?.let(::File)
        if (options == null || text == null || language == null || pairsOut == null || namesOut == null) {
            System.err.print(COUNT_USAGE)
            exitProcess(2)
        }
        val startMillis = System.currentTimeMillis()
        val counted = count({ linesOf(text) }, language, (options["words"] ?: "150000000").toLong(), (options["min-count"] ?: "20").toInt())
        pairsOut.bufferedWriter(Charsets.UTF_8).use { writer ->
            for ((before, next, count) in counted.pairs) writer.write("${if (before == Sentences.START) START_SIGN else before}\t$next\t$count\n")
        }
        namesOut.bufferedWriter(Charsets.UTF_8).use { writer -> counted.names.sorted().forEach { writer.write(it + "\n") } }
        println("$language: ${counted.words} words read, ${counted.pairs.size} pairs, ${counted.names.size} names, ${(System.currentTimeMillis() - startMillis) / 1000} s")
    }

    fun packCommand(args: List<String>) {
        val options = parseOptions(args.toTypedArray())
        val pairs = options?.get("pairs")?.let(::File)
        val names = options?.get("names")?.let(::File)
        val language = options?.get("language")
        val out = options?.get("out")?.let(::File)
        if (options == null || pairs == null || names == null || language == null || out == null) {
            System.err.print(PACK_USAGE)
            exitProcess(2)
        }
        val struck = names.readLines(Charsets.UTF_8).filter { it.isNotEmpty() }.toSet()
        val heldBack = options["held-back"]?.let { File(it).readLines(Charsets.UTF_8).filter(String::isNotEmpty).toSet() } ?: emptySet()
        val followers = pairs.useLines(Charsets.UTF_8) { lines ->
            table(
                language,
                lines.map { it.split('\t') }.filter { it.size == 3 }.map { Triple(if (it[0] == START_SIGN) Sentences.START else it[0], it[1], it[2].toLong()) },
                struck, (options["min-count"] ?: "20").toInt(), (options["max-per-word"] ?: "100").toInt(), options["keep-names"] == "true",
            )
        }
        out.outputStream().use { NextWordsWriter.write(language, followers, SHOWN[language] ?: emptyMap(), it, heldBack) }
        val marked = followers.values.flatMapTo(HashSet()) { list -> list.map { it.first } }.count { it in heldBack }
        println("$language: ${followers.values.sumOf { it.size }} pairs behind ${followers.size} words, $marked next words marked as held back, ${out.length()} bytes")
    }

    /** The lines of [text]; a line that is not UTF-8 is read with the signs it has. */
    private fun linesOf(text: File): Sequence<String> = sequence {
        val stream = text.inputStream().buffered(1 shl 16).let { if (text.name.endsWith(".gz")) GZIPInputStream(it, 1 shl 16) else it }
        stream.bufferedReader(Charsets.UTF_8).use { reader ->
            while (true) yield(reader.readLine() ?: break)
        }
    }
}
