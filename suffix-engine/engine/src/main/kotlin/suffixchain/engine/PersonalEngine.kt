package suffixchain.engine

import java.io.OutputStream
import java.util.EnumSet
import java.util.Locale
import java.util.NavigableSet
import java.util.TreeMap
import java.util.TreeSet

/**
 * The suffix engine together with what one user has taught it: the user's own forms come
 * first, stems from outside the pack take the suffixes of their sound class, and the automatic
 * space follows how this user ends words.
 *
 * Words may be given in any capitalisation. Safe for use from several threads.
 *
 * @param slots how many suggestions an answer holds at most
 * @param clock milliseconds, for telling how long ago a word was learned
 */
class PersonalEngine(
    private val engine: SuffixEngine,
    private val table: PersonalTable = PersonalTable(),
    private val slots: Int = 6,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    enum class Source {
        /** Nothing to offer. */
        NONE,

        /** The typed letters begin words of the pack. */
        PACK,

        /** The typed letters begin with a stem whose class the user has taught. */
        LEARNED_STEM,

        /** The typed letters are a whole word from elsewhere, taken as a stem by its spelling. */
        GUESSED_WHOLE,

        /** As [GUESSED_WHOLE], with letters typed after the stem. */
        GUESSED_PART,

        /** Only words the user wrote before begin like this. */
        OWN_WORD,

        /**
         * The typed letters begin nothing known, but with one letter changed they do; the
         * suggestions are for the changed letters.
         */
        CORRECTED,

        /**
         * The typed letters begin nothing of the pack as they are, but with letters the keyboard
         * lacks restored they do; the suggestions are for the restored letters.
         */
        RESTORED,

        /** The typed letters are a name of the pack, alone or with a suffix chain, or begin one, and nothing else. */
        NAME,
    }

    /**
     * A complete word the typed letters may have been meant as.
     *
     * @param count how often the word is written
     * @param support how well the evidence speaks for the changed letters, all of them together
     * @param held true for a word of the pack, which is held to [FixRule.floor]; the user's own
     *     words and the forms of learned stems are not
     * @param changed how many letters were changed
     * @param changes the kinds of its changes
     */
    class Fix(
        val text: String, val count: Long, val support: Double, val held: Boolean, val changed: Int = 1,
        val changes: Set<Change> = setOf(Change.NEIGHBOUR),
    ) {
        val score: Double get() = count * support

        /** True if only letters the keyboard lacks were restored: no letter is taken for a mistake. */
        val isRestore: Boolean get() = changes.size == 1 && Change.RESTORED in changes

        /** True if the word is a name of the pack as it is written: [Change.NAME] is among its changes. */
        val isName: Boolean get() = Change.NAME in changes

        /** True for a name the typed letters are read as, no letter of it taken for a mistake. */
        internal val isNameReading: Boolean get() = changed == 0 && isName
    }

    /**
     * @param fixes with [Source.CORRECTED]: the complete words the typed letters may have been
     *     meant as, best score first
     * @param unknownTail with [Source.CORRECTED]: how many typed letters follow the longest start
     *     that begins a word of the pack
     * @param rule the rule that came with the evidence the fixes were found by
     * @param startIsKnown true if the typed letters begin something known and are not a word
     *     themselves; then [suggestions] and [source] are for the letters as typed, and [fixes]
     *     are what the letters may have been meant as instead
     * @param typedIsWord true if the typed letters are a word of the pack and [fixes] are the
     *     words, written many times more often, that it may have been meant as instead;
     *     [suggestions] and [source] are for the word as typed
     * @param typedCount with [typedIsWord]: how often the pack has the typed word
     * @param restored true if the typed letters have a reading with letters the keyboard lacks
     *     restored ([Meant.restoresOf]). [fixes] are then the complete words among those readings
     *     ([Fix.isRestore]) and, where a typo fix is looked for, the words the letters become
     *     with one wrong key beside restored letters, best score first; there may be none.
     *     [typedCount] is how often the pack has the typed letters themselves (0 if it does
     *     not), and [suggestions] continue the typed letters and every such reading of them
     * @param offerOnly with [restored]: the space must not write a reading, they are only offered:
     *     the typed letters are a word of another language outside a sentence of the pack's
     *     language, and the reading is not common enough to be written all the same
     *     ([FixRule.restoreOtherFrom]). With a name first among [fixes]: the space must not
     *     write the name, it is only offered: the name is a word of another language in small
     *     letters
     * @param withoutNames with names among [fixes] ([Fix.isName], under a rule with
     *     [FixRule.names]): the answer as it is without them; the names stand first in [fixes]
     * @param otherLanguage [suggestions] and [fixes] are words of another enabled language, read
     *     from typed text with a digit (design 7.17): they are written as that language writes
     *     them, a capital included
     */
    class Answer(
        val suggestions: List<Suggestion>,
        val source: Source,
        val fixes: List<Fix> = emptyList(),
        val unknownTail: Int = 0,
        val rule: FixRule = FixRule.ONE_LETTER,
        val startIsKnown: Boolean = false,
        val typedIsWord: Boolean = false,
        val typedCount: Long = 0,
        val restored: Boolean = false,
        val offerOnly: Boolean = false,
        val withoutNames: Answer? = null,
        val otherLanguage: Boolean = false,
    ) {
        /**
         * The word the space may write instead of the typed letters: the first of [fixes] if its
         * score is at least [FixRule.margin] times the second's and, for a word of the pack, at
         * least [FixRule.floor]; else null. Also null if only the last [FixRule.tail] letters or
         * fewer set the typed word apart from known words: a rare form that is written right
         * looks like that ("bildiriyorduk"). With [startIsKnown] the changed letter also needs
         * [FixRule.startSupport], and the tail does not count.
         *
         * With [typedIsWord] the tap of the changed letter needs [FixRule.wordSupport], the
         * word must be written [FixRule.wordTimes] as often as the typed one, and it must be
         * ahead by the margin. A letter's partner is never written over a word: the other key was
         * hit on purpose, so the rarer of the two words would be changed whenever it is meant.
         *
         * With [restored] and a restored word first ([Fix.isRestore]) nothing above counts: no
         * letter is taken for a mistake. It is written if it is written at least
         * [FixRule.restoreMargin] times as often as the next of [fixes] scores, the typed letters
         * themselves included if they are a word of the pack; never with [offerOnly]. With a
         * word with a wrong key first, that word is written as for [startIsKnown]: the changed
         * letter needs [FixRule.startSupport], and it must be ahead of the next by the margin.
         *
         * With a name the typed letters are read as first ([Fix.isName], no letter changed), nothing
         * above counts either. The name is written if it is the only such name or is written at
         * least [FixRule.nameMargin] times as often as the next one. With [offerOnly] it is not
         * written, and the space writes what it writes without names ([withoutNames]).
         */
        /**
         * True if [fix], the text [clearFix] answered, is the typed letters with letters restored
         * and nothing else. It need not be the first of [fixes]: a name that is only offered
         * stands before it.
         */
        fun isRestore(fix: String?): Boolean = restored && fix != null && fixes.firstOrNull { it.text == fix }?.isRestore == true

        fun clearFix(rule: FixRule = this.rule): Suggestion? {
            val first = fixes.firstOrNull() ?: return null
            if (first.isNameReading) {
                if (offerOnly) return withoutNames?.clearFix(rule)
                // A word with a wrong key comes first. Letters restored to a word the user wrote do not:
                // a joined word written before holds no name back, on any keyboard.
                if (rule.typoBeforeName) withoutNames?.let { plain -> plain.clearFix(rule)?.takeUnless { plain.isRestore(it.text) } }?.let { return it }
                val next = fixes.getOrNull(1)?.takeIf { it.isNameReading }
                return if (next == null || first.count >= rule.nameMargin * next.count) Suggestion(first.text, first.count, 0) else null
            }
            if (restored && first.isRestore) {
                if (offerOnly) return null
                val next = maxOf(fixes.getOrNull(1)?.score ?: 0.0, typedCount.toDouble())
                return if (restoreIsClear(first.count, next, rule)) Suggestion(first.text, first.count, 0) else null
            }
            if (typedIsWord) {
                if (Change.MIX_UP in first.changes) return null
                if (first.support < rule.wordSupport || first.count < rule.wordTimes * typedCount) return null
                val next = fixes.getOrNull(1)
                if (next != null && first.score < rule.margin * next.score) return null
                return Suggestion(first.text, first.count, 0)
            }
            if (startIsKnown || restored) {
                if (first.support < rule.startSupport) return null
            } else if (unknownTail <= rule.tail) {
                return null
            }
            if (first.held && first.score < rule.floor) return null
            // One of the user's own words pulls in what is one letter away, as before; further
            // away the evidence has to speak for it, or every new word near it would be changed.
            // For a digit it always has to: a digit touched in the middle of its key was meant
            // ("branch3" is not "branche"), and no floor holds a word back that no pack counts.
            if (!first.held && (first.changed > 1 || Change.DIGIT in first.changes) && first.support < rule.ownSupport) return null
            val second = fixes.getOrNull(1)
            if (second != null && first.score < rule.margin * second.score) return null
            return Suggestion(first.text, first.count, 0)
        }
    }

    /**
     * One way the typed letters may have been meant, with letters changed.
     * @param shown [text] as the user writes it ("Figma")
     * @param support how well the evidence speaks for the changed letters, all of them together
     */
    private class Version(
        val text: String, val shown: String, val wordWeight: Long, val answer: Answer, val support: Double, val changed: Int,
        val changes: Set<Change>,
        /** True if the version is a name of the pack with or without a chain, [shown] as it is written. */
        val isName: Boolean = false,
    ) {
        val isWord: Boolean get() = wordWeight > 0
        // The user's own forms come first with their small counts; the best score is what counts.
        val weight: Double = maxOf(wordWeight, answer.suggestions.maxOfOrNull { it.score } ?: 0L) * support

        /** The version itself if it is a word, else its first suggestion. */
        fun top(): Suggestion? = if (isWord) Suggestion(shown, wordWeight, 0) else answer.suggestions.firstOrNull()
    }

    /** One word the user wrote, under its normalised spelling. */
    private class Own(var count: Int, var written: String) {
        /** True if the word is a form of the pack or of a learned stem. */
        var hasReading = false

        /** A word used only once is offered when at least this many of its letters are typed. */
        var offeredFrom = 0
    }

    private class StemReading(val stem: String, val rest: String, val harmony: Int)

    /** [meant] on a keyboard that lacks no letter, under its rule without restoring: for a word whose restore was taken back. */
    private class WithoutRestores(private val meant: Meant) : Meant {
        override fun at(index: Int, typed: Char): List<LetterGuess> = meant.at(index, typed)
        override val rule: FixRule = meant.rule.copy(restoreMargin = Double.POSITIVE_INFINITY)
        override val keptLetters: Int get() = meant.keptLetters
    }

    private class Recent(val word: String, val normal: String, val at: Long)

    private val lock = Any()
    private val own = TreeMap<String, Own>()

    /**
     * The user's forms of names that are written with the mark ("Ankara'da"), each under its key
     * ([formKey]). Apart from [own]: no code that walks letters meets the mark.
     */
    private val ownForms = HashMap<String, Own>()

    /** For every form: how often the user's words were this form or were built on it. */
    private val passes = HashMap<String, Int>()

    /**
     * For a form (of the pack, or of a stem learned from the user): the user's words that are
     * built on it and do not begin with its letters, because the form's last letter changes
     * before the suffix ("kitabım" under "kitap", "yapacağım" under "yapacak"). The words that
     * begin with a form are found in [own] itself.
     */
    private val builtOn = HashMap<String, TreeSet<String>>()
    private val recent = ArrayDeque<Recent>()
    private var topWords: List<String>? = null

    /** Counts every change, so that the owner of the table's file knows when to write it. */
    @Volatile
    var changes: Long = 0
        private set

    init {
        rebuildIndex()
    }

    // ---- questions ---------------------------------------------------------------------------

    /**
     * Longer forms of the word being typed.
     *
     * @param guessStems true when the sentence is in the pack's language, so that a word from
     *     elsewhere may be offered suffixes by its spelling alone
     * @param isOtherWord says whether a normalised word is known from somewhere else, such as
     *     another language's dictionary
     * @param meant which letter a typed letter may have been meant as; with it, typed letters
     *     that begin nothing known are looked up with letters changed ([Source.CORRECTED])
     * @param packSentence true when the words before show that the sentence is in the pack's
     *     language. Then letters that begin a word of the pack get their fix although they are a
     *     word of another language as typed ("vet" for "ver"): a bare word of another language
     *     in the middle of such a sentence is rare. A word the user wrote twice stays.
     * @param inDictionary true if the keyboard's own dictionaries of the pack's language have
     *     the typed word. Such a word is left as it is, digits and all, unless the pack counts
     *     it too and the rule of [meant] looks at words ([FixRule.wordSupport])
     * @param isOtherSmallWord says whether a normalised word is a word of another language as it
     *     stands, in small letters: a name of the pack that is such a word ("bill") is offered
     *     and not written. [isOtherWord] may also know a word by its capital ("London")
     * @param otherWordCount says how common a word of another language is, on its list's scale of
     *     0 to 255; 0 for no word. Asked only where typed letters with digits read as two words
     *     of another language and the tap does not decide between them ([FixRule.otherLanguageDigits])
     */
    fun suggest(
        typed: String, guessStems: Boolean, isOtherWord: (String) -> Boolean, meant: Meant? = null, packSentence: Boolean = false,
        inDictionary: Boolean = false, isOtherSmallWord: (String) -> Boolean = isOtherWord, otherWordCount: (String) -> Int = { 0 },
    ): Answer {
        val answer = suggestWithoutNames(typed, guessStems, isOtherWord, meant, packSentence, inDictionary, isOtherSmallWord, otherWordCount)
        if (meant == null || !meant.rule.names || engine.names.size == 0) return answer
        return withNames(withoutJoinedNames(answer, meant, isOtherWord, isOtherSmallWord), typed, meant, isOtherWord, isOtherSmallWord)
    }

    /**
     * [answer] without the suggestions that are the joined spelling of a name's form that the
     * space writes with its capital and mark ([spaceWritesName]): one of the user's own words, or
     * a step of a stem the user taught or that is taken by its spelling. Until names were read
     * nothing else could be written, so every table in use holds such words ("ankaraya"), and a
     * tap on one would write what the space no longer does. Words of the pack stay.
     */
    private fun withoutJoinedNames(
        answer: Answer, meant: Meant, isOtherWord: (String) -> Boolean, isOtherSmallWord: (String) -> Boolean,
    ): Answer {
        if (answer.suggestions.isEmpty()) return answer
        synchronized(lock) {
            val kept = answer.suggestions.filter { suggestion ->
                val text = engine.normalized(suggestion.text)
                text == null || engine.knows(text) || !spaceWritesName(text, meant, isOtherWord, isOtherSmallWord)
            }
            if (kept.size == answer.suggestions.size) return answer
            return answer.with(kept)
        }
    }

    /**
     * True if the space writes [text], letters typed joined that are no word of the pack, as a name
     * with its capital and its mark: what holds a name back in [withNames], and the margin between
     * two names of [Answer.clearFix]. A typo fix that would be written first is not looked for.
     * Called under [lock].
     */
    private fun spaceWritesName(text: String, meant: Meant, isOtherWord: (String) -> Boolean, isOtherSmallWord: (String) -> Boolean): Boolean {
        val reads = nameReads(text, -1, if (meant.rule.restores) meant else null)
        if (reads.isEmpty() || table.isLeftAlone(text) || isOtherWord(text)) return false
        val found = nameFixes(reads, text, typedMark = false)
        val first = found.firstOrNull() ?: return false
        if (isOtherSmallWord(first.first.letters)) return false
        val next = found.getOrNull(1)
        return next == null || first.second.count >= meant.rule.nameMargin * next.second.count
    }

    /** The answer as it is under a rule without [FixRule.names]. */
    private fun suggestWithoutNames(
        typed: String, guessStems: Boolean, isOtherWord: (String) -> Boolean, meant: Meant?, packSentence: Boolean, inDictionary: Boolean,
        isOtherSmallWord: (String) -> Boolean = isOtherWord, otherWordCount: (String) -> Int = { 0 },
    ): Answer {
        val text = engine.normalized(typed)
            ?: return (if (inDictionary) null else withDigits(typed, guessStems, isOtherWord, meant, otherWordCount)) ?: Answer(emptyList(), Source.NONE)
        synchronized(lock) {
            val plain = plain(text, guessStems, isOtherWord)
            // On a keyboard that lacks letters of the pack's language, first of all: what the typed
            // letters are with those letters restored. A word whose restore was taken back is
            // read as it is typed.
            if (meant != null && meant.rule.restores) {
                if (table.isLeftAlone(text)) {
                    return suggestWithoutNames(typed, guessStems, isOtherWord, WithoutRestores(meant), packSentence, inDictionary, isOtherSmallWord)
                }
                val readings = readings(text, meant, isOtherWord)
                if (readings.isNotEmpty()) {
                    // Where a typo fix is looked for today, a restored word has to stand against one wrong key.
                    val looksForTypos = text.length >= meant.rule.shortest && (guessStems || meant.rule.otherSentences) && !inDictionary
                    val wrongKey =
                        if (looksForTypos && engine.wordCount(text) == 0L) oneWrongKey(text, meant, isOtherWord, packSentence, isOtherSmallWord) else emptyList()
                    return withReadings(plain, text, readings, wrongKey, meant, isOtherWord, packSentence)
                }
            }
            if (meant == null || text.length < meant.rule.shortest) return plain
            val rule = meant.rule
            if (!guessStems && !rule.otherSentences) return plain
            val typedCount = engine.wordCount(text)
            if (inDictionary && typedCount == 0L) return plain
            if (typedCount > 0 && rule.wordSupport != Double.POSITIVE_INFINITY) {
                // Another word for a word only where the sentence is known to be in the pack's language.
                return if (guessStems) withWordFixes(plain, text, typedCount, meant, isOtherWord, packSentence, isOtherSmallWord) else plain
            }
            // A word written once is not trusted yet: a reading as a stem that rests only on it
            // does not stop the correction ("yaoacak" written once is still a typo).
            val guessed = plain.source == Source.GUESSED_WHOLE || plain.source == Source.GUESSED_PART
            val strict = if (guessed) plain(text, true, isOtherWord, onceWrittenIsStem = false) else plain
            // Letters that begin a word of the pack are not a typo, even when that word is too
            // many steps away to be offered.
            if (strict.source != Source.NONE || engine.begins(text)) {
                if (!guessed) return withStartFixes(plain, text, meant, isOtherWord, packSentence, isOtherSmallWord)
                // Read as a word of another language with a suffix chain, by spelling alone ("feldi" as
                // Swedish "fel" with "-di"): with its switch that reading yields to a fix that is clear.
                if (!rule.spellingYields || strict.source != Source.GUESSED_PART || engine.begins(text)) return plain
                return corrected(text, meant, isOtherWord, isOtherSmallWord)?.takeIf { it.clearFix() != null } ?: plain
            }
            if (isKnownAsTyped(text, isOtherWord, bySpellingToo = false)) return plain
            if (guessedReading(text, isOtherWord, onceWrittenIsStem = false) != null) {
                // A complete word read that way, as above.
                return if (rule.spellingYields) corrected(text, meant, isOtherWord, isOtherSmallWord)?.takeIf { it.clearFix() != null } ?: plain else plain
            }
            return corrected(text, meant, isOtherWord, isOtherSmallWord) ?: plain
        }
    }

    /** One way of reading typed letters as a name: the first [cut] letters, and [rest] behind them, as they are meant. */
    private class NameRead(val name: Name, val cut: Int, val rest: String, val restored: Boolean)

    /**
     * Every way of reading [text] as a name of the pack followed by a suffix chain of its class,
     * complete or only begun, or by nothing. Without a typed mark ([markAt] below 0) the name
     * may end anywhere and is never one that is read only behind a typed mark; with one, [text]
     * is the typed letters without the mark, the name ends at [markAt], and the chain is one
     * that is spelled with the mark. With [restore], on a keyboard that lacks letters, every
     * letter behind those of a tapped form is read as itself or as a letter it is restored to.
     * A start with which no name begins, and letters behind a name with which no chain of its
     * class begins, are given up at once.
     */
    private fun nameReads(text: String, markAt: Int, restore: Meant?): List<NameRead> {
        val names = engine.names
        val typedMark = markAt >= 0
        val kept = maxOf(restore?.keptLetters ?: 0, 0)
        val found = ArrayList<NameRead>()
        val built = StringBuilder(text.length)
        fun lettersAt(at: Int): String = if (restore == null || at < kept) text[at].toString() else text[at] + restore.restoresOf(text[at])
        fun chain(name: Name, cut: Int, at: Int, restored: Boolean) {
            if (at == text.length) {
                found.add(NameRead(name, cut, built.substring(cut), restored))
                return
            }
            val length = built.length
            val letters = lettersAt(at)
            for (i in letters.indices) {
                built.append(letters[i])
                if (engine.nameChainBegins(name, built.substring(cut), typedMark)) chain(name, cut, at + 1, restored || i > 0)
                built.setLength(length)
            }
        }
        fun start(at: Int, restored: Boolean) {
            if (at >= SHORTEST_NAME && (!typedMark || at == markAt)) {
                val name = names.find(built.toString())
                if (name != null && (typedMark || !name.onlyTypedMark)) chain(name, at, at, restored)
            }
            if (at == text.length || at == markAt) return
            val length = built.length
            val letters = lettersAt(at)
            for (i in letters.indices) {
                built.append(letters[i])
                val begun = built.toString()
                if (if (typedMark) names.beginsAny(begun) else names.begins(begun)) start(at + 1, restored || i > 0)
                built.setLength(length)
            }
        }
        start(0, false)
        return found
    }

    /**
     * The names among [reads] that are complete, each as a fix for the typed word [typed]: written
     * with the name's spelling, the mark where the chain has it, and a capital wherever a typed
     * letter was one. A form that is the typed text itself is no fix. Most frequent first.
     */
    private fun nameFixes(reads: List<NameRead>, typed: String, typedMark: Boolean): List<Pair<Name, Fix>> {
        var found: ArrayList<Pair<Name, Fix>>? = null
        for (read in reads) {
            // Behind a typed mark the name alone is no fix: it is written without the mark.
            if (typedMark && read.rest.isEmpty()) continue
            val form = engine.nameForm(read.name, read.rest, typedMark) ?: continue
            val written = withTypedCapitals(form.written, typed, read.cut)
            if (written == typed || (typedMark && written.length != typed.length)) continue
            val list = found ?: ArrayList<Pair<Name, Fix>>().also { found = it }
            if (list.any { it.second.text == written }) continue
            list.add(read.name to Fix(written, form.count, 1.0, held = false, changed = 0, changes = if (read.restored) NAME_AND_RESTORED else NAME_ONLY))
        }
        val list = found ?: return emptyList()
        list.sortWith(compareByDescending<Pair<Name, Fix>> { it.second.count }.thenBy { it.second.text })
        return list
    }

    /**
     * [answer], the answer for [typed] without names, with the names of the pack the typed letters
     * read as ([nameReads]): a name alone or followed by a complete suffix chain of its class.
     * Each is a fix; the names stand before the other fixes, most frequent first. The bar gets
     * these names and the next forms of every name the letters are, or are with the start of a
     * chain, ranked by score among what it had. On a keyboard that lacks letters the name and the
     * chain are read through the letters they are restored to.
     *
     * Typed letters that are a word or form of the pack, as typed or with letters restored, or
     * a word left alone have no name. What the user wrote before and the stems the user taught
     * are not asked: until names were read nothing else could be written, so every table has
     * them. Letters that are a word of another language stay that word: the names they read as
     * are in the bar and are no fix.
     *
     * Typed text that is a name as it is written, its capital included, is no typo: the fixes of
     * the wrong-key search are dropped, as they are behind the name where it is typed in small
     * letters. They stay under [FixRule.typoBeforeName], and for a name that is a word of
     * another language in small letters.
     *
     * Letters that only begin a name are offered the name where they begin nothing else the
     * engine knows and have no other reading. Text with the pack's mark is [withTypedMark]'s.
     *
     * In a bar of guesses at other words ([Source.CORRECTED]) the names stand first
     * ([beforeGuesses]): what was typed is a name or begins one, as letters that begin a word
     * of the pack are no typo.
     */
    private fun withNames(
        answer: Answer, typed: String, meant: Meant, isOtherWord: (String) -> Boolean, isOtherSmallWord: (String) -> Boolean,
    ): Answer {
        val rule = meant.rule
        val restore = if (rule.restores) meant else null
        val text = engine.normalized(typed) ?: return withTypedMark(answer, typed, rule, restore, isOtherWord)
        if (typed.length != text.length) return answer
        synchronized(lock) {
            if (table.isLeftAlone(text) || engine.knows(text)) return answer
            val otherWord = isOtherWord(text)
            // A word of the pack with letters restored is that word: its own rule decides about it.
            if (answer.restored && answer.fixes.any { it.isRestore && it.held }) return answer
            val guesses = answer.source == Source.CORRECTED
            val reads = nameReads(text, -1, restore)
            if (reads.isEmpty()) {
                if (otherWord || (answer.source != Source.NONE && !guesses) || mayBegin(text)) return answer
                val begun = namesBeginning(text, restore)
                if (begun.isEmpty()) return answer
                if (!guesses) return Answer(begun, Source.NAME, answer.fixes, answer.unknownTail, answer.rule)
                // The most frequent name leads; the others would push every guess out of a short bar.
                val bar = beforeGuesses(begun.take(1), answer.suggestions, answer.clearFix()?.text, typed) + begun.drop(1)
                return answer.with(bar.distinctBy { it.text }.take(slots))
            }
            val steps = reads.flatMap { engine.nameSteps(it.name, it.rest, typedMark = false) }
            val source = if (answer.source == Source.NONE) Source.NAME else answer.source
            val found = nameFixes(reads, typed, typedMark = false)
            val offered = found.map { it.second }
            val asWritten = if (otherWord) null else nameAsWritten(reads, typed)
            val merged = withNameSteps(answer.suggestions, offered, steps, typed)
            val named = if (otherWord || found.isEmpty() || asWritten != null) {
                // Nothing of the names is a fix. A name as it is written is no typo either.
                val isNoTypo = asWritten != null && !rule.typoBeforeName && !isOtherSmallWord(asWritten.letters)
                answer.with(merged, source, if (isNoTypo) emptyList() else answer.fixes)
            } else {
                Answer(
                    merged, source, offered + answer.fixes, answer.unknownTail, rule,
                    answer.startIsKnown, answer.typedIsWord, answer.typedCount, answer.restored,
                    // A name that is a word of another language in small letters is that word first.
                    offerOnly = answer.offerOnly || isOtherSmallWord(found[0].first.letters), withoutNames = answer,
                )
            }
            if (!guesses) return named
            val ofNames = withNameSteps(emptyList(), offered, steps, typed)
            return named.with(beforeGuesses(ofNames, answer.suggestions, named.clearFix()?.text, typed))
        }
    }

    /** This answer with another bar, and with another source and other fixes where they are given. */
    private fun Answer.with(suggestions: List<Suggestion>, source: Source = this.source, fixes: List<Fix> = this.fixes) =
        Answer(suggestions, source, fixes, unknownTail, rule, startIsKnown, typedIsWord, typedCount, restored, offerOnly, withoutNames, otherLanguage)

    /** The name among [reads] whose form, written with the typed capitals, is the typed text itself; null if none is. */
    private fun nameAsWritten(reads: List<NameRead>, typed: String): Name? =
        reads.firstOrNull { read ->
            engine.nameForm(read.name, read.rest, typedMark = false)?.let { withTypedCapitals(it.written, typed, read.cut) == typed } == true
        }?.name

    /**
     * A bar of guesses at other words with the names before them: [ofNames] in their order, then
     * [guesses] in theirs. The guess the space is going to write ([written]) keeps the first
     * place, so the bar never hides what the space does.
     */
    private fun beforeGuesses(ofNames: List<Suggestion>, guesses: List<Suggestion>, written: String?, typed: String): List<Suggestion> {
        val all = ArrayList<Suggestion>(ofNames.size + guesses.size)
        if (written != null && ofNames.none { it.text == written }) guesses.firstOrNull { it.text == written }?.let(all::add)
        all.addAll(ofNames)
        all.addAll(guesses)
        return all.filter { it.text != typed }.distinctBy { it.text }.take(slots)
    }

    /** The names that begin with [text], read as typed or with letters restored, most frequent first: for the bar. */
    private fun namesBeginning(text: String, restore: Meant?): List<Suggestion> {
        val names = engine.names
        if (restore == null) return names.startingWith(text, slots).map { Suggestion(it.spelling, it.count, 1) }
        val kept = maxOf(restore.keptLetters, 0)
        val starts = ArrayList<String>()
        val built = StringBuilder(text.length)
        fun walk(at: Int) {
            if (at == text.length) {
                starts.add(built.toString())
                return
            }
            val letters = if (at < kept) text[at].toString() else text[at] + restore.restoresOf(text[at])
            for (letter in letters) {
                built.append(letter)
                if (names.begins(built.toString())) walk(at + 1)
                built.setLength(at)
            }
        }
        walk(0)
        return starts.flatMap { names.startingWith(it, slots) }.sortedWith(compareByDescending<Name> { it.count }.thenBy { it.letters })
            .take(slots).map { Suggestion(it.spelling, it.count, 1) }
    }

    /**
     * [answer] for typed text that holds the pack's mark once, with letters before it and letters
     * or nothing behind it: read as a name of the pack, of either kind, the mark, and a chain that
     * is spelled with the mark, or its start ([nameReads]). The bar gets the name's next forms. If
     * the letters behind the mark are a complete chain and the form as it is written differs from
     * the typed text, by a capital or a restored letter, that form is a fix. Any other text is
     * answered as it is without names; no fix ever lacks the typed mark. A typed mark says that
     * the name is meant, so a name that is a word of another language is written all the same.
     *
     * No name is read where the user took the fix for this very text back (its key is left
     * alone, [formKey]), or where the text in small letters, mark and all, is a word of another
     * language ("can't" is not the name "Can").
     */
    private fun withTypedMark(answer: Answer, typed: String, rule: FixRule, restore: Meant?, isOtherWord: (String) -> Boolean): Answer {
        val mark = engine.names.mark ?: return answer
        val at = typed.indexOf(mark)
        if (at < SHORTEST_NAME || typed.indexOf(mark, at + 1) >= 0) return answer
        val before = engine.normalized(typed.substring(0, at)) ?: return answer
        val rest = if (at == typed.length - 1) "" else engine.normalized(typed.substring(at + 1)) ?: return answer
        if (before.length != at || rest.length != typed.length - at - 1) return answer
        // The letters of a tapped form count as they are typed: the mark is one of them.
        val shifted = restore?.let { meant ->
            object : Meant by meant {
                override val keptLetters: Int get() = meant.keptLetters.let { if (it > at) it - 1 else it }
            }
        }
        val reads = nameReads(before + rest, at, shifted)
        if (reads.isEmpty()) return answer
        val key = "$before$mark$rest"
        synchronized(lock) {
            if (table.isLeftAlone(key) || isOtherWord(key)) return answer
            val steps = reads.flatMap { engine.nameSteps(it.name, it.rest, typedMark = true) }
            val fixes = nameFixes(reads, typed, typedMark = true).map { it.second }
            if (fixes.isEmpty()) return Answer(withNameSteps(answer.suggestions, emptyList(), steps, typed), Source.NAME, answer.fixes, rule = rule)
            return Answer(withNameSteps(answer.suggestions, fixes, steps, typed), Source.NAME, fixes + answer.fixes, rule = rule, withoutNames = answer)
        }
    }

    /**
     * The bar with names: [suggestions] as they were, and among them by score the names the typed
     * letters read as ([fixes]) and the next forms of those names ([steps]). What the bar had
     * keeps its order, and at an equal score it goes first.
     *
     * The forms the user wrote [USES_TO_TRUST] times or more stand before all of that, most used
     * first, as the user's own words do in any bar; only the first of [fixes], the name the space
     * is going to write, stays in front of them. Called under [lock].
     */
    private fun withNameSteps(suggestions: List<Suggestion>, fixes: List<Fix>, steps: List<Suggestion>, typed: String): List<Suggestion> {
        val ofNames = ArrayList<Suggestion>(fixes.size + steps.size)
        for (fix in fixes) ofNames.add(Suggestion(fix.text, fix.count, 0))
        ofNames.addAll(steps)
        if (ofNames.isEmpty()) return suggestions
        ofNames.sortWith(compareByDescending<Suggestion> { it.score }.thenBy { it.text })
        val all = ArrayList<Suggestion>(suggestions.size + ofNames.size)
        if (ownForms.isNotEmpty()) {
            val mine = ofNames.mapNotNull { form -> formKey(form.text)?.let { ownForms[it] }?.takeIf { it.count >= USES_TO_TRUST }?.let { form to it.count } }
            if (mine.isNotEmpty()) {
                fixes.firstOrNull()?.let { first -> ofNames.firstOrNull { it.text == first.text }?.let(all::add) }
                mine.sortedByDescending { it.second }.mapTo(all) { it.first }
                ofNames.removeAll(all.toSet())
            }
        }
        var next = 0
        for (suggestion in suggestions) {
            while (next < ofNames.size && ofNames[next].score > suggestion.score) all.add(ofNames[next++])
            all.add(suggestion)
        }
        while (next < ofNames.size) all.add(ofNames[next++])
        return all.filter { it.text != typed }.distinctBy { it.text }.take(slots)
    }

    /**
     * [written], a name form for the typed word [typed], with a capital wherever the typed letter
     * at that place was one. The first [cut] letters are the name; behind them [written] may hold
     * the mark where [typed] has none.
     */
    private fun withTypedCapitals(written: String, typed: String, cut: Int): String {
        val shift = written.length - typed.length
        if (shift !in 0..1 || typed.none(Char::isUpperCase)) return written
        val out = StringBuilder(written)
        for (at in typed.indices) {
            if (!typed[at].isUpperCase()) continue
            val place = if (at < cut) at else at + shift
            out[place] = engine.capital(out[place])
        }
        return out.toString()
    }

    /**
     * The answer for typed letters with digits among them, if the rule of [meant] looks at
     * those ([FixRule.digits]): the words they become when every digit is read as a letter
     * under it. Null if there is nothing to say, as for any text that is not letters alone.
     * Not asked for a word the keyboard's own dictionaries have: such a word is left as it is.
     *
     * The pack's language is asked first, and only where it was before: in a sentence of that
     * language. Where it names no fix that is clear, the rule may also read the digits towards
     * the other languages the keyboard writes ([FixRule.otherLanguageDigits], [otherLanguageReadings]),
     * in any sentence.
     */
    private fun withDigits(
        typed: String, guessStems: Boolean, isOtherWord: (String) -> Boolean, meant: Meant?, otherWordCount: (String) -> Int,
    ): Answer? {
        if (meant == null) return null
        val rule = meant.rule
        val askPack = rule.digits && (guessStems || rule.otherSentences)
        if (!askPack && !rule.otherLanguageDigits) return null
        val text = engine.normalizedWithDigits(typed) ?: return null
        if (text.length < rule.shortest) return null
        synchronized(lock) {
            // A fix for these letters was taken back: the digit was meant.
            if (table.isLeftAlone(text)) return null
            // A word of another language may have a digit ("mp3").
            if (isOtherWord(text)) return null
            val pack = if (askPack) corrected(text, meant, isOtherWord) else null
            if (!rule.otherLanguageDigits || pack?.clearFix() != null) return pack
            val other = otherLanguageReadings(typed, text, meant, isOtherWord, otherWordCount)
            return if (other != null && other.fixes.isNotEmpty()) other else pack ?: other
        }
    }

    /** [text] with [letters] in the places of its digits, and what the taps say for all of them together. */
    private class DigitReading(val text: String, val support: Double)

    /**
     * [typed], letters with digits among them, read towards the other languages the keyboard
     * writes (design 7.17): every digit becomes a letter under it, as far as its tap speaks
     * for that letter ([FixRule.otherLanguageSupport]) and it was touched below its own key
     * ([FixRule.otherLanguageDepth]), and [isOtherWord] says which results are
     * words. The lists answer "is this a word" and are not searched for words nearby, so nothing
     * but the digits changes. Null if no reading is a word.
     *
     * One word is the fix. Of several, the one the taps speak for by the rule's margin; failing
     * that, the one [otherWordCount] puts [FixRule.otherLanguageAhead] points ahead of every
     * other; failing that none, and the answer holds the words to offer and no fix.
     *
     * The letters are lowered without the pack's rules: in the pack's language a capital "I" is
     * "ı", and the word is asked about as its own language writes it.
     *
     * @param packText [typed] as the pack's language lowers it, which [isOtherWord] has denied
     */
    private fun otherLanguageReadings(
        typed: String, packText: String, meant: Meant, isOtherWord: (String) -> Boolean, otherWordCount: (String) -> Int,
    ): Answer? {
        val rule = meant.rule
        val text = typed.lowercase(Locale.ROOT)
        // A letter that lowers to two signs would move every place behind it.
        if (text.length != typed.length || !text.all(Char::isLetterOrDigit)) return null
        val digitsAt = text.indices.filter { text[it].isDigit() }
        if (digitsAt.isEmpty() || digitsAt.size > MOST_DIGITS_READ || digitsAt.first() < meant.keptLetters) return null
        if (text != packText && isOtherWord(text)) return null
        // A digit touched on its own key was meant, whatever the tap says for the letter under it.
        if (digitsAt.any { at -> meant.digitDepth(at, text[at])?.let { it < rule.otherLanguageDepth } == true }) return null
        val letters = digitsAt.map { at ->
            meant.at(at, text[at]).filter { it.change == Change.DIGIT && it.support >= rule.otherLanguageSupport }
                .sortedByDescending { it.support }.take(LETTERS_PER_DIGIT).ifEmpty { return null }
        }
        val readings = ArrayList<DigitReading>()
        val built = text.toCharArray()
        fun walk(digit: Int, support: Double) {
            if (digit == digitsAt.size) {
                readings.add(DigitReading(String(built), support))
                return
            }
            for (guess in letters[digit]) {
                built[digitsAt[digit]] = guess.letter
                walk(digit + 1, support * guess.support)
            }
        }
        walk(0, 1.0)
        // The sort is stable: of two readings the taps speak for alike, the order they were built in stays.
        val words = readings.filter { isOtherWord(it.text) }.sortedByDescending { it.support }
        if (words.isEmpty()) return null
        val fix = when {
            words.size == 1 || words[0].support >= rule.margin * words[1].support -> words[0]
            else -> {
                val counts = words.map { otherWordCount(it.text) }
                val best = counts.indices.maxByOrNull { counts[it] }!!
                words[best].takeIf { counts.indices.all { it == best || counts[best] - counts[it] >= rule.otherLanguageAhead } }
            }
        }
        val ordered = if (fix == null) words else listOf(fix) + words.filter { it !== fix }
        return Answer(
            ordered.take(slots).map { Suggestion(it.text, 1, 0) }, Source.CORRECTED,
            if (fix == null) emptyList() else listOf(Fix(fix.text, 1, fix.support, held = false, changed = digitsAt.size, changes = DIGIT_OF_ANOTHER_LANGUAGE)),
            unknownTail = text.length, rule = rule, otherLanguage = true,
        )
    }

    /** The answer for [text], already normalised, as it is typed. Called under [lock]. */
    private fun plain(text: String, guessStems: Boolean, isOtherWord: (String) -> Boolean, onceWrittenIsStem: Boolean = true): Answer {
        val mine = ownCandidates(text)
        val fromPack = engine.suggest(text)
        val all = ArrayList<Suggestion>(mine.size + fromPack.size)
        all.addAll(mine)
        all.addAll(fromPack)
        var source = if (fromPack.isEmpty()) Source.NONE else Source.PACK
        if (fromPack.size < slots) {
            val learned = learnedSteps(text)
            all.addAll(learned)
            if (source == Source.NONE && learned.isNotEmpty()) source = Source.LEARNED_STEM
        }
        if (source == Source.NONE && guessStems) {
            val guess = guessedSteps(text, isOtherWord, onceWrittenIsStem)
            if (guess != null) {
                all.addAll(guess.first)
                source = if (guess.second) Source.GUESSED_WHOLE else Source.GUESSED_PART
            }
        }
        if (source == Source.NONE && mine.isNotEmpty()) source = Source.OWN_WORD
        // A form of a learned stem is offered once, in the user's spelling: their forms come first, and
        // the stem's form comes in small letters ("Slackte", then no "slackte"). A word of the pack
        // stays beside the user's capital spelling of it: "Deniz" the name and "deniz" the sea.
        return Answer(
            all.filter { engine.normalized(it.text) != text }
                .distinctBy { suggestion -> engine.normalized(suggestion.text)?.takeUnless(engine::knows) ?: suggestion.text }
                .take(slots),
            source,
        )
    }

    /**
     * True if [text] is a word as it is typed: in the pack, a form of a learned stem, a word
     * the user wrote often enough, a word of another language, or such a word with a suffix chain.
     *
     * @param bySpellingToo false to leave out the last: a word of another language that nobody
     *     has taught as a stem, read with a suffix chain by its spelling alone
     * @param otherWordToo false to leave out a word of another language as well
     */
    private fun isKnownAsTyped(
        text: String, isOtherWord: (String) -> Boolean, bySpellingToo: Boolean = true, otherWordToo: Boolean = true,
    ): Boolean =
        engine.knows(text) || stemReading(text) != null || (own[text]?.count ?: 0) >= USES_TO_TRUST ||
            (otherWordToo && isOtherWord(text)) ||
            (bySpellingToo && guessedReading(text, isOtherWord, onceWrittenIsStem = false) != null)

    /**
     * [text] with letters changed into what they may have been [meant] as, as many as the rule
     * of [meant] allows, ranked by how common each version is and how well the evidence speaks
     * for its changed letters; null if no version begins anything known. A version is not read
     * as a stem of another language: correcting words of other languages is their dictionaries'
     * job. A digit in [text] is never kept: it was meant as a letter, or there is no version.
     *
     * Under a rule that restores, a letter the keyboard lacks may stand for its plain letter
     * beside the changes ([Meant.restoresOf]): that is no mistake, so it costs nothing, lowers no
     * support and is not counted among the letters that may be wrong. A version with restored
     * letters and no other change is a reading ([readings]) and is not found here.
     */
    private fun corrected(text: String, meant: Meant, isOtherWord: (String) -> Boolean, isOtherSmallWord: (String) -> Boolean = isOtherWord): Answer? {
        val rule = meant.rule
        // By their letters: with a letter dropped, two ways may lead to the same version.
        val found = HashMap<String, Version>()
        val mostWrong = rule.mostWrong(text.length)
        val kept = meant.keptLetters
        val restores = rule.restores
        val withNames = namesInTypos(rule)
        // One letter may be dropped or added, from a length on and outside a tapped form.
        val lengthMayChange = text.length >= rule.lengthChangeFrom
        val mayDrop = lengthMayChange && (rule.extraSupport > 0.0 || rule.extraNearSupport > 0.0)
        val mayAdd = lengthMayChange && rule.missingSupport > 0.0
        // The version as far as it is built.
        val built = StringBuilder(text.length + 1)

        /** True if the typed letter at [at] repeats the letter before or after it, or is a key next to that letter's. */
        fun isBesideItsLike(at: Int): Boolean {
            val letter = text[at]
            for (beside in intArrayOf(at - 1, at + 1)) {
                val other = text.getOrNull(beside) ?: continue
                if (other == letter) return true
                if (meant.at(beside, other).any { it.letter == letter && it.change == Change.NEIGHBOUR }) return true
            }
            return false
        }

        // Goes through the typed letters in order. A start with which nothing known begins is
        // given up at once, so that two changed letters do not cost the square of one.
        // [kinds]: the kinds of the changes so far, one bit for each [Change].
        fun walk(at: Int, wrong: Int, support: Double, kinds: Int) {
            if (at == text.length) {
                if (wrong == 0) return
                val version = built.toString()
                val before = found[version]
                if (before != null && before.support >= support) return
                val answer = before?.answer ?: plain(version, false, isOtherWord)
                val wordWeight = wordWeightOf(version)
                val name = if (withNames) nameFormOf(version, isOtherWord, isOtherSmallWord) else null
                if (name != null) {
                    val changes = CHANGES.filterTo(EnumSet.of(Change.NAME)) { kinds and (1 shl it.ordinal) != 0 }
                    found[version] = Version(version, name.written, name.count, answer, support, wrong, changes, isName = true)
                } else if (answer.source != Source.NONE || wordWeight > 0) {
                    val changes = CHANGES.filterTo(EnumSet.noneOf(Change::class.java)) { kinds and (1 shl it.ordinal) != 0 }
                    found[version] = Version(version, spelled(version), wordWeight, answer, support, wrong, changes)
                }
                return
            }
            val typedLetter = text[at]
            val length = built.length

            /** Goes on with [letter] as the next letter of the version, if something known begins like that. */
            fun with(letter: Char, next: Int, wrong: Int, support: Double, kinds: Int) {
                built.append(letter)
                if (mayBegin(built.toString(), withNames)) walk(next, wrong, support, kinds)
                built.setLength(length)
            }
            if (!typedLetter.isDigit()) with(typedLetter, at + 1, wrong, support, kinds)
            if (restores && at >= kept) {
                for (letter in meant.restoresOf(typedLetter)) with(letter, at + 1, wrong, support, kinds or (1 shl Change.RESTORED.ordinal))
            }
            if (wrong == mostWrong) return
            for (guess in meant.at(at, typedLetter)) {
                // Never nothing: a word the evidence hardly speaks for is still offered in the bar.
                val together = support * maxOf(guess.support, LEAST_SUPPORT)
                val both = kinds or (1 shl guess.change.ordinal)
                with(guess.letter, at + 1, wrong + 1, together, both)
                // The key that was meant is also the only key for the letters it is restored to.
                if (restores && at >= kept) {
                    for (letter in meant.restoresOf(guess.letter)) with(letter, at + 1, wrong + 1, together, both or (1 shl Change.RESTORED.ordinal))
                }
            }
            if (kinds and LENGTH_CHANGES != 0 || at < kept) return
            // A digit is never dropped as a letter too many: its tap speaks for a letter, or it was meant.
            if (mayDrop && !text[at].isDigit()) {
                val number = if (isBesideItsLike(at)) rule.extraNearSupport else rule.extraSupport
                if (number > 0.0) walk(at + 1, wrong + 1, support * minOf(1.0, number), kinds or (1 shl Change.DROPPED.ordinal))
            }
            if (mayAdd) {
                // The typed letter stays where it is: the added one stands before it.
                val together = support * minOf(1.0, rule.missingSupport)
                for (letter in lettersThatGoOn(built.toString())) with(letter, at, wrong + 1, together, kinds or (1 shl Change.ADDED.ordinal))
            }
        }
        walk(0, 0, 1.0, 0)
        if (found.isEmpty()) return null
        val versions = ArrayList(found.values)
        versions.sortWith(compareByDescending<Version> { it.weight }.thenBy { it.text })
        val best = versions[0]
        val all = ArrayList<Suggestion>()
        if (best.isWord) all.add(Suggestion(best.shown, best.wordWeight, 0))
        all.addAll(best.answer.suggestions)
        var others = versions.drop(1)
        val second = others.firstOrNull()
        if (second != null && second.weight * rule.margin > best.weight) {
            // Not clearly behind: it shows in the bar, not only in the list behind it.
            second.top()?.let { all.add(minOf(2, all.size), it) }
            others = others.drop(1)
        }
        for (version in others) version.top()?.let(all::add)
        val fixes = versions.filter { it.isWord }
            .map { Fix(it.shown, it.wordWeight, it.support, it.isName || engine.wordCount(it.text) > 0, it.changed, it.changes) }
            .sortedWith(compareByDescending<Fix> { it.score }.thenBy { it.text })
        return Answer(
            all.filter { engine.normalized(it.text) != text }.distinctBy { it.text }.take(slots), Source.CORRECTED, fixes,
            unknownTail = text.length - engine.knownStart(text), rule = rule,
        )
    }

    /**
     * [text] with letters the keyboard lacks restored ([Meant.restoresOf]): every way of reading
     * a typed letter as itself or as such a letter that is a word or begins something known, at
     * least one letter restored. The letters of a tapped form stay. A start with which nothing
     * known begins is given up at once, so a long word costs little. No letter is taken for a
     * mistake here: that is [corrected]'s part. Called under [lock].
     *
     * @param wordsOnly true to leave out the readings that are no complete word, and the answers
     */
    private fun readings(text: String, meant: Meant, isOtherWord: (String) -> Boolean, wordsOnly: Boolean = false): List<Version> {
        val kept = maxOf(meant.keptLetters, 0)
        if ((kept until text.length).none { meant.restoresOf(text[it]).isNotEmpty() }) return emptyList()
        val found = ArrayList<Version>()
        val built = StringBuilder(text.length)
        fun walk(at: Int, restored: Int) {
            if (at == text.length) {
                if (restored == 0) return
                val version = built.toString()
                val wordWeight = wordWeightOf(version)
                if (wordsOnly && wordWeight == 0L) return
                val answer = if (wordsOnly) NOTHING else plain(version, false, isOtherWord)
                if (answer.source != Source.NONE || wordWeight > 0) {
                    found.add(Version(version, spelled(version), wordWeight, answer, 1.0, 0, RESTORED_ONLY))
                }
                return
            }
            val typedLetter = text[at]
            val length = built.length
            fun with(letter: Char, restored: Int) {
                built.append(letter)
                if (mayBegin(built.toString())) walk(at + 1, restored)
                built.setLength(length)
            }
            with(typedLetter, restored)
            if (at >= kept) for (letter in meant.restoresOf(typedLetter)) with(letter, restored + 1)
        }
        walk(0, 0)
        return found
    }

    /**
     * The answer for typed letters that have [readings]. The bar continues the typed letters and
     * every reading, each list in its own order and the lists by score, a reading that is a word
     * leading its list; the user's own words come first, as in [plain], and steps that are only
     * guessed for the typed letters by their spelling come last. The fixes are the readings
     * that are complete words, and with them [wrongKey], the words with one wrong key
     * ([oneWrongKey]), best score first ([Answer.restored]).
     *
     * What the user's table holds for the plain letters does not speak against a reading: until
     * letters were restored every such word was learned as it was typed. So the table's count of
     * the typed word is left out, and an own form of the typed letters that the space would
     * itself restore is not offered.
     */
    private fun withReadings(
        plain: Answer, text: String, readings: List<Version>, wrongKey: List<Fix>, meant: Meant, isOtherWord: (String) -> Boolean,
        packSentence: Boolean,
    ): Answer {
        val restores = readings.filter { it.isWord }
            .map { Fix(it.shown, it.wordWeight, 1.0, engine.wordCount(it.text) > 0, changed = 0, changes = RESTORED_ONLY) }
            .sortedWith(compareByDescending<Fix> { it.count }.thenBy { it.text })
        // A restored word counts by how often it is written, a word with a wrong key by that times what its tap says.
        val fixes = if (wrongKey.isEmpty()) restores else (restores + wrongKey).sortedWith(compareByDescending<Fix> { it.score }.thenBy { it.text })
        // Only what the pack does not count can have been learned from plain typing.
        fun learnedPlain(suggestion: Suggestion): Boolean {
            val word = engine.normalized(suggestion.text) ?: return false
            return engine.wordCount(word) == 0L && spaceRestores(word, meant, isOtherWord, packSentence)
        }
        val mine = ArrayList<Suggestion>()
        val typedOwn = ownCandidates(text)
        typedOwn.filterNotTo(mine, ::learnedPlain)
        val lists = ArrayList<List<Suggestion>>(readings.size + 1)
        val typedOwnTexts = typedOwn.mapTo(HashSet()) { it.text }
        val ofTyped = plain.suggestions.filter { it.text !in typedOwnTexts && !learnedPlain(it) }
        // Steps guessed for a stem by its spelling are scored by how often a step is taken at all,
        // not by how often a word is written: they come after every form of a reading.
        val guessed = plain.source == Source.GUESSED_WHOLE || plain.source == Source.GUESSED_PART
        if (!guessed) lists.add(ofTyped)
        for (reading in readings) {
            val own = ownCandidates(reading.text)
            mine.addAll(own)
            val ownTexts = own.mapTo(HashSet()) { it.text }
            val list = ArrayList<Suggestion>(reading.answer.suggestions.size + 1)
            if (reading.isWord) list.add(Suggestion(reading.shown, reading.wordWeight, 0))
            reading.answer.suggestions.filterTo(list) { it.text !in ownTexts }
            lists.add(list)
        }
        mine.sortByDescending { it.score }
        val all = ArrayList<Suggestion>(mine.distinctBy { it.text }.take(OWN_SLOTS))
        // Each list keeps its order; of the lists' next entries the one with the highest score goes first.
        val next = IntArray(lists.size)
        while (all.size < 2 * slots + OWN_SLOTS) {
            var best = -1
            for (i in lists.indices) {
                val head = lists[i].getOrNull(next[i]) ?: continue
                if (best < 0 || head.score > lists[best][next[best]].score) best = i
            }
            if (best < 0) break
            all.add(lists[best][next[best]++])
        }
        if (guessed) all.addAll(ofTyped)
        return Answer(
            all.filter { engine.normalized(it.text) != text }.distinctBy { it.text }.take(slots),
            // A word of the pack with nothing longer to offer still begins something of the pack: itself.
            if (plain.source == Source.PACK || engine.begins(text)) Source.PACK else Source.RESTORED,
            fixes, rule = meant.rule, typedCount = engine.wordCount(text), restored = true,
            offerOnly = staysAsOtherWord(text, restores.firstOrNull()?.text, meant.rule, isOtherWord, packSentence),
        )
    }

    /**
     * True if [text] is a word of another language that keeps the space from restoring it:
     * outside a sentence of the pack's language, unless [best], the most written reading, is
     * counted [FixRule.restoreOtherFrom] times in the pack. The user's own count of a word says
     * nothing here: it is the pack that knows how common a word is.
     */
    private fun staysAsOtherWord(text: String, best: String?, rule: FixRule, isOtherWord: (String) -> Boolean, packSentence: Boolean): Boolean {
        if (packSentence || !isOtherWord(text)) return false
        val normal = best?.let(engine::normalized) ?: return true
        return engine.wordCount(normal) < rule.restoreOtherFrom
    }

    /** True if the space would write [text], already normalised, with letters restored: as [Answer.clearFix] decides for [withReadings]. */
    private fun spaceRestores(text: String, meant: Meant, isOtherWord: (String) -> Boolean, packSentence: Boolean): Boolean {
        if (table.isLeftAlone(text)) return false
        val words = readings(text, meant, isOtherWord, wordsOnly = true).sortedWith(compareByDescending<Version> { it.wordWeight }.thenBy { it.shown })
        val first = words.firstOrNull() ?: return false
        if (staysAsOtherWord(text, first.text, meant.rule, isOtherWord, packSentence)) return false
        return restoreIsClear(first.wordWeight, maxOf(words.getOrNull(1)?.wordWeight ?: 0L, engine.wordCount(text)), meant.rule)
    }

    /**
     * [plain], the answer for typed letters that begin something known but are not a word, with
     * the complete words they become when one letter is changed. The evidence must speak for the
     * change by itself ([START_SEARCH_SUPPORT] to be looked at, [FixRule.startSupport] for the
     * space to write it): the user may simply not be done with the word.
     */
    private fun withStartFixes(
        plain: Answer, text: String, meant: Meant, isOtherWord: (String) -> Boolean, packSentence: Boolean, isOtherSmallWord: (String) -> Boolean,
    ): Answer {
        val rule = meant.rule
        if (rule.startSupport == Double.POSITIVE_INFINITY) return plain
        if (rule.restores) {
            // On a keyboard that lacks letters the changed key may also stand for a letter it is restored to.
            val found = oneWrongKey(text, meant, isOtherWord, packSentence, isOtherSmallWord)
            return if (found.isEmpty()) plain else Answer(plain.suggestions, plain.source, found, rule = rule, startIsKnown = true)
        }
        val withNames = namesInTypos(rule)
        var fixes: ArrayList<Fix>? = null
        val letters = text.toCharArray()
        for (at in letters.indices) {
            val typedLetter = letters[at]
            for (guess in meant.at(at, typedLetter)) {
                // Only what a tap speaks for: a fixed number says nothing about this very word.
                if (guess.change != Change.NEIGHBOUR || guess.support < START_SEARCH_SUPPORT) continue
                letters[at] = guess.letter
                val version = String(letters)
                val name = if (withNames) nameFormOf(version, isOtherWord, isOtherSmallWord) else null
                val wordWeight = name?.count ?: wordWeightOf(version)
                if (wordWeight > 0) {
                    val found = fixes ?: ArrayList<Fix>().also { fixes = it }
                    found.add(
                        if (name != null) Fix(name.written, name.count, guess.support, held = true, changes = EnumSet.of(guess.change, Change.NAME))
                        else Fix(spelled(version), wordWeight, guess.support, engine.wordCount(version) > 0, changes = setOf(guess.change)),
                    )
                }
            }
            letters[at] = typedLetter
        }
        val found = fixes ?: return plain
        // Asked last: it costs lookups in other dictionaries, and most starts have no candidate.
        // A reading as an untaught word of another language with a suffix chain ("feldi" as
        // Swedish "fel" with "-di") does not count here: the letters begin a word of the pack
        // and the tap speaks for a complete one, which explains them better than a guess by
        // spelling. With three-letter words of other languages everywhere, that guess would
        // leave hardly any such typo to fix.
        // In a sentence of the pack's language a whole word of another language yields too.
        if (isKnownAsTyped(text, isOtherWord, bySpellingToo = false, otherWordToo = !packSentence)) return plain
        found.sortWith(compareByDescending<Fix> { it.score }.thenBy { it.text })
        return Answer(plain.suggestions, plain.source, found, rule = rule, startIsKnown = true)
    }

    /**
     * On a keyboard that lacks letters: the complete words [text] becomes when exactly one letter
     * is read as the neighbouring key its tap speaks for ([START_SEARCH_SUPPORT], as in
     * [withStartFixes]), that key's letter as it is or as a letter it is restored to
     * ([Meant.restoresOf]), and every other letter as typed or restored; best score first. The
     * letters of a tapped form stay. A start with which nothing known begins is given up at
     * once. Empty if no tap speaks for another key, or if the typed letters are known as typed,
     * as [withStartFixes] has it. Called under [lock].
     */
    private fun oneWrongKey(
        text: String, meant: Meant, isOtherWord: (String) -> Boolean, packSentence: Boolean, isOtherSmallWord: (String) -> Boolean,
    ): List<Fix> {
        val kept = maxOf(meant.keptLetters, 0)
        var speaks = false
        val guesses = Array(text.length) { at ->
            if (at < kept) {
                emptyList()
            } else {
                meant.at(at, text[at]).filter { it.change == Change.NEIGHBOUR && it.support >= START_SEARCH_SUPPORT }.also { if (it.isNotEmpty()) speaks = true }
            }
        }
        if (!speaks) return emptyList()
        // By their letters: two keys may lead to the same word.
        val found = HashMap<String, Fix>()
        val built = StringBuilder(text.length)
        val withNames = namesInTypos(meant.rule)
        // [support]: what the tap says for the one wrong key so far; below 0 if no key was changed yet.
        fun walk(at: Int, support: Double, restored: Boolean) {
            if (at == text.length) {
                if (support < 0) return
                val version = built.toString()
                val name = if (withNames) nameFormOf(version, isOtherWord, isOtherSmallWord) else null
                val wordWeight = name?.count ?: wordWeightOf(version)
                if (wordWeight == 0L) return
                val before = found[version]
                if (before != null && before.support >= support) return
                val changes = if (restored) WRONG_KEY_AND_RESTORED else WRONG_KEY_ONLY
                found[version] = if (name != null) {
                    Fix(name.written, name.count, support, held = true, changes = EnumSet.copyOf(changes).also { it.add(Change.NAME) })
                } else {
                    Fix(spelled(version), wordWeight, support, engine.wordCount(version) > 0, changes = changes)
                }
                return
            }
            val typedLetter = text[at]
            val length = built.length
            fun with(letter: Char, support: Double, restored: Boolean) {
                built.append(letter)
                if (mayBegin(built.toString(), withNames)) walk(at + 1, support, restored)
                built.setLength(length)
            }
            with(typedLetter, support, restored)
            if (at < kept) return
            for (letter in meant.restoresOf(typedLetter)) with(letter, support, true)
            if (support >= 0) return
            for (guess in guesses[at]) {
                with(guess.letter, guess.support, restored)
                for (letter in meant.restoresOf(guess.letter)) with(letter, guess.support, true)
            }
        }
        walk(0, -1.0, false)
        if (found.isEmpty()) return emptyList()
        // Asked last, as in [withStartFixes]: it costs lookups in other dictionaries.
        if (isKnownAsTyped(text, isOtherWord, bySpellingToo = false, otherWordToo = !packSentence)) return emptyList()
        return found.values.sortedWith(compareByDescending<Fix> { it.score }.thenBy { it.text })
    }

    /**
     * [plain], the answer for typed letters that are a word of the pack, with the words of the
     * pack they become when one letter is changed and that are written [FixRule.wordTimes] as
     * often: by a neighbouring key the tap speaks for, or by the letter's partner. Not for a
     * word the user took a fix back for, wrote twice, or that is a word of another language
     * outside a sentence of the pack's language.
     */
    private fun withWordFixes(
        plain: Answer, text: String, typedCount: Long, meant: Meant, isOtherWord: (String) -> Boolean, packSentence: Boolean,
        isOtherSmallWord: (String) -> Boolean,
    ): Answer {
        val rule = meant.rule
        if (table.isLeftAlone(text) || (own[text]?.count ?: 0) >= USES_TO_TRUST) return plain
        val atLeast = rule.wordTimes * typedCount
        val withNames = namesInTypos(rule)
        var fixes: ArrayList<Fix>? = null
        val letters = text.toCharArray()
        for (at in letters.indices) {
            val typedLetter = letters[at]
            for (guess in meant.at(at, typedLetter)) {
                val tapSpeaks = guess.change == Change.NEIGHBOUR && guess.support >= START_SEARCH_SUPPORT
                if (!tapSpeaks && guess.change != Change.MIX_UP) continue
                letters[at] = guess.letter
                val version = String(letters)
                val count = engine.wordCount(version)
                if (count > 0 && count >= atLeast) {
                    val found = fixes ?: ArrayList<Fix>().also { fixes = it }
                    found.add(Fix(spelled(version), count, guess.support, held = true, changes = setOf(guess.change)))
                } else if (count == 0L && withNames) {
                    val name = nameFormOf(version, isOtherWord, isOtherSmallWord)?.takeIf { it.count >= atLeast } ?: continue
                    val found = fixes ?: ArrayList<Fix>().also { fixes = it }
                    found.add(Fix(name.written, name.count, guess.support, held = true, changes = EnumSet.of(guess.change, Change.NAME)))
                }
            }
            letters[at] = typedLetter
        }
        val found = fixes ?: return plain
        // Asked last: it costs lookups in other dictionaries, and most words have no candidate.
        if (!packSentence && isOtherWord(text)) return plain
        found.sortWith(compareByDescending<Fix> { it.score }.thenBy { it.text })
        return Answer(plain.suggestions, plain.source, found, rule = rule, typedIsWord = true, typedCount = typedCount)
    }

    /**
     * True if something [corrected] accepts may begin with [start]: a word of the pack, a word
     * the user wrote, or a learned stem with or without letters after it. Called under [lock].
     */
    private fun mayBegin(start: String, withNames: Boolean = false): Boolean =
        engine.begins(start) || own.ceilingKey(start)?.startsWith(start) == true || table.hasStemStarting(start) || continuesLearnedStem(start) ||
            (withNames && nameMayBegin(start))

    /** True if the forms of names are candidates where a wrong key is looked for ([FixRule.namesInTypos]). */
    private fun namesInTypos(rule: FixRule): Boolean = rule.names && rule.namesInTypos && engine.names.size > 0

    /**
     * True if a name of the pack that is read from joined letters begins with [start], or [start]
     * is such a name followed by letters with which a chain of its class begins.
     */
    private fun nameMayBegin(start: String): Boolean {
        val names = engine.names
        if (names.begins(start)) return true
        for (cut in start.length - 1 downTo SHORTEST_NAME) {
            val name = names.find(start.substring(0, cut)) ?: continue
            if (engine.nameChainBegins(name, start.substring(cut), typedMark = false)) return true
        }
        return false
    }

    /**
     * [version], letters that are no word of the pack, as a name of the pack alone or with a
     * complete chain, read from joined letters; of several the most frequent. Null if it is a
     * word of the pack or no name. For the searches that change a letter ([FixRule.namesInTypos]).
     * What holds a name back where the letters are typed like that ([withNames]) holds it back
     * here: letters the user left alone or that are a word of another language, and a name that
     * is such a word in small letters.
     */
    private fun nameFormOf(version: String, isOtherWord: (String) -> Boolean, isOtherSmallWord: (String) -> Boolean): SuffixEngine.NameForm? {
        if (engine.wordCount(version) > 0) return null
        val names = engine.names
        var best: SuffixEngine.NameForm? = null
        for (cut in version.length downTo SHORTEST_NAME) {
            val name = names.find(version.substring(0, cut)) ?: continue
            val form = engine.nameForm(name, version.substring(cut), typedMark = false) ?: continue
            if ((best == null || form.count > best.count) && !isOtherSmallWord(name.letters)) best = form
        }
        if (best != null && (table.isLeftAlone(version) || isOtherWord(version))) return null
        return best
    }

    /**
     * The letters with which something [corrected] accepts goes on after [start], as [mayBegin]
     * says: for a letter that may have been left out. Called under [lock].
     */
    private fun lettersThatGoOn(start: String): Collection<Char> {
        val letters = TreeSet<Char>()
        engine.lettersAfter(start).forEach(letters::add)
        lettersAfter(own.navigableKeySet(), start, letters)
        if (table.hasStems) {
            lettersAfter(table.stems, start, letters)
            // Behind a learned stem: the letters its suffixes are written with.
            for (letter in engine.alphabet) if (letter !in letters && continuesLearnedStem(start + letter)) letters.add(letter)
        }
        return letters
    }

    /** Adds to [letters] every letter with which a word of [words] goes on after [start]. */
    private fun lettersAfter(words: NavigableSet<String>, start: String, letters: MutableSet<Char>) {
        var word = words.ceiling(start)
        while (word != null && word.startsWith(start)) {
            if (word.length == start.length) {
                word = words.higher(word)
                continue
            }
            val next = word[start.length]
            letters.add(next)
            if (next == Char.MAX_VALUE) return
            word = words.ceiling(start + (next + 1))
        }
    }

    /** True if [start] is a learned stem followed by letters with which a suffix chain of its class begins. */
    private fun continuesLearnedStem(start: String): Boolean {
        if (!table.hasStems) return false
        for (cut in start.length downTo SHORTEST_STEM) {
            val stem = start.substring(0, cut)
            val harmony = harmonyOf(stem)
            if (harmony >= 0 && engine.stemChainBegins(stem, start.substring(cut), harmony)) return true
        }
        return false
    }

    /** [text], already normalised, as the user writes it: with the user's capital ("Figma"), else as it is. */
    private fun spelled(text: String): String = own[text]?.let { capitalOf(text, it) } ?: text

    /**
     * How often [text] is written as a whole word: its count in the pack, else the user's count
     * once trusted, else 1 for a form of a learned stem; 0 if it is not a complete word.
     */
    private fun wordWeightOf(text: String): Long {
        val inPack = engine.wordCount(text)
        if (inPack > 0) return inPack
        val uses = own[text]?.count ?: 0
        if (uses >= USES_TO_TRUST) return uses.toLong()
        return if (stemReading(text) != null) 1L else 0L
    }

    /** True if [word] is a complete word of the pack, or a learned stem with a complete suffix chain. */
    fun knows(word: String): Boolean {
        val text = engine.normalized(word) ?: return false
        synchronized(lock) { return engine.formsThrough(text).isNotEmpty() || stemReading(text) != null }
    }

    /**
     * Share of occurrences in which the word ends at [form]: the pack's share, moved by how this
     * user ended or continued the word, and by every automatic space the user took back.
     * With [guessStems], a word from elsewhere with a complete suffix chain counts as well,
     * although nobody has taught its stem yet ("pushladım" tapped for the first time).
     */
    fun endShare(form: String, guessStems: Boolean = false, isOtherWord: (String) -> Boolean = { false }): Double {
        val text = tableKey(form) ?: return 0.0
        val withMark = engine.normalized(form) == null // a name's form with the mark: no word of the pack, no stem's
        synchronized(lock) {
            val general = if (!withMark && engine.formsThrough(text).isNotEmpty()) {
                engine.endShare(text)
            } else {
                val learned = if (withMark) null else stemReading(text)
                // A name's form as the rule writes it ("Ankara'da", "Ankara"), unless the user taught the letters as a stem.
                val asName = if (learned == null) readAsName(form) else null
                if (asName != null) {
                    engine.nameEndShare(asName.name, asName.rest, asName.typedMark)
                } else {
                    val reading = learned ?: (if (guessStems && !withMark) guessedReading(text, isOtherWord) else null)
                    if (reading == null) {
                        // A word that cannot be taken apart ("figma"): only the user's own use says
                        // anything, and nothing can be built on it.
                        val uses = own[text]?.count ?: return 0.0
                        return uses.toDouble() / (uses + table.continuedAfterSpace(text))
                    }
                    engine.stemEndShare(reading.stem, reading.rest, reading.harmony)
                }
            }
            val ended = (if (withMark) ownForms[text] else own[text])?.count ?: 0
            val through = maxOf(passes[text] ?: 0, ended)
            return (general * PRIOR_WEIGHT + ended) / (PRIOR_WEIGHT + through + table.continuedAfterSpace(text))
        }
    }

    /**
     * True if [word] should not be "corrected" into something else: the user wrote it before,
     * or it is a stem from elsewhere with a complete suffix chain.
     *
     * With a [meant] whose rule restores, a word that the space would write with letters restored
     * ([suggest], with the same [packSentence]) is not kept: neither one the user wrote before nor
     * one read as a word of another language with a suffix chain. A word whose restore was taken
     * back is always kept; a word that was left alone and has no letter to restore is kept or not
     * as without a [meant].
     *
     * With a [meant] whose rule reads names, a word that was left alone and reads as a name of the
     * pack, alone or with a complete chain, is kept: its fix, the capital and the mark, was taken
     * back. Text with the mark that reads so is kept whether or not anything was taken back: the
     * keyboard's own corrector must not write another form of the name over it (design 7.29).
     */
    fun keepsAsTyped(
        word: String, guessStems: Boolean, isOtherWord: (String) -> Boolean, meant: Meant? = null, packSentence: Boolean = false,
    ): Boolean {
        val names = meant != null && meant.rule.names && engine.names.size > 0
        val text = engine.normalized(word)
        if (text == null) {
            // Text with the mark that reads as a name of the pack with a complete chain: the typist wrote the mark,
            // so no letter of it is anybody's guess (design 7.29). The capital alone is the engine's own fix.
            return names && formKey(word) != null
        }
        synchronized(lock) {
            if (names && table.isLeftAlone(text)) {
                val reads = nameReads(text, -1, meant?.takeIf { it.rule.restores })
                if (reads.any { engine.nameForm(it.name, it.rest, typedMark = false) != null }) return true
            }
            if (meant != null && meant.rule.restores) {
                // Only a word the keyboard could restore: for any other, the mark says what it says today.
                if (table.isLeftAlone(text) && (meant.keptLetters.coerceAtLeast(0) until text.length).any { meant.restoresOf(text[it]).isNotEmpty() }) return true
                val answer = suggestWithoutNames(word, guessStems, isOtherWord, meant, packSentence, inDictionary = false)
                // Only for a restore: a fix for a wrong key leaves the word to what is said below, as on any keyboard.
                if (answer.restored && answer.clearFix() != null && answer.fixes[0].isRestore) return false
            }
            val written = own[text]
            if (written != null && written.count >= USES_TO_TRUST) {
                // "ankara" may still be corrected to the "Ankara" the user writes.
                return word.any(Char::isUpperCase) || capitalOf(text, written) == null
            }
            if (stemReading(text) != null) return true
            return guessStems && engine.formsThrough(text).isEmpty() && guessedReading(text, isOtherWord) != null
        }
    }

    /**
     * True if [word] is kept as typed ([keepsAsTyped], asked the same way) for one reason alone: it
     * begins with a word of another language's list ([isOtherWord]) and a complete chain follows
     * ("feldi": Swedish "fel" and "-di"). A reading by spelling, which nobody taught: a stem the
     * user wrote or taught keeps the word without any list, and then this is false.
     */
    fun keepsBySpellingAlone(
        word: String, guessStems: Boolean, isOtherWord: (String) -> Boolean, meant: Meant? = null, packSentence: Boolean = false,
    ): Boolean = keepsAsTyped(word, guessStems, isOtherWord, meant, packSentence) && !keepsAsTyped(word, guessStems, { false }, meant, packSentence)

    /**
     * True if [word] is what the rule writes for a name of the pack: a name's spelling alone, or a
     * name with a complete chain, with the mark where the chain takes it and without it where it
     * does not ("Ankara", "Ankara'ya", "Ahmetler", "Can'ın"). The capital of the spelling is
     * required, further capitals are allowed ("ANKARA'YA"). False for "ankara", "Ankaraya" and
     * "Ankara'lar", for a name that is read only behind a typed mark when it stands alone, and on
     * a pack without names.
     */
    fun isNameForm(word: String): Boolean = readAsName(word) != null

    /** A name with the chain behind it, and whether the chain is read as behind a typed mark. */
    private class NameReading(val name: Name, val rest: String, val typedMark: Boolean)

    /** [word] as the name and chain it is the written form of, by the rules of [isNameForm]; null if it is none. */
    private fun readAsName(word: String): NameReading? {
        val names = engine.names
        if (names.size == 0) return null
        fun isWrittenAs(written: String): Boolean =
            word.length == written.length && word.indices.all { word[it] == written[it] || word[it] == engine.capital(written[it]) }
        val mark = names.mark
        val at = if (mark == null) -1 else word.indexOf(mark)
        if (at >= 0) {
            if (at == word.length - 1) return null
            val before = engine.normalized(word.substring(0, at)) ?: return null
            val rest = engine.normalized(word.substring(at + 1)) ?: return null
            val name = names.find(before) ?: return null
            return if (engine.nameForm(name, rest, typedMark = true)?.let { isWrittenAs(it.written) } == true) NameReading(name, rest, true) else null
        }
        val text = engine.normalized(word) ?: return null
        for (cut in text.length downTo SHORTEST_NAME) {
            val name = names.find(text.substring(0, cut)) ?: continue
            val rest = text.substring(cut)
            if (engine.nameForm(name, rest, typedMark = false)?.let { isWrittenAs(it.written) } == true) return NameReading(name, rest, false)
        }
        return null
    }

    /** The user's most used words, as the user writes them, most used first. */
    fun topWords(count: Int): List<String> {
        synchronized(lock) {
            val top = topWords ?: own.values.filter { it.count >= USES_TO_TRUST }
                .sortedWith(compareByDescending<Own> { it.count }.thenBy { it.written })
                .take(TOP_WORDS).map { it.written }.also { topWords = it }
            return top.take(count)
        }
    }

    // ---- learning ----------------------------------------------------------------------------

    /**
     * The user wrote [word]. Words with anything but letters and single letters are ignored,
     * except a name's form with the mark as the engine itself reads it ("Ankara'da", [formKey]):
     * that is counted as the user's form of the name, teaches no stem and is not one of
     * [topWords].
     *
     * @param inPackLanguage true when the sentence is in the pack's language; only then does a
     *     word from elsewhere followed by a suffix chain teach a new stem
     */
    fun learn(word: String, inPackLanguage: Boolean, isOtherWord: (String) -> Boolean) {
        val text = engine.normalized(word)
        val key = text ?: formKey(word) ?: return
        if (key.length < SHORTEST_WORD) return
        synchronized(lock) {
            // Room is made before the new word comes in, so that it is not the one to go.
            if (table.wordCount >= MOST_WORDS) {
                table.trimTo(MOST_WORDS * 3 / 4)
                recent.clear() // a trimmed word must not be taken back a second time
                rebuildIndex()
            }
            if (text != null && engine.formsThrough(text).isEmpty()) noteStem(text, inPackLanguage, isOtherWord)
            table.add(word, 1)
            indexUnder(word, key, 1)
            val now = clock()
            recent.addLast(Recent(word, key, now))
            while (recent.size > RECENT_WORDS || now - recent.first().at > UNLEARN_MILLIS) recent.removeFirst()
            changed()
        }
    }

    /**
     * The user deleted [word] again. Only a word learned in the last minute is taken back, so
     * that editing old text does not eat what was learned.
     */
    fun unlearn(word: String) {
        val text = tableKey(word) ?: return
        synchronized(lock) {
            val now = clock()
            val entry = recent.lastOrNull { it.normal == text && now - it.at <= UNLEARN_MILLIS } ?: return
            recent.remove(entry)
            table.add(entry.word, -1)
            indexUnder(entry.word, text, -1)
            changed()
        }
    }

    /**
     * The user removed [word] from the bar: every use of it is forgotten, in every
     * capitalisation, so it has to be written twice again to come back. If [word] itself was
     * learned as a stem, that goes too; stems it taught by carrying suffixes stay.
     */
    fun forget(word: String) {
        val text = tableKey(word) ?: return forgetDigitWord(word)
        synchronized(lock) {
            var forgotten = false
            for ((written, count) in table.words()) {
                if (tableKey(written) != text) continue
                table.add(written, -count)
                indexUnder(written, text, -count)
                forgotten = true
            }
            recent.removeAll { it.normal == text }
            if (table.harmonyOf(text) >= 0) {
                table.removeHarmony(text)
                rebuildIndex() // forms read as this stem are plain words again
                forgotten = true
            }
            if (endLeaveAlone(text)) forgotten = true
            if (forgotten) changed()
        }
    }

    /** Letters with a digit among them are no word the table counts: all there is to forget is that they are left alone. */
    private fun forgetDigitWord(word: String) {
        val text = engine.normalizedWithDigits(word) ?: return
        synchronized(lock) {
            if (endLeaveAlone(text)) changed()
        }
    }

    /** Ends the mark of [text] under either spelling of its `i` ([isLeftAlone]); true if there was one. Called under the lock. */
    private fun endLeaveAlone(text: String): Boolean {
        var ended = table.endLeaveAlone(text)
        if (text.any { it == 'i' || it == '\u0131' }) {
            val plain = text.replace('\u0131', 'i')
            for (other in table.leftAlone { it.length == plain.length && it.replace('\u0131', 'i') == plain }) {
                if (table.endLeaveAlone(other)) ended = true
            }
        }
        return ended
    }

    /**
     * The user took back a fix that changed the word [word] into another word: from now on it
     * is kept as typed. Removing the word from the bar ([forget]) ends this. Text that is a
     * name's form with the mark ([formKey]) is marked under that key: the fix taken back was the
     * name's capital, and the same letters typed joined are another word to the table. Letters
     * with a digit among them are marked too ([aloneKey]): the digit was meant.
     */
    fun leaveAlone(word: String) {
        val text = aloneKey(word) ?: return
        synchronized(lock) {
            if (table.isLeftAlone(text)) return
            table.leaveAlone(text)
            changed()
        }
    }

    /**
     * True if [word] is kept as typed because a fix for it was taken back. The letters may be a
     * word of another language: there the keyboard's capital `I` at a sentence start is the small
     * `i` of mid-sentence, while the pack's language reads it as its dotless letter. So letters
     * with an `i` of any kind are also found under their other spelling ("ip" taken back holds
     * for "Ip", and the other way round).
     */
    fun isLeftAlone(word: String): Boolean {
        val text = aloneKey(word) ?: return false
        synchronized(lock) {
            if (table.isLeftAlone(text)) return true
            if (text.none { it == 'i' || it == '\u0131' }) return false
            val plain = text.replace('\u0131', 'i')
            return table.leftAlone { it.length == plain.length && it.replace('\u0131', 'i') == plain }.isNotEmpty()
        }
    }

    /** The user deleted the automatic space behind [form] and went on with the word. */
    fun spaceWasWrong(form: String) {
        val text = tableKey(form) ?: return
        synchronized(lock) {
            table.addContinued(text)
            changed()
        }
    }

    fun clear() {
        synchronized(lock) {
            if (table.isEmpty) return
            table.clear()
            recent.clear()
            rebuildIndex()
            changed()
        }
    }

    /** Writes the table as [PersonalTable.read] reads it. */
    fun write(out: OutputStream) {
        // Only the copy is made under the lock; a slow disk must not hold up the suggestions.
        val copy = synchronized(lock) { table.copy() }
        copy.write(out)
    }

    /**
     * True if the picked word [longer] is one of the forms offered as a continuation of [form].
     * With a [meant] whose rule reads names, a name's form with the mark continues its name
     * ("Ankara'ya" after "Ankara", "Ankara'daki" after "Ankara'da").
     */
    fun continues(form: String, longer: String, guessStems: Boolean, isOtherWord: (String) -> Boolean, meant: Meant? = null): Boolean {
        val wanted = tableKey(longer) ?: return false
        return suggest(form, guessStems, isOtherWord, meant).suggestions.any { tableKey(it.text) == wanted }
    }

    // ---- inside ------------------------------------------------------------------------------

    /** The harmony group learned for [stem], or -1; a group this pack does not have counts as unknown. */
    private fun harmonyOf(stem: String): Int {
        val harmony = table.harmonyOf(stem)
        return if (harmony < (engine.stemRule?.harmonyCount ?: 0)) harmony else -1
    }

    private fun changed() {
        topWords = null
        changes++
    }

    private fun rebuildIndex() {
        own.clear()
        ownForms.clear()
        passes.clear()
        builtOn.clear()
        topWords = null
        for ((word, count) in table.words()) indexUnder(word, tableKey(word) ?: continue, count)
    }

    /**
     * The key of [word] as a name's form with the mark: the pack's mark exactly once, before it a
     * name of the pack of either kind, behind it a complete chain that takes the mark
     * ("ankara'ya" for "Ankara'ya"). Null for any other text, also for other text with the mark
     * ("merge'i", "Ankara'lar"): that is ignored everywhere, as before names were read.
     */
    private fun formKey(word: String): String? {
        val mark = engine.names.mark ?: return null
        val at = word.indexOf(mark)
        if (at < SHORTEST_NAME || at == word.length - 1 || word.indexOf(mark, at + 1) >= 0) return null
        val before = engine.normalized(word.substring(0, at)) ?: return null
        val rest = engine.normalized(word.substring(at + 1)) ?: return null
        if (before.length != at || rest.length != word.length - at - 1) return null
        val name = engine.names.find(before) ?: return null
        return if (engine.nameForm(name, rest, typedMark = true) == null) null else "$before$mark$rest"
    }

    /** The key of [word] in the table's maps: its letters as the pack writes them, or [formKey]; null for any other text. */
    private fun tableKey(word: String): String? = engine.normalized(word) ?: formKey(word)

    /**
     * The key under which [word] is left alone: its [tableKey], or, for letters with a digit among
     * them, the text in small letters. Such text is nothing else to the table: it is not counted,
     * not learned and no stem.
     */
    private fun aloneKey(word: String): String? = tableKey(word) ?: engine.normalizedWithDigits(word)

    /** [index] for a word of letters, and the count of a name's form with the mark: [key] is the word's [tableKey]. */
    private fun indexUnder(word: String, key: String, delta: Int) {
        val mark = engine.names.mark
        if (mark == null || mark !in key) return index(word, key, delta)
        var entry = ownForms[key]
        if (entry == null && delta > 0) entry = Own(0, word).also { ownForms[key] = it }
        if (entry == null) return
        entry.count += delta
        if (entry.count <= 0) ownForms.remove(key) else if (delta < 0) leadAfterTakingBack(entry, word, key) else if (table.count(word) >= table.count(entry.written)) entry.written = word
    }

    /**
     * A use of [word] was taken back: if its spelling led the words under [key], the spelling
     * written most often leads now, as it does when the table is read again. Called under [lock].
     */
    private fun leadAfterTakingBack(entry: Own, word: String, key: String) {
        if (entry.written != word) return
        var most = table.count(word)
        for ((written, count) in table.words()) {
            if (count > most && tableKey(written) == key) {
                entry.written = written
                most = count
            }
        }
    }

    private fun index(word: String, text: String, delta: Int) {
        val inPack = engine.formsThrough(text)
        val reading = if (inPack.isEmpty()) stemReading(text) else null
        val forms = if (reading == null) inPack else engine.stemFormsThrough(reading.stem, reading.rest, reading.harmony)
        var entry = own[text]
        if (entry == null && delta > 0) entry = Own(0, word).also { own[text] = it }
        if (entry != null) {
            entry.count += delta
            entry.hasReading = forms.isNotEmpty()
            // Half the word; for a form of a learned stem, the stem is enough.
            entry.offeredFrom = minOf((text.length + 1) / 2, reading?.stem?.length ?: text.length)
            if (entry.count <= 0) own.remove(text) else if (delta < 0) leadAfterTakingBack(entry, word, text) else if (table.count(word) >= table.count(entry.written)) entry.written = word
        }
        val kept = own.containsKey(text)
        for (form in forms) {
            val count = (passes[form] ?: 0) + delta
            if (count > 0) passes[form] = count else passes.remove(form)
            if (form == text || text.startsWith(form)) continue
            if (kept) {
                builtOn.getOrPut(form) { TreeSet() }.add(text)
            } else {
                builtOn[form]?.let { words ->
                    words.remove(text)
                    if (words.isEmpty()) builtOn.remove(form)
                }
            }
        }
    }

    /** [text] as the longest learned stem whose class has the rest as a complete chain. */
    private fun stemReading(text: String): StemReading? {
        for (cut in text.length downTo SHORTEST_STEM) {
            val stem = text.substring(0, cut)
            val harmony = harmonyOf(stem)
            if (harmony < 0) continue
            val rest = text.substring(cut)
            if (harmony in engine.harmoniesOfChain(stem, rest)) return StemReading(stem, rest, harmony)
        }
        return null
    }

    /**
     * True if [stem] may carry suffixes as a word from outside the pack: a learned stem, a word
     * known elsewhere, or a word the user wrote that is not itself a form of something
     * ("pushladım" is a form of "push", not a stem of its own). Without [onceWritten] a word the
     * user wrote counts only once it is trusted.
     */
    private fun isStemCandidate(stem: String, isOtherWord: (String) -> Boolean, onceWritten: Boolean = true): Boolean {
        if (harmonyOf(stem) >= 0) return true
        val written = own[stem]
        if (written != null && written.hasReading) return false
        if (written != null && (onceWritten || written.count >= USES_TO_TRUST)) return true
        return isOtherWord(stem)
    }

    /**
     * If [text], which the pack does not have, is a known word followed by a complete suffix
     * chain, remembers the harmony group that chain belongs to. The user's spelling decides:
     * "branche" says that "branch" takes front vowels, whatever its letters suggest.
     */
    private fun noteStem(text: String, inPackLanguage: Boolean, isOtherWord: (String) -> Boolean) {
        val rule = engine.stemRule ?: return
        // A word of another language is that word, not a shorter one with a suffix: "then" is
        // not "the" + "n".
        if (isOtherWord(text)) return
        for (cut in text.length - 1 downTo SHORTEST_STEM) {
            val stem = text.substring(0, cut)
            val known = harmonyOf(stem)
            if (known < 0 && !(inPackLanguage && cut >= SHORTEST_GUESSED_STEM && isStemCandidate(stem, isOtherWord))) continue
            val fits = engine.harmoniesOfChain(stem, text.substring(cut))
            if (fits.isEmpty()) continue
            val chosen = preferredHarmony(rule, stem, fits, known)
            if (chosen != known) {
                table.setHarmony(stem, chosen)
                // Words written earlier may now be forms of this stem.
                rebuildIndex()
            }
            return
        }
    }

    /**
     * [text] as a known word that nobody has taught as a stem yet, followed by a complete
     * suffix chain; null if it cannot be read that way.
     */
    private fun guessedReading(text: String, isOtherWord: (String) -> Boolean, onceWrittenIsStem: Boolean = true): StemReading? {
        val rule = engine.stemRule ?: return null
        if (isOtherWord(text)) return null
        for (cut in text.length - 1 downTo SHORTEST_GUESSED_STEM) {
            val stem = text.substring(0, cut)
            if (!isStemCandidate(stem, isOtherWord, onceWrittenIsStem)) continue
            val rest = text.substring(cut)
            val fits = engine.harmoniesOfChain(stem, rest)
            if (fits.isNotEmpty()) return StemReading(stem, rest, preferredHarmony(rule, stem, fits, harmonyOf(stem)))
        }
        return null
    }

    /** Of the harmony groups a chain fits: the one already learned, else the written one, else its counterpart. */
    private fun preferredHarmony(rule: StemRule, stem: String, fits: List<Int>, known: Int): Int {
        val written = rule.harmonyOf(stem)
        return when {
            known in fits -> known
            written in fits -> written
            written >= 0 && rule.alternateOf(written) in fits -> rule.alternateOf(written)
            else -> fits[0]
        }
    }

    /**
     * Up to [OWN_SLOTS] words the user wrote before that begin with [text] or are built on it
     * as a form of the pack ("kitabım" for "kitap": [builtOn]), most used first.
     * A word used only once waits until half of it is typed, or all of its learned stem: one
     * use is enough to offer "göndereyim" after "gönder" and "pushladım" after "push", but not
     * to push the common words aside after "g".
     */
    private fun ownCandidates(text: String): List<Suggestion> {
        val best = ArrayList<Suggestion>(OWN_SLOTS + 1)
        fun consider(normal: String, entry: Own) {
            if (!entry.hasReading && entry.count < USES_TO_TRUST) return
            val score = maxOf(passes[normal] ?: 0, entry.count).toLong()
            if (score < USES_TO_TRUST && text.length < entry.offeredFrom) return
            var at = best.size
            while (at > 0 && best[at - 1].score < score) at--
            if (at == OWN_SLOTS) return
            // A word the user writes with a capital keeps it ("Ankara").
            best.add(at, Suggestion(capitalOf(normal, entry) ?: normal, score, 1))
            if (best.size > OWN_SLOTS) best.removeAt(OWN_SLOTS)
        }
        for ((normal, entry) in own.subMap(text, false, text + Char.MAX_VALUE, true)) consider(normal, entry)
        builtOn[text]?.forEach { normal -> own[normal]?.let { consider(normal, it) } }
        return best
    }

    /**
     * The user's spelling of [text] with a capital, where it is theirs: a word of the pack has to
     * be written that way [USES_TO_TRUST] times first, as everything else about the user's words
     * (one "YAPACAK" with caps lock, or one word capitalised in a heading, is no spelling). A word
     * the pack does not have keeps the capital it was written with ("Figma", "Slackte").
     */
    private fun capitalOf(text: String, entry: Own): String? =
        entry.written.takeIf { written -> written.any(Char::isUpperCase) && (table.count(written) >= USES_TO_TRUST || !engine.knows(text)) }

    private fun learnedSteps(text: String): List<Suggestion> {
        for (cut in text.length downTo SHORTEST_STEM) {
            val stem = text.substring(0, cut)
            val harmony = harmonyOf(stem)
            if (harmony < 0) continue
            val steps = arrange(stem, text.substring(cut), harmony)
            if (steps.isNotEmpty()) return steps
        }
        return emptyList()
    }

    /** The steps for a stem taken by its spelling, in both harmony groups; true if nothing follows the stem yet. */
    private fun guessedSteps(text: String, isOtherWord: (String) -> Boolean, onceWrittenIsStem: Boolean = true): Pair<List<Suggestion>, Boolean>? {
        val rule = engine.stemRule ?: return null
        for (cut in text.length downTo SHORTEST_GUESSED_STEM) {
            val stem = text.substring(0, cut)
            val written = rule.harmonyOf(stem)
            if (written < 0 || harmonyOf(stem) >= 0 || !isStemCandidate(stem, isOtherWord, onceWrittenIsStem)) continue
            val rest = text.substring(cut)
            val asWritten = arrange(stem, rest, written)
            val alternate = rule.alternateOf(written)
            val asSpoken = if (alternate < 0) emptyList() else arrange(stem, rest, alternate)
            if (asWritten.isEmpty() && asSpoken.isEmpty()) continue
            // Right behind the stem the written harmony shows its noun step and its verb before
            // the other harmony gets a turn; with letters after the stem the two take turns.
            val lead = if (rest.isEmpty()) LEAD_STEPS else 1
            val both = ArrayList<Suggestion>(asWritten.size + asSpoken.size)
            both.addAll(asWritten.take(lead))
            both.addAll(asSpoken.take(lead))
            for (i in lead until maxOf(asWritten.size, asSpoken.size)) {
                asWritten.getOrNull(i)?.let(both::add)
                asSpoken.getOrNull(i)?.let(both::add)
            }
            return both to rest.isEmpty()
        }
        return null
    }

    /**
     * The steps of one stem in one harmony group. Right behind the stem the most likely noun
     * step leads, then the verb the pack's rule shows first; after that, and whenever letters
     * follow the stem, the order is by frequency.
     */
    private fun arrange(stem: String, rest: String, harmony: Int): List<Suggestion> {
        val steps = engine.stemSteps(stem, rest, harmony)
        val byFrequency = (steps.nouns + steps.verbs).sortedByDescending { it.score }
        if (rest.isNotEmpty()) return byFrequency.distinctBy { it.text }
        val lead = listOfNotNull(steps.nouns.firstOrNull(), engine.stemVerbExample(stem, harmony) ?: steps.verbs.firstOrNull())
        return (lead + byFrequency).distinctBy { it.text }
    }

    private companion object {
        private val NOTHING = Answer(emptyList(), Source.NONE)
        private val RESTORED_ONLY: Set<Change> = setOf(Change.RESTORED)
        private val NAME_ONLY: Set<Change> = setOf(Change.NAME)
        private val NAME_AND_RESTORED: Set<Change> = EnumSet.of(Change.NAME, Change.RESTORED)

        /** A name of the pack has at least this many letters. */
        const val SHORTEST_NAME = 2
        private val WRONG_KEY_ONLY: Set<Change> = setOf(Change.NEIGHBOUR)
        private val WRONG_KEY_AND_RESTORED: Set<Change> = EnumSet.of(Change.NEIGHBOUR, Change.RESTORED)
        private val DIGIT_OF_ANOTHER_LANGUAGE: Set<Change> = EnumSet.of(Change.DIGIT, Change.OTHER_LANGUAGE)

        /** A word with more digits than this is not read towards another language: it is a code, not a slip. */
        const val MOST_DIGITS_READ = 3

        /** A digit lies over two letters of the row below it: so many are tried for it, the best supported. */
        const val LETTERS_PER_DIGIT = 2

        /**
         * True if a word with letters restored that is written [first] times is far enough ahead of
         * the [next] reading, which may be the typed letters themselves, for the space to write it.
         */
        fun restoreIsClear(first: Long, next: Long, rule: FixRule): Boolean = restoreIsClear(first, next.toDouble(), rule)

        /** The same against a score: how often a word is written, times what the tap says for its wrong key. */
        fun restoreIsClear(first: Long, next: Double, rule: FixRule): Boolean = rule.restores && first >= rule.restoreMargin * next

        /** The pack's end share counts like this many observations of the user. */
        const val PRIOR_WEIGHT = 6

        /** A word that cannot be taken apart is trusted after this many uses. */
        const val USES_TO_TRUST = 2
        const val OWN_SLOTS = 2

        /** For a stem taken by its spelling: the noun step and the verb of the written harmony lead. */
        const val LEAD_STEPS = 2
        const val SHORTEST_WORD = 2
        const val SHORTEST_STEM = 2

        /** A stem nobody has taught yet must be at least this long to be taken by its spelling. */
        const val SHORTEST_GUESSED_STEM = 3

        private val CHANGES = Change.values()

        /** The bits of the changes that make a word longer or shorter; at most one of them in a word. */
        private val LENGTH_CHANGES = (1 shl Change.DROPPED.ordinal) or (1 shl Change.ADDED.ordinal)

        /** Fewer typed letters are not looked up with a letter changed. */
        const val SHORTEST_TO_CORRECT = 3

        /** A changed letter counts at least this much, however little the evidence speaks for it. */
        const val LEAST_SUPPORT = 1e-12

        /** For typed letters that begin a known word: a changed letter with less support is not looked at. */
        const val START_SEARCH_SUPPORT = 0.2
        const val TOP_WORDS = 32
        const val MOST_WORDS = 20000
        const val RECENT_WORDS = 16
        const val UNLEARN_MILLIS = 60_000L
    }
}
