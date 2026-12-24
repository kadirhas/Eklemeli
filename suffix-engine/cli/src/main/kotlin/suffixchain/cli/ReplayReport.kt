package suffixchain.cli

import suffixchain.engine.FixRule
import suffixchain.engine.TapModel
import java.util.EnumMap
import java.util.IdentityHashMap
import java.util.Locale

/**
 * A rule to compare with today's: a change to the rule of the keyboard that wrote the session,
 * and the picture of the keys. A session of 0.8.0 fixed digits and one of 0.11.0 read names: a
 * row that started from one fixed rule would count each of those words as broken.
 *
 * @param change what the row changes in the rule of a case's session ([Replay.recordedRule]);
 *     a row that names a whole rule gives that rule whatever the session's was
 * @param spread how wide a finger scatters around the middle of a key, in key gaps
 * @param shiftAcross how far to the right of a key's middle the finger aims, in key gaps
 * @param shiftUp how far above it, in row gaps
 * @param ofTheSession true for today's row: each session is answered under the rule of the
 *     version that wrote it ([Replay.recordedRule]), and [change] is not looked at
 * @param against the name of another row: this row is counted against that one, not against
 *     today's, and stands in a block of its own (design 7.20: a digit slip that 0.12.0 fixes
 *     already is no gain of a rule that comes after it)
 * @param continuedToo the rule of the first suggestion is asked also where a suggestion continues the typed letters
 * @param block what the block of a row with [against] is about: its heading
 */
class Setting(
    val name: String, val change: (FixRule) -> FixRule, val spread: Double = TapModel.SPREAD, val shiftAcross: Double = 0.0, val shiftUp: Double = 0.0,
    val ofTheSession: Boolean = false, val against: String? = null, val continuedToo: Boolean = false, val block: String = FIRST_SUGGESTION,
) {
    companion object {
        /** Letters that are no word, written as the keyboard's own first suggestion (design 7.20). */
        const val FIRST_SUGGESTION = "The first suggestion"

        /** A correction of the keyboard's own that only respells the typed letters (design 7.26). */
        const val OWN_CORRECTION = "The keyboard's own correction"
    }
}

/**
 * The report of the replay bench (design 7.13). It holds counts, categories and single
 * letters, and no word of the recording.
 */
object ReplayReport {
    /** A kind is worth switching on from this many fixes for each right word broken or bar disturbed, */
    const val FIXED_PER_BROKEN = 3

    /** and from this many fixes in all. */
    const val FIXED_AT_LEAST = 5

    /**
     * All blocks: what was read, the proof, the known misses under today's rule, every rule of
     * [settings] next to the first one (today's), the time per answer and, with [sheet], one
     * line per known miss.
     *
     * @param half null for all sessions; 0 or 1 to count only the sessions with an even or an
     *     odd number, counted from 0. The first two blocks are always about the whole recording.
     * @param names also a block that counts what the rule with names would write differently
     */
    fun of(replay: Replay, settings: List<Setting>, half: Int? = null, sheet: Boolean = false, names: Boolean = false): String {
        require(settings.isNotEmpty()) { "no rule to report on" }
        require(half == null || half == 0 || half == 1) { "a half is 0 or 1" }
        val sessions = replay.sessions.indices.count { half == null || it % 2 == half }
        val cases = replay.cases.cases.filter { half == null || it.session % 2 == half }
        val counted = Counted(replay, settings, cases)
        return buildString {
            append(read(replay))
            append('\n')
            append(proof(replay.proof()))
            append('\n')
            if (half != null) {
                append("From here on: half $half, the sessions with an ${if (half == 0) "even" else "odd"} number, counted from 0: $sessions sessions out of ${replay.sessions.size}\n\n")
            }
            append(counted.knownMisses(sessions))
            append('\n')
            append(counted.rules(sessions))
            append('\n')
            for (base in settings.mapNotNull { it.against }.distinct()) {
                append(counted.against(base, sessions))
                append('\n')
            }
            append(counted.times())
            if (sheet) {
                append('\n')
                append(counted.sheet())
            }
            // A session that read names itself has nothing that "would" change: the block is for the others.
            val readNames = replay.sessions.indices.count { (half == null || it % 2 == half) && replay.recordedRule(it).names }
            if (names && readNames < sessions) {
                append('\n')
                append(withNames("With names", replay.withNames(cases)))
                append("\n")
                val switched = replay.withNames(cases) { it.copy(names = true, namesInTypos = true, typoBeforeName = true) }
                append(withNames("With names, also in the typo search, and a clear typo fix before a name", switched))
                append("  A typed mark ends a word for the reader of a recording, so no word here was typed with one.\n")
                if (readNames > 0) append("  sessions that read names themselves, left out here: $readNames of $sessions\n")
            }
        }
    }

    /** What the rule with names would write differently: counts, never a word. */
    fun withNames(title: String, counted: Replay.WithNames): String = buildString {
        append("$title\n")
        append("  ${counted.words} words that ended at a separator, each answered under the rule of its session and keyboard and again\n")
        append("  under that rule with the names of the pack read:\n")
        append("  ${counted.differently} would be written differently\n")
        append("    ${counted.capitalAlone} a capital alone\n")
        append("    ${counted.capitalAndMark} a capital and the mark\n")
        if (counted.otherwise > 0) append("    ${counted.otherwise} otherwise\n")
    }

    /** What was read: sessions, keys, words; the cases by sort; what was left out. */
    fun read(replay: Replay): String = buildString {
        val sessions = replay.sessions
        val list = replay.cases
        fun lines(kind: String) = sessions.sumOf { session -> session.lines.count { it.kind == kind } }
        append("What was read\n")
        append("  ${sessions.size} sessions, ${lines("key")} keys, ${lines("word")} words ended by a separator, ${lines("pick")} taps on the bar\n")
        append("  cases, of ${list.cases.size}:\n")
        append("    whole words: ${list.cases.count { it.sort == Sort.WHOLE }}\n")
        append("    rebuilt words: ${list.cases.count { it.sort == Sort.REBUILT }} (a run of backspace inside the word; the engine alone, as support)\n")
        append("    taps on a longer form: ${list.cases.count { it.sort == Sort.CONTINUATION_TAP }} (for the cost side: a fix shown there disturbs the bar)\n")
        append("  left out:\n")
        append("    not typed key by key: ${list.notFromKeys}\n")
        for ((why, count) in list.leftOut.entries.sortedByDescending { it.value }) append("      $why: $count\n")
        append("  among the whole words:\n")
        append("    changed afterwards into something unclear: ${list.unclear} (reworded; on neither side)\n")
        append("  digits before a first letter: ${list.digitsFirst} (the keyboard never makes them part of a word)\n")
        append("  strings the file answers for \"a word of another language\": ${replay.answeredStrings}, both ways at different times: ${replay.answeredBothWays}\n")
        replay.listAgrees?.let { agrees ->
            append("  the word lists of the other languages give the file's answer for $agrees of those ${replay.answeredStrings} strings (${share(agrees, replay.answeredStrings)});\n")
            append("    they are asked only about a string the file never answered\n")
        }
    }

    /** The bench against the phone under today's rule. */
    fun proof(proof: Proof): String = buildString {
        append("The proof: every engine line answered again under today's rule\n")
        append("  today's rule: for each session the rule of the version that wrote it (since 0.8.0 with the digit fix and the offer for a word)\n")
        append("  of ${proof.lines} engine lines, ${proof.decidable} can be decided (the file")
        append(if (proof.byWordList > 0) ", or for ${proof.byWordList} of them a word list, answers" else " answers")
        append(" everything the engine asks)\n")
        append("  of those ${proof.decidable}: ${proof.agree} agree with the phone (${share(proof.agree, proof.decidable)})\n")
        append("  lines where the file or the bench names a fix: ${proof.withFix}, of which ${proof.withFixAgree} agree (${share(proof.withFixAgree, proof.withFix)})\n")
        if (proof.causes.isNotEmpty()) {
            append("  the ${proof.withFix - proof.withFixAgree} that disagree:\n")
            for ((cause, count) in proof.causes.entries.sortedByDescending { it.value }) append("    $cause: $count\n")
        }
        append("  whole words that ended at a separator and can be decided: ${proof.words}; ")
        append("the bench writes what the phone wrote for ${proof.wordsAgree} (${share(proof.wordsAgree, proof.words)})\n")
    }

    /**
     * The verdict of the rule for switching a kind on: "on" from [FIXED_PER_BROKEN] fixes for
     * each right word broken or bar disturbed and [FIXED_AT_LEAST] fixes in all; "near the
     * line" if one fix more, or one break fewer, would make it "on"; else "off".
     */
    fun verdict(fixed: Int, broken: Int): String {
        fun on(fixed: Int, broken: Int) = fixed >= FIXED_AT_LEAST && fixed >= FIXED_PER_BROKEN * broken
        return when {
            on(fixed, broken) -> "on"
            fixed > 0 && (on(fixed + 1, broken) || (broken > 0 && on(fixed, broken - 1))) -> "near the line"
            else -> "off"
        }
    }

    internal fun share(part: Int, whole: Int): String = if (whole == 0) "-" else String.format(Locale.ROOT, "%.1f%%", 100.0 * part / whole)

    /** A table with a line of dashes under its head; every column as wide as its widest cell. */
    private fun table(indent: String, rows: List<List<String>>): String {
        val widths = rows.first().indices.map { column -> rows.maxOf { it[column].length } }
        fun line(cells: List<String>) = cells.withIndex().joinToString(" | ", "$indent| ", " |\n") { (column, cell) -> cell.padEnd(widths[column]) }
        return line(rows.first()) + line(widths.map { "-".repeat(it) }) + rows.drop(1).joinToString("") { line(it) }
    }

    /** What a rule does with the typos of one kind, or of all; the costs are charged to the kind of the change the rule made. */
    private class Row {
        var right = 0
        var wrong = 0
        var left = 0
        var offered = 0
        var rebuiltMeant = 0
        var rebuiltAnother = 0
        var rebuiltNothing = 0
        var kept = 0
        var changed = 0
        var keptOffered = 0
        var newWhole = 0
        var newRebuilt = 0
        var broken = 0
        var bars = 0
        val gaps = EnumMap<Gap, Int>(Gap::class.java)
    }

    /** The outcomes of [cases] under every rule of [settings], the first of which is today's. */
    private class Counted(val replay: Replay, val settings: List<Setting>, val cases: List<Case>) {
        private fun outcomes(setting: Setting): IdentityHashMap<Case, Outcome> = IdentityHashMap<Case, Outcome>().also { map ->
            for (case in cases) {
                val recorded = replay.recordedRule(case.session)
                val rule = if (setting.ofTheSession) recorded else setting.change(recorded)
                map[case] = replay.outcome(case, rule, setting.spread, setting.shiftAcross, setting.shiftUp, setting.continuedToo)
            }
        }

        val perSetting: List<IdentityHashMap<Case, Outcome>> = settings.map(::outcomes)
        val today = perSetting.first()

        private val whole = cases.filter { it.sort == Sort.WHOLE }
        private val rebuilt = cases.filter { it.sort == Sort.REBUILT }
        private val taps = cases.filter { it.sort == Sort.CONTINUATION_TAP }

        /** Whole words whose meant word is known and is another than the typed letters. */
        private val typos = whole.filter { case -> case.meant?.let { !replay.sameWord(case.typed, it) } == true }
        private val typedRight = whole.filter { case -> case.meant?.let { replay.sameWord(case.typed, it) } == true }

        private fun asMeant(case: Case, outcome: Outcome) = replay.sameWord(outcome.writes, case.meant!!)

        private fun namesMeant(case: Case, outcome: Outcome) = outcome.engineFix?.let { replay.sameWord(it, case.meant!!) } == true

        private fun label(kind: Kind?) = kind?.name ?: OTHER_KIND

        // ---- block 3 ----------------------------------------------------------------------------

        /** The typos today's rule does not end as meant, and the rebuilt words for which it does not name the meant word. */
        private val missedWhole = typos.filter { today.getValue(it).gap == null && !asMeant(it, today.getValue(it)) }
        private val missedRebuilt = rebuilt.filter { today.getValue(it).gap == null && !namesMeant(it, today.getValue(it)) }

        fun knownMisses(sessions: Int): String = buildString {
            append("Known misses under today's rule, of $sessions sessions\n")
            append("  a known miss: a word the owner meant as another word than its typed letters, which today's rule does not write\n")
            append("  what held the meant word back is the first condition that applies, in the order of the columns\n")
            append(
                missTable(
                    "Known misses, whole words: ${missedWhole.size} of the ${typos.size} whole words meant as another word " +
                        "(${typos.count { today.getValue(it).gap != null }} of them cannot be decided)",
                    missedWhole,
                ),
            )
            append(
                missTable(
                    "Known misses, rebuilt words: ${missedRebuilt.size} of the ${rebuilt.size} rebuilt words " +
                        "(${rebuilt.count { today.getValue(it).gap != null }} of them cannot be decided)",
                    missedRebuilt,
                ),
            )
        }

        private fun missTable(title: String, misses: List<Case>): String {
            val held = misses.groupBy { today.getValue(it).heldBy ?: HeldBy.OTHER }
            val columns = HeldBy.values().filter { it in held }
            val kinds = (Kind.values().map { it as Kind? } + null).filter { kind -> misses.any { it.kind == kind } }
            val rows = ArrayList<List<String>>()
            rows.add(listOf("kind", "known misses") + columns.map { it.name })
            for (kind in kinds) {
                val ofKind = misses.filter { it.kind == kind }
                rows.add(listOf(label(kind), ofKind.size.toString()) + columns.map { column -> held.getValue(column).count { it.kind == kind }.toString() })
            }
            rows.add(listOf("in all", misses.size.toString()) + columns.map { held.getValue(it).size.toString() })
            return "  $title\n" + table("    ", rows)
        }

        // ---- block 4 ----------------------------------------------------------------------------

        /** The rows of one rule: in all (the key null is not used for it) and per kind. */
        private class Rows {
            val all = Row()
            val byKind = HashMap<Kind?, Row>()

            /** The rows of the kind DIGIT once more, by where the digit sits in the typed letters of the case. */
            val digitPlaces = HashMap<String, Row>()

            fun both(kind: Kind?, case: Case, count: Row.() -> Unit) {
                all.count()
                byKind.getOrPut(kind) { Row() }.count()
                if (kind == Kind.DIGIT) digitPlaces.getOrPut(digitPlace(case)) { Row() }.count()
            }
        }

        /**
         * What the rule with [outcomes] does with the cases of [among], next to the rule with [base]: today's, or the row another row names.
         * A fix the first suggestion would write disturbs the bar of a tap as an engine's fix does.
         */
        private fun rowsOf(outcomes: IdentityHashMap<Case, Outcome>, base: IdentityHashMap<Case, Outcome> = today, among: List<Case> = cases): Rows {
            val rows = Rows()
            fun shown(outcome: Outcome) = outcome.engineFix ?: outcome.writes.takeIf { outcome.bySuggestion }
            for (case in among) {
                val now = outcomes.getValue(case)
                val before = base.getValue(case)
                val gap = now.gap ?: before.gap
                if (gap != null) {
                    // only a word meant as another word is of a kind
                    val typo = case.sort != Sort.CONTINUATION_TAP && case.meant?.let { !replay.sameWord(case.typed, it) } == true
                    if (typo) rows.both(case.kind, case) { gaps.merge(gap, 1, Int::plus) } else rows.all.gaps.merge(gap, 1, Int::plus)
                    continue
                }
                when (case.sort) {
                    Sort.WHOLE -> {
                        val meant = case.meant ?: continue // unclear: on neither side
                        val asMeant = asMeant(case, now)
                        if (replay.sameWord(case.typed, meant)) {
                            rows.all.apply {
                                if (asMeant) kept++ else changed++
                                if (asMeant && now.wordFixes.isNotEmpty()) keptOffered++
                            }
                        } else {
                            rows.both(case.kind, case) {
                                if (asMeant) right++ else if (replay.sameWord(now.writes, case.typed)) left++ else wrong++
                                if (!asMeant && now.wordFixes.any { replay.sameWord(it, meant) }) offered++
                                if (asMeant && !asMeant(case, before)) newWhole++
                            }
                        }
                        // charged to the kind of the change the rule made, if it made one
                        if (!asMeant && asMeant(case, before)) rows.both(replay.kindOf(case, now.writes) ?: case.kind, case) { broken++ }
                    }
                    Sort.REBUILT -> rows.both(case.kind, case) {
                        val meant = namesMeant(case, now)
                        if (meant) rebuiltMeant++ else if (now.engineFix != null) rebuiltAnother++ else rebuiltNothing++
                        if (meant && !namesMeant(case, before)) newRebuilt++
                    }
                    Sort.CONTINUATION_TAP -> {
                        val fix = shown(now)
                        if (fix != null && shown(before) == null) rows.both(replay.kindOf(case, fix), case) { bars++ }
                    }
                }
            }
            return rows
        }

        fun rules(sessions: Int): String = buildString {
            // A row counted against another row stands in the block of that row.
            val shown = settings.indices.filter { settings[it].against == null }
            val names = shown.map { settings[it].name }
            val all = shown.map { rowsOf(perSetting[it]) }
            val byList = cases.count { today.getValue(it).byWordList }
            append("Rules next to today's, of $sessions sessions\n")
            append("  of ${whole.size} whole words: ${typos.size} meant as another word, ${typedRight.size} typed right, ${whole.size - typos.size - typedRight.size} unclear;\n")
            append("  of ${rebuilt.size} rebuilt words and ${taps.size} taps on a longer form\n")
            if (replay.listAgrees != null) append("  under today's rule the answer for $byList of these ${cases.size} cases rests on a word list\n")
            append("  right, wrong, left: of the whole words meant as another word, the space writes the meant word, another word, the typed letters\n")
            append("  offered: of those the space does not write as meant, the typed letters are a word and the meant word is among\n")
            append("    the words the engine names instead; the keyboard may show it on the bar\n")
            append("  rebuilt: of the rebuilt words, the engine names the meant word, another word, nothing\n")
            append("  typed right: of the whole words typed right, the space keeps them, changes them; kept, offered a fix: of those kept,\n")
            append("    the engine names another word for the bar\n")
            append("  newly right: whole + rebuilt words the rule gets right and today's rule does not\n")
            append("  newly broken: whole words that end as meant today and not under the rule; bars disturbed: taps on a longer form\n")
            append("    where the rule names a fix and today's does not. Both are counted under the kind of the change the rule made\n")
            append("  undecidable: the answer rests on something the file does not hold, under the rule or under today's; left out of every other column\n")
            append("  verdict: on from $FIXED_PER_BROKEN newly right for each newly broken or bar disturbed and $FIXED_AT_LEAST newly right in all\n")
            append(ruleTable("Rules, in all", names, all.map { it.all }, withTypedRight = true))
            for (kind in Kind.values().map { it as Kind? } + null) {
                val rows = all.map { it.byKind[kind] ?: Row() }
                // A restore only exists on a keyboard that lacks letters: a recording without one gets no table for it.
                // A name is only written by a keyboard that reads names (since 0.11.0): the same.
                if ((kind == null || kind == Kind.RESTORE || kind == Kind.NAME) && all.none { kind in it.byKind }) continue
                append(ruleTable("Rules, ${label(kind)}", names, rows, withTypedRight = false))
                if (kind != Kind.DIGIT) continue
                for (place in listOf(BETWEEN_LETTERS, AFTER_LAST_LETTER)) {
                    if (all.none { place in it.digitPlaces }) continue
                    append(ruleTable("Rules, DIGIT, $place", names, all.map { it.digitPlaces[place] ?: Row() }, withTypedRight = false))
                }
            }
            append(keptDigitWords())
        }

        /**
         * For every row that reads digits towards another language: how many of the words with a
         * digit that the owner kept it changes. A kept word: typed with letters and a digit,
         * written as typed, and not taken back or typed again afterwards. The cost side of 7.17.
         */
        private fun keptDigitWords(): String = buildString {
            val kept = typedRight.filter { case ->
                case.typed.any(Char::isDigit) && case.typed.any(Char::isLetter) && case.phoneWrote?.let { replay.sameWord(it, case.typed) } == true
            }
            settings.forEachIndexed { index, setting ->
                if (setting.ofTheSession || setting.against != null || !setting.change(FixRule.KEYBOARD).otherLanguageDigits) return@forEachIndexed
                val changed = kept.count { !replay.sameWord(perSetting[index].getValue(it).writes, it.typed) }
                append("  Words with a digit the owner kept: ${kept.size}, changed under \"${setting.name}\": $changed\n")
            }
        }

        // ---- the rows counted against another row (design 7.20) -----------------------------------

        /**
         * The rows that name [baseName] as the row they are counted against, each next to that
         * row: first how many words cannot be decided for want of a candidate, then what each row
         * does with the words meant as another word, in all, for letters only and for strings with
         * a digit, then the strings that are no word and were kept, and how many of them a row changes.
         */
        fun against(baseName: String, sessions: Int): String = buildString {
            val baseAt = settings.indexOfFirst { it.name == baseName }
            require(baseAt >= 0) { "no row \"$baseName\" to count against" }
            val base = perSetting[baseAt]
            val rows = settings.indices.filter { settings[it].against == baseName }
            val block = settings[rows.first()].block
            val ofFirstSuggestion = block == Setting.FIRST_SUGGESTION
            val short = block.removePrefix("The ").replaceFirstChar { it.uppercase() }
            append("$block, against \"$baseName\", of $sessions sessions\n")
            val first = perSetting[rows.first()]
            if (ofFirstSuggestion) {
                append("  every row is the rule of \"$baseName\" with the rule of the first suggestion, and is counted against that row on every\n")
                append("  session, not against the rule of the session's keyboard; a rebuilt word has no bar, the rule is not asked for it\n")
                val could = cases.filter { first.getValue(it).couldSuggest }
                append("  undecidable for want of a candidate: ${could.count { first.getValue(it).gap == Gap.NO_CANDIDATE }} of the ${could.size} words the rule could act on")
                append(" (under \"${settings[rows.first()].name}\": the bar line of the word holds no word of the keyboard's own list)\n")
            } else {
                append("  every row is a whole rule and is counted against the row \"$baseName\" on every session, not against the rule of the\n")
                append("  session's keyboard. What was meant is read from the first thing the owner did after the word, and capitals count as\n")
                append("  the same word. Where the owner typed the word again and the keyboard made the same correction again, that correction\n")
                append("  counts as meant here, and a row that changes it as broken: these rows are judged by following each word to what\n")
                append("  stood at its place in the end, outside this report (docs/wp27-notes.md)\n")
            }
            val withDigit = cases.filter { case -> case.typed.any(Char::isDigit) }
            val lettersOnly = cases.filter { case -> case.typed.none(Char::isDigit) }
            for ((title, among) in listOf("in all" to cases, "letters only" to lettersOnly, "with a digit" to withDigit)) {
                val lines = ArrayList<List<String>>()
                lines.add(listOf("rule", "right", "wrong", "left", "newly right", "newly broken", "bars disturbed", "undecidable", "verdict"))
                lines.add(againstLine(baseName, rowsOf(base, base, among).all, isBase = true))
                for (at in rows) lines.add(againstLine(settings[at].name, rowsOf(perSetting[at], base, among).all, isBase = false))
                append("  $short, $title\n" + table("    ", lines))
            }
            if (!ofFirstSuggestion) return@buildString
            // The cost side: a string the owner kept may have been meant, and may be a slip left standing.
            val kept = typedRight.filter { case -> first.getValue(case).noWord && case.phoneWrote?.let { replay.sameWord(it, case.typed) } == true }
            fun split(of: List<Case>) = "${of.size} (letters only ${of.count { it.typed.none(Char::isDigit) }}, with a digit ${of.count { it.typed.any(Char::isDigit) }})"
            // What the base changes already (a digit slip of a session older than its fix) is not the row's doing.
            val (already, standing) = kept.partition { !replay.sameWord(base.getValue(it).writes, it.typed) }
            for (at in rows) {
                val changed = standing.filter { !replay.sameWord(perSetting[at].getValue(it).writes, it.typed) }
                append("  Strings that are no word and were kept: ${split(kept)}; changed under \"${settings[at].name}\": ${split(changed)}")
                append("; changed under \"$baseName\" already: ${split(already)}\n")
            }
        }

        private fun againstLine(name: String, row: Row, isBase: Boolean): List<String> {
            val gaps = row.gaps.values.sum()
            return listOf(
                name, "${row.right}", "${row.wrong}", "${row.left}",
                if (isBase) "-" else "${row.newWhole}+${row.newRebuilt}",
                if (isBase) "-" else "${row.broken}",
                if (isBase) "-" else "${row.bars}",
                if (gaps == 0) "0" else "$gaps (" + row.gaps.entries.joinToString(", ") { "${it.key} ${it.value}" } + ")",
                if (isBase) "-" else verdict(row.newWhole + row.newRebuilt, row.broken + row.bars),
            )
        }

        private fun ruleTable(title: String, names: List<String>, rows: List<Row>, withTypedRight: Boolean): String {
            val head = listOf("rule", "right", "wrong", "left", "offered", "rebuilt: meant", "another", "nothing") +
                (if (withTypedRight) listOf("typed right: kept", "changed", "kept, offered a fix") else emptyList()) +
                listOf("newly right", "newly broken", "bars disturbed", "undecidable", "verdict")
            val lines = rows.mapIndexed { index, row ->
                val base = index == 0
                val gaps = row.gaps.values.sum()
                listOf(
                    names[index], "${row.right}", "${row.wrong}", "${row.left}", "${row.offered}",
                    "${row.rebuiltMeant}", "${row.rebuiltAnother}", "${row.rebuiltNothing}",
                ) +
                    (if (withTypedRight) listOf("${row.kept}", "${row.changed}", "${row.keptOffered}") else emptyList()) +
                    listOf(
                        if (base) "-" else "${row.newWhole}+${row.newRebuilt}",
                        if (base) "-" else "${row.broken}",
                        if (base) "-" else "${row.bars}",
                        if (gaps == 0) "0" else "$gaps (" + row.gaps.entries.joinToString(", ") { "${it.key} ${it.value}" } + ")",
                        if (base) "-" else verdict(row.newWhole + row.newRebuilt, row.broken + row.bars),
                    )
            }
            return "  $title\n" + table("    ", listOf(head) + lines)
        }

        // ---- block 5 ----------------------------------------------------------------------------

        /** Every case asked a second time, so that the first answers of a run do not count as slow. */
        fun times(): String {
            val rows = ArrayList<List<String>>()
            rows.add(listOf("rule", "middle", "slowest"))
            for (setting in settings) {
                val nanos = outcomes(setting).values.map { it.nanos }.sorted()
                rows.add(listOf(setting.name, millis(nanos.getOrNull(nanos.size / 2)), millis(nanos.lastOrNull())))
            }
            return "Time per answer, of ${cases.size} answers per rule (every whole word, rebuilt word and tap, asked a second time)\n" + table("    ", rows)
        }

        private fun millis(nanos: Long?): String = if (nanos == null) "-" else String.format(Locale.ROOT, "%.2f ms", nanos / 1e6)

        // ---- block 6 ----------------------------------------------------------------------------

        fun sheet(): String {
            val rows = ArrayList<List<String>>()
            rows.add(
                listOf("sort", "kind", "length", "change at", "tap offset", "typed is written", "meant is written", "held by today") +
                    settings.map { it.name },
            )
            for (case in missedWhole + missedRebuilt) {
                val meant = case.meant!!
                val typed = case.typed.lowercase(replay.locale)
                val other = meant.lowercase(replay.locale)
                val at = typed.indices.firstOrNull { it >= other.length || typed[it] != other[it] } ?: typed.length
                rows.add(
                    listOf(
                        case.sort.name, label(case.kind), "${typed.length}", "${at + 1}", replay.offsets(case).getOrNull(at) ?: "-",
                        times(replay.timesWritten(case.typed)), times(replay.timesWritten(meant)), (today.getValue(case).heldBy ?: HeldBy.OTHER).name,
                    ) + perSetting.map { outcomes -> result(case, outcomes.getValue(case)) },
                )
            }
            return "Known misses, one per line, without their letters (${rows.size - 1} lines)\n" +
                "  change at: the place of the first letter that differs; tap offset: how far that letter was touched from the middle of\n" +
                "  its key, across and down, in key gaps and row gaps; is written: how often the pack has the word, as a range\n" +
                table("    ", rows)
        }

        private fun result(case: Case, outcome: Outcome): String = when {
            outcome.gap != null -> "undecidable"
            case.sort == Sort.REBUILT -> if (namesMeant(case, outcome)) "meant" else if (outcome.engineFix != null) "another" else "nothing"
            asMeant(case, outcome) -> "right"
            replay.sameWord(outcome.writes, case.typed) -> "left"
            else -> "wrong"
        }

        /** A range instead of the number, which could tell which word it is. */
        private fun times(count: Long): String = when {
            count == 0L -> "never"
            count < 10 -> "under 10"
            count < 100 -> "under 100"
            count < 1_000 -> "under 1,000"
            count < 10_000 -> "under 10,000"
            else -> "10,000 or more"
        }
    }

    /** A digit after the last letter may be meant as a digit ("saat 5"); one between letters hardly ever is. */
    private fun digitPlace(case: Case): String {
        val lastLetter = case.typed.indexOfLast { it.isLetter() }
        return if (case.typed.withIndex().none { (at, char) -> char.isDigit() && at < lastLetter }) AFTER_LAST_LETTER else BETWEEN_LETTERS
    }

    private const val OTHER_KIND = "other"
    private const val BETWEEN_LETTERS = "between letters"
    private const val AFTER_LAST_LETTER = "after the last letter"
}
