package suffixchain.cli

import suffixchain.engine.FixRule
import suffixchain.engine.PersonalEngine
import suffixchain.engine.SuffixEngine
import suffixchain.engine.Tap
import suffixchain.engine.TapModel
import java.util.Locale
import kotlin.math.ln

object Demo {
    private val turkish = Locale.forLanguageTag("tr")

    /** A letter written "o/p" was tapped where the tap speaks this well for p: just short of the border. */
    const val NEAR_BORDER_SUPPORT = 0.5

    /**
     * Reads the demo's way of saying where a letter was tapped, on [layout]:
     * a plain letter has no touch point; "o/p" is an o tapped near the border towards p, where
     * the tap speaks half as well for p as for o; "o!"
     * is an o tapped in the middle of its key. Gives the letters and a tap for each.
     */
    fun typed(text: String, layout: Layout = Layout.TURKISH_Q): Pair<String, List<Tap?>> {
        fun middle(letter: Char) = layout.centres[letter.toString().lowercase(turkish).single()]
            ?: throw IllegalArgumentException("'$letter' in '$text' is not a letter key of the ${layout.name} layout")
        val letters = StringBuilder()
        val taps = ArrayList<Tap?>()
        var at = 0
        while (at < text.length) {
            val letter = text[at]
            if (letter == '/' || letter == '!') throw IllegalArgumentException("'$letter' in '$text' needs a letter before it")
            letters.append(letter)
            when (text.getOrNull(at + 1)) {
                '!' -> {
                    val (x, y) = middle(letter)
                    taps.add(Tap(x, y))
                    at += 2
                }
                '/' -> {
                    val towards = text.getOrNull(at + 2) ?: throw IllegalArgumentException("'/' at the end of '$text' needs a letter after it")
                    val (x, y) = middle(letter)
                    val (toX, toY) = middle(towards)
                    // On the line between the two middles the support is exp(-(1 - 2·way) · distance² / 2),
                    // the distance counted in scatters.
                    val across = (toX - x) / TapModel.SPREAD
                    val down = (toY - y) / (TapModel.SPREAD / layout.rowInKeyWidths)
                    val way = (1 + 2 * ln(NEAR_BORDER_SUPPORT) / (across * across + down * down)) / 2
                    taps.add(Tap(x + (toX - x) * way, y + (toY - y) * way))
                    at += 3
                }
                else -> {
                    taps.add(null)
                    at += 1
                }
            }
        }
        return letters.toString() to taps
    }

    /**
     * The engine's answer for [text], written in the notation of [typed], in a Turkish sentence,
     * under the rule of a keyboard with the keys of [layout]: on one that lacks letters of
     * [plainLetters], those are restored.
     */
    private fun ask(
        personal: PersonalEngine, text: String, isOtherWord: (String) -> Boolean = { false },
        layout: Layout = Layout.TURKISH_Q, plainLetters: Map<Char, String> = emptyMap(),
    ): PersonalEngine.Answer {
        val (letters, taps) = typed(text, layout)
        val partners = if (layout === Layout.TURKISH_Q) TurkishQ.partners else emptyMap()
        val model = layout.tapModel(plainLetters = plainLetters, partners = partners)
        return personal.suggest(letters, true, isOtherWord, model.reading(taps, layout.rule(plainLetters)))
    }

    /**
     * The bar for [typed], in the notation of [Demo.typed], in a Turkish sentence: the slots,
     * whether the letters were corrected, and what the space would write. For typed letters that
     * are a word the space writes nothing else: the bar offers the word the tap may have meant.
     * On a [layout] that lacks letters of [plainLetters] the space may write the typed letters
     * with those restored, or leave them and only offer that word.
     */
    fun bar(personal: PersonalEngine, typed: String, layout: Layout = Layout.TURKISH_Q, plainLetters: Map<Char, String> = emptyMap()): String {
        val answer = ask(personal, typed, layout = layout, plainLetters = plainLetters)
        val slots = answer.suggestions.map { it.text }
        val line = StringBuilder(if (slots.isEmpty()) "(no suggestions)" else slots.joinToString("  ") { "[ $it ]" })
        if (answer.source == PersonalEngine.Source.CORRECTED) line.append("   corrected")
        val fix = answer.clearFix()
        when {
            fix == null -> if (answer.restored && answer.fixes.isNotEmpty()) line.append("; the space leaves it; offered: ").append(answer.fixes[0].text)
            answer.typedIsWord -> line.append("; the bar offers ").append(fix.text).append(", the space leaves ").append(Demo.typed(typed, layout).first)
            else -> line.append("; the space writes ").append(fix.text)
        }
        return line.toString()
    }

    fun printBars(engine: SuffixEngine, words: List<String>, layout: Layout = Layout.TURKISH_Q) {
        val personal = PersonalEngine(engine, slots = 3)
        val width = words.maxOf { it.length }
        for (word in words) println("${word.padEnd(width)}  →  ${bar(personal, word, layout, engine.plainLetters)}")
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
                val answer = ask(personal, step, { it in otherWords })
                val bar = answer.suggestions.joinToString("  ") { "[ ${it.text} ]" }.ifEmpty { "(no suggestions)" }
                println("${step.padEnd(width)}  →  $bar   ${answer.source.name.lowercase()}, space after it: ${"%.2f".format(personal.endShare(typed(step).first))}")
            }
        }
    }

    fun interactive(engine: SuffixEngine, layout: Layout = Layout.TURKISH_Q) {
        val personal = PersonalEngine(engine, slots = 3)
        println("Type letters and press Enter to add them. 1, 2 or 3 taps a slot.")
        println("An empty line starts a new word. q quits.")
        println("o/p is an o tapped near the border towards p, o! an o tapped in the middle of its key.")
        var typed = ""
        while (true) {
            val slots = try {
                if (typed.isEmpty()) emptyList() else ask(personal, typed, layout = layout, plainLetters = engine.plainLetters).suggestions.map { it.text }
            } catch (e: IllegalArgumentException) {
                println(e.message)
                typed = ""
                emptyList()
            }
            print(if (typed.isEmpty()) "\n> " else "\n$typed  →  ${bar(personal, typed, layout, engine.plainLetters)}\n> ")
            System.out.flush()
            val line = readlnOrNull()?.trim() ?: return
            typed = when {
                line == "q" -> return
                line.isEmpty() -> ""
                line.length == 1 && line[0] in '1'..'9' -> slots.getOrNull(line[0] - '1') ?: typed
                else -> typed + line
            }
        }
    }
}
