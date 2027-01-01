package suffixchain.cli

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import suffixchain.engine.NextWordBar
import suffixchain.engine.Sentences
import java.util.Locale

/**
 * What a strip showed at one moment.
 *
 * @param words the entries for words, in the strip's order, without the typed letters
 * @param kinds the kind of each of [words], as the recording names it
 * @param typed while a word is typed: the letters typed so far; null before a word
 * @param places how many places the strip had for [words]: three, less those that held the typed letters
 * @param kept how many entries at the front the space was about to write: a correction or a fix
 * @param offer while a word is typed: the word the engine offered for the letters as typed, if any
 * @param lang the language the bar went by, in recordings since 0.15.0
 */
class BarSeen(val words: List<String>, val kinds: List<String>, val typed: String?, val places: Int, val kept: Int, val offer: String?, val lang: String?)

/**
 * A place where a word begins and was kept (design 7.21).
 *
 * @param session the number of its session, counted over all files
 * @param languages the session's enabled languages, the keyboard's first
 * @param word the word as it was written
 * @param before the word before as [Sentences.wordBefore] would give it: [Sentences.START], or
 *     null behind a moved cursor, a word that is not letters or a deleted stretch
 * @param wordsBefore the up to four kept words before it in its session
 * @param barBefore the bar before the first letter; null if the keyboard had shown none yet
 * @param stockBefore every entry of that bar line that is a guess of HeliBoard's own (up to six)
 * @param fillBefore the fill words among the three that were shown
 * @param behindTap the word before was tapped and the keyboard wrote its space
 * @param barAfter the bar after one and after two letters, for a word typed straight through
 * @param packSentence what the word's first `engine` line says of the bar's language; null for a word without one
 * @param tapped the word was tapped from the bar before its first letter
 * @param twoBack the word before [before] in the same sentence, as [Sentences.before] would give
 *     it (design 7.33): the `before` of the place that [before] names; null where [before] is
 *     null or the start of a sentence, or is not the word of a place
 */
class Place(
    val session: Int, val languages: List<String>, val word: String, val before: String?, val wordsBefore: List<String>,
    val barBefore: BarSeen?, val stockBefore: List<String>, val fillBefore: List<String>, val behindTap: Boolean,
    val barAfter: Map<Int, BarSeen>, val packSentence: Boolean?, val tapped: Boolean, val twoBack: String? = null,
) {
    val lang: String? get() = barBefore?.lang
}

/**
 * Finds the places where a word begins in a recording, with the words before and the bars that
 * were on screen: before the first letter, after one letter and after two. The rules are those
 * of the measurement this package was designed on: a place is a `word` line; it is kept if its
 * word is letters and no backspace took it back; a word typed again after a backspace into it
 * counts once, with the bar of its first letter.
 *
 * Three things the keyboard writes without a `word` line are read as they stand in the box
 * (the measurement missed them, and their letters ran into the next word):
 * - a word tapped from the bar that gets its space (`pick` with `open` and `autoSpace`) is
 *   finished there, and is a place like any other; if its space is deleted the keyboard takes
 *   the word up again and its `word` line follows, so it still counts once;
 * - a number typed on its own: no word, and the word behind it has no word before it;
 * - the typed letters that come back when a fix is taken back: no place, but the word before
 *   the next one.
 */
object NextPlaces {
    /** @param repeated sessions left out because an earlier file already held them */
    class Places(val kept: List<Place>, val wordLines: Int, val takenBack: Int, val notLetters: Int, val sessions: Int, val repeated: Int = 0) {
        operator fun plus(other: Places) = Places(
            kept + other.kept, wordLines + other.wordLines, takenBack + other.takenBack, notLetters + other.notLetters, sessions + other.sessions,
            repeated + other.repeated,
        )
    }

    /** Sessions of one file, as the command line names them: `<file name>:all`, `<file name>:n` or `<file name>:a-b`, counted from 0 in that file. */
    class Chosen(val file: String, val sessions: IntRange?) {
        fun holds(file: String, index: Int) = file == this.file && (sessions == null || index in sessions)

        companion object {
            fun parse(text: String): Chosen {
                val at = text.lastIndexOf(':')
                val file = if (at > 0) text.substring(0, at) else ""
                val which = if (at > 0) text.substring(at + 1) else ""
                val range = when {
                    which == "all" -> null
                    which.toIntOrNull() != null -> which.toInt().let { it..it }
                    else -> which.split('-').mapNotNull { it.toIntOrNull() }.takeIf { it.size == 2 && which.count { c -> c == '-' } == 1 }?.let { it[0]..it[1] }
                        ?: IntRange.EMPTY
                }
                require(file.isNotEmpty() && (range == null || (!range.isEmpty() && range.first >= 0))) {
                    "\"$text\" names no sessions: <file name>:all, <file name>:n or <file name>:a-b"
                }
                return Chosen(file, range)
            }
        }
    }

    /**
     * The places of several recordings (design 7.33).
     *
     * @param all the places that are counted; with a half asked for, that half of them
     * @param halves the same places as two halves: every other remaining session of each file
     * @param apart the places of the sessions set apart, which are in no other count
     * @param skipped the sessions left out by name, and those that repeat one of them
     */
    class Files(val all: Places, val halves: List<Places>, val apart: Places, val skipped: Int)

    /**
     * Reads the recordings in their order. A session that an earlier file already held (the same
     * `at` on its session line) is read once and counted in [Places.repeated]. The sessions of
     * [skip], and any session that repeats one of them, are in no count; those of [apart] are
     * counted on their own. [half]: only the remaining sessions with an even (0) or odd (1)
     * number among each file's remaining ones.
     *
     * @param files a file's name (its path's last part is compared) and its sessions
     */
    fun ofFiles(files: List<Pair<String, List<RecSession>>>, skip: List<Chosen> = emptyList(), apart: List<Chosen> = emptyList(), half: Int? = null): Files {
        fun name(path: String) = path.substringAfterLast('/').substringAfterLast('\\')
        fun at(session: RecSession) = session.lines.firstOrNull { it.kind == "session" }?.text("at")
        val skippedAt = HashSet<String>()
        for ((path, sessions) in files) sessions.forEachIndexed { index, session ->
            if (skip.any { it.holds(name(path), index) }) at(session)?.let(skippedAt::add)
        }
        val seen = HashSet<String>()
        var skipped = 0
        var repeated = 0
        val setApart = ArrayList<RecSession>()
        val halves = listOf(ArrayList<RecSession>(), ArrayList<RecSession>())
        val main = ArrayList<RecSession>()
        for ((path, sessions) in files) {
            var remaining = 0
            sessions.forEachIndexed { index, session ->
                val key = at(session)
                when {
                    skip.any { it.holds(name(path), index) } || (key != null && key in skippedAt) -> skipped++
                    key != null && !seen.add(key) -> repeated++
                    apart.any { it.holds(name(path), index) } -> setApart.add(session)
                    else -> {
                        val number = remaining++ % 2
                        halves[number].add(session)
                        if (half == null || half == number) main.add(session)
                    }
                }
            }
        }
        val all = of(main).let { Places(it.kept, it.wordLines, it.takenBack, it.notLetters, it.sessions, repeated) }
        return Files(all, halves.map { of(it) }, of(setApart), skipped)
    }

    private val WORD = Regex("""\p{L}+(?:'\p{L}+)*""")
    private const val SENTENCE_ENDS = ".?!\n"

    /** The kind of a bar's word since 0.24.0: a guess from the two words before that took the first place and was HeliBoard's second guess. */
    const val MOVED_OWN_SECOND = "next2-first-own2"
    private val START = Any()
    private val UNKNOWN = Any()
    private val NUMBER = Any() // a number stands before the cursor: no word before, as UNKNOWN

    private class Draft(val session: Int, val languages: List<String>, val word: String?, val before: String?, val twoBack: String?) {
        var typed = ""
        var written = ""
        var starts = false
        var ownSentence: Boolean? = null
        var language: String? = null
        var barBefore: BarSeen? = null
        var stock: List<String> = emptyList()
        var fill: List<String> = emptyList()
        var behindTap = false
        var barAfter: Map<Int, BarSeen> = emptyMap()
        var packSentence: Boolean? = null
        var tapped = false
        var gone = false
        var tap = false // finished by a tap with its space: no `word` line
        var by: String? = null
        var cursorInside = false
    }

    /**
     * A `word` line as the reading of the sentence's language needs it (design 7.22).
     *
     * @param typed the letters as they were typed, [written] what the keyboard wrote for them
     * @param kept the word is letters and no backspace took it back
     * @param startsSentence it is the first word of a text box, the first behind a moved cursor,
     *     or stands behind a mark that ends a sentence
     * @param barSentence what the first `engine` line of this typing of the word says of the
     *     bar's language; for a word without one, what the typing it continues said; else null
     * @param language the `lang` of the word's line (since 0.16.0, a keyboard with several
     *     languages): the tag of the language the sentence was read as while the word was typed
     * @param before the word before as [Sentences.wordBefore] would give it: [Sentences.START], or
     *     null behind a moved cursor, a word that is not letters or a deleted stretch
     * @param by who decided what was written, as the word's line names it (`typed`, `heliboard`,
     *     `pick`, a rule); `pick` for a tapped word without a line of its own
     * @param tapped the word was finished by a tap that gave it its space: it is listed only with taps
     * @param cursorInside a later `cursor` line of the same text box stood inside the word's
     *     letters or right behind them: what became of the word cannot be followed from there
     */
    class Written(
        val session: Int, val typed: String, val written: String, val kept: Boolean, val startsSentence: Boolean, val barSentence: Boolean?,
        val language: String? = null, val before: String? = null, val by: String? = null, val tapped: Boolean = false,
        val cursorInside: Boolean = false,
    )

    /**
     * Every `word` line of [sessions] in its order, the ones taken back too. [withTaps]: also the
     * words that a tap finished with its space, each where it was tapped (design 7.34: what
     * stood in a taken-back word's place in the end may be a tap).
     */
    fun written(sessions: List<RecSession>, firstSession: Int = 0, withTaps: Boolean = false): List<Written> {
        val drafts = ArrayList<Draft>()
        sessions.forEachIndexed { index, session -> read(session, firstSession + index, drafts) }
        return drafts.filter { withTaps || !it.tap }.map {
            Written(
                it.session, it.typed, it.written, it.word != null && !it.gone, it.starts, it.ownSentence ?: it.packSentence, it.language, it.before,
                it.by, it.tap, it.cursorInside,
            )
        }
    }

    /** @param firstSession the number of the first of [sessions] */
    fun of(sessions: List<RecSession>, firstSession: Int = 0): Places {
        val drafts = ArrayList<Draft>()
        sessions.forEachIndexed { index, session -> read(session, firstSession + index, drafts) }
        val kept = ArrayList<Place>()
        val recent = ArrayList<String>()
        var session = -1
        for (draft in drafts) {
            if (draft.word == null || draft.gone) continue
            if (draft.session != session) recent.clear()
            session = draft.session
            kept.add(
                Place(
                    draft.session, draft.languages, draft.word, draft.before, recent.takeLast(4), draft.barBefore, draft.stock, draft.fill,
                    draft.behindTap, draft.barAfter, draft.packSentence, draft.tapped, draft.twoBack,
                ),
            )
            recent.add(draft.word)
        }
        return Places(kept, drafts.size, drafts.count { it.gone }, drafts.count { it.word == null }, sessions.size)
    }

    private fun read(session: RecSession, number: Int, drafts: ArrayList<Draft>) {
        val languages = session.lines.firstOrNull { it.kind == "session" }?.let { line ->
            (line.json["languages"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content }
        }.orEmpty().map { Locale.forLanguageTag(it).language }.distinct()
        // what stands before the cursor: START, UNKNOWN, or the number of a draft
        var context = arrayListOf<Any>(START)
        var opened = 0 // letters of the word being typed
        var tail = "" // what was written behind the last word
        var lastBar: RecLine? = null // the last bar line with no word open
        var before: RecLine? = null // the bar before the first letter
        var tapped = false
        var inherit: Draft? = null // the word that a backspace opened again
        var clean = false // typed straight through so far
        var after = HashMap<Int, BarSeen>()
        var firstEngine: Boolean? = null
        var offer: String? = null
        var behindTap = false // the word before was tapped and got its space
        var tapWithSpace = false
        var moved = false // the cursor was moved and no word was written since
        var boxStart = drafts.size // the first word of the text box

        fun reset(token: Any) {
            context = arrayListOf(token)
            opened = 0; tail = ""; lastBar = null; before = null; tapped = false; inherit = null
            clean = false; after = HashMap(); firstEngine = null; offer = null; behindTap = false; tapWithSpace = false
        }

        /** A word is finished: by its `word` line, or by a tap that gave it its space. */
        fun close(text: String, typed: String, separator: String, language: String?, byTap: Boolean, by: String?) {
            val written = text.replace('’', '\'')
            val isWord = WORD.matches(written)
            val draft = Draft(
                number, languages, written.takeIf { isWord },
                when (val last = context.last()) {
                    START -> Sentences.START
                    UNKNOWN, NUMBER -> null
                    is String -> last.takeIf { WORD.matches(it) }
                    else -> drafts[last as Int].word
                },
                // the second word back is the word before of the word before, where that is a word of its own
                (context.last() as? Int)?.let { drafts[it] }?.takeIf { it.word != null }?.before,
            )
            draft.typed = typed
            draft.language = language
            draft.written = written
            draft.by = by
            // Since 0.22.0 a word tapped as HeliBoard's own suggestion has its space too: its `word`
            // line names no separator, the space is the tap's.
            val spaceOfTap = tapWithSpace && separator.isEmpty()
            draft.tap = byTap || spaceOfTap
            draft.starts = context.last() === START || (moved && context.size == 1 && context.last() === UNKNOWN)
            draft.ownSentence = firstEngine
            moved = false
            val first = inherit
            if (first != null) {
                draft.barBefore = first.barBefore; draft.stock = first.stock; draft.fill = first.fill
                draft.behindTap = first.behindTap; draft.tapped = first.tapped; draft.packSentence = first.packSentence ?: firstEngine
            } else {
                val bar = before
                if (bar != null) {
                    val entries = bar.list("words")
                    draft.barBefore = beforeWord(bar, entries)
                    draft.stock = stockOf(entries)
                    draft.fill = entries.take(NextWordBar.SLOTS).filter { kind(it) == "fill" || kind(it) == "continuation" }.map(::text)
                }
                draft.behindTap = behindTap
                draft.tapped = tapped
                draft.packSentence = firstEngine
                if (clean) draft.barAfter = after
            }
            drafts.add(draft)
            context.add(if (isWord) drafts.size - 1 else UNKNOWN)
            opened = 0
            tail = if (spaceOfTap) " " else separator
            lastBar = null; before = null; tapped = false; inherit = null
            clean = false; after = HashMap(); firstEngine = null; offer = null
            behindTap = byTap || tapWithSpace
            tapWithSpace = false
            if (tail.any { it in SENTENCE_ENDS }) context.add(START)
        }

        for (line in session.lines) {
            when (line.kind) {
                "field" -> {
                    reset(START)
                    moved = false
                    boxStart = drafts.size
                }
                "cursor" -> {
                    reset(UNKNOWN)
                    moved = true
                    // the word the cursor stands in, or right behind
                    val head = line.text("before").replace('’', '\'').takeLastWhile { it.isLetterOrDigit() || it == '\'' }
                    if (head.isNotEmpty()) {
                        val whole = head + line.text("after").replace('’', '\'').takeWhile { it.isLetterOrDigit() || it == '\'' }
                        for (at in boxStart until drafts.size) if (drafts[at].written == whole) drafts[at].cursorInside = true
                    }
                }
                "bar" -> when {
                    opened == 0 -> lastBar = line
                    opened <= 2 && clean -> after[opened] = whileTyping(line, offer)
                }
                "engine" -> {
                    if (firstEngine == null) firstEngine = line.flag("barSentence")
                    offer = if (line.has("offer")) line.textOrNull("offer") else null
                }
                "key" -> {
                    val out = line.text("out")
                    if (out.length == 1 && out[0].isDigit() && opened == 0) {
                        // a number is written straight into the box: no word, and none before the next one
                        tail += out
                        if (context.last() !== NUMBER) context.add(NUMBER)
                    } else if (out.length == 1 && (out[0].isLetterOrDigit() || (out == "'" && opened > 0))) {
                        if (opened == 0) {
                            before = lastBar
                            clean = true
                            after = HashMap()
                        }
                        opened++
                        offer = null
                    } else if (out.isNotEmpty() && opened == 0) {
                        tail += out
                        if (out.any { it in SENTENCE_ENDS } && context.last() !== START) context.add(START)
                    }
                }
                "space" -> if (opened == 0) tail += " "
                "pick" -> {
                    val form = line.text("w")
                    val last = (context.last() as? Int)?.let { drafts[it] }
                    if (opened == 0 && last != null && last.tap && tail == " " && form.length > last.written.length && form.startsWith(last.written)) {
                        // a longer form tapped right behind a tapped form replaces it
                        context.removeLast()
                        last.gone = true
                        inherit = last
                    }
                    if (opened == 0) {
                        before = lastBar
                        tapped = true
                    }
                    clean = false
                    opened = maxOf(1, form.length)
                    tapWithSpace = line.flag("autoSpace")
                    // with its space the tapped word is finished, and the keyboard writes no `word` line for it
                    if (tapWithSpace && line.flag("open")) close(form, "", " ", null, byTap = true, by = "pick")
                }
                "word" -> close(
                    line.text("written"), line.text("typed"), line.text("sep"),
                    if (line.has("lang")) line.text("lang").takeIf { it.isNotEmpty() } else null, byTap = false, by = line.text("by"),
                )
                "undo" -> if (line.text("what") == "fix" && opened == 0) {
                    // the typed letters stand in the box again: no place, but the word before the next one
                    context.add(line.text("back"))
                    tail = " "
                }
                "backspace" -> {
                    clean = false
                    var left = maxOf(1, line.text("deleted").length)
                    if (line.text("what") == "word" && opened == 0 && tail.isEmpty()) left = Int.MAX_VALUE
                    val ofWord = minOf(left, opened)
                    opened -= ofWord
                    left -= ofWord
                    if (left > 0 && opened == 0) {
                        val ofTail = minOf(left, tail.length)
                        tail = tail.dropLast(ofTail)
                        left -= ofTail
                        if (ofTail > 0 && context.last() === START && context.size > 1 && tail.none { it in SENTENCE_ENDS }) context.removeLast()
                        if (ofTail > 0 && context.last() === NUMBER && tail.none(Char::isDigit)) context.removeLast()
                        val tap = (context.last() as? Int)?.let { drafts[it] }?.takeIf { it.tap }
                        if (ofTail > 0 && left == 0 && tail.isEmpty() && tap != null) {
                            // the automatic space is gone: the keyboard takes the tapped word up again
                            context.removeLast()
                            tap.gone = true
                            opened = maxOf(1, tap.written.length)
                            inherit = tap
                            before = null; lastBar = null; behindTap = false
                        }
                        if (left > 0 && tail.isEmpty() && context.size > 1) {
                            val last = context.removeLast()
                            if (last is Int) {
                                val taken = drafts[last]
                                taken.gone = true
                                val stays = taken.word!!.length.toLong() - left
                                if (stays > 0) {
                                    opened = stays.toInt()
                                    inherit = taken
                                } else {
                                    opened = 0
                                    inherit = null
                                }
                            }
                            before = null
                            lastBar = null
                            behindTap = false
                        } else if (left > 0 && context.size == 1) {
                            context = arrayListOf(UNKNOWN)
                        }
                    }
                }
            }
        }
    }

    private fun text(entry: JsonObject) = (entry["w"] as JsonPrimitive).content
    private fun kind(entry: JsonObject) = (entry["kind"] as? JsonPrimitive)?.content ?: ""

    /**
     * HeliBoard's own guesses of a recorded bar, in its order. Since 0.24.0 a guess from the two
     * words before that took the first place may have been HeliBoard's second guess (kind
     * [MOVED_OWN_SECOND]): it is put back there, so that the bar of the pairs alone is 0.23.1's.
     */
    private fun stockOf(entries: List<JsonObject>): List<String> {
        val stock = entries.filter { kind(it) == "heliboard" }.map(::text).toMutableList()
        entries.firstOrNull { kind(it) == MOVED_OWN_SECOND }?.let { stock.add(minOf(1, stock.size), text(it)) }
        return stock
    }

    private fun beforeWord(bar: RecLine, entries: List<JsonObject>): BarSeen {
        val shown = entries.take(NextWordBar.SLOTS)
        return BarSeen(shown.map(::text), shown.map(::kind), null, NextWordBar.SLOTS, 0, null, if (bar.has("lang")) bar.text("lang") else null)
    }

    /**
     * The strip while a word is typed. Since 0.12.0 the line says which entries it showed; before
     * that they are the first three different words of the list, which holds the typed letters twice.
     */
    private fun whileTyping(bar: RecLine, offer: String?): BarSeen {
        val entries = bar.list("words")
        val shown = if (bar.has("shown")) {
            (bar.json["shown"] as JsonArray).mapNotNull { (it as? JsonPrimitive)?.content?.toIntOrNull() }.mapNotNull(entries::getOrNull)
        } else {
            entries.distinctBy(::text).take(NextWordBar.SLOTS)
        }
        val words = shown.filter { kind(it) != "typed" }
        val typedShown = shown.size - words.size
        val typed = entries.firstOrNull()?.takeIf { kind(it) == "typed" }?.let(::text)
        val kept = if (bar.number("willWrite") >= 0 || words.firstOrNull()?.let(::kind) == "fix") 1 else 0
        return BarSeen(
            words.map(::text), words.map(::kind), typed, NextWordBar.SLOTS - minOf(typedShown, NextWordBar.SLOTS), kept, offer,
            if (bar.has("lang")) bar.text("lang") else null,
        )
    }
}
