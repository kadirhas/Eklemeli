package suffixchain.cli

import suffixchain.engine.FixRule
import suffixchain.engine.SuffixEngine
import java.io.File
import kotlin.system.exitProcess

private const val USAGE = """usage:
  demo <pack> [word ...]         show the suggestion bar for each word; no words: interactive.
                                 A plain letter has no touch point; o/p is an o tapped near the border
                                 towards p; o! is an o tapped in the middle of its key (Turkish Q layout)
  eval <pack> <test.tsv>         type the held-back words with a simulated typist
  typos <pack> <test.tsv> [<freq.txt>]
                                 one wrong letter in each held-back word: what the bar and the space make of it;
                                 the words of the frequency list seen fewer than 3 times measure the risk
  taps <pack> <test.tsv> [<freq.txt>]
                                 a simulated finger types the held-back words: what the space makes of them
                                 with the place of each tap counted, next to the rule of package 6
  learn <pack> <a,b,c> step ...  the bar with a personal table, in a sentence of the pack's language;
                                 a,b,c are words of another language; a step "+word" is the user
                                 writing that word, any other step shows the bar for it
"""

fun main(args: Array<String>) {
    try {
        run(args)
    } catch (e: IllegalArgumentException) {
        System.err.println(e.message)
        exitProcess(2)
    }
}

/** The words of a frequency list seen fewer than 3 times: the pack keeps words seen at least 3 times, so it does not know these. */
private fun rareWords(list: String?): List<Pair<String, Long>> = list?.let {
    File(it).useLines(Charsets.UTF_8) { lines ->
        lines.map { line -> line.split(' ') }.filter { parts -> parts.size == 2 && (parts[1].toLongOrNull() ?: 3) < 3 }
            .map { parts -> parts[0] to parts[1].toLong() }.toList()
    }
} ?: emptyList()

private fun run(args: Array<String>) {
    when {
        args.size >= 2 && args[0] == "demo" -> {
            val engine = SuffixEngine(Eval.openPack(File(args[1])))
            val words = args.drop(2)
            if (words.isEmpty()) Demo.interactive(engine) else Demo.printBars(engine, words)
        }
        args.size == 3 && args[0] == "eval" -> Eval.main(File(args[1]), File(args[2]))
        args.size in 3..4 && args[0] == "taps" -> {
            val two = 6
            val floors = listOf(0.0, 0.5, 1.0, 2.0, 3.0, 5.0, 10.0, 30.0, 100.0).map { FixRule(floor = it, twoWrongFrom = two) }
            // Around three floors: other lengths for two and three wrong letters, starts, other margins.
            val others = listOf(1.0, 3.0, 10.0).flatMap { floor ->
                listOf(
                    FixRule(floor = floor), FixRule(floor = floor, twoWrongFrom = 5), FixRule(floor = floor, twoWrongFrom = 7),
                    FixRule(floor = floor, twoWrongFrom = two, threeWrongFrom = 9), FixRule(floor = floor, twoWrongFrom = two, threeWrongFrom = 8),
                    FixRule(floor = floor, twoWrongFrom = two, startSupport = 0.3), FixRule(floor = floor, twoWrongFrom = two, startSupport = 0.5),
                    FixRule(floor = floor, twoWrongFrom = two, startSupport = 0.7),
                    FixRule(margin = 1.5, floor = floor, twoWrongFrom = two), FixRule(margin = 10.0, floor = floor, twoWrongFrom = two),
                )
            }
            val fingers = listOf(Finger(0.20), Finger(0.25), Finger(0.30), Finger(0.25, mapOf('p' to (-0.4 to 0.0))))
            print(TapEval(SuffixEngine(Eval.openPack(File(args[1]))), Eval.readTestWords(File(args[2])))
                .report(fingers, floors + others, rareWords(args.getOrNull(3))))
        }
        args.size in 3..4 && args[0] == "typos" -> {
            val rare = rareWords(args.getOrNull(3))
            print(TypoEval(SuffixEngine(Eval.openPack(File(args[1]))), TurkishQ.swaps, Eval.readTestWords(File(args[2])))
                .report(
                    // The engine's setting (margin 3, tail 0), its neighbours, and two ways to protect rare
                    // correct forms that were measured and not taken.
                    listOf(
                        TypoEval.Setting(1.5, 0), TypoEval.Setting(3.0, 0), TypoEval.Setting(10.0, 0),
                        TypoEval.Setting(3.0, 1), TypoEval.Setting(3.0, 0, leaveWordPlusLetter = true),
                    ),
                    rare,
                ))
        }
        args.size >= 4 && args[0] == "learn" ->
            Demo.printLearning(SuffixEngine(Eval.openPack(File(args[1]))), args[2].split(',').toSet(), args.drop(3))
        else -> {
            System.err.print(USAGE)
            exitProcess(2)
        }
    }
}
