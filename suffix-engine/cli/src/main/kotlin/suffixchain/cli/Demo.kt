package suffixchain.cli

import suffixchain.engine.PersonalEngine
import suffixchain.engine.SuffixEngine

object Demo {
    /**
     * The bar for [typed] in a Turkish sentence, with a wrong letter looked up on the Turkish Q
     * layout: the slots, whether the letters were corrected, and what the space would write.
     */
    fun bar(personal: PersonalEngine, typed: String): String {
        val answer = personal.suggest(typed, true, { false }, TurkishQ.swaps)
        val slots = answer.suggestions.map { it.text }
        val line = StringBuilder(if (slots.isEmpty()) "(no suggestions)" else slots.joinToString("  ") { "[ $it ]" })
        if (answer.source == PersonalEngine.Source.CORRECTED) line.append("   corrected")
        answer.clearFix()?.let { line.append("; the space writes ").append(it.text) }
        return line.toString()
    }

    fun printBars(engine: SuffixEngine, words: List<String>) {
        val personal = PersonalEngine(engine, slots = 3)
        val width = words.maxOf { it.length }
        for (word in words) println("${word.padEnd(width)}  →  ${bar(personal, word)}")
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
                val answer = personal.suggest(step, true, { it in otherWords }, TurkishQ.swaps)
                val bar = answer.suggestions.joinToString("  ") { "[ ${it.text} ]" }.ifEmpty { "(no suggestions)" }
                println("${step.padEnd(width)}  →  $bar   ${answer.source.name.lowercase()}, space after it: ${"%.2f".format(personal.endShare(step))}")
            }
        }
    }

    fun interactive(engine: SuffixEngine) {
        val personal = PersonalEngine(engine, slots = 3)
        println("Type letters and press Enter to add them. 1, 2 or 3 taps a slot.")
        println("An empty line starts a new word. q quits.")
        var typed = ""
        while (true) {
            print(if (typed.isEmpty()) "\n> " else "\n$typed  →  ${bar(personal, typed)}\n> ")
            System.out.flush()
            val line = readlnOrNull()?.trim() ?: return
            val slots = if (typed.isEmpty()) emptyList() else personal.suggest(typed, true, { false }, TurkishQ.swaps).suggestions.map { it.text }
            typed = when {
                line == "q" -> return
                line.isEmpty() -> ""
                line.length == 1 && line[0] in '1'..'9' -> slots.getOrNull(line[0] - '1') ?: typed
                else -> typed + line
            }
        }
    }
}
