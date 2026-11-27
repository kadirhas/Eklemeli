package suffixchain.cli

import suffixchain.engine.EngineOptions
import suffixchain.engine.LanguagePack
import suffixchain.engine.SuffixEngine
import java.io.File
import java.util.Locale

/** Types the held-back words with a simulated typist and reports how much the bar saved. */
class Eval(private val pack: LanguagePack, private val testWords: List<Pair<String, Long>>) {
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
        for (node in pack.nodesWithSurfacePrefix(typed)) {
            val surface = node.surface ?: continue
            if (surface != typed && node.endCount > 0) counts.merge(surface, node.endCount, Long::plus)
        }
        return counts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key })
            .take(3).map { it.key }
    }

    /** How often the word ends at [form], out of all the times text passed through it. */
    fun finality(form: String): Double {
        val nodes = pack.nodesWithSurface(form)
        val pass = nodes.sumOf { it.passCount }
        return if (pass == 0L) 0.0 else nodes.sumOf { it.endCount }.toDouble() / pass
    }

    /**
     * The mixed model: after a tapped form the keyboard adds the space itself when the word
     * ends there at least [threshold] of the time. Returns saving overall, saving for words of
     * 11+ letters, and wrong automatic spaces per 100 words.
     */
    fun runMixed(engine: SuffixEngine, threshold: Double): Triple<Double, Double, Double> {
        val bar = HashMap<String, List<String>>()
        val auto = HashMap<String, Boolean>()
        val typist = MixedTypist(
            { typed -> bar.getOrPut(typed) { engine.suggest(typed).map { it.text } } },
            { form -> auto.getOrPut(form) { finality(form) >= threshold } },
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

    fun uncoveredShare(): Double {
        val all = testWords.sumOf { it.second }
        val missing = testWords.filter { pack.nodesWithSurface(it.first).isEmpty() }.sumOf { it.second }
        return 100.0 * missing / all
    }

    /** Slowest answer, in milliseconds, over every one-letter prefix (best of three runs each). */
    fun slowestOneLetterPrefix(engine: SuffixEngine): Pair<String, Double> {
        val letters = testWords.map { it.first.substring(0, 1) }.toSet()
        for (letter in letters) engine.suggest(letter) // warm-up
        return letters.map { letter ->
            letter to (1..3).minOf {
                val start = System.nanoTime()
                engine.suggest(letter)
                (System.nanoTime() - start) / 1e6
            }
        }.maxBy { it.second }
    }

    companion object {
        val BUCKETS = listOf(1..4, 5..7, 8..10, 11..13, 14..1000)

        fun main(packFile: File, testFile: File) {
            val pack = packFile.inputStream().use(LanguagePack::load)
            val testWords = testFile.readLines(Charsets.UTF_8).filter { it.isNotBlank() }.map {
                val (word, count) = it.split('\t')
                word to count.toLong()
            }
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
            println("Mixed model: automatic space after a tapped form when the word ends there at least this often")
            println()
            println("| automatic space when | saving | saving, 11+ letters | wrong spaces per 100 words |")
            println("|---|---|---|---|")
            val mixedEngine = SuffixEngine(pack)
            val thresholds = listOf(
                "never (as designed)" to 2.0, "only when nothing can follow" to 1.0, "95%" to 0.95, "90%" to 0.9,
                "80%" to 0.8, "70%" to 0.7, "50%" to 0.5, "30%" to 0.3, "always" to 0.0,
            )
            for ((name, threshold) in thresholds) {
                val (saving, longSaving, wrong) = eval.runMixed(mixedEngine, threshold)
                println("| $name | ${f(saving, 1)}% | ${f(longSaving, 1)}% | ${f(wrong, 1)} |")
            }
            println()
            val (letter, millis) = eval.slowestOneLetterPrefix(SuffixEngine(pack))
            println("slowest one-letter prefix: '$letter' in ${f(millis, 1)} ms")
        }
    }
}
