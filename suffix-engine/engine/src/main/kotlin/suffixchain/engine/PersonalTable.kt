package suffixchain.engine

import java.io.InputStream
import java.io.OutputStream

/**
 * What the keyboard has learned from one user. Only counts and classes; it never holds a
 * sentence. Not safe for use from several threads: [PersonalEngine] guards it.
 *
 * File: UTF-8 text.
 *   line 1:  #suffixchain-personal 1
 *   w<TAB>word<TAB>count      a word the user wrote, and how often
 *   s<TAB>stem<TAB>group      a stem from outside the pack and the harmony group it takes
 *   c<TAB>form<TAB>count      how often the user deleted the automatic space after this form
 *                             and went on with the word
 *   k<TAB>word<TAB>1          a word of the pack the user took a fix back for: it is kept as typed
 */
class PersonalTable {
    private val words = HashMap<String, Int>()
    private val harmonies = java.util.TreeMap<String, Int>()
    private val continued = HashMap<String, Int>()
    private val alone = HashSet<String>()

    val isEmpty: Boolean get() = words.isEmpty() && harmonies.isEmpty() && continued.isEmpty() && alone.isEmpty()

    fun count(word: String): Int = words[word] ?: 0

    /** Changes the count of [word] by [delta]; a word whose count reaches zero is forgotten. */
    fun add(word: String, delta: Int) {
        val count = count(word) + delta
        if (count > 0) words[word] = count else words.remove(word)
    }

    /** A copy of all words with their counts. */
    fun words(): Map<String, Int> = HashMap(words)

    val wordCount: Int get() = words.size

    /** The harmony group learned for [stem], or -1. */
    fun harmonyOf(stem: String): Int = harmonies[stem] ?: -1

    val hasStems: Boolean get() = harmonies.isNotEmpty()

    /** The learned stems in the order of their letters. */
    internal val stems: java.util.NavigableSet<String> get() = harmonies.navigableKeySet()

    /** True if a learned stem begins with [start], or is it. */
    fun hasStemStarting(start: String): Boolean = harmonies.ceilingKey(start)?.startsWith(start) == true

    fun setHarmony(stem: String, harmonyGroup: Int) {
        harmonies[stem] = harmonyGroup
    }

    fun removeHarmony(stem: String) {
        harmonies.remove(stem)
    }

    fun continuedAfterSpace(form: String): Int = continued[form] ?: 0

    fun addContinued(form: String) {
        continued[form] = continuedAfterSpace(form) + 1
    }

    /** [word] is a word as typed and is not changed into another word any more. */
    fun leaveAlone(word: String) {
        alone.add(word)
    }

    fun isLeftAlone(word: String): Boolean = word in alone

    /** The words left alone that meet [test]. */
    fun leftAlone(test: (String) -> Boolean): List<String> = alone.filter(test)

    /** Returns true if [word] was left alone until now. */
    fun endLeaveAlone(word: String): Boolean = alone.remove(word)

    /** An independent copy, for writing the table without holding up its user. */
    fun copy(): PersonalTable {
        val copy = PersonalTable()
        copy.words.putAll(words)
        copy.harmonies.putAll(harmonies)
        copy.continued.putAll(continued)
        copy.alone.addAll(alone)
        return copy
    }

    fun clear() {
        words.clear()
        harmonies.clear()
        continued.clear()
        alone.clear()
    }

    /** Forgets the least used words until at most [keep] are left. */
    fun trimTo(keep: Int) {
        if (words.size <= keep) return
        val leastUsedFirst = words.entries.sortedWith(compareBy<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
        for (entry in leastUsedFirst.take(words.size - keep)) words.remove(entry.key)
    }

    fun write(out: OutputStream) {
        val writer = out.bufferedWriter(Charsets.UTF_8)
        writer.write("$HEADER\n")
        fun section(kind: Char, map: Map<String, Int>) {
            for ((key, value) in map.entries.sortedBy { it.key }) writer.write("$kind\t$key\t$value\n")
        }
        section('w', words)
        section('s', harmonies)
        section('c', continued)
        section('k', alone.associateWith { 1 })
        writer.flush()
    }

    companion object {
        private const val HEADER = "#suffixchain-personal 1"

        /**
         * Never fails: a file that is not a personal table gives an empty table, and lines that
         * cannot be read are skipped. Losing what was learned is better than a keyboard that
         * does not start.
         */
        fun read(input: InputStream): PersonalTable {
            val table = PersonalTable()
            try {
                val lines = input.bufferedReader(Charsets.UTF_8).lineSequence().iterator()
                if (!lines.hasNext() || lines.next() != HEADER) return table
                for (line in lines) {
                    val fields = line.split('\t')
                    val number = fields.getOrNull(2)?.toIntOrNull()
                    if (fields.size != 3 || fields[0].length != 1 || fields[1].isEmpty() || number == null || number < 0) continue
                    when (fields[0][0]) {
                        'w' -> if (number > 0) table.words[fields[1]] = number
                        's' -> table.harmonies[fields[1]] = number
                        'c' -> if (number > 0) table.continued[fields[1]] = number
                        'k' -> if (number > 0) table.alone.add(fields[1])
                    }
                }
            } catch (e: Exception) {
                // What was read up to here is kept.
            }
            return table
        }
    }
}
