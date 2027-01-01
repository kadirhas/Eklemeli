package suffixchain.cli

import suffixchain.engine.FixRule
import suffixchain.engine.MarkedTwins
import suffixchain.engine.NextWords
import suffixchain.engine.SentenceLanguage
import suffixchain.engine.Sentences
import suffixchain.engine.TwinOrder
import java.util.Locale

/**
 * The keyboard's facts for the rule of design 7.31 and 7.34 on the PC: the Swedish list, table
 * and order list that ship, and every enabled language's count of a word as the reading of 7.22
 * asks it.
 *
 * @param swedish the Swedish main list, every word as it is spelled there with its count
 * @param table the Swedish table of word pairs
 * @param counts how common a word is in each enabled language, Swedish among them, as
 *     [LanguageReport.counts] answers; a language that lacks the word is left out
 * @param others the enabled languages beside Swedish
 * @param order the order list of 7.34, for letters that are a word nowhere
 */
class TwinBench(
    private val swedish: Map<String, Int>, private val table: NextWords, private val counts: (String) -> Map<String, Int>,
    private val others: List<String>, private val rule: FixRule = FixRule.KEYBOARD.withMarkedTwins().withTwinsOfNoWord(),
    val order: TwinOrder = TwinOrder.NONE,
) {
    private val clearly = HashMap<String, Boolean>()
    private val answers = HashMap<String, Any>()

    /** The Swedish list in small letters, each word with its highest count; words the list counts 0 are left out, as the rule leaves them. */
    val small: Map<String, Int> = HashMap<String, Int>().also { found ->
        for ((word, count) in swedish) if (count > 0) found.merge(word.lowercase(SWEDISH), count, ::maxOf)
    }

    /** For a plain spelling the list words that have a marked letter where it has an `a`. */
    val marked: Map<String, List<String>> = small.keys.filter { word -> word.any { it in MarkedTwins.MARKED } }.groupBy(::plain)

    fun facts(before: String?, sentenceIsSwedish: Boolean, lacking: String = MarkedTwins.MARKED, corrector: String? = null) = MarkedTwins.Facts(
        lacking = lacking, before = before, sentenceIsSwedish = sentenceIsSwedish,
        count = { swedish[it] ?: -1 },
        weight = { word, next -> table.weight(word, next) },
        otherCount = ::otherCount,
        clearlySwedish = { word -> clearly.getOrPut(word) { SentenceLanguage.commonIn(counts(word)) == setOf(MarkedTwins.LANGUAGE) } },
        corrector = corrector, order = order::of,
    )

    private fun otherCount(word: String): Int = counts(word).let { found -> others.maxOfOrNull { found[it] ?: -1 } ?: -1 }

    /**
     * The rule's answer for [typed] behind [before], on a keyboard without a key for either letter.
     * [corrector]: the keyboard's own correction that the space is about to write (design 7.34);
     * null where there is none, as at every key before the last and on text that has no corrector.
     */
    fun ask(typed: String, before: String?, sentenceIsSwedish: Boolean, corrector: String? = null): MarkedTwins.Answer? {
        // Outside a Swedish sentence nearly every question ends at the word before: no need to keep those.
        if (corrector == null && !sentenceIsSwedish && (before == null || before == Sentences.START)) return null
        if (typed.none { it == MarkedTwins.PLAIN || it == 'A' }) return null
        if (answers.size > MOST_KEPT) answers.clear()
        val key = "$before\u0000$typed\u0000$sentenceIsSwedish\u0000${corrector ?: ""}"
        val found = answers.getOrPut(key) { MarkedTwins.ask(typed, rule, facts(before, sentenceIsSwedish, corrector = corrector)) ?: NONE }
        return found as? MarkedTwins.Answer
    }

    /** [plain], in small letters, is a word of no enabled language: what the rule of 7.34 is about, and what 7.31 leaves alone. */
    fun isWordNowhere(plain: String): Boolean = plain !in small && otherCount(plain) < 0

    /**
     * The model of the keyboard's own corrector on public text (design 7.34): for plain letters
     * the marked spelling that the Swedish list counts highest, the first by spelling among
     * equals; null where the list has none.
     */
    fun corrector(plain: String): String? = marked[plain]?.let { twins -> twins.sortedWith(compareByDescending<String> { small.getValue(it) }.thenBy { it }).first() }

    /** The table has [next] behind [before] as a kept pair, one that its limit per word cut away (design 7.34). */
    fun isKept(before: String, next: String): Boolean = table.isKept(before, next)

    companion object {
        val SWEDISH: Locale = Locale.forLanguageTag(MarkedTwins.LANGUAGE)
        private val NONE = Any()
        private const val MOST_KEPT = 3_000_000

        /** [word] with every marked letter as the `a` that is typed for it. */
        fun plain(word: String): String = if (word.none { it in MarkedTwins.MARKED }) word else
            String(CharArray(word.length) { if (word[it] in MarkedTwins.MARKED) MarkedTwins.PLAIN else word[it] })
    }
}

/**
 * The report of design 7.31: what the rule for marked twins would write on public text typed
 * with a plain `a`, on text of other languages, and on the words of recordings. Counts only;
 * the words it names come from the public text.
 */
object TwinReport {
    /**
     * Swedish text, every word typed as its plain spelling, the sentence taken as read as Swedish.
     *
     * @param choices words with a choice to make: a word of the list whose plain spelling has two or more spellings in the list
     * @param today of them, marked words whose plain spelling is itself a list word: left plain by a keyboard without the rule
     * @param missed a marked word the rule leaves plain, or is not asked about while its plain spelling is a list word; [changed] a right plain word it writes as a twin; [wrongTwin] a marked word written as another twin
     * @param unlistedChanged a plain word the Swedish list lacks that the rule writes as a twin
     * @param toCorrector of [choices], plain letters that are a word of no enabled language: the keyboard's own corrector decides
     * @param narrowRight of [choices], written right with the reading taken as not Swedish (behind a clearly Swedish word alone); [narrowWrong] written wrong there
     * @param offersAtWord complete words for which the bar shows a twin that the space will not write
     * @param keys every letter of every word; [offersAtKey] those behind which the bar shows such an offer
     * @param spellings for a plain spelling with a choice: how often it stood, how often wrong today, how often wrong under the rule
     * @param noWord design 7.34: marked words whose plain letters are a word of no enabled language and have two or more
     *     marked spellings in the list; [noWordToday] those that the corrector's model ([TwinBench.corrector]) writes as
     *     another spelling; [noWordWrong] those written as another spelling where the rule chooses behind that model
     * @param noWordSpellings for such plain letters: how often they stood, wrong under the model of today, wrong under the rule
     * @param keptDecided as `the word before, the plain letters -> the twin`: how often a pair that the table kept
     *     beside its 100 a word decided, and decided right
     */
    class SwedishRows(
        val words: Long, val choices: Long, val today: Long, val missed: Long, val changed: Long, val wrongTwin: Long,
        val unlistedChanged: Long, val toCorrector: Long, val narrowRight: Long, val narrowWrong: Long,
        val offersAtWord: Long, val keys: Long, val offersAtKey: Long, val spellings: Map<String, LongArray>,
        val noWord: Long = 0, val noWordToday: Long = 0, val noWordWrong: Long = 0, val noWordSpellings: Map<String, LongArray> = emptyMap(),
        val keptDecided: Map<String, Long> = emptyMap(),
    ) {
        val wrong: Long get() = missed + changed + wrongTwin
    }

    fun swedish(sentences: Sequence<List<String>>, bench: TwinBench): SwedishRows {
        var words = 0L; var choices = 0L; var today = 0L; var missed = 0L; var changed = 0L; var wrongTwin = 0L
        var unlisted = 0L; var toCorrector = 0L; var narrowRight = 0L; var narrowWrong = 0L
        var offersAtWord = 0L; var keys = 0L; var offersAtKey = 0L
        var noWord = 0L; var noWordToday = 0L; var noWordWrong = 0L
        val spellings = HashMap<String, LongArray>()
        val noWordSpellings = HashMap<String, LongArray>()
        val keptDecided = HashMap<String, Long>()
        fun keptPair(answer: MarkedTwins.Answer, before: String, plain: String, word: String) {
            if (answer.step == MarkedTwins.Step.PAIR && answer.writes == word && bench.isKept(before, word)) keptDecided.merge("$before $plain -> $word", 1L, Long::plus)
        }
        for (sentence in sentences) {
            var before: String = Sentences.START
            for (written in sentence) {
                val word = written.lowercase(TwinBench.SWEDISH)
                words++
                if (!word.all { it.isLetter() }) {
                    before = word
                    continue
                }
                val plain = TwinBench.plain(word)
                val isMarked = plain != word
                val twins = bench.marked[plain]
                val plainListed = plain in bench.small
                // the bar at every key, and the word itself
                var answer: MarkedTwins.Answer? = null
                for (length in 1..plain.length) {
                    keys++
                    if (length < MarkedTwins.SHORTEST) continue
                    answer = bench.ask(if (length == plain.length) plain else plain.substring(0, length), before, true)
                    if (answer?.offer != null) {
                        offersAtKey++
                        if (length == plain.length) offersAtWord++
                    }
                }
                val choice = twins != null && word in bench.small && twins.size + (if (plainListed) 1 else 0) >= 2
                if (choice) {
                    choices++
                    val counted = spellings.getOrPut(plain) { LongArray(3) }
                    counted[0]++
                    if (isMarked && plainListed) {
                        today++
                        counted[1]++
                    }
                    if (answer == null) {
                        // The rule was not asked or has no twin (a lone letter, a twin the list has with a capital only).
                        // Plain letters that are a list word stay as they are: a marked word is then left plain.
                        if (isMarked && plainListed) {
                            missed++
                            counted[2]++
                        } else if (isMarked) {
                            toCorrector++
                        }
                    } else {
                        val result = answer.writes ?: plain
                        keptPair(answer, before, plain, word)
                        if (result != word) {
                            counted[2]++
                            when {
                                !isMarked -> changed++
                                result == plain -> missed++
                                else -> wrongTwin++
                            }
                        }
                        bench.ask(plain, before, false)?.writes?.let { if (it == word) narrowRight++ else narrowWrong++ }
                    }
                } else if (!isMarked && word !in bench.small && answer?.writes != null) {
                    unlisted++
                }
                // Letters that are a word nowhere with two or more twins (design 7.34): the corrector's model writes
                // one of them, and the rule chooses behind it. The other twin then stands on the bar.
                if (choice && isMarked && twins!!.size >= 2 && bench.isWordNowhere(plain)) {
                    val model = bench.corrector(plain)!!
                    val chosen = bench.ask(plain, before, true, model)
                    val counted = noWordSpellings.getOrPut(plain) { LongArray(3) }
                    noWord++
                    counted[0]++
                    if (model != word) {
                        noWordToday++
                        counted[1]++
                    }
                    if ((chosen?.writes ?: model) != word) {
                        noWordWrong++
                        counted[2]++
                    }
                    if (chosen != null) {
                        keptPair(chosen, before, plain, word)
                        offersAtWord++
                        offersAtKey++
                    }
                }
                before = word
            }
        }
        return SwedishRows(
            words, choices, today, missed, changed, wrongTwin, unlisted, toCorrector, narrowRight, narrowWrong, offersAtWord, keys, offersAtKey, spellings,
            noWord, noWordToday, noWordWrong, noWordSpellings, keptDecided,
        )
    }

    /**
     * Text of another language, typed as it is written, the sentence taken as not read as Swedish.
     *
     * @param changed words the space would write as a twin
     * @param wordsWithTwinOnBar words at one of whose keys the bar shows a twin, written or offered
     * @param examples the changed words with the word before them, as `before typed -> twin`, each with how often
     */
    class OtherRows(val words: Long, val changed: Long, val wordsWithTwinOnBar: Long, val examples: Map<String, Long>)

    fun other(sentences: Sequence<List<String>>, bench: TwinBench): OtherRows {
        var words = 0L; var changed = 0L; var onBar = 0L
        val examples = HashMap<String, Long>()
        for (sentence in sentences) {
            var before: String = Sentences.START
            for (word in sentence) {
                words++
                var shown = false
                for (length in MarkedTwins.SHORTEST..word.length) {
                    val answer = bench.ask(if (length == word.length) word else word.substring(0, length), before, false) ?: continue
                    if (answer.writes != null || answer.offer != null) shown = true
                    if (length == word.length && answer.writes != null) {
                        changed++
                        examples.merge("$before $word -> ${answer.writes}".lowercase(Locale.ROOT), 1L, Long::plus)
                    }
                }
                if (shown) onBar++
                before = word
            }
        }
        return OtherRows(words, changed, onBar, examples)
    }

    /**
     * The cases of design 7.34 in recordings: `word` lines where the phone's own corrector wrote
     * a twin of letters that are a word nowhere and have two or more.
     *
     * @param found the cases; [firstInOrder] those for which the rule writes the spelling that stands first in the order list
     * @param changed the rule writes another twin than the corrector wrote
     * @param ended of [changed]: the word was taken back and the rule's twin is what stood there in the end
     * @param kept of [changed]: the word stood as the corrector wrote it, and the rule would change a kept word
     * @param cursor of [changed]: the word stood, and the cursor was put into it later: what became of it cannot be followed
     * @param other of [changed]: the word was taken back and something else stood there in the end, or nothing can be told
     */
    class Cases(val found: Int, val firstInOrder: Int, val changed: Int, val ended: Int, val kept: Int, val cursor: Int, val other: Int)

    private class CaseCount {
        var found = 0; var firstInOrder = 0; var changed = 0; var ended = 0; var kept = 0; var cursor = 0; var other = 0
        fun rows() = Cases(found, firstInOrder, changed, ended, kept, cursor, other)
    }

    /**
     * The words of recordings. The rule runs with the reading the keyboard had: the recorded
     * language where the file has it; else not Swedish where the sentence was read as the pack's
     * language, and hindsight for the rest.
     *
     * What stood there in the end, for a word that was taken back: the next word of the same stay
     * that was kept, typed or tapped, past words that were taken back themselves (a correction
     * that comes again is taken back again).
     *
     * @param keptOther kept words that hindsight takes as Turkish or English; [changedOther] those the rule would write as another word
     * @param swedishWords kept words that hindsight takes as Swedish
     * @param written words of Swedish sentences, kept or not, that the rule of 7.31 would write as a twin
     * @param endedWithTwin of [written], those where that twin is what stood there in the end
     * @param keptPlainChanged of [written], kept words that stood there as another word than the twin
     * @param cases the cases of 7.34, in sentences of every language; [named] those of the plain letters that were asked for
     */
    class RecordingRows(
        val keptOther: Int, val changedOther: Int, val swedishWords: Int, val written: Int, val endedWithTwin: Int, val keptPlainChanged: Int,
        val cases: Cases, val named: Cases?,
    )

    /**
     * @param words the words of the recordings in their order, with the tapped ones ([WrittenWord.tapped]) if they are to be followed
     * @param truth hindsight's language for every word of [words] that is not a tapped one, in their order
     * @param case plain letters, in small letters, whose cases are counted on their own as well
     */
    fun recordings(words: List<WrittenWord>, truth: List<String?>, bench: TwinBench, case: String? = null): RecordingRows {
        var keptOther = 0; var changedOther = 0; var swedishWords = 0; var written = 0; var ended = 0; var keptPlain = 0
        val all = CaseCount()
        val named = if (case == null) null else CaseCount()
        val lines = words.indices.filter { !words[it].tapped }
        require(truth.size == lines.size) { "hindsight for ${truth.size} words, word lines ${lines.size}" }
        fun stoodAfter(index: Int): String? {
            for (at in index + 1 until words.size) {
                if (words[at].stay != words[index].stay) return null
                if (words[at].kept) return words[at].written
            }
            return null
        }
        for ((place, index) in lines.withIndex()) {
            val word = words[index]
            val next = lines.getOrNull(place + 1)?.let { words[it] }?.takeIf { it.stay == word.stay && it.kept }
            val hindsight = truth[place] ?: next?.let { truth[place + 1] }
            val readAsSwedish = when {
                word.recordedLanguage != null -> word.recordedLanguage == MarkedTwins.LANGUAGE
                word.readAsPack == true -> false
                else -> hindsight == MarkedTwins.LANGUAGE
            }
            val twin = if (word.typed.isEmpty()) null else bench.ask(word.typed, word.before, readAsSwedish)?.writes
            val stood = if (word.kept) word.written else stoodAfter(index)
            // the phone's corrector wrote the word: did it write a twin that the rule chooses among?
            var caseChanged = false
            val chosen = if (word.by != HELIBOARD || word.typed.isEmpty()) null else
                bench.ask(word.typed, word.before, readAsSwedish, word.written)?.takeIf { it.place == MarkedTwins.Place.CORRECTOR }?.writes
            if (chosen != null) {
                val plain = word.typed.lowercase(TwinBench.SWEDISH)
                for (count in listOfNotNull(all, named?.takeIf { plain == case })) {
                    count.found++
                    if (bench.order.of(plain).firstOrNull() == chosen) count.firstInOrder++
                    if (chosen.equals(word.written, ignoreCase = true)) continue
                    count.changed++
                    when {
                        !word.kept && stood != null && stood.equals(chosen, ignoreCase = true) -> count.ended++
                        !word.kept -> count.other++
                        word.cursorInside -> count.cursor++
                        else -> count.kept++
                    }
                }
                caseChanged = !chosen.equals(word.written, ignoreCase = true)
            }
            if (hindsight == MarkedTwins.LANGUAGE) {
                if (word.kept) swedishWords++
                if (twin == null) continue
                written++
                if (stood != null && stood.equals(twin, ignoreCase = true)) ended++ else if (word.kept) keptPlain++
            } else if (word.kept && hindsight != null) {
                keptOther++
                if ((twin != null && !twin.equals(word.written, ignoreCase = true)) || caseChanged) changedOther++
            }
        }
        return RecordingRows(keptOther, changedOther, swedishWords, written, ended, keptPlain, all.rows(), named?.rows())
    }

    /** The `by` of a `word` line that the keyboard's own corrector decided. */
    private const val HELIBOARD = "heliboard"

    /** [count] per 1,000 of [of], with two decimals. */
    fun perThousand(count: Long, of: Long): String = if (of == 0L) "-" else String.format(Locale.ROOT, "%.2f", 1000.0 * count / of)

    /** "met" or "NOT met", for a line of the proof. */
    fun met(holds: Boolean): String = if (holds) "met" else "NOT met"
}
