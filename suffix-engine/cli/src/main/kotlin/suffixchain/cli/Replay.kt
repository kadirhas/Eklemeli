package suffixchain.cli

import kotlinx.serialization.json.JsonObject
import suffixchain.engine.Change
import suffixchain.engine.DrawnKey
import suffixchain.engine.FirstSuggestion
import suffixchain.engine.FixFor
import suffixchain.engine.FixRule
import suffixchain.engine.MarkedTwins
import suffixchain.engine.KeyGrid
import suffixchain.engine.Meant
import suffixchain.engine.ShortWord
import suffixchain.engine.SwappedLetters
import suffixchain.engine.PersonalEngine
import suffixchain.engine.PersonalTable
import suffixchain.engine.SpaceFacts
import suffixchain.engine.SpaceRule
import suffixchain.engine.StockRule
import suffixchain.engine.SuffixEngine
import suffixchain.engine.TapModel
import suffixchain.cli.ReplayCases.field
import java.util.IdentityHashMap
import java.util.Locale

/** Why the bench cannot say what the space would write for a case. */
enum class Gap {
    /** The engine asked whether a string is a word of another language, and the file never answered for that string. */
    OTHER_LANGUAGE,

    /** A suggestion continued the typed letters, and whether the fix is written depends on its language, which the file lacks. */
    CONTINUATION_LANGUAGE,

    /** Under the rule of the session's version the bench does not get the answer the phone gave for this very word. */
    NOT_REPRODUCED,

    /**
     * The rule of the first suggestion (design 7.20) could act on the typed letters, and the bar
     * line holds no word of the keyboard's own list: nobody says which word it would have tested.
     */
    NO_CANDIDATE,

    /**
     * The keyboard's own correction only respells the typed letters (design 7.26), and nobody
     * says whether the sentence's language has the word so: it is taken as written.
     */
    SENTENCE_LANGUAGE,
}

/** What held the meant word back, for a case in which the space would not write it. */
enum class HeldBy {
    /** The bar's language was not the pack's. */
    BAR_LANGUAGE,

    /** Fewer than three letters. */
    TOO_SHORT,

    /** The typed letters are a word of another language, or one with a suffix chain. */
    READ_AS_OTHER_LANGUAGE,

    /** The typed letters are a word, or begin one, and the engine found no fix. */
    KNOWN_AS_TYPED,

    /** The keyboard's dictionaries of the pack's language have the typed word, so the engine got no touch points. */
    IN_DICTIONARY,

    /** The meant word is not among the engine's fixes. */
    NO_CANDIDATE,

    /** The meant word is the engine's first fix, under the floor. */
    FLOOR,

    /** The meant word is among the fixes and not clearly ahead. */
    MARGIN,

    /** The typed letters begin a known word and the tap does not speak for the fix strongly enough. */
    START_SUPPORT,

    /** The typed letters are a word and the tap does not speak for the meant word strongly enough. */
    WORD_SUPPORT,

    /** The typed letters are a word and the meant word differs by a letter's partner: offered, never written. */
    PARTNER_OF_A_WORD,

    /** The typed letters are a word and the meant word is the engine's clear fix: offered on the bar, never written. */
    OFFERED_ONLY,

    /** The engine's fix is the meant word, and a suggestion that continues the typed letters held it back. */
    CONTINUED,

    /** The keyboard's own correction was written instead. */
    STOCK,
    OTHER,
}

/**
 * What the space would write for a case under a rule.
 *
 * @param engineFix the engine's clear fix, whether or not the space writes it
 * @param gap not null if the answer rests on something the file does not hold
 * @param heldBy for a case whose meant word is known and is not what [writes] says: why
 * @param nanos the time the engine took to answer
 * @param byWordList the answer rests on a word list, for a string the file never answered
 * @param wordFixes for typed letters that are a word of the pack: the words the engine names
 *     instead, the first of which is [engineFix] if it is clear enough; the keyboard may offer them
 * @param bySuggestion the word written is the keyboard's own first suggestion, written by the rule of design 7.20
 * @param couldSuggest that rule could act on the typed letters: everything it asks before it
 *     looks at a suggestion holds, and neither the keyboard's own correction nor an engine's fix stands in its way
 * @param noWord the typed letters, letters or letters and digits, are no word of any list and nothing the engine knows;
 *     said only under a rule with the first suggestion
 * @param byTwin the word written is the twin with a Swedish `å` or `ä` that the phone wrote (design 7.31)
 */
class Outcome(
    val writes: String, val engineFix: String?, val gap: Gap?, val heldBy: HeldBy?, val nanos: Long, val byWordList: Boolean = false,
    val wordFixes: List<String> = emptyList(), val bySuggestion: Boolean = false, val couldSuggest: Boolean = false, val noWord: Boolean = false,
    val byShortWord: Boolean = false,
    val bySwappedLetters: Boolean = false,
    val byTwin: Boolean = false,
)

/**
 * The bench against the phone: every `engine` line of the recording answered again under the
 * rule of the version that wrote it.
 *
 * @param lines all `engine` lines
 * @param decidable those for which the file, or a word list, answers everything the engine asked
 * @param agree decidable lines where fix and "the space may write it" equal the recorded ones
 * @param withFix decidable lines where the file or the bench names a fix
 * @param withFixAgree those of [withFix] that agree
 * @param causes the lines of [withFix] that disagree, by what explains them
 * @param byWordList the lines of [decidable] for which a word list had to answer
 * @param words whole words that ended at a separator and that the bench can decide
 * @param wordsAgree those of [words] for which the bench writes what the phone wrote
 */
class Proof(
    val lines: Int, val decidable: Int, val agree: Int, val withFix: Int, val withFixAgree: Int, val causes: Map<String, Int>,
    val byWordList: Int = 0, val words: Int = 0, val wordsAgree: Int = 0,
)

/**
 * Replays a recording through the engine's real code (design 7.13): the recorded letters, touch
 * points and keys, the recorded facts of each `engine` line, and a table of learned words that
 * starts empty and follows the recording's `table` lines.
 *
 * A session is the phone's own under the rule its version used ([recordedRule]): the proof and
 * "not reproduced" answer it under that rule.
 *
 * A word typed on a keyboard that lacks letters of the pack's language (a `keyboard` line of
 * 0.9.0 with `lacks`) is answered as that keyboard answers it: with a grid that knows which
 * letters its keys stand for, under [FixRule.PLAIN], whatever rule is asked for. No other rule
 * was made for such a keyboard.
 *
 * The keyboard's own corrector does not run here: where a `bar` line says its correction would
 * be written, that word is taken from the file, under every rule.
 *
 * @param otherWords answers "is this a word of another enabled language" for a string the file
 *     never answered (the word lists of the keyboard, see [DictWords]); without it such a
 *     question makes the case a gap. The file's own answer always comes first, and
 *     [listAgrees] says how well the lists repeat the file's answers.
 * @param otherSmallWords answers "is this, in small letters as it stands, a word of another
 *     enabled language", which the rule with names asks about a name and no recording answers;
 *     without it [otherWords] and the file answer, for which a word with a capital counts too
 * @param otherWordCounts answers "how common is this word of another enabled language", on the
 *     lists' scale of 0 to 255, which the rule that reads digits towards another language asks
 *     about two readings the tap does not decide between ([DictWords.counter]); without it such
 *     a question makes the case a gap
 * @param sentenceHas answers "do the word lists of the language this word's sentence was read
 *     as have the word, spelled exactly so" (design 7.26); null where it cannot be said (no word
 *     lists, or a word the reading could not be tied to): the keyboard's own correction then stays
 */
class Replay(
    private val engine: SuffixEngine,
    val sessions: List<RecSession>,
    val locale: Locale,
    private val partners: Map<Char, Char>,
    private val otherWords: ((String) -> Boolean)? = null,
    private val otherSmallWords: ((String) -> Boolean)? = null,
    private val otherWordCounts: ((String) -> Int)? = null,
    private val sentenceHas: ((Case, String) -> Boolean?)? = null,
    private val sentenceCount: ((Case, String) -> Int?)? = null,
) {
    val cases: CaseList = ReplayCases.of(sessions, partners, locale, engine.names)

    /**
     * The file's answers to "is this a word of another language", by the string in small letters:
     * for the typed letters of every `engine` line and, since 0.8.0, for every string the phone's
     * engine asked about.
     */
    private val answered = HashMap<String, Boolean>()

    /**
     * The file's answers to "is this, in small letters as it stands, a common word of another
     * language", which the phone's engine asks about a name of the pack (since 0.11.0).
     */
    private val answeredSmall = HashMap<String, Boolean>()

    /** What the file says about "how common is this word in another language" (since 0.12.0). */
    private val answeredCounts = HashMap<String, Int>()

    /** How many strings the file answered both ways at different times. */
    var answeredBothWays = 0
        private set

    private class TableLine(val what: String, val word: String, val barSentence: Boolean, val at: Long)

    private val tableLines = ArrayList<TableLine>()

    /** How often following the `table` lines asked about a string the file never answered. */
    var tableAskedUnknown = 0
        private set

    /** How many different strings the file answers. */
    val answeredStrings: Int get() = answered.size

    /** For how many of the [answeredStrings] the word lists give the file's answer; null without word lists. */
    val listAgrees: Int? get() = otherWords?.let { lists -> answered.count { (word, answer) -> lists(word) == answer } }

    init {
        val bothWays = HashSet<String>()
        sessions.forEachIndexed { index, session ->
            var barSentence = true
            for (line in session.lines) {
                when (line.kind) {
                    "engine" -> {
                        barSentence = line.flag("barSentence")
                        fun answer(word: String, isOtherWord: Boolean) {
                            val before = answered.put(word, isOtherWord)
                            if (before != null && before != isOtherWord) bothWays.add(word)
                        }
                        answer(line.text("typed").lowercase(locale), line.flag("inOtherLanguage"))
                        if (line.has("asked")) {
                            for (asked in line.list("asked")) {
                                if ("small" in asked) answeredSmall[asked.field("w")] = asked.field("small") == "true"
                                else if ("count" in asked) answeredCounts[asked.field("w")] = asked.field("count").toInt()
                                else answer(asked.field("w"), asked.field("other") == "true")
                            }
                        }
                        // Since 0.14.0 the line says how common the lists count the suggestion the rule looked at.
                        (line.json["suggestion"] as? JsonObject)?.let { looked -> answeredCounts.putIfAbsent(small(looked.field("w")), looked.field("count").toInt()) }
                    }
                    // Sessions follow each other on one clock: the table takes a word back only within a minute.
                    "table" -> tableLines.add(TableLine(line.text("what"), line.text("w"), barSentence, index * SESSION_GAP + line.t))
                }
            }
        }
        answeredBothWays = bothWays.size
    }

    /** Asks the file, then [otherWords]; counts the questions nobody could answer. */
    private inner class Asking : (String) -> Boolean {
        var unknown = 0
        var fromList = 0

        override fun invoke(word: String): Boolean = answered[word] ?: otherWords?.invoke(word)?.also { fromList++ } ?: run {
            unknown++
            false
        }
    }

    /**
     * Answers the question about a small word: the file first, as for [Asking], then
     * [otherSmallWords], and without them what [asking] says about the word.
     */
    private fun smallAsking(asking: Asking): (String) -> Boolean = { word -> answeredSmall[word] ?: otherSmallWords?.invoke(word) ?: asking(word) }

    /** Answers how common a word of another language is from the file, then from [otherWordCounts]; a question nobody can answer counts for [asking]. */
    private fun counting(asking: Asking): (String) -> Int = { word ->
        answeredCounts[word] ?: otherWordCounts?.invoke(word)?.also { asking.fromList++ } ?: run {
            asking.unknown++
            0
        }
    }

    // ---- the table of learned words, as it was before a given `table` line ---------------------

    private var now = 0L
    private var personal = PersonalEngine(engine, PersonalTable(), SLOTS) { now }
    private var applied = 0

    private fun personalAt(tableAt: Int): PersonalEngine {
        if (tableAt < applied) {
            personal = PersonalEngine(engine, PersonalTable(), SLOTS) { now }
            applied = 0
        }
        while (applied < tableAt && applied < tableLines.size) apply(tableLines[applied++])
        return personal
    }

    private fun apply(line: TableLine) {
        now = line.at
        val asking = Asking()
        when (line.what) {
            "learn" -> personal.learn(line.word, line.barSentence, asking)
            "unlearn" -> {
                val before = personal.changes
                // as the keyboard does: the word may have been stored without the capital that started its sentence
                for (word in listOf(line.word, line.word.replaceFirstChar { it.lowercase(locale) }, line.word.replaceFirstChar { it.lowercase(Locale.ROOT) }).distinct()) {
                    personal.unlearn(word)
                    if (personal.changes != before) break
                }
            }
            "forget" -> for (word in listOf(line.word, line.word.lowercase(locale), line.word.lowercase(Locale.ROOT)).distinct()) personal.forget(word)
            "spaceWrong" -> personal.spaceWasWrong(line.word)
            "leaveAlone" -> personal.leaveAlone(line.word) // since 0.9.0: a restore was taken back
        }
        tableAskedUnknown += asking.unknown
    }

    // ---- the engine's answer ---------------------------------------------------------------------

    private data class Picture(val spread: Double, val shiftAcross: Double, val shiftUp: Double)

    private val grids = IdentityHashMap<List<DrawnKey>, HashMap<Pair<Picture, Map<Char, String>>, KeyGrid>>()

    private fun grid(keys: List<DrawnKey>, picture: Picture, lacks: Map<Char, String>): KeyGrid =
        grids.getOrPut(keys) { HashMap() }.getOrPut(picture to lacks) {
            KeyGrid.of(keys, locale, picture.spread, picture.shiftAcross, picture.shiftUp, withDigits = true, partners = partners, plainLetters = lacks)
        }

    /** The rule a keyboard with [grid] answers under when [rule] is asked for, as `KeyboardPicture.rule` chooses it. */
    private fun ruleOn(grid: KeyGrid, ownLanguage: Boolean, rule: FixRule): FixRule {
        val plain = when {
            grid.lacking.isEmpty() -> return rule
            ownLanguage -> FixRule.PLAIN
            else -> FixRule.PLAIN.copy(restoreOtherFrom = Long.MAX_VALUE)
        }
        // Names are read on every keyboard that is asked for them, and so are digits towards another language.
        val named = if (rule.names) plain.copy(names = true, nameMargin = rule.nameMargin, namesInTypos = rule.namesInTypos, typoBeforeName = rule.typoBeforeName) else plain
        return named.copy(
            otherLanguageDigits = rule.otherLanguageDigits, otherLanguageSupport = rule.otherLanguageSupport, otherLanguageAhead = rule.otherLanguageAhead,
            // and the first suggestion is tested on every keyboard, with the rule's own numbers (design 7.20)
            firstSuggestion = rule.firstSuggestion, suggestionFloor = rule.suggestionFloor, suggestionPoint = rule.suggestionPoint,
            suggestionShortest = rule.suggestionShortest, suggestionWrongShort = rule.suggestionWrongShort, suggestionWrongLong = rule.suggestionWrongLong,
            suggestionExtra = rule.suggestionExtra, suggestionExtraNear = rule.suggestionExtraNear, suggestionMissing = rule.suggestionMissing,
            suggestionAhead = rule.suggestionAhead, suggestionAnySentence = rule.suggestionAnySentence,
            suggestionBarSentence = rule.suggestionBarSentence, suggestionOverWords = rule.suggestionOverWords,
        )
    }

    /** What the touches say for [typed] on [grid], as the keyboard hands it to the engine. */
    private fun reading(grid: KeyGrid, typed: String, letters: List<TypedLetter>?, keptLetters: Int, rule: FixRule): Meant {
        val xs = letters?.let { all -> IntArray(all.size) { all[it].x } }
        val ys = letters?.let { all -> IntArray(all.size) { all[it].y } }
        return grid.reading(xs, ys, keptLetters, typed, rule)
    }

    /** What the engine said, and whether it had to ask something nobody could answer. */
    private class Said(
        val answer: PersonalEngine.Answer, val fix: String?, val keepsAsTyped: Boolean, val unknown: Boolean, val nanos: Long,
        val byList: Boolean, val keepsBySpellingAlone: Boolean = false,
    ) {
        /** The fix is the typed letters with letters restored, and nothing else (`SuffixBar.answer`). */
        val isRestore: Boolean get() = answer.isRestore(fix)

        /** The fix is a name of the pack or a form of one, read from the typed letters as they are. */
        val isName: Boolean get() = fix != null && answer.fixes.firstOrNull { it.text == fix }?.let { it.isName && it.changed == 0 } == true

        /** For letters with a reading that the space does not write: the reading shown for a tap. */
        val restoreOffered: String? get() = if (answer.restored && fix == null) answer.fixes.firstOrNull { it.isRestore }?.text else null

        val fixFor: FixFor
            get() = when {
                isRestore -> FixFor.RESTORED
                // a name is written under the conditions of a restored word (design 7.16)
                isName -> FixFor.NAME
                // beside plain letters a wrong key is fixed as for letters that begin a word
                answer.restored && fix != null -> FixFor.START_OF_A_WORD
                answer.typedIsWord -> FixFor.A_WORD
                answer.startIsKnown -> FixFor.START_OF_A_WORD
                else -> FixFor.UNKNOWN_LETTERS
            }
    }

    /**
     * Asks the engine as the keyboard does (`SuffixChain.answer`, `SuffixBar.answer`).
     *
     * @param letters null for a word the phone had no touch points for
     * @param inDictionary the keyboard's dictionaries of the pack's language have the typed word. Today the keyboard
     *     hands no touch points over then; under a rule that looks at words ([FixRule.wordSupport]) it does
     */
    private fun ask(
        typed: String, letters: List<TypedLetter>?, keptLetters: Int, keys: List<DrawnKey>, inDictionary: Boolean,
        barSentence: Boolean, packSentence: Boolean, tableAt: Int, asked: FixRule, picture: Picture,
        lacks: Map<Char, String> = emptyMap(), ownLanguage: Boolean = true,
    ): Said {
        val grid = grid(keys, picture, lacks)
        val rule = ruleOn(grid, ownLanguage, asked)
        val withTaps = !inDictionary || rule.wordSupport != Double.POSITIVE_INFINITY
        val table = personalAt(tableAt)
        val asking = Asking()
        val meant = if (!withTaps) null else reading(grid, typed, letters, keptLetters, rule)
        val started = System.nanoTime()
        val answer = table.suggest(typed, barSentence, asking, meant, packSentence, inDictionary, smallAsking(asking), counting(asking))
        val mayHaveFix = answer.source == PersonalEngine.Source.CORRECTED || answer.startIsKnown || answer.typedIsWord || answer.restored ||
            answer.fixes.firstOrNull()?.isName == true
        val fix = if (mayHaveFix) answer.clearFix() else null
        val nanos = System.nanoTime() - started
        // As `Suggest.kt` asks: with the reading of the letters, so that a word the space restores is not kept and a name
        // taken back is. Until 0.10 only a keyboard that lacks letters asked so; under a rule without names nothing else changes.
        val keeps = if (meant != null && (rule.restores || rule.names)) table.keepsAsTyped(typed, barSentence, asking, meant, packSentence) else table.keepsAsTyped(typed, barSentence, asking)
        // Kept only as a word of another language's list with a chain behind it: the rule for swapped letters reads over that.
        val bySpelling = keeps && asked.swappedOverSpelling &&
            if (meant != null && (rule.restores || rule.names)) table.keepsBySpellingAlone(typed, barSentence, asking, meant, packSentence) else table.keepsBySpellingAlone(typed, barSentence, asking)
        return Said(answer, fix?.text, keeps, asking.unknown > 0, nanos, asking.fromList > 0, bySpelling)
    }

    /**
     * Whether the space may write a fix, if the suggestion that continues the typed letters is of
     * the pack's language, and if it is of another. Where the file says the language
     * ([RecordedFacts.continuedPack]), both are the one answer.
     */
    private fun mayWrite(
        typed: String, said: Said, correctionOn: Boolean, stock: Boolean, reopened: Boolean, recorded: RecordedFacts?, packSentence: Boolean,
    ): Pair<Boolean, Boolean> {
        val capitals = typed.count { it.isUpperCase() }
        val continued = recorded?.continued ?: false
        val inPack = recorded?.continuedPack
        val inOther = recorded?.continuedOther
        fun facts(inPackLanguage: Boolean) = SpaceFacts(
            correctionOn = correctionOn,
            stockCorrection = stock,
            composing = true,
            reopened = reopened,
            hasDigits = typed.any { it.isDigit() },
            mostlyCapitals = capitals > 1 && capitals != typed.length,
            endsWithQuote = typed.endsWith('\''),
            continuedInPackLanguage = inPack ?: (continued && inPackLanguage),
            continuedInOtherLanguage = inOther ?: (continued && !inPackLanguage),
        )
        // A fix that leaves a digit in the word is never written.
        val noDigitLeft = said.fix?.none { it.isDigit() } == true
        return SpaceRule.mayWrite(facts(true), said.fixFor, packSentence, noDigitLeft) to
            SpaceRule.mayWrite(facts(false), said.fixFor, packSentence, noDigitLeft)
    }

    private fun same(a: String?, b: String?): Boolean = if (a == null || b == null) a == b else ReplayCases.sameButCapitals(a, b, locale)

    // ---- for the report --------------------------------------------------------------------------

    private val gridsWithDigits = IdentityHashMap<List<DrawnKey>, KeyGrid>()

    private fun gridWithDigits(keys: List<DrawnKey>) = gridsWithDigits.getOrPut(keys) { KeyGrid.of(keys, locale, withDigits = true) }

    /** True if [a] and [b] are the same word but for capitals. */
    fun sameWord(a: String, b: String): Boolean = ReplayCases.sameButCapitals(a, b, locale)

    /** The kind of change from the typed letters of [case] to [written]; null if they are the same or differ in another way. */
    fun kindOf(case: Case, written: String): Kind? = ReplayCases.kindOf(
        case.typed, written, gridWithDigits(case.keys), partners, locale, names = engine.names.takeIf { recordedRule(case.session).names },
    )

    /** For every typed letter of [case] how far it was touched from the middle of its key, as [KeyGrid.offsets] gives it. */
    fun offsets(case: Case): List<String> {
        val xs = IntArray(case.letters.size) { case.letters[it].x }
        val ys = IntArray(case.letters.size) { case.letters[it].y }
        return gridWithDigits(case.keys).offsets(xs, ys, case.typed).split(' ')
    }

    /** How often the pack has [word] written. */
    fun timesWritten(word: String): Long = engine.wordCount(word)

    // ---- cases -----------------------------------------------------------------------------------

    private val reproduced = IdentityHashMap<Case, Boolean>()

    /** True if under the rule of its session the bench answers for [case] what the phone answered on the case's own `engine` line. */
    private fun isReproduced(case: Case): Boolean = reproduced.getOrPut(case) {
        val facts = case.facts ?: return@getOrPut true
        val said = ask(
            case.typed, case.letters, case.keptLetters, case.keys, facts.inPackDicts, facts.barSentence, facts.packSentence,
            case.tableAt, recordedRule(case.session), DEFAULT_PICTURE, case.lacks, case.ownLanguage,
        )
        if (said.unknown) return@getOrPut true // nothing to compare; the case is a gap of its own kind
        if (!agrees(facts, case.typed, said, sessions[case.session].autoCorrection, reopened = false)) return@getOrPut false
        // Since 0.14.0 the line also says whether the space was allowed to write the first suggestion.
        val suggestionWrites = facts.suggestionWrites ?: return@getOrPut true
        val suggested = suggested(case, said, recordedRule(case.session), DEFAULT_PICTURE, continuedToo = false)
        suggested.unknown || (suggested.writes != null) == suggestionWrites
    }

    private fun agrees(facts: RecordedFacts, typed: String, said: Said, correctionOn: Boolean, reopened: Boolean): Boolean {
        // Since 0.11.0 the line says whether its fix is a name the typed letters are read as.
        if (facts.name != null && facts.name != said.isName) return false
        if (said.answer.restored) {
            // Letters with a reading: the line says whether the fix is a restore, and names the reading it offered if none is written.
            if (!same(said.restoreOffered, facts.offer) || (facts.restore ?: said.isRestore) != said.isRestore) return false
        } else if (said.answer.typedIsWord || facts.offer != null) {
            // For typed letters that are a word the phone writes no fix: its line names the word it offered.
            return said.answer.typedIsWord && same(said.fix, facts.offer) && facts.fix == null && !facts.mayWrite
        }
        if (!same(said.fix, facts.fix)) return false
        if (said.fix == null) return !facts.mayWrite
        // Since 0.20.0 a correction of the keyboard's own that only respells the typed letters holds no fix back (design 7.26).
        val stock = facts.stockCorrection && !said.keepsAsTyped && facts.respelled == null
        val (inPack, inOther) = mayWrite(typed, said, correctionOn, stock, reopened, facts, facts.packSentence)
        return facts.mayWrite == inPack || facts.mayWrite == inOther
    }

    /** What the rule of the first suggestion did with a case (design 7.20). */
    private class Suggested(val writes: String?, val could: Boolean, val noCandidate: Boolean, val unknown: Boolean, val noWord: Boolean, val byList: Boolean)

    /**
     * Asks the rule of the first suggestion as the keyboard does (`Suggest.kt`), where neither the
     * keyboard's own correction nor the engine has a fix: with the facts of the case, the
     * candidate the recording names (since 0.14.0) or the first word of the keyboard's own on the
     * recorded bar, and that word's count in the lists.
     *
     * @param continuedToo true to ask also where a suggestion continues the typed letters (a row of the bench)
     * @param dropped the keyboard's own correction that only respells the typed letters (design
     *     7.26): the rule then looks at the next word of the keyboard's own
     */
    private fun suggested(case: Case, said: Said, asked: FixRule, picture: Picture, continuedToo: Boolean, dropped: String? = null): Suggested {
        val typed = case.typed
        val facts = case.facts
        val grid = grid(case.keys, picture, case.lacks)
        val rule = ruleOn(grid, case.ownLanguage, asked)
        // Under a rule without it nothing is asked of anybody: such a row answers as it did before the rule existed.
        if (!rule.firstSuggestion) return Suggested(null, could = false, noCandidate = false, unknown = false, noWord = false, byList = false)
        val asking = Asking()
        val listed = if (facts != null) facts.inPackDicts || facts.inOtherLanguage else asking(typed.lowercase(locale))
        val knows = FirstSuggestion.engineKnows(said.answer, said.keepsAsTyped)
        val noWord = typed.length >= 2 && typed.all { it.isLetterOrDigit() } && typed.any { it.isLetter() } && !listed && !knows
        fun nothing(could: Boolean = false, noCandidate: Boolean = false) =
            Suggested(null, could, noCandidate, asking.unknown > 0, noWord, asking.fromList > 0)
        // What 7.17 reads as two words without deciding between them stays undecided.
        if (said.fix != null || said.answer.otherLanguage) return nothing()
        // A line of 0.14.0 or later that names no suggestion: the phone did not ask the rule, and no line says
        // why (the keyboard's own correction wrote the word, or the first suggestion was a word of the pack's
        // language). Under the rule of its own keyboard the bench does not ask either; another row asks the bar.
        // Behind a respelling a keyboard since 0.20.0 asked the rule itself, and its line names the word it looked at.
        val recordedBehind = dropped == null || facts?.respelled != null
        if (facts != null && facts.suggestion == null && facts.suggestionWrites == false && asked == recordedRule(case.session) && recordedBehind) return nothing()
        val ruleFacts = FirstSuggestion.Facts(
            typedIsWordOfAList = listed, engineKnowsTyped = knows, leftAlone = personalAt(case.tableAt).isLeftAlone(typed),
            packSentence = case.packSentence, barInPackLanguage = case.barSentence,
            typedCount = if (listed && rule.suggestionOverWords) counting(asking)(small(typed)) else 0,
            behindRespelling = dropped != null,
        )
        if (!FirstSuggestion.asks(typed, rule, ruleFacts)) return nothing()
        val capitals = typed.count { it.isUpperCase() }
        val bar = case.bar
        // A recording older than 0.8.0 does not say in which language a suggestion continued the letters; here either holds the fix back.
        val continued = !continuedToo && (facts?.continued ?: (bar?.words?.drop(1)?.any { it.length > typed.length && it.startsWith(typed, ignoreCase = true) } == true))
        val spaceFacts = SpaceFacts(
            correctionOn = sessions[case.session].autoCorrection, stockCorrection = false, composing = true, reopened = false,
            hasDigits = typed.any { it.isDigit() }, mostlyCapitals = capitals > 1 && capitals != typed.length, endsWithQuote = typed.endsWith('\''),
            continuedInPackLanguage = continued && facts?.continuedPack != false, continuedInOtherLanguage = continued && facts?.continuedOther != false,
        )
        if (!SpaceRule.mayWrite(spaceFacts, FixFor.UNKNOWN_LETTERS, packSentence = false, fixReplacesEveryDigit = true)) return nothing()
        // Since 0.14.0 the engine's line names the word the phone's rule looked at; an older line leaves the bar's.
        val candidate = facts?.suggestion?.takeIf { recordedBehind } ?: bar?.firstOfTheKeyboard(typed, dropped) ?: return nothing(could = true, noCandidate = true)
        val second = if (rule.suggestionAhead > 0.0) bar?.secondOfTheKeyboard(typed, dropped)?.let { it to counting(asking)(small(it)) } else null
        val meant = reading(grid, typed, case.letters, case.keptLetters, rule)
        val writes = FirstSuggestion.writes(typed, candidate, counting(asking)(small(candidate)), meant, ruleFacts, second)
        return Suggested(candidate.takeIf { writes != null }, true, false, asking.unknown > 0, noWord, asking.fromList > 0)
    }

    /** [word] in small letters, letter by letter and by no language's rules, as the word lists are asked. */
    private fun small(word: String): String = String(CharArray(word.length) { word[it].lowercaseChar() })

    /**
     * What the space would write for [case] under [rule], with the keys read by [spread] and the shifts.
     *
     * @param continuedToo the rule of the first suggestion is asked also where a suggestion continues the typed letters
     */
    fun outcome(
        case: Case, rule: FixRule, spread: Double = TapModel.SPREAD, shiftAcross: Double = 0.0, shiftUp: Double = 0.0, continuedToo: Boolean = false,
    ): Outcome {
        val facts = case.facts
        val said = ask(
            case.typed, case.letters, case.keptLetters, case.keys, facts?.inPackDicts == true, case.barSentence, case.packSentence,
            case.tableAt, rule, Picture(spread, shiftAcross, shiftUp), case.lacks, case.ownLanguage,
        )
        var gap = if (said.unknown) Gap.OTHER_LANGUAGE else null
        // Where the keyboard's own correction would be written, it is, unless it only respells the typed letters (design 7.26).
        val bar = case.bar
        val recordedStock = when {
            // The keyboard's own correction does not hold a name back (design 7.16).
            said.isName -> null
            // A respelling that yielded on the phone: the engine's line names it, the bar leads with what was written.
            facts?.respelled != null -> facts.respelled
            bar != null -> bar.writes.takeIf { bar.stock }
            facts != null && facts.stockCorrection && !said.keepsAsTyped -> case.phoneWrote
            else -> null
        }
        var stockWord = recordedStock
        // A correction that changes no letter yields to the engine's fix and to the next suggestion (design 7.26).
        var respelled = recordedStock?.takeIf { rule.respellingYields && StockRule.respelling(case.typed, it) != null }
        if (respelled != null && rule.respellingBySentence) {
            val has = sentenceHas?.invoke(case, respelled)
            if (has == null && gap == null) gap = Gap.SENTENCE_LANGUAGE
            if (has != false) respelled = null
        }
        var continuedHeld = false
        var writes = case.typed
        if (said.fix != null) {
            val (inPack, inOther) = mayWrite(
                case.typed, said, sessions[case.session].autoCorrection, stock = false, reopened = false,
                recorded = facts, packSentence = case.packSentence,
            )
            continuedHeld = !inOther
            if ((rule.overStock || respelled != null) && stockWord != null && inPack && inOther && !same(said.fix, stockWord)) stockWord = null
            if (stockWord == null) {
                if (inPack != inOther && gap == null) gap = Gap.CONTINUATION_LANGUAGE
                if (inPack && inOther) writes = said.fix
            }
        }
        if (stockWord != null) writes = stockWord
        // Letters that are no word, where nothing above writes: the keyboard's own first suggestion (design 7.20).
        // A rebuilt word has no bar of its own: the rule is not asked for it.
        // Behind a respelling that still stands the rule looks at the keyboard's next word.
        val behind = respelled?.takeIf { stockWord != null }
        val suggested = if (case.sort != Sort.REBUILT && (stockWord == null || behind != null)) {
            suggested(case, said, rule, Picture(spread, shiftAcross, shiftUp), continuedToo, behind)
        } else {
            null
        }
        if (behind != null && suggested?.writes == null && rule.respellingDropped) writes = case.typed
        if (suggested != null) {
            if (suggested.writes != null) writes = suggested.writes
            if (gap == null && suggested.unknown) gap = Gap.OTHER_LANGUAGE
            if (gap == null && suggested.noCandidate) gap = Gap.NO_CANDIDATE
        }
        // A short word that is no word of the sentence's language, where nothing above writes (design 7.27).
        var byShortWord = false
        if (rule.shortWord && case.sort != Sort.REBUILT && said.fix == null && (stockWord == null || behind != null) && suggested?.writes == null) {
            val short = shortWord(case, said, rule, Picture(spread, shiftAcross, shiftUp))
            if (short.unknown && gap == null) gap = Gap.SENTENCE_LANGUAGE
            if (short.writes != null) {
                writes = short.writes
                byShortWord = true
            }
        }
        // Letters that are no word with two neighbours in the wrong order, where nothing above writes (design 7.29).
        var bySwappedLetters = false
        // Not behind a correction of the keyboard's own, also one that only respells the letters.
        if (rule.swappedLetters && case.sort != Sort.REBUILT && said.fix == null && stockWord == null && suggested?.writes == null && !byShortWord) {
            val swapped = swappedLetters(case, said, rule, continuedToo)
            if (swapped != null) {
                writes = swapped
                bySwappedLetters = true
            }
        }
        // A twin with a Swedish `å` or `ä` that the phone wrote (design 7.31): the keyboard asks that rule before every
        // other one, also before its own correction. The word before and the table of word pairs are not in a case, so
        // the keyboard's recorded answer is the fact here, as its own correction is.
        // Since 0.25.0 a twin may also be chosen in the place of the keyboard's own correction, for letters that are a
        // word nowhere (design 7.34): that one stands behind every rule above, and is written only where the keyboard's
        // own correction is what would be written here.
        val recordedTwin = facts?.twin?.takeIf { rule.markedTwins && facts.twinBy != null && case.sort != Sort.REBUILT }
        val twin = when {
            recordedTwin == null -> null
            facts.twinBy != MarkedTwins.Place.CORRECTOR.recorded -> recordedTwin
            rule.twinsOfNoWord && stockWord != null && same(writes, stockWord) -> recordedTwin
            else -> null
        }
        if (twin != null) {
            writes = twin
            byShortWord = false
            bySwappedLetters = false
        }
        if (!isReproduced(case)) gap = Gap.NOT_REPRODUCED
        val meant = case.meant
        val heldBy = if (meant == null || same(writes, meant)) null else heldBy(case, meant, said, rule, stockWord != null, continuedHeld)
        val wordFixes = if (said.answer.typedIsWord) said.answer.fixes.map { it.text } else emptyList()
        return Outcome(
            writes, said.fix, gap, heldBy, said.nanos, said.byList || suggested?.byList == true, wordFixes,
            bySuggestion = twin == null && suggested?.writes != null, couldSuggest = suggested?.could == true, noWord = suggested?.noWord == true,
            byShortWord = byShortWord, bySwappedLetters = bySwappedLetters, byTwin = twin != null,
        )
    }

    /**
     * Asks the rule for swapped letters as the keyboard does (`Suggest.kt`), where nothing above
     * writes another word: under the space's conditions for unknown letters, with what the case's
     * line says about the lists and the bar's language, and the pack's own counts. The word gets
     * the first capital of the typed letters, by the pack's language.
     */
    private fun swappedLetters(case: Case, said: Said, asked: FixRule, continuedToo: Boolean): String? {
        val typed = case.typed
        if (typed.length < SwappedLetters.SHORTEST) return null
        val facts = case.facts
        val listed = if (facts != null) facts.inPackDicts || facts.inOtherLanguage else Asking().let { it(typed.lowercase(locale)) || it(small(typed)) }
        val capitals = typed.count { it.isUpperCase() }
        val bar = case.bar
        val continued = !continuedToo && (facts?.continued ?: (bar?.words?.drop(1)?.any { it.length > typed.length && it.startsWith(typed, ignoreCase = true) } == true))
        val spaceFacts = SpaceFacts(
            correctionOn = sessions[case.session].autoCorrection, stockCorrection = false, composing = true, reopened = false,
            hasDigits = typed.any { it.isDigit() }, mostlyCapitals = capitals > 1 && capitals != typed.length, endsWithQuote = typed.endsWith('\''),
            continuedInPackLanguage = continued && facts?.continuedPack != false, continuedInOtherLanguage = continued && facts?.continuedOther != false,
        )
        if (!SpaceRule.mayWrite(spaceFacts, FixFor.UNKNOWN_LETTERS, packSentence = false)) return null
        val ruleFacts = SwappedLetters.Facts(
            leftAlone = personalAt(case.tableAt).isLeftAlone(typed),
            engineKnows = SwappedLetters.engineKnows(said.answer, said.keepsAsTyped, said.keepsBySpellingAlone) || said.fix != null || said.answer.otherLanguage,
            wordOfAList = listed, sentenceInPackLanguage = case.barSentence, bySpellingAlone = said.keepsBySpellingAlone,
        )
        val word = SwappedLetters.fix(typed, asked, ruleFacts) { engine.wordCount(it) } ?: return null
        return if (typed[0].isUpperCase()) word.replaceFirstChar { it.titlecase(locale) } else word
    }

    /** What the rule for short words did with a case (design 7.27); [unknown]: nobody says what the sentence's language has. */
    private class Short(val writes: String?, val unknown: Boolean)

    /**
     * Asks the rule for short words as the keyboard does (`Suggest.kt`), where neither the engine
     * nor the keyboard's own corrector writes another word: with the touches of the case and the
     * counts of the lists of the language its sentence was read as. The word gets the first
     * capital of the typed letters.
     */
    private fun shortWord(case: Case, said: Said, asked: FixRule, picture: Picture): Short {
        val typed = case.typed
        if (typed.length !in ShortWord.SHORTEST..ShortWord.LONGEST) return Short(null, false)
        val capitals = typed.count { it.isUpperCase() }
        val spaceFacts = SpaceFacts(
            correctionOn = sessions[case.session].autoCorrection, stockCorrection = false, composing = true, reopened = false,
            hasDigits = typed.any { it.isDigit() }, mostlyCapitals = capitals > 1 && capitals != typed.length, endsWithQuote = typed.endsWith('\''),
            continuedInPackLanguage = false, continuedInOtherLanguage = false,
        )
        if (!SpaceRule.mayWrite(spaceFacts, FixFor.SHORT_WORD, packSentence = false)) return Short(null, false)
        val grid = grid(case.keys, picture, case.lacks)
        val rule = ruleOn(grid, case.ownLanguage, asked)
        var unknown = false
        val facts = ShortWord.Facts(
            leftAlone = personalAt(case.tableAt).isLeftAlone(typed), keptAsTyped = said.keepsAsTyped,
            engineDecides = said.fix != null || said.answer.otherLanguage,
        )
        val word = ShortWord.fix(typed, reading(grid, typed, case.letters, case.keptLetters, rule), facts) { asked ->
            sentenceCount?.invoke(case, asked) ?: run { unknown = true; 0 }
        }
        if (unknown) return Short(null, true)
        // The capital of no language in particular, as for the first suggestion ("In", not the Turkish capital of "i").
        return Short(word?.let { if (typed[0].isUpperCase()) it.replaceFirstChar { first -> first.titlecase(Locale.ROOT) } else it }, false)
    }

    /**
     * What the rule with names would change.
     *
     * @param words the words that ended at a separator
     * @param differently those the space would write otherwise than under the rule of their session
     * @param capitalAlone of [differently]: what is written differs by capitals only
     * @param capitalAndMark of [differently]: what is written holds the pack's mark
     * @param otherwise of [differently]: anything else
     */
    class WithNames(val words: Int, val differently: Int, val capitalAlone: Int, val capitalAndMark: Int, val otherwise: Int)

    /**
     * Every whole word of [among] that ended at a separator, answered under the rule of its
     * session and keyboard and again under that rule with the names of the pack read
     * ([withNames] says how: with the names alone, or with their further switches too).
     *
     * A typed mark is no part of any word here: in a session of a keyboard that does not read
     * names, the reader of a recording ends a word at every key that is no letter and no digit.
     * A session whose keyboard read names itself is left out: its rule already is the rule with names.
     */
    fun withNames(among: List<Case>, withNames: (FixRule) -> FixRule = { it.copy(names = true) }): WithNames {
        val mark = engine.names.mark
        var words = 0
        var differently = 0
        var capitalAlone = 0
        var capitalAndMark = 0
        var otherwise = 0
        for (case in among) {
            if (case.sort != Sort.WHOLE) continue
            val rule = recordedRule(case.session)
            if (rule.names) continue
            words++
            val before = outcome(case, rule).writes
            val after = outcome(case, withNames(rule)).writes
            if (after == before) continue
            differently++
            when {
                mark != null && mark in after && mark !in before -> capitalAndMark++
                same(after, before) -> capitalAlone++
                else -> otherwise++
            }
        }
        return WithNames(words, differently, capitalAlone, capitalAndMark, otherwise)
    }

    /** The first condition, in the order of [HeldBy], that explains why [meant] is not what the space writes. */
    private fun heldBy(case: Case, meant: String, said: Said, rule: FixRule, stockWrote: Boolean, continuedHeld: Boolean): HeldBy {
        val facts = case.facts
        val answer = said.answer
        val fixes = answer.fixes
        if (!case.barSentence && !rule.otherSentences) return HeldBy.BAR_LANGUAGE
        if (case.typed.length < rule.shortest) return HeldBy.TOO_SHORT
        val guessed = answer.source == PersonalEngine.Source.GUESSED_WHOLE || answer.source == PersonalEngine.Source.GUESSED_PART
        if (guessed || (facts?.inOtherLanguage == true && fixes.isEmpty())) return HeldBy.READ_AS_OTHER_LANGUAGE
        val known = answer.source == PersonalEngine.Source.PACK || answer.source == PersonalEngine.Source.LEARNED_STEM ||
            answer.source == PersonalEngine.Source.OWN_WORD || engine.knows(case.typed)
        if (fixes.isEmpty() && known) return HeldBy.KNOWN_AS_TYPED
        if (facts?.inPackDicts == true && !answer.typedIsWord) return HeldBy.IN_DICTIONARY
        val place = fixes.indexOfFirst { same(it.text, meant) }
        if (place < 0) return HeldBy.NO_CANDIDATE
        if (!same(said.fix, meant)) {
            if (place > 0) return HeldBy.MARGIN
            val first = fixes[0]
            if (answer.typedIsWord && Change.MIX_UP in first.changes) return HeldBy.PARTNER_OF_A_WORD
            if (answer.typedIsWord && first.support < rule.wordSupport) return HeldBy.WORD_SUPPORT
            if (answer.startIsKnown && first.support < rule.startSupport) return HeldBy.START_SUPPORT
            if (first.held && first.score < rule.floor) return HeldBy.FLOOR
            return HeldBy.MARGIN
        }
        if (answer.typedIsWord && !stockWrote) return HeldBy.OFFERED_ONLY
        if (continuedHeld) return HeldBy.CONTINUED
        if (stockWrote) return HeldBy.STOCK
        return HeldBy.OTHER
    }

    // ---- the proof -------------------------------------------------------------------------------

    /**
     * The rule the keyboard used in [session], by the version that wrote it: [FixRule.KEYBOARD]
     * since 0.8.0, [FixRule.TAPS] before.
     */
    fun recordedRule(session: Int): FixRule = ruleOf(sessions[session].version)

    /** True if under the rule of its session the space writes for [case] what the phone wrote, capitals aside. */
    fun writesWhatThePhoneWrote(case: Case): Boolean = same(outcome(case, recordedRule(case.session)).writes, case.phoneWrote)

    /**
     * Every `engine` line of the recording answered again under the rule of its session
     * ([recordedRule]) and compared with what the line says, the offer for a word included; and
     * every whole word that ended at a separator, in what the space writes.
     */
    fun proof(): Proof {
        var decidable = 0
        var agree = 0
        var withFix = 0
        var withFixAgree = 0
        var byWordList = 0
        val causes = LinkedHashMap<String, Int>()
        for (asked in cases.asked) {
            val facts = asked.facts
            val said = ask(
                facts.typed, asked.letters, asked.keptLetters, asked.keys, facts.inPackDicts, facts.barSentence, facts.packSentence,
                asked.tableAt, recordedRule(asked.session), DEFAULT_PICTURE, asked.lacks, asked.ownLanguage,
            )
            if (said.unknown) continue
            decidable++
            if (said.byList) byWordList++
            val agrees = agrees(facts, facts.typed, said, asked.autoCorrection, reopened = asked.letters == null)
            if (agrees) agree++
            if (facts.fix == null && facts.offer == null && said.fix == null) continue
            withFix++
            if (agrees) withFixAgree++ else causes.merge(causeOf(facts, said, asked.tableAt), 1, Int::plus)
        }
        // What the space writes rests also on the bench's reading of the keyboard's own corrector.
        var words = 0
        var wordsAgree = 0
        for (case in cases.cases) {
            if (case.sort != Sort.WHOLE || !case.wroteIsRecorded) continue
            val gap = outcome(case, recordedRule(case.session)).gap
            if (gap == Gap.OTHER_LANGUAGE || gap == Gap.CONTINUATION_LANGUAGE) continue
            words++
            if (writesWhatThePhoneWrote(case)) wordsAgree++
        }
        return Proof(cases.asked.size, decidable, agree, withFix, withFixAgree, causes, byWordList, words, wordsAgree)
    }

    /** What the bench can tell by itself about a line it answers otherwise than the phone did. */
    private fun causeOf(facts: RecordedFacts, said: Said, tableAt: Int): String {
        val table = personalAt(tableAt)
        // The phone's table held words from before the recording; the bench's starts empty.
        val ownSource = facts.source == "OWN_WORD" || facts.source == "LEARNED_STEM"
        val unknownCandidate = (facts.fixes + listOfNotNull(facts.fix)).any { !engine.knows(it) && !table.knows(it) }
        if ((ownSource && said.answer.source.name != facts.source) || unknownCandidate) return LEARNED_BEFORE
        return UNEXPLAINED
    }

    companion object {
        /** As the keyboard asks the engine: six suggestions an answer. */
        const val SLOTS = 6
        const val LEARNED_BEFORE = "words learned before the recording"
        const val UNEXPLAINED = "unexplained"
        private const val SESSION_GAP = 100_000_000L

        /**
         * The rule of the keyboard that says it is [version] ("0.8.0-recording"): since 0.20.0 its
         * own correction yields to the engine's fix and to the next suggestion where it only respells
         * the typed letters (design 7.26), since 0.14.0
         * letters that are no word may be written as the keyboard's own first suggestion, since 0.12.0
         * a digit is read as a letter of a word of another language, since 0.11.0 the names of
         * the pack are read, from 0.8.0 on it is [FixRule.KEYBOARD], before that [FixRule.TAPS].
         * Since 0.21.0 two or three letters are read as a common word a key away (design 7.27), and
         * since 0.21.2 letters that are no word as the word with two neighbours turned (design 7.29);
         * since 0.21.3 also over a reading of the letters by spelling alone. Since 0.23.0 a twin with
         * a Swedish `å` or `ä` that the keyboard wrote for a plain `a` is written (design 7.31), and
         * since 0.25.0 also one it chose in the place of its own correction (design 7.34).
         * A version that cannot be read is taken as the newest.
         */
        fun ruleOf(version: String): FixRule {
            val named = FixRule.KEYBOARD.withNames()
            val digits = named.withOtherLanguageDigits()
            val first = digits.withFirstSuggestion()
            val stock = first.withStockRule()
            val short = stock.withShortWords()
            val swapped = short.withSwappedLetters()
            val spelling = swapped.withSwapsOverSpelling()
            val twins = spelling.withMarkedTwins()
            val newest = twins.withTwinsOfNoWord()
            val numbers = version.takeWhile { it.isDigit() || it == '.' }.split('.').map { it.toIntOrNull() }
            val major = numbers.getOrNull(0) ?: return newest
            val minor = numbers.getOrNull(1) ?: return newest
            val patch = numbers.getOrNull(2) ?: 0
            return when {
                major > 0 || minor >= 25 -> newest
                minor >= 23 -> twins
                minor > 21 || (minor == 21 && patch >= 3) -> spelling
                minor == 21 && patch == 2 -> swapped
                minor >= 21 -> short
                minor >= 20 -> stock
                minor >= 14 -> first
                minor >= 12 -> digits
                minor >= 11 -> named
                minor >= 8 -> FixRule.KEYBOARD
                else -> FixRule.TAPS
            }
        }
        private val DEFAULT_PICTURE = Picture(TapModel.SPREAD, 0.0, 0.0)
    }
}
