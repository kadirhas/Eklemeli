package suffixchain.cli

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import suffixchain.engine.DrawnKey
import suffixchain.engine.KeyGrid
import suffixchain.engine.Names
import suffixchain.engine.PlainLetters
import java.util.IdentityHashMap
import java.util.Locale

/** A letter of a word as it was typed: where its key was touched, in pixels; negative without a touch point. */
class TypedLetter(val char: Char, val x: Int, val y: Int)

/**
 * What an `engine` line of a recording says: the phone's answer for the typed letters and the
 * facts the keyboard had when it asked.
 *
 * @param fixes the words the phone's engine had as candidates for a fix, best first (the first three)
 * @param stockCorrection the keyboard's own corrector had a correction, before the owner's own words were looked at
 * @param continued some suggestion continued the typed letters
 * @param offer the word offered on the bar for typed letters that are a word; null if there was none,
 *     and for a recording older than 0.8.0
 * @param continuedPack a suggestion of the pack's language continued the typed letters; null for a
 *     recording older than 0.8.0, which does not say in which language
 * @param continuedOther a suggestion of another language did; null like [continuedPack]
 * @param asked the strings the phone's engine asked "is this a word of another language" about and
 *     the answers it got, as far as the session had not written them before; empty for a recording
 *     older than 0.8.0
 * @param restore the fix only restores letters the keyboard has no key for; null for a recording
 *     older than 0.9.0
 * @param name the fix is a name of the pack that the typed letters are read as, with its capital
 *     and its mark; null for a recording older than 0.11.0
 * @param askedSmall the names the phone's engine asked "is this, in small letters, a common word
 *     of another language" about and the answers it got, as [asked]; empty for a recording older
 *     than 0.11.0
 * @param suggestion the first suggestion of the keyboard's own list that the rule for letters that
 *     are no word looked at (design 7.20); null where it was not asked, and for a recording older
 *     than 0.14.0
 * @param suggestionWrites the space was allowed to write [suggestion]; null for a recording older
 *     than 0.14.0
 * @param respelled the keyboard's own correction where it only respelled the typed letters and so
 *     held neither the engine's fix nor the next suggestion back (design 7.26, since 0.20.0);
 *     [suggestion] is then the one behind that correction. Null where there was none
 * @param twin the twin with a Swedish `å` or `ä` that the bar showed for the typed letters (design
 *     7.31, since 0.23.0); null where there was none
 * @param twinBy why the space wrote [twin]: `read` in a sentence read as Swedish, `before` behind a
 *     clearly Swedish word, `corrector` (since 0.25.0, design 7.34) in the place of the keyboard's own
 *     correction for letters that are a word nowhere; null for a twin that was only offered
 */
class RecordedFacts(
    val typed: String, val fix: String?, val forStart: Boolean, val source: String, val inPackDicts: Boolean,
    val inOtherLanguage: Boolean, val packSentence: Boolean, val barSentence: Boolean, val mayWrite: Boolean, val continued: Boolean,
    val stockCorrection: Boolean = false, val fixes: List<String> = emptyList(), val offer: String? = null,
    val continuedPack: Boolean? = null, val continuedOther: Boolean? = null, val asked: Map<String, Boolean> = emptyMap(),
    val restore: Boolean? = null, val name: Boolean? = null, val askedSmall: Map<String, Boolean> = emptyMap(),
    val suggestion: String? = null, val suggestionWrites: Boolean? = null, val respelled: String? = null,
    val twin: String? = null, val twinBy: String? = null,
)

/**
 * What a `bar` line says. [willWrite]: the place in [words] of the word the space would write, or -1.
 * [stock]: that word is the keyboard's own correction. [kinds]: for each of [words] what the line
 * calls it (`typed`, `heliboard`, `continuation`, `fix`, `fill`); empty for a line without the field.
 */
class RecordedBar(val words: List<String>, val willWrite: Int, val stock: Boolean, val kinds: List<String> = emptyList()) {
    /** The word the space would write instead of the typed letters, or null. */
    val writes: String? get() = words.getOrNull(willWrite)

    /**
     * The words of the keyboard's own list that are not [typed], capitals aside, in the bar's order;
     * without [dropped], a correction of the keyboard's own that only respells the typed letters (design 7.26).
     */
    private fun ofTheKeyboard(typed: String, dropped: String?): List<String> =
        words.filterIndexed { index, word -> kinds.getOrNull(index) == "heliboard" && !word.equals(typed, ignoreCase = true) && word != dropped }

    /**
     * The first word of the keyboard's own list that is not [typed], capitals aside: the word its
     * own decision about a correction looked at (design 7.20). Null if the line holds none: a bar
     * line keeps the first six entries, and the engine's own may have filled them.
     */
    fun firstOfTheKeyboard(typed: String, dropped: String? = null): String? = ofTheKeyboard(typed, dropped).firstOrNull()

    /** The word behind [firstOfTheKeyboard] in the keyboard's own list, as far as the line holds it. */
    fun secondOfTheKeyboard(typed: String, dropped: String? = null): String? = ofTheKeyboard(typed, dropped).getOrNull(1)
}

enum class Sort {
    /** A word that reached its end: scored on what the space writes. */
    WHOLE,

    /** A word as it would have reached its end had the owner not gone back inside it: the engine alone, as support. */
    REBUILT,

    /** A tap on a longer form of correctly typed letters: a fix shown there would disturb the bar. */
    CONTINUATION_TAP,
}

/** The kind of difference between what was typed and what was meant. */
enum class Kind {
    NEIGHBOUR, DIGIT, MIX_UP, MISSING, EXTRA, MISSING_AND_NEIGHBOUR, EXTRA_AND_NEIGHBOUR,

    /** Only letters the keyboard has no key for, typed as their plain letters (since 0.9.0, on a keyboard that lacks letters). */
    RESTORE,

    /**
     * Only the capital and the mark of a name of the pack, typed in one piece without them (since
     * 0.11.0, which reads names). In a session of an older keyboard the same word is a [MISSING], as it was.
     */
    NAME,
}

/**
 * One word of a recording for the replay.
 *
 * @param session the number of its session, from 0
 * @param keptLetters the first this many letters came from a tapped form
 * @param keys the keyboard on screen at its last letter
 * @param facts its last `engine` line; null if there is none for exactly these letters
 * @param bar its last `bar` line
 * @param phoneWrote what the phone wrote for it; null for a word the phone never had
 * @param meant what the owner meant, read from what happened next; null if that cannot be told
 * @param kind the kind of difference between the typed letters and [meant]; null if there is none of the kinds
 * @param barSentence the bar's language was the pack's at the last `engine` line of its word
 * @param packSentence the words before showed a sentence of the pack's language there
 * @param tableAt how many `table` lines the recording has before it
 * @param wroteIsRecorded false if no `word` line says what the phone wrote: the case was made from a tap on the bar
 * @param lacks the letters that keyboard has no key for, under the plain letter typed instead, as
 *     its line says; empty for a keyboard with every letter and for a recording older than 0.9.0
 * @param ownLanguage that keyboard's own language is the pack's
 */
class Case(
    val sort: Sort, val session: Int, val letters: List<TypedLetter>, val keptLetters: Int, val keys: List<DrawnKey>,
    val facts: RecordedFacts?, val bar: RecordedBar?, val phoneWrote: String?, val meant: String?, val kind: Kind?,
    val barSentence: Boolean = true, val packSentence: Boolean = false, val tableAt: Int = 0, val wroteIsRecorded: Boolean = true,
    val lacks: Map<Char, String> = emptyMap(), val ownLanguage: Boolean = true,
) {
    val typed: String = letters.joinToString("") { it.char.toString() }
}

/**
 * An `engine` line with the letters it was asked for.
 *
 * @param letters the typed letters with their touch points; null if the word did not come from
 *     keys the reader followed (it was reopened), so the phone had no touch points either
 */
class Asked(
    val session: Int, val facts: RecordedFacts, val letters: List<TypedLetter>?, val keptLetters: Int, val keys: List<DrawnKey>,
    val autoCorrection: Boolean, val tableAt: Int,
    val lacks: Map<Char, String> = emptyMap(), val ownLanguage: Boolean = true,
)

/**
 * @param notFromKeys words that ended without the reader having seen all their letters typed
 * @param unclear whole words changed afterwards into something that is none of the kinds
 * @param digitsFirst digits written straight before the first letter of a word
 * @param asked every `engine` line, in the order of the file
 * @param leftOut the words of [notFromKeys] by what made the reader lose them
 */
class CaseList(
    val cases: List<Case>, val notFromKeys: Int, val unclear: Int, val digitsFirst: Int, val asked: List<Asked> = emptyList(),
    val leftOut: Map<String, Int> = emptyMap(),
)

/**
 * Reads the words of a recording as cases for the replay bench (design 7.13), and what was
 * meant in each from what the owner did next:
 *
 * - kept as the keyboard wrote it: that word was meant;
 * - a fix taken back: the typed letters were meant;
 * - changed by hand right after (a run of backspace that deletes more than the separator): the
 *   word that stood there in the end, if the change is one of the [Kind]s, else unclear;
 * - a tap on a bar slot that changes the typed letters by one of the kinds: the tapped word;
 * - one run of backspace inside a word: the word is also rebuilt as it would have ended had
 *   the owner typed on, and what was finished after the run was meant.
 */
object ReplayCases {
    // Why the reader could not follow a word to its end.
    const val AFTER_BACKSPACE = "the owner went back into a word that had ended (the keyboard reopens it)"
    const val AFTER_UNDO = "the typed letters came back after a fix was taken back"
    const val AFTER_AUTOMATIC_SPACE = "a tapped form reopened by deleting its automatic space"
    const val AFTER_CURSOR = "the cursor was moved, a field opened, or text came from elsewhere"
    const val NOT_SEEN = "no letter of it was seen typed"
    const val LETTERS_DIFFER = "its letters are not the keys that were seen"

    /** Lines that come between two things the owner did and say nothing about what the owner did. */
    private val BETWEEN = setOf("engine", "bar", "table", "keyboard", "space")

    /**
     * [names]: the names of the pack the recording is replayed with. In a session of a keyboard
     * that reads names (0.11.0 or later, [Replay.ruleOf]) their mark typed behind a letter belongs
     * to the word, as it does for that keyboard, and a name written with its mark is a
     * [Kind.NAME]. In an older session, and without names, a word ends at the mark as it always
     * did here, so that what is counted for an old recording does not change.
     */
    fun of(sessions: List<RecSession>, partners: Map<Char, Char>, locale: Locale, names: Names? = null): CaseList {
        val walk = Walk(partners, locale, names?.takeIf { it.mark != null && it.size > 0 })
        sessions.forEachIndexed { index, session -> walk.session(index, session) }
        return CaseList(walk.cases, walk.notFromKeys, walk.unclear, walk.digitsFirst, walk.asked, walk.leftOut)
    }

    /**
     * The kind of difference between [typed] and [meant]; null if they are the same, capitals
     * aside, or differ in another way. [grid] must have been built with its digits. [lacks]: the
     * letters the keyboard has no key for, under the plain letter typed instead; a letter typed
     * as its plain letter is then no wrong key, and a word that differs only so is a [Kind.RESTORE].
     * [names]: the names of the pack, for a session that read them; [meant] that is a name of
     * theirs with the mark behind it, and the typed letters but for the mark and capitals, is a [Kind.NAME].
     */
    fun kindOf(
        typed: String, meant: String, grid: KeyGrid, partners: Map<Char, Char>, locale: Locale, lacks: Map<Char, String> = emptyMap(),
        names: Names? = null,
    ): Kind? {
        if (sameButCapitals(typed, meant, locale)) return null
        val mark = names?.mark
        if (mark != null && mark in meant && mark !in typed) {
            val isName = names.find(meant.substringBefore(mark).lowercase(locale)) != null
            if (isName && sameButCapitals(typed, meant.replaceFirst(mark.toString(), ""), locale)) return Kind.NAME
        }
        val t = typed.lowercase(locale)
        val m = meant.lowercase(locale)
        return when {
            t.length == m.length -> sameLength(t, m, grid, partners, lacks)
            t.length == m.length + 1 -> oneApart(t, m, grid, Kind.EXTRA, Kind.EXTRA_AND_NEIGHBOUR)
            m.length == t.length + 1 -> oneApart(m, t, grid, Kind.MISSING, Kind.MISSING_AND_NEIGHBOUR)
            else -> null
        }
    }

    /** True if [a] and [b] are the same word but for capitals; which capital belongs to an `i` is not a difference. */
    fun sameButCapitals(a: String, b: String, locale: Locale): Boolean {
        if (a.lowercase(locale) == b.lowercase(locale)) return true
        if (a.isEmpty() || b.isEmpty()) return false
        // "İn" and "In": the first letter is a capital i either way, and which one is the keyboard's choice.
        val firstIsACapitalI = (a[0] == 'I' || a[0] == 'İ' || b[0] == 'I' || b[0] == 'İ') && a[0] in "iıIİ" && b[0] in "iıIİ"
        return firstIsACapitalI && a.substring(1).lowercase(locale) == b.substring(1).lowercase(locale)
    }

    private fun sameLength(t: String, m: String, grid: KeyGrid, partners: Map<Char, Char>, lacks: Map<Char, String>): Kind? {
        if (PlainLetters.isRestoreOf(t, m, lacks)) return Kind.RESTORE
        var places = 0
        var digit = false
        var onlyPartners = true
        for (i in t.indices) {
            if (t[i] == m[i]) continue
            // A letter the keyboard lacks, typed as its plain letter, is the right key.
            if (lacks[t[i]]?.contains(m[i]) == true) continue
            places++
            when {
                t[i].isDigit() && m[i] in grid.lettersUnder(t[i]) -> {
                    digit = true
                    onlyPartners = false
                }
                partners[t[i]] == m[i] -> Unit
                grid.areNeighbours(t[i], m[i]) -> onlyPartners = false
                else -> return null
            }
        }
        return when {
            places == 0 || places > 3 -> null
            digit -> Kind.DIGIT
            onlyPartners -> Kind.MIX_UP
            else -> Kind.NEIGHBOUR
        }
    }

    /** [longer] has one letter more than [shorter]: equal without it ([plain]), or equal but for one neighbouring key ([withNeighbour]). */
    private fun oneApart(longer: String, shorter: String, grid: KeyGrid, plain: Kind, withNeighbour: Kind): Kind? {
        var neighbour = false
        for (i in longer.indices) {
            val rest = longer.removeRange(i, i + 1)
            if (rest == shorter) return plain
            val differing = rest.indices.filter { rest[it] != shorter[it] }
            if (differing.size == 1 && grid.areNeighbours(rest[differing[0]], shorter[differing[0]])) neighbour = true
        }
        return if (neighbour) withNeighbour else null
    }

    /** The word being typed, as far as the reader could follow it. */
    private class Open(var keys: List<DrawnKey>) {
        val letters = ArrayList<TypedLetter>()
        var kept = 0

        /** False for a word that was reopened: the phone had no touch points for it. */
        var fromKeys = true

        /** A separator came; the `word` line is still to come. */
        var ended = false
        var facts: RecordedFacts? = null
        var bar: RecordedBar? = null
        var barSentence = true
        var packSentence = false

        // Runs of backspace inside the word; the first one is kept for the rebuilt word.
        var runs = 0
        var inRun = false
        var beforeRun: List<TypedLetter>? = null
        var keptBeforeRun = 0
        var deletedInRun = 0

        /** The word after each change, newest last: an `engine` line may come late. */
        val states = ArrayList<Pair<List<TypedLetter>, Int>>()

        val text: String get() = textOf(letters)

        fun changed() {
            facts = null
            bar = null
            states.add(ArrayList(letters) to kept)
        }
    }

    private fun textOf(letters: List<TypedLetter>): String = letters.joinToString("") { it.char.toString() }

    /** The text of the field [name] of an object inside a line. */
    internal fun JsonObject.field(name: String): String = (getValue(name) as JsonPrimitive).content

    private class Walk(private val partners: Map<Char, Char>, private val locale: Locale, private val names: Names?) {
        /** [names] while the walk is in a session whose keyboard read them. */
        private var namesHere: Names? = null

        val cases = ArrayList<Case>()
        val asked = ArrayList<Asked>()
        var notFromKeys = 0
        var unclear = 0
        var digitsFirst = 0
        val leftOut = LinkedHashMap<String, Int>()
        private var tables = 0
        private val grids = IdentityHashMap<List<DrawnKey>, KeyGrid>()

        private fun grid(keys: List<DrawnKey>): KeyGrid = grids.getOrPut(keys) { KeyGrid.of(keys, locale, withDigits = true) }

        /** What the line of a keyboard says about it, by the list of its keys: one list for each such keyboard. */
        private class Says(val lacks: Map<Char, String>, val ownLanguage: Boolean)

        private val says = IdentityHashMap<List<DrawnKey>, Says>()

        private fun lacks(keys: List<DrawnKey>): Map<Char, String> = says[keys]?.lacks ?: emptyMap()

        private fun kind(typed: String, meant: String, keys: List<DrawnKey>): Kind? =
            kindOf(typed, meant, grid(keys), partners, locale, lacks(keys), namesHere)

        fun session(index: Int, session: RecSession) {
            val lines = session.lines
            namesHere = names?.takeIf { Replay.ruleOf(session.version).names }
            val keyboards = HashMap<Long, List<DrawnKey>>()
            // The same keys under what another line says about them (since 0.9.0), each as a list of its own.
            val told = HashMap<Triple<Long, Map<Char, String>, Boolean>, List<DrawnKey>>()
            var keys: List<DrawnKey> = emptyList()
            var open: Open? = null
            var lostBy = NOT_SEEN
            var digitBefore = false
            for ((at, line) in lines.withIndex()) {
                when (line.kind) {
                    "keyboard" -> {
                        if (line.has("keys")) {
                            // as the keyboard measures them: the middle of the rectangle, in whole pixels
                            val drawn = line.list("keys").map { key ->
                                fun n(name: String) = key.field(name).toInt()
                                DrawnKey(n("c"), n("x") + n("w") / 2, n("y") + n("h") / 2)
                            }
                            keyboards[if (line.has("n")) line.number("n") else keyboards.size + 1L] = drawn
                            keys = drawn
                        } else {
                            keys = keyboards.getValue(line.number("n"))
                        }
                        val lacks = if (line.has("lacks")) PlainLetters.decode(line.text("lacks")) else emptyMap()
                        val ownLanguage = !line.has("ownLanguage") || line.flag("ownLanguage")
                        if (lacks.isNotEmpty() || !ownLanguage) {
                            val drawn = keys
                            keys = told.getOrPut(Triple(if (line.has("n")) line.number("n") else keyboards.size.toLong(), lacks, ownLanguage)) {
                                ArrayList(drawn).also { says[it] = Says(lacks, ownLanguage) }
                            }
                        }
                    }
                    "key" -> {
                        val out = line.text("out")
                        val char = out.singleOrNull()
                        val going = open?.takeIf { !it.ended }
                        when {
                            out.isEmpty() -> Unit // shift and the like write nothing and end nothing
                            // Since 0.11.0: the mark of a name behind a letter goes on with the word. Its key is on
                            // another page or in a popup, so it has no place among the keys of the word.
                            going != null && char != null && char == namesHere?.mark && going.letters.lastOrNull()?.char?.isLetter() == true -> {
                                going.letters.add(TypedLetter(char, -1, -1))
                                going.inRun = false
                                going.changed()
                                digitBefore = false
                            }
                            char == null || !(char.isLetter() || char.isDigit()) -> {
                                open?.ended = true
                                digitBefore = false
                            }
                            else -> {
                                var word = open?.takeIf { !it.ended }
                                if (char.isDigit() && (word == null || word.letters.isEmpty())) {
                                    // The keyboard writes a digit that begins a word straight into the field.
                                    digitBefore = true
                                    open = null
                                } else {
                                    if (word == null) {
                                        word = Open(keys)
                                        if (digitBefore) digitsFirst++
                                    }
                                    digitBefore = false
                                    val touched = line.has("x") && line.has("y")
                                    word.letters.add(TypedLetter(char, if (touched) line.number("x").toInt() else -1, if (touched) line.number("y").toInt() else -1))
                                    word.keys = keys
                                    word.inRun = false
                                    word.changed()
                                    open = word
                                }
                            }
                        }
                    }
                    "backspace" -> {
                        digitBefore = false
                        val word = open?.takeIf { !it.ended && it.letters.isNotEmpty() }
                        val deleted = line.text("deleted")
                        if (word == null || line.text("what") != "letter" || deleted.isEmpty() || !word.text.endsWith(deleted)) {
                            open = null // behind the word, or something the reader cannot follow
                            lostBy = AFTER_BACKSPACE
                        } else {
                            if (!word.inRun) {
                                word.inRun = true
                                word.runs++
                                if (word.runs == 1) {
                                    word.beforeRun = ArrayList(word.letters)
                                    word.keptBeforeRun = word.kept
                                }
                            }
                            if (word.runs == 1) word.deletedInRun += deleted.length
                            repeat(deleted.length) { word.letters.removeAt(word.letters.size - 1) }
                            word.kept = minOf(word.kept, word.letters.size)
                            word.changed()
                        }
                    }
                    "engine" -> {
                        val facts = factsOf(line)
                        val word = open
                        val state = word?.takeIf { it.fromKeys }?.states?.lastOrNull { textOf(it.first) == facts.typed }
                        val board = word?.keys ?: keys
                        asked.add(Asked(
                            index, facts, state?.first, state?.second ?: 0, board, session.autoCorrection, tables,
                            lacks(board), says[board]?.ownLanguage ?: true,
                        ))
                        if (word != null && word.text == facts.typed) {
                            word.facts = facts
                            word.barSentence = facts.barSentence
                            word.packSentence = facts.packSentence
                        }
                    }
                    "bar" -> {
                        val entries = line.list("words")
                        val words = entries.map { it.field("w") }
                        // The first word of a bar is the typed letters; a bar that comes late is for other letters.
                        val word = open
                        if (word != null && words.firstOrNull() == word.text) {
                            val kinds = if (entries.all { "kind" in it }) entries.map { it.field("kind") } else emptyList()
                            word.bar = RecordedBar(words, line.number("willWrite").toInt(), line.flag("stock"), kinds)
                        }
                    }
                    "pick" -> {
                        digitBefore = false
                        val picked = line.text("w")
                        val word = open?.takeIf { !it.ended && it.fromKeys && it.letters.isNotEmpty() }
                        if (word != null) {
                            val typed = word.text
                            if (picked.length > typed.length && picked.lowercase(locale).startsWith(typed.lowercase(locale))) {
                                cases.add(case(Sort.CONTINUATION_TAP, index, word, word.letters, word.kept, null, picked, null))
                            } else {
                                val kind = kind(typed, picked, word.keys)
                                if (kind != null) {
                                    cases.add(case(Sort.WHOLE, index, word, word.letters, word.kept, word.bar?.writes ?: typed, picked, kind, wroteIsRecorded = false))
                                    rebuilt(index, word, picked)
                                }
                            }
                        }
                        // On the keyboard's own path a tapped form stays open unless an automatic space ends the word.
                        open = if (line.flag("open") && !line.flag("autoSpace")) {
                            Open(keys).also { kept ->
                                picked.forEach { kept.letters.add(TypedLetter(it, -1, -1)) }
                                kept.kept = picked.length
                                kept.changed()
                            }
                        } else {
                            null
                        }
                    }
                    "word" -> {
                        digitBefore = false
                        val word = open
                        val lost = lostBy
                        open = null
                        lostBy = NOT_SEEN
                        if (line.text("by") == "pick") continue // the tap before it was the case
                        val typed = line.text("typed")
                        if (word == null || !word.fromKeys || !sameButCapitals(word.text, typed, locale)) {
                            notFromKeys++
                            // A word the owner went back into has its first letters from before and its last from keys.
                            val why = if (word != null && !word.fromKeys) AFTER_AUTOMATIC_SPACE else if (word != null && lost == NOT_SEEN) LETTERS_DIFFER else lost
                            leftOut.merge(why, 1, Int::plus)
                            continue
                        }
                        val written = line.text("written")
                        val meant = meantAfter(lines, at, typed, written, line.text("sep"), word.keys)
                        if (meant == null) unclear++
                        val kind = meant?.let { kind(word.text, it, word.keys) }
                        cases.add(case(Sort.WHOLE, index, word, word.letters, word.kept, written, meant, kind))
                        if (meant != null) rebuilt(index, word, meant)
                    }
                    "undo" -> {
                        digitBefore = false
                        open = if (line.text("what") == "autospace") {
                            // The form is open again, reopened by the cursor: no touch points, and the space writes no fix.
                            Open(keys).also { back ->
                                line.text("back").forEach { back.letters.add(TypedLetter(it, -1, -1)) }
                                back.fromKeys = false
                                back.changed()
                            }
                        } else {
                            lostBy = AFTER_UNDO
                            null // the typed letters are back in the field, as a word the reader did not see typed
                        }
                    }
                    "table" -> tables++
                    "cursor", "field", "other", "view", "session", "end" -> {
                        open = null
                        lostBy = AFTER_CURSOR
                        digitBefore = false
                    }
                }
            }
        }

        private fun factsOf(line: RecLine) = RecordedFacts(
            line.text("typed"), line.textOrNull("fix"), line.flag("forStart"), line.text("source"), line.flag("inPackDicts"),
            line.flag("inOtherLanguage"), line.flag("packSentence"), line.flag("barSentence"), line.flag("mayWrite"), line.flag("continued"),
            line.flag("stockCorrection"), line.list("fixes").map { it.field("w") },
            // since 0.8.0
            if (line.has("offer")) line.textOrNull("offer") else null,
            if (line.has("continuedPack")) line.flag("continuedPack") else null,
            if (line.has("continuedOther")) line.flag("continuedOther") else null,
            if (line.has("asked")) line.list("asked").filter { "other" in it }.associate { it.field("w") to (it.field("other") == "true") } else emptyMap(),
            // since 0.9.0
            if (line.has("restore")) line.flag("restore") else null,
            // since 0.11.0
            if (line.has("name")) line.flag("name") else null,
            if (line.has("asked")) line.list("asked").filter { "small" in it }.associate { it.field("w") to (it.field("small") == "true") } else emptyMap(),
            // since 0.14.0
            (line.json["suggestion"] as? JsonObject)?.field("w"),
            if (line.has("suggestion")) (line.json["suggestion"] as? JsonObject)?.field("writes") == "true" else null,
            // since 0.20.0, only where it is so
            if (line.has("respelled")) line.textOrNull("respelled") else null,
            // since 0.23.0, only where there is one
            (line.json["twin"] as? JsonObject)?.field("w"),
            (line.json["twin"] as? JsonObject)?.let { if ("by" in it) it.field("by") else null },
        )

        private fun case(
            sort: Sort, session: Int, word: Open, letters: List<TypedLetter>, kept: Int, phoneWrote: String?, meant: String?, kind: Kind?,
            wroteIsRecorded: Boolean = true,
        ): Case {
            val whole = sort != Sort.REBUILT
            return Case(
                sort, session, ArrayList(letters), kept, word.keys, word.facts.takeIf { whole }, word.bar.takeIf { whole }, phoneWrote, meant, kind,
                word.barSentence, word.packSentence, tables, wroteIsRecorded && whole,
                lacks(word.keys), says[word.keys]?.ownLanguage ?: true,
            )
        }

        /**
         * What was meant by the word of the `word` line at [at], from the lines after it; null if
         * the owner changed it into something that is none of the kinds.
         */
        private fun meantAfter(lines: List<RecLine>, at: Int, typed: String, written: String, separator: String, keys: List<DrawnKey>): String? {
            var next = at + 1
            // Since 0.10.0 the keyboard may write a space behind the mark that ended the word: it
            // belongs to what stands between this word and the next, like a typed space.
            var separatorLength = separator.length
            while (next < lines.size && lines[next].kind in BETWEEN) {
                if (lines[next].kind == "space" && lines[next].text("what") == "written") separatorLength++
                next++
            }
            if (next >= lines.size || lines[next].kind != "backspace") return written
            var deleted = 0
            while (next < lines.size && (lines[next].kind in BETWEEN || lines[next].kind == "backspace" || lines[next].kind == "undo")) {
                val line = lines[next]
                if (line.kind == "undo" && line.text("what") == "fix") return typed
                if (line.kind == "backspace") deleted += line.text("deleted").length
                next++
            }
            if (deleted <= separatorLength) {
                // Only the separator went, and the word is open again. A tap on the bar that changes it
                // by one of the kinds says what was meant; a tap on a longer form goes on with the word.
                val line = lines.getOrNull(next)?.takeIf { deleted > 0 && it.kind == "pick" } ?: return written
                val picked = line.text("w")
                val goesOn = picked.length > written.length && picked.lowercase(locale).startsWith(written.lowercase(locale))
                return if (!goesOn && kind(typed, picked, keys) != null) picked else written
            }
            // Changed by hand: what stood there in the end is the next word that was written or tapped.
            while (next < lines.size) {
                val line = lines[next]
                val after = when (line.kind) {
                    "word" -> line.text("written")
                    "pick" -> line.text("w")
                    "cursor", "field", "other", "view", "session", "end" -> return null
                    else -> null
                }
                if (after != null) {
                    val known = kind(typed, after, keys) != null || sameButCapitals(after, typed, locale) || sameButCapitals(after, written, locale)
                    return after.takeIf { known }
                }
                next++
            }
            return null
        }

        /**
         * The word as it would have reached its end had the owner typed on instead of going back:
         * the letters up to the one run of backspace, then the letters that followed the corrected
         * spot. How many of the letters typed after the run only repeat what was deleted is tried
         * from the number deleted outwards.
         */
        private fun rebuilt(session: Int, word: Open, meant: String) {
            val before = word.beforeRun ?: return
            if (word.runs != 1) return
            val after = word.letters.subList(before.size - word.deletedInRun, word.letters.size)
            val deleted = word.deletedInRun
            val tries = generateSequence(0) { it + 1 }.takeWhile { deleted - it >= 0 || deleted + it <= after.size }
                .flatMap { step -> if (step == 0) sequenceOf(deleted) else sequenceOf(deleted - step, deleted + step) }
                .filter { it in 0..after.size }
            for (skipped in tries) {
                val letters = before + after.drop(skipped)
                val kind = kind(textOf(letters), meant, word.keys) ?: continue
                cases.add(case(Sort.REBUILT, session, word, letters, word.keptBeforeRun, null, meant, kind))
                return
            }
        }
    }
}
