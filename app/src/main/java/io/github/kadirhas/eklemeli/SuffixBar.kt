// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import helium314.keyboard.latin.CapsMode
import helium314.keyboard.latin.InputStyle
import helium314.keyboard.latin.common.StringUtils
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import helium314.keyboard.latin.suggestions.SuggestedWords
import suffixchain.engine.Capitals
import suffixchain.engine.NextWordBar
import suffixchain.engine.NextWordGuesses
import suffixchain.engine.Sentences
import suffixchain.engine.MarkedTwins
import suffixchain.engine.PersonalEngine
import suffixchain.engine.Suggestion
import java.util.Locale

/**
 * Decides what the suggestion bar shows when the suffix engine has something to offer.
 * The lists here are in display order: the first entry goes to the centre slot, the second
 * to the left, the third to the right; later entries are only visible in "more suggestions".
 */
object SuffixBar {
    const val SLOTS = 3

    /** Below every real next-word guess. */
    private const val FILL_SCORE = 100

    /** The guesses of a table of word pairs: above the fill words. Only the order on the bar matters. */
    private const val NEXT_SCORE = 200

    /**
     * The score of a guess from the two words before that took the first place before a word
     * (design 7.33): it marks the guess for the recording ([SuffixChain.tookTheMiddle]). No other
     * entry of the tables has it.
     */
    const val STRONG_SCORE = 300

    /**
     * The score of such a guess where it was HeliBoard's own second guess before it took the
     * first place ([SuffixChain.tookTheMiddleFromTheSecondPlace]): the recording names it, so
     * that the bar without the move can be put together again.
     */
    const val STRONG_SECOND_SCORE = 301

    /**
     * Mixes the engine's continuations into HeliBoard's suggestions for the word being typed.
     *
     * @param typed the letters typed so far
     * @param stock HeliBoard's suggestions in display order, without the typed word
     * @param engine continuations from the engine, already capitalised, best first
     * @param stockWillAutoCorrect true when `stock[0]` is about to replace the typed word
     * @param engineLanguagePreferred true when the sentence is in the pack's language
     * @param fix the engine's fix that the space is about to write, if any; it takes the centre
     * @param correcting true when [engine] holds corrections of a wrong letter: then any word of
     *     [stock] that continues the typed letters, in any language, comes first
     * @param offer for typed letters that are a word: the far more common word they may have
     *     been meant as. It is never written by the space; it takes the third slot, beside what
     *     the bar shows for the word as typed
     * @param guess the one guess for the word being typed from the word before ([guessWhileTyping]),
     *     if any. It is only shown: it takes the first place that neither a fix nor HeliBoard's
     *     correction holds, and none where the offer needs the last one (design 7.21)
     * @param places how many entries the strip shows beside the typed letters: [SLOTS], or one
     *     less where the typed word takes a slot itself
     * @return the list to show; [stock] itself when [engine] is empty and there is no [fix], no [offer] and no [guess]
     */
    fun merge(
        typed: String,
        stock: List<SuggestedWordInfo>,
        engine: List<SuggestedWordInfo>,
        stockWillAutoCorrect: Boolean,
        engineLanguagePreferred: Boolean,
        fix: SuggestedWordInfo? = null,
        correcting: Boolean = false,
        offer: SuggestedWordInfo? = null,
        guess: SuggestedWordInfo? = null,
        places: Int = SLOTS,
    ): List<SuggestedWordInfo> {
        if (offer != null) {
            return withOffer(merge(typed, stock, engine, stockWillAutoCorrect, engineLanguagePreferred, fix, correcting, null, guess, places - 1), offer)
        }
        if (guess != null) {
            val bar = merge(typed, stock, engine, stockWillAutoCorrect, engineLanguagePreferred, fix, correcting)
            val kept = if (fix != null || (stockWillAutoCorrect && stock.isNotEmpty())) 1 else 0
            return NextWordBar.whileTyping(bar, guess, { it.word }, places, kept, NextWordBar.guessFirst(typed.length))
        }
        // A fix leads the bar even when the engine has no continuation to show with it.
        if (engine.isEmpty() && fix == null) return stock
        val packLanguage = SuffixChain.locale?.language
        // A suggestion from another language says "this could also be a word there" only if it
        // continues the typed letters; a mere spelling correction does not count, and neither
        // does the typed word itself with another capital ("Branch" for "branch").
        val others = stock.filter { info ->
            (correcting || info.sourceDict.mLocale?.language != packLanguage) && continuesTyped(info.word, typed)
        }
        val head = when {
            fix != null -> listOf(fix) + engine
            stockWillAutoCorrect && stock.isNotEmpty() -> listOf(stock[0]) + engine
            correcting && others.isNotEmpty() -> others.take(SLOTS - 1) + engine.take(1)
            others.isEmpty() -> engine.take(SLOTS)
            engineLanguagePreferred -> engine.take(SLOTS - 1) + others.take(1)
            else -> others.take(SLOTS - 1) + engine.take(1)
        }
        return (head + engine + stock).distinctBy { it.word }
    }

    /**
     * [bar] with [offer] in its third slot, or behind a shorter bar. An offer the bar already
     * shows in its first three slots stays where it is; one further back moves up.
     */
    private fun withOffer(bar: List<SuggestedWordInfo>, offer: SuggestedWordInfo): List<SuggestedWordInfo> {
        val at = bar.indexOfFirst { it.word == offer.word }
        if (at in 0 until SLOTS) return bar
        val rest = if (at < 0) bar else bar.filterIndexed { index, _ -> index != at }
        val place = minOf(SLOTS - 1, rest.size)
        return rest.subList(0, place) + offer + rest.subList(place, rest.size)
    }

    /**
     * Keeps the offer on the strip. The keyboard adds the typed word to the finished bar, once in
     * front and, to show it in the middle or beside a correction, a second time; the second one
     * pushes the offer out of the strip's last slot. If the entry of [list] whose word is [offer]
     * stands behind [lastShown], it moves up to [lastShown]. A list that is shorter, has no such
     * entry, or has it further in front, is left as it is.
     */
    fun keepOfferShown(list: MutableList<SuggestedWordInfo>, offer: String?, lastShown: Int) {
        if (offer == null) return
        val at = list.indexOfFirst { it.word == offer }
        if (at <= lastShown) return
        list.add(lastShown, list.removeAt(at))
    }

    /**
     * The entries of a list of [size] that a strip of [stripSize] slots shows while a word is
     * typed: the strip leaves the first one, the typed word, out and shows the ones behind it.
     */
    fun shownWhileTyping(size: Int, stripSize: Int = SLOTS): List<Int> = (1..minOf(size - 1, stripSize)).toList()

    /**
     * True if [word] is the typed letters with more letters after them, in any capitalisation.
     * `ı` and `i` are two letters: `kısaca` does not continue a typed `kisa` ([Capitals]).
     *
     * @param plainKeyboard the keyboard has no keys for the Turkish letters, so an `i` is typed
     *     for `ı` too: there the two count as one, as they did before 0.17.1
     */
    fun continuesTyped(word: String, typed: String, plainKeyboard: Boolean = SuffixChain.keyboardLacksLetters()): Boolean =
        word.length > typed.length && beginsWith(word, typed, plainKeyboard)

    private fun beginsWith(word: String, typed: String, plainKeyboard: Boolean): Boolean =
        if (plainKeyboard) word.startsWith(typed, ignoreCase = true) else Capitals.begins(word, typed)

    /**
     * The bar right after an automatic space: the word just tapped may still go on, or the
     * next word may start. Behind a form the word usually ends at ([usuallyEnds]): two
     * continuations of the word (centre and left) and the best guess for the next word (right).
     * Behind any other form the word usually goes on: three continuations, the guess behind them.
     */
    fun afterAutomaticSpace(
        continuations: List<SuggestedWordInfo>,
        nextWords: List<SuggestedWordInfo>,
        usuallyEnds: Boolean,
    ): List<SuggestedWordInfo> =
        (if (usuallyEnds) SLOTS - 1 else SLOTS).let { first ->
            (continuations.take(first) + nextWords + continuations.drop(first)).distinctBy { it.word }
        }

    /**
     * The whole bar after an automatic space behind [form]: [predictions] are HeliBoard's
     * next-word guesses. Returns [predictions] itself when [form] has no continuations.
     * @param usuallyEnds [SuffixChain.usuallyEndsAfter] for [form], as it was before the tap that
     *     wrote the form was counted
     * @param nextWordGuesses false where "Next-word suggestions" is off: then the tables of word pairs are not asked
     * @param beforeForm the word before [form] in its sentence, where it can be told: the one
     *     guess then looks two words back (design 7.33). Its place does not change, however
     *     often it follows: the longer forms keep the first places
     */
    @JvmStatic
    @JvmOverloads
    fun barAfterAutomaticSpace(
        form: String, predictions: SuggestedWords, usuallyEnds: Boolean, nextWordGuesses: Boolean = true, beforeForm: String? = null,
    ): SuggestedWords {
        val answer = answer(form, capsModeOf(form))
        // An answer for other letters than the tapped ones (a wrong key put right, letters restored) holds no longer form of them.
        if (answer.source == PersonalEngine.Source.CORRECTED || answer.source == PersonalEngine.Source.RESTORED) return predictions
        val continuations = answer.entries
        if (continuations.isEmpty()) return predictions
        // The one place for a guess takes the table's best word behind the form, and HeliBoard's first where it has none (design 7.21).
        val table = if (nextWordGuesses) nextWords(form, CapsMode.OFF, limit = 1, twoBack = beforeForm) else emptyList()
        val guesses = NextWordBar.behindForm(table, predictions.suggestedWordInfoList) { it.word }
        val entries = ArrayList(afterAutomaticSpace(continuations, guesses, usuallyEnds))
        return SuggestedWords(entries, null, null, false, false, false, InputStyle.PREDICTION, predictions.sequenceNumber)
    }

    /**
     * The engine's answer as the bar shows it.
     * @param entries the suggestions, written the way the user is typing
     * @param fix the word the space may write instead of the typed letters, written like
     *     [entries]; null if there is none
     * @param fixIsForStart true if the typed letters begin a known word and are not one: then
     *     [entries] are their continuations and do not hold [fix]
     * @param offer for typed letters that are a word: the far more common word they may have
     *     been meant as, written like [entries]; shown on the bar, never written by the space.
     *     On a keyboard that lacks letters also the most written reading of the typed letters
     *     with such letters restored, when the space will not write it
     * @param fixIsRestore true if [fix] is the typed letters with letters restored that the
     *     keyboard has no key for, and nothing else changed
     * @param fixIsName true if [fix] is a name of the pack, or a form of one, that the typed
     *     letters are read as with no letter changed: the capital and the mark are added
     *     (design 7.16). Then [fixIsForStart] is false
     */
    data class BarAnswer(
        val entries: List<SuggestedWordInfo>,
        val source: PersonalEngine.Source,
        val fix: SuggestedWordInfo?,
        val fixIsForStart: Boolean = false,
        val offer: SuggestedWordInfo? = null,
        val fixIsRestore: Boolean = false,
        val fixIsName: Boolean = false,
    )

    /** The engine's last answer to [answer], for the recording mode (design 7.12): its candidates for a fix and their scores. */
    @JvmStatic
    @Volatile
    var lastEngineAnswer: PersonalEngine.Answer? = null
        private set

    /**
     * What the rule for letters that are no word looked at for the letters of the last [answer]
     * ([suggestionFix]); null where it was not asked. For the recording.
     */
    @Volatile
    var lastSuggestion: SuffixChain.SuggestionFix? = null
        private set

    /** Engine suggestions for [typed] as suggestion entries, written the way the user is typing. */
    fun continuations(typed: String, capsMode: CapsMode): List<SuggestedWordInfo> = answer(typed, capsMode).entries

    /**
     * As [continuations], together with where the suggestions come from and the fix for wrong letters.
     * @param points where the letters of [typed] were touched; null if that is not known
     * @param packSentence true if the words before show that the sentence is in the pack's language
     */
    fun answer(typed: String, capsMode: CapsMode, points: TouchPoints? = null, packSentence: Boolean = false): BarAnswer {
        val locale = SuffixChain.locale ?: return BarAnswer(emptyList(), PersonalEngine.Source.NONE, null)
        val answer = SuffixChain.answer(typed, points, packSentence)
        lastEngineAnswer = answer
        lastSuggestion = null
        val clear = answer.clearFix()
        // A name leads the fixes where the letters are read as one; a typo fix that stands before a name is taken as without names.
        val fix = if (answer.source == PersonalEngine.Source.CORRECTED || answer.startIsKnown || answer.restored ||
            answer.fixes.firstOrNull()?.isName == true) clear else null
        // Plain letters read as the letters the keyboard lacks. A name that is only offered stands before that word among the fixes.
        val fixIsRestore = answer.isRestore(fix?.text)
        // A name read from the letters as they were typed: no letter is taken for a mistake (as `Replay.Said.isName` on the PC).
        val fixIsName = fix != null && answer.fixes.firstOrNull { it.text == fix.text }?.let { it.isName && it.changed == 0 } == true
        // Beside plain letters a wrong key is fixed as for letters that begin a word.
        val fixIsForStart = !fixIsName && (answer.startIsKnown || (answer.restored && fix != null && !fixIsRestore))
        val offer = when {
            answer.typedIsWord -> clear?.text
            // No reading is written: the most written one is shown, for a tap.
            answer.restored && fix == null -> answer.fixes.firstOrNull { it.isRestore }?.text
            else -> null
        }
        // Words of another language, read from typed text with a digit, get the capital of no language in particular:
        // the pack's would write "İnto" for "into" (design 7.17).
        val wordLocale = if (answer.otherLanguage) Locale.ROOT else locale
        return BarAnswer(
            entries(answer.suggestions, capsMode, wordLocale), answer.source,
            fix?.let { entry(it.text, capsMode, wordLocale, SuggestedWordInfo.MAX_SCORE, SuggestedWordInfo.KIND_CORRECTION) },
            fixIsForStart,
            offer?.let { entry(it, capsMode, locale, SuggestedWordInfo.MAX_SCORE - 1 - answer.suggestions.size, SuggestedWordInfo.KIND_CORRECTION) },
            fixIsRestore,
            fixIsName,
        )
    }

    private fun entries(suggestions: List<Suggestion>, capsMode: CapsMode, locale: Locale): List<SuggestedWordInfo> =
        suggestions.mapIndexed { rank, suggestion ->
            // Only the order matters; HeliBoard does not sort again after the merge.
            entry(suggestion.text, capsMode, locale, SuggestedWordInfo.MAX_SCORE - 1 - rank, SuggestedWordInfo.KIND_COMPLETION)
        }

    /**
     * Letters that are no word (design 7.20): the entry the space writes for [typed] if [first],
     * the first suggestion of the dictionaries themselves, may be written for them; else null.
     * Asked right after [answer] for the same letters, where neither HeliBoard nor the engine has
     * a correction; and where HeliBoard's correction only respells the typed letters, with the
     * suggestion behind it as [first] (design 7.26). Only a suggestion from a dictionary of another language than the pack's is
     * looked at: the pack's language has the engine. The entry is a fix as the engine's own are,
     * with the capital of no language in particular ("Into", as in [answer]).
     *
     * @param second the suggestion behind [first], if any
     * @param points where the letters of [typed] were touched; null if that is not known
     * @param packSentence true if the words before show that the sentence is in the pack's language
     * @param behindRespelling true if [first] stands behind a correction of HeliBoard's that only respells [typed]
     */
    fun suggestionFix(
        typed: String, capsMode: CapsMode, first: SuggestedWordInfo?, second: SuggestedWordInfo?, points: TouchPoints?, packSentence: Boolean,
        behindRespelling: Boolean = false,
    ): SuggestedWordInfo? {
        val packLanguage = SuffixChain.locale?.language ?: return null
        val answer = lastEngineAnswer ?: return null
        val language = first?.sourceDict?.mLocale?.language ?: return null
        if (language == packLanguage) return null
        val fix = SuffixChain.suggestionFix(typed, first.word, second?.word, points, packSentence, answer, behindRespelling)
        lastSuggestion = fix
        if (fix == null || !fix.writes) return null
        return entry(fix.word, capsMode, Locale.ROOT, SuggestedWordInfo.MAX_SCORE, SuggestedWordInfo.KIND_CORRECTION)
    }

    /**
     * A short word with one key beside the meant one (design 7.27): the entry the space writes for
     * [typed], else null. Asked right after [answer] for the same letters, where neither rule
     * above writes. A fix as the engine's own are.
     */
    fun shortWordFix(typed: String, capsMode: CapsMode, points: TouchPoints?, packSentence: Boolean): SuggestedWordInfo? {
        val answer = lastEngineAnswer ?: return null
        val word = SuffixChain.shortWordFix(typed, points, packSentence, answer) ?: return null
        // A word of the pack's language gets that language's capital ("İle"), any other the capital of no language in particular.
        val locale = SuffixChain.locale?.takeIf { SuffixChain.sentenceIsInPackLanguage() } ?: Locale.ROOT
        return entry(word, capsMode, locale, SuggestedWordInfo.MAX_SCORE, SuggestedWordInfo.KIND_CORRECTION)
    }

    /**
     * Two neighbouring letters in the wrong order (design 7.29): the entry the space writes for
     * [typed], else null. Asked right after [answer] for the same letters, where no rule above
     * writes. The word is the pack's and gets its language's capital.
     */
    fun swappedFix(typed: String, capsMode: CapsMode, points: TouchPoints?, packSentence: Boolean): SuggestedWordInfo? {
        val answer = lastEngineAnswer ?: return null
        val word = SuffixChain.swappedFix(typed, points, packSentence, answer) ?: return null
        return entry(word, capsMode, SuffixChain.locale ?: Locale.ROOT, SuggestedWordInfo.MAX_SCORE, SuggestedWordInfo.KIND_CORRECTION)
    }

    /**
     * The entries of [twin] for the bar.
     *
     * @param fix the twin the space writes; null where it writes none
     * @param offer a twin to show and never write: the other marked twin behind [fix], or without
     *     a fix the twin beside the typed letters
     * @param answer the rule's own answer, for the recording
     */
    class TwinEntries(val fix: SuggestedWordInfo?, val offer: SuggestedWordInfo?, val answer: MarkedTwins.Answer)

    /**
     * Swedish `å` and `ä` typed as a plain `a` (design 7.31, [SuffixChain.markedTwin]): what the
     * bar shows for [typed] behind the word [before]; null where the rule has nothing to show.
     * The twin the rule chose is the fix; with [spaceMayWrite] false (correction is off, the word
     * was reopened) it is shown as the offer and the space leaves the typed letters. A twin gets
     * the typed capital by no language's rules: the pack's would write `İ` for an `i`.
     *
     * Since 0.25.0 (design 7.34) with the keyboard's own [corrector]'s word, where the space is
     * about to write it: for letters that are a word nowhere the rule then chooses among their
     * marked spellings ([MarkedTwins.Place.CORRECTOR]). Where it chooses the corrector's own
     * word there is no fix, the corrector writes as before, and the next spelling is the offer.
     * Where it chooses another, that one is the fix and the next one the offer.
     */
    fun twin(typed: String, capsMode: CapsMode, before: String?, spaceMayWrite: Boolean, corrector: String? = null): TwinEntries? {
        val answer = SuffixChain.markedTwin(typed, before, corrector) ?: return null
        fun shown(word: String) = entry(word, capsMode, Locale.ROOT, SuggestedWordInfo.MAX_SCORE, SuggestedWordInfo.KIND_CORRECTION)
        val written = answer.writes
        val ownWord = answer.place == MarkedTwins.Place.CORRECTOR && written != null && written.equals(corrector, ignoreCase = true)
        return when {
            ownWord -> answer.second?.let { TwinEntries(null, shown(it), answer) }
            written != null && spaceMayWrite -> TwinEntries(shown(written), answer.second?.let(::shown), answer)
            written != null -> TwinEntries(null, shown(written), answer)
            else -> answer.offer?.let { TwinEntries(null, shown(it), answer) }
        }
    }

    private fun entry(word: String, capsMode: CapsMode, locale: Locale, score: Int, kind: Int) = SuggestedWordInfo(
        capitalize(word, capsMode, locale), "", score, kind, SuffixChain.SOURCE,
        SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE,
    )

    /**
     * Words for the slots HeliBoard's next-word guesses leave empty before a word is typed:
     * the user's most used words, then the pack's most frequent ones. Returns only the words
     * to add behind [stock]; the word right before the cursor is not offered again.
     */
    fun fill(stock: List<SuggestedWordInfo>, capsMode: CapsMode, previousWord: String?): List<SuggestedWordInfo> {
        val missing = SLOTS - stock.size
        val locale = SuffixChain.locale
        if (missing <= 0 || locale == null) return emptyList()
        val taken = stock.mapTo(HashSet()) { it.word.lowercase(locale) }
        previousWord?.let { taken.add(it.lowercase(locale)) }
        return SuffixChain.fillWords(SLOTS + taken.size).filter { it.lowercase(locale) !in taken }.take(missing).mapIndexed { rank, word ->
            // A word of the pack's language follows the chain rule when tapped; any other word is
            // picked the way HeliBoard picks its own guesses.
            val inPackLanguage = SuffixChain.knows(word)
            SuggestedWordInfo(
                capitalize(word, capsMode, if (inPackLanguage) locale else Locale.ROOT), "",
                FILL_SCORE - rank, SuggestedWordInfo.KIND_PREDICTION,
                if (inPackLanguage) SuffixChain.SOURCE else SuffixChain.FILL_SOURCE,
                SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE,
            )
        }
    }

    /**
     * The guesses of the tables of word pairs for the word behind [before] (design 7.21), best first.
     * A word of the pack's language gets the capital the place asks for by that language's rules,
     * any other word by no language's in particular ("In", not "İn"); a word the table shows with
     * a capital keeps it ("I"). A guess that is a word of the pack follows the chain rule when
     * tapped; any other is picked the way HeliBoard picks its own guesses.
     *
     * A guess from the two words before (design 7.33) carries a mark of its own, the twin of the
     * pair's: it is tapped the same way.
     *
     * @param before the word before as [SuffixChain.wordsBefore] gives it
     * @param letters the letters typed so far, if a word is being typed
     * @param twoBack the second word back, where it can be told
     */
    fun nextWords(before: String?, capsMode: CapsMode, letters: String = "", limit: Int = SLOTS, twoBack: String? = null): List<SuggestedWordInfo> =
        guesses(SuffixChain.nextWords(before, letters, limit, twoBack), capsMode, letters)

    /** The words of [answer] as the bar's entries; the first has the score [firstScore] where one is given (a score that marks it). */
    private fun guesses(answer: NextWordGuesses.Answer?, capsMode: CapsMode, letters: String, firstScore: Int? = null): List<SuggestedWordInfo> {
        val locale = SuffixChain.locale
        if (answer == null || locale == null) return emptyList()
        val inPackLanguage = answer.language == locale.language
        return answer.words.mapIndexed { rank, word ->
            val ofPack = inPackLanguage && SuffixChain.knows(word)
            SuggestedWordInfo(
                capitalize(word, capsMode, if (inPackLanguage) locale else Locale.ROOT), "", if (firstScore != null && rank == 0) firstScore else NEXT_SCORE - rank,
                if (letters.isEmpty()) SuggestedWordInfo.KIND_PREDICTION else SuggestedWordInfo.KIND_COMPLETION,
                when {
                    rank < answer.fromTwo -> if (ofPack) SuffixChain.NEXT_TWO_SOURCE else SuffixChain.NEXT_TWO_OTHER_SOURCE
                    ofPack -> SuffixChain.NEXT_SOURCE
                    else -> SuffixChain.NEXT_OTHER_SOURCE
                },
                SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE,
            )
        }
    }

    /**
     * The bar before a word is typed: HeliBoard's first two guesses of [stock], the table's best
     * word behind [before] that is not among them, then what is left of both. [stock] itself
     * where no table answers.
     *
     * Where the table's first word comes from the two words before and follows them often enough
     * ([NextWordBar.strong], design 7.33), it stands first, before HeliBoard's guesses, and that
     * bar follows behind it. A guess from the word before alone is never moved. Where the word is
     * HeliBoard's first guess already nothing moves and HeliBoard's entry stays; where it was
     * HeliBoard's second, the entry that takes the first place says so by its score.
     */
    fun beforeWord(stock: List<SuggestedWordInfo>, capsMode: CapsMode, before: Sentences.Before?): List<SuggestedWordInfo> {
        val answer = SuffixChain.nextWords(before?.word, twoBack = before?.twoBack) ?: return stock
        val strong = NextWordBar.strong(answer.fromTwo, answer.share)
        val score = if (!strong) null else when (NextWordBar.ownPlace(stock, answer.words[0]) { it.word }) {
            0 -> null
            1 -> STRONG_SECOND_SCORE
            else -> STRONG_SCORE
        }
        val table = guesses(answer, capsMode, "", score)
        return if (table.isEmpty()) stock else NextWordBar.beforeWord(stock, table, { it.word }, strong)
    }

    /**
     * The one guess for the word being typed from the words before it: an entry of [learned],
     * HeliBoard's own guesses behind the word before, that starts with [typed] and is longer, as
     * it is; else the table's best such word, behind the two words before where it has one, else
     * behind the word before. Null where neither has one.
     */
    fun guessWhileTyping(typed: String, capsMode: CapsMode, before: Sentences.Before?, learned: List<SuggestedWordInfo>): SuggestedWordInfo? =
        NextWordBar.guess(typed, learned, emptyList(), { it.word }) { word, start -> beginsWith(word, start, SuffixChain.keyboardLacksLetters()) }
            ?: nextWords(before?.word, capsMode, typed, 1, before?.twoBack).firstOrNull()

    /** The caps mode that reproduces how [word] is written: all capitals, first capital, or plain. */
    fun capsModeOf(word: String): CapsMode = when {
        word.length > 1 && word.all { !it.isLetter() || it.isUpperCase() } && word.any(Char::isLetter) -> CapsMode.MANUAL_LOCKED
        word.isNotEmpty() && word[0].isUpperCase() -> CapsMode.MANUAL
        else -> CapsMode.OFF
    }

    private fun capitalize(word: String, capsMode: CapsMode, locale: Locale): String = when (capsMode) {
        CapsMode.MANUAL_LOCKED, CapsMode.AUTO_LOCKED -> word.uppercase(locale)
        CapsMode.MANUAL, CapsMode.AUTO -> StringUtils.capitalizeFirstCodePoint(word, locale)
        CapsMode.OFF -> word
    }
}
