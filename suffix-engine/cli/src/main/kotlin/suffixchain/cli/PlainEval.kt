package suffixchain.cli

import suffixchain.engine.FixRule
import suffixchain.engine.PersonalEngine
import suffixchain.engine.SuffixEngine
import suffixchain.engine.Tap
import java.util.Locale

/**
 * Types words on a keyboard that lacks letters of the pack's language, each letter on its key
 * or on the key of its plain letter, and reports what the space makes of them. Every share is a
 * share of occurrences: each word counts as often as it occurs.
 *
 * The engine is asked as the keyboard asks it with the pack's language first and another added:
 * in a sentence of the pack's language, with an empty personal table, the taps all in the
 * middle of their keys. The keyboard's own corrector is not part of this: where the engine
 * leaves typed letters that are no word, the phone may still change them.
 *
 * @param testWords the held-back words with their counts
 * @param otherWords the words of the keyboard's dictionaries of the other languages, in small letters
 * @param ownList the words of the keyboard's own dictionary of the pack's language, as spelled there
 * @param locale the pack's language, for small and capital letters
 */
class PlainEval(
    private val engine: SuffixEngine,
    private val testWords: List<Pair<String, Long>>,
    private val otherWords: Set<String>,
    private val ownList: Set<String>,
    private val layout: Layout = Layout.US,
    private val locale: Locale = Locale.forLanguageTag("tr"),
) {
    /** What the space makes of one word typed plain, without a wrong key. */
    enum class Outcome {
        /** The word needs a letter restored, and the space writes it. */
        RIGHT,

        /** It needs one, and the space writes another word. */
        OTHER_WORD,

        /** It needs one, the space writes nothing, and the typed letters are a word of the pack. */
        LEFT_A_WORD,

        /** It needs one, the space writes nothing, and the typed letters are no word of the pack. */
        LEFT_NO_WORD,

        /** It needs none, and stays. */
        UNCHANGED,

        /** It needs none, and the space writes another word. */
        CHANGED,
    }

    private val plainLetters = engine.plainLetters
    private val personal = PersonalEngine(engine, slots = Replay.SLOTS)
    private val isOtherWord: (String) -> Boolean = { it in otherWords }
    private val keyboard = Keyboard(layout)

    /** A keyboard with the keys of [layout], asking the engine under the rule that goes with them. */
    private inner class Keyboard(val layout: Layout) {
        val rule: FixRule = layout.rule(plainLetters)
        private val model = layout.tapModel(plainLetters = plainLetters, partners = if (layout === Layout.TURKISH_Q) TurkishQ.partners else emptyMap())

        /** The engine's answer for [typed], small letters of this layout, each tapped in the middle of its key. */
        fun ask(typed: String, packSentence: Boolean): PersonalEngine.Answer {
            val taps = typed.map { letter -> layout.centres[letter]?.let { Tap(it.first, it.second) } }
            return personal.suggest(typed, true, isOtherWord, model.reading(taps, rule), packSentence, inOwnList(typed))
        }
    }

    /** As the keyboard asks its own dictionary: as typed, or with only the first letter capital, as names are stored. */
    private fun inOwnList(small: String): Boolean = small in ownList || small.replaceFirstChar { it.titlecase(locale) } in ownList

    /**
     * What the space writes for [answer], in small letters; null if it leaves the typed letters.
     * A restored word by [margin]; any other fix as the keyboard's rule has it, and a fix for
     * typed letters that are a word never: that is only offered.
     */
    private fun written(answer: PersonalEngine.Answer, margin: Double): String? = when {
        answer.restored -> answer.clearFix(answer.rule.copy(restoreMargin = margin))
        answer.typedIsWord -> null
        else -> answer.clearFix()
    }?.text?.lowercase(locale)

    private fun outcomeOf(word: String, typed: String, written: String?): Outcome = when {
        typed == word -> if (written == null || written == word) Outcome.UNCHANGED else Outcome.CHANGED
        written == word -> Outcome.RIGHT
        written != null -> Outcome.OTHER_WORD
        engine.wordCount(typed) > 0 -> Outcome.LEFT_A_WORD
        else -> Outcome.LEFT_NO_WORD
    }

    /**
     * What the space makes of [word], given in small letters, when it is typed on the layout
     * without a wrong key; null if the layout cannot type it.
     *
     * @param margin how many times as often as the next reading a restored word must be written
     * @param packSentence true if the words before show a sentence of the pack's language
     */
    fun outcome(word: String, margin: Double, packSentence: Boolean): Outcome? {
        val typed = layout.typed(word, plainLetters) ?: return null
        return outcomeOf(word, typed, written(keyboard.ask(typed, packSentence), margin))
    }

    /**
     * Typing actions saved, in percent, by the typist of the first measurement ("suffix chain, 50%
     * rule, bar still offers continuations", design 7.4) when the bar of three slots comes from
     * this engine on [layout]: in all, and for words of 11 letters or more. The typist's letters
     * are all typed on the layout's keys, also those of a tapped form: the keyboard keeps a tapped
     * form's letters, so this is the harder case.
     */
    fun barSaving(layout: Layout): Pair<Double, Double> {
        val reading = layout.tapModel(plainLetters = plainLetters).reading(emptyList(), layout.rule(plainLetters))
        val bar = { typed: String ->
            personal.suggest(layout.typed(typed, plainLetters) ?: typed, true, { false }, reading).suggestions.map { it.text }.take(BAR_SLOTS)
        }
        val saved = Eval.cheapest(testWords, bar, { engine.endShare(it) >= AUTO_SPACE_FROM }, tapsAfterAutoSpace = true)
        return saved.first to saved.second
    }

    /** Occurrences by [Outcome]. */
    private class Tally {
        val counts = LongArray(Outcome.values().size)

        fun add(outcome: Outcome, count: Long) {
            counts[outcome.ordinal] += count
        }

        operator fun get(outcome: Outcome): Long = counts[outcome.ordinal]
        val needing: Long get() = this[Outcome.RIGHT] + this[Outcome.OTHER_WORD] + this[Outcome.LEFT_A_WORD] + this[Outcome.LEFT_NO_WORD]
        val plain: Long get() = this[Outcome.UNCHANGED] + this[Outcome.CHANGED]

        /** right, another word, left as a word, left as no word: shares of the occurrences that need a letter restored. */
        fun shares(): String = listOf(Outcome.RIGHT, Outcome.OTHER_WORD, Outcome.LEFT_A_WORD, Outcome.LEFT_NO_WORD)
            .joinToString(" | ") { percent(this[it], needing) }

        fun changed(): String = percent(this[Outcome.CHANGED], plain, 2)
    }

    /**
     * The report: the sections of the measurement in section 7.14 of the design, under its numbers.
     *
     * @param margins the margins to compare; the first is the engine's
     * @param rareWords words the pack lacks, with their counts
     * @param traced plain spellings to say by name what becomes of them
     */
    fun report(margins: List<Double>, rareWords: List<Pair<String, Long>>, traced: List<String>): String {
        require(margins.isNotEmpty()) { "no margin to measure" }
        val out = StringBuilder()
        val first = margins[0]
        val groups = listOf("1 letter restored", "2 letters restored", "3 letters restored", "4 or more restored", LONG_WORDS)
        val all = margins.map { Tally() }
        val byGroup = margins.map { groups.associateWith { Tally() } }
        val unknownSentence = Tally()
        // Of the occurrences left as no word: what the most written reading would be.
        val mostWrittenRight = LongArray(margins.size)
        val mostWrittenOther = LongArray(margins.size)
        var untypable = 0L
        var occurrences = 0L
        var inList = 0L
        val needRestoring = ArrayList<String>()
        for ((word, count) in testWords) {
            occurrences += count
            val typed = layout.typed(word, plainLetters)
            if (typed == null) {
                untypable += count
                continue
            }
            val restored = word.indices.count { word[it] != typed[it] }
            if (restored > 0) {
                needRestoring.add(word)
                if (inOwnList(typed)) inList += count
            }
            val answer = keyboard.ask(typed, true)
            margins.forEachIndexed { m, margin ->
                val outcome = outcomeOf(word, typed, written(answer, margin))
                all[m].add(outcome, count)
                if (restored > 0) byGroup[m].getValue(groups[minOf(restored, 4) - 1]).add(outcome, count)
                if (word.length >= 11) byGroup[m].getValue(LONG_WORDS).add(outcome, count)
                if (outcome == Outcome.LEFT_NO_WORD && answer.restored) {
                    val most = answer.fixes.firstOrNull()?.text?.lowercase(locale)
                    if (most == word) mostWrittenRight[m] += count else if (most != null) mostWrittenOther[m] += count
                }
            }
            // Only a word of another language is treated otherwise where the sentence is not known.
            val elsewhere = if (isOtherWord(typed)) keyboard.ask(typed, false) else answer
            unknownSentence.add(outcomeOf(word, typed, written(elsewhere, first)), count)
        }
        val needing = all[0].needing

        out.appendLine("Plain typing on the ${layout.name} layout: what the engine makes of words typed in the plain letters of their keys.")
        out.appendLine("Every share is a share of occurrences. Held-back words: ${testWords.size} forms, $occurrences occurrences;")
        out.appendLine("$needing occurrences (${percent(needing, occurrences)}) need a letter restored, ${all[0].plain} need none,")
        out.appendLine("and $untypable have a letter this layout cannot type at all and are left out.")
        out.appendLine("The engine alone, asked as the keyboard asks it in a Turkish sentence with English added and an empty")
        out.appendLine("table of the user's words. What the keyboard's own corrector does on the phone is not in these numbers.")
        out.appendLine()

        out.appendLine("## 1. The space, typed without a wrong key")
        out.appendLine()
        out.appendLine("Of the occurrences that need a letter restored: written right, written as another word, or left. Left")
        out.appendLine("comes in two kinds: the typed letters are a word themselves (they stay on the phone too), or they are")
        out.appendLine("no word (there the keyboard's own corrector decides on the phone). Of the occurrences that need none: changed.")
        out.appendLine("Margin: a restored word is written if it is written that many times as often as the next reading.")
        out.appendLine()
        out.appendLine("| margin | right | another word | left: a word as typed | left: no word as typed | need none: changed |")
        out.appendLine("|---|---|---|---|---|---|")
        margins.forEachIndexed { m, margin -> out.appendLine("| ${number(margin)} | ${all[m].shares()} | ${all[m].changed()} |") }
        out.appendLine("| ${number(first)}, sentence not known | ${unknownSentence.shares()} | ${unknownSentence.changed()} |")
        out.appendLine()
        out.appendLine("\"Sentence not known\": the words before do not show a Turkish sentence, as at the start of one; a word of English stays there.")
        out.appendLine()
        out.appendLine("If the most written reading were written whatever the margin, the occurrences left as no word would be,")
        out.appendLine("as shares of all that need a letter restored:")
        margins.forEachIndexed { m, margin ->
            val left = all[m][Outcome.LEFT_NO_WORD]
            out.appendLine(
                "- at margin ${number(margin)}: right for ${percent(mostWrittenRight[m], needing)}, another word for ${percent(mostWrittenOther[m], needing)}, " +
                    "still left for ${percent(left - mostWrittenRight[m] - mostWrittenOther[m], needing)} (no reading is a complete word, or a word of English outside a Turkish sentence)",
            )
        }
        margins.forEachIndexed { m, margin ->
            out.appendLine()
            out.appendLine("Margin ${number(margin)}, by the number of letters restored and for long words:")
            out.appendLine()
            out.appendLine("| | share of those that need a letter | right | another word | left: a word as typed | left: no word as typed |")
            out.appendLine("|---|---|---|---|---|---|")
            for (group in groups) {
                val tally = byGroup[m].getValue(group)
                out.appendLine("| $group | ${percent(tally.needing, needing)} | ${tally.shares()} |")
            }
            out.appendLine()
            out.appendLine("Of the occurrences of 11 letters or more that need none: ${byGroup[m].getValue(LONG_WORDS).changed()} changed.")
        }
        out.appendLine()

        barSection(out)
        rareSection(out, rareWords, first)
        otherLanguageSection(out, first)
        ownListSection(out, first, inList, needing, traced)
        timeSection(out, needRestoring)
        return out.toString()
    }

    private fun barSection(out: StringBuilder) {
        fun row(name: String, saving: Pair<Double, Double>) =
            out.appendLine("| $name | ${"%.1f".format(Locale.ROOT, saving.first)}% | ${"%.1f".format(Locale.ROOT, saving.second)}% |")
        out.appendLine("## 2. The bar")
        out.appendLine()
        out.appendLine("The typist of the first measurement: taps a form whenever that is cheaper than typing on; the space comes by")
        out.appendLine("itself after a form that ends the word at least half the time, and the bar then still offers continuations.")
        out.appendLine("The bar's three slots come from this engine. Typing actions saved against typing every letter and the space:")
        out.appendLine()
        out.appendLine("| layout | saved | for words of 11 letters or more |")
        out.appendLine("|---|---|---|")
        row("${layout.name}, typed plain", barSaving(layout))
        row(Layout.TURKISH_Q.name, barSaving(Layout.TURKISH_Q))
        out.appendLine()
        out.appendLine("On the ${layout.name} layout the typist's letters are all plain, also those of a form that was tapped.")
        out.appendLine()
    }

    private fun rareSection(out: StringBuilder, rareWords: List<Pair<String, Long>>, margin: Double) {
        val names = listOf("all", "their own letters are plain", "they have a letter the layout lacks")
        val asked = LongArray(names.size)
        // changed, by how often the written word is counted
        val changed = Array(names.size) { LongArray(RARE_BUCKETS.size + 1) }
        var words = 0
        for ((raw, count) in rareWords) {
            val word = engine.normalized(raw) ?: continue
            val typed = layout.typed(word, plainLetters) ?: continue
            if (engine.wordCount(typed) > 0) continue
            words++
            val written = written(keyboard.ask(typed, true), margin)
            val kinds = intArrayOf(0, if (typed == word) 1 else 2)
            for (kind in kinds) asked[kind] += count
            if (written == null || written == typed) continue
            val times = engine.wordCount(written)
            val bucket = RARE_BUCKETS.indexOfFirst { times < it }.let { if (it < 0) RARE_BUCKETS.size else it }
            for (kind in kinds) changed[kind][bucket] += count
        }
        out.appendLine("## 3. Words the pack lacks, typed plain")
        out.appendLine()
        out.appendLine("The words of the full list seen fewer than three times that this layout can type and that the pack does not")
        out.appendLine("know as typed: $words words, ${asked[0]} occurrences. The pack lacks the word that was meant, so every change")
        out.appendLine("is a wrong one. In a Turkish sentence, margin ${number(margin)}; the columns after the first say how often the written word is counted.")
        out.appendLine()
        out.appendLine("| | changed | under 10 | under 100 | under 1,000 | 1,000 or more | occurrences |")
        out.appendLine("|---|---|---|---|---|---|---|")
        names.forEachIndexed { kind, name ->
            out.appendLine("| $name | ${percent(changed[kind].sum(), asked[kind])} | ${changed[kind].joinToString(" | ") { percent(it, asked[kind]) }} | ${asked[kind]} |")
        }
        out.appendLine()
    }

    /** One line of a list of collisions: what was typed, what the space writes, how often that is counted. */
    private class Collision(val typed: String, val written: String, val count: Long) {
        override fun toString() = "$typed → $written ($count)"
    }

    /** What a restore makes of [typed] in a Turkish sentence, if the space writes it; null if nothing is restored. */
    private fun restoredTo(typed: String, shown: String, margin: Double): Collision? {
        val answer = keyboard.ask(typed, true)
        if (!answer.restored) return null
        val written = written(answer, margin) ?: return null
        return Collision(shown, written, engine.wordCount(written))
    }

    private fun StringBuilder.appendList(collisions: List<Collision>) {
        val sorted = collisions.sortedWith(compareByDescending<Collision> { it.count }.thenBy { it.typed })
        appendLine("The first ${minOf(LISTED, sorted.size)} of ${sorted.size}, by how often the written word is counted:")
        appendLine()
        for (collision in sorted.take(LISTED)) appendLine(collision.toString())
        if (sorted.size > LISTED) {
            appendLine()
            appendLine("By that count: ${sorted.count { it.count >= 1000 }} at 1,000 or more, ${sorted.count { it.count in 100..999 }} from 100, ${sorted.count { it.count in 10..99 }} from 10, ${sorted.count { it.count < 10 }} under 10.")
        }
    }

    private fun otherLanguageSection(out: StringBuilder, margin: Double) {
        val words = otherWords.filter { it.length >= 3 && layout.typed(it, emptyMap()) == it }
        val collisions = words.mapNotNull { restoredTo(it, it, margin) }
        // Outside a Turkish sentence the rule writes only the common ones ([FixRule.restoreOtherFrom]).
        val anywhere = collisions.filter { written(keyboard.ask(it.typed, false), margin) != null }
            .sortedWith(compareByDescending<Collision> { it.count }.thenBy { it.typed })
        val staying = collisions.size - anywhere.size
        out.appendLine("## 4. Words of the other language that a restore changes")
        out.appendLine()
        out.appendLine("Of the ${words.size} words of at least three letters in the keyboard's dictionary of the other language that this")
        out.appendLine("layout types as they are: ${collisions.size} are written as a word of the pack when the words before show a")
        out.appendLine("Turkish sentence (margin ${number(margin)}). Where they do not, as at the start of a sentence, ${anywhere.size} of them ${if (anywhere.size == 1) "is" else "are"} written all the same,")
        out.appendLine("because the written word is counted ${keyboard.rule.restoreOtherFrom} times or more in the pack; the other $staying ${if (staying == 1) "stays" else "stay"}.")
        if (anywhere.isNotEmpty()) {
            out.appendLine()
            out.appendLine("Written outside a Turkish sentence too: ${anywhere.joinToString(", ")}")
            out.appendLine()
        }
        out.appendList(collisions)
        out.appendLine()
    }

    private fun ownListSection(out: StringBuilder, margin: Double, inList: Long, needing: Long, traced: List<String>) {
        // Entries that are plain as spelled and that the pack does not count: names, for the most part.
        var plainEntries = 0
        val collisions = ArrayList<Collision>()
        for (entry in ownList) {
            val small = engine.normalized(entry) ?: continue
            if (layout.typed(small, emptyMap()) != small || engine.wordCount(small) > 0) continue
            plainEntries++
            restoredTo(small, entry, margin)?.let(collisions::add)
        }
        out.appendLine("## 5. The keyboard's own word list of the language")
        out.appendLine()
        out.appendLine("Of the occurrences that need a letter restored, ${percent(inList, needing)} are spelled plain like an entry of that list:")
        out.appendLine("the keyboard takes those plain letters for a word as typed.")
        out.appendLine()
        out.appendLine("Entries of the list that are plain as spelled and that the pack does not count: $plainEntries. A restore changes")
        out.appendLine("${collisions.size} of them in a Turkish sentence (margin ${number(margin)}).")
        out.appendList(collisions)
        if (traced.isNotEmpty()) {
            out.appendLine()
            out.appendLine("By name (\"kept\": the engine tells the keyboard not to correct the word, as 0.8.0 asks and as a keyboard that restores asks):")
            for (raw in traced) {
                val typed = engine.normalized(raw) ?: continue
                val answer = keyboard.ask(typed, true)
                val keptBefore = personal.keepsAsTyped(typed, true, isOtherWord)
                val taps = typed.map { letter -> layout.centres[letter]?.let { Tap(it.first, it.second) } }
                val keptNow = personal.keepsAsTyped(typed, true, isOtherWord, layout.tapModel(plainLetters = plainLetters).reading(taps, keyboard.rule), true)
                val written = written(answer, margin)
                out.appendLine(
                    "- $typed: ${if (inOwnList(typed)) "in the list" else "not in the list"}; the pack counts it ${engine.wordCount(typed)} times; " +
                        "kept as typed before: ${yesNo(keptBefore)}, now: ${yesNo(keptNow)}; " + if (written == null) "the space leaves it" else "the space writes $written",
                )
            }
        }
        out.appendLine()
    }

    private fun timeSection(out: StringBuilder, needRestoring: List<String>) {
        val longest = needRestoring.sortedWith(compareByDescending<String> { it.length }.thenBy { it }).take(TIMED)
        val turkishKeys = Keyboard(Layout.TURKISH_Q)
        fun starts(words: List<String>) = words.flatMap { word -> (1..word.length).map { word.substring(0, it) } }
        val plain = longest.mapNotNull { layout.typed(it, plainLetters) }
        val own = longest.filter { Layout.TURKISH_Q.typed(it, plainLetters) == it }
        out.appendLine("## 7. Time per answer")
        out.appendLine()
        out.appendLine("The ${longest.size} longest held-back words that need a letter restored, each asked once after a warm-up, on this PC:")
        out.appendLine("- typed plain on the ${layout.name} layout: ${times(plain) { keyboard.ask(it, true) }}")
        out.appendLine("- typed with their own letters on the ${Layout.TURKISH_Q.name} layout: ${times(own) { turkishKeys.ask(it, true) }}")
        out.appendLine("And every start of those words, as the bar asks while they are typed:")
        out.appendLine("- plain on the ${layout.name} layout: ${times(starts(plain)) { keyboard.ask(it, true) }}")
        out.appendLine("- their own letters on the ${Layout.TURKISH_Q.name} layout: ${times(starts(own)) { turkishKeys.ask(it, true) }}")
    }

    /** The median and the slowest of one answer for each of [texts], after one pass to warm up. */
    private fun times(texts: List<String>, ask: (String) -> Unit): String {
        if (texts.isEmpty()) return "nothing to time"
        for (text in texts) ask(text)
        val millis = texts.map { text ->
            val start = System.nanoTime()
            ask(text)
            (System.nanoTime() - start) / 1e6
        }.sorted()
        return "median ${"%.3f".format(Locale.ROOT, millis[millis.size / 2])} ms, slowest ${"%.3f".format(Locale.ROOT, millis.last())} ms (${texts.size} answers)"
    }

    private companion object {
        const val LONG_WORDS = "11 letters or more"
        const val LISTED = 60
        const val TIMED = 2000
        const val BAR_SLOTS = 3

        /** The automatic space comes after a tapped form that ends the word at least this often. */
        const val AUTO_SPACE_FROM = 0.5

        /** A written word counted fewer times than these falls in the bucket of that number. */
        val RARE_BUCKETS = longArrayOf(10, 100, 1000)

        fun percent(part: Long, whole: Long, digits: Int = 1): String =
            "%.${digits}f%%".format(Locale.ROOT, if (whole == 0L) 0.0 else 100.0 * part / whole)

        /** 3 for 3.0, 2.5 for 2.5. */
        fun number(value: Double): String = if (value == Math.floor(value)) value.toLong().toString() else value.toString()

        fun yesNo(value: Boolean) = if (value) "yes" else "no"
    }
}
