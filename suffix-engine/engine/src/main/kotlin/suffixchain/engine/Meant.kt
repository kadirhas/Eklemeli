package suffixchain.engine

/** The kind of a change between what was typed and what it may have been meant as. */
enum class Change {
    /** A neighbouring key was hit. */
    NEIGHBOUR,

    /** A digit of the number row was hit for a letter under it. */
    DIGIT,

    /** A letter was typed for the letter it is mixed up with. */
    MIX_UP,

    /** A typed letter is dropped: it was one too many. */
    DROPPED,

    /** A letter is added: it was left out. */
    ADDED,

    /** A letter the keyboard has no key for was meant by its plain letter: not a mistake. */
    RESTORED, // appended last: the bits of the others stay

    /** The typed letters are a name of the pack: its capital, and the mark before its suffix. Not a mistake either. */
    NAME,

    /**
     * The word is no word of the pack's language: a list of another language the keyboard writes has
     * it. Beside [DIGIT]: every digit was read as a letter under it, and that made a word there.
     */
    OTHER_LANGUAGE,
}

/**
 * A letter that a typed letter may have been meant as.
 *
 * @param support how well the evidence speaks for it, against the typed letter: 1 means as
 *     well as for the typed letter itself; never above 1
 * @param change the kind of mistake this would have been
 */
class LetterGuess(val letter: Char, val support: Double, val change: Change = Change.NEIGHBOUR)

/**
 * When the space may write a fix, and how many letters of a word may be wrong.
 *
 * @param margin the fix's score must be at least this many times the next fix's
 * @param floor a word of the pack must reach this score (how often it is written, times the
 *     support of its changed letters); it stands for "a word the pack lacks, typed right"
 * @param twoWrongFrom the number of typed letters from which two of them may be wrong
 * @param threeWrongFrom the number of typed letters from which three of them may be wrong
 * @param startSupport for typed letters that begin a known word but are not one: the support
 *     the changed letter needs; infinite if such letters are never fixed
 * @param ownSupport one of the user's own words, or a form of a learned stem, with more than one
 *     changed letter needs this much support from the evidence; one changed letter needs none,
 *     unless it is a digit read as a letter, which always needs it
 * @param tail the space leaves a word whose letters part from every known word only in its
 *     last this many letters or fewer
 * @param digits typed letters with digits among them are looked at: a digit of the number row
 *     may have been hit for a letter under it
 * @param mixUpSupport the support for a letter's partner, the letter it is mixed up with ("i"
 *     for "ı"): one fixed number, since the other key was hit on purpose and its tap says
 *     nothing; 0 if a partner is not tried
 * @param extraSupport the support for dropping a typed letter as one too many; 0 if not tried
 * @param extraNearSupport the same for a typed letter that repeats the letter beside it or is a
 *     neighbouring key of it: a doubled tap, or two keys hit at once
 * @param missingSupport the support for adding a letter that was left out; 0 if not tried
 * @param lengthChangeFrom the number of typed letters from which one letter may be dropped or
 *     added; such a change counts as one of the wrong letters the length allows
 * @param wordSupport for typed letters that are a word of the pack: the support the tap of the
 *     changed letter needs for the space to write another word; infinite if a word is never
 *     looked at
 * @param wordTimes and how many times more often than the typed word the other word must be
 *     written
 * @param otherSentences true to look for a fix also where the sentence is not known to be in
 *     the pack's language. A word of another language stays as before, and a word of the pack
 *     as typed is still looked at only in a sentence of the pack's language
 * @param spellingYields true if a reading of the typed letters as a word of another language
 *     with a suffix chain, which rests on their spelling alone, yields to a clear fix
 * @param shortest the fewest typed letters for which a fix is looked for
 * @param restoreMargin a word with letters restored (letters the keyboard has no key for, read
 *     from their plain letters) is written if it is written at least this many times as often
 *     as the next reading; infinite if letters are never restored
 * @param restoreOtherFrom typed letters that are a word of another language, outside a sentence
 *     of the pack's language, are restored all the same when the restored word is counted at
 *     least this often in the pack; never by default
 * @param names true if typed letters are also read as a name of the pack ([Names]), alone or
 *     with a suffix chain: the answer then holds the name as it is written, with its capital
 *     and the mark before the chain
 * @param nameMargin where the typed letters read as two names, the more frequent is written if
 *     it is written at least this many times as often as the other
 * @param typoBeforeName true if a fix of the search for a wrong key that is clear by that search's
 *     own rules is written where the typed letters also read as a name; the name is then only offered
 * @param namesInTypos true if the forms of names are candidates where a wrong key is looked for
 * @param otherLanguageDigits true if typed letters with digits among them, for which the pack's
 *     language names no fix that is clear, are also read towards the other languages the keyboard
 *     writes: every digit as a letter under it, and the result asked of their word lists. In
 *     any sentence, since a word of another language stands in a sentence of the pack's too
 * @param otherLanguageSupport a digit is read as a letter under it for such a word only when the
 *     tap speaks for the letter at least this much, the number a fix for the start of a word
 *     needs: a digit touched in the middle of its key was meant
 * @param otherLanguageAhead where two such readings are words and the tap does not decide by
 *     [margin]: the one the lists count at least this many points higher than every other, on
 *     their scale of 0 to 255, is the fix
 * @param otherLanguageDepth a digit is read for such a word only when it was touched at least
 *     this many row gaps below the middle of its key ([Meant.digitDepth]), which is about where
 *     the key ends: a digit touched on its own key was meant. The tap's support alone says so
 *     only on keys about as wide as they are high; on wide, low keys (a phone held sideways) the
 *     lower part of a digit's key lies nearer to the letter's middle than to its own
 * @param firstSuggestion true if typed letters that are no word may be written as the first
 *     suggestion of the keyboard's own list when the touches and the word's count speak for it
 *     (design 7.20, [FirstSuggestion]). The numbers below belong to that rule alone
 * @param suggestionFloor 7.20: the score such a suggestion must reach: its count in the word
 *     lists (0 to 255), lowered by what the touches leave open ([FirstSuggestion.score]). At 0,
 *     set on the recordings (`docs/wp21-notes.md`), a wrong key touched in its middle (about 104
 *     points) is read for a common word only, and two such keys for none
 * @param suggestionPoint 7.20: the factor of support that weighs as much as one point of the count
 * @param suggestionShortest 7.20: the fewest typed characters for which the rule is asked
 * @param suggestionWrongShort 7.20: how many letters may be wrong in up to three typed characters
 * @param suggestionWrongLong 7.20: how many letters may be wrong from four typed characters
 * @param suggestionExtra 7.20: the support for dropping a typed letter as one too many
 * @param suggestionExtraNear 7.20: the same for a typed letter that repeats the letter beside it
 *     or is a neighbouring key of it
 * @param suggestionMissing 7.20: the support for adding a letter that was left out
 * @param suggestionAhead 7.20: by how many points the first suggestion's score must lie above the
 *     second's, where the typed letters read as the second too; 0: a second suggestion is not looked at
 * @param suggestionAnySentence 7.20, a row of the bench: the rule is asked in every sentence
 * @param suggestionBarSentence 7.20, a row of the bench: the rule is also asked where only the
 *     language the bar goes by is the pack's
 * @param suggestionOverWords 7.20, a row of the bench that no keyboard asks under: typed letters
 *     that are a word of a list yield to a first suggestion counted at least [otherLanguageAhead]
 *     points higher
 * @param respellingYields design 7.26: a correction of the keyboard's own that changes no letter
 *     ([StockRule.respelling]) yields to the engine's fix and to the keyboard's next suggestion,
 *     where their own rules let them be written; where neither is, it is written as before
 * @param respellingFloor 7.26: the score the next suggestion must reach behind such a correction,
 *     in place of [suggestionFloor]: the typed letters are an entry of a word list there, so a
 *     wrong key touched in its middle (about 104 points) is read for the commonest words only.
 *     Up to 60 no word of the four recordings is written differently (`docs/wp27-notes.md`)
 * @param shortWord design 7.27: typed letters of two or three that are no word of the sentence's
 *     language may be written as a word of that language with one letter replaced by a key beside
 *     it ([ShortWord]). The two numbers below belong to that rule alone
 * @param shortWordSupport 7.27: what the touch must say for the other key, against the typed one.
 *     0.018 is a touch a quarter of the way from the middle of its key to the middle of the key
 *     beside it in the same row (`docs/wp28-notes.md`)
 * @param shortWordCount 7.27: how common the word must be in the lists of the sentence's language, 0 to 255
 * @param swappedLetters design 7.29: typed letters of four or more that are no word may be written as the
 *     word of the pack that has two neighbouring letters of them in the other order ([SwappedLetters])
 * @param swappedCount 7.29: how often the pack must have that word
 * @param swappedTimes 7.29: where the pack has the typed letters themselves, how many times as often it must have
 *     the turned word: the pack was counted on text with slips in it, and a rare word of its own is still a word
 * @param swappedOverSpelling 7.29: the turned word is also written where the engine keeps the typed letters only as a
 *     word of another language's list with a suffix chain behind it (`PersonalEngine.keepsBySpellingAlone`)
 * @param swappedSpellingCount 7.29: how often the pack must have the turned word there
 * @param markedTwins design 7.31: plain letters that are a word are written as their twin with a Swedish `å` or `ä`
 *     where the word before speaks for it ([MarkedTwins])
 * @param twinOfferWithin 7.31: where the typed letters were chosen without a pair, the twin is shown beside them if
 *     the list counts it at most this many points under them
 * @param twinsOfNoWord design 7.34: where the keyboard's own corrector is about to write a Swedish spelling with `å`
 *     or `ä` for plain letters that are a word nowhere and have two or more such spellings, the word before and the
 *     order list choose among them ([MarkedTwins])
 * @param respellingDropped 7.26, a row of the bench that no keyboard asks under: where neither
 *     is written, the typed letters stay
 * @param respellingBySentence 7.26, a row of the bench that no keyboard asks under: such a
 *     correction yields only where the sentence's language does not spell the word so
 * @param overStock 7.26, a row of the bench that no keyboard asks under: every correction of the
 *     keyboard's own yields to the engine's fix
 */
data class FixRule(
    val margin: Double = 3.0,
    val floor: Double = 0.0,
    val twoWrongFrom: Int = Int.MAX_VALUE,
    val threeWrongFrom: Int = Int.MAX_VALUE,
    val startSupport: Double = Double.POSITIVE_INFINITY,
    val tail: Int = 0,
    val ownSupport: Double = 0.0,
    val digits: Boolean = false,
    val mixUpSupport: Double = 0.0,
    val extraSupport: Double = 0.0,
    val extraNearSupport: Double = 0.0,
    val missingSupport: Double = 0.0,
    val lengthChangeFrom: Int = Int.MAX_VALUE,
    val wordSupport: Double = Double.POSITIVE_INFINITY,
    val wordTimes: Double = Double.POSITIVE_INFINITY,
    val otherSentences: Boolean = false,
    val spellingYields: Boolean = false,
    val shortest: Int = 3,
    val restoreMargin: Double = Double.POSITIVE_INFINITY,
    val restoreOtherFrom: Long = Long.MAX_VALUE,
    val names: Boolean = false,
    val nameMargin: Double = 3.0,
    val namesInTypos: Boolean = false,
    val typoBeforeName: Boolean = false,
    val otherLanguageDigits: Boolean = false,
    val otherLanguageSupport: Double = 0.3,
    val otherLanguageAhead: Int = 30,
    val otherLanguageDepth: Double = 0.4,
    val firstSuggestion: Boolean = false,
    val suggestionFloor: Double = 0.0,
    val suggestionPoint: Double = 1.08,
    val suggestionShortest: Int = 3,
    val suggestionWrongShort: Int = 2,
    val suggestionWrongLong: Int = 3,
    val suggestionExtra: Double = 0.05,
    val suggestionExtraNear: Double = 0.2,
    val suggestionMissing: Double = 0.02,
    val suggestionAhead: Double = 0.0,
    val suggestionAnySentence: Boolean = false,
    val suggestionBarSentence: Boolean = false,
    val suggestionOverWords: Boolean = false,
    val respellingYields: Boolean = false,
    val respellingFloor: Double = 60.0,
    val shortWord: Boolean = false,
    val shortWordSupport: Double = 0.018,
    val shortWordCount: Int = 150,
    val swappedLetters: Boolean = false,
    val swappedCount: Long = 100,
    val swappedTimes: Long = 1000,
    val swappedOverSpelling: Boolean = false,
    val swappedSpellingCount: Long = 1000,
    val markedTwins: Boolean = false,
    val twinOfferWithin: Int = 40,
    val twinsOfNoWord: Boolean = false,
    val respellingDropped: Boolean = false,
    val respellingBySentence: Boolean = false,
    val overStock: Boolean = false,
) {
    /** True if plain letters are read as the letters the keyboard lacks ([Meant.restoresOf]). */
    val restores: Boolean get() = restoreMargin != Double.POSITIVE_INFINITY

    /**
     * This rule as a keyboard asks under it since 0.11.0: the names of the pack are read, also
     * where a wrong key is looked for, and a clear typo fix is written before a name; the
     * owner's decisions of 2026-12-11.
     */
    fun withNames(): FixRule = copy(names = true, namesInTypos = true, typoBeforeName = true)

    /**
     * This rule as a keyboard asks under it since 0.12.0: a digit hit for a letter is also read
     * as a letter of a word of another language the keyboard writes (design 7.17).
     */
    fun withOtherLanguageDigits(): FixRule = copy(otherLanguageDigits = true)

    /**
     * This rule as a keyboard asks under it since 0.14.0: letters that are no word may be written
     * as the keyboard's own first suggestion (design 7.20).
     */
    fun withFirstSuggestion(): FixRule = copy(firstSuggestion = true)

    /**
     * This rule as a keyboard asks under it since 0.20.0: a correction of the keyboard's own that
     * only respells the typed letters yields to the engine's fix and to the next suggestion (design 7.26).
     */
    fun withStockRule(): FixRule = copy(respellingYields = true)

    /**
     * This rule as a keyboard asks under it since 0.21.0: a word of two or three letters that is no
     * word of the sentence's language is read as a common word one neighbouring key away (design 7.27).
     */
    fun withShortWords(): FixRule = copy(shortWord = true)

    /**
     * This rule as a keyboard asks under it since 0.21.2: letters that are no word are read as the
     * common word with two neighbouring letters in the other order (design 7.29).
     */
    fun withSwappedLetters(): FixRule = copy(swappedLetters = true)

    /**
     * This rule as a keyboard asks under it since 0.21.3: the turned word is also written over a
     * reading of the typed letters by spelling alone (design 7.29).
     */
    fun withSwapsOverSpelling(): FixRule = copy(swappedOverSpelling = true)

    /**
     * This rule as a keyboard asks under it since 0.23.0: a plain `a` is read as a Swedish `å` or `ä`
     * where the letters are a word and the word before speaks for the marked one (design 7.31).
     */
    fun withMarkedTwins(): FixRule = copy(markedTwins = true)

    /**
     * This rule as a keyboard asks under it since 0.25.0: plain letters that are a word nowhere, for which the
     * keyboard's own corrector was about to write one of several spellings with `å` or `ä`, are written as the
     * spelling the word before or the order list speaks for (design 7.34).
     */
    fun withTwinsOfNoWord(): FixRule = copy(twinsOfNoWord = true)

    /** How many letters of a word of [length] typed letters may be wrong. */
    fun mostWrong(length: Int): Int = if (length >= threeWrongFrom) 3 else if (length >= twoWrongFrom) 2 else 1

    companion object {
        /** One wrong letter, and nothing but how common the fixes are decides. */
        val ONE_LETTER = FixRule()

        /**
         * With touch points: two wrong letters from four typed letters, three from eight, a word
         * of the pack has to clear the floor, and a typo that still begins a word is fixed when
         * its tap speaks for it. The numbers come from the measurement in docs/wp7-notes.md.
         */
        val TAPS = FixRule(margin = 3.0, floor = 0.5, twoWrongFrom = 4, threeWrongFrom = 8, startSupport = 0.3, ownSupport = 0.001)

        /**
         * [TAPS] with the one kind of fix that came out worth switching on: a digit of the
         * number row read as a letter under it. One letter too many did well on the replay of a
         * real recording and changed too many correct words in simulated typing, so it stays
         * off. The counts are in docs/wp8-notes.md. The keyboard still uses [TAPS].
         */
        val MISSED = TAPS.copy(digits = true)

        /**
         * The rule the keyboard uses since 0.8.0: [MISSED], and for typed letters that are a word of
         * the pack the word they may have been meant as, when the tap speaks for it as strongly
         * as a fix for the start of a word needs and that word is written ten times as often.
         * Such a word is offered on the bar and never written by the space ([SpaceRule]): the
         * owner's decision of 2026-12-07, with the counts in docs/wp8-notes.md.
         */
        val KEYBOARD = MISSED.copy(wordSupport = 0.3, wordTimes = 10.0)

        /**
         * [KEYBOARD] with restoring: the rule for a keyboard without keys for some letters of the
         * pack's language, where they are typed as their plain letters. A word of another
         * language is restored outside a sentence of the pack's language too when the restored
         * word is counted 10,000 times: the owner's decision of 2026-12-08, with the counts in
         * docs/wp9-notes.md. It is for a keyboard whose own language is the pack's.
         */
        val PLAIN = KEYBOARD.copy(restoreMargin = 3.0, restoreOtherFrom = 10_000)

        /**
         * [KEYBOARD], and the names of the pack are read: a name typed in one piece with its
         * suffix is answered with its capital and the mark ("ankaraya" as "Ankara'ya"). No
         * keyboard uses it yet; the counts are in docs/wp12-notes.md.
         */
        val NAMES = KEYBOARD.copy(names = true)

        /** [PLAIN] with the names of the pack, as [NAMES] is [KEYBOARD] with them. */
        val PLAIN_NAMES = PLAIN.copy(names = true)
    }
}

/**
 * What the typed letters may have been meant as. The engine knows no keyboard; whoever knows
 * the keys, and where they were touched, answers this.
 */
interface Meant {
    /** For the letter [typed] at [index] of the word: its alternatives, never itself, best supported first. */
    fun at(index: Int, typed: Char): List<LetterGuess>

    /** The rule that goes with this kind of evidence. */
    val rule: FixRule

    /** The first this many letters came from a tapped suggestion: none of them is replaced or dropped, and none is added between them. */
    val keptLetters: Int get() = 0

    /**
     * The letters [typed] may stand for because the keyboard has no key for them ("ö" for "o");
     * "" if none, and always "" under a rule that does not restore ([FixRule.restores]). Unlike
     * the guesses of [at] this is no mistake of the typist and needs no evidence.
     */
    fun restoresOf(typed: Char): String = ""

    /**
     * How far below the middle of its own key the digit [typed] at [index] was touched, in row
     * gaps (negative above the middle); null where nothing says: no touch point, no picture of
     * the digit keys, or [typed] is no digit.
     */
    fun digitDepth(index: Int, typed: Char): Double? = null

    /**
     * True if the letter at [index] has a touch point: then the guesses of [at] say something
     * about this touch, and not only which keys lie around the letter's own.
     */
    fun hasTouch(index: Int): Boolean = false
}
