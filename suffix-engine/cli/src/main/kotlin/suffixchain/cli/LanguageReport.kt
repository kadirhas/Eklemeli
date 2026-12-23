package suffixchain.cli

import suffixchain.engine.PackScale
import suffixchain.engine.SentenceLanguage
import java.io.PrintStream
import java.util.Locale

/**
 * One way to read the sentence's language, for a row of the report.
 *
 * @param near a language gains where the word is within this many points of its highest count
 * @param limit the highest number a language reaches
 * @param startFall before the first word of a sentence numbers above this fall to it; null: no fall
 * @param perApp each app keeps its own numbers
 */
class LanguageSetting(
    val near: Int = SentenceLanguage.NEAR, val limit: Int = SentenceLanguage.LIMIT, val startFall: Int? = SentenceLanguage.START_FALL, val perApp: Boolean = true,
) {
    val name: String = "within $near points, up to $limit, " +
        (if (startFall != null) "a sentence starts with at most $startFall" else "no fall at the start of a sentence") +
        (if (perApp) "" else ", one memory for all apps")
}

/**
 * The report of design 7.22: the reading of the sentence's language (`SentenceLanguage`, the class
 * the keyboard runs) over the written words of recordings, against the reading that was recorded
 * and against hindsight. It prints counts only.
 */
object LanguageReport {
    const val ALL = "all"
    const val FIRST_FOUR = "first four words of a stay"
    const val LATER = "later words"

    /** The language whose small `i` and `im` the report counts. */
    const val ENGLISH = "en"
    val SMALL_FORMS = listOf("i", "im")

    /** Which of [SMALL_FORMS] was typed: `i` only as a small letter, `im` also with a capital of either layout. */
    private fun smallForm(typed: String): String? = when {
        typed == "i" -> "i"
        typed.length == 2 && typed[0] in "iIİı" && typed[1] in "mM" -> "im"
        else -> null
    }

    /**
     * How common [word] is in each language, as the keyboard asks: a language's key to its count,
     * without the languages that lack the word. For a language of [lists] the count of its main
     * dictionary for the word as written, in small letters by the language's rules, or with a
     * first capital, whichever is highest. For [packLanguage] the pack's count through
     * [PackScale]; its list in [lists] is not asked for a count.
     *
     * @param packCount how often the pack counts a word, 0 if it has none of it
     * @param top the count of the pack's most common word
     * @param packKnows the language knows the word though the pack counts none of it
     */
    fun counts(
        word: String, lists: Map<String, Map<String, Int>>, packLanguage: String, packCount: (String) -> Long, top: Long, packKnows: (String) -> Boolean,
    ): Map<String, Int> {
        val found = LinkedHashMap<String, Int>()
        for ((language, list) in lists) {
            if (language == packLanguage) continue
            spellings(word, language).mapNotNull(list::get).maxOrNull()?.let { found[language] = it }
        }
        val own = PackScale.of(packCount(word), top, packKnows(word))
        if (own >= 0) found[packLanguage] = own
        return found
    }

    /** The word as written, in small letters by the language's rules, and with a first capital. */
    fun spellings(word: String, language: String): List<String> {
        val locale = Locale.forLanguageTag(language)
        val small = word.lowercase(locale)
        return listOf(word, small, small.replaceFirstChar { it.titlecase(locale) }).distinct()
    }

    /**
     * The language every kept word was written in, with hindsight (design 7.22, "Hindsight on the
     * bench"): the word, the two kept words before and the two after, inside the same stay; each
     * word's counts are added up per language, and the highest sum has it. On a tie the language
     * of the kept word before if it is among the highest, else the first of them in [order].
     * Null for words that are not kept.
     */
    fun hindsight(words: List<WrittenWord>, counts: (String) -> Map<String, Int>, order: List<String>): List<String?> {
        val result = arrayOfNulls<String>(words.size)
        val kept = words.indices.filter { words[it].kept }
        kept.forEachIndexed { place, index ->
            val stay = words[index].stay
            val sums = IntArray(order.size)
            for (near in place - 2..place + 2) {
                val other = kept.getOrNull(near)?.takeIf { words[it].stay == stay } ?: continue
                val found = counts(words[other].written)
                order.forEachIndexed { at, language -> sums[at] += (found[language] ?: 0).coerceAtLeast(0) }
            }
            val top = sums.max()
            val highest = order.filterIndexed { at, _ -> sums[at] == top }
            val before = kept.getOrNull(place - 1)?.takeIf { words[it].stay == stay }?.let { result[it] }
            result[index] = if (highest.size > 1 && before in highest) before else highest.first()
        }
        return result.toList()
    }

    /**
     * @param group [ALL], a language (the words hindsight gives it), [FIRST_FOUR] or [LATER]
     * @param kept kept words of the group
     * @param words those of them with a recorded reading: what the two counts of wrong words are of
     * @param wrongToday the recorded reading "the pack's language or not" disagrees with hindsight
     * @param wrongNew the same for the language the rule had when the word was typed
     * @param rightOfThree of [kept]: the rule had the word's own language
     */
    class Row(val setting: String, val group: String, val kept: Int, val words: Int, val wrongToday: Int, val wrongNew: Int, val rightOfThree: Int)

    /** The `i` or `im` of English sentences that needs the keyboard's correction: how many were typed, and how many of them while the reading stood on English. */
    class Small(val typed: Int, val onEnglishByRule: Int, val withReading: Int, val notPackToday: Int)

    /** @param words kept words with a recorded language of all the keyboard's and a hindsight language, [agree] of them the same */
    class Recorded(val words: Int, val agree: Int)

    /**
     * How often the language the keyboard itself recorded for a word (a file since 0.16.0) is the
     * hindsight language: the same count as [Row.rightOfThree], from the phone and not from this
     * bench's own run of the rule.
     */
    fun recorded(words: List<WrittenWord>, truth: List<String?>, half: Int?): Recorded {
        var both = 0
        var agree = 0
        words.forEachIndexed { index, word ->
            val language = truth[index]
            val read = word.recordedLanguage
            if (!word.kept || language == null || read == null || (half != null && word.stay % 2 != half)) return@forEachIndexed
            both++
            if (read == language) agree++
        }
        return Recorded(both, agree)
    }

    private class Counter {
        var kept = 0; var words = 0; var wrongToday = 0; var wrongNew = 0; var rightOfThree = 0
    }

    /**
     * Runs the reading once per setting over every word in its order, the words taken back too,
     * and counts the kept ones.
     *
     * @param truth the hindsight language of every word, null for words that are not kept
     * @param half count only the words of even (0) or odd (1) stays; the reading still runs over all
     */
    fun rows(
        words: List<WrittenWord>, truth: List<String?>, counts: (String) -> Map<String, Int>, order: List<String>, packLanguage: String,
        settings: List<LanguageSetting>, half: Int?,
    ): List<Row> {
        val place = IntArray(words.size)
        var stay = Int.MIN_VALUE
        var seen = 0
        words.forEachIndexed { index, word ->
            if (word.stay != stay) { stay = word.stay; seen = 0 }
            place[index] = seen
            if (word.kept) seen++
        }
        val groups = listOf(ALL) + order + listOf(FIRST_FOUR, LATER)
        return settings.flatMap { setting ->
            val counters = groups.associateWith { Counter() }
            run(words, counts, order, setting) { index, word, under ->
                val language = truth[index]
                if (!word.kept || language == null || (half != null && word.stay % 2 != half)) return@run
                for (group in listOf(ALL, language, if (place[index] < 4) FIRST_FOUR else LATER)) {
                    val counter = counters[group] ?: continue
                    counter.kept++
                    if (under == language) counter.rightOfThree++
                    val read = word.readAsPack ?: continue
                    counter.words++
                    if (read != (language == packLanguage)) counter.wrongToday++
                    if ((under == packLanguage) != (language == packLanguage)) counter.wrongNew++
                }
            }
            groups.map { group -> counters.getValue(group).let { Row(setting.name, group, it.kept, it.words, it.wrongToday, it.wrongNew, it.rightOfThree) } }
        }
    }

    /**
     * The small `i` and the `im` that were typed in a sentence of English, kept or taken back. A
     * word that was taken back has the language of the kept word before it in its stay, else of
     * the next one. The keyboard's own correction is not replayed: the counts say how often it
     * could have written `I` and `I'm`, not how often it did.
     */
    fun small(
        words: List<WrittenWord>, truth: List<String?>, counts: (String) -> Map<String, Int>, order: List<String>, setting: LanguageSetting, half: Int?,
    ): Map<String, Small> {
        val sentence = arrayOfNulls<String>(words.size)
        for (index in words.indices) {
            sentence[index] = truth[index] ?: sentence.getOrNull(index - 1)?.takeIf { words[index - 1].stay == words[index].stay }
        }
        for (index in words.indices.reversed()) {
            if (sentence[index] == null) sentence[index] = sentence.getOrNull(index + 1)?.takeIf { words[index + 1].stay == words[index].stay }
        }
        val found = SMALL_FORMS.associateWith { IntArray(4) }
        run(words, counts, order, setting) { index, word, under ->
            val numbers = found[smallForm(word.typed)] ?: return@run
            if (sentence[index] != ENGLISH || (half != null && word.stay % 2 != half)) return@run
            numbers[0]++
            if (under == ENGLISH) numbers[1]++
            val read = word.readAsPack ?: return@run
            numbers[2]++
            if (!read) numbers[3]++
        }
        return found.mapValues { (_, numbers) -> Small(numbers[0], numbers[1], numbers[2], numbers[3]) }
    }

    /** Calls [typed] for every word with the language the reading had when it was typed, then counts the word. */
    private fun run(
        words: List<WrittenWord>, counts: (String) -> Map<String, Int>, order: List<String>, setting: LanguageSetting,
        typed: (index: Int, word: WrittenWord, under: String) -> Unit,
    ) {
        val reading = SentenceLanguage(order, setting.near, setting.limit, setting.startFall)
        var stay = Int.MIN_VALUE
        words.forEachIndexed { index, word ->
            if (word.stay != stay) {
                stay = word.stay
                if (setting.perApp) reading.enter(word.app)
            }
            typed(index, word, reading.language)
            reading.written(counts(word.written), word.startsSentence)
        }
    }

    /** The rows as a table per setting, and the gate of design 7.22 for the first setting. */
    fun print(rows: List<Row>, out: PrintStream) {
        val settings = rows.map { it.setting }.distinct()
        val width = rows.maxOf { it.group.length }
        for (setting in settings) {
            out.println()
            out.println("== $setting")
            for (row in rows.filter { it.setting == setting }) {
                out.println(
                    "  %-${width}s kept %5d | with a recorded reading %5d | wrong today %4d (%s) | wrong by the rule %4d (%s) | the right one of the languages %5d of %5d (%s)".format(
                        Locale.ROOT, row.group, row.kept, row.words, row.wrongToday, share(row.wrongToday, row.words), row.wrongNew, share(row.wrongNew, row.words),
                        row.rightOfThree, row.kept, share(row.rightOfThree, row.kept),
                    ),
                )
            }
        }
        val main = rows.filter { it.setting == settings.first() }
        val all = main.single { it.group == ALL }
        // the pack's language is the first of the languages: the row behind "all"
        val pack = main[1]
        val conditions = listOf(
            "words read wrong: ${all.wrongNew} against at most half of today's ${all.wrongToday}" to (2 * all.wrongNew <= all.wrongToday),
            "words of the pack's language read as another: ${pack.wrongNew} against today's ${pack.wrongToday}" to (pack.wrongNew <= pack.wrongToday),
        )
        out.println()
        out.println("gate, for \"${settings.first()}\" on the words counted here: " + if (conditions.all { it.second }) "met" else "NOT MET")
        for ((text, met) in conditions) out.println("  $text: ${if (met) "holds" else "NOT MET"}")
    }

    fun share(part: Int, whole: Int): String = if (whole == 0) "-" else "%.1f%%".format(Locale.ROOT, 100.0 * part / whole)
}
