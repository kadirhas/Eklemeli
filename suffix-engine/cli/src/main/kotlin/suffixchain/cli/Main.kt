package suffixchain.cli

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

private fun run(args: Array<String>) {
    when {
        args.size >= 2 && args[0] == "demo" -> {
            val engine = SuffixEngine(Eval.openPack(File(args[1])))
            val words = args.drop(2)
            if (words.isEmpty()) Demo.interactive(engine) else Demo.printBars(engine, words)
        }
        args.size == 3 && args[0] == "eval" -> Eval.main(File(args[1]), File(args[2]))
        args.size in 3..4 && args[0] == "typos" -> {
            // The pack keeps words seen at least 3 times; rarer ones are words it does not know.
            val rare = args.getOrNull(3)?.let { list ->
                File(list).useLines(Charsets.UTF_8) { lines ->
                    lines.map { it.split(' ') }.filter { it.size == 2 && (it[1].toLongOrNull() ?: 3) < 3 }
                        .map { it[0] to it[1].toLong() }.toList()
                }
            } ?: emptyList()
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
