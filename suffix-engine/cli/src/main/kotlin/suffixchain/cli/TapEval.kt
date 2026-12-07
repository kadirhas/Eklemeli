package suffixchain.cli

import suffixchain.engine.FixRule
import suffixchain.engine.PersonalEngine
import suffixchain.engine.SuffixEngine
import suffixchain.engine.TapModel
import java.util.Locale
import kotlin.random.Random

/**
 * Types the held-back words with a simulated [Finger] and reports what the space makes of
 * them, next to the rule of package 6 on the same taps. Every number is a share of
 * occurrences: each word counts as often as it occurs. The engine runs as in a Turkish
 * sentence, with an empty personal table and no other language, and always with the picture of
 * the keys at its default scatter: the keyboard does not know how the user's finger scatters.
 *
 * @param layout the keyboard the engine has the picture of; the fingers type on the same
 * @param plainLetters the letters a layout may lack, under the plain letter typed instead
 * @param baseRule the rule of [plainReport]
 */
class TapEval(
    private val engine: SuffixEngine,
    private val testWords: List<Pair<String, Long>>,
    val layout: Layout = Layout.TURKISH_Q,
    val plainLetters: Map<Char, String> = emptyMap(),
    val baseRule: FixRule = FixRule.TAPS,
) {
    private val personal = PersonalEngine(engine, slots = SLOTS)
    private val model = layout.tapModel(plainLetters = plainLetters, partners = if (layout === Layout.TURKISH_Q) TurkishQ.partners else emptyMap())
    private val inScope = testWords.filter { (word, _) -> word.length >= SHORTEST && engine.normalized(word) == word && engine.wordCount(word) > 0 }

    private fun askTaps(typed: Finger.Typed, rule: FixRule, letters: Int = typed.letters.length) =
        personal.suggest(typed.letters.substring(0, letters), true, { false }, model.reading(typed.taps, rule))

    private fun askTable(letters: String) = personal.suggest(letters, true, { false }, TurkishQ.swaps)

    /** What the typed letters are, when they are not the word aimed at. */
    private enum class Kind(val label: String) {
        NOTHING("begin nothing known"),
        START("begin a known word but are not one"),
        WORD("are another word"),
    }

    private fun kindOf(letters: String): Kind = when {
        engine.wordCount(letters) > 0 || engine.knows(letters) -> Kind.WORD
        engine.begins(letters) || personal.suggest(letters, true, { false }).source != PersonalEngine.Source.NONE -> Kind.START
        else -> Kind.NOTHING
    }

    private class Tally {
        var right = 0L
        var wrong = 0L
        var left = 0L
        val all: Long get() = right + wrong + left

        fun add(fix: String?, word: String, count: Long) {
            when (fix) {
                null -> left += count
                word -> right += count
                else -> wrong += count
            }
        }

        fun add(other: Tally) {
            right += other.right
            wrong += other.wrong
            left += other.left
        }
    }

    /**
     * Types [word] once for every [PER_DRAW] of its [count] occurrences, at most [MOST_DRAWS]
     * times, and shares the occurrences among the draws: one draw of a very frequent word
     * would put all of its occurrences on one side.
     */
    private inline fun eachDraw(word: String, count: Long, type: (attempt: Int) -> Finger.Typed?, block: (Finger.Typed, Long) -> Unit) {
        val draws = (count / PER_DRAW).coerceIn(1, MOST_DRAWS).toInt()
        for (draw in 0 until draws) {
            val typed = type(draw) ?: continue
            block(typed, count / draws + if (draw < count % draws) 1 else 0)
        }
    }

    private inline fun eachTyped(finger: Finger, word: String, count: Long, block: (Finger.Typed, Long) -> Unit) =
        eachDraw(word, count, { finger.type(word, it) }, block)

    /** As [eachTyped], but only draws in which every tap hits its key. */
    private inline fun eachClean(finger: Finger, word: String, count: Long, block: (Finger.Typed, Long) -> Unit) =
        eachDraw(word, count, { finger.typeCleanly(word, CLEAN_TRIES, MOST_DRAWS.toInt() + it * CLEAN_TRIES) }, block)

    /** Occurrences of the words in scope typed by [finger] with no, one, two, and three or more wrong letters. */
    fun wrongLetters(finger: Finger): LongArray {
        val counts = LongArray(4)
        for ((word, count) in inScope) eachTyped(finger, word, count) { typed, share -> counts[minOf(typed.wrong, 3)] += share }
        return counts
    }

    /**
     * @param fingers one section each; a finger with a shifted key gets the section for that case only
     * @param rules the rows of the table that compares rules, at the finger with the default scatter
     * @param unknownWords correctly written words the pack does not have, with their counts, for
     *     the risk that the space changes such a word
     * @param every the table of rules looks at every this-many-th word
     */
    fun report(fingers: List<Finger>, rules: List<FixRule>, unknownWords: List<Pair<String, Long>>, every: Int = 1): String {
        val unknown = unknownWords.filter { (word, _) -> word.length >= SHORTEST && engine.normalized(word) == word && !engine.knows(word) }
        val out = StringBuilder()
        fun line(text: String = "") = out.append(text).append('\n')
        line("Unit: occurrences of the held-back test words; each word counts as often as it occurs.")
        line("A simulated finger types every word: each tap is drawn around the middle of its key (Turkish Q")
        line("layout), round on the glass, and the key under the tap is the letter typed. The same every run.")
        line("A word is typed once for every $PER_DRAW of its occurrences, at most $MOST_DRAWS times.")
        line("Turkish sentence, empty personal table, no other language. The engine's picture of the keys")
        line("always has the default scatter (${f(TapModel.SPREAD, 2)} of a key width), whatever the finger's is.")
        line()
        line("all test words: ${testWords.sumOf { it.second }} occurrences")
        val scope = inScope.sumOf { it.second }
        line("in scope: $scope occurrences (${share(scope, testWords.sumOf { it.second })} of all): words of at least $SHORTEST letters that the pack has as a complete word")
        val noKey = inScope.filter { (word, _) -> word.any { it !in TurkishQ.centres } }.sumOf { it.second }
        if (noKey > 0) line("left out below: $noKey occurrences of words in scope with a letter that has no key on the layout")
        line("words the pack lacks, for the risk: ${unknown.size} words (${unknown.sumOf { it.second }} occurrences)")
        line()
        line("\"Package 6 rule\": one wrong letter, any neighbouring key, the place of the tap does not count.")
        line("\"Taps\": the engine's rule, ${label(FixRule.TAPS)}.")

        val plain = fingers.filter { it.shiftedLetters.isEmpty() }
        val middle = plain.firstOrNull { it.spreadAcross == TapModel.SPREAD } ?: plain.firstOrNull()
        for (finger in fingers) {
            line()
            line("Finger: ${finger.name}")
            line()
            if (finger.shiftedLetters.isEmpty()) section(finger, unknown, finger === middle, ::line) else shiftedSection(finger, ::line)
        }
        if (middle != null) {
            line()
            ruleTable(middle, rules, unknown, every, ::line)
        }
        return out.toString()
    }

    /**
     * For a layout that lacks letters of the pack's language: what the space makes of the words
     * each of [fingers] types on it, by how many taps fell on another key than the one aimed at,
     * under [baseRule]. A word comes out right if what stands after the space is the word with
     * its own letters, whatever was typed for it. And the risk: of [unknownWords], correct words
     * the pack lacks, typed with every tap on its key, how many the space changes.
     */
    fun plainReport(fingers: List<Finger>, unknownWords: List<Pair<String, Long>>): String {
        val unknown = unknownWords.filter { (word, _) -> word.length >= SHORTEST && engine.normalized(word) == word && !engine.knows(word) }
        val out = StringBuilder()
        fun line(text: String = "") = out.append(text).append('\n')
        /** What the space writes; a fix for typed letters that are a word is only offered. */
        fun written(typed: Finger.Typed): String? = askTaps(typed, baseRule).let { if (it.typedIsWord) null else it.clearFix()?.text }
        line("Unit: occurrences of the held-back test words; each word counts as often as it occurs.")
        line("A simulated finger types every word on the ${layout.name} layout: a letter the layout lacks on the key of its")
        line("plain letter, each tap drawn around the middle of its key, round on the glass; the key under the tap is")
        line("the letter typed. The same every run. A word is typed once for every $PER_DRAW of its occurrences, at most $MOST_DRAWS times.")
        line("Turkish sentence, empty personal table, no other language, the engine alone.")
        line()
        val scope = inScope.sumOf { it.second }
        line("in scope: $scope occurrences (${share(scope, testWords.sumOf { it.second })} of all): words of at least $SHORTEST letters that the pack has as a complete word")
        line("words the pack lacks, for the risk: ${unknown.size} words (${unknown.sumOf { it.second }} occurrences)")
        line()
        line("\"Comes out right\": after the space the word stands with its own letters. \"Another word\": the space wrote")
        line("something else. \"Left\": the space wrote nothing and the typed letters are not the word.")
        for (finger in fingers) {
            val rows = Array(4) { Tally() }
            for ((word, wordCount) in inScope) {
                eachTyped(finger, word, wordCount) { typed, count ->
                    // Left as typed is right too, if the typed letters are the word.
                    rows[minOf(typed.wrong, 3)].add(written(typed) ?: typed.letters.takeIf { it == word }, word, count)
                }
            }
            val typedAtAll = rows.sumOf { it.all }
            var risked = 0L
            var changed = 0L
            for ((word, count) in unknown) {
                val typed = finger.typeCleanly(word, CLEAN_TRIES) ?: continue
                risked += count
                if (written(typed)?.let { it != typed.letters } == true) changed += count
            }
            line()
            line("Finger: ${finger.name}")
            line()
            line("| wrong keys | occurrences | comes out right | another word | left |")
            line("|---|---|---|---|---|")
            listOf("none", "one", "two", "three or more").forEachIndexed { wrong, name -> line("| $name | ${rows[wrong].all} | ${cells(rows[wrong])} |") }
            val any = Tally().also { all -> rows.forEach(all::add) }
            line("| any | $typedAtAll | ${cells(any)} |")
            line()
            line("The risk: correct words the pack lacks, typed with every tap on its key ($risked occurrences): the space changes ${share(changed, risked)}.")
        }
        return out.toString()
    }

    private fun section(finger: Finger, unknown: List<Pair<String, Long>>, withExamples: Boolean, line: (String) -> Unit) {
        val counts = LongArray(4)
        // rows[wrong letters - 1][kind]
        val table = Array(3) { Array(Kind.entries.size) { Tally() } }
        val taps = Array(3) { Array(Kind.entries.size) { Tally() } }
        val wrongExamples = HashMap<String, Long>()
        val timed = ArrayList<Finger.Typed>()
        var seen = 0
        for ((word, wordCount) in inScope) {
            eachTyped(finger, word, wordCount) { typed, count ->
                counts[minOf(typed.wrong, 3)] += count
                if (typed.wrong == 0) return@eachTyped
                val row = minOf(typed.wrong, 3) - 1
                val kind = kindOf(typed.letters).ordinal
                table[row][kind].add(askTable(typed.letters).clearFix()?.text, word, count)
                val fix = askTaps(typed, FixRule.TAPS).clearFix()?.text
                taps[row][kind].add(fix, word, count)
                if (withExamples && fix != null && fix != word) wrongExamples.merge("${typed.letters} → $fix, meant $word", count, Long::plus)
                if (seen++ % TIMED_EVERY == 0) timed.add(typed)
            }
        }
        val total = counts.sum()
        line("1. Of $total occurrences: no wrong letter: ${share(counts[0], total)}, one: ${share(counts[1], total)}, two: ${share(counts[2], total)}, three or more: ${share(counts[3], total)}")
        line("")
        line("2. At the space, the words with a wrong letter. Each row's numbers are shares of that row's occurrences.")
        line("")
        line("| wrong letters | the typed letters | occurrences | package 6 rule: fixed right | fixed wrong | left | taps: fixed right | fixed wrong | left |")
        line("|---|---|---|---|---|---|---|---|---|")
        val allTable = Tally()
        val allTaps = Tally()
        for (row in 0 until 3) {
            for (kind in Kind.entries) {
                val a = table[row][kind.ordinal]
                val b = taps[row][kind.ordinal]
                allTable.add(a)
                allTaps.add(b)
                line("| ${listOf("one", "two", "three or more")[row]} | ${kind.label} | ${a.all} | ${cells(a)} | ${cells(b)} |")
            }
        }
        line("| any | any | ${allTable.all} | ${cells(allTable)} | ${cells(allTaps)} |")
        line("")

        var risked = 0L
        var skipped = 0L
        var changedByTable = 0L
        var changedByTaps = 0L
        val byLength = LongArray(LENGTHS.size)
        val changedByLength = LongArray(LENGTHS.size)
        val changedExamples = ArrayList<String>()
        for ((word, count) in unknown) {
            val typed = finger.typeCleanly(word, CLEAN_TRIES)
            if (typed == null) {
                skipped += count
                continue
            }
            risked += count
            if (askTable(word).clearFix() != null) changedByTable += count
            val bucket = LENGTHS.indexOfFirst { word.length in it }
            byLength[bucket] += count
            askTaps(typed, FixRule.TAPS).clearFix()?.let {
                changedByTaps += count
                changedByLength[bucket] += count
                if (withExamples) changedExamples.add("$word → ${it.text}")
            }
        }
        line("3. The risk: correct words the pack lacks, typed with every tap on its key ($risked occurrences).")
        line("   The space changes: package 6 rule ${share(changedByTable, risked)}, taps ${share(changedByTaps, risked)}.")
        if (skipped > 0) line("   Left out: $skipped occurrences of words this finger did not type cleanly in 20 tries or that have a letter without a key.")
        line("   Taps, by length: " + LENGTHS.indices.joinToString(", ") { "${lengthName(LENGTHS[it])} ${share(changedByLength[it], byLength[it])}" })
        line("")

        var starts = 0L
        var taken = 0L
        for ((word, wordCount) in inScope) {
            eachClean(finger, word, wordCount) { typed, count ->
                for (letters in SHORTEST until word.length) {
                    if (engine.wordCount(word.substring(0, letters)) > 0) continue
                    starts += count
                    if (askTaps(typed, FixRule.TAPS, letters).clearFix() != null) taken += count
                }
            }
        }
        line("4. Correct words in the middle of typing, every tap on its key: of their starts of at least $SHORTEST letters")
        line("   that are not words themselves ($starts), the space would write a fix for ${share(taken, starts)}.")
        line("")

        val (mean, slowest, where) = timings(timed)
        line("5. Time per answer for a word with a wrong letter (${timed.size} words, fastest of 3 runs each):")
        line("   mean ${f(mean * 1000, 1)} µs, slowest ${f(slowest, 2)} ms at '$where'")
        if (withExamples) {
            line("")
            line("   Most frequent wrong fixes with taps:")
            for (example in wrongExamples.entries.sortedByDescending { it.value }.take(EXAMPLES)) line("   - ${example.key} (${example.value} occurrences)")
            line("")
            line("   Correct words the pack lacks that the space changes with taps, picked at random:")
            for (example in changedExamples.shuffled(Random(SEED)).take(EXAMPLES * 2)) line("   - $example")
        }
    }

    /** The case of a finger that is off to one side on some keys: the words in which only those keys came out wrong. */
    private fun shiftedSection(finger: Finger, line: (String) -> Unit) {
        var withLetter = 0L
        val table = Tally()
        val taps = Tally()
        for ((word, wordCount) in inScope) {
            if (word.none { it in finger.shiftedLetters }) continue
            eachTyped(finger, word, wordCount) { typed, count ->
                withLetter += count
                if (typed.wrong == 0) return@eachTyped
                if (word.indices.any { word[it] != typed.letters[it] && word[it] !in finger.shiftedLetters }) return@eachTyped
                table.add(askTable(typed.letters).clearFix()?.text, word, count)
                taps.add(askTaps(typed, FixRule.TAPS).clearFix()?.text, word, count)
            }
        }
        val letters = finger.shiftedLetters.joinToString(", ")
        line("Words with the letter $letters: $withLetter occurrences. In ${share(taps.all, withLetter)} of them only that letter came out wrong (${taps.all} occurrences).")
        line("Of those, at the space:")
        line("")
        line("| rule | fixed right | fixed wrong | left |")
        line("|---|---|---|---|")
        line("| package 6 rule | ${cells(table)} |")
        line("| taps | ${cells(taps)} |")
    }

    private fun ruleTable(finger: Finger, rules: List<FixRule>, unknown: List<Pair<String, Long>>, every: Int, line: (String) -> Unit) {
        class Row(val rule: FixRule) {
            val all = Tally()
            val two = Tally()
            val three = Tally()
            var changed = 0L
            var changedShort = 0L
            var taken = 0L
        }
        val rows = rules.map { Row(it) }
        // The search depends only on how many letters may be wrong and on the kinds of fix
        // looked for; margin, floor and the support a start needs are applied to its answer
        // afterwards.
        val plain = FixRule()
        val groups = rows.groupBy {
            it.rule.copy(margin = plain.margin, floor = plain.floor, startSupport = 0.0, tail = plain.tail, ownSupport = plain.ownSupport)
        }.toList()
        val table = Tally()
        var tableChanged = 0L
        var tableChangedShort = 0L
        var risked = 0L
        var riskedShort = 0L
        var starts = 0L
        inScope.forEachIndexed { index, (word, wordCount) ->
            if (index % every != 0) return@forEachIndexed
            eachTyped(finger, word, wordCount) { typed, count ->
                if (typed.wrong == 0) return@eachTyped
                table.add(askTable(typed.letters).clearFix()?.text, word, count)
                for ((search, group) in groups) {
                    val answer = askTaps(typed, search)
                    for (row in group) {
                        val fix = answer.clearFix(row.rule)?.text
                        row.all.add(fix, word, count)
                        if (typed.wrong == 2) row.two.add(fix, word, count)
                        if (typed.wrong >= 3) row.three.add(fix, word, count)
                    }
                }
            }
            eachClean(finger, word, wordCount) { clean, count ->
                for (letters in SHORTEST until word.length) {
                    if (engine.wordCount(word.substring(0, letters)) > 0) continue
                    starts += count
                    for ((search, group) in groups) {
                        val answer = askTaps(clean, search, letters)
                        for (row in group) if (answer.clearFix(row.rule) != null) row.taken += count
                    }
                }
            }
        }
        unknown.forEachIndexed { index, (word, count) ->
            if (index % every != 0) return@forEachIndexed
            val typed = finger.typeCleanly(word, CLEAN_TRIES) ?: return@forEachIndexed
            val short = word.length in LENGTHS[0]
            risked += count
            if (short) riskedShort += count
            if (askTable(word).clearFix() != null) {
                tableChanged += count
                if (short) tableChangedShort += count
            }
            for ((search, group) in groups) {
                val answer = askTaps(typed, search)
                for (row in group) {
                    if (answer.clearFix(row.rule) == null) continue
                    row.changed += count
                    if (short) row.changedShort += count
                }
            }
        }
        line("Rules compared, finger: ${finger.name}, every ${if (every == 1) "word" else "${every}th word"}.")
        line("Words with a wrong letter: ${table.all} occurrences. Correct words the pack lacks: $risked. Starts of correct words: $starts.")
        line("\"Right − 3 × wrong\": a wrong fix counts as three missed ones.")
        line("")
        line("| rule | fixed right | fixed wrong | left | right − 3 × wrong | fixed wrong among two wrong letters | among three or more | correct unknown words changed | of ${lengthName(LENGTHS[0])} | starts with a fix |")
        line("|---|---|---|---|---|---|---|---|---|---|")
        line("| package 6 rule | ${cells(table)} | ${balance(table)} | | | ${share(tableChanged, risked)} | ${share(tableChangedShort, riskedShort)} | 0.0% |")
        for (row in rows) {
            line("| ${label(row.rule)} | ${cells(row.all)} | ${balance(row.all)} | ${share(row.two.wrong, row.two.all)} | ${share(row.three.wrong, row.three.all)} | ${share(row.changed, risked)} | ${share(row.changedShort, riskedShort)} | ${share(row.taken, starts)} |")
        }
    }

    /** Mean and slowest time of one answer, in milliseconds, the fastest of three runs, after one warm-up pass. */
    private fun timings(words: List<Finger.Typed>): Triple<Double, Double, String> {
        if (words.isEmpty()) return Triple(0.0, 0.0, "")
        for (word in words) askTaps(word, FixRule.TAPS)
        var total = 0.0
        var slowest = 0.0
        var where = ""
        for (word in words) {
            val millis = (1..3).minOf {
                val start = System.nanoTime()
                askTaps(word, FixRule.TAPS)
                (System.nanoTime() - start) / 1e6
            }
            total += millis
            if (millis > slowest) {
                slowest = millis
                where = word.letters
            }
        }
        return Triple(total / words.size, slowest, where)
    }

    private fun cells(tally: Tally) = "${share(tally.right, tally.all)} | ${share(tally.wrong, tally.all)} | ${share(tally.left, tally.all)}"

    private fun balance(tally: Tally) = if (tally.all == 0L) "n/a" else f(100.0 * (tally.right - 3 * tally.wrong) / tally.all, 1)

    private fun lengthName(range: IntRange) = if (range.last > 100) "${range.first}+ letters" else "${range.first}-${range.last} letters"

    private fun share(part: Long, whole: Long) = if (whole == 0L) "n/a" else "${f(100.0 * part / whole, 1)}%"

    private fun f(value: Double, digits: Int) = "%.${digits}f".format(Locale.ROOT, value)

    private fun from(length: Int) = if (length == Int.MAX_VALUE) "never" else "from $length"

    /** [rule] in words, as the report's rows name it. */
    fun label(rule: FixRule): String =
        "floor ${if (rule.floor % 1.0 == 0.0) f(rule.floor, 0) else rule.floor.toString()}, two wrong letters ${from(rule.twoWrongFrom)}, three ${from(rule.threeWrongFrom)}, " +
            "starts ${if (rule.startSupport == Double.POSITIVE_INFINITY) "never" else "from support ${f(rule.startSupport, 2)}"}, margin ${f(rule.margin, 1)}" +
            (if (rule.digits) ", digits" else "") +
            (if (rule.extraSupport > 0.0 || rule.extraNearSupport > 0.0) ", a letter too many from ${rule.lengthChangeFrom}" else "") +
            (if (rule.missingSupport > 0.0) ", a letter missing from ${rule.lengthChangeFrom}" else "")

    private companion object {
        const val SLOTS = 3
        const val SHORTEST = 3
        const val SEED = 20261201L
        const val EXAMPLES = 10
        const val TIMED_EVERY = 10
        const val PER_DRAW = 500L
        const val MOST_DRAWS = 200L
        const val CLEAN_TRIES = 20
        val LENGTHS = listOf(3..4, 5..6, 7..9, 10..1000)
    }
}
