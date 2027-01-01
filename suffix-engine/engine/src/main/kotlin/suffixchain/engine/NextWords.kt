package suffixchain.engine

import java.io.DataOutputStream
import java.io.OutputStream
import java.nio.BufferUnderflowException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.BitSet
import java.util.Locale
import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * Two words in a row and what follows them (design 7.33): [times] how often the two stood in a
 * row, [followers] next words in small letters with how often each followed. [twoBack] may be
 * [Sentences.START], for a sentence's first word; [before] never.
 */
class TwoWords(val twoBack: String, val before: String, val times: Long, val followers: List<Pair<String, Long>>)

/**
 * One language's table of word pairs (design 7.21): for a word, and for the start of a sentence,
 * the words that most often follow it in a text collection, most frequent first. Since design
 * 7.33 it has a second level: for two words in a row, the words that follow them.
 *
 * The file (version 4, big-endian): `EKNW`, a version byte, the language tag (a length byte and
 * UTF-8), the number of words N, N+1 offsets into the words' bytes and those bytes (the words in
 * UTF-8, sorted by their bytes), the spellings to show (a count, then a word's number, a length
 * byte and the spelling each), the words the keyboard holds back while "Block offensive words"
 * is on (a count, then their numbers), N+2 numbers that say where each word's pairs begin (the last word
 * number, N, is the start of a sentence), and the pairs, four bytes each: three for the next
 * word's number and one for how often, `min(255, round(10 * log2(count)))`. Then the second
 * level: the number of two-word entries C; C rows of 12 bytes, sorted by their first two numbers:
 * the number of the word two back (N for the start of a sentence), the number of the word before,
 * and where the entry's followers begin; one more number, the followers in all; and the
 * followers, four bytes each: three for the next word's number and one for its share of the times
 * the two words stood in a row, [SHARE_FULL] for every time. An entry has at least one follower,
 * the most frequent first. Then the kept pairs (design 7.34): their number K and K rows of 8
 * bytes, sorted by their two numbers: the number of the word before (N for the start of a
 * sentence), then three bytes for the next word's number and one for how often, as in a pair
 * above. They are pairs that the limit of next words per word left out of the first part and that
 * a rule asks about: only [weight] reads them, and no pair stands in both parts. The file ends there.
 *
 * The table is read where it lies, a mapped file on the phone: a question is a binary search over
 * the words and a walk along one word's pairs. It never changes after it is opened.
 */
class NextWords private constructor(
    private val data: ByteBuffer,
    val language: String,
    val wordCount: Int,
    private val wordOffsets: Int,
    private val wordBytes: Int,
    private val shown: Map<Int, String>,
    private val heldBack: BitSet,
    private val pairOffsets: Int,
    private val pairs: Int,
    val pairCount: Int,
    private val twoRows: Int,
    /** How many two-word entries the second level has. */
    val twoCount: Int,
    private val triples: Int,
    /** How many followers the two-word entries have in all. */
    val tripleCount: Int,
    private val kept: Int,
    /** How many kept pairs the table has: pairs that only [weight] answers from (design 7.34). */
    val keptCount: Int,
) {
    private val locale: Locale = Locale.forLanguageTag(language)

    /** True if the table holds words that follow [before], in any capitals; [Sentences.START] for the start of a sentence. */
    fun has(before: String): Boolean {
        val id = idOf(before)
        return id >= 0 && pairStart(id + 1) > pairStart(id)
    }

    /**
     * The words that most often follow [before], most frequent first, at most [limit]. With
     * [letters], only words that start with them and are longer. Both are taken in any capitals
     * and lowered by the rules of the table's language. A word comes back in small letters, or as
     * the table shows it ("I"). A word the keyboard holds back as offensive comes only with
     * [heldBack]; as the word [before] it is answered like any other, since the user typed it.
     */
    fun after(before: String, limit: Int, letters: String = "", heldBack: Boolean = false): List<String> {
        if (limit <= 0) return emptyList()
        val id = idOf(before)
        if (id < 0) return emptyList()
        val prefix = if (letters.isEmpty()) NO_BYTES else letters.lowercase(locale).toByteArray(Charsets.UTF_8)
        val found = ArrayList<String>(minOf(limit, 8))
        for (pair in pairStart(id) until pairStart(id + 1)) {
            val next = nextWord(pair)
            if (!heldBack && this.heldBack.get(next)) continue
            if (prefix.isNotEmpty() && !startsWith(next, prefix)) continue
            found.add(shown[next] ?: word(next))
            if (found.size == limit) break
        }
        return found
    }

    /**
     * The stored weight of the pair [before] and [next], both in any capitals: how often [next]
     * follows, ten steps for every doubling ([NextWordsWriter.weight]). 0 where the table lacks
     * the pair or one of the words. [Sentences.START] as [before] for the start of a sentence.
     * A word the keyboard holds back is answered like any other: nothing is offered here.
     * The pairs of the word's own list and the kept pairs are one table here (design 7.34).
     */
    fun weight(before: String, next: String): Int {
        if (next == Sentences.START) return 0
        val id = idOf(before)
        if (id < 0) return 0
        val asked = idOf(next)
        if (asked < 0) return 0
        for (pair in pairStart(id) until pairStart(id + 1)) {
            if (nextWord(pair) == asked) return data.getInt(pairs + 4 * pair) and 0xFF
        }
        val row = keptRow(id, asked)
        return if (row < 0) 0 else data.getInt(kept + KEPT_ROW * row + 4) and 0xFF
    }

    /** True if the pair [before] and [next], in any capitals, is one of the kept pairs. For the reports on the PC. */
    fun isKept(before: String, next: String): Boolean {
        if (next == Sentences.START) return false
        val id = idOf(before)
        if (id < 0) return false
        val asked = idOf(next)
        return asked >= 0 && keptRow(id, asked) >= 0
    }

    /** The row of the kept pair of the words numbered [before] and [next], -1 where there is none. */
    private fun keptRow(before: Int, next: Int): Int {
        var low = 0
        var high = keptCount - 1
        while (low <= high) {
            val middle = (low + high) ushr 1
            val at = kept + KEPT_ROW * middle
            var order = data.getInt(at).compareTo(before)
            if (order == 0) order = (data.getInt(at + 4) ushr 8).compareTo(next)
            if (order == 0) return middle
            if (order < 0) low = middle + 1 else high = middle - 1
        }
        return -1
    }

    /**
     * The words that most often follow the two words [twoBack] and [before], most frequent first,
     * at most [limit]; [Sentences.START] as [twoBack] where [before] is a sentence's first word.
     * [letters] and [heldBack] as for [after]. Empty where the table lacks the two words in a row.
     */
    fun afterTwo(twoBack: String, before: String, limit: Int, letters: String = "", heldBack: Boolean = false): List<String> {
        if (limit <= 0) return emptyList()
        val row = rowOf(twoBack, before)
        if (row < 0) return emptyList()
        val prefix = if (letters.isEmpty()) NO_BYTES else letters.lowercase(locale).toByteArray(Charsets.UTF_8)
        val found = ArrayList<String>(minOf(limit, 8))
        for (triple in tripleStart(row) until tripleStart(row + 1)) {
            val next = data.getInt(triples + 4 * triple) ushr 8
            if (!heldBack && this.heldBack.get(next)) continue
            if (prefix.isNotEmpty() && !startsWith(next, prefix)) continue
            found.add(shown[next] ?: word(next))
            if (found.size == limit) break
        }
        return found
    }

    /**
     * Of the times [twoBack] and [before] stood in a row, the share in which [next] followed:
     * 0 to [SHARE_FULL], all three in any capitals. 0 where the table lacks any of it. A word the
     * keyboard holds back is answered like any other: nothing is offered here.
     */
    fun share(twoBack: String, before: String, next: String): Int {
        if (next == Sentences.START) return 0
        val row = rowOf(twoBack, before)
        if (row < 0) return 0
        val asked = idOf(next)
        if (asked < 0) return 0
        for (triple in tripleStart(row) until tripleStart(row + 1)) {
            val entry = data.getInt(triples + 4 * triple)
            if (entry ushr 8 == asked) return entry and 0xFF
        }
        return 0
    }

    /**
     * Every word the table can offer, behind whatever word or two words, in the table's small
     * letters; a word of the kept pairs alone is never offered and is not among them. It walks all pairs and followers: for checking a table on the PC, not for a key press.
     */
    fun followers(): Set<String> {
        val ids = HashSet<Int>()
        for (pair in 0 until pairCount) ids.add(nextWord(pair))
        for (triple in 0 until tripleCount) ids.add(data.getInt(triples + 4 * triple) ushr 8)
        return ids.mapTo(HashSet()) { word(it) }
    }

    /**
     * Every pair of the table as (word before, next word, weight), the words in the table's small
     * letters and [Sentences.START] for the start of a sentence, in the file's order; the kept
     * pairs are not among them. For comparing two tables on the PC, not for a key press.
     */
    fun pairs(): Sequence<Triple<String, String, Int>> = sequence {
        for (id in 0..wordCount) {
            val before = if (id == wordCount) Sentences.START else word(id)
            for (pair in pairStart(id) until pairStart(id + 1)) {
                yield(Triple(before, word(nextWord(pair)), data.getInt(pairs + 4 * pair) and 0xFF))
            }
        }
    }

    /** The words of the table that carry the mark "held back", in the table's small letters. For checking a table on the PC. */
    fun heldBackWords(): Set<String> = heldBack.stream().toArray().mapTo(HashSet()) { word(it) }

    /** The number of [word], lowered; [wordCount] for the start of a sentence; -1 for a word the table lacks. */
    private fun idOf(word: String): Int {
        if (word == Sentences.START) return wordCount
        val key = word.lowercase(locale).toByteArray(Charsets.UTF_8)
        var low = 0
        var high = wordCount - 1
        while (low <= high) {
            val middle = (low + high) ushr 1
            val order = compare(middle, key)
            if (order == 0) return middle
            if (order < 0) low = middle + 1 else high = middle - 1
        }
        return -1
    }

    /** The row of the two words in the second level, -1 where it lacks them. */
    private fun rowOf(twoBack: String, before: String): Int {
        if (twoCount == 0 || before == Sentences.START) return -1
        val second = idOf(before)
        if (second < 0) return -1
        val first = idOf(twoBack)
        if (first < 0) return -1
        var low = 0
        var high = twoCount - 1
        while (low <= high) {
            val middle = (low + high) ushr 1
            val at = twoRows + ROW * middle
            var order = data.getInt(at).compareTo(first)
            if (order == 0) order = data.getInt(at + 4).compareTo(second)
            if (order == 0) return middle
            if (order < 0) low = middle + 1 else high = middle - 1
        }
        return -1
    }

    /** Where the followers of [row] begin; for [twoCount], where they end. */
    private fun tripleStart(row: Int) = if (row == twoCount) tripleCount else data.getInt(twoRows + ROW * row + 8)

    private fun wordStart(id: Int) = data.getInt(wordOffsets + 4 * id)
    private fun pairStart(id: Int) = data.getInt(pairOffsets + 4 * id)
    private fun nextWord(pair: Int) = data.getInt(pairs + 4 * pair) ushr 8

    /** The word [id] against [key], byte by byte as the file sorts them. */
    private fun compare(id: Int, key: ByteArray): Int {
        val start = wordStart(id)
        val length = wordStart(id + 1) - start
        for (i in 0 until minOf(length, key.size)) {
            val difference = (data.get(wordBytes + start + i).toInt() and 0xFF) - (key[i].toInt() and 0xFF)
            if (difference != 0) return difference
        }
        return length - key.size
    }

    private fun startsWith(id: Int, prefix: ByteArray): Boolean {
        val start = wordStart(id)
        if (wordStart(id + 1) - start <= prefix.size) return false
        for (i in prefix.indices) if (data.get(wordBytes + start + i) != prefix[i]) return false
        return true
    }

    private fun word(id: Int): String {
        val start = wordStart(id)
        val bytes = ByteArray(wordStart(id + 1) - start)
        for (i in bytes.indices) bytes[i] = data.get(wordBytes + start + i)
        return String(bytes, Charsets.UTF_8)
    }

    companion object {
        internal const val MAGIC = 0x454B4E57 // EKNW
        internal const val VERSION = 4

        /** A share of "every time": a follower's share is `times it followed / times the two words stood in a row` of this. */
        const val SHARE_FULL = 200

        /** The bytes of a two-word entry's row. */
        private const val ROW = 12

        /** The bytes of a kept pair's row. */
        private const val KEPT_ROW = 8
        private val NO_BYTES = ByteArray(0)

        /**
         * Opens the table in [buffer], from its position to its limit. Every number of the file
         * is checked here, so that no question can read outside it.
         * @throws IllegalArgumentException for a file that is no table, or is cut short
         */
        fun open(buffer: ByteBuffer): NextWords {
            val data = buffer.slice().order(ByteOrder.BIG_ENDIAN)
            try {
                require(data.remaining() >= 6 && data.getInt() == MAGIC) { "not a table of word pairs" }
                val version = data.get().toInt()
                require(version == VERSION) { "a table of word pairs of version $version, this reads version $VERSION" }
                val language = String(ByteArray(data.get().toInt() and 0xFF).also { data.get(it) }, Charsets.UTF_8)
                val wordCount = data.getInt()
                require(wordCount >= 0 && wordCount < (1 shl 24)) { "a table of word pairs with a wrong number of words" }
                val wordOffsets = data.position()
                skip(data, 4L * (wordCount + 1))
                val wordBytes = data.position()
                var last = 0
                for (id in 0..wordCount) {
                    val offset = data.getInt(wordOffsets + 4 * id)
                    require(offset >= last) { "a table of word pairs whose words are out of order" }
                    last = offset
                }
                require(data.getInt(wordOffsets) == 0) { "a table of word pairs whose words are out of order" }
                skip(data, last.toLong())
                val shownCount = data.getInt()
                require(shownCount in 0..wordCount) { "a table of word pairs with a wrong number of spellings" }
                val shown = HashMap<Int, String>()
                repeat(shownCount) {
                    val id = data.getInt()
                    require(id in 0 until wordCount) { "a table of word pairs with a spelling for no word" }
                    shown[id] = String(ByteArray(data.get().toInt() and 0xFF).also { data.get(it) }, Charsets.UTF_8)
                }
                val heldBackCount = data.getInt()
                require(heldBackCount in 0..wordCount) { "a table of word pairs with a wrong number of held-back words" }
                val heldBack = BitSet(wordCount)
                repeat(heldBackCount) {
                    val id = data.getInt()
                    require(id in 0 until wordCount) { "a table of word pairs that holds back no word" }
                    heldBack.set(id)
                }
                val pairOffsets = data.position()
                skip(data, 4L * (wordCount + 2))
                val pairs = data.position()
                last = 0
                for (id in 0..wordCount + 1) {
                    val offset = data.getInt(pairOffsets + 4 * id)
                    require(offset >= last) { "a table of word pairs whose pairs are out of order" }
                    last = offset
                }
                require(data.getInt(pairOffsets) == 0) { "a table of word pairs that is cut short" }
                skip(data, 4L * last)
                for (pair in 0 until last) {
                    require(data.getInt(pairs + 4 * pair) ushr 8 < wordCount) { "a table of word pairs that names a word it does not have" }
                }
                // the second level
                val twoCount = data.getInt()
                require(twoCount >= 0) { "a table of word pairs with a wrong number of two-word entries" }
                val twoRows = data.position()
                skip(data, ROW.toLong() * twoCount)
                val tripleCount = data.getInt()
                val triples = data.position()
                require(tripleCount >= 0) { "a table of word pairs that is cut short" }
                skip(data, 4L * tripleCount)
                var first = -1
                var second = -1
                var begin = -1
                for (row in 0 until twoCount) {
                    val a = data.getInt(twoRows + ROW * row)
                    val b = data.getInt(twoRows + ROW * row + 4)
                    val start = data.getInt(twoRows + ROW * row + 8)
                    require(a in 0..wordCount && b in 0 until wordCount) { "a table of word pairs with two words it does not have" }
                    require(a > first || (a == first && b > second)) { "a table of word pairs whose two-word entries are out of order" }
                    require(if (row == 0) start == 0 else start > begin) { "a table of word pairs with a two-word entry that has no followers" }
                    first = a
                    second = b
                    begin = start
                }
                require(if (twoCount == 0) tripleCount == 0 else tripleCount > begin) { "a table of word pairs with a two-word entry that has no followers" }
                for (triple in 0 until tripleCount) {
                    require(data.getInt(triples + 4 * triple) ushr 8 < wordCount) { "a table of word pairs that names a word it does not have" }
                }
                // the kept pairs
                val keptCount = data.getInt()
                val kept = data.position()
                require(keptCount >= 0 && data.remaining().toLong() == KEPT_ROW.toLong() * keptCount) { "a table of word pairs that is cut short" }
                var keptBefore = -1
                var keptNext = -1
                for (row in 0 until keptCount) {
                    val a = data.getInt(kept + KEPT_ROW * row)
                    val b = data.getInt(kept + KEPT_ROW * row + 4) ushr 8
                    require(a in 0..wordCount && b < wordCount) { "a table of word pairs with a kept pair of words it does not have" }
                    require(a > keptBefore || (a == keptBefore && b > keptNext)) { "a table of word pairs whose kept pairs are out of order" }
                    keptBefore = a
                    keptNext = b
                }
                return NextWords(
                    data, language, wordCount, wordOffsets, wordBytes, shown, heldBack, pairOffsets, pairs, last, twoRows, twoCount, triples, tripleCount,
                    kept, keptCount,
                )
            } catch (e: BufferUnderflowException) {
                throw IllegalArgumentException("a table of word pairs that is cut short")
            } catch (e: IndexOutOfBoundsException) {
                throw IllegalArgumentException("a table of word pairs that is cut short")
            }
        }

        private fun skip(data: ByteBuffer, bytes: Long) {
            require(bytes >= 0 && bytes <= data.remaining()) { "a table of word pairs that is cut short" }
            data.position(data.position() + bytes.toInt())
        }
    }
}

/** Writes a table that [NextWords] reads. */
object NextWordsWriter {
    /**
     * @param followers for a word in small letters ([Sentences.START] for the start of a
     *     sentence) its next words in small letters, each with how often it follows, in any order
     * @param shown for the words that are written with a capital wherever they stand: small
     *     letters to the spelling to show ("i" to "I")
     * @param heldBack the words, in small letters, that the keyboard holds back while "Block
     *     offensive words" is on; those the table has get the mark
     * @param twoWords the second level (design 7.33): each two words in a row once, with at least
     *     one follower, in any order; a follower's share is its count of the entry's `times`
     * @param kept the kept pairs (design 7.34): as [followers], the pairs that only
     *     [NextWords.weight] answers from; a pair stands once, here or in [followers]
     */
    fun write(
        language: String, followers: Map<String, List<Pair<String, Long>>>, shown: Map<String, String>, out: OutputStream,
        heldBack: Set<String> = emptySet(), twoWords: List<TwoWords> = emptyList(), kept: Map<String, List<Pair<String, Long>>> = emptyMap(),
    ) {
        val all = HashSet<String>()
        for ((before, next) in followers) {
            if (before != Sentences.START) all.add(before)
            for ((word, _) in next) all.add(word)
        }
        for (entry in twoWords) {
            require(entry.before != Sentences.START) { "two words in a row cannot end at the start of a sentence" }
            require(entry.followers.isNotEmpty()) { "two words in a row without a word that follows them" }
            if (entry.twoBack != Sentences.START) all.add(entry.twoBack)
            all.add(entry.before)
            for ((word, _) in entry.followers) all.add(word)
        }
        for ((before, next) in kept) {
            if (before != Sentences.START) all.add(before)
            val own = followers[before]?.mapTo(HashSet()) { it.first } ?: emptySet()
            for ((word, _) in next) {
                require(word != Sentences.START) { "the start of a sentence follows no word" }
                require(word !in own) { "the pair \"$before $word\" stands among the word's own pairs and among the kept ones" }
                all.add(word)
            }
        }
        val encoded = all.map { it to it.toByteArray(Charsets.UTF_8) }.sortedWith { a, b -> compareBytes(a.second, b.second) }
        require(encoded.size < (1 shl 24)) { "more words than a table of word pairs can number" }
        val ids = HashMap<String, Int>(encoded.size * 2)
        encoded.forEachIndexed { id, (word, _) -> ids[word] = id }
        val data = DataOutputStream(out.buffered())
        data.writeInt(NextWords.MAGIC)
        data.writeByte(NextWords.VERSION)
        writeShort(data, language)
        data.writeInt(encoded.size)
        var offset = 0
        for ((_, bytes) in encoded) {
            data.writeInt(offset)
            offset += bytes.size
        }
        data.writeInt(offset)
        for ((_, bytes) in encoded) data.write(bytes)
        val spellings = shown.filterKeys { it in ids }.toSortedMap()
        data.writeInt(spellings.size)
        for ((word, spelling) in spellings) {
            data.writeInt(ids.getValue(word))
            writeShort(data, spelling)
        }
        val marked = heldBack.mapNotNull { ids[it] }.sorted()
        data.writeInt(marked.size)
        for (id in marked) data.writeInt(id)
        // each word's next words, most frequent first; the start of a sentence is the last "word"
        val lists = (encoded.map { it.first } + Sentences.START).map { before ->
            (followers[before] ?: emptyList()).sortedWith(compareByDescending<Pair<String, Long>> { it.second }.thenBy { ids.getValue(it.first) })
        }
        var pair = 0
        for (list in lists) {
            data.writeInt(pair)
            pair += list.size
        }
        data.writeInt(pair)
        for (list in lists) {
            for ((word, count) in list) data.writeInt((ids.getValue(word) shl 8) or weight(count))
        }
        // the second level: the entries by their two words' numbers, the start of a sentence last among the first words
        fun first(entry: TwoWords) = if (entry.twoBack == Sentences.START) encoded.size else ids.getValue(entry.twoBack)
        val entries = twoWords.sortedWith(compareBy<TwoWords> { first(it) }.thenBy { ids.getValue(it.before) })
        for (i in 1 until entries.size) {
            require(first(entries[i]) != first(entries[i - 1]) || entries[i].before != entries[i - 1].before) {
                "the two words \"${entries[i].twoBack} ${entries[i].before}\" stand twice"
            }
        }
        data.writeInt(entries.size)
        var triple = 0
        for (entry in entries) {
            data.writeInt(first(entry))
            data.writeInt(ids.getValue(entry.before))
            data.writeInt(triple)
            triple += entry.followers.size
        }
        data.writeInt(triple)
        for (entry in entries) {
            val list = entry.followers.sortedWith(compareByDescending<Pair<String, Long>> { it.second }.thenBy { ids.getValue(it.first) })
            for ((word, count) in list) data.writeInt((ids.getValue(word) shl 8) or share(count, entry.times))
        }
        // the kept pairs, by the numbers of their two words
        val rows = kept.flatMap { (before, next) ->
            val first = if (before == Sentences.START) encoded.size else ids.getValue(before)
            next.map { (word, count) -> Triple(first, ids.getValue(word), weight(count)) }
        }.sortedWith(compareBy<Triple<Int, Int, Int>> { it.first }.thenBy { it.second })
        for (i in 1 until rows.size) {
            require(rows[i].first != rows[i - 1].first || rows[i].second != rows[i - 1].second) { "a kept pair stands twice" }
        }
        data.writeInt(rows.size)
        for ((first, next, weight) in rows) {
            data.writeInt(first)
            data.writeInt((next shl 8) or weight)
        }
        data.flush()
    }

    /** A follower's share on one byte: [count] of [times], [NextWords.SHARE_FULL] for every time. */
    internal fun share(count: Long, times: Long): Int =
        if (times <= 0) 0 else minOf(NextWords.SHARE_FULL, (NextWords.SHARE_FULL.toDouble() * count / times).roundToInt())

    /** How often, on one byte: ten steps for every doubling. */
    internal fun weight(count: Long): Int = if (count <= 1) 0 else minOf(255, (10 * ln(count.toDouble()) / ln(2.0)).roundToInt())

    private fun writeShort(data: DataOutputStream, text: String) {
        val bytes = text.toByteArray(Charsets.UTF_8)
        require(bytes.size < 256) { "\"$text\" is too long for a table of word pairs" }
        data.writeByte(bytes.size)
        data.write(bytes)
    }

    private fun compareBytes(a: ByteArray, b: ByteArray): Int {
        for (i in 0 until minOf(a.size, b.size)) {
            val difference = (a[i].toInt() and 0xFF) - (b[i].toInt() and 0xFF)
            if (difference != 0) return difference
        }
        return a.size - b.size
    }
}
