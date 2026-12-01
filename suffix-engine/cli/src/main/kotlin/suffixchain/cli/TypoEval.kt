package suffixchain.cli

import suffixchain.engine.FixRule
import suffixchain.engine.LetterSwaps
import suffixchain.engine.PersonalEngine
import suffixchain.engine.SuffixEngine
import java.util.Locale
import kotlin.random.Random

/**
 * Puts one wrong letter into every held-back word and reports what the bar and the space
 * make of it. Every number is a share of occurrences: each test word counts as often as it
 * occurs. The engine runs as in a Turkish sentence, with an empty personal table and no other
 * language.
 */
class TypoEval(
    private val engine: SuffixEngine,
    private val swaps: LetterSwaps,
    private val testWords: List<Pair<String, Long>>,
) {
    private val personal = PersonalEngine(engine, slots = SLOTS)

    private fun ask(typed: String) = personal.suggest(typed, true, { false }, swaps)

    /** [word] with one letter replaced by one of its neighbours, the same for every run, and its position; null if no letter of it has a neighbour. */
    fun typoOf(word: String): Pair<String, Int>? {
        val positions = word.indices.filter { swaps.of(word[it]).isNotEmpty() }
        if (positions.isEmpty()) return null
        val random = Random(word.hashCode().toLong() * 31 + SEED)
        val at = positions[random.nextInt(positions.size)]
        val choices = swaps.of(word[at])
        val letters = word.toCharArray()
        letters[at] = choices[random.nextInt(choices.length)]
        return String(letters) to at
    }

    /** When the space writes a fix: see [PersonalEngine.Answer.clearFix]. */
    data class Setting(val margin: Double, val tail: Int, val leaveWordPlusLetter: Boolean = false)

    /** The fix the space writes for [typed] under [setting]. */
    private fun fixAt(setting: Setting, typed: String, answer: PersonalEngine.Answer) =
        if (setting.leaveWordPlusLetter && engine.wordCount(typed.dropLast(1)) > 0) null else answer.clearFix(FixRule(margin = setting.margin, tail = setting.tail))

    /**
     * @param unknownWords correctly written words the pack does not have, with their counts, for
     *     the risk that the space changes such a word; empty: the test words the pack lacks
     */
    fun report(settings: List<Setting>, unknownWords: List<Pair<String, Long>> = emptyList()): String {
        val all = testWords.sumOf { it.second }
        var noTypo = 0L
        var inScope = 0L
        var undetectable = 0L
        var undetectableWords = 0L
        var onTrack = 0L
        var wholeInBar = 0L
        val right = LongArray(settings.size)
        val wrong = LongArray(settings.size)
        var outside = 0L
        val changed = LongArray(settings.size)
        val changedExamples = ArrayList<String>()
        val byLength = LongArray(LENGTHS.size)
        val changedByLength = LongArray(LENGTHS.size)
        val wrongExamples = HashMap<String, Pair<String, Long>>()
        val typos = ArrayList<String>()
        val testWordsTheyLack = testWords.filter { !engine.knows(it.first) }
        for ((word, count) in unknownWords.ifEmpty { testWordsTheyLack }) {
            if (word.length < SHORTEST || engine.normalized(word) != word || engine.knows(word)) continue
            // Written correctly, but the pack does not know it: would the space change it?
            outside += count
            val answer = ask(word)
            settings.forEachIndexed { i, it -> if (fixAt(it, word, answer) != null) changed[i] += count }
            val bucket = LENGTHS.indexOfFirst { word.length in it }
            byLength[bucket] += count
            answer.clearFix()?.let {
                changedExamples.add("$word → ${it.text}")
                changedByLength[bucket] += count
            }
        }

        for ((word, count) in testWords) {
            if (word.length < SHORTEST || engine.normalized(word) != word || engine.wordCount(word) == 0L) continue
            val typoAt = typoOf(word)
            if (typoAt == null) {
                noTypo += count
                continue
            }
            val (typo, at) = typoAt
            inScope += count
            if (engine.knows(typo) || personal.suggest(typo, true, { false }).source != PersonalEngine.Source.NONE) {
                undetectable += count
                if (engine.wordCount(typo) > 0) undetectableWords += count
                continue
            }
            typos.add(typo)
            val prefix = typo.substring(0, minOf(typo.length, maxOf(SHORTEST, at + 1)))
            if (ask(prefix).suggestions.take(SLOTS).any { it.text == word || word.startsWith(it.text) }) onTrack += count
            val answer = ask(typo)
            if (answer.suggestions.take(SLOTS).any { it.text == word }) wholeInBar += count
            settings.forEachIndexed { i, setting ->
                val fix = fixAt(setting, typo, answer) ?: return@forEachIndexed
                if (fix.text == word) right[i] += count else wrong[i] += count
            }
            answer.clearFix()?.let { if (it.text != word) wrongExamples["$typo → ${it.text}, meant $word"] = word to count }
        }
        val detectable = inScope - undetectable

        val out = StringBuilder()
        fun line(text: String = "") = out.append(text).append('\n')
        line("Unit: occurrences of the held-back test words; each word counts as often as it occurs.")
        line("One wrong letter per word: a random letter replaced by a random neighbouring key on the Turkish Q")
        line("layout, the same every run. Turkish sentence, empty personal table, no other language.")
        line()
        line("all test words: $all occurrences")
        line("in scope: $inScope occurrences (${share(inScope, all)} of all): words of at least $SHORTEST letters that the pack has as a complete word")
        if (noTypo > 0) line("left out: $noTypo occurrences of such words with no letter on the layout")
        line()
        line("1. Not looked at: ${share(undetectable, inScope)} of the scope. The wrong letter gives letters the engine knows, so it")
        line("   does not look for a fix: another complete word of the pack (${share(undetectableWords, inScope)} of the scope, which no")
        line("   keyboard can tell from intent), or only the start of one (${share(undetectable - undetectableWords, inScope)}). Everything below")
        line("   is a share of the rest: $detectable occurrences.")
        line("2. Right after the wrong letter (the letters up to it, at least $SHORTEST), a slot holds the intended word")
        line("   or a form it starts with: ${share(onTrack, detectable)}")
        line("3. After the whole word, the intended word is in a slot: ${share(wholeInBar, detectable)}")
        line()
        val sample = if (unknownWords.isEmpty()) "test words" else "words given"
        val chosenSetting = "margin ${f(FixRule.ONE_LETTER.margin, 1)}, tail ${FixRule.ONE_LETTER.tail}"
        line("4. At the space. Margin: how far ahead of the next fix a fix must be. Tail: the space leaves a word")
        line("   whose letters part from every known word only in its last this many letters. The last column is")
        line("   the risk: $sample of at least $SHORTEST letters that the pack does not have, written correctly")
        line("   ($outside occurrences), and the share of them the space would change.")
        line()
        line("   Word + letter: the space leaves a word that is a complete word of the pack plus one letter.")
        line()
        line("| margin | tail | word + letter | fixed right | fixed wrong | left as typed | correct unknown words changed |")
        line("|---|---|---|---|---|---|---|")
        settings.forEachIndexed { i, it ->
            line("| ${f(it.margin, 1)} | ${it.tail} | ${if (it.leaveWordPlusLetter) "left" else "fixed"} | ${share(right[i], detectable)} | ${share(wrong[i], detectable)} | " +
                "${share(detectable - right[i] - wrong[i], detectable)} | ${share(changed[i], outside)} |")
        }
        line()
        line("   The risk is an estimate: some of the words given are typos themselves, and in the keyboard HeliBoard's")
        line("   Turkish dictionary and the user's own words protect some; but a user's own unknown words (names,")
        line("   brands) are often short, and short words are changed more often. By length, at $chosenSetting:")
        line()
        line("| length | occurrences | changed |")
        line("|---|---|---|")
        LENGTHS.forEachIndexed { i, range ->
            val name = if (range.last > 100) "${range.first}+ letters" else "${range.first}-${range.last} letters"
            line("| $name | ${byLength[i]} | ${share(changedByLength[i], byLength[i])} |")
        }
        line()
        line()
        line("   Most frequent wrong fixes at $chosenSetting:")
        for (example in wrongExamples.entries.sortedByDescending { it.value.second }.take(EXAMPLES)) {
            line("   - ${example.key} (${example.value.second} occurrences)")
        }
        line()
        line("   Words given that are changed at $chosenSetting, picked at random:")
        for (example in changedExamples.shuffled(Random(SEED)).take(EXAMPLES * 2)) line("   - $example")
        line()
        val timed = if (typos.size <= TIMED) typos else typos.filterIndexed { i, _ -> i % (typos.size / TIMED + 1) == 0 }
        val (mean, slowest, where) = timings(timed)
        line("5. Time per suggestion on the whole wrong words (${timed.size} words, fastest of 3 runs each):")
        line("   mean ${f(mean * 1000, 1)} µs, slowest ${f(slowest, 2)} ms at '$where'")
        return out.toString()
    }

    /** Mean and slowest time of one answer, in milliseconds, the fastest of three runs, after one warm-up pass. */
    private fun timings(words: List<String>): Triple<Double, Double, String> {
        if (words.isEmpty()) return Triple(0.0, 0.0, "")
        for (word in words) ask(word)
        var total = 0.0
        var slowest = 0.0
        var where = ""
        for (word in words) {
            val millis = (1..3).minOf {
                val start = System.nanoTime()
                ask(word)
                (System.nanoTime() - start) / 1e6
            }
            total += millis
            if (millis > slowest) { slowest = millis; where = word }
        }
        return Triple(total / words.size, slowest, where)
    }

    private fun share(part: Long, whole: Long) = if (whole == 0L) "n/a" else "${f(100.0 * part / whole, 1)}%"

    private fun f(value: Double, digits: Int) = "%.${digits}f".format(Locale.ROOT, value)

    private companion object {
        const val SLOTS = 3
        const val SHORTEST = 3
        const val SEED = 20261130L
        const val EXAMPLES = 10
        const val TIMED = 50_000
        val LENGTHS = listOf(3..4, 5..6, 7..9, 10..1000)
    }
}
