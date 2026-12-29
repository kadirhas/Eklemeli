package suffixchain.cli

import suffixchain.engine.NextWordBar
import suffixchain.engine.NextWordGuesses
import java.util.Locale

/**
 * One way to build the bar, for a row of the report.
 *
 * @param guessFirstFrom from how many typed letters the guess stands before today's first entry
 * @param askKnown a guess must be a word the keyboard knows and does not hold back
 * @param otherTables another language's table answers where the sentence's has nothing
 * @param tables which of the report's table folders is asked, from 0
 */
class NextSetting(
    val name: String, val guessFirstFrom: Int = NextWordBar.GUESS_FIRST_FROM, val askKnown: Boolean = true, val otherTables: Boolean = true, val tables: Int = 0,
)

/**
 * The report of design 7.21: for every place where a word begins in the recordings, the bar that
 * the tables of word pairs would have built, from the recorded guesses of HeliBoard and the real
 * tables and rule, against the bar that was recorded. It prints counts only.
 */
object NextReport {
    const val BEFORE = "before the first letter"
    const val BEFORE_WITH_BAR = "the same, only places with a bar line"
    const val AFTER_ONE = "after one letter"
    const val AFTER_TWO = "after two letters"
    const val ONE_PLACE = "one place only, before the first letter"
    private val MOMENTS = listOf(BEFORE, BEFORE_WITH_BAR, AFTER_ONE, AFTER_TWO, ONE_PLACE)
    private val GROUPS = listOf("all", "pack", "other")

    /** The gate of design 7.21. */
    const val GATE_BEFORE = 0.13
    const val GATE_AFTER_ONE = 0.26

    val SETTINGS = listOf(
        NextSetting("as built"),
        NextSetting("today's entry first at every length", guessFirstFrom = Int.MAX_VALUE),
        NextSetting("the guess first from two letters", guessFirstFrom = 2),
        NextSetting("without asking whether the keyboard knows the word", askKnown = false),
        NextSetting("without the answer of another language's table", otherTables = false),
    )

    /**
     * @param group all, pack (places in a sentence of the pack's language) or other
     * @param today how often the written word stood on the recorded bar
     * @param right how often it stands on the bar this setting builds
     */
    class Row(
        val table: String, val setting: String, val moment: String, val group: String,
        val places: Int, val today: Int, val right: Int, val newlyRight: Int, val newlyWrong: Int,
    )

    /** How a place's language was read: from its bar line, its engine line, or the word before; [tie]: the other languages could not be told apart. */
    private class Read(val language: String, val source: String, val tie: Boolean)

    private class Counter {
        var places = 0; var today = 0; var right = 0; var newlyRight = 0; var newlyWrong = 0
        fun add(wasRight: Boolean, isRight: Boolean) {
            places++
            if (wasRight) today++
            if (isRight) right++
            if (isRight && !wasRight) newlyRight++
            if (wasRight && !isRight) newlyWrong++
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
                fun count(moment: String, wasRight: Boolean, isRight: Boolean) {
                    counters.getValue(moment).getValue("all").add(wasRight, isRight)
                    counters.getValue(moment).getValue(if (pack) "pack" else "other").add(wasRight, isRight)
                }
                fun right(bar: List<String>) = bar.any { fold(it, pack) == fold(place.word, pack) }
                fun table(letters: String, limit: Int) =
                    guesses.after(language, others, place.before, letters, limit, setting.otherTables, known = known)?.words ?: emptyList()

                // before the first letter
                val guessed = table("", NextWordBar.SLOTS)
                val recorded = place.barBefore
                val today = recorded != null && right(recorded.words)
                val built = when {
                    // behind a tapped form the bar holds longer forms and one guess: that place is the table's
                    recorded != null && place.behindTap && recorded.kinds.firstOrNull() == "continuation" -> {
                        val at = recorded.kinds.indexOf("heliboard")
                        val best = NextWordBar.behindForm(guessed, place.stockBefore) { it }.firstOrNull()
                        if (at < 0 || best == null) recorded.words else recorded.words.toMutableList().also { it[at] = best }
                    }
                    else -> (NextWordBar.beforeWord(place.stockBefore, guessed, { it }) + place.fillBefore).take(NextWordBar.SLOTS)
                }
                count(BEFORE, today, right(built))
                if (recorded != null) count(BEFORE_WITH_BAR, today, right(built))
                count(ONE_PLACE, right(place.stockBefore.take(1)), right(NextWordBar.behindForm(guessed, place.stockBefore) { it }.take(1)))

                // while the word is typed
                for ((letters, moment) in listOf(1 to AFTER_ONE, 2 to AFTER_TWO)) {
                    val bar = place.barAfter[letters] ?: continue
                    if (place.word.length <= letters) continue
                    val typed = bar.typed ?: place.word.take(letters)
                    val guess = NextWordBar.guess(typed, place.stockBefore, table(typed, 1), { it })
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
                    Row(tableName, setting.name, moment, group, c.places, c.today, c.right, c.newlyRight, c.newlyWrong)
                }
            }
        }
    }

    /** The whole report. A further table folder gets a row of its own, built as the first setting. */
    fun of(
        places: NextPlaces.Places, tables: List<Pair<String, NextWordGuesses>>, lists: Map<String, Map<String, Int>>, packKnows: (String) -> Boolean,
        packLanguage: String, settings: List<NextSetting> = SETTINGS,
    ): String {
        val out = StringBuilder()
        val kept = places.kept
        out.appendLine("next-word guesses from the word before (design 7.21); counts only")
        out.appendLine(
            "places: sessions ${places.sessions} | word lines ${places.wordLines} | taken back ${places.takenBack} | not letters ${places.notLetters} | " +
                "kept ${kept.size} | kept without a bar line before the first letter ${kept.count { it.barBefore == null }} | typed straight through with a bar " +
                "after one letter ${kept.count { it.barAfter[1] != null && it.word.length > 1 }} | after two ${kept.count { it.barAfter[2] != null && it.word.length > 2 }}",
        )
        out.appendLine(
            "  (the measurement, on the four recordings together: kept 3,164 | without a bar line 336 | after one letter 1,615 | after two 1,431; " +
                "it left out the words tapped with their space, which this reader counts: 3,332 kept on the same files)",
        )
        val read = languagesOf(kept, tables.first().second, packLanguage)
        out.appendLine(
            "sentence's language: cannot be told between the other languages ${read.count { it.tie }} | from the bar line ${read.count { it.source == "bar" }} | " +
                "from the engine line ${read.count { it.source == "engine" }} | from the word before ${read.count { it.source == "before" }} | " +
                read.groupingBy { it.language }.eachCount().toSortedMap().entries.joinToString(", ") { "${it.key} ${it.value}" },
        )
        val all = settings + tables.indices.drop(1).map { NextSetting("as built, with the tables of ${tables[it].first}", tables = it) }
        val rows = rows(kept, tables, lists, packKnows, packLanguage, all)
        for (setting in all) {
            out.appendLine()
            out.appendLine("== ${setting.name} (tables: ${tables[setting.tables].first})")
            for (moment in MOMENTS) {
                out.appendLine("  $moment")
                for (group in GROUPS) {
                    val row = rows.single { it.setting == setting.name && it.moment == moment && it.group == group }
                    out.appendLine(
                        "    %-6s places %5d | today %5d (%s) | with the tables %5d (%s) | newly right %4d | newly wrong %4d".format(
                            Locale.ROOT, group, row.places, row.today, share(row.today, row.places), row.right, share(row.right, row.places), row.newlyRight, row.newlyWrong,
                        ),
                    )
                }
            }
        }
        val main = settings.first().name
        fun row(moment: String, group: String) = rows.single { it.setting == main && it.moment == moment && it.group == group }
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
        out.appendLine(if (conditions.all { it.second }) "gate: met" else "gate: NOT MET")
        for ((text, met) in conditions) out.appendLine("  $text: ${if (met) "holds" else "NOT MET"}")
        return out.toString()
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
    private fun knows(word: String, language: String, lists: Map<String, Map<String, Int>>, packKnows: (String) -> Boolean, packLanguage: String): Boolean {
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
