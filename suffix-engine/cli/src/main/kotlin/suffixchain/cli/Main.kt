package suffixchain.cli

import suffixchain.engine.LanguagePack
import suffixchain.engine.SuffixEngine
import java.io.File
import kotlin.system.exitProcess

private const val USAGE = """usage:
  demo <pack.gz> [word ...]      show the suggestion bar for each word; no words: interactive
  eval <pack.gz> <test.tsv>      type the held-back words with a simulated typist
"""

fun main(args: Array<String>) {
    when {
        args.size >= 2 && args[0] == "demo" -> {
            val engine = SuffixEngine(File(args[1]).inputStream().use(LanguagePack::load))
            val words = args.drop(2)
            if (words.isEmpty()) Demo.interactive(engine) else Demo.printBars(engine, words)
        }
        args.size == 3 && args[0] == "eval" -> Eval.main(File(args[1]), File(args[2]))
        else -> {
            System.err.print(USAGE)
            exitProcess(2)
        }
    }
}
