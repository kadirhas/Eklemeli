package suffixchain.cli

import suffixchain.engine.EngineOptions
import suffixchain.engine.CompiledPack
import suffixchain.engine.SuffixEngine
import java.io.File
import java.util.Locale

/** Types the held-back words with a simulated typist and reports how much the bar saved. */
class Eval(private val pack: CompiledPack, private val testWords: List<Pair<String, Long>>) {
    private val defaultEngine = SuffixEngine(pack)

    class Result(val label: String) {
        val letters = LongArray(BUCKETS.size + 1)
        val actions = LongArray(BUCKETS.size + 1)
        val taps = LongArray(BUCKETS.size + 1)
        val tokens = LongArray(BUCKETS.size + 1)

        /** [bucket] is an index into [BUCKETS]; the last index is the total. */
        fun savingPercent(bucket: Int = BUCKETS.size) = 100.0 * (letters[bucket] - actions[bucket]) / letters[bucket]
        fun actionsPerWord(bucket: Int = BUCKETS.size) = actions[bucket].toDouble() / tokens[bucket]
        fun tapsPerWord(bucket: Int = BUCKETS.size) = taps[bucket].toDouble() / tokens[bucket]
    }

    fun run(
        label: String,
        tapAddsSpace: Boolean,
        prefixTaps: Boolean,
        lettersAfterTap: Boolean = true,
        suggest: (String) -> List<String>,
    ): Result {
        val memo = HashMap<String, List<String>>()
        val typist = Simulator(prefixTaps, lettersAfterTap) { typed -> memo.getOrPut(typed) { suggest(typed) } }
        val result = Result(label)
        for ((word, count) in testWords) {
            val cost = typist.type(word)
            for (bucket in intArrayOf(BUCKETS.indexOfFirst { word.length in it }, BUCKETS.size)) {
                result.letters[bucket] += count * (word.length + 1)
                result.actions[bucket] += count * cost.actions(tapAddsSpace)
                result.taps[bucket] += count * cost.taps
                result.tokens[bucket] += count
            }
        }
        return result
    }

    /** Ordinary completion: the three most frequent whole words that start with the typed text. */
    fun classicSuggest(typed: String): List<String> {
        val counts = HashMap<String, Long>()
        pack.forEachFormWithPrefix(typed) { form, endCount -> if (form != typed && endCount > 0) counts[form] = endCount }
        return counts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key })
            .take(3).map { it.key }
    }

    /** How often the word ends at [form], out of all the times text passed through it. */
    fun finality(form: String): Double = defaultEngine.endShare(form)

    /**
     * Types every test word by the cheapest route. After a tapped form the keyboard adds the
     * space itself when [autoSpace] says so. Returns saving overall, saving for words of 11+
     * letters, and deleted automatic spaces per 100 words.
     */
    fun runCheapest(
        suggest: (String) -> List<String>,
        autoSpace: (String) -> Boolean,
        tapsAfterAutoSpace: Boolean,
    ): Triple<Double, Double, Double> = cheapest(testWords, suggest, autoSpace, tapsAfterAutoSpace)

    fun uncoveredShare(): Double {
        val all = testWords.sumOf { it.second }
        val missing = testWords.filter { !pack.containsForm(it.first) }.sumOf { it.second }
        return 100.0 * missing / all
    }

    /**
     * Times one `suggest` call for every distinct start of a test word, up to [maxLength]
     * letters, after one warm-up pass. Returns the mean and the slowest, in milliseconds.
     */
    fun timings(engine: SuffixEngine, maxLength: Int = 6): Triple<Double, Double, String> {
        val prefixes = testWords.flatMap { (word, _) -> (1..minOf(maxLength, word.length)).map { word.substring(0, it) } }.toSet()
        for (prefix in prefixes) engine.suggest(prefix)
        var total = 0.0
        var slowest = 0.0
        var slowestPrefix = ""
        for (prefix in prefixes) {
            val millis = (1..3).minOf {
                val start = System.nanoTime()
                engine.suggest(prefix)
                (System.nanoTime() - start) / 1e6
            }
            total += millis
            if (millis > slowest) { slowest = millis; slowestPrefix = prefix }
        }
        return Triple(total / prefixes.size, slowest, "'$slowestPrefix' (${prefixes.size} prefixes timed)")
    }

    companion object {
        /** [runCheapest] for any list of words and any bar: for a bar that does not come from a pack alone. */
        fun cheapest(
            testWords: List<Pair<String, Long>>,
            suggest: (String) -> List<String>,
            autoSpace: (String) -> Boolean,
            tapsAfterAutoSpace: Boolean,
        ): Triple<Double, Double, Double> {
            val bar = HashMap<String, List<String>>()
            val auto = HashMap<String, Boolean>()
            val typist = MixedTypist(
                { typed -> bar.getOrPut(typed) { suggest(typed) } },
                { form -> auto.getOrPut(form) { autoSpace(form) } },
                tapsAfterAutoSpace,
            )
            var letters = 0L; var actions = 0L; var longLetters = 0L; var longActions = 0L; var deleted = 0L; var tokens = 0L
            for ((word, count) in testWords) {
                val cost = typist.type(word)
                letters += count * (word.length + 1)
                actions += count * cost.actions
                deleted += count * cost.deletedSpaces
                tokens += count
                if (word.length >= 11) {
                    longLetters += count * (word.length + 1)
                    longActions += count * cost.actions
                }
            }
            return Triple(100.0 * (letters - actions) / letters, 100.0 * (longLetters - longActions) / longLetters, 100.0 * deleted / tokens)
        }

        /** Memory-maps a compiled pack, the way the keyboard will. */
        fun openPack(file: File): CompiledPack =
            java.nio.channels.FileChannel.open(file.toPath()).use { channel ->
                CompiledPack.open(channel.map(java.nio.channels.FileChannel.MapMode.READ_ONLY, 0, channel.size()))
            }

        val BUCKETS = listOf(1..4, 5..7, 8..10, 11..13, 14..1000)

        /** The held-back words with their counts: one "word<TAB>count" per line. */
        fun readTestWords(file: File): List<Pair<String, Long>> =
            file.readLines(Charsets.UTF_8).filter { it.isNotBlank() }.map {
                val (word, count) = it.split('\t')
                word to count.toLong()
            }

        fun main(packFile: File, testFile: File) {
            val pack = openPack(packFile)
            val testWords = readTestWords(testFile)
            val eval = Eval(pack, testWords)
            val results = ArrayList<Result>()
            results.add(eval.run("ordinary keyboard: whole words, a tap ends the word and adds the space", tapAddsSpace = true, prefixTaps = false, suggest = eval::classicSuggest))
            results.add(eval.run("whole words, but a tap keeps the word open", tapAddsSpace = false, prefixTaps = true, suggest = eval::classicSuggest))
            for (maxSteps in 1..3) for (preferDistinct in listOf(true, false)) {
                val engine = SuffixEngine(pack, EngineOptions(maxSteps = maxSteps, preferDistinct = preferDistinct))
                results.add(
                    eval.run("suffix chain, maxSteps=$maxSteps, preferDistinct=$preferDistinct", false, true) { typed ->
                        engine.suggest(typed).map { it.text }
                    },
                )
            }
            for (maxSteps in 2..3) for (preferDistinct in listOf(true, false)) {
                val engine = SuffixEngine(pack, EngineOptions(maxSteps = maxSteps, preferDistinct = preferDistinct))
                results.add(
                    eval.run(
                        "suffix chain with automatic space, maxSteps=$maxSteps, preferDistinct=$preferDistinct",
                        tapAddsSpace = true, prefixTaps = true, lettersAfterTap = false,
                    ) { typed -> engine.suggest(typed).map { it.text } },
                )
            }
            val total = BUCKETS.size
            val tokens = results[0].tokens[total]
            fun f(value: Double, digits: Int = 2) = "%.${digits}f".format(Locale.ROOT, value)
            println("test words: ${testWords.size} forms, $tokens occurrences")
            println("typing every letter plus the space: ${f(results[0].letters[total].toDouble() / tokens)} actions per word")
            println("test occurrences whose form is not in the pack: ${f(eval.uncoveredShare())}%")
            println()
            println("| setting | actions per word | of which taps | saving |")
            println("|---|---|---|---|")
            for (r in results) println("| ${r.label} | ${f(r.actionsPerWord())} | ${f(r.tapsPerWord())} | ${f(r.savingPercent(), 1)}% |")
            println()
            println("Saving by word length (share of occurrences in brackets):")
            println()
            println("| setting | " + BUCKETS.indices.joinToString(" | ") { i ->
                val range = BUCKETS[i]
                val name = if (range.last > 100) "${range.first}+ letters" else "${range.first}-${range.last} letters"
                "$name (${f(100.0 * results[0].tokens[i] / tokens, 1)}%)"
            } + " |")
            println("|---|" + BUCKETS.joinToString("") { "---|" })
            for (r in results) println("| ${r.label} | " + BUCKETS.indices.joinToString(" | ") { "${f(r.savingPercent(it), 1)}%" } + " |")
            println()
            val engine = SuffixEngine(pack)
            val chain = { typed: String -> engine.suggest(typed).map { it.text } }
            fun row(name: String, r: Triple<Double, Double, Double>) =
                println("| $name | ${f(r.first, 1)}% | ${f(r.second, 1)}% | ${f(r.third, 1)} |")
            val header = "| saving | saving, 11+ letters | deleted spaces per 100 words |\n|---|---|---|---|"

            println("Cheapest-route typist. Automatic space after a tapped form when the word ends there at least this often;")
            println("after an automatic space the bar still offers continuations of the word.")
            println()
            println("| suffix chain, automatic space when $header")
            val thresholds = listOf(
                "never (as first designed)" to 2.0, "only when nothing can follow" to 1.0, "95%" to 0.95, "90%" to 0.9,
                "80%" to 0.8, "70%" to 0.7, "50%" to 0.5, "30%" to 0.3, "always" to 0.0,
            )
            for ((name, threshold) in thresholds) row(name, eval.runCheapest(chain, { eval.finality(it) >= threshold }, true))
            println()
            println("Same typist, like for like:")
            println()
            println("| keyboard $header")
            row("ordinary: whole words, every tap adds the space, bar moves on to the next word",
                eval.runCheapest(eval::classicSuggest, { true }, false))
            row("whole words with the 50% rule (no suffix engine)",
                eval.runCheapest(eval::classicSuggest, { eval.finality(it) >= 0.5 }, true))
            for (threshold in listOf(0.7, 0.5, 0.3)) {
                row("suffix chain, ${(threshold * 100).toInt()}% rule, but the bar moves on after an automatic space",
                    eval.runCheapest(chain, { eval.finality(it) >= threshold }, false))
            }
            row("suffix chain, 50% rule, bar still offers continuations", eval.runCheapest(chain, { eval.finality(it) >= 0.5 }, true))
            println()
            val (mean, slowest, where) = eval.timings(SuffixEngine(pack))
            println("compiled pack: ${packFile.length() / 1024} KiB, ${pack.formCount} forms")
            println("suggest time: mean ${f(mean * 1000, 1)} µs, slowest ${f(slowest, 2)} ms at $where")
        }
    }
}
