package suffixchain.engine

import kotlin.math.ln
import kotlin.math.roundToInt

/**
 * A count on the dictionaries' scale (0 to 255) for a word of the pack (design 7.22). The
 * dictionaries count in steps of a factor: [BASE] to the power of the points between two words
 * is how many times more common the one is.
 */
object PackScale {
    /** The count the pack's most common word gets. */
    const val TOP = 222
    /** One point is this factor in how common a word is. */
    const val BASE = 1.07
    /** A word the pack does not count but the language knows (a learned stem, a dictionary word). */
    const val KNOWN = 60

    /** -1 if the language lacks the word. [packCount] and [top] as `SuffixEngine.wordCount` gives them. */
    fun of(packCount: Long, top: Long, knownOtherwise: Boolean = false): Int {
        if (packCount <= 0L || top <= 0L) return if (knownOtherwise) KNOWN else -1
        val points = TOP + ln(packCount.toDouble() / top.toDouble()) / ln(BASE)
        return points.roundToInt().coerceIn(1, 255)
    }
}

/**
 * Which language a sentence is in, read from how common its words are in each language of the
 * keyboard (design 7.22). A number per language, all 1 at first; the language with the highest
 * number is the sentence's. Each app keeps its own numbers, and [stored] gives them as a text
 * that a later instance takes back.
 *
 * Plain Kotlin, so that the bench on the PC and the keyboard run the same lines.
 */
class SentenceLanguage(
    /** The languages' keys in the keyboard's order, at least one. */
    val languages: List<String>,
    val near: Int = NEAR,
    val limit: Int = LIMIT,
    val startFall: Int? = START_FALL,
    /** The text of an earlier [stored]; a text that cannot be used is dropped as a whole. */
    stored: String? = null,
) {
    private class Kept(val numbers: IntArray, val last: Int)

    private var numbers = IntArray(languages.size) { 1 }
    /** The index of the language that last gained alone; -1 for none. It decides a tie. */
    private var last = -1
    private var app: String? = null
    /** [forget] was called in the open box: what was typed in it up to now is not kept, whatever [enter] is told. */
    private var forgotten = false
    /** What every app was left with, the app entered or left longest ago first. */
    private val memory = LinkedHashMap<String, Kept>()

    init {
        require(languages.isNotEmpty()) { "a keyboard has at least one language" }
        stored?.let(::read)?.let(memory::putAll)
    }

    /** The sentence's language now. */
    val language: String
        @Synchronized get() {
            val top = numbers.max()
            if (last >= 0 && numbers[last] == top) return languages[last]
            return languages[numbers.indexOfFirst { it == top }]
        }

    /** 0 to [limit]; 0 for a key the keyboard does not have. */
    @Synchronized
    fun number(language: String): Int = languages.indexOf(language).let { if (it < 0) 0 else numbers[it] }

    /**
     * A word was written. [counts]: a language's key to how common the word is there, 0 to 255; a
     * key that is missing or below 0 lacks the word. [startsSentence]: it is the first word of a
     * sentence.
     */
    @Synchronized
    fun written(counts: Map<String, Int>, startsSentence: Boolean) {
        if (startsSentence && startFall != null) {
            for (i in numbers.indices) if (numbers[i] > startFall) numbers[i] = startFall
        }
        val own = IntArray(languages.size) { counts[languages[it]] ?: -1 }
        val highest = own.max()
        if (highest < 0) return
        var gained = -1
        var gains = 0
        for (i in numbers.indices) {
            when {
                own[i] < 0 -> numbers[i] = (numbers[i] - 2).coerceAtLeast(0)
                highest - own[i] > near -> numbers[i] = (numbers[i] - 1).coerceAtLeast(0)
                else -> { numbers[i] = (numbers[i] + 1).coerceAtMost(limit); gained = i; gains++ }
            }
        }
        if (gains == 1) last = gained
    }

    /**
     * A text box opened, of [app]; null for an app without a name, which is not remembered.
     * [keep] false: what was typed since the last call may not be kept, so the app that is left
     * keeps what it had stored. [nextKeeps] false: what is typed in the box that opens will not
     * be kept either.
     *
     * In the same app the reading goes on, with one exception: a box that is kept after one that
     * was not (a browser's normal tab after a private one) goes back to what the app had stored.
     * From one box that is not kept to the next the reading still follows the typing.
     */
    @Synchronized
    fun enter(app: String?, keep: Boolean = true, nextKeeps: Boolean = true) {
        val name = app?.takeIf(::usable)
        val left = this.app
        val keeps = keep && !forgotten
        forgotten = false
        if (keeps && left != null) remember(left)
        if (name == left && (keeps || !nextKeeps)) return
        this.app = name
        val kept = name?.let(memory::remove)
        if (kept != null) {
            memory[name] = kept
            numbers = kept.numbers.copyOf()
            last = kept.last
        } else {
            // An app not seen before: all numbers 1, and a tie goes as in the app just left.
            numbers = IntArray(languages.size) { 1 }
        }
    }

    /**
     * The numbers of every app as a text. [current] false leaves out what was typed in the app
     * that is open since it was entered (its box asks for no learning).
     */
    @Synchronized
    fun stored(current: Boolean = true): String {
        val all = LinkedHashMap(memory)
        val open = app
        if (current && !forgotten && open != null) { all.remove(open); all[open] = Kept(numbers, last) }
        val text = StringBuilder(languages.joinToString(FIELD)).append(LINE)
        for ((name, kept) in all.entries.drop((all.size - APPS).coerceAtLeast(0))) {
            text.append(name).append(FIELD).append(if (kept.last < 0) NONE else languages[kept.last])
                .append(FIELD).append(kept.numbers.joinToString(NUMBER)).append(LINE)
        }
        return text.append(END).toString()
    }

    /**
     * No app is remembered, and what was typed in the open box up to now will not be. The open
     * numbers stay: the reading still follows the typing.
     */
    @Synchronized
    fun forget() {
        memory.clear()
        forgotten = true
    }

    private fun remember(name: String) {
        memory.remove(name)
        memory[name] = Kept(numbers.copyOf(), last)
        while (memory.size > APPS) memory.remove(memory.keys.first())
    }

    private fun usable(name: String) = name.isNotEmpty() && name != END && name.none { it == '\t' || it == '\n' || it == '\r' }

    /** Null for a text that is not a whole [stored] text of these languages and this limit. */
    private fun read(text: String): Map<String, Kept>? {
        val lines = text.split(LINE)
        if (lines.size < 2 || lines.last() != END || lines.first() != languages.joinToString(FIELD)) return null
        val apps = LinkedHashMap<String, Kept>()
        for (line in lines.subList(1, lines.size - 1)) {
            val fields = line.split(FIELD)
            if (fields.size != 3 || !usable(fields[0])) return null
            val tie = if (fields[1] == NONE) -1 else languages.indexOf(fields[1]).also { if (it < 0) return null }
            val kept = fields[2].split(NUMBER).map { it.toIntOrNull() ?: return null }
            if (kept.size != languages.size || kept.any { it !in 0..limit }) return null
            apps[fields[0]] = Kept(kept.toIntArray(), tie)
        }
        if (apps.size > APPS) return null
        return apps
    }

    companion object {
        /** A language gains where the word is within this many points of its highest count. */
        const val NEAR = 30
        /** The highest number a language reaches. Set on the bench (design 7.22, "As built"). */
        const val LIMIT = 6
        /**
         * Before the first word of a sentence, numbers above this fall to it. Set on the bench (design
         * 7.22, "As built"): from 2, one word the old language lacks as a sentence's second word turned
         * the reading for a word.
         */
        const val START_FALL = 3
        /** How many apps are remembered. */
        const val APPS = 200

        private const val FIELD = "\t"
        private const val LINE = "\n"
        private const val NUMBER = " "
        private const val NONE = "-"
        private const val END = "."

        /** The keys in whose language the word is within [near] points of its highest count; empty if none has it. */
        fun commonIn(counts: Map<String, Int>, near: Int = NEAR): Set<String> {
            val highest = counts.values.maxOrNull() ?: return emptySet()
            if (highest < 0) return emptySet()
            return counts.filterValues { it >= 0 && highest - it <= near }.keys
        }
    }
}
