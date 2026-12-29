package suffixchain.cli

import suffixchain.engine.NextWordBar
import suffixchain.engine.NextWordGuesses
import suffixchain.engine.NextWords
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * One way to build the bar, for a row of the report.
 *
 * @param guessFirstFrom from how many typed letters the guess stands before today's first entry
 * @param askKnown a guess must be a word the keyboard knows and does not hold back
 * @param otherTables another language's table answers where the sentence's has nothing
 * @param tables which of the report's table folders is asked, from 0
 * @param twoWords false: the pairs alone are asked, which is the bar of 0.23.1 (design 7.33)
 * @param strongShare from this share a guess from two words before takes the first place before a
 *     word; null: it is never moved
 * @param pairShare for a later decision: a pair's guess is moved too, from this share, which is
 *     estimated from the weights the table stores for the word before
 */
class NextSetting(
    val name: String, val guessFirstFrom: Int = NextWordBar.GUESS_FIRST_FROM, val askKnown: Boolean = true, val otherTables: Boolean = true, val tables: Int = 0,
    val twoWords: Boolean = true, val strongShare: Int? = NextWordBar.STRONG_SHARE, val pairShare: Int? = null,
) {
    /** The same row for another folder of tables. */
    fun at(tables: Int) = NextSetting(name, guessFirstFrom, askKnown, otherTables, tables, twoWords, strongShare, pairShare)
}

/** The rule that sets the share from which a guess from two words before takes the first place (design 7.33). */
object NextProof {
    /** The shares that are tried: 30%, 40%, 50% and 70% of [NextWords.SHARE_FULL]. */
    val SHARES = listOf(60, 80, 100, 140)

    /** How often a guess was moved to the first place, how often it was the written word, and how often the entry that lost the place was. */
    class Moved(val moved: Int, val right: Int, val lostRight: Int)

    /** A folder of tables and a share, counted over all sessions and over each half of them. */
    class Candidate(val tables: String, val share: Int, val all: Moved, val half0: Moved, val half1: Moved)

    /** Over all sessions the moved guesses are right at least three times as often as the entries that lost the first place, and on neither half less often. */
    fun passes(c: Candidate): Boolean =
        c.all.right >= 3 * c.all.lostRight && c.all.right > 0 && c.half0.right >= c.half0.lostRight && c.half1.right >= c.half1.lostRight

    /**
     * Of each folder its lowest share that passes; among the folders the lower share, then the
     * larger gain (right less lost, over all sessions), then the tables named later. Null where
     * nothing passes.
     */
    fun choose(candidates: List<Candidate>): Candidate? {
        var best: Candidate? = null
        for (list in candidates.groupBy { it.tables }.values) {
            val lowest = list.filter(::passes).minByOrNull { it.share } ?: continue
            val held = best
            fun gain(c: Candidate) = c.all.right - c.all.lostRight
            if (held == null || lowest.share < held.share || (lowest.share == held.share && gain(lowest) >= gain(held))) best = lowest
        }
        return best
    }
}

/**
 * The report of design 7.21: for every place where a word begins in the recordings, the bar that
 * the tables of word pairs would have built, from the recorded guesses of HeliBoard and the real
 * tables and rule, against the bar that was recorded. It prints counts only. Since design 7.33
 * the tables are asked with the two words before, and the report says how often a guess that
 * follows them often enough would have taken the first place, and at what price.
 */
object NextReport {
    const val BEFORE = "before the first letter"
    const val BEFORE_WITH_BAR = "the same, only places with a bar line"
    const val AFTER_ONE = "after one letter"
    const val AFTER_TWO = "after two letters"
    const val ONE_PLACE = "one place only, before the first letter"
    private val MOMENTS = listOf(BEFORE, BEFORE_WITH_BAR, AFTER_ONE, AFTER_TWO, ONE_PLACE)
    /** All places, those in a sentence of the pack's language and the others, and the places by their sentence's language. */
    private val GROUPS = listOf("all", "pack", "other", "tr", "en", "sv", "named")

    /**
     * The group of places whose bar line before the first letter names the bar's language: the
     * bars recorded on 0.15.0 or later, which already had a guess from the table of pairs. The
     * count design 7.33 was written on is this group.
     */
    const val NAMED = "named"

    /** The gate of design 7.21. */
    const val GATE_BEFORE = 0.13
    const val GATE_AFTER_ONE = 0.26

    const val AS_BUILT = "as built"
    const val PAIRS_ALONE = "the pairs alone (0.23.1)"
    const val NEVER_MOVED = "two words, never moved"

    /** The name of the row in which a guess from two words before is moved from [share]. */
    fun movedFrom(share: Int) = "moved from ${share * 100 / NextWords.SHARE_FULL}%"

    val SETTINGS = listOf(
        NextSetting(AS_BUILT),
        NextSetting(PAIRS_ALONE, twoWords = false),
        NextSetting(NEVER_MOVED, strongShare = null),
    ) + NextProof.SHARES.map { NextSetting(movedFrom(it), strongShare = it) } + listOf(
        NextSetting("a pair's guess moved too, from 50% (estimate)", pairShare = NextWords.SHARE_FULL / 2),
        NextSetting("today's entry first at every length", guessFirstFrom = Int.MAX_VALUE),
        NextSetting("the guess first from two letters", guessFirstFrom = 2),
        NextSetting("without asking whether the keyboard knows the word", askKnown = false),
        NextSetting("without the answer of another language's table", otherTables = false),
    )

    /**
     * @param group all, pack (places in a sentence of the pack's language) or other
     * @param today how often the written word stood on the recorded bar
     * @param right how often it stands on the bar this setting builds
     * @param first before the first letter: how often it stands in that bar's first place
     * @param moved how often a guess took the first place by its share, from another entry
     * @param movedRight how often that guess was the written word
     * @param lostRight how often the entry that stood first without the move was the written word
     * @param todayFirst before the first letter: how often it stood in the recorded bar's first place
     */
    class Row(
        val table: String, val setting: String, val moment: String, val group: String,
        val places: Int, val today: Int, val right: Int, val newlyRight: Int, val newlyWrong: Int,
        val first: Int = 0, val moved: Int = 0, val movedRight: Int = 0, val lostRight: Int = 0, val todayFirst: Int = 0,
    )

    /** How a place's language was read: from its bar line, its engine line, or the word before; [tie]: the other languages could not be told apart. */
    private class Read(val language: String, val source: String, val tie: Boolean)

    private class Counter {
        var places = 0; var today = 0; var right = 0; var newlyRight = 0; var newlyWrong = 0
        var first = 0; var moved = 0; var movedRight = 0; var lostRight = 0; var todayFirst = 0
        fun add(wasRight: Boolean, isRight: Boolean, isFirst: Boolean = false, wasMoved: Boolean = false, lost: Boolean = false, wasFirst: Boolean = false) {
            if (wasFirst) todayFirst++
            places++
            if (wasRight) today++
            if (isRight) right++
            if (isRight && !wasRight) newlyRight++
            if (wasRight && !isRight) newlyWrong++
            if (isFirst) first++
            if (wasMoved) moved++
            if (wasMoved && isFirst) movedRight++
            if (lost) lostRight++
        }
    }

    /**
     * @param tables a name and the tables of one folder each; the first is the one that ships
     * @param lists per language the keyboard's own word list with its counts (0: a word it holds back)
     * @param packKnows whether the pack has a word
     */
    fun rows(
        places: List<Place>, tables: List<Pair<String, NextWordGuesses>>, lists: Map<String, Map<String, Int>>, packKnows: (String) -> Boolean,
        packLanguage: String, settings: List<NextSetting>,
    ): List<Row> {
        val languages = languagesOf(places, tables.first().second, packLanguage)
        return settings.flatMap { setting ->
            val (tableName, guesses) = tables[setting.tables]
            val counters = MOMENTS.associateWith { GROUPS.associateWith { Counter() } }
            val known: (String, String) -> Boolean = if (setting.askKnown) { word, language -> knows(word, language, lists, packKnows, packLanguage) } else { _, _ -> true }
            places.forEachIndexed { index, place ->
                val language = languages[index].language
                val pack = language == packLanguage
                val others = place.languages.filter { it != language }
                fun count(
                    moment: String, wasRight: Boolean, isRight: Boolean, isFirst: Boolean = false, wasMoved: Boolean = false, lost: Boolean = false,
                    wasFirst: Boolean = false,
                ) {
                    for (group in listOfNotNull("all", if (pack) "pack" else "other", language, NAMED.takeIf { place.lang != null })) {
                        counters.getValue(moment)[group]?.add(wasRight, isRight, isFirst, wasMoved, lost, wasFirst)
                    }
                }
                fun right(bar: List<String>) = bar.any { fold(it, pack) == fold(place.word, pack) }
                fun ask(letters: String, limit: Int) = guesses.after(
                    language, others, place.before, letters, limit, setting.otherTables, twoBack = if (setting.twoWords) place.twoBack else null, known = known,
                )

                // before the first letter
                val answer = ask("", NextWordBar.SLOTS)
                val guessed = answer?.words ?: emptyList()
                val recorded = place.barBefore
                val today = recorded != null && right(recorded.words)
                val todayFirst = recorded != null && right(recorded.words.take(1))
                var moved = false
                var lost = false
                val built = when {
                    // behind a tapped form the bar holds longer forms and one guess: that place is the table's, however strong the guess
                    recorded != null && place.behindTap && recorded.kinds.firstOrNull() == "continuation" -> {
                        val at = recorded.kinds.indexOf("heliboard")
                        val best = NextWordBar.behindForm(guessed, place.stockBefore) { it }.firstOrNull()
                        if (at < 0 || best == null) recorded.words else recorded.words.toMutableList().also { it[at] = best }
                    }
                    else -> {
                        val plain = (NextWordBar.beforeWord(place.stockBefore, guessed, { it }) + place.fillBefore).take(NextWordBar.SLOTS)
                        val strong = answer != null && (
                            (setting.strongShare != null && NextWordBar.strong(answer.fromTwo, answer.share, setting.strongShare)) ||
                                (setting.pairShare != null && answer.fromTwo == 0 && pairShare(guesses, answer, place.before) >= setting.pairShare)
                            )
                        if (!strong) {
                            plain
                        } else {
                            val bar = (NextWordBar.beforeWord(place.stockBefore, guessed, { it }, strong = true) + place.fillBefore).take(NextWordBar.SLOTS)
                            moved = fold(bar.first(), pack) != fold(plain.first(), pack)
                            lost = moved && right(plain.take(1))
                            bar
                        }
                    }
                }
                count(BEFORE, today, right(built), right(built.take(1)), moved, lost, todayFirst)
                if (recorded != null) count(BEFORE_WITH_BAR, today, right(built), right(built.take(1)), moved, lost, todayFirst)
                count(ONE_PLACE, right(place.stockBefore.take(1)), right(NextWordBar.behindForm(guessed, place.stockBefore) { it }.take(1)))

                // while the word is typed
                for ((letters, moment) in listOf(1 to AFTER_ONE, 2 to AFTER_TWO)) {
                    val bar = place.barAfter[letters] ?: continue
                    if (place.word.length <= letters) continue
                    val typed = bar.typed ?: place.word.take(letters)
                    val guess = NextWordBar.guess(typed, place.stockBefore, ask(typed, 1)?.words ?: emptyList(), { it })
                    val offer = bar.offer?.takeIf { offered -> bar.words.any { it.equals(offered, ignoreCase = true) } }
                    val entries = if (offer == null) bar.words else bar.words.filterNot { it.equals(offer, ignoreCase = true) }
                    val room = bar.places - (if (offer == null) 0 else 1)
                    val shown = NextWordBar.whileTyping(entries, guess, { it }, room, bar.kept, typed.length >= setting.guessFirstFrom).take(room) + listOfNotNull(offer)
                    count(moment, right(bar.words), right(shown))
                }
            }
            MOMENTS.flatMap { moment ->
                GROUPS.map { group ->
                    val c = counters.getValue(moment).getValue(group)
                    Row(tableName, setting.name, moment, group, c.places, c.today, c.right, c.newlyRight, c.newlyWrong, c.first, c.moved, c.movedRight, c.lostRight, c.todayFirst)
                }
            }
        }
    }

    /**
     * The whole report. Every folder of tables gets every row.
     *
     * @param apart the places of the sessions set apart: the same rows under a heading of their own
     * @param skipped how many sessions were left out by name
     * @param halves the two halves of [places]: with them the report ends with the proof of design
     *     7.33, the share chosen by [NextProof] and the lines the package is held to
     */
    fun of(
        places: NextPlaces.Places, tables: List<Pair<String, NextWordGuesses>>, lists: Map<String, Map<String, Int>>, packKnows: (String) -> Boolean,
        packLanguage: String, settings: List<NextSetting> = SETTINGS, apart: NextPlaces.Places? = null, skipped: Int = 0,
        halves: List<NextPlaces.Places>? = null,
    ): String {
        val out = StringBuilder()
        val kept = places.kept
        out.appendLine("next-word guesses from the word before and from the two words before (design 7.21 and 7.33); counts only")
        out.appendLine(
            "places: sessions ${places.sessions} | word lines ${places.wordLines} | taken back ${places.takenBack} | not letters ${places.notLetters} | " +
                "kept ${kept.size} | kept without a bar line before the first letter ${kept.count { it.barBefore == null }} | typed straight through with a bar " +
                "after one letter ${kept.count { it.barAfter[1] != null && it.word.length > 1 }} | after two ${kept.count { it.barAfter[2] != null && it.word.length > 2 }}",
        )
        out.appendLine(
            "  sessions left out: $skipped | sessions read once though a later file holds them again: ${places.repeated} | " +
                "the second word back is told for ${kept.count { it.twoBack != null }} of the ${kept.count { it.before != null && it.before.isNotEmpty() }} places behind a word",
        )
        out.appendLine(
            "  (the measurement of 7.21, on the four recordings together: kept 3,164 | without a bar line 336 | after one letter 1,615 | after two 1,431; " +
                "it left out the words tapped with their space, which this reader counts: 3,332 kept on the same files)",
        )
        val all = tables.indices.flatMap { folder -> settings.map { it.at(folder) } }

        fun block(places: List<Place>): List<Row> {
            val read = languagesOf(places, tables.first().second, packLanguage)
            out.appendLine(
                "sentence's language: cannot be told between the other languages ${read.count { it.tie }} | from the bar line ${read.count { it.source == "bar" }} | " +
                    "from the engine line ${read.count { it.source == "engine" }} | from the word before ${read.count { it.source == "before" }} | " +
                    read.groupingBy { it.language }.eachCount().toSortedMap().entries.joinToString(", ") { "${it.key} ${it.value}" },
            )
            val rows = rows(places, tables, lists, packKnows, packLanguage, all)
            for (setting in all) {
                val table = tables[setting.tables].first
                out.appendLine()
                out.appendLine("== ${setting.name} (tables: $table)")
                for (moment in MOMENTS) {
                    out.appendLine("  $moment")
                    for (group in GROUPS) {
                        val row = rows.single { it.table == table && it.setting == setting.name && it.moment == moment && it.group == group }
                        if (group == NAMED || (row.places == 0 && group !in listOf("all", "pack", "other"))) continue
                        out.append(
                            "    %-6s places %5d | today %5d (%s) | with the tables %5d (%s) | newly right %4d | newly wrong %4d".format(
                                Locale.ROOT, group, row.places, row.today, share(row.today, row.places), row.right, share(row.right, row.places), row.newlyRight, row.newlyWrong,
                            ),
                        )
                        if (moment == BEFORE || moment == BEFORE_WITH_BAR) {
                            out.append(" | first %5d | moved %4d, right %4d, the entry that lost the place right %4d".format(Locale.ROOT, row.first, row.moved, row.movedRight, row.lostRight))
                        }
                        out.appendLine()
                    }
                }
            }
            return rows
        }

        val rows = block(kept)
        val main = settings.first().name
        val shipped = tables.first().first
        fun row(moment: String, group: String) = rows.single { it.table == shipped && it.setting == main && it.moment == moment && it.group == group }
        val before = row(BEFORE, "all")
        val afterOne = row(AFTER_ONE, "all")
        val packBefore = row(BEFORE, "pack")
        val packAfterOne = row(AFTER_ONE, "pack")
        val conditions = listOf(
            "before the first letter, all: ${share(before.right, before.places)} against at least ${percent(GATE_BEFORE)}" to
                (before.places > 0 && before.right >= GATE_BEFORE * before.places),
            "after one letter, all: ${share(afterOne.right, afterOne.places)} against at least ${percent(GATE_AFTER_ONE)}" to
                (afterOne.places > 0 && afterOne.right >= GATE_AFTER_ONE * afterOne.places),
            "before the first letter, pack-language sentences: ${packBefore.right} against today's ${packBefore.today}" to (packBefore.right >= packBefore.today),
            "after one letter, pack-language sentences: ${packAfterOne.right} against today's ${packAfterOne.today}" to (packAfterOne.right >= packAfterOne.today),
        )
        out.appendLine()
        out.appendLine("the line of design 7.21, for \"$main\" with the tables of $shipped:")
        out.appendLine(if (conditions.all { it.second }) "gate: met" else "gate: NOT MET")
        for ((text, met) in conditions) out.appendLine("  $text: ${if (met) "holds" else "NOT MET"}")

        if (halves != null) proof(out, rows, kept, halves, tables, lists, packKnows, packLanguage)

        if (apart != null) {
            out.appendLine()
            out.appendLine("==== the sessions set apart: sessions ${apart.sessions} | kept ${apart.kept.size}; they are in no count above and in no line of the proof")
            block(apart.kept)
        }
        return out.toString()
    }

    /** The proof of design 7.33: the candidates of [NextProof], its choice, and the lines the package is held to. */
    private fun proof(
        out: StringBuilder, rows: List<Row>, places: List<Place>, halves: List<NextPlaces.Places>, tables: List<Pair<String, NextWordGuesses>>,
        lists: Map<String, Map<String, Int>>, packKnows: (String) -> Boolean, packLanguage: String,
    ) {
        fun moved(of: List<Place>, folder: Int, share: Int): NextProof.Moved {
            val row = rows(of, tables, lists, packKnows, packLanguage, listOf(NextSetting("moved", strongShare = share, tables = folder)))
                .single { it.moment == BEFORE && it.group == "all" }
            return NextProof.Moved(row.moved, row.movedRight, row.lostRight)
        }
        val candidates = tables.indices.flatMap { folder ->
            NextProof.SHARES.map { share ->
                NextProof.Candidate(tables[folder].first, share, moved(places, folder, share), moved(halves[0].kept, folder, share), moved(halves[1].kept, folder, share))
            }
        }
        out.appendLine()
        out.appendLine("==== the proof of design 7.33")
        out.appendLine(
            "the count the design was written on (design 7.33: 1,389 bars of 0.15.0 or later, the word among the recorded three 235, first 99; with two words " +
                "236 and 98; moved from 50% first 103, from 30% 107), here on the places whose bar line names its language:",
        )
        for ((table, _) in tables) {
            fun named(setting: String) = rows.single { it.table == table && it.setting == setting && it.moment == BEFORE && it.group == NAMED }
            val recorded = named(PAIRS_ALONE)
            out.appendLine(
                "  %-12s bars %d | recorded: among the three %d, first %d | rebuilt with the pairs alone: %d, %d | two words, never moved: %d, %d | first, moved from %s".format(
                    Locale.ROOT, table, recorded.places, recorded.today, recorded.todayFirst, recorded.right, recorded.first, named(NEVER_MOVED).right, named(NEVER_MOVED).first,
                    NextProof.SHARES.joinToString(", ") { "${it * 100 / NextWords.SHARE_FULL}%: ${named(movedFrom(it)).first}" },
                ),
            )
        }
        out.appendLine("candidates (a guess from two words before moved to the first place, before the first letter): moved, right, the entry that lost the place right")
        fun text(m: NextProof.Moved) = "%3d, %3d, %3d".format(Locale.ROOT, m.moved, m.right, m.lostRight)
        for (c in candidates) {
            out.appendLine(
                "  %-12s %-14s all %s | first half %s | second half %s | %s".format(
                    Locale.ROOT, c.tables, movedFrom(c.share), text(c.all), text(c.half0), text(c.half1), if (NextProof.passes(c)) "passes" else "does not pass",
                ),
            )
        }
        val choice = NextProof.choose(candidates)
        out.appendLine(
            if (choice != null) "chosen: the tables of ${choice.tables}, ${movedFrom(choice.share)}"
            else "chosen: no share passes the rule: the guess is never moved (approach A)",
        )
        val targets = if (choice != null) listOf(choice.tables to movedFrom(choice.share)) else tables.map { it.first to NEVER_MOVED }
        for ((table, setting) in targets) {
            fun row(name: String, moment: String, group: String) = rows.single { it.table == table && it.setting == name && it.moment == moment && it.group == group }
            fun met(holds: Boolean) = if (holds) "met" else "NOT met"
            out.appendLine("the lines, for \"$setting\" with the tables of $table, against \"$PAIRS_ALONE\":")
            for (moment in listOf(BEFORE, AFTER_ONE)) {
                val new = row(setting, moment, "all")
                val old = row(PAIRS_ALONE, moment, "all")
                out.appendLine("  among the three, all places, $moment: ${new.right} against ${old.right} of ${new.places}: ${met(new.right >= old.right)}")
            }
            for (group in listOf("tr", "en")) {
                for (moment in listOf(BEFORE, AFTER_ONE)) {
                    val new = row(setting, moment, group)
                    val old = row(PAIRS_ALONE, moment, group)
                    out.appendLine("  among the three, sentences in $group, $moment: ${new.right} against ${old.right} of ${new.places}, at most three under: ${met(new.right >= old.right - 3)}")
                }
            }
            for (moment in listOf(BEFORE, AFTER_ONE)) {
                val new = row(setting, moment, "sv")
                val old = row(PAIRS_ALONE, moment, "sv")
                out.appendLine("  among the three, sentences in sv, $moment: ${new.right} against ${old.right} of ${new.places} (reported, no line)")
            }
            val new = row(setting, BEFORE, "all")
            val old = row(PAIRS_ALONE, BEFORE, "all")
            out.appendLine("  in the first place before the first letter, all places: ${new.first} against ${old.first} of ${new.places}: ${met(new.first >= old.first)}")
        }
    }

    /**
     * An estimate of how often the answer's first word follows [before]: its stored weight as a
     * count, over the same for every follower the table stores for [before] (at most a hundred,
     * names struck), as a share of [NextWords.SHARE_FULL]. The table holds no counts of pairs.
     */
    private fun pairShare(guesses: NextWordGuesses, answer: NextWordGuesses.Answer, before: String?): Int {
        val table = guesses.table(answer.language) ?: return 0
        if (before == null) return 0
        fun times(next: String) = 2.0.pow(table.weight(before, next) / 10.0)
        val total = table.after(before, Int.MAX_VALUE, heldBack = true).sumOf(::times)
        return if (total <= 0) 0 else (NextWords.SHARE_FULL * times(answer.words[0]) / total).roundToInt()
    }

    /**
     * The language each place's bar went by, as far as a recording says it: since 0.15.0 the bar
     * line names it. Before that, pack language or not is on the word's first engine line, or is
     * taken from the word before in the session (the pack's at a session's start); among the other
     * languages the one whose table has more of the up to four words before is taken, the
     * keyboard's first where they are level.
     */
    private fun languagesOf(places: List<Place>, guesses: NextWordGuesses, packLanguage: String): List<Read> {
        var session = -1
        var pack = true
        return places.map { place ->
            if (place.session != session) pack = true
            session = place.session
            val named = place.lang
            val read = if (named != null) {
                Read(named, "bar", false)
            } else {
                val source = if (place.packSentence != null) "engine" else "before"
                val others = place.languages.filter { it != packLanguage }
                if (place.packSentence ?: pack || others.isEmpty()) {
                    Read(packLanguage, source, false)
                } else {
                    val scores = others.map { language -> place.wordsBefore.count { guesses.has(language, it) } }
                    val best = scores.max()
                    Read(others[scores.indexOf(best)], source, scores.count { it == best } > 1)
                }
            }
            pack = read.language == packLanguage
            read
        }
    }

    /** As the keyboard asks: the pack or the language's own list has the word, and the list does not hold it back. */
    internal fun knows(word: String, language: String, lists: Map<String, Map<String, Int>>, packKnows: (String) -> Boolean, packLanguage: String): Boolean {
        val list = lists[language]
        val capital = word.replaceFirstChar { it.titlecase(Locale.forLanguageTag(language)) }
        val count = maxOf(list?.get(word) ?: -1, list?.get(capital) ?: -1)
        if (count == 0) return false
        return count > 0 || (language == packLanguage && packKnows(word))
    }

    private val TURKISH = Locale.forLanguageTag("tr")

    /** Small letters for comparing; in a sentence not of the pack's language a dotless `ı` is an `i`. */
    private fun fold(word: String, pack: Boolean): String {
        val small = word.replace('’', '\'').lowercase(TURKISH)
        return if (pack) small else small.replace('ı', 'i')
    }

    private fun share(part: Int, whole: Int) = if (whole == 0) "-" else "%.1f%%".format(Locale.ROOT, 100.0 * part / whole)
    private fun percent(share: Double) = "%.0f%%".format(Locale.ROOT, 100 * share)
}
