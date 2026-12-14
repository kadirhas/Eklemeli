package suffixchain.cli

import suffixchain.engine.CompiledPack
import suffixchain.engine.EngineOptions
import suffixchain.engine.FixRule
import suffixchain.engine.Name
import suffixchain.engine.Names
import suffixchain.engine.PersonalEngine
import suffixchain.engine.SuffixEngine
import suffixchain.engine.Tap
import java.io.File
import java.util.Locale

/**
 * Measures what the space makes of typed words once the engine reads the names of the pack
 * (design 7.16): ordinary words that must stay as they are, and names typed in one piece with
 * their suffix that should get their capital and mark. Every share is a share of occurrences
 * unless a list is named: each word counts as often as it occurs.
 *
 * The engine is asked as the keyboard asks it with the pack's language first and others added:
 * in a sentence of the pack's language, with an empty personal table. The keyboard's own
 * corrector is not part of this.
 *
 * @param testWords the held-back words with their counts
 * @param fullList every word of the text collection with its count, the ones the pack lacks included
 * @param otherLists the keyboard's dictionaries of the other languages, each under its language tag: every word as
 *     spelled there, with the number the list gives it for how common it is (0 to 255)
 * @param ownList the words of the keyboard's own dictionary of the pack's language, as spelled there
 * @param candidates every word the model builder took for a name, with its count
 * @param leastFormCount a name's form is typed in sections 3 to 5 if it is counted at least this often
 * @param fingerSample how many of the most frequent words, and of the most frequent forms, the finger types
 * @param plainSample how many of the most frequent forms are typed plain
 * @param smallFrom a name that is a word of another language in small letters is held back if that word's number
 *     is at least this; a rarer word lets the name through
 */
class NameEval(
    pack: CompiledPack,
    private val testWords: List<Pair<String, Long>>,
    private val fullList: List<Pair<String, Long>>,
    private val otherLists: List<Pair<String, Map<String, Int>>>,
    private val ownList: Set<String>,
    private val candidates: List<Candidate>,
    private val locale: Locale = Locale.forLanguageTag("tr"),
    private val leastFormCount: Long = 2,
    private val fingerSample: Int = 40_000,
    private val plainSample: Int = 100_000,
    private val smallFrom: Int = Names.SMALL_WORD_HOLDS_FROM,
) {
    /** A word the model builder took for a name: [plain] if it is read from joined letters, [struck] if it was struck by hand. */
    class Candidate(val letters: String, val spelling: String, val count: Long, val plain: Boolean, val struck: Boolean)

    /** The report and the lists for reading, each under its file name. */
    class Report(val text: String, val files: Map<String, String>)

    private val pack = pack
    private val engine = SuffixEngine(pack, EngineOptions(slots = Replay.SLOTS))
    private val personal = PersonalEngine(engine, slots = Replay.SLOTS)
    private val plainLetters = engine.plainLetters
    private val names = engine.names
    private val mark = names.mark
    private val allNames: List<Name> = names.encode().split('\n').drop(1).filter { it.isNotEmpty() }.map(Names::decodeName)
    private val plainNames: List<Name> = allNames.filter { !it.onlyTypedMark }.sortedWith(compareByDescending<Name> { it.count }.thenBy { it.letters })
    private val isOtherWord: (String) -> Boolean = DictWords.asker(otherLists.map { it.second.keys })

    /** As the keyboard asks since 0.11.0: only a small word counted at least [smallFrom] holds its name back. */
    private val isOtherSmallWord: (String) -> Boolean = DictWords.smallAsker(otherLists.map { it.second }, smallFrom)

    /** As the first half measured: any small word of another language holds its name back. */
    private val isAnySmallWord: (String) -> Boolean = { word -> otherLists.any { word in it.second } }

    /** What the space writes: null if it leaves the typed letters; [isName] if what it writes is a name of the pack or a form of one. */
    private class Written(val text: String?, val isName: Boolean)

    /** A keyboard with the keys of [layout], asking the engine under [rule]; [small] says which small words hold a name back. */
    private inner class Keyboard(val layout: Layout, val rule: FixRule, val small: (String) -> Boolean = isOtherSmallWord) {
        private val model = layout.tapModel(plainLetters = plainLetters, partners = if (layout === Layout.TURKISH_Q) TurkishQ.partners else emptyMap())

        /** The engine's answer for [typed], small letters of this layout; without [taps] each is tapped in the middle of its key. */
        fun ask(typed: String, taps: List<Tap?>? = null): PersonalEngine.Answer {
            val at = taps ?: typed.map { letter -> layout.centres[letter]?.let { Tap(it.first, it.second) } }
            return personal.suggest(typed, true, isOtherWord, model.reading(at, rule), true, inOwnList(typed), small)
        }

        /** A restored word and a name by the rule's margins; any other fix as the rule has it, and never for typed letters that are a word. */
        fun write(typed: String, taps: List<Tap?>? = null): Written {
            val answer = ask(typed, taps)
            val fix = when {
                answer.restored -> answer.clearFix()
                answer.typedIsWord -> null
                else -> answer.clearFix()
            }
            if (fix == null || fix.text == typed) return NOTHING
            return Written(fix.text, answer.fixes.firstOrNull { it.text == fix.text }?.isName == true)
        }
    }

    private val turkish = Keyboard(Layout.TURKISH_Q, FixRule.KEYBOARD)
    private val turkishNames = Keyboard(Layout.TURKISH_Q, FixRule.NAMES)
    private val turkishAnySmall = Keyboard(Layout.TURKISH_Q, FixRule.NAMES, isAnySmallWord)
    private val turkishSwitch = Keyboard(Layout.TURKISH_Q, FixRule.NAMES.copy(namesInTypos = true))
    private val turkishTypoFirst = Keyboard(Layout.TURKISH_Q, FixRule.NAMES.copy(namesInTypos = true, typoBeforeName = true))
    private val us = Keyboard(Layout.US, FixRule.PLAIN)
    private val usNames = Keyboard(Layout.US, FixRule.PLAIN_NAMES)
    private val usTypoFirst = Keyboard(Layout.US, FixRule.PLAIN_NAMES.copy(namesInTypos = true, typoBeforeName = true))

    /** As the keyboard asks its own dictionary: as typed, or with only the first letter capital. */
    private fun inOwnList(small: String): Boolean = small in ownList || small.replaceFirstChar { it.titlecase(locale) } in ownList

    /** True if [word] is typed on the Turkish layout as it stands, in letters the engine reads. */
    private fun typable(word: String): Boolean = engine.normalized(word) == word && Layout.TURKISH_Q.typed(word, plainLetters) == word

    private enum class Kind(val label: String) {
        WITH_MARK("a name with a chain that takes the mark"),
        ALONE("a name alone"),
        WITHOUT_MARK("a name with a chain without the mark"),
    }

    /** The kind of the name form [written] for the small letters [typed]. */
    private fun kindOf(typed: String, written: String): Kind = when {
        mark != null && mark in written -> Kind.WITH_MARK
        names.find(typed)?.let { !it.onlyTypedMark && it.spelling == written } == true -> Kind.ALONE
        else -> Kind.WITHOUT_MARK
    }

    /** The name of the pack that [written] is a form of, for the joined small letters [typed]. */
    private fun nameOf(typed: String, written: String): Name? {
        for (cut in typed.length downTo 2) {
            val name = names.find(typed.substring(0, cut))?.takeIf { !it.onlyTypedMark } ?: continue
            if (engine.nameForm(name, typed.substring(cut), typedMark = false)?.written == written) return name
        }
        return null
    }

    /** One line of a list: what was typed, what the space writes, and a count. */
    private class Line(val typed: String, val written: String, val count: Long) {
        override fun toString() = "$typed → $written ($count)"
    }

    private fun List<Line>.mostFrequent(limit: Int): List<Line> = sortedWith(compareByDescending<Line> { it.count }.thenBy { it.typed }).take(limit)

    private fun StringBuilder.appendLines(lines: List<Line>, limit: Int) {
        if (lines.isEmpty()) return
        appendLine()
        appendLine("The ${minOf(limit, lines.size)} most frequent of ${lines.size}:")
        appendLine()
        for (line in lines.mostFrequent(limit)) appendLine("- $line")
    }

    /**
     * The typist of the first measurement (design 7.4) on the held-back words, the bar's three
     * slots coming from this engine under [rule] on the Turkish layout: typing actions saved, in
     * percent, in all and for words of 11 letters or more.
     */
    fun barSaving(rule: FixRule, shown: MutableMap<String, List<String>>? = null): Pair<Double, Double> {
        val reading = Layout.TURKISH_Q.tapModel(plainLetters = plainLetters, partners = TurkishQ.partners).reading(emptyList(), rule)
        val bar = { typed: String ->
            personal.suggest(typed, true, { false }, reading).suggestions.map { it.text }.take(BAR_SLOTS).also { shown?.put(typed, it) }
        }
        val saved = Eval.cheapest(testWords, bar, { engine.endShare(it) >= AUTO_SPACE_FROM }, tapsAfterAutoSpace = true)
        return saved.first to saved.second
    }

    fun report(): Report {
        val out = StringBuilder()
        val files = LinkedHashMap<String, String>()
        out.appendLine("Names at the space: what the engine makes of typed words once it reads the names of the pack.")
        out.appendLine("Every share is a share of occurrences unless a list is named. The engine alone, asked as the keyboard")
        out.appendLine("asks it in a Turkish sentence, with ${otherLists.joinToString(" and ") { it.first }} added and an empty table of the user's words.")
        out.appendLine("What the keyboard's own corrector does on the phone is not in these numbers.")
        out.appendLine("\"Both switches\": the rule with names, with names also in the typo search and a clear typo fix before a name.")
        out.appendLine()
        listSection(out, files)
        ordinarySection(out)
        val forms = joinedSection(out, files)
        fingerSection(out, forms)
        plainSection(out, forms)
        listsSection(out, files)
        timeSection(out, forms)
        smallWordSection(out, files)
        everydaySection(out, files)
        return Report(out.toString(), files)
    }

    // ---- 1 -----------------------------------------------------------------------------------

    private fun listSection(out: StringBuilder, files: MutableMap<String, String>) {
        val double = allNames.filter { it.onlyTypedMark }.sortedWith(compareByDescending<Name> { it.count }.thenBy { it.letters })
        out.appendLine("## 1. The list")
        out.appendLine()
        out.appendLine("The pack holds ${plainNames.size} names that are read from joined letters, and ${double.size} double words: words that are")
        out.appendLine("a name and something else, read as a name only behind a typed mark.")
        out.appendLine()
        if (candidates.isEmpty()) {
            out.appendLine("No table of the builder's candidates lies beside the pack: the list is not counted at other least counts.")
        } else {
            out.appendLine("Names read from joined letters that the pack would hold at a least count, those struck by hand left out")
            out.appendLine("(${candidates.count { it.plain && it.struck }} are struck):")
            out.appendLine()
            out.appendLine("| least count | names |")
            out.appendLine("|---|---|")
            for (least in LEAST_COUNTS) out.appendLine("| $least | ${candidates.count { it.plain && !it.struck && it.count >= least }} |")
        }
        out.appendLine()
        out.appendLine("Files: $TOP_FILE, the $TOP_LISTED most frequent names with their counts; $DOUBLE_FILE, the $DOUBLE_LISTED most frequent")
        out.appendLine("double words, by the one count each shares with the ordinary word.")
        out.appendLine()
        files[TOP_FILE] = plainNames.take(TOP_LISTED).joinToString("") { "${it.spelling}\t${it.count}\n" }
        files[DOUBLE_FILE] = double.take(DOUBLE_LISTED).joinToString("") { "${it.spelling}\t${it.count}\n" }
    }

    // ---- 2 -----------------------------------------------------------------------------------

    /** Words typed as they are, without and with names. */
    private inner class TextTally {
        var asked = 0L
        var left = 0L
        var changedWithout = 0L
        var differs = 0L
        var differsSwitched = 0L
        var otherwise = 0L
        val byKind = LongArray(Kind.values().size)
        val changed = ArrayList<Line>()

        fun add(word: String, count: Long) {
            if (!typable(word)) {
                left += count
                return
            }
            asked += count
            val before = turkish.write(word)
            val after = turkishNames.write(word)
            if (before.text != null) changedWithout += count
            if (turkishTypoFirst.write(word).text != before.text) differsSwitched += count
            if (after.text == before.text) return
            differs += count
            changed.add(Line(word, after.text ?: "left as typed", count))
            if (after.isName && after.text != null) byKind[kindOf(word, after.text).ordinal] += count else otherwise += count
        }

        fun row(name: String) = "| $name | $asked | $changedWithout | $differs | ${percent(differs, asked, 2)} | $differsSwitched |"

        fun kinds(): String = Kind.values().joinToString("; ") { "${it.label}: ${byKind[it.ordinal]}" } + "; anything else: $otherwise"
    }

    private fun ordinarySection(out: StringBuilder) {
        val held = TextTally()
        for ((word, count) in testWords) held.add(word, count)
        val rare = TextTally()
        for ((word, count) in fullList) if (count < SEEN_FROM && !engine.knows(word)) rare.add(word, count)
        out.appendLine("## 2. Ordinary text")
        out.appendLine()
        out.appendLine("Every word typed as it is on the Turkish layout, each tap in the middle of its key. \"Changed without names\":")
        out.appendLine("occurrences the space changes under today's rule. \"With names: another outcome\": occurrences for which the")
        out.appendLine("rule with names writes something else than today's rule. The text is in small letters and without marks, so")
        out.appendLine("a changed word may be a name that was meant; the lists are for reading.")
        out.appendLine()
        out.appendLine("| | occurrences | changed without names | with names: another outcome | share | with both switches: another outcome |")
        out.appendLine("|---|---|---|---|---|---|")
        out.appendLine(held.row("held-back text"))
        out.appendLine(rare.row("full list, seen fewer than $SEEN_FROM times"))
        out.appendLine()
        out.appendLine("The held-back text holds the words the builder reads, and letters that are a word or form of the pack are never")
        out.appendLine("read as a name: its row is small nearly by construction and is a check. What names change in ordinary text")
        out.appendLine("shows in the rare words here and in section 3 (a).")
        out.appendLine()
        out.appendLine("Left out, with a letter that the layout or the engine does not have: ${held.left} and ${rare.left} occurrences.")
        out.appendLine()
        out.appendLine("Held-back text, what the changed words become, by occurrences: ${held.kinds()}.")
        out.appendLines(held.changed, LISTED)
        out.appendLine()
        out.appendLine("Words of the full list seen fewer than $SEEN_FROM times, by occurrences: ${rare.kinds()}.")
        out.appendLines(rare.changed, LISTED)
        out.appendLine()
        val shownWithout = HashMap<String, List<String>>()
        val shownWith = HashMap<String, List<String>>()
        val without = barSaving(FixRule.KEYBOARD, shownWithout)
        val with = barSaving(FixRule.NAMES, shownWith)
        val differing = shownWithout.filter { (typed, bar) -> shownWith[typed].let { it != null && it != bar } }
        fun f(saving: Pair<Double, Double>) = "${"%.4f".format(Locale.ROOT, saving.first)}% in all, ${"%.4f".format(Locale.ROOT, saving.second)}% for words of 11 letters or more"
        out.appendLine("The bar, by the typist of the first measurement on the held-back text (typing actions saved against typing")
        out.appendLine("every letter and the space, three slots):")
        out.appendLine("- without names: ${f(without)}")
        out.appendLine("- with names: ${f(with)}")
        out.appendLine(if (without == with) "The saving is the same with names as without." else "The saving is NOT the same with names as without.")
        out.appendLine("The three slots differ for ${differing.size} of the ${shownWithout.size} starts and forms the typist asked about.")
        if (differing.isNotEmpty()) {
            out.appendLine()
            out.appendLine("The first $BARS_LISTED by their letters, without names and with:")
            out.appendLine()
            for (typed in differing.keys.sorted().take(BARS_LISTED)) out.appendLine("- $typed: ${differing.getValue(typed).joinToString(", ")} | ${shownWith.getValue(typed).joinToString(", ")}")
        }
        out.appendLine()
    }

    // ---- 3 -----------------------------------------------------------------------------------

    /** A form of a name: the joined small letters, how it is written, and its count. */
    private class Form(val typed: String, val written: String, val count: Long, val name: Name)

    private enum class Outcome { RIGHT, WRONG, LEFT }

    private fun outcomeOf(written: Written, meant: String): Outcome = when (written.text) {
        null -> Outcome.LEFT
        meant -> Outcome.RIGHT
        else -> Outcome.WRONG
    }

    private class Tally {
        val counts = LongArray(Outcome.values().size)
        val all: Long get() = counts.sum()

        fun add(outcome: Outcome, count: Long) {
            counts[outcome.ordinal] += count
        }

        operator fun get(outcome: Outcome): Long = counts[outcome.ordinal]

        fun cells(): String = Outcome.values().joinToString(" | ") { percent(counts[it.ordinal], all) }
    }

    /**
     * Every name read from joined letters with every chain of its class that is spelled with the
     * mark, counted at least [leastFormCount] times; most frequent first. Each as it is meant to
     * be written: without the mark for a name that takes none ([Name.noMark]).
     */
    private fun markedForms(): Pair<List<Form>, Long> {
        val rule = pack.stemRule
        val mark = mark
        if (rule == null || mark == null) return emptyList<Form>() to 0L
        val chains = HashMap<Char, List<String>>()
        val forms = ArrayList<Form>()
        var below = 0L
        for (name in plainNames) {
            val harmony = rule.harmonyOf(name.letters)
            if (harmony < 0) continue
            val start = "${rule.nameMark(harmony, rule.endingOf(name.letters))}$mark"
            val rests = chains.getOrPut(start[0]) {
                ArrayList<String>().also { found -> pack.forEachFormWithPrefix(start) { form, ends -> if (ends > 0 && form.length > 2) found.add(form.substring(2)) } }
            }
            for (rest in rests) {
                val form = engine.nameForm(name, rest, typedMark = true) ?: continue
                val meant = if (name.noMark) form.written.replace(mark.toString(), "") else form.written
                if (form.count < leastFormCount) below++ else forms.add(Form(name.letters + rest, meant, form.count, name))
            }
        }
        forms.sortWith(compareByDescending<Form> { it.count }.thenBy { it.typed })
        return forms to below
    }

    private fun joinedSection(out: StringBuilder, files: MutableMap<String, String>): List<Form> {
        // (a) the joined forms the word list itself holds
        var words = 0
        var occurrences = 0L
        val kindWords = IntArray(Kind.values().size)
        val kindOccurrences = LongArray(Kind.values().size)
        var otherWords = 0
        var otherOccurrences = 0L
        val joined = ArrayList<Line>()
        var switchedWords = 0
        var switchedOccurrences = 0L
        for ((word, count) in fullList) {
            if (count < SEEN_FROM || engine.knows(word) || !typable(word)) continue
            words++
            occurrences += count
            if (turkishTypoFirst.write(word).isName) {
                switchedWords++
                switchedOccurrences += count
            }
            val written = turkishNames.write(word)
            val text = written.text ?: continue
            if (!written.isName) {
                otherWords++
                otherOccurrences += count
                continue
            }
            val kind = kindOf(word, text).ordinal
            kindWords[kind]++
            kindOccurrences[kind] += count
            joined.add(Line(word, text, count))
        }
        out.appendLine("## 3. Names typed joined")
        out.appendLine()
        out.appendLine("The collection has no text with marks, so two stand-ins.")
        out.appendLine()
        out.appendLine("(a) $words words of the full list ($occurrences occurrences) are seen $SEEN_FROM times or more, are typed on the Turkish layout")
        out.appendLine("as they are, and are no word of the pack. Of these the rule with names writes:")
        out.appendLine()
        out.appendLine("| | words | occurrences |")
        out.appendLine("|---|---|---|")
        for (kind in Kind.values()) out.appendLine("| ${kind.label} | ${kindWords[kind.ordinal]} | ${kindOccurrences[kind.ordinal]} |")
        out.appendLine("| all | ${kindWords.sum()} | ${kindOccurrences.sum()} (${percent(kindOccurrences.sum(), occurrences)}) |")
        out.appendLine()
        if (otherWords > 0) out.appendLine("Another $otherWords words ($otherOccurrences occurrences) are changed into a word that is no name, as today.")
        out.appendLine("With both switches the rule writes $switchedWords words ($switchedOccurrences occurrences) as a name.")
        out.appendLine("File: $JOINED_FILE, the $JOINED_LISTED most frequent with what is written.")
        out.appendLine()
        files[JOINED_FILE] = joined.mostFrequent(JOINED_LISTED).joinToString("") { "${it.typed}\t${it.written}\t${it.count}\n" }

        // (b) every name with every chain that takes the mark
        val (forms, below) = markedForms()
        val tally = Tally()
        val anySmall = Tally()
        val otherwise = ArrayList<Line>()
        val left = ArrayList<Line>()
        val reasons = LinkedHashMap<String, Long>()
        for (form in forms) {
            anySmall.add(outcomeOf(turkishAnySmall.write(form.typed), form.written), form.count)
            val written = turkishNames.write(form.typed)
            val outcome = outcomeOf(written, form.written)
            tally.add(outcome, form.count)
            when (outcome) {
                Outcome.RIGHT -> {}
                Outcome.WRONG -> otherwise.add(Line(form.typed, "${written.text}, for ${form.written}", form.count))
                Outcome.LEFT -> {
                    left.add(Line(form.typed, "left, for ${form.written}", form.count))
                    val reason = when {
                        engine.knows(form.typed) -> "the joined letters are a word or form of the pack"
                        isOtherWord(form.typed) -> "the joined letters are a word of another language"
                        isOtherSmallWord(form.name.letters) -> "the name is a word of another language in small letters, counted at least $smallFrom there"
                        else -> "another reading is as likely, or the form without the mark is more frequent"
                    }
                    reasons[reason] = (reasons[reason] ?: 0L) + form.count
                }
            }
        }
        out.appendLine("(b) Every name with every chain of its class that takes the mark, typed joined: ${forms.size} forms counted at least")
        out.appendLine("$leastFormCount times ($below rarer forms are left out). Each form weighs as often as it is estimated to be written, ${tally.all} in all.")
        out.appendLine()
        out.appendLine("A name that is a word of another language in small letters is held back: in the first column only if that")
        out.appendLine("word is counted at least $smallFrom in its list (the keyboard's rule), in the second whatever its number.")
        out.appendLine()
        out.appendLine("| | a small word counted $smallFrom or more holds | any small word holds |")
        out.appendLine("|---|---|---|")
        out.appendLine("| written right | ${percent(tally[Outcome.RIGHT], tally.all)} | ${percent(anySmall[Outcome.RIGHT], anySmall.all)} |")
        out.appendLine("| written otherwise | ${percent(tally[Outcome.WRONG], tally.all, 2)} | ${percent(anySmall[Outcome.WRONG], anySmall.all, 2)} |")
        out.appendLine("| left | ${percent(tally[Outcome.LEFT], tally.all)} | ${percent(anySmall[Outcome.LEFT], anySmall.all)} |")
        if (reasons.isNotEmpty()) {
            out.appendLine()
            out.appendLine("Why a form is left, as shares of all:")
            for ((reason, count) in reasons.entries.sortedByDescending { it.value }) out.appendLine("- $reason: ${percent(count, tally.all)}")
        }
        if (otherwise.isNotEmpty()) {
            out.appendLine()
            out.append("Written otherwise.")
            out.appendLines(otherwise, FORMS_LISTED)
        }
        if (left.isNotEmpty()) {
            out.appendLine()
            out.append("Left.")
            out.appendLines(left, FORMS_LISTED)
        }
        out.appendLine()
        return forms
    }

    // ---- 4 -----------------------------------------------------------------------------------

    private val finger = Finger(FINGER_SPREAD)

    /** [word] typed by the finger with exactly one tap on another key than the one aimed at; null if no draw is such. */
    private fun withOneWrongKey(word: String): Finger.Typed? {
        for (attempt in 0 until WRONG_KEY_TRIES) {
            val typed = finger.type(word, attempt) ?: return null
            if (typed.wrong == 1) return typed
        }
        return null
    }

    private fun fingerSection(out: StringBuilder, forms: List<Form>) {
        val ordinary = testWords.filter { (word, _) -> word.length >= SHORTEST && typable(word) && engine.wordCount(word) > 0 }
            .sortedWith(compareByDescending<Pair<String, Long>> { it.second }.thenBy { it.first })
        val words = ordinary.take(fingerSample)
        val keyboards = listOf(
            "today's rule" to turkish, "with names" to turkishNames, "with names, also in the typo search" to turkishSwitch,
            "the same, a clear typo fix before a name" to turkishTypoFirst,
        )
        val wordTallies = keyboards.map { Tally() }
        val asName = LongArray(keyboards.size)
        var wordFixes = 0L
        var wordBreaks = 0L
        val brokenWords = ArrayList<Line>()
        for ((word, count) in words) {
            val typed = withOneWrongKey(word) ?: continue
            val outcomes = keyboards.mapIndexed { k, (_, keyboard) ->
                val written = keyboard.write(typed.letters, typed.taps)
                val outcome = outcomeOf(written, word)
                wordTallies[k].add(outcome, count)
                if (written.isName) asName[k] += count
                if (k == 2 && written.isName) brokenWords.add(Line(typed.letters, "${written.text}, for $word", count))
                outcome
            }
            if (fixes(outcomes[1], outcomes[2])) wordFixes += count
            if (breaks(outcomes[1], outcomes[2])) wordBreaks += count
        }
        val sample = forms.take(fingerSample)
        val formTallies = keyboards.map { Tally() }
        var formFixes = 0L
        var formBreaks = 0L
        for (form in sample) {
            val typed = withOneWrongKey(form.typed) ?: continue
            val outcomes = keyboards.mapIndexed { k, (_, keyboard) ->
                outcomeOf(keyboard.write(typed.letters, typed.taps), form.written).also { formTallies[k].add(it, form.count) }
            }
            if (fixes(outcomes[1], outcomes[2])) formFixes += form.count
            if (breaks(outcomes[1], outcomes[2])) formBreaks += form.count
        }
        // The same forms typed with every tap on its key, scattered around the middle: what a clear typo fix takes from the names.
        val cleanTallies = keyboards.map { Tally() }
        for (form in sample) {
            val typed = finger.typeCleanly(form.typed, WRONG_KEY_TRIES) ?: continue
            keyboards.forEachIndexed { k, (_, keyboard) -> cleanTallies[k].add(outcomeOf(keyboard.write(typed.letters, typed.taps), form.written), form.count) }
        }
        val heldBack = testWords.sumOf { it.second }
        val collection = fullList.sumOf { it.second }
        val times = if (heldBack == 0L) 0.0 else collection.toDouble() / heldBack

        out.appendLine("## 4. With a finger")
        out.appendLine()
        out.appendLine("The simulated finger of the tap measurement on the Turkish layout (scatter ${"%.2f".format(Locale.ROOT, FINGER_SPREAD)} of a key width): each word typed once,")
        out.appendLine("in a draw with exactly one tap on a neighbouring key.")
        out.appendLine()
        out.appendLine("Ordinary words: the ${words.size} most frequent held-back words of at least $SHORTEST letters that the pack has")
        out.appendLine("(${percent(words.sumOf { it.second }, ordinary.sumOf { it.second })} of the occurrences of all such words). Shares of the ${wordTallies[0].all} occurrences typed:")
        out.appendLine()
        out.appendLine("| rule | fixed right | fixed wrong | left | written as a name or a name's form |")
        out.appendLine("|---|---|---|---|---|")
        keyboards.forEachIndexed { k, (name, _) -> out.appendLine("| $name | ${wordTallies[k].cells()} | ${percent(asName[k], wordTallies[k].all, 3)} (${asName[k]}) |") }
        if (brokenWords.isNotEmpty()) {
            out.appendLine()
            out.append("Ordinary words written as a name with the typo search switched on.")
            out.appendLines(brokenWords, FORMS_LISTED)
        }
        out.appendLine()
        out.appendLine("Forms of names: the ${sample.size} most frequent forms of section 3 (b)")
        out.appendLine("(${percent(sample.sumOf { it.count }, forms.sumOf { it.count })} of their weight). Shares of the ${formTallies[0].all} occurrences typed:")
        out.appendLine()
        out.appendLine("| rule | fixed right | fixed wrong | left |")
        out.appendLine("|---|---|---|---|")
        keyboards.forEachIndexed { k, (name, _) -> out.appendLine("| $name | ${formTallies[k].cells()} |") }
        out.appendLine()
        out.appendLine("The same forms typed by the finger with every tap on its key (${cleanTallies[0].all} occurrences):")
        out.appendLine()
        out.appendLine("| rule | written right | written wrong | left |")
        out.appendLine("|---|---|---|---|")
        keyboards.forEachIndexed { k, (name, _) -> out.appendLine("| $name | ${cleanTallies[k].cells()} |") }
        out.appendLine()
        // The held-back text is a part of the collection the names are counted in: its occurrences are scaled up to compare.
        val scaledFixes = Math.round(wordFixes * times)
        val scaledBreaks = Math.round(wordBreaks * times)
        val fixed = formFixes + scaledFixes
        val broken = formBreaks + scaledBreaks
        out.appendLine("The switch for the typo search, against names without it. \"Fixes\": a word or form that is now written right.")
        out.appendLine("\"Breaks\": one that is now written wrong, or was written right and is now left. The held-back text is one part")
        out.appendLine("in ${"%.1f".format(Locale.ROOT, times)} of the collection the names are counted in, so its occurrences are multiplied by that.")
        out.appendLine("- fixes: $fixed (forms of names $formFixes, ordinary words $scaledFixes)")
        out.appendLine("- breaks: $broken (forms of names $formBreaks, ordinary words $scaledBreaks)")
        out.appendLine(
            when {
                fixed == 0L && broken == 0L -> "The switch changes nothing here."
                3 * broken > fixed -> "The switch breaks MORE than a third of what it fixes (${percent(broken, fixed)})."
                else -> "The switch breaks less than a third of what it fixes (${percent(broken, fixed)})."
            },
        )
        out.appendLine()
    }

    private fun fixes(before: Outcome, after: Outcome) = after == Outcome.RIGHT && before != Outcome.RIGHT

    private fun breaks(before: Outcome, after: Outcome) =
        (after == Outcome.WRONG && before != Outcome.WRONG) || (before == Outcome.RIGHT && after == Outcome.LEFT)

    // ---- 5 -----------------------------------------------------------------------------------

    private fun plainSection(out: StringBuilder, forms: List<Form>) {
        val sample = forms.take(plainSample)
        val all = Tally()
        val restored = Tally()
        val wrong = ArrayList<Line>()
        for (form in sample) {
            val typed = Layout.US.typed(form.typed, plainLetters) ?: continue
            val written = usNames.write(typed)
            val outcome = outcomeOf(written, form.written)
            all.add(outcome, form.count)
            if (typed != form.typed) restored.add(outcome, form.count)
            if (outcome == Outcome.WRONG) wrong.add(Line(typed, "${written.text}, for ${form.written}", form.count))
        }
        // The held-back words typed plain: what the rule with names writes as a name, and what today's rule makes of the same word.
        var asked = 0L
        var asName = 0L
        val before = Tally()
        val becomeNames = ArrayList<Line>()
        for ((word, count) in testWords) {
            if (engine.normalized(word) != word) continue
            val typed = Layout.US.typed(word, plainLetters) ?: continue
            asked += count
            val written = usNames.write(typed)
            if (!written.isName) continue
            asName += count
            before.add(outcomeOf(us.write(typed), word), count)
            becomeNames.add(Line(typed, "${written.text}, for $word", count))
        }
        out.appendLine("## 5. Plain letters")
        out.appendLine()
        out.appendLine("On the US layout, every letter the layout lacks typed on the key of its plain letter, under the rule that")
        out.appendLine("restores letters, with names. The ${sample.size} most frequent forms of section 3 (b) (${percent(sample.sumOf { it.count }, forms.sumOf { it.count })} of their weight):")
        out.appendLine()
        out.appendLine("| | weight | right | another word | left |")
        out.appendLine("|---|---|---|---|---|")
        out.appendLine("| all forms | ${all.all} | ${all.cells()} |")
        out.appendLine("| forms with a letter the layout lacks | ${restored.all} | ${restored.cells()} |")
        if (wrong.isNotEmpty()) {
            out.appendLine()
            out.append("Another word.")
            out.appendLines(wrong, FORMS_LISTED)
        }
        out.appendLine()
        out.appendLine("The held-back words typed plain ($asked occurrences): $asName occurrences (${percent(asName, asked, 2)}) are written as a name or")
        out.appendLine("a name's form. What the rule without names makes of the same occurrences: writes the word ${percent(before[Outcome.RIGHT], asName)},")
        out.appendLine("writes another word ${percent(before[Outcome.WRONG], asName)}, leaves it ${percent(before[Outcome.LEFT], asName)}.")
        out.appendLines(becomeNames, FORMS_LISTED)
        out.appendLine()
    }

    // ---- 6 -----------------------------------------------------------------------------------

    private fun listsSection(out: StringBuilder, files: MutableMap<String, String>) {
        var small = 0
        val changed = ArrayList<Line>()
        var switched = 0
        for (entry in ownList) {
            if (entry != entry.lowercase(locale) || !typable(entry)) continue
            small++
            if (turkishTypoFirst.write(entry).isName) switched++
            val written = turkishNames.write(entry)
            if (written.text == null || !written.isName) continue
            changed.add(Line(entry, written.text, nameOf(entry, written.text)?.count ?: 0L))
        }
        out.appendLine("## 6. The keyboard's lists")
        out.appendLine()
        out.appendLine("The keyboard's own word list of the language holds $small entries in small letters that the Turkish layout")
        out.appendLine("types. The rule with names writes ${changed.size} entries of them as a name or a name's form, with both switches $switched entries:")
        out.appendLine("the list does not hold the fix back.")
        out.appendLine("File: $OWN_LIST_FILE, the $OWN_LISTED whose name is most frequent, with what is written and the name's count.")
        out.appendLine()
        files[OWN_LIST_FILE] = changed.mostFrequent(OWN_LISTED).joinToString("") { "${it.typed}\t${it.written}\t${it.count}\n" }
        out.appendLine("Names that are a word of another language in small letters: such a name is offered and never written by")
        out.appendLine("itself, and neither are its forms, when the word is counted at least $smallFrom in its list (section 8).")
        for ((tag, words) in otherLists) {
            val found = plainNames.filter { it.letters in words }
            val held = found.count { (words[it.letters] ?: 0) >= smallFrom }
            out.appendLine()
            out.appendLine("$tag: ${found.size} of the ${plainNames.size} plain names, $held of them counted at least $smallFrom. The ${minOf(OTHER_LISTED, found.size)} most frequent: ${found.take(OTHER_LISTED).joinToString(", ") { "${it.spelling} (${it.count})" }}")
        }
        out.appendLine()
    }

    // ---- 7 -----------------------------------------------------------------------------------

    private fun timeSection(out: StringBuilder, forms: List<Form>) {
        val longest = testWords.map { it.first }.filter(::typable).sortedWith(compareByDescending<String> { it.length }.thenBy { it }).take(TIMED)
        val longestForms = forms.map { it.typed }.filter(::typable).distinct().sortedWith(compareByDescending<String> { it.length }.thenBy { it }).take(TIMED)
        fun starts(words: List<String>) = words.flatMap { word -> (1..word.length).map { word.substring(0, it) } }
        out.appendLine("## 7. Time per answer")
        out.appendLine()
        out.appendLine("Each asked once after a warm-up, on this PC, on the Turkish layout; a tap in the middle of its key still")
        out.appendLine("leaves its neighbours a little support, so the typo search runs. \"Plain letters\": the same words typed without")
        out.appendLine("the Turkish letters on the US layout, under today's rule for it, with names, and with both switches.")
        out.appendLine()
        fun both(title: String, words: List<String>) {
            val plain = words.mapNotNull { Layout.US.typed(it, plainLetters) }
            out.appendLine(title)
            out.appendLine("- today's rule: ${times(words) { turkish.ask(it) }}")
            out.appendLine("- with names: ${times(words) { turkishNames.ask(it) }}")
            out.appendLine("- with names and both switches: ${times(words) { turkishTypoFirst.ask(it) }}")
            out.appendLine("- plain letters, today | names | both switches: ${times(plain) { us.ask(it) }} | ${times(plain) { usNames.ask(it) }} | ${times(plain) { usTypoFirst.ask(it) }}")
        }
        both("The ${longest.size} longest held-back words:", longest)
        both("Every start of those words, as the bar asks while they are typed:", starts(longest))
        both("The ${longestForms.size} longest forms of names of section 3 (b), typed joined, and every start of them:", starts(longestForms))
    }

    // ---- 8 -----------------------------------------------------------------------------------

    /** The numbers the lists give [name] in small letters, each with its list's tag: "en-US 131, sv 78". */
    private fun numbersOf(name: Name): String =
        otherLists.mapNotNull { (tag, words) -> words[name.letters]?.let { "$tag $it" } }.joinToString(", ")

    /**
     * The owner's decision 7: a name that is a small word of another language is held back only
     * if that word is common in its list. How many names each number lets through, by the
     * names' own counts, and the most frequent names the keyboard's number lets through, for reading.
     */
    private fun smallWordSection(out: StringBuilder, files: MutableMap<String, String>) {
        // For every plain name that is a small word of some list: the highest number a list gives it.
        val small = plainNames.mapNotNull { name -> otherLists.mapNotNull { it.second[name.letters] }.maxOrNull()?.let { name to it } }
        val heldUse = small.sumOf { it.first.count }
        val allUse = plainNames.sumOf { it.count }
        out.appendLine("## 8. How common the small word is")
        out.appendLine()
        out.appendLine("The keyboard's lists give every word a number from 0 to 255 for how common it is. A name that is a word of")
        out.appendLine("another language in small letters is held back only if that word is counted at least a number in one of the")
        out.appendLine("lists; the keyboard's number is $smallFrom. ${small.size} of the ${plainNames.size} plain names are such words; by the names' counts they")
        out.appendLine("carry ${percent(heldUse, allUse)} of all name use.")
        out.appendLine()
        out.appendLine("| the word holds from | names let through | share of the held-back use | share of all name use |")
        out.appendLine("|---|---|---|---|")
        for (from in SMALL_FROM) {
            val freed = small.filter { it.second < from }
            val use = freed.sumOf { it.first.count }
            out.appendLine("| $from | ${freed.size} | ${percent(use, heldUse)} | ${percent(use, allUse)} |")
        }
        out.appendLine()
        val held = small.filter { it.second >= smallFrom }.map { it.first }
        out.appendLine("Still held back at $smallFrom, the ${minOf(OTHER_LISTED, held.size)} most frequent: ${held.take(OTHER_LISTED).joinToString(", ") { "${it.spelling} (${it.count}; ${numbersOf(it)})" }}")
        out.appendLine("File: $FREED_FILE, the $FREED_LISTED most frequent names that $smallFrom lets through, each with its count and its number in each list.")
        out.appendLine()
        files[FREED_FILE] = small.filter { it.second < smallFrom }.take(FREED_LISTED).joinToString("") { "${it.first.spelling}\t${it.first.count}\t${numbersOf(it.first)}\n" }
    }

    /**
     * The names that are everyday words of English: common in the English list in small letters,
     * which does not have them with a capital ("with", "hotel", "review"; "bill" is there as
     * "Bill" too and stays a name). Subtitles write such a word with a capital often enough to
     * be listed; the owner's decision of 2026-12-11 is to strike them (`names-struck.txt`). What
     * is still listed here is kept by hand, or new and to be struck. The Swedish list writes no
     * name with a capital, so it cannot tell a name from a word and is not asked.
     */
    private fun everydaySection(out: StringBuilder, files: MutableMap<String, String>) {
        out.appendLine("## 9. Everyday words of English")
        out.appendLine()
        val english = otherLists.firstOrNull { it.first == EVERYDAY_LIST }?.second
        if (english == null) {
            out.appendLine("There is no list of English ($EVERYDAY_LIST) to ask.")
            out.appendLine()
            files[EVERYDAY_FILE] = ""
            files[EVERYDAY_CAPITAL_FILE] = ""
            return
        }
        fun isEveryday(letters: String) =
            (english[letters] ?: 0) >= smallFrom && letters.replaceFirstChar { it.titlecase(Locale.ROOT) } !in english
        val listed = plainNames.filter { isEveryday(it.letters) }
        val struck = candidates.count { it.plain && it.struck && isEveryday(it.letters) }
        val allUse = plainNames.sumOf { it.count }
        out.appendLine("A word that the English list counts at least $smallFrom in small letters and does not have with a capital is an")
        out.appendLine("everyday word there and no name (`with`, `hotel`); a name is in that list with its capital too (`Bill`).")
        out.appendLine("${listed.size} of the ${plainNames.size} plain names of the pack ${if (listed.size == 1) "is such a word" else "are such words"} (${percent(listed.sumOf { it.count }, allUse)} of all name use).")
        out.appendLine("Struck for it already: $struck.")
        if (listed.isNotEmpty()) {
            out.appendLine("Still listed, the ${minOf(OTHER_LISTED, listed.size)} most frequent: ${listed.take(OTHER_LISTED).joinToString(", ") { "${it.spelling} (${it.count})" }}")
        }
        out.appendLine("File: $EVERYDAY_FILE, every such name that is still listed: letters, spelling, count.")
        out.appendLine()
        files[EVERYDAY_FILE] = listed.joinToString("") { "${it.letters}\t${it.spelling}\t${it.count}\n" }
        // A word and a name at once: the list's numbers do not tell which ("bill" 131 against "Bill" 20, "house"
        // 152 against "House" 140). The owner's decision of 2026-12-11: struck but for first names kept by hand.
        fun capitalOf(letters: String) = english[letters.replaceFirstChar { it.titlecase(Locale.ROOT) }]
        fun isBoth(letters: String) = (english[letters] ?: 0) >= smallFrom && capitalOf(letters) != null
        val both = plainNames.filter { isBoth(it.letters) }
        val bothStruck = candidates.count { it.plain && it.struck && isBoth(it.letters) }
        out.appendLine("${both.size} more ${if (both.size == 1) "is a common word" else "are common words"} there that the list has with a capital too (${percent(both.sumOf { it.count }, allUse)} of all name use):")
        out.appendLine("a word and a name at once, kept by hand where the name is a first name. Struck among them already: $bothStruck.")
        if (both.isNotEmpty()) {
            out.appendLine("Still listed, the ${minOf(BOTH_LISTED, both.size)} most frequent, each with the list's number in small letters against the one with a capital:")
            out.appendLine(both.take(BOTH_LISTED).joinToString(", ") { "${it.spelling} (${it.count}; ${english[it.letters]} against ${capitalOf(it.letters)})" })
        }
        out.appendLine("File: $EVERYDAY_CAPITAL_FILE, every such name that is still listed: letters, spelling, count, and the two numbers.")
        out.appendLine()
        files[EVERYDAY_CAPITAL_FILE] = both.joinToString("") { "${it.letters}\t${it.spelling}\t${it.count}\t${english[it.letters]}\t${capitalOf(it.letters)}\n" }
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

    companion object {
        const val TOP_FILE = "names-top.txt"
        const val DOUBLE_FILE = "names-double.txt"
        const val JOINED_FILE = "names-joined.txt"
        const val OWN_LIST_FILE = "names-in-tr-list.txt"
        const val FREED_FILE = "names-freed.txt"
        const val EVERYDAY_FILE = "names-everyday.txt"
        const val EVERYDAY_CAPITAL_FILE = "names-everyday-capital.txt"
        private const val BOTH_LISTED = 40

        /** The list that tells an everyday word from a name: it writes names with a capital. */
        private const val EVERYDAY_LIST = "en-US"

        /** The numbers the small-word section counts for. */
        private val SMALL_FROM = listOf(60, 80, 100, 120)
        private const val FREED_LISTED = 100

        private val NOTHING = Written(null, false)
        private val LEAST_COUNTS = listOf(20L, 50L, 200L)
        private const val TOP_LISTED = 300
        private const val DOUBLE_LISTED = 50
        private const val JOINED_LISTED = 100
        private const val OWN_LISTED = 200
        private const val OTHER_LISTED = 30
        private const val LISTED = 50
        private const val FORMS_LISTED = 30
        private const val BARS_LISTED = 20
        private const val TIMED = 2000
        private const val BAR_SLOTS = 3
        private const val SHORTEST = 3
        private const val WRONG_KEY_TRIES = 40
        private const val FINGER_SPREAD = 0.25

        /** The pack keeps the words seen at least this often. */
        private const val SEEN_FROM = 3L

        /** The automatic space comes after a tapped form that ends the word at least this often. */
        private const val AUTO_SPACE_FROM = 0.5

        private fun percent(part: Long, whole: Long, digits: Int = 1): String =
            "%.${digits}f%%".format(Locale.ROOT, if (whole == 0L) 0.0 else 100.0 * part / whole)

        /** The builder's table of candidates: letters, spelling, count, "plain" or "double", and "struck" for one struck by hand. */
        fun readCandidates(file: File): List<Candidate> = file.useLines(Charsets.UTF_8) { lines ->
            lines.map { it.split('\t') }.filter { it.size >= 5 }.mapNotNull { fields ->
                val count = fields[2].toLongOrNull() ?: return@mapNotNull null
                Candidate(fields[0], fields[1], count, plain = fields[3] == "plain", struck = fields[4] == "struck")
            }.toList()
        }

        /** Every word of a frequency list with its count: one "word count" per line. */
        fun readFullList(file: File): List<Pair<String, Long>> = file.useLines(Charsets.UTF_8) { lines ->
            lines.map { it.split(' ') }.filter { it.size == 2 }.mapNotNull { parts -> parts[1].toLongOrNull()?.let { parts[0] to it } }.toList()
        }
    }
}
