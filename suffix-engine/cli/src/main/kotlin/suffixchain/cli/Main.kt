package suffixchain.cli

import suffixchain.engine.SuffixEngine
import java.io.File
import kotlin.system.exitProcess

private const val USAGE = """usage:
  demo <pack> [word ...]         show the suggestion bar for each word; no words: interactive
  eval <pack> <test.tsv>         type the held-back words with a simulated typist
  learn <pack> <a,b,c> step ...  the bar with a personal table, in a sentence of the pack's language;
                                 a,b,c are words of another language; a step "+word" is the user
                                 writing that word, any other step shows the bar for it
"""

fun main(args: Array<String>) {
    when {
        args.size >= 2 && args[0] == "demo" -> {
            val engine = SuffixEngine(Eval.openPack(File(args[1])))
            val words = args.drop(2)
            if (words.isEmpty()) Demo.interactive(engine) else Demo.printBars(engine, words)
        }
        args.size == 3 && args[0] == "eval" -> Eval.main(File(args[1]), File(args[2]))
        args.size >= 4 && args[0] == "learn" ->
            Demo.printLearning(SuffixEngine(Eval.openPack(File(args[1]))), args[2].split(',').toSet(), args.drop(3))
        else -> {
            System.err.print(USAGE)
            exitProcess(2)
        }
    }
}
