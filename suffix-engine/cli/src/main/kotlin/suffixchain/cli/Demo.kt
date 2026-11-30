package suffixchain.cli

import suffixchain.engine.PersonalEngine
import suffixchain.engine.SuffixEngine

object Demo {
    fun bar(engine: SuffixEngine, typed: String): String {
        val slots = engine.suggest(typed).map { it.text }
        return if (slots.isEmpty()) "(no suggestions)" else slots.joinToString("  ") { "[ $it ]" }
    }

    fun printBars(engine: SuffixEngine, words: List<String>) {
        val width = words.maxOf { it.length }
        for (word in words) println("${word.padEnd(width)}  →  ${bar(engine, word)}")
    }

    /** Steps "+word" teach the personal table; every other step prints the bar for that word. */
    fun printLearning(engine: SuffixEngine, otherWords: Set<String>, steps: List<String>) {
        val personal = PersonalEngine(engine)
        val width = steps.maxOf { it.length }
        for (step in steps) {
            if (step.startsWith("+")) {
                personal.learn(step.substring(1), true) { it in otherWords }
                println("${step.padEnd(width)}      (written by the user)")
            } else {
                val answer = personal.suggest(step, true, { it in otherWords })
                val bar = answer.suggestions.joinToString("  ") { "[ ${it.text} ]" }.ifEmpty { "(no suggestions)" }
                println("${step.padEnd(width)}  →  $bar   ${answer.source.name.lowercase()}, space after it: ${"%.2f".format(personal.endShare(step))}")
            }
        }
    }

    fun interactive(engine: SuffixEngine) {
        println("Type letters and press Enter to add them. 1, 2 or 3 taps a slot.")
        println("An empty line starts a new word. q quits.")
        var typed = ""
        while (true) {
            print(if (typed.isEmpty()) "\n> " else "\n$typed  →  ${bar(engine, typed)}\n> ")
            System.out.flush()
            val line = readlnOrNull()?.trim() ?: return
            val slots = if (typed.isEmpty()) emptyList() else engine.suggest(typed).map { it.text }
            typed = when {
                line == "q" -> return
                line.isEmpty() -> ""
                line.length == 1 && line[0] in '1'..'9' -> slots.getOrNull(line[0] - '1') ?: typed
                else -> typed + line
            }
        }
    }
}
