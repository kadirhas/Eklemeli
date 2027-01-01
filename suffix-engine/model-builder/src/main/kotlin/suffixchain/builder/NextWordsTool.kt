package suffixchain.builder

import suffixchain.engine.NextWordsWriter
import suffixchain.engine.Sentences
import suffixchain.engine.TwinOrder
import suffixchain.engine.TwoWords
import java.io.File
import java.util.Locale
import java.util.zip.GZIPInputStream
import kotlin.system.exitProcess

/**
 * Counts the word pairs of a text, one sentence or several a line, and writes them as the table
 * the keyboard guesses the next word from (design 7.21). Two steps, so that a table with other
 * limits is made without reading the text again: `next-count` reads the text and writes every
 * pair seen often enough, with the words it takes for names; `next-pack` writes a table from them.
 * Since design 7.33 `next-count` also counts the triples, two words in a row and the word behind
 * them, and `next-pack` writes them as the table's second level. Since design 7.34 `next-count`
 * also says how often given words stand in the text, and `next-pack` keeps the pairs its limit
 * cuts away where their next word is one of those words, and writes the order list of
 * [TwinOrder] from the times.
 */
object NextWordsTool {
    /**
     * @param pairs a word in small letters, a word that followed it, and how often; the start of
     *     a sentence is [Sentences.START]
     * @param names the words that are written with a capital inside a sentence more often than not
     * @param words how many words were read
     * @param triples two words in a row and a word that followed them, with how often
     * @param times for the words that were asked about: how often each stood in the text that was read
     */
    class Counted(
        val pairs: List<Triple<String, String, Long>>, val names: Set<String>, val words: Long, val triples: List<ThreeWords>,
        val times: Map<String, Long> = emptyMap(),
    )

    /** Three words in a row, in small letters, and how often; [twoBack] may be [Sentences.START]. */
    class ThreeWords(val twoBack: String, val before: String, val next: String, val count: Long)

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
     * returned, and with [minTriples] above 0 every triple seen at least that often: three in a
     * row by the pairs' rules, the first a word or a sentence's start, none of them a rare word.
     * For every word of [timesOf], in small letters, how often it stood in the words that were
     * read, whether often enough for a pair or not (design 7.34).
     */
    fun count(
        lines: () -> Sequence<String>, language: String, maxWords: Long, minCount: Int, minTriples: Int = 0, timesOf: Set<String> = emptySet(),
    ): Counted {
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
        val times = timesOf.associateWith { (seen[it]?.get(0) ?: 0).toLong() }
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

        // the pairs' arrays are let go before the triples' are made
        val pairs = pairsOf(stream, spelled, minCount)
        val triples = if (minTriples > 0) triplesOf(stream, spelled, minTriples) else emptyList()
        return Counted(pairs, names, words, triples, times)
    }

    private fun pairsOf(stream: IntArray, spelled: List<String>, minCount: Int): List<Triple<String, String, Long>> {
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
        return pairs
    }

    /** Every three numbers in a row of [stream] as one key, sorted, and the runs of the same key counted. */
    private fun triplesOf(stream: IntArray, spelled: List<String>, minTriples: Int): List<ThreeWords> {
        val words = spelled.size.toLong()
        require(words < (1L shl 21)) { "more words than three of them fit into one key" }
        fun isTriple(i: Int) = stream[i] > 0 && stream[i - 1] > 0 && stream[i - 2] >= 0
        var size = 0
        for (i in 2 until stream.size) if (isTriple(i)) size++
        val keys = LongArray(size)
        var at = 0
        for (i in 2 until stream.size) if (isTriple(i)) keys[at++] = (stream[i - 2] * words + stream[i - 1]) * words + stream[i]
        keys.sort()
        val triples = ArrayList<ThreeWords>()
        var run = 0
        for (i in 1..size) {
            if (i < size && keys[i] == keys[run]) continue
            if (i - run >= minTriples) {
                val key = keys[run]
                triples.add(ThreeWords(spelled[(key / words / words).toInt()], spelled[(key / words % words).toInt()], spelled[(key % words).toInt()], (i - run).toLong()))
            }
            run = i
        }
        return triples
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

    /**
     * The kept pairs (design 7.34): of the pairs that [table] leaves out with the same arguments
     * because a word before has more than [maxPerWord] next words, those whose next word is one
     * of [asked]. A pair seen fewer than [minCount] times and a name are left out as there.
     */
    fun kept(
        language: String, pairs: Sequence<Triple<String, String, Long>>, names: Set<String>, minCount: Int, maxPerWord: Int, keepNames: Boolean,
        asked: Set<String>,
    ): Map<String, List<Pair<String, Long>>> {
        val shown = SHOWN[language] ?: emptyMap()
        val followers = HashMap<String, ArrayList<Pair<String, Long>>>()
        for ((before, next, count) in pairs) {
            if (count < minCount) continue
            if (!keepNames && next in names && next !in shown) continue
            followers.getOrPut(before) { ArrayList() }.add(next to count)
        }
        return followers.mapValues { (_, list) ->
            list.sortedWith(compareByDescending<Pair<String, Long>> { it.second }.thenBy { it.first }).drop(maxPerWord).filter { it.first in asked }
        }.filterValues { it.isNotEmpty() }
    }

    /**
     * The order list (design 7.34, [TwinOrder]) from the words of `cli twin-words`, each as plain
     * spelling, word and the list's count: for every plain spelling that is none of its own words
     * and has two or more, those words by how often they stand in the text ([times], 0 for a word
     * it does not name), then by the list's count, then by their spelling.
     */
    fun order(words: List<Triple<String, String, Int>>, times: Map<String, Long>): Map<String, List<String>> =
        words.groupBy { it.first }
            .filter { (plain, list) -> list.size >= 2 && list.none { it.second == plain } }
            .mapValues { (_, list) ->
                list.sortedWith(compareByDescending<Triple<String, String, Int>> { times[it.second] ?: 0L }.thenByDescending { it.third }.thenBy { it.second })
                    .map { it.second }
            }

    /**
     * The table's second level (design 7.33): for two words in a row the words that follow them,
     * each seen at least [minCount] times behind the two. An entry's `times` is how often its two
     * words stood in a row, [pairCount] of them, from the pairs as they were counted (before any
     * limit of the table); two words without such a count are left out. Without [keepNames] a
     * word of [names] is no follower (it may be one of the two words), except the words of
     * [SHOWN]. Two words without a follower left are no entry.
     */
    fun twoWords(
        language: String, triples: Sequence<ThreeWords>, pairCount: (String, String) -> Long?, names: Set<String>, minCount: Int, keepNames: Boolean,
    ): List<TwoWords> {
        val shown = SHOWN[language] ?: emptyMap()
        val followers = LinkedHashMap<Pair<String, String>, ArrayList<Pair<String, Long>>>()
        for (triple in triples) {
            if (triple.count < minCount) continue
            if (!keepNames && triple.next in names && triple.next !in shown) continue
            followers.getOrPut(triple.twoBack to triple.before) { ArrayList() }.add(triple.next to triple.count)
        }
        return followers.mapNotNull { (two, list) ->
            pairCount(two.first, two.second)?.let { times ->
                TwoWords(two.first, two.second, times, list.sortedWith(compareByDescending<Pair<String, Long>> { it.second }.thenBy { it.first }))
            }
        }
    }

    private const val COUNT_USAGE = """usage: next-count --text <file> --language <tag> --pairs-out <tsv> --names-out <file> [--words N] [--min-count N] [--triples-out <tsv> [--min-triples N]] [--times-of <tsv> --times-out <tsv>]

  --text        the text, one sentence or several a line, plain or .gz
  --language    whose rules make small letters: tr, en, sv ...
  --pairs-out   every pair seen min-count times or more: word, next word, count; <s> is the start of a sentence
  --names-out   the words written with a capital inside a sentence more often than not
  --words       stop after this many words (default 150000000)
  --min-count   default 20
  --triples-out every two words in a row with a word that followed them min-triples times or more:
                word, word, next word, count; <s> is the start of a sentence
  --min-triples default 50
  --times-of    the words of `cli twin-words` (plain spelling, word, count a line); with
  --times-out   how often each of those words stood in the text that was read: word, times
"""

    private const val PACK_USAGE = """usage: next-pack --pairs <tsv> --names <file> --language <tag> --out <table> [--held-back <file>] [--min-count N] [--max-per-word N] [--keep-names true] [--triples <tsv> [--min-triples N]] [--twin-words <tsv> [--times <tsv> --order-out <file>]]

  --pairs, --names  what next-count wrote
  --out             the table the keyboard reads
  --held-back       words the keyboard holds back while "Block offensive words" is on, one a line
                    (the bench's `held-back` writes it): they get a mark in the table, and the
                    keyboard guesses them only with that setting off
  --min-count       leave out pairs seen fewer times (default 20)
  --max-per-word    keep this many next words per word (default 100)
  --keep-names      names stay next words (default false)
  --triples         what next-count wrote with --triples-out: the table gets a second level, the words
                    that follow two words in a row; without it the table has none
  --min-triples     leave out triples seen fewer times (default 50)
  --twin-words      the words of `cli twin-words`: the pairs that --max-per-word cuts away are kept
                    for the rule's questions where their next word is one of them (design 7.34)
  --times           what next-count wrote with --times-out; with
  --order-out       the order list is written: for plain letters that are no list word, their
                    spellings with å or ä, the most frequent in the text first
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
        val timesOf = options["times-of"]?.let(::File)
        val timesOut = options["times-out"]?.let(::File)
        require((timesOf == null) == (timesOut == null)) { "--times-of and --times-out go together" }
        val asked = timesOf?.let(::twinWords)?.mapTo(HashSet()) { it.second } ?: emptySet()
        val triplesOut = options["triples-out"]?.let(::File)
        val minTriples = if (triplesOut == null) 0 else (options["min-triples"] ?: "50").toInt().also { require(it > 0) { "--min-triples takes a number above 0" } }
        val counted = count({ linesOf(text) }, language, (options["words"] ?: "150000000").toLong(), (options["min-count"] ?: "20").toInt(), minTriples, asked)
        fun sign(word: String) = if (word == Sentences.START) START_SIGN else word
        pairsOut.bufferedWriter(Charsets.UTF_8).use { writer ->
            for ((before, next, count) in counted.pairs) writer.write("${sign(before)}\t$next\t$count\n")
        }
        namesOut.bufferedWriter(Charsets.UTF_8).use { writer -> counted.names.sorted().forEach { writer.write(it + "\n") } }
        triplesOut?.bufferedWriter(Charsets.UTF_8)?.use { writer ->
            for (triple in counted.triples) writer.write("${sign(triple.twoBack)}\t${triple.before}\t${triple.next}\t${triple.count}\n")
        }
        timesOut?.bufferedWriter(Charsets.UTF_8)?.use { writer ->
            for ((word, times) in counted.times.toSortedMap()) writer.write("$word\t$times\n")
        }
        println(
            "$language: ${counted.words} words read, ${counted.pairs.size} pairs, ${counted.names.size} names" +
                (if (triplesOut != null) ", ${counted.triples.size} triples" else "") +
                (if (timesOut != null) ", the times of ${counted.times.size} words" else "") + ", ${(System.currentTimeMillis() - startMillis) / 1000} s",
        )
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
        fun word(sign: String) = if (sign == START_SIGN) Sentences.START else sign
        fun pairLines(lines: Sequence<String>) = lines.map { it.split('\t') }.filter { it.size == 3 }.map { Triple(word(it[0]), it[1], it[2].toLong()) }
        val followers = pairs.useLines(Charsets.UTF_8) { lines ->
            table(language, pairLines(lines), struck, (options["min-count"] ?: "20").toInt(), (options["max-per-word"] ?: "100").toInt(), options["keep-names"] == "true")
        }
        val twoWords = options["triples"]?.let(::File)?.let { triples ->
            // how often two words stood in a row: every pair as it was counted, before the table's limits
            val times = HashMap<String, Long>()
            pairs.useLines(Charsets.UTF_8) { lines -> for ((before, next, count) in pairLines(lines)) times[before + "\t" + next] = count }
            triples.useLines(Charsets.UTF_8) { lines ->
                twoWords(
                    language,
                    lines.map { it.split('\t') }.filter { it.size == 4 }.map { ThreeWords(word(it[0]), it[1], it[2], it[3].toLong()) },
                    { before, next -> times[before + "\t" + next] }, struck, (options["min-triples"] ?: "50").toInt(), options["keep-names"] == "true",
                )
            }
        } ?: emptyList()
        val minCount = (options["min-count"] ?: "20").toInt()
        val maxPerWord = (options["max-per-word"] ?: "100").toInt()
        val twins = options["twin-words"]?.let(::File)?.let(::twinWords)
        val keptPairs = if (twins == null) emptyMap() else pairs.useLines(Charsets.UTF_8) { lines ->
            kept(language, pairLines(lines), struck, minCount, maxPerWord, options["keep-names"] == "true", twins.mapTo(HashSet()) { it.second })
        }
        val orderOut = options["order-out"]?.let(::File)
        val timesFile = options["times"]?.let(::File)
        require((orderOut == null) == (timesFile == null) && (orderOut == null || twins != null)) { "--order-out needs --twin-words and --times" }
        val order = if (orderOut == null || twins == null || timesFile == null) null else {
            val times = timesFile.useLines(Charsets.UTF_8) { lines ->
                lines.map { it.split('\t') }.filter { it.size == 2 }.associate { it[0] to it[1].toLong() }
            }
            val missing = twins.count { it.second !in times }
            require(missing == 0) { "$missing of the twin words have no line in ${timesFile.path}: it was not counted for this list of words" }
            order(twins, times)
        }
        orderOut?.bufferedWriter(Charsets.UTF_8)?.use { writer -> TwinOrder.lines(order!!).forEach { writer.write(it + "\n") } }
        out.outputStream().use { NextWordsWriter.write(language, followers, SHOWN[language] ?: emptyMap(), it, heldBack, twoWords, keptPairs) }
        val offered = followers.values.flatMapTo(HashSet()) { list -> list.map { it.first } }
        twoWords.forEach { entry -> entry.followers.mapTo(offered) { it.first } }
        val marked = offered.count { it in heldBack }
        println(
            "$language: ${followers.values.sumOf { it.size }} pairs behind ${followers.size} words, " +
                (if (twoWords.isNotEmpty()) "${twoWords.sumOf { it.followers.size }} words behind ${twoWords.size} times two words, " else "") +
                (if (twins != null) "${keptPairs.values.sumOf { it.size }} kept pairs for ${keptPairs.values.flatMapTo(HashSet()) { list -> list.map { it.first } }.size} of the ${twins.size} twin words, " else "") +
                (if (order != null) "${order.size} plain spellings in the order list, " else "") +
                "$marked next words marked as held back, ${out.length()} bytes",
        )
    }

    /** The lines of `cli twin-words`: the plain spelling, the word, the list's count. */
    private fun twinWords(file: File): List<Triple<String, String, Int>> = file.readLines(Charsets.UTF_8).filter { it.isNotEmpty() }.map { line ->
        val fields = line.split('\t')
        require(fields.size == 3 && fields[2].toIntOrNull() != null) { "${file.path}: not a line of twin words: $line" }
        Triple(fields[0], fields[1], fields[2].toInt())
    }

    /** The lines of [text]; a line that is not UTF-8 is read with the signs it has. */
    private fun linesOf(text: File): Sequence<String> = sequence {
        val stream = text.inputStream().buffered(1 shl 16).let { if (text.name.endsWith(".gz")) GZIPInputStream(it, 1 shl 16) else it }
        stream.bufferedReader(Charsets.UTF_8).use { reader ->
            while (true) yield(reader.readLine() ?: break)
        }
    }
}
