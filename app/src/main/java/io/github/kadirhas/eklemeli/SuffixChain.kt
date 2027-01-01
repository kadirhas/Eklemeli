// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import android.content.Context
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.latin.DictionaryFacilitator
import helium314.keyboard.latin.NgramContext
import helium314.keyboard.latin.common.StringUtils
import helium314.keyboard.latin.common.decapitalize
import helium314.keyboard.latin.define.DebugFlags
import helium314.keyboard.latin.define.DecoderSpecificConstants
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import helium314.keyboard.latin.utils.DeviceProtectedUtils
import helium314.keyboard.latin.utils.Log
import io.github.kadirhas.eklemeli.recording.Recording
import suffixchain.engine.Capitals
import suffixchain.engine.CompiledPack
import suffixchain.engine.EngineOptions
import suffixchain.engine.FirstSuggestion
import suffixchain.engine.LetterSwaps
import suffixchain.engine.MarkedTwins
import suffixchain.engine.Names
import suffixchain.engine.NextWordGuesses
import suffixchain.engine.NextWords
import suffixchain.engine.PackScale
import suffixchain.engine.PersonalEngine
import suffixchain.engine.PersonalTable
import suffixchain.engine.PlainLetters
import suffixchain.engine.Sentences
import suffixchain.engine.ShortWord
import suffixchain.engine.SwappedLetters
import suffixchain.engine.Suggestion
import suffixchain.engine.SuffixEngine
import suffixchain.engine.TwinOrder
import suffixchain.engine.WordReadings
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Eklemeli's suffix engine as the keyboard sees it: one language pack, loaded once in the
 * background, and the table of what the user has taught it. Until the pack is loaded, and
 * whenever it cannot be loaded, every question is answered with "nothing", and the keyboard
 * behaves like HeliBoard.
 */
object SuffixChain {
    /**
     * A word "usually ends" at a form when it ends there this often. Every tap gets its space
     * (design 7.19); the share decides what the bar's third slot shows behind that space.
     */
    const val USUALLY_ENDS_SHARE = 0.5

    /** Marks a suggestion as coming from the suffix engine. It is never asked for suggestions itself. */
    @JvmField
    val SOURCE: Dictionary = Dictionary.PhonyDictionary("suffix_chain")

    /** Marks a word that only fills an otherwise empty slot and is not a word of the pack's language. */
    @JvmField
    val FILL_SOURCE: Dictionary = Dictionary.PhonyDictionary("suffix_chain_fill")

    /**
     * Marks a guess for the next word from a table of word pairs (design 7.21) that is a word of
     * the pack: tapped, it follows the chain rule. It is never asked for suggestions itself.
     */
    @JvmField
    val NEXT_SOURCE: Dictionary = Dictionary.PhonyDictionary("suffix_chain_next")

    /** Marks any other guess from a table of word pairs: tapped, it is picked like one of HeliBoard's own guesses. */
    @JvmField
    val NEXT_OTHER_SOURCE: Dictionary = Dictionary.PhonyDictionary("suffix_chain_next_other")

    /**
     * Marks a guess from the two words before (design 7.33) that is a word of the pack: the twin
     * of [NEXT_SOURCE], tapped like it. The recording tells the two apart.
     */
    @JvmField
    val NEXT_TWO_SOURCE: Dictionary = Dictionary.PhonyDictionary("suffix_chain_next_two")

    /** Marks any other guess from the two words before: the twin of [NEXT_OTHER_SOURCE]. */
    @JvmField
    val NEXT_TWO_OTHER_SOURCE: Dictionary = Dictionary.PhonyDictionary("suffix_chain_next_two_other")

    private const val TAG = "SuffixChain"
    private const val ASSET_DIRECTORY = "suffixchain"
    private const val PACK_SUFFIX = ".pack"
    private const val NEXT_SUFFIX = ".next"

    /** The order list of design 7.34, beside the Swedish table of word pairs. */
    private const val TWIN_ORDER = "${MarkedTwins.LANGUAGE}.order"

    /** How much text before the cursor the keyboard asks a field for: a text this long may begin inside a word. */
    private const val TEXT_BEFORE_CURSOR = DecoderSpecificConstants.DICTIONARY_MAX_WORD_LENGTH
    private const val PERSONAL_FILE = "suffixchain_personal.tsv"
    private const val SAVE_DELAY_SECONDS = 3L

    /** More than the bar shows, so that duplicates of HeliBoard's own suggestions can be dropped. */
    private const val CANDIDATES = 6

    private class Loaded(val engine: SuffixEngine, val personal: PersonalEngine, val locale: Locale, val personalFile: File?) {
        /** How often the pack counts its most common word: the top of the scale for [languageCount]. */
        val topCount: Long by lazy { engine.commonWords(1).firstOrNull()?.let(engine::wordCount) ?: 0L }
    }

    @Volatile
    private var loaded: Loaded? = null

    /** The tables of word pairs of the languages that have one; null while there is none. */
    @Volatile
    private var nextTables: NextWordGuesses? = null

    /**
     * For Swedish letters that are a word nowhere: which of their spellings with `å` or `ä` text
     * has more often (design 7.34); without a line while the file is not read or could not be.
     */
    @Volatile
    private var twinOrder: TwinOrder = TwinOrder.NONE

    /** For tests: stands in for the setting "Block offensive words". */
    @Volatile
    private var pinnedBlockOffensive: Boolean? = null
    private val started = AtomicBoolean(false)

    /** HeliBoard's dictionaries: they say what is a word of another language and which language the sentence is in. */
    @Volatile
    private var dictionaries: DictionaryFacilitator? = null

    /** The letter keys on screen as fingers hit them; null until a keyboard is shown. */
    @Volatile
    private var keyboardPicture: KeyboardPicture? = null

    /** Of the Swedish `å` and `ä` the letters the last page with letters had no key for (design 7.31). */
    @Volatile
    private var twinLetters: String = ""

    /**
     * For the recording mode: the strings the engine asked "is this a word of another enabled
     * language" about, each with the answer it got, since [takeAsked] was last called. Filled
     * only while a recording is live, by whoever asks: the answer for the bar, the question
     * whether the space keeps a word, a word being learned.
     */
    private val asked = LinkedHashMap<String, Boolean>()

    /** The questions asked since the last call, with their answers; they are handed over once. */
    fun takeAsked(): List<Pair<String, Boolean>> = synchronized(asked) {
        asked.toList().also { asked.clear() }
    }

    /**
     * As [asked], for the engine's other question about a word of another enabled language: is
     * it, in small letters as it stands, a common word there ([otherSmallWords])? Asked about a
     * name of the pack, to decide whether the space writes the name.
     */
    private val askedSmall = LinkedHashMap<String, Boolean>()

    /** As [takeAsked], for the questions "is this a common word of another language in small letters". */
    fun takeAskedSmall(): List<Pair<String, Boolean>> = synchronized(asked) {
        askedSmall.toList().also { askedSmall.clear() }
    }

    /**
     * As [asked], for the engine's third question about a word of another enabled language: how
     * common is it there ([otherWordCounts])? Asked about two readings of typed text with a digit
     * that the tap leaves open (design 7.17).
     */
    private val askedCounts = LinkedHashMap<String, Int>()

    /** As [takeAsked], for the questions "how common is this word in another language". */
    fun takeAskedCounts(): List<Pair<String, Int>> = synchronized(asked) {
        askedCounts.toList().also { askedCounts.clear() }
    }

    /** For tests: a picture that the keyboard does not replace. */
    @Volatile
    private var pinnedPicture: KeyboardPicture? = null

    /** For tests: a letter table that decides instead of any picture, as before touch points counted. */
    @Volatile
    private var pinnedSwaps: LetterSwaps? = null

    private val saver: ScheduledExecutorService by lazy {
        Executors.newSingleThreadScheduledExecutor { task -> Thread(task, "SuffixChainSaver").apply { isDaemon = true } }
    }
    private val savePending = AtomicBoolean(false)

    /** Loads the pack on a background thread. Safe to call any number of times. */
    @JvmStatic
    fun start(context: Context) {
        if (!started.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        Thread({ loadFrom(appContext, ASSET_DIRECTORY) }, "SuffixChainLoader").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
        }.start()
    }

    /** Never throws: a missing or damaged pack only means there are no suffix suggestions. */
    internal fun loadFrom(context: Context, assetDirectory: String) {
        try {
            val name = context.assets.list(assetDirectory)?.firstOrNull { it.endsWith(PACK_SUFFIX) }
            if (name == null) {
                Log.w(TAG, "no language pack in assets/$assetDirectory")
                return
            }
            val startMillis = System.currentTimeMillis()
            // The pack is stored uncompressed in the APK, so it can be mapped without copying.
            val pack = context.assets.openFd("$assetDirectory/$name").use { descriptor ->
                FileInputStream(descriptor.fileDescriptor).channel.use { channel ->
                    CompiledPack.open(channel.map(FileChannel.MapMode.READ_ONLY, descriptor.startOffset, descriptor.length))
                }
            }
            val engine = SuffixEngine(pack, EngineOptions(slots = CANDIDATES))
            val personalFile = DeviceProtectedUtils.getFilesDir(context)?.let { File(it, PERSONAL_FILE) }
            val table = readTable(personalFile)
            engine.commonWords(1) // found once here, so that the first empty bar does not wait for it
            loaded = Loaded(engine, PersonalEngine(engine, table, CANDIDATES), Locale.forLanguageTag(pack.language), personalFile)
            Log.i(TAG, "loaded $name: ${pack.formCount} forms for '${pack.language}', ${table.wordCount} own words, " +
                "in ${System.currentTimeMillis() - startMillis} ms")
        } catch (e: Exception) {
            Log.w(TAG, "language pack not loaded, continuing without suffix suggestions", e)
            return
        }
        // The tables of word pairs come after the pack, which the bar needs first. Like the pack
        // they are stored uncompressed and mapped.
        try {
            val startMillis = System.currentTimeMillis()
            val names = context.assets.list(assetDirectory)?.filter { it.endsWith(NEXT_SUFFIX) }?.sorted() ?: emptyList()
            val tables = openTables(names) { name ->
                context.assets.openFd("$assetDirectory/$name").use { descriptor ->
                    FileInputStream(descriptor.fileDescriptor).channel.use { channel ->
                        channel.map(FileChannel.MapMode.READ_ONLY, descriptor.startOffset, descriptor.length)
                    }
                }
            }
            nextTables = if (tables.isEmpty()) null else NextWordGuesses(tables)
            Log.i(TAG, "loaded ${tables.size} tables of word pairs (${tables.joinToString { "${it.language}: ${it.pairCount} pairs" }}) " +
                "in ${System.currentTimeMillis() - startMillis} ms")
        } catch (e: Exception) {
            Log.w(TAG, "the tables of word pairs were not loaded, continuing without their guesses", e)
        }
        // The order list for the Swedish twins of letters that are no word: a small text file beside the tables.
        twinOrder = readOrder {
            if (context.assets.list(assetDirectory)?.contains(TWIN_ORDER) == true) context.assets.open("$assetDirectory/$TWIN_ORDER") else null
        }
    }

    /**
     * Reads the order list of design 7.34 from what [open] gives; null stands for a file that is
     * not there. A list that is missing or cannot be read is logged once and taken as empty: the
     * rule then chooses by the word before and by the list's count alone.
     */
    internal fun readOrder(open: () -> InputStream?): TwinOrder = try {
        val stream = open()
        if (stream == null) {
            Log.w(TAG, "no order list $TWIN_ORDER, continuing without it")
            TwinOrder.NONE
        } else {
            stream.bufferedReader(Charsets.UTF_8).useLines { TwinOrder.read(it) }
        }
    } catch (e: Exception) {
        Log.w(TAG, "the order list $TWIN_ORDER was not read, continuing without it", e)
        TwinOrder.NONE
    }

    /**
     * Opens the tables of word pairs named [names], each by itself: a table that is damaged or
     * cannot be read is logged and left out, and the others answer.
     */
    internal fun openTables(names: List<String>, open: (String) -> ByteBuffer): List<NextWords> = names.mapNotNull { name ->
        try {
            NextWords.open(open(name))
        } catch (e: Exception) {
            Log.w(TAG, "the table of word pairs $name was not loaded", e)
            null
        }
    }

    private fun readTable(file: File?): PersonalTable {
        if (file == null || !file.isFile) return PersonalTable()
        return try {
            file.inputStream().use { PersonalTable.read(it) }
        } catch (e: Exception) {
            Log.w(TAG, "the personal table could not be read, starting with an empty one", e)
            PersonalTable()
        }
    }

    /** Called once by the keyboard with the dictionaries it types with. */
    @JvmStatic
    fun setDictionaries(facilitator: DictionaryFacilitator?) {
        dictionaries = facilitator
    }

    /** The language of the loaded pack, or null while there is none. */
    @JvmStatic
    val locale: Locale? get() = loaded?.locale

    /** True when the pack is loaded, the setting is on, and the pack's language is being typed. */
    @JvmStatic
    fun isActiveFor(locales: Collection<Locale>, enabledBySetting: Boolean): Boolean {
        val language = loaded?.locale?.language ?: return false
        return enabledBySetting && locales.any { it.language == language }
    }

    /** [isActiveFor] for the keyboard's main language and its added ones. */
    @JvmStatic
    fun isActiveFor(mainLocale: Locale, secondaryLocales: Collection<Locale>, enabledBySetting: Boolean): Boolean =
        isActiveFor(secondaryLocales + mainLocale, enabledBySetting)

    /**
     * True when a tap on [info] follows the chain rule (stay open, or end the word with a space).
     * That holds for the engine's own continuations, and for any other suggested word the pack
     * or the user's table knows, such as HeliBoard's spelling corrections and next-word guesses,
     * unless it comes from another language's dictionary. Any other tapped word is written by
     * HeliBoard's own pick, and gets its space at once there as well (design 7.30).
     */
    @JvmStatic
    fun handles(info: SuggestedWordInfo, mainLocale: Locale, secondaryLocales: Collection<Locale>, enabledBySetting: Boolean): Boolean {
        if (info.sourceDict === SOURCE || info.sourceDict === NEXT_SOURCE || info.sourceDict === NEXT_TWO_SOURCE) return true
        val current = loaded ?: return false
        if (info.sourceDict === FILL_SOURCE || info.sourceDict === NEXT_OTHER_SOURCE || info.sourceDict === NEXT_TWO_OTHER_SOURCE) return false
        if (!isActiveFor(secondaryLocales + mainLocale, enabledBySetting)) return false
        if (info.isKindOf(SuggestedWordInfo.KIND_APP_DEFINED)) return false
        val sourceLanguage = info.sourceDict.mLocale?.language
        if (sourceLanguage != null && sourceLanguage != current.locale.language) return false
        return current.personal.knows(info.word)
    }

    /**
     * The keyboard on screen is [keyboard]: its letter keys say what a touch may have been meant as.
     * A page without letters (symbols, digits) shown over a keyboard that lacks letters of the
     * pack's language leaves that keyboard's picture in place: a word that ends with a space
     * pressed on that page was typed on the letters, and so was a restore taken back there.
     * Over a keyboard with every letter such a page takes the picture's place, as before
     * letters were restored. Which of the Swedish letters have no key ([markedTwin]) is always
     * what the last page with letters said.
     */
    @JvmStatic
    fun useKeyboard(keyboard: Keyboard) {
        if (pinnedPicture != null) return
        val current = loaded ?: return
        val letters = keyboard.mId.element.isAlphabet
        if (!letters && keyboardPicture?.rule?.restores == true) return
        // The pack names the letters a keyboard may lack; the picture keeps those this one has no key for.
        val picture = KeyboardLetters.pictureOf(keyboard, current.locale, current.engine.plainLetters)
        keyboardPicture = picture
        if (letters) twinLetters = picture.twinLetters
    }

    /**
     * Longer forms of the word being typed, and where they come from. Typed letters that are no
     * known word are also looked up with letters changed into what they may have been meant as,
     * judged by where each was touched. A word that HeliBoard's own dictionaries of the pack's
     * language have is said to be one: the engine leaves it unless the pack counts it too, and
     * then only names the far more common word it may have been meant as
     * ([PersonalEngine.Answer.typedIsWord]).
     *
     * @param points where the letters were touched; null if that is not known
     * @param packSentence true if the words before show that the sentence is in the pack's
     *     language ([wordsBeforeShowPackLanguage])
     */
    @JvmOverloads
    fun answer(typed: String, points: TouchPoints? = null, packSentence: Boolean = false): PersonalEngine.Answer {
        val current = loaded ?: return NOTHING
        val inDictionary = isWordOfDictionaries(typed, current)
        // A letter table pinned by a test has no touch points: a dictionary word gets no evidence, as before.
        val meant = if (inDictionary && pinnedSwaps != null) null else pinnedSwaps ?: (pinnedPicture ?: keyboardPicture)?.let { picture ->
            // Distances only, never letters, and only in debug mode: to check where taps land.
            if (points != null && DebugFlags.DEBUG_ENABLED) Log.d(TAG, "tap offsets: " + picture.offsets(points, typed))
            picture.reading(points, typed)
        }
        // The recorder keeps what is asked here only for letters that were typed (design 7.23).
        val recorded = Recording.asksAbout(typed)
        return current.personal.suggest(
            typed, sentenceIsInPackLanguage(current), otherWords(current, recorded), meant, packSentence, inDictionary,
            otherSmallWords(current, recorded), otherWordCounts(current, recorded),
        )
    }

    /**
     * True if one of the words before the one being typed, in the same sentence, is a word of
     * the pack's language and of no other enabled language ("geliyorum", not "ben", which is
     * also Swedish). A word of the pack's language is one the pack or the user's table has, or
     * one of HeliBoard's dictionaries of that language, names included. Then the sentence is taken to be in the pack's language, and a word of
     * another language no longer holds back a fix for a typo that begins a word of the pack.
     * False at the start of a sentence: there is nothing to go by yet.
     */
    fun wordsBeforeShowPackLanguage(wordsBefore: NgramContext): Boolean {
        val current = loaded ?: return false
        // Not a question for the recording: a word before the cursor need not have been typed.
        val isOtherWord = otherWords(current, forRecording = false)
        for (n in 1..wordsBefore.prevWordCount) {
            if (wordsBefore.isNthPrevWordBeginningOfSentence(n)) return false
            val word = wordsBefore.getNthPrevWord(n)?.toString() ?: continue
            // The pack has no names; HeliBoard's dictionaries of the pack's language do ("Hayriye").
            val ofPackLanguage = current.personal.knows(word) || isWordOfDictionaries(word, current)
            if (ofPackLanguage && !isOtherWord(word.lowercase(current.locale))) return true
        }
        return false
    }

    /**
     * True if HeliBoard's dictionaries of the pack's language, without the typing history, have
     * [typed]: as typed, in small letters, or with only its first letter capital, as names are
     * stored ("kerem" and "KEREM" are the name "Kerem").
     */
    private fun isWordOfDictionaries(typed: String, current: Loaded): Boolean {
        val facilitator = dictionaries ?: return false
        val small = typed.lowercase(current.locale)
        return listOf(typed, small, StringUtils.capitalizeFirstCodePoint(small, current.locale)).distinct()
            .any { facilitator.isWordOfDictionaries(it, current.locale) }
    }

    @JvmStatic
    fun suggest(typed: String): List<Suggestion> = answer(typed).suggestions

    /**
     * What [answer] tells the engine about [typed], for the recording mode (design 7.12): HeliBoard's
     * dictionaries of the pack's language have it; it is a word of another enabled language; the
     * bar's language is the pack's.
     */
    fun factsForRecording(typed: String): Triple<Boolean, Boolean, Boolean> {
        val current = loaded ?: return Triple(false, false, false)
        return Triple(
            isWordOfDictionaries(typed, current), otherWords(current, forRecording = false)(typed.lowercase(current.locale)),
            sentenceIsInPackLanguage(current),
        )
    }

    /**
     * For the recording: what [keyboard] lacks of the letters the pack names, as
     * [PlainLetters.encode] writes them ("" if nothing, and without a pack), and whether the
     * keyboard's own language is the pack's. As the engine is told for a word typed on it.
     */
    @JvmStatic
    fun keyboardForRecording(keyboard: Keyboard): Pair<String, Boolean> {
        val current = loaded ?: return "" to true
        val picture = pinnedPicture ?: KeyboardLetters.pictureOf(keyboard, current.locale, current.engine.plainLetters)
        return PlainLetters.encode(picture.lacking) to picture.ownLanguage
    }

    /** True if [word] is a complete word of the pack's language, in any capitalisation. */
    @JvmStatic
    fun knows(word: String): Boolean = loaded?.personal?.knows(word) ?: false

    /**
     * How common [word] is in the pack's language, on the dictionaries' scale of 0 to 255 (design
     * 7.22): the pack's own count through [PackScale]; [PackScale.KNOWN] for a word the pack does
     * not count but the engine reads (a taught stem with its suffixes) or, with [inDictionaries],
     * the language's main dictionary has; -1 for a word the language lacks. Null without a pack
     * and for a language that is not the pack's: there the dictionary's own count holds.
     */
    @JvmStatic
    fun languageCount(word: String, locale: Locale, inDictionaries: Boolean): Int? {
        val current = loaded ?: return null
        if (current.locale.language != locale.language) return null
        val count = current.engine.wordCount(word)
        return PackScale.of(count, current.topCount, count == 0L && (inDictionaries || current.personal.knows(word)))
    }

    /**
     * True if [word] is in the pack itself. A stem from another language stays a word of that
     * language whatever suffixes it carries, which matters for its capital letter ("Issue").
     */
    fun isWordOfPack(word: String): Boolean = loaded?.engine?.knows(word) ?: false

    /** True if [word] is the beginning of a word in the pack itself. */
    fun mayBecomeWordOfPack(word: String): Boolean = loaded?.engine?.suggest(word)?.isNotEmpty() ?: false

    /**
     * For the spell checker, which by itself only asks the dictionary of [locale]: true if
     * [word] is right all the same. That is a word of the pack, a word or a form of a stem the
     * user has taught, a name of the pack as the rule writes it ("Ankara'ya", design 7.16), and,
     * when [locale] is the language the keyboard types, a word of any other language added to
     * that keyboard.
     */
    @JvmStatic
    fun acceptsSpelling(word: String, locale: Locale): Boolean {
        val current = loaded ?: return false
        val facilitator = dictionaries
        val settings = Settings.getValues()
        val typed = if (facilitator != null && facilitator.mainLocale.language == locale.language) {
            (settings?.mSecondaryLocales ?: emptyList()) + facilitator.mainLocale
        } else {
            listOf(locale)
        }
        if (facilitator != null && typed.size > 1 && facilitator.isValidSpellingWord(word)) return true
        if (!isActiveFor(typed, settings?.mSuffixSuggestionsEnabled ?: true)) return false
        // A name of the pack as the rule writes it, with its capital and its mark ("Ankara'ya"), is spelled right.
        return current.engine.knows(word) || current.personal.keepsAsTyped(word, false, NO_WORD) || current.personal.isNameForm(word)
    }

    /**
     * True when the word usually ends at [form]. Behind the space of a tap the bar then shows two
     * longer forms and a guess for the next word; behind any other form it shows three longer
     * forms. A space deleted to go on with the word lowers the share for that form.
     */
    @JvmStatic
    fun usuallyEndsAfter(form: String): Boolean {
        val current = loaded ?: return false
        return current.personal.endShare(form, sentenceIsInPackLanguage(current), otherWords(current)) >= USUALLY_ENDS_SHARE
    }

    /**
     * True if the tapped word [picked] is one of the longer forms offered for [form]. Right
     * after an automatic space only such a tap goes on with the word; any other tapped word,
     * such as a fill word, is the next word. A form with the mark goes on with its name
     * ("Ankara'ya" after "Ankara", "Ankara'daki" after "Ankara'da").
     */
    @JvmStatic
    fun continues(form: String, picked: String): Boolean {
        val current = loaded ?: return false
        // A name's form goes on with the forms the rule with names reads: the keyboard's reading, without touch points.
        // Any other form is asked as before names were read.
        val meant = if (current.personal.isNameForm(form)) pinnedSwaps ?: (pinnedPicture ?: keyboardPicture)?.reading(null, form) else null
        return current.personal.continues(form, picked, sentenceIsInPackLanguage(current), otherWords(current), meant)
    }

    /**
     * True if [correction] has fewer marks than [typed] ("Ankarada" for "Ankara'da", "mergei"
     * and "merge" for "merge'i"): the mark between a name and its suffixes, which the loaded
     * pack names. A typed mark is never taken out, by any correction and for any word (design
     * 7.16), so such a correction of the keyboard's own is none.
     */
    @JvmStatic
    fun dropsMark(typed: String, correction: String): Boolean {
        val mark = loaded?.engine?.names?.mark ?: return false
        return correction.count { it == mark } < typed.count { it == mark }
    }

    /**
     * True if [correction] makes several words of the one word [typed]. The space does not write
     * such a correction of the keyboard's own while the pack is on; the bar still offers it
     * (docs/wp31-notes.md: on six recordings the space wrote one three times and all were taken back).
     */
    @JvmStatic
    fun splitsWord(typed: String, correction: String): Boolean =
        correction.any { it.isWhitespace() } && typed.none { it.isWhitespace() }

    /** True if the keyboard on screen has no key for some letter of the pack's language, so that plain letters are read as those letters. */
    @JvmStatic
    fun keyboardLacksLetters(): Boolean = pinnedSwaps == null && (pinnedPicture ?: keyboardPicture)?.rule?.restores == true

    /**
     * True if [typed] must not be auto-corrected: the user wrote it before, or it is a word of
     * another language with suffixes of the pack's language ("branchten"). On a keyboard that
     * lacks letters of the pack's language, a word the space will write with those letters
     * restored is not kept, and a word whose restore was taken back always is. A word that reads
     * as a name of the pack and whose fix was taken back is kept on every keyboard.
     *
     * @param points where the letters were touched; null if that is not known
     * @param packSentence true if the words before show that the sentence is in the pack's language
     */
    @JvmOverloads
    fun keepsAsTyped(typed: String, points: TouchPoints? = null, packSentence: Boolean = false): Boolean {
        val current = loaded ?: return false
        // Every keyboard asks with its reading: it says whether letters are restored and whether names are read.
        val meant = pinnedSwaps ?: (pinnedPicture ?: keyboardPicture)?.reading(points, typed)
        return current.personal.keepsAsTyped(typed, sentenceIsInPackLanguage(current), otherWords(current, Recording.asksAbout(typed)), meant, packSentence)
    }

    /**
     * What [suggestionFix] answers about the word it looked at: how strongly the touches speak for
     * reading the typed letters as [word] ([support]; 0 if they cannot be read so), how common the
     * lists of the other languages count it ([count], 0 to 255) and whether the space may write it.
     */
    class SuggestionFix(val word: String, val support: Double, val count: Int, val writes: Boolean)

    /** The typed letters and the word [suggestionFix] last said yes to: what [fixTakenBack] knows this rule's fix by. */
    @Volatile
    private var lastSuggestionFix: Pair<String, String>? = null

    /**
     * Letters that are no word (design 7.20): what the touches and its count say about writing
     * [candidate], the first suggestion of the keyboard's own list, for [typed]; null where the
     * rule is not asked at all. It is not asked for letters that are a word of a list of an enabled language, for letters
     * the engine knows something for or has a fix of its own for, for letters taken back before,
     * in a sentence the words before show to be in the pack's language, or where the bar goes by
     * the pack's language. Where it is asked, the answer says whether the space may write the
     * word ([SuggestionFix.writes]). The conditions of the space itself are the caller's
     * (`SpaceRule.mayWrite`), and so is making sure that [candidate] comes from a list of another
     * language than the pack's: its count is asked of those lists here, and a word they do not
     * have is never written.
     *
     * @param second the suggestion behind [candidate], if any
     * @param points where the letters of [typed] were touched; null if that is not known
     * @param packSentence true if the words before show that the sentence is in the pack's language
     * @param answer the engine's answer for the same letters: it is not asked a second time
     * @param behindRespelling HeliBoard's own correction respells [typed] and [candidate] is the suggestion behind it (design 7.26)
     */
    fun suggestionFix(
        typed: String, candidate: String, second: String?, points: TouchPoints?, packSentence: Boolean, answer: PersonalEngine.Answer,
        behindRespelling: Boolean = false,
    ): SuggestionFix? {
        val current = loaded ?: return null
        val meant = pinnedSwaps ?: (pinnedPicture ?: keyboardPicture)?.reading(points, typed) ?: return null
        val rule = meant.rule
        if (!rule.firstSuggestion) return null
        // A fix of the engine's own, written or held back, and two words it does not decide between (design 7.17) stay the engine's.
        if (answer.clearFix() != null || answer.otherLanguage) return null
        // Not questions for the recording: they are asked for this rule, not by the engine.
        val isOtherWord = otherWords(current, forRecording = false)
        val counts = otherWordCounts(current, forRecording = false)
        // Asked in small letters by the pack's rules and letter by letter: by Turkish rules the capital `I` of
        // `Its` becomes `ı`, and no English list has `ıts`.
        val listed = isWordOfDictionaries(typed, current) || isOtherWord(typed.lowercase(current.locale)) || isOtherWord(small(typed))
        val facts = FirstSuggestion.Facts(
            typedIsWordOfAList = listed,
            engineKnowsTyped = FirstSuggestion.engineKnows(answer, keepsAsTyped(typed, points, packSentence)),
            leftAlone = current.personal.isLeftAlone(typed),
            packSentence = packSentence,
            barInPackLanguage = sentenceIsInPackLanguage(current),
            typedCount = if (listed && rule.suggestionOverWords) counts(small(typed)) else 0,
            behindRespelling = behindRespelling,
        )
        if (!FirstSuggestion.asks(typed, rule, facts)) return null
        val count = counts(small(candidate))
        val behind = if (second != null && rule.suggestionAhead > 0.0) second to counts(small(second)) else null
        val reading = FirstSuggestion.writes(typed, candidate, count, meant, facts, behind)
            ?: return SuggestionFix(candidate, WordReadings.of(typed, candidate, meant)?.support ?: 0.0, count, writes = false)
        lastSuggestionFix = typed to candidate
        return SuggestionFix(candidate, reading.support, count, writes = true)
    }

    /**
     * Two or three letters that are no word of the language the sentence is read as (design 7.27):
     * the common word of that language with one letter replaced by a key beside it, where the
     * touch of that letter leans towards the other key; in small letters, else null. Asked where
     * neither the engine nor HeliBoard's corrector writes another word; the conditions of the
     * space itself are the caller's. Letters taken back before stay, and so do letters the engine
     * keeps as typed or has a fix of its own for. In a sentence of the pack's language a complete
     * word of the pack is a word.
     *
     * @param answer the engine's answer for the same letters
     */
    fun shortWordFix(typed: String, points: TouchPoints?, packSentence: Boolean, answer: PersonalEngine.Answer): String? {
        val current = loaded ?: return null
        val facilitator = dictionaries ?: return null
        val meant = pinnedSwaps ?: (pinnedPicture ?: keyboardPicture)?.reading(points, typed) ?: return null
        if (!meant.rule.shortWord || typed.length !in ShortWord.SHORTEST..ShortWord.LONGEST) return null
        val facts = ShortWord.Facts(
            leftAlone = current.personal.isLeftAlone(typed), keptAsTyped = keepsAsTyped(typed, points, packSentence),
            engineDecides = answer.clearFix() != null || answer.otherLanguage,
        )
        // The language the bar goes by is the reading of the sentence (design 7.22).
        val sentence = facilitator.currentLocale
        val inPackLanguage = sentence.language == current.locale.language
        val word = ShortWord.fix(typed, meant, facts) { asked ->
            val counted = facilitator.mainDictionaryFrequency(asked, sentence)
            // A complete word of the pack that the language's list does not count is a word, too rare to be written.
            if (counted >= 0) counted else if (facilitator.isValidWord(asked, sentence) || (inPackLanguage && current.personal.knows(asked))) 0 else -1
        } ?: return null
        lastSuggestionFix = typed to word
        return word
    }

    /**
     * Letters that are no word, with two neighbouring letters in the wrong order (design 7.29):
     * the word of the pack they are with that pair turned, in small letters, else null. Asked
     * where nothing above writes another word; the conditions of the space itself are the
     * caller's. Not asked for letters that are a word of a list of an enabled language, that the
     * engine reads as they are ([SwappedLetters.engineKnows]: a guess at a name a key away, which
     * it was not sure enough to write, does not count) or has a fix of its own for, or that were
     * taken back before, and only where the bar goes by the pack's language. Since 0.21.3 letters
     * the engine keeps as typed only as a word of another language's list with a chain behind it
     * are asked about too, and there the turned word must be one of the very common ones.
     *
     * @param answer the engine's answer for the same letters
     */
    fun swappedFix(typed: String, points: TouchPoints?, packSentence: Boolean, answer: PersonalEngine.Answer): String? {
        val current = loaded ?: return null
        val rule = (pinnedSwaps ?: (pinnedPicture ?: keyboardPicture)?.reading(points, typed) ?: return null).rule
        if (!rule.swappedLetters || typed.length < SwappedLetters.SHORTEST) return null
        val count = { word: String -> current.engine.wordCount(word) }
        // The pack first: most letters have no such word, and then nobody else needs to be asked anything.
        if (SwappedLetters.fix(typed, rule, SwappedLetters.Facts(), count) == null) return null
        // Not a question for the recording: it is asked for this rule, not by the engine.
        val isOtherWord = otherWords(current, forRecording = false)
        val keeps = keepsAsTyped(typed, points, packSentence)
        val bySpelling = keeps && rule.swappedOverSpelling && keepsBySpellingAlone(current, typed, points, packSentence)
        val facts = SwappedLetters.Facts(
            leftAlone = current.personal.isLeftAlone(typed),
            engineKnows = SwappedLetters.engineKnows(answer, keeps, bySpelling) || answer.clearFix() != null || answer.otherLanguage,
            wordOfAList = isWordOfDictionaries(typed, current) || isOtherWord(typed.lowercase(current.locale)) || isOtherWord(small(typed)),
            sentenceInPackLanguage = sentenceIsInPackLanguage(current), bySpellingAlone = bySpelling,
        )
        val word = SwappedLetters.fix(typed, rule, facts, count) ?: return null
        lastSuggestionFix = typed to word
        return word
    }

    /**
     * Swedish `å` and `ä` typed as a plain `a` (design 7.31): what the space makes of [typed]
     * behind the word [before], every word in small letters; null where the rule is not asked.
     * It is asked where Swedish is one of the keyboard's languages with a table of word pairs,
     * and the keyboard on screen has a key for `a` and none for at least one of the two letters.
     * The sentence is Swedish where the reading of 7.22 says so; the word before is clearly
     * Swedish where Swedish is the only language it is common in. The conditions of the space
     * itself are the caller's. Nothing is remembered and nothing left alone: both spellings are
     * words their writer needs, so a twin that was taken back is written again the next time.
     * None of its questions is kept for the recording.
     *
     * Since 0.25.0 (design 7.34) also for letters that are a word of no enabled language, where
     * the keyboard's own [corrector] was about to write one of two or more spellings of them with
     * `å` or `ä`: the answer is then the spelling that the word before speaks for, or the one the
     * order list has first, whatever the sentence's language ([MarkedTwins.Place.CORRECTOR]).
     *
     * @param before the word before as [wordBefore] gives it; null where none can be told
     * @param corrector the keyboard's own correction that the space is about to write; null where it has none
     */
    fun markedTwin(typed: String, before: String?, corrector: String? = null): MarkedTwins.Answer? {
        val current = loaded ?: return null
        val facilitator = dictionaries ?: return null
        val tables = nextTables?.takeIf { MarkedTwins.LANGUAGE in it.languages } ?: return null
        val pinned = pinnedPicture
        val lacking = pinned?.twinLetters ?: twinLetters
        val rule = (pinned ?: keyboardPicture)?.rule ?: return null
        if (lacking.isEmpty() || !rule.markedTwins || typed.length < MarkedTwins.SHORTEST || typed.none { it == MarkedTwins.PLAIN || it == 'A' }) return null
        val enabled = (listOf(facilitator.mainLocale) + (Settings.getValues()?.mSecondaryLocales ?: emptyList()) + current.locale).distinctBy { it.language }
        val swedish = enabled.firstOrNull { it.language == MarkedTwins.LANGUAGE } ?: return null
        val others = enabled.filter { it !== swedish }
        val facts = MarkedTwins.Facts(
            lacking = lacking, before = before, sentenceIsSwedish = facilitator.currentLocale.language == MarkedTwins.LANGUAGE,
            count = { word -> facilitator.mainDictionaryFrequency(word, swedish) },
            weight = { word, next -> tables.weight(MarkedTwins.LANGUAGE, word, next) },
            otherCount = { word -> others.maxOfOrNull { locale -> LanguageReading.spellings(word, locale).maxOf { facilitator.languageCount(it, locale) } } ?: -1 },
            clearlySwedish = { word -> facilitator.languagesWhereCommon(word).let { it.size == 1 && it.first().language == MarkedTwins.LANGUAGE } },
            corrector = corrector, order = twinOrder::of,
        )
        return MarkedTwins.ask(typed, rule, facts)
    }

    /** [keepsAsTyped] is true for [typed] only as a word of another language's list with a chain behind it; asked the same way. */
    private fun keepsBySpellingAlone(current: Loaded, typed: String, points: TouchPoints?, packSentence: Boolean): Boolean {
        val meant = pinnedSwaps ?: (pinnedPicture ?: keyboardPicture)?.reading(points, typed)
        // Not a question for the recording: it is asked for this rule, not by the engine.
        return current.personal.keepsBySpellingAlone(typed, sentenceIsInPackLanguage(current), otherWords(current, forRecording = false), meant, packSentence)
    }

    /** [word] in small letters, letter by letter and by no language's rules, as the lists of the other languages are asked. */
    private fun small(word: String): String = String(CharArray(word.length) { word[it].lowercaseChar() })

    /**
     * Words for slots that would stay empty before a word is typed: the user's most used words
     * that belong to the sentence's language, then, in a sentence of the pack's language, the
     * pack's most frequent words (design 7.19).
     */
    fun fillWords(count: Int): List<String> {
        val current = loaded ?: return emptyList()
        // All the engine keeps as "most used" (it caps the list itself), asked word by word,
        // most used first, and only until enough are found.
        val own = current.personal.topWords(Int.MAX_VALUE).asSequence()
            .filter { belongsToSentence(it, current) }.take(count).toList()
        val common = if (sentenceIsInPackLanguage(current)) current.engine.commonWords(count) else emptyList()
        return (own + common).distinct().take(count)
    }

    /**
     * True if [word], one of the user's own, is a word of the language the sentence is in
     * (design 7.22): the word is common in that language, which is to say within 30 points of
     * its highest count among the keyboard's languages, or no language has it at all (a name, a
     * word of the user's own). A word about as common in two languages belongs to both; `is`,
     * far more common in English than the Turkish word is in Turkish, belongs to English alone.
     *
     * The counts are the facilitator's: the pack's for its own language, with a taught stem as a
     * known word, and the lists' for the others, without the typing history, which holds
     * whatever was typed in a sentence taken as theirs.
     */
    private fun belongsToSentence(word: String, current: Loaded): Boolean {
        val facilitator = dictionaries ?: return true
        val common = facilitator.languagesWhereCommon(word)
        if (common.isEmpty()) return true
        return if (sentenceIsInPackLanguage(current)) common.any { it.language == current.locale.language }
            else facilitator.currentLocale in common
    }

    // ---- the next word from the word before (design 7.21) -------------------------------------

    /** True if [info] is a guess from a table of word pairs, from the word before or from the two words before. */
    @JvmStatic
    fun isFromTable(info: SuggestedWordInfo): Boolean =
        info.sourceDict === NEXT_SOURCE || info.sourceDict === NEXT_OTHER_SOURCE || isFromTwoWords(info)

    /** True if [info] is a guess from the two words before (design 7.33). */
    @JvmStatic
    fun isFromTwoWords(info: SuggestedWordInfo): Boolean = info.sourceDict === NEXT_TWO_SOURCE || info.sourceDict === NEXT_TWO_OTHER_SOURCE

    /**
     * True if [info] is a guess from the two words before that took the first place before a word
     * because it follows them often enough ([SuffixBar.beforeWord]). Its score says so; no other
     * entry of the table has one of the two scores.
     */
    @JvmStatic
    fun tookTheMiddle(info: SuggestedWordInfo): Boolean =
        isFromTwoWords(info) && (info.score == SuffixBar.STRONG_SCORE || info.score == SuffixBar.STRONG_SECOND_SCORE)

    /** True if [info] took the first place ([tookTheMiddle]) and was HeliBoard's own second guess before. */
    @JvmStatic
    fun tookTheMiddleFromTheSecondPlace(info: SuggestedWordInfo): Boolean = isFromTwoWords(info) && info.score == SuffixBar.STRONG_SECOND_SCORE

    /**
     * The words that may follow [before], best first, with the language of the table that named
     * them. The table of the sentence's language is asked first: the pack's where the sentence is
     * taken to be in its language, else that of HeliBoard's current language; then those of the
     * other enabled languages, in the keyboard's order.
     *
     * A word is a guess only if the keyboard knows it in the table's language: the pack or the
     * user's own table has it (the pack's language), or the main dictionary of that language
     * counts it above 0, as written or with a first capital. Where "Block offensive words" is on,
     * a word that the main dictionary holds with a count of 0, a word it never suggests itself,
     * is no guess whoever else knows it.
     *
     * Offensive words follow HeliBoard's own switch. HeliBoard marks them with a flag of their
     * own in the dictionary, whatever their count, and the count is all that can be asked here;
     * so the tables carry the same mark (`build-next-words.sh`; `HeldBackTest` on the PC checks
     * the shipped tables against the shipped dictionaries). With "Block offensive words" on, a
     * marked word is no guess; with it off it is a guess like any other.
     *
     * Since design 7.33 the table that [before] chose is first asked for the words that follow
     * [twoBack] and [before] in a row; the words that follow [before] alone fill the list behind
     * them. The answer says how many of its words come from the two, and how often its first word
     * follows them.
     *
     * @param before the word before as [wordsBefore] gives it; null where none can be told
     * @param letters the letters typed so far: a guess starts with them and is longer
     * @param twoBack the second word back as [wordsBefore] gives it; null where it cannot be told
     * @return null without a pack, tables or dictionaries, and where no table has an answer
     */
    @JvmStatic
    @JvmOverloads
    fun nextWords(before: String?, letters: String = "", limit: Int = SuffixBar.SLOTS, twoBack: String? = null): NextWordGuesses.Answer? {
        if (before == null) return null
        val current = loaded ?: return null
        val tables = nextTables ?: return null
        val facilitator = dictionaries ?: return null
        val packLanguage = current.locale.language
        val enabled = (listOf(facilitator.mainLocale) + (Settings.getValues()?.mSecondaryLocales ?: emptyList()) + current.locale).distinctBy { it.language }
        val sentence = if (sentenceIsInPackLanguage(current)) packLanguage else facilitator.currentLocale.language
        val others = enabled.map { it.language }.filter { it != sentence }
        val block = pinnedBlockOffensive ?: Settings.getValues()?.mBlockPotentiallyOffensive ?: true
        return tables.after(sentence, others, before, letters, limit, heldBack = !block, twoBack = twoBack) { word, language ->
            val locale = enabled.firstOrNull { it.language == language } ?: return@after false
            val asWritten = facilitator.mainDictionaryFrequency(word, locale)
            val withCapital = facilitator.mainDictionaryFrequency(StringUtils.capitalizeFirstCodePoint(word, locale), locale)
            when {
                block && (asWritten == 0 || withCapital == 0) -> false
                asWritten > 0 || withCapital > 0 -> true
                else -> language == packLanguage && current.personal.knows(word)
            }
        }
    }

    /**
     * The two words in front of the cursor, for [nextWords]: read from [textBeforeCursor] without
     * the [typed] letters at its end, in the same sentence and also across a comma
     * ([Sentences.before]); the word is [Sentences.START] where a sentence starts, and so is the
     * second word back at a sentence's second word. HeliBoard's own words before stop at every
     * such mark, so they are asked only where there is no text, or where the text does not end
     * with the typed letters and so is out of step with the typing.
     *
     * @return null where no word before can be told; the second word back is null where it cannot
     *     be told: behind a number, or where the text the keyboard gets is cut before or in it
     */
    @JvmStatic
    fun wordsBefore(textBeforeCursor: CharSequence?, typed: String, ngramContext: NgramContext): Sentences.Before? {
        if (textBeforeCursor == null || !textBeforeCursor.endsWith(typed)) {
            if (ngramContext.isBeginningOfSentenceContext) return Sentences.Before(Sentences.START, null)
            val word = ngramContext.getNthPrevWord(1)?.toString()?.takeIf { it.isNotEmpty() } ?: return null
            val twoBack = if (ngramContext.isNthPrevWordBeginningOfSentence(2)) Sentences.START
                else ngramContext.getNthPrevWord(2)?.toString()?.takeIf { it.isNotEmpty() }
            return Sentences.Before(word, twoBack)
        }
        val text = textBeforeCursor.subSequence(0, textBeforeCursor.length - typed.length)
        // A text as long as the keyboard asks for may begin inside a word or a sentence. With a
        // digit in front of it nothing that touches its start is taken for a word, and a text
        // without a word is not taken for the start of a sentence. The same holds for the second
        // word back: one that the text's start cuts is not told.
        return Sentences.before(if (textBeforeCursor.length >= TEXT_BEFORE_CURSOR) "0$text" else text)
    }

    /**
     * For the bar behind the space of a tapped form (design 7.33): the word before [form] in its
     * sentence, read from [textBeforeCursor], [Sentences.START] where the form begins its
     * sentence. Null where it cannot be told: without a text, where the text does not end with
     * the form (capitals aside), behind a number, and where the text's start may cut the word.
     */
    @JvmStatic
    fun wordBeforeForm(form: String, textBeforeCursor: CharSequence?): String? {
        if (textBeforeCursor == null) return null
        val before = Sentences.before(if (textBeforeCursor.length >= TEXT_BEFORE_CURSOR) "0$textBeforeCursor" else textBeforeCursor) ?: return null
        return before.twoBack?.takeIf { Capitals.same(before.word, form) }
    }

    /** The word in front of the cursor: the first of [wordsBefore]. */
    @JvmStatic
    fun wordBefore(textBeforeCursor: CharSequence?, typed: String, ngramContext: NgramContext): String? =
        wordsBefore(textBeforeCursor, typed, ngramContext)?.word

    /**
     * For the recording (design 7.22): the language the sentence is read as, as a language tag,
     * and the number of every language as [DictionaryFacilitator.localesAndConfidences] writes
     * them. Null on a keyboard with one language, which has no reading.
     */
    @JvmStatic
    fun readingForRecording(): Pair<String, String>? {
        val facilitator = dictionaries ?: return null
        val numbers = facilitator.localesAndConfidences() ?: return null
        return facilitator.currentLocale.toLanguageTag() to numbers
    }

    /** The language the bar goes by, for the recording: the pack's or HeliBoard's current one; empty without a pack. */
    @JvmStatic
    fun barLanguage(): String {
        val current = loaded ?: return ""
        return if (sentenceIsInPackLanguage(current)) current.locale.language else dictionaries?.currentLocale?.language ?: ""
    }

    // ---- learning ----------------------------------------------------------------------------

    /**
     * The user wrote [word]; the keyboard calls this where HeliBoard learns the word itself.
     * @param mayHaveSentenceCapital true if a capital first letter may only be there because
     *     the word starts a sentence
     */
    @JvmStatic
    fun learn(word: String, mayHaveSentenceCapital: Boolean) {
        val current = loaded ?: return
        if (!learningAllowed()) return
        val written = if (mayHaveSentenceCapital) withoutSentenceCapital(word, current) else word
        val before = current.personal.changes
        current.personal.learn(written, sentenceIsInPackLanguage(current), otherWords(current, Recording.asksAbout(written)))
        if (current.personal.changes != before) Recording.table("learn", written)
        saveSoon(current)
    }

    /** The user deleted [word] again right after writing it. */
    @JvmStatic
    fun unlearn(word: String) {
        val current = loaded ?: return
        val before = current.personal.changes
        current.personal.unlearn(word)
        if (current.personal.changes == before && word.isNotEmpty() && word[0].isUpperCase()) {
            // It may have been stored without the capital that started its sentence, and that
            // is another letter in another language ("It" is "it" in English, "ıt" in Turkish).
            val facilitator = dictionaries
            val locales = listOf(current.locale) + (if (facilitator == null) emptyList() else otherLocales(current, facilitator))
            for (plain in locales.map { word.decapitalize(it) }.distinct()) {
                current.personal.unlearn(plain)
                if (current.personal.changes != before) break
            }
        }
        if (current.personal.changes != before) {
            Recording.table("unlearn", word)
            saveSoon(current)
        }
    }

    /**
     * The user took back what the space wrote for [typed]: [written]. The word is kept as typed
     * from now on, until it is removed from the bar ([forget]), in two cases: [written] only
     * restored letters the keyboard on screen has no key for; or [written] is a name of the pack
     * as the rule writes it, alone or with a chain, and its letters are those of [typed], as they
     * are or with such letters restored: only the capital and the mark were added (design 7.16).
     * Since 0.12.0 in a third: [typed] has digits and [written] is [typed] with every digit read
     * as a letter and nothing else changed, in the pack's language or another (design 7.17):
     * whoever takes that back meant the digit.
     * Since 0.14.0 in a fourth: [written] is the first suggestion that [suggestionFix] last allowed
     * for [typed] (design 7.20): the letters were no word, and whoever takes the word back meant them.
     * Any other fix that changed a letter marks nothing: that one is trusted once the word was kept
     * twice, as on every keyboard. Where nothing is learned (personalised suggestions off; the
     * caller leaves incognito mode out), no mark is kept either: it is a word the user typed.
     */
    @JvmStatic
    fun fixTakenBack(typed: String, written: String) {
        val current = loaded ?: return
        if (!learningAllowed()) return
        val lacking = if (keyboardLacksLetters()) (pinnedPicture ?: keyboardPicture)?.lacking else null
        fun isRestore(plain: String, restored: String) = lacking != null && PlainLetters.isRestoreOf(plain, restored, lacking)
        val plain = current.engine.normalized(typed)
        val restored = current.engine.normalized(written)
        val suggested = lastSuggestionFix
        val leaves = if (readsOnlyDigits(typed, written, current.locale)) {
            true
        } else if (suggested != null && suggested.first.equals(typed, ignoreCase = true) && suggested.second.equals(written, ignoreCase = true)) {
            true
        } else if (plain != null && restored != null && isRestore(plain, restored)) {
            true
        } else if (current.personal.isNameForm(written)) {
            // The letters on both sides, the mark left out: nothing but the capital and the mark may differ.
            val mark = current.engine.names.mark
            val typedLetters = current.engine.normalized(typed.filter { it != mark })
            val nameLetters = current.engine.normalized(written.filter { it != mark })
            typedLetters != null && nameLetters != null && (typedLetters == nameLetters || isRestore(typedLetters, nameLetters))
        } else {
            false
        }
        if (!leaves) return
        val before = current.personal.changes
        current.personal.leaveAlone(typed)
        if (current.personal.changes != before) {
            Recording.table("leaveAlone", typed.lowercase(current.locale))
            saveSoon(current)
        }
    }

    /**
     * The user removed [word] from the bar: what was learned about it goes, so it has to be
     * written twice again. The engine reads capitals with the pack's rules ("FIGMA" is "fıgma"
     * in Turkish), so the word is also tried in small letters as other languages write it.
     */
    @JvmStatic
    fun forget(word: String) {
        val current = loaded ?: return
        val before = current.personal.changes
        val facilitator = dictionaries
        val locales = listOf(current.locale, Locale.ROOT) + (if (facilitator == null) emptyList() else otherLocales(current, facilitator))
        for (written in (listOf(word) + locales.map { word.lowercase(it) }).distinct()) current.personal.forget(written)
        if (current.personal.changes != before) {
            Recording.table("forget", word)
            saveSoon(current)
        }
    }

    /** The user deleted the automatic space behind [form] and went on with the word. */
    @JvmStatic
    fun spaceWasWrong(form: String) {
        val current = loaded ?: return
        if (!learningAllowed()) return
        val before = current.personal.changes
        current.personal.spaceWasWrong(form)
        if (current.personal.changes != before) Recording.table("spaceWrong", form)
        saveSoon(current)
    }

    /** Forgets everything learned from the user, together with HeliBoard's typing history. */
    @JvmStatic
    fun clearPersonal() {
        val current = loaded ?: return
        val before = current.personal.changes
        current.personal.clear()
        if (current.personal.changes != before) saveSoon(current)
    }

    /**
     * As HeliBoard's own history: only with personalised suggestions on, never in incognito mode
     * (a private tab, a box that asks for no learning, the forced setting), and only while the
     * engine is in use.
     */
    private fun learningAllowed(): Boolean {
        val facilitator = dictionaries ?: return true // tests without a keyboard around
        val settings = Settings.getValues() ?: return false
        return settings.mUsePersonalizedDicts && !settings.mIncognitoModeEnabled
            && isActiveFor(settings.mSecondaryLocales + facilitator.mainLocale, settings.mSuffixSuggestionsEnabled)
    }

    /**
     * [word] with a capital that is only there because the word starts a sentence taken off:
     * "Ben" is stored as "ben", "Ankara" and "İstanbul" stay.
     */
    private fun withoutSentenceCapital(word: String, current: Loaded): String {
        if (word.isEmpty() || !word[0].isUpperCase() || word.drop(1).any(Char::isUpperCase)) return word
        val inPackLanguage = word.decapitalize(current.locale)
        if (current.personal.knows(inPackLanguage)) return inPackLanguage
        val facilitator = dictionaries ?: return word
        for (locale in otherLocales(current, facilitator)) {
            val plain = word.decapitalize(locale)
            if (facilitator.isValidWord(plain, locale)) return plain
        }
        return word
    }

    private fun saveSoon(current: Loaded) {
        val file = current.personalFile ?: return
        if (!savePending.compareAndSet(false, true)) return
        saver.schedule({
            savePending.set(false)
            save(current.personal, file)
        }, SAVE_DELAY_SECONDS, TimeUnit.SECONDS)
    }

    /** Written to a second file first, so that a crash in the middle leaves the old table whole. */
    internal fun save(personal: PersonalEngine, file: File) {
        try {
            val fresh = File(file.path + ".new")
            fresh.outputStream().use {
                personal.write(it)
                it.fd.sync() // on the disk before it replaces the old table
            }
            if (!fresh.renameTo(file)) Log.w(TAG, "the personal table could not be replaced")
        } catch (e: Exception) {
            Log.w(TAG, "the personal table could not be written", e)
        }
    }

    /**
     * True if [typed] has a digit and [written] is [typed] with every digit replaced by a letter: no letter differs but in its
     * capital, as [locale] or no language in particular makes it ("i" and "ı" are two letters).
     */
    private fun readsOnlyDigits(typed: String, written: String, locale: Locale): Boolean {
        if (typed.length != written.length || typed.none(Char::isDigit)) return false
        fun same(a: Char, b: Char) = a == b || "$a".lowercase(locale) == "$b".lowercase(locale) || "$a".lowercase(Locale.ROOT) == "$b".lowercase(Locale.ROOT)
        return typed.indices.all { if (typed[it].isDigit()) written[it].isLetter() else same(typed[it], written[it]) }
    }

    // ---- what HeliBoard's dictionaries say ----------------------------------------------------

    private fun otherLocales(current: Loaded, facilitator: DictionaryFacilitator): List<Locale> {
        val added = Settings.getValues()?.mSecondaryLocales ?: emptyList()
        return (added + facilitator.mainLocale).filter { it.language != current.locale.language }
    }

    /**
     * Says whether a word, given in small letters, is a word of another enabled language.
     * With [forRecording], and while a recording runs, each question and its answer is kept
     * for [takeAsked]: only for what the engine asks about the letters that were typed.
     */
    private fun otherWords(current: Loaded, forRecording: Boolean = true): (String) -> Boolean {
        val facilitator = dictionaries ?: return NO_WORD
        val locales = otherLocales(current, facilitator)
        if (locales.isEmpty()) return NO_WORD
        return { word ->
            val isWord = locales.any { facilitator.isValidWord(word, it) || facilitator.isValidWord(StringUtils.capitalizeFirstCodePoint(word, it), it) }
            if (forRecording && Recording.live()) synchronized(asked) { asked[word] = isWord }
            isWord
        }
    }

    /**
     * Says whether a word, given in small letters, is a common word of another enabled language
     * as it stands: the main dictionary of one of them counts it at least
     * [Names.SMALL_WORD_HOLDS_FROM] on its scale of 0 to 255. A name of the pack that is such a
     * word ("bill") is offered and not written; a rare word ("nick") no longer holds its name
     * back, and a word the list has only with a capital ("London") never did. Recorded as
     * [otherWords] is, for [takeAskedSmall].
     */
    private fun otherSmallWords(current: Loaded, forRecording: Boolean = true): (String) -> Boolean {
        val facilitator = dictionaries ?: return NO_WORD
        val locales = otherLocales(current, facilitator)
        if (locales.isEmpty()) return NO_WORD
        return { word ->
            val isCommon = locales.any { facilitator.mainDictionaryFrequency(word, it) >= Names.SMALL_WORD_HOLDS_FROM }
            if (forRecording && Recording.live()) synchronized(asked) { askedSmall[word] = isCommon }
            isCommon
        }
    }

    /**
     * Says how common a word, given in small letters, is in another enabled language: the highest
     * number a main dictionary of one of them has for it, as it stands or with a first capital,
     * on the scale of 0 to 255; 0 if none has it. Recorded as [otherWords] is, for [takeAskedCounts].
     */
    private fun otherWordCounts(current: Loaded, forRecording: Boolean = true): (String) -> Int {
        val facilitator = dictionaries ?: return NO_COUNT
        val locales = otherLocales(current, facilitator)
        if (locales.isEmpty()) return NO_COUNT
        return { word ->
            val count = locales.maxOf {
                maxOf(facilitator.mainDictionaryFrequency(word, it), facilitator.mainDictionaryFrequency(StringUtils.capitalizeFirstCodePoint(word, it), it), 0)
            }
            if (forRecording && Recording.live()) synchronized(asked) { askedCounts[word] = count }
            count
        }
    }

    /** True if the language the bar goes by, the reading of the sentence (design 7.22), is the pack's. */
    @JvmStatic
    fun sentenceIsInPackLanguage(): Boolean = loaded?.let(::sentenceIsInPackLanguage) ?: false

    private fun sentenceIsInPackLanguage(current: Loaded): Boolean {
        val facilitator = dictionaries ?: return true
        return facilitator.currentLocale.language == current.locale.language
    }

    private val NO_WORD: (String) -> Boolean = { false }
    private val NO_COUNT: (String) -> Int = { 0 }
    private val NOTHING = PersonalEngine.Answer(emptyList(), PersonalEngine.Source.NONE)

    // ---- tests -------------------------------------------------------------------------------

    /** For tests: use [engine] instead of the pack from the assets, or none at all. The table starts empty. */
    @JvmStatic
    @JvmOverloads
    fun setEngineForTest(engine: SuffixEngine?, language: String = "tr", personalFile: File? = null) {
        started.set(true)
        keyboardPicture = null
        twinLetters = ""
        pinnedPicture = null
        pinnedSwaps = null
        nextTables = null
        twinOrder = TwinOrder.NONE
        loaded = engine?.let { Loaded(it, PersonalEngine(it, readTable(personalFile), CANDIDATES), Locale.forLanguageTag(language), personalFile) }
    }

    /** For tests: use [tables] as the tables of word pairs; an empty list for none. Set after the engine, which clears them. */
    @JvmStatic
    fun setNextWordsForTest(tables: List<NextWords>) {
        nextTables = if (tables.isEmpty()) null else NextWordGuesses(tables)
    }

    /** For tests: use [order] as the order list of design 7.34. Set after the engine, which clears it. */
    @JvmStatic
    fun setTwinOrderForTest(order: TwinOrder) {
        twinOrder = order
    }

    /** For tests: take "Block offensive words" as [block]; null to follow the setting again. */
    @JvmStatic
    fun setBlockOffensiveForTest(block: Boolean?) {
        pinnedBlockOffensive = block
    }

    /** For tests: use [picture] instead of the picture of the keys on screen; null to follow the keyboard again. */
    @JvmStatic
    fun setPictureForTest(picture: KeyboardPicture?) {
        pinnedPicture = picture
    }

    /** For tests: let [swaps] decide instead of any picture, with one wrong letter and no touch points; null to use the picture again. */
    @JvmStatic
    fun setLetterSwapsForTest(swaps: LetterSwaps?) {
        pinnedSwaps = swaps
    }

    /** For tests: writes the table now instead of a few seconds later. */
    internal fun saveNowForTest() {
        val current = loaded ?: return
        current.personalFile?.let { save(current.personal, it) }
    }
}
