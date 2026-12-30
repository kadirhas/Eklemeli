// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli.recording

import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.core.content.edit
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.event.Event
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.KeyboardElement
import helium314.keyboard.keyboard.KeyboardLayoutSet
import helium314.keyboard.keyboard.internal.KeyboardParams
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.CapsMode
import helium314.keyboard.latin.InputAttributes
import helium314.keyboard.latin.InputStyle
import helium314.keyboard.latin.NgramContext
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.suggestions.SuggestedWords
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import io.github.kadirhas.eklemeli.SuffixBar
import io.github.kadirhas.eklemeli.SuffixChain
import io.github.kadirhas.eklemeli.TestPack
import io.github.kadirhas.eklemeli.TouchPoints
import io.github.kadirhas.eklemeli.TurkishKeys
import io.github.kadirhas.eklemeli.UsKeys
import helium314.keyboard.latin.DictionaryFacilitator
import org.mockito.Mockito
import java.util.Locale
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonArray
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.DebugSettings
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.getEnabledToolbarKeys
import helium314.keyboard.latin.utils.getPinnedToolbarKeys
import helium314.keyboard.latin.utils.prefs
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import java.util.Collections
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The switch, the mark and the stops of the recording mode (design 7.12). */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowLocaleManagerCompat::class, ShadowInputMethodManager2::class])
class RecordingTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val prefs get() = latinIME.prefs()

    private val lines: MutableList<String> = Collections.synchronizedList(mutableListOf())
    private val messages = mutableListOf<Int>()
    private val details = mutableListOf<String?>()
    private var clock = 0L
    private var markOnScreen = true
    private var marksRefreshed = 0

    private val text = InputType.TYPE_CLASS_TEXT
    private val password = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD

    private fun info(app: String?, inputType: Int, imeOptions: Int = 0) = EditorInfo().apply {
        packageName = app
        this.inputType = inputType
        this.imeOptions = imeOptions
    }

    private fun recorded(): List<JsonObject> = lines.toList().map { Json.parseToJsonElement(it).jsonObject }
    private fun JsonObject.text(name: String) = this[name]!!.jsonPrimitive.content

    private var fieldLinesAsked = 0
    private fun attach() = Recording.attach(latinIME, { markOnScreen }, { marksRefreshed++ }, { id, detail -> messages.add(id); details.add(detail) }, { fieldLinesAsked++ })

    // since 0.17.0 (design 7.23): the recorder's memory, the size of the file and the day, as the test sets them
    private val stateFolder: File = Files.createTempDirectory("recording-state").toFile()
    private val stateFile = File(stateFolder, "state.json")
    private lateinit var memory: RecordingMemory
    private var size = 0L
    private var today: LocalDate = LocalDate.of(2026, 3, 9)
    private val auto = "org.example.auto"

    /** The recorder as a keyboard that has just started: off, with a memory read from the state file. */
    private fun startRecorder() {
        memory = RecordingMemory(stateFile)
        Recording.startForTest(lines, { clock }, { markOnScreen }, size = { size }, memory = memory, today = { today })
    }

    /** The state file names [auto] as the app in which recording starts by itself. */
    private fun withAutomaticApp() {
        stateFile.writeText("""{"automatic":["$auto"]}""")
        startRecorder()
    }

    @BeforeTest
    fun setUp() {
        prefs.edit { clear() }
        Recording.resetForTest()
        attach()
        startRecorder()
        prefs.edit { putBoolean(Recording.PREF_MODE, true) }
        messages.clear()
        marksRefreshed = 0
    }

    @AfterTest
    fun tearDown() {
        Recording.resetForTest()
        stateFolder.deleteRecursively()
    }

    @Test fun `off, nothing is live and nothing is written`() {
        assertFalse(Recording.isOn)
        assertFalse(Recording.wantsMark)
        assertFalse(Recording.live())
        Recording.fieldOpened(info("a", text))
        Recording.stop(StopReason.KEY)
        assertTrue(lines.isEmpty())
        assertTrue(messages.isEmpty())
    }

    @Test fun `the key starts and the first line is the session`() {
        Recording.toggle(info("a", text))
        assertTrue(Recording.isOn)
        assertTrue(Recording.wantsMark)
        assertTrue(Recording.live())
        val session = recorded().first()
        assertEquals("session", session.text("e"))
        assertEquals("0", session.text("t"))
        assertEquals("a", session.text("app"))
        assertEquals("key", session.text("start"))
        assertEquals(listOf(R.string.recording_on), messages)
        assertEquals(1, marksRefreshed)
    }

    @Test fun `the session line of the Record key says key`() {
        Recording.toggle(info("a", text))
        assertEquals("key", recorded().first().text("start"))
    }

    @Test fun `the key does nothing while the mode is disabled`() {
        prefs.edit { putBoolean(Recording.PREF_MODE, false) }
        Recording.toggle(info("a", text))
        assertFalse(Recording.isOn)
        assertTrue(lines.isEmpty())
    }

    @Test fun `the key in a password field does not start and says so`() {
        Recording.toggle(info("a", password))
        assertFalse(Recording.isOn)
        assertFalse(Recording.wantsMark)
        assertTrue(lines.isEmpty())
        assertEquals(listOf(R.string.recording_not_here), messages)
    }

    @Test fun `the key in a box that is no text box says so with the number the app declared`() {
        for ((type, number) in listOf(InputType.TYPE_NULL to "0x0", InputType.TYPE_CLASS_NUMBER to "0x2",
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS to "0x80000")) {
            messages.clear(); details.clear()
            Recording.toggle(info("a", type))
            assertFalse(Recording.isOn)
            assertTrue(lines.isEmpty())
            assertEquals(listOf(R.string.recording_not_here_kind), messages, number)
            assertEquals(listOf<String?>(number), details)
        }
    }

    @Test fun `the key in a password box names no number`() {
        Recording.toggle(info("a", password))
        assertEquals(listOf(R.string.recording_not_here), messages)
        assertEquals(listOf<String?>(null), details)
    }

    @Test fun `the key again stops with the reason key and without a message`() {
        Recording.toggle(info("a", text))
        clock = 5000
        messages.clear()
        Recording.toggle(info("a", text))
        assertFalse(Recording.isOn)
        assertFalse(Recording.wantsMark)
        val end = recorded().last()
        assertEquals("end", end.text("e"))
        assertEquals("key", end.text("why"))
        assertEquals("5000", end.text("t"))
        assertTrue(messages.isEmpty())
        assertEquals(2, marksRefreshed)
    }

    @Test fun `another app's field stops with the reason app and a message`() {
        Recording.toggle(info("a", text))
        messages.clear()
        Recording.fieldOpened(info("b", text))
        assertFalse(Recording.isOn)
        assertEquals("app", recorded().last().text("why"))
        assertEquals(listOf(R.string.recording_stopped_app), messages)
    }

    @Test fun `another field of the same app keeps it on`() {
        Recording.toggle(info("a", text))
        Recording.fieldOpened(info("a", text))
        assertTrue(Recording.live())
        assertEquals(1, lines.size)
    }

    @Test fun `a password field pauses`() {
        Recording.toggle(info("a", text))
        Recording.fieldOpened(info("a", password))
        assertTrue(Recording.isOn)
        assertFalse(Recording.wantsMark)
        assertFalse(Recording.live())
        Recording.fieldOpened(info("a", text))
        assertTrue(Recording.wantsMark)
        assertTrue(Recording.live())
    }

    @Test fun `incognito switched on in the field pauses at once`() {
        val field = info("a", text)
        Recording.toggle(field)
        prefs.edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true) }
        Recording.fieldOpened(field)
        assertFalse(Recording.live())
        assertFalse(Recording.wantsMark)
        assertTrue(Recording.isOn)

        prefs.edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, false) }
        Recording.fieldOpened(field)
        assertTrue(Recording.live())
    }

    @Test fun `the key does not start in incognito mode`() {
        prefs.edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true) }
        Recording.toggle(info("a", text))
        assertFalse(Recording.isOn)
    }

    @Test fun `no bar, not live`() {
        Recording.toggle(info("a", text))
        markOnScreen = false
        assertTrue(Recording.isOn)
        assertFalse(Recording.live())
        markOnScreen = true
        assertTrue(Recording.live())
    }

    @Test fun `after 15 minutes the first event stops recording even if the timer did not fire`() {
        Recording.toggle(info("a", text))
        messages.clear()
        clock = RecordingState.LIMIT_MS
        assertFalse(Recording.live())
        assertFalse(Recording.isOn)
        val end = recorded().last()
        assertEquals("end", end.text("e"))
        assertEquals("time", end.text("why"))
        assertEquals(listOf(R.string.recording_stopped_time), messages)
    }

    @Test fun `after 15 minutes a field opening stops recording too`() {
        Recording.toggle(info("a", text))
        clock = RecordingState.LIMIT_MS
        Recording.fieldOpened(info("a", text))
        assertFalse(Recording.isOn)
        assertEquals("time", recorded().last().text("why"))
    }

    @Test fun `the timer stops recording while nothing is typed`() {
        Recording.toggle(info("a", text))
        clock = RecordingState.LIMIT_MS
        ShadowLooper.idleMainLooper(RecordingState.LIMIT_MS, TimeUnit.MILLISECONDS)
        assertFalse(Recording.isOn)
        assertEquals("time", recorded().last().text("why"))
    }

    @Test fun `the timer of an earlier recording does not stop a later one`() {
        Recording.toggle(info("a", text))
        Recording.toggle(info("a", text))
        clock = RecordingState.LIMIT_MS - 1000
        Recording.toggle(info("a", text))
        clock = RecordingState.LIMIT_MS
        ShadowLooper.idleMainLooper(RecordingState.LIMIT_MS, TimeUnit.MILLISECONDS)
        assertTrue(Recording.isOn)
    }

    @Test fun `disabling the mode stops and takes the key out of the toolbar`() {
        Recording.setMode(latinIME, true)
        Recording.toggle(info("a", text))
        messages.clear()
        Recording.setMode(latinIME, false)
        assertFalse(Recording.isOn)
        assertEquals("off", recorded().last().text("why"))
        assertEquals(listOf(R.string.recording_stopped_off), messages)
        assertFalse(prefs.getBoolean(DebugSettings.PREF_RECORDING_MODE, true))
        assertFalse("RECORD:true" in prefs.getString(Settings.PREF_TOOLBAR_KEYS, "")!!)
        assertFalse(ToolbarKey.RECORD in getEnabledToolbarKeys(prefs))
    }

    @Test fun `enabling the mode puts the key into the toolbar`() {
        prefs.edit { clear() }
        assertFalse(ToolbarKey.RECORD in getEnabledToolbarKeys(prefs))
        Recording.setMode(latinIME, true)
        assertTrue(prefs.getBoolean(DebugSettings.PREF_RECORDING_MODE, false))
        assertTrue(ToolbarKey.RECORD in getEnabledToolbarKeys(prefs))
        assertTrue(ToolbarKey.SETTINGS in getEnabledToolbarKeys(prefs)) // the other keys stay
    }

    @Test fun `the key is not shown while the mode is disabled, whatever the stored toolbar says`() {
        prefs.edit {
            putBoolean(Recording.PREF_MODE, false)
            putString(Settings.PREF_TOOLBAR_KEYS, "RECORD:true|SETTINGS:true")
            putString(Settings.PREF_PINNED_TOOLBAR_KEYS, "RECORD:true")
        }
        assertEquals(listOf(ToolbarKey.SETTINGS), getEnabledToolbarKeys(prefs))
        assertTrue(getPinnedToolbarKeys(prefs).isEmpty())
    }

    @Test fun `the study's key is not shown, whatever the stored toolbar says`() {
        prefs.edit { putString(Settings.PREF_TOOLBAR_KEYS, "BACKGROUND_GATHERING:true|SETTINGS:true") }
        assertEquals(listOf(ToolbarKey.SETTINGS), getEnabledToolbarKeys(prefs))
    }

    @Test fun `the size limit stops with the reason size`() {
        Recording.toggle(info("a", text))
        messages.clear()
        Recording.stop(StopReason.SIZE)
        assertFalse(Recording.isOn)
        assertEquals("size", recorded().last().text("why"))
        assertEquals(listOf(R.string.recording_stopped_size), messages)
    }

    @Test fun `a stop that comes from the writer thread is shown on the main thread`() {
        Recording.toggle(info("a", text))
        messages.clear()
        Thread { Recording.stop(StopReason.FILE) }.apply { start(); join() }
        assertFalse(Recording.isOn)
        assertTrue(messages.isEmpty())
        ShadowLooper.idleMainLooper()
        assertEquals(listOf(R.string.recording_stopped_file), messages)
    }

    @Test fun `a restarted keyboard is off`() {
        Recording.toggle(info("a", text))
        Recording.resetForTest() // a new process holds nothing
        attach()
        assertFalse(Recording.isOn)
        assertFalse(Recording.live())
        assertTrue(prefs.getBoolean(Recording.PREF_MODE, false))
        assertEquals(listOf("session"), recorded().map { it.text("e") })
    }

    @Test fun `the kind of field`() {
        fun kind(inputType: Int, imeOptions: Int = 0, incognito: Boolean = false) =
            Recording.fieldKindOf(info("a", inputType, imeOptions), incognito)
        assertEquals(FieldKind.TEXT, kind(text))
        assertEquals(FieldKind.TEXT, kind(text or InputType.TYPE_TEXT_FLAG_MULTI_LINE))
        assertEquals(FieldKind.PASSWORD, kind(password))
        assertEquals(FieldKind.PASSWORD, kind(text or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD))
        assertEquals(FieldKind.PASSWORD, kind(text or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD))
        assertEquals(FieldKind.PASSWORD, kind(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD))
        assertEquals(FieldKind.NO_LEARNING, kind(text, EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING))
        assertEquals(FieldKind.NO_LEARNING, kind(text, incognito = true))
        assertEquals(FieldKind.EMAIL_ADDRESS, kind(text or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS))
        assertEquals(FieldKind.EMAIL_ADDRESS, kind(text or InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS))
        assertEquals(FieldKind.NOT_TEXT, kind(InputType.TYPE_CLASS_NUMBER))
        assertEquals(FieldKind.NOT_TEXT, kind(InputType.TYPE_CLASS_PHONE))
        assertEquals(FieldKind.NOT_TEXT, kind(InputType.TYPE_NULL))
        // design 7.24: a box that says how to write in it and leaves the kind out is a text box
        assertEquals(FieldKind.TEXT, kind(InputType.TYPE_TEXT_FLAG_CAP_WORDS))
        assertEquals(FieldKind.PASSWORD, kind(InputType.TYPE_TEXT_VARIATION_PASSWORD))
        // the mark of a number password, a wish for no suggestions: left alone
        assertEquals(FieldKind.NOT_TEXT, kind(InputType.TYPE_NUMBER_VARIATION_PASSWORD))
        assertEquals(FieldKind.NOT_TEXT, kind(InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS))
        assertEquals(FieldKind.NOT_TEXT, Recording.fieldKindOf(null, false))
    }

    // ------- what is recorded while typing -------

    private fun kinds() = recorded().map { it.text("e") }
    private fun last(kind: String) = recorded().last { it.text("e") == kind }
    private fun start() {
        Recording.toggle(info("a", text))
        lines.clear()
    }

    private fun info(word: String, kind: Int, source: Dictionary) = SuggestedWordInfo(
        word, "", 100, kind, source, SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE,
    )
    private fun suggestions(vararg words: SuggestedWordInfo, willAutoCorrect: Boolean = false) =
        SuggestedWords(arrayListOf(*words), null, words.first(), false, willAutoCorrect, false, InputStyle.TYPING, 0)

    private fun emptyKeyboard(element: KeyboardElement = KeyboardElement.ALPHABET, width: Int = 0) = Keyboard(KeyboardParams().apply {
        GRID_HEIGHT = 1
        GRID_WIDTH = 1
        mId = KeyboardLayoutSet.getFakeKeyboardId(element)
        mOccupiedWidth = width
    })

    private fun keyboardLines() = recorded().filter { it.text("e") == "keyboard" }
    private fun typeOn(keyboard: Keyboard) {
        Recording.keyboard(keyboard)
        Recording.key('y'.code, Event.NOT_A_KEY_CODE, 588, 70, false)
    }

    @Test fun `the bar line names kinds and the word the space will write`() {
        start()
        touch()
        val heliboard = Dictionary.PhonyDictionary("main")
        Recording.bar(suggestions(
            info("yaoacak", SuggestedWordInfo.KIND_TYPED, Dictionary.DICTIONARY_USER_TYPED),
            info("yapacak", SuggestedWordInfo.KIND_CORRECTION, SuffixChain.SOURCE),
            info("yaoacaklar", SuggestedWordInfo.KIND_COMPLETION, SuffixChain.SOURCE),
            info("bir", SuggestedWordInfo.KIND_PREDICTION, SuffixChain.FILL_SOURCE),
            info("yaourt", SuggestedWordInfo.KIND_CORRECTION, heliboard),
            willAutoCorrect = true,
        ))
        val bar = last("bar")
        val words = bar["words"]!!.jsonArray.map { it.jsonObject }
        assertEquals(listOf("yaoacak", "yapacak", "yaoacaklar", "bir", "yaourt"), words.map { it.text("w") })
        assertEquals(listOf("typed", "fix", "continuation", "fill", "heliboard"), words.map { it.text("kind") })
        assertEquals("1", bar.text("willWrite"))
        assertEquals("false", bar.text("stock"))
    }

    // ---- since 0.15.0 (design 7.21) ----

    @Test fun `a guess from a table of word pairs has a kind of its own on the bar and in a tap`() {
        start()
        SuffixChain.setEngineForTest(TestPack.engine())
        try {
            val ofPack = info("iyi", SuggestedWordInfo.KIND_PREDICTION, SuffixChain.NEXT_SOURCE)
            val other = info("good", SuggestedWordInfo.KIND_PREDICTION, SuffixChain.NEXT_OTHER_SOURCE)
            val bar = SuggestedWords(arrayListOf(info("ben", SuggestedWordInfo.KIND_PREDICTION, Dictionary.PhonyDictionary("main")), ofPack, other),
                null, null, false, false, false, InputStyle.PREDICTION, 0)
            Recording.bar(bar)
            assertEquals(listOf("heliboard", "next", "next"), last("bar")["words"]!!.jsonArray.map { it.jsonObject.text("kind") })
            assertEquals(SuffixChain.barLanguage(), last("bar").text("lang"))
            assertEquals(2, last("bar").text("lang").length) // a language: here the keyboard's, which the bar goes by
            Recording.pick(bar, ofPack, true, true)
            assertEquals("next", last("pick").text("kind"))
            assertEquals("1", last("pick").text("slot"))
        } finally {
            SuffixChain.setEngineForTest(null)
        }
    }

    // ---- since 0.24.0 (design 7.33) ----

    @Test fun `a guess from two words before has a kind of its own, and another where it took the first place`() {
        start()
        SuffixChain.setEngineForTest(TestPack.engine())
        try {
            fun guess(word: String, source: Dictionary, score: Int) = SuggestedWordInfo(
                word, "", score, SuggestedWordInfo.KIND_PREDICTION, source, SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE,
            )
            val strong = guess("day", SuffixChain.NEXT_TWO_OTHER_SOURCE, SuffixBar.STRONG_SCORE)
            val weak = guess("iyi", SuffixChain.NEXT_TWO_SOURCE, 199)
            val pair = guess("one", SuffixChain.NEXT_OTHER_SOURCE, 198)
            // a pair's guess is never the moved one, whatever its score
            val pairWithTheScore = guess("to", SuffixChain.NEXT_SOURCE, SuffixBar.STRONG_SCORE)
            val bar = SuggestedWords(arrayListOf(strong, weak, pair, pairWithTheScore), null, null, false, false, false, InputStyle.PREDICTION, 0)
            Recording.bar(bar)
            assertEquals(listOf("next2-first", "next2", "next", "next"), last("bar")["words"]!!.jsonArray.map { it.jsonObject.text("kind") })
            Recording.pick(bar, strong, true, true)
            assertEquals("next2-first", last("pick").text("kind"))
            assertEquals("0", last("pick").text("slot"))
            Recording.pick(bar, weak, true, true)
            assertEquals("next2", last("pick").text("kind"))
            // the moved guess was HeliBoard's second guess: the kind says so, and a pair's guess with that score is a pair's
            val overOwn = guess("day", SuffixChain.NEXT_TWO_OTHER_SOURCE, SuffixBar.STRONG_SECOND_SCORE)
            val pairWithThatScore = guess("to", SuffixChain.NEXT_SOURCE, SuffixBar.STRONG_SECOND_SCORE)
            val barOverOwn = SuggestedWords(arrayListOf(overOwn, weak, pairWithThatScore), null, null, false, false, false, InputStyle.PREDICTION, 0)
            Recording.bar(barOverOwn)
            assertEquals(listOf("next2-first-own2", "next2", "next"), last("bar")["words"]!!.jsonArray.map { it.jsonObject.text("kind") })
            Recording.pick(barOverOwn, overOwn, true, true)
            assertEquals("next2-first-own2", last("pick").text("kind"))
        } finally {
            SuffixChain.setEngineForTest(null)
        }
    }

    @Test fun `without a pack the bar line's language is empty`() {
        start()
        touch()
        Recording.bar(suggestions(info("ya", SuggestedWordInfo.KIND_TYPED, Dictionary.DICTIONARY_USER_TYPED)))
        assertEquals("", last("bar").text("lang"))
    }

    // ---- since 0.12.0 (design 7.17) ----

    @Test fun `the bar line says which entries the strip shows`() {
        start()
        touch()
        val heliboard = Dictionary.PhonyDictionary("main")
        fun words(count: Int) = Array(count) { index ->
            info("kalım$index", if (index == 0) SuggestedWordInfo.KIND_TYPED else SuggestedWordInfo.KIND_COMPLETION, if (index == 0) Dictionary.DICTIONARY_USER_TYPED else heliboard)
        }
        fun shown() = last("bar")["shown"]!!.jsonArray.map { it.jsonPrimitive.content.toInt() }
        // while a word is typed the strip leaves the first entry out
        Recording.bar(suggestions(*words(6)))
        assertEquals(listOf(1, 2, 3), shown())
        Recording.bar(suggestions(*words(3)))
        assertEquals(listOf(1, 2), shown())
        Recording.bar(suggestions(*words(1)))
        assertEquals(emptyList(), shown())
        // before a word, the guesses for the next one: the first three
        val guesses = words(5)
        Recording.bar(SuggestedWords(arrayListOf(*guesses), null, null, false, false, false, InputStyle.PREDICTION, 0))
        assertEquals(listOf(0, 1, 2), shown())
    }

    @Test fun `the session line says whether the typed word is shown in the middle`() {
        fun typedWordShown() = recorded().last { it.text("e") == "session" }["settings"]!!.jsonObject.text("typedWordShown")
        Recording.toggle(info("a", text))
        assertEquals("false", typedWordShown())
        Recording.stop(StopReason.KEY)
        prefs.edit { putBoolean(Settings.PREF_CENTER_SUGGESTION_TEXT_TO_ENTER, true) }
        Recording.toggle(info("a", text))
        assertEquals("true", typedWordShown())
    }

    @Test fun `the engine line carries how common a word was said to be`() {
        start()
        touch()
        val english = Mockito.mock(DictionaryFacilitator::class.java)
        Mockito.`when`(english.mainLocale).thenReturn(Locale.ENGLISH)
        Mockito.`when`(english.currentLocale).thenReturn(Locale.forLanguageTag("tr"))
        Mockito.`when`(english.isValidWord(Mockito.anyString(), Mockito.any(Locale::class.java))).thenAnswer {
            it.arguments[0] in setOf("cat", "car") && (it.arguments[1] as Locale).language == "en"
        }
        Mockito.`when`(english.mainDictionaryFrequency(Mockito.anyString(), Mockito.any(Locale::class.java))).thenAnswer {
            if ((it.arguments[1] as Locale).language != "en") Dictionary.NOT_A_PROBABILITY else mapOf("cat" to 180, "car" to 60)[it.arguments[0]] ?: Dictionary.NOT_A_PROBABILITY
        }
        SuffixChain.setEngineForTest(TestPack.engine())
        SuffixChain.setPictureForTest(TurkishKeys.pictureWithNumberRow)
        SuffixChain.setDictionaries(english)
        try {
            // "4" touched just below its key, half way between "r" and "t": the tap leaves it open, the lists are asked
            val between = TurkishKeys.lowAt('4', (TurkishKeys.centre('r').first + TurkishKeys.centre('t').first) / 2, depth = 0.52)
            val points = TurkishKeys.points("ca4").let { TouchPoints(it.xs.copyOf().also { xs -> xs[2] = between.first }, it.ys.copyOf().also { ys -> ys[2] = between.second }, 0) }
            fun counts(): List<Pair<String, String>> {
                val fix = SuffixBar.answer("ca4", CapsMode.OFF, points).fix?.word
                Recording.engine("ca4", fix, false, false, fix != null, false, false, false, null, false, false)
                return last("engine")["asked"]!!.jsonArray.map { it.jsonObject }.filter { "count" in it }.map { it.text("w") to it.text("count") }
            }
            assertEquals(setOf("cat" to "180", "car" to "60"), counts().toSet())
            assertEquals("cat", last("engine").text("fix"))
            assertEquals(listOf("DIGIT", "OTHER_LANGUAGE"), last("engine")["changes"]!!.jsonArray.map { it.jsonPrimitive.content })
            // the same answers once more in this session: nothing is written twice
            assertEquals(emptyList(), counts())
        } finally {
            SuffixChain.setDictionaries(null)
            SuffixChain.setEngineForTest(null)
        }
    }

    @Test fun `the bar line says when the space will write HeliBoard's own correction`() {
        start()
        touch()
        val heliboard = Dictionary.PhonyDictionary("main")
        Recording.bar(suggestions(
            info("teh", SuggestedWordInfo.KIND_TYPED, Dictionary.DICTIONARY_USER_TYPED),
            info("the", SuggestedWordInfo.KIND_CORRECTION, heliboard),
            willAutoCorrect = true,
        ))
        assertEquals("1", last("bar").text("willWrite"))
        assertEquals("true", last("bar").text("stock"))

        Recording.bar(suggestions(info("teh", SuggestedWordInfo.KIND_TYPED, Dictionary.DICTIONARY_USER_TYPED)))
        assertEquals("-1", last("bar").text("willWrite"))
        assertEquals("false", last("bar").text("stock"))
    }

    @Test fun `the bar line holds the time since the key, once`() {
        start()
        val bar = suggestions(info("y", SuggestedWordInfo.KIND_TYPED, Dictionary.DICTIONARY_USER_TYPED))
        clock = 1000
        Recording.key('y'.code, Event.NOT_A_KEY_CODE, 588, 70, false)
        clock = 1021
        Recording.bar(bar)
        assertEquals("21", last("bar").text("ms"))
        clock = 5000
        Recording.bar(bar) // a later update of the bar, not the answer to a key
        assertEquals("-1", last("bar").text("ms"))
    }

    @Test fun `the keyboard line comes before the first key after a change`() {
        Recording.keyboard(emptyKeyboard()) // remembered also while off
        start()
        Recording.key('y'.code, Event.NOT_A_KEY_CODE, 588, 70, false)
        Recording.key('a'.code, Event.NOT_A_KEY_CODE, 50, 220, false)
        assertEquals(listOf("keyboard", "key", "key"), kinds())
        assertEquals("alphabet", last("keyboard").text("id"))

        Recording.keyboard(emptyKeyboard())
        assertEquals(3, lines.size) // nothing until a key is pressed on it
        Recording.key('p'.code, Event.NOT_A_KEY_CODE, 900, 70, false)
        assertEquals(listOf("keyboard", "key", "key", "keyboard", "key"), kinds())
    }

    @Test fun `the keyboard line says what the keyboard lacks and whether its language is the pack's`() {
        SuffixChain.setEngineForTest(TestPack.engine())
        try {
            start()
            // The same keys three times, as the engine is told about them: every line says both, also the short ones.
            for (picture in listOf(UsKeys.picture, UsKeys.pictureOfAnotherLanguage, TurkishKeys.picture)) {
                SuffixChain.setPictureForTest(picture)
                typeOn(emptyKeyboard())
            }
            val keyboards = keyboardLines()
            assertEquals(listOf("c:ç g:ğ i:ı o:ö s:ş u:ü", "c:ç g:ğ i:ı o:ö s:ş u:ü", ""), keyboards.map { it.text("lacks") })
            assertEquals(listOf("true", "false", "true"), keyboards.map { it.text("ownLanguage") })
            assertEquals(listOf(true, false, false), keyboards.map { "keys" in it })
        } finally {
            SuffixChain.setEngineForTest(null)
        }
    }

    @Test fun `without a pack a keyboard lacks nothing`() {
        SuffixChain.setEngineForTest(null)
        start()
        typeOn(emptyKeyboard())
        assertEquals("" to "true", keyboardLines().single().let { it.text("lacks") to it.text("ownLanguage") })
    }

    @Test fun `a keyboard that comes back is named by its number, without its keys`() {
        start()
        typeOn(emptyKeyboard())
        typeOn(emptyKeyboard(KeyboardElement.ALPHABET_AUTOMATIC_SHIFTED))
        typeOn(emptyKeyboard()) // another object, the same layout as the first
        typeOn(emptyKeyboard(KeyboardElement.ALPHABET_AUTOMATIC_SHIFTED))
        val keyboards = keyboardLines()
        assertEquals(listOf("1", "2", "1", "2"), keyboards.map { it.text("n") })
        assertEquals(listOf(true, true, false, false), keyboards.map { "keys" in it })
        assertEquals(listOf("alphabet", "alphabet_automatic_shifted"), keyboards.drop(2).map { it.text("id") })
        assertEquals(listOf("0", "0"), keyboards.drop(2).map { it.text("width") })
    }

    @Test fun `a layout of another size with the same name gets its own number and its keys`() {
        start()
        typeOn(emptyKeyboard())
        typeOn(emptyKeyboard(width = 900)) // the same name, as after one-handed mode or another language
        val keyboards = keyboardLines()
        assertEquals(listOf("1", "2"), keyboards.map { it.text("n") })
        assertTrue(keyboards.all { "keys" in it })
    }

    @Test fun `a new session writes its keyboards in full again`() {
        val keyboard = emptyKeyboard()
        start()
        typeOn(keyboard)
        Recording.toggle(info("a", text)) // off
        start()
        typeOn(keyboard)
        val again = keyboardLines().single()
        assertEquals("1", again.text("n"))
        assertTrue("keys" in again)
    }

    @Test fun `the bar line keeps the first six words and says how many there were`() {
        start()
        touch()
        val heliboard = Dictionary.PhonyDictionary("main")
        val words = listOf("ya", "yap", "yapı", "yaz", "yar", "yan", "yat", "yay", "yak")
        Recording.bar(suggestions(*words.mapIndexed { index, word ->
            info(word, if (index == 0) SuggestedWordInfo.KIND_TYPED else SuggestedWordInfo.KIND_COMPLETION, if (index == 0) Dictionary.DICTIONARY_USER_TYPED else heliboard)
        }.toTypedArray()))
        val bar = last("bar")
        assertEquals(words.take(6), bar["words"]!!.jsonArray.map { it.jsonObject.text("w") })
        assertEquals("9", bar.text("of"))

        Recording.bar(suggestions(info("ya", SuggestedWordInfo.KIND_TYPED, Dictionary.DICTIONARY_USER_TYPED)))
        assertEquals("1", last("bar").text("of"))
    }

    @Test fun `a key with and without a touch point, and a functional key`() {
        start()
        Recording.key('y'.code, Event.NOT_A_KEY_CODE, 588, 70, false)
        val touched = last("key")
        assertEquals(listOf("y", "121", "588", "70", "false", "false"), listOf("out", "c", "x", "y", "repeat", "popup").map { touched.text(it) })

        Recording.key('ğ'.code, Event.NOT_A_KEY_CODE, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false)
        val popup = last("key")
        assertEquals("ğ", popup.text("out"))
        assertEquals("true", popup.text("popup"))
        assertFalse("x" in popup)

        Recording.key(Event.NOT_A_CODE_POINT, KeyCode.SHIFT, 60, 2015, false)
        val shift = last("key")
        assertEquals(KeyCode.SHIFT.toString(), shift.text("c"))
        assertEquals("", shift.text("out"))
    }

    @Test fun `a delete key is not a key line`() {
        start()
        Recording.key(Event.NOT_A_CODE_POINT, KeyCode.DELETE, 1012, 2015, false)
        Recording.key(Event.NOT_A_CODE_POINT, KeyCode.DELETE_WORD, 1012, 2015, false)
        assertTrue(lines.isEmpty())
    }

    @Test fun `what a backspace deleted`() {
        start()
        touch()
        // since 0.17.0 only what was typed in the recording is shown in letters (design 7.23)
        listOf("ben", "yap", "yapacak", "aaa", "gel", "abcdef").forEach { typeWord(it) }
        Recording.other("text", 2, "😀")
        fun deleted(before: String, after: String, selection: String? = null, word: Boolean = false): Pair<String, String> {
            Recording.backspace(before, after, selection, word, false)
            return last("backspace").text("deleted") to last("backspace").text("what")
        }
        assertEquals("p" to "letter", deleted("ben yap", "ben ya"))
        assertEquals(" " to "letter", deleted("yapacak ", "yapacak"))
        assertEquals("a" to "letter", deleted("aaa", "aa"))
        assertEquals("yap" to "word", deleted("ben yap", "ben ", word = true))
        assertEquals("gel" to "selection", deleted("ben ", "ben ", selection = "gel"))
        assertEquals("" to "letter", deleted("", ""))
        // the text before the cursor is longer than what is read: the window moves
        assertEquals("f" to "letter", deleted("bcdef", "abcde"))
        assertEquals("😀" to "letter", deleted("a😀", "a"))
    }

    @Test fun `a fix taken back behind a mark with its space deletes all of it`() {
        start()
        touch()
        Recording.word("gelirkem", "gelirken", false, ",")
        Recording.space("written", true) // the keyboard wrote a space behind the comma that ended the word (design 7.15)
        assertEquals("written", last("space").text("what"))
        Recording.undo("fix", "gelirkem")
        Recording.backspace("gelirken, ", "gelirkem, ", null, false, false)
        assertEquals(listOf("word", "space", "backspace", "undo"), kinds())
        assertEquals("gelirken, ", last("backspace").text("deleted"))
        assertEquals("word", last("backspace").text("what"))
    }

    @Test fun `the space behind the mark that ended the word, taken again, is no part of the separator any more`() {
        start()
        touch()
        Recording.word("gelirkem", "gelirken", false, ",")
        Recording.space("written", true)
        Recording.space("taken", true) // shift took it, where shift removes an automatic space
        Recording.undo("fix", "gelirkem")
        Recording.backspace("gelirken,", "gelirkem,", null, false, false)
        assertEquals("gelirken,", last("backspace").text("deleted"))
        assertEquals("word", last("backspace").text("what"))
    }

    @Test fun `a space that was moved or taken is no part of the word's separator`() {
        start()
        touch()
        Recording.word("gelirkem", "gelirken", false, ",")
        Recording.space("moved", false)
        Recording.undo("fix", "gelirkem")
        Recording.backspace("gelirken,", "gelirkem,", null, false, false)
        assertEquals("gelirken,", last("backspace").text("deleted"))
    }

    // since 0.16.0: the reading of the sentence's language (design 7.22)
    @Test fun `a word line carries the reading`() {
        start()
        touch()
        val keyboard = Mockito.mock(DictionaryFacilitator::class.java)
        Mockito.`when`(keyboard.currentLocale).thenReturn(Locale.forLanguageTag("en-US"))
        Mockito.`when`(keyboard.localesAndConfidences()).thenReturn("tr 0, en_US 3, sv 0")
        SuffixChain.setDictionaries(keyboard)
        try {
            Recording.word("teh", "the", false, " ")
            assertEquals("en-US", last("word").text("lang"))
            assertEquals("tr 0, en_US 3, sv 0", last("word").text("numbers"))
            // a keyboard with one language has no reading: the line is as before
            Mockito.`when`(keyboard.localesAndConfidences()).thenReturn(null)
            Recording.word("teh", "the", false, " ")
            assertEquals(setOf("e", "t", "typed", "written", "by", "sep"), last("word").keys)
            SuffixChain.setDictionaries(null)
            Recording.word("teh", "the", false, " ")
            assertEquals(setOf("e", "t", "typed", "written", "by", "sep"), last("word").keys)
        } finally {
            SuffixChain.setDictionaries(null)
        }
    }

    @Test fun `a twin the space wrote is named on the engine line and called the rule's`() {
        start()
        touch()
        Recording.engine("ar", null, false, false, false, false, false, false, null, false, false, twin = "är", twinBy = "before")
        assertEquals("""{"w":"är","by":"before"}""", last("engine")["twin"].toString())
        Recording.word("ar", "är", false, " ")
        assertEquals("twin", last("word").text("by"))
        // a twin that was only offered decides nothing: the keyboard's own correction wrote the same word
        touch()
        Recording.engine("ar", null, false, false, false, true, false, false, null, false, false, twin = "är")
        assertEquals("""{"w":"är"}""", last("engine")["twin"].toString())
        Recording.word("ar", "är", false, " ")
        assertEquals("heliboard", last("word").text("by"))
        // the word is over: the next line names no twin
        touch()
        Recording.engine("ar", null, false, false, false, false, false, false, null, false, false)
        assertFalse("twin" in last("engine"))
        Recording.word("ar", "ar", false, " ")
        assertEquals("typed", last("word").text("by"))
    }

    @Test fun `a word the rule for swapped letters wrote is named on the engine line and called the rule's`() {
        start()
        touch()
        Recording.engine("geliyroum", null, false, true, false, false, false, false, null, false, false, swapped = "geliyorum")
        assertEquals("geliyorum", last("engine").text("swapped"))
        Recording.word("geliyroum", "geliyorum", false, " ")
        assertEquals("swapped", last("word").text("by"))
        // the word is over: the next line names no such word
        touch()
        Recording.engine("geliyroum", null, false, true, false, false, false, false, null, false, false)
        assertFalse("swapped" in last("engine"))
        Recording.word("geliyroum", "geliyorum", false, " ")
        assertEquals("heliboard", last("word").text("by"))
    }

    @Test fun `a word the rule for short words wrote is named on the engine line and called the rule's`() {
        start()
        touch()
        Recording.engine("ib", null, false, false, false, false, false, true, null, false, false, short = "in")
        assertEquals("in", last("engine").text("short"))
        Recording.word("ib", "in", false, " ")
        assertEquals("short", last("word").text("by"))
        // the word is over: the next line names no such word
        touch()
        Recording.engine("ib", null, false, false, false, false, false, true, null, false, false)
        assertFalse("short" in last("engine"))
    }

    @Test fun `a word the suggestion rule wrote is called the rule's`() {
        start()
        touch()
        Recording.engine("wjst", null, false, false, false, false, false, false, null, false, false, "what", 0.25, 190, true)
        val looked = last("engine")["suggestion"]!!.jsonObject
        assertEquals(listOf("what", "0.25", "190", "true"), listOf("w", "support", "count", "writes").map { looked.text(it) })
        assertEquals("false", last("engine").text("mayWrite"))
        Recording.word("wjst", "what", false, " ")
        assertEquals("suggestion", last("word").text("by"))
        // the word is over: the same letters written as the same word without the rule's yes are HeliBoard's
        Recording.word("wjst", "what", false, " ")
        assertEquals("heliboard", last("word").text("by"))
        // looked at and not allowed: nothing of the rule's is written
        Recording.engine("wjst", null, false, false, false, false, false, false, null, false, false, "what", 0.001, 190, false)
        assertEquals("false", last("engine")["suggestion"]!!.jsonObject.text("writes"))
        Recording.word("wjst", "wjst", false, " ")
        assertEquals("typed", last("word").text("by"))
        // not asked
        touch()
        Recording.engine("geldi", null, false, true, false, false, false, false, null, false, false)
        assertEquals("null", last("engine")["suggestion"].toString())
    }

    @Test fun `a fix taken back follows its backspace line`() {
        start()
        touch()
        Recording.engine("yaoacak", "yapacak", false, true, true, false, false, false, null, false, false)
        Recording.word("yaoacak", "yapacak", false, " ")
        assertEquals("engine", last("word").text("by"))
        lines.clear()
        // as InputLogic calls: the undo is known while the backspace is still being handled
        Recording.undo("fix", "yaoacak")
        Recording.backspace("ben yapacak ", "ben yaoacak", null, false, false)
        assertEquals(listOf("backspace", "undo"), kinds())
        assertEquals("yapacak ", last("backspace").text("deleted"))
        assertEquals("word", last("backspace").text("what"))
        assertEquals("fix", last("undo").text("what"))
        assertEquals("yaoacak", last("undo").text("back"))
    }

    @Test fun `who decided a word`() {
        start()
        touch()
        Recording.engine("yaoacak", "yapacak", false, true, false, false, false, false, null, false, false) // named, but the space may not write it
        Recording.word("yaoacak", "yapacak", false, " ")
        assertEquals("heliboard", last("word").text("by"))

        Recording.engine("yaoacak", "yapacak", false, true, true, false, false, false, null, false, false)
        Recording.word("yaoacak", "yapacak", false, " ")
        assertEquals("engine", last("word").text("by"))

        Recording.word("yaoacak", "yapacak", false, " ") // the fix belonged to the word before
        assertEquals("heliboard", last("word").text("by"))

        Recording.word("yap", "yapacak", true, "")
        assertEquals("pick", last("word").text("by"))
        Recording.word("yap", "yap", false, ".")
        assertEquals("typed", last("word").text("by"))
        assertEquals(".", last("word").text("sep"))
    }

    @Test fun `the engine line holds what the keyboard told the engine`() {
        start()
        touch()
        SuffixChain.setDictionaries(null)
        SuffixChain.setEngineForTest(TestPack.engine())
        try {
            SuffixBar.answer("yap", CapsMode.OFF)
            Recording.engine("yap", null, false, false, false, true, true, false, null, false, false)
            val engine = last("engine")
            assertEquals("yap", engine.text("typed"))
            assertEquals(JsonNull, engine["fix"])
            assertEquals("PACK", engine.text("source"))
            assertEquals("true", engine.text("stockCorrection"))
            assertEquals("true", engine.text("continued"))
            assertEquals("false", engine.text("mayWrite"))
            assertEquals("true", engine.text("barSentence")) // without dictionaries the sentence counts as Turkish
            assertEquals("false", engine.text("inPackDicts"))
            assertEquals("false", engine.text("inOtherLanguage"))
            assertEquals("true", engine.text("continuedPack"))
            assertEquals("false", engine.text("continuedOther"))
            assertEquals(JsonNull, engine["offer"])
            assertEquals(0, engine["changes"]!!.jsonArray.size)
        } finally {
            SuffixChain.setEngineForTest(null)
        }
    }

    @Test fun `the engine line carries the kinds of the fix and the offer`() {
        start()
        touch()
        SuffixChain.setDictionaries(null)
        SuffixChain.setEngineForTest(TestPack.engine())
        try {
            SuffixChain.setPictureForTest(TurkishKeys.pictureWithNumberRow)
            SuffixBar.answer("geli5or", CapsMode.OFF, TurkishKeys.points("geli5or", low = setOf(4)))
            Recording.engine("geli5or", "geliyor", false, false, true, false, false, false, null, false, false)
            assertEquals(listOf("DIGIT"), last("engine")["changes"]!!.jsonArray.map { it.jsonPrimitive.content })
            val offer = SuffixBar.answer("kalım", CapsMode.OFF, TurkishKeys.points("kalım", 4 to 'n')).offer
            Recording.engine("kalım", null, false, false, false, false, false, false, offer?.word, false, false)
            val engine = last("engine")
            assertEquals("kalın", engine.text("offer"))
            assertEquals(JsonNull, engine["fix"])
            assertEquals("false", engine.text("mayWrite"))
            assertEquals(listOf("NEIGHBOUR"), engine["changes"]!!.jsonArray.map { it.jsonPrimitive.content })
        } finally {
            SuffixChain.setEngineForTest(null)
        }
    }

    @Test fun `the engine line says a name, and what the engine was told about a small word`() {
        start()
        touch()
        val english = Mockito.mock(DictionaryFacilitator::class.java)
        Mockito.`when`(english.mainLocale).thenReturn(Locale.ENGLISH)
        Mockito.`when`(english.currentLocale).thenReturn(Locale.forLanguageTag("tr"))
        Mockito.`when`(english.isValidWord(Mockito.anyString(), Mockito.any(Locale::class.java))).thenAnswer { it.arguments[0] == "bill" }
        Mockito.`when`(english.mainDictionaryFrequency(Mockito.anyString(), Mockito.any(Locale::class.java))).thenAnswer {
            if (it.arguments[0] == "bill") 131 else Dictionary.NOT_A_PROBABILITY
        }
        SuffixChain.setEngineForTest(TestPack.engineForNames())
        SuffixChain.setDictionaries(english)
        try {
            SuffixChain.setPictureForTest(TurkishKeys.picture)
            val name = SuffixBar.answer("ankaraya", CapsMode.OFF, TurkishKeys.points("ankaraya"))
            Recording.engine("ankaraya", name.fix?.word, name.fixIsForStart, false, true, false, false, false, name.offer?.word, name.fixIsRestore, name.fixIsName)
            val written = last("engine")
            assertEquals("Ankara'ya", written.text("fix"))
            assertEquals("true", written.text("name"))
            assertEquals(listOf("NAME"), written["changes"]!!.jsonArray.map { it.jsonPrimitive.content })

            val held = SuffixBar.answer("billi", CapsMode.OFF, TurkishKeys.points("billi"))
            Recording.engine("billi", held.fix?.word, held.fixIsForStart, false, false, false, false, false, held.offer?.word, held.fixIsRestore, held.fixIsName)
            val offered = last("engine")
            assertEquals(JsonNull, offered["fix"])
            assertEquals("false", offered.text("name"))
            val small = offered["asked"]!!.jsonArray.map { it.jsonObject }.filter { "small" in it }
            assertEquals(listOf("bill" to "true"), small.map { it["w"]!!.jsonPrimitive.content to it["small"]!!.jsonPrimitive.content })
            // each once in a session, as the other questions
            SuffixBar.answer("billi", CapsMode.OFF, TurkishKeys.points("billi"))
            Recording.engine("billi", null, false, false, false, false, false, false, null, false, false)
            assertEquals(0, last("engine")["asked"]!!.jsonArray.size)
        } finally {
            SuffixChain.setDictionaries(null)
            SuffixChain.setEngineForTest(null)
        }
    }

    /** Runs [block] with a keyboard that has English as another language, whose only word is "branch". */
    private fun withEnglish(block: () -> Unit) {
        val english = Mockito.mock(DictionaryFacilitator::class.java)
        Mockito.`when`(english.mainLocale).thenReturn(Locale.ENGLISH)
        Mockito.`when`(english.currentLocale).thenReturn(Locale.forLanguageTag("tr"))
        Mockito.`when`(english.isValidWord(Mockito.anyString(), Mockito.any(Locale::class.java))).thenAnswer {
            it.arguments[0] == "branch" && (it.arguments[1] as Locale).language == "en"
        }
        SuffixChain.setEngineForTest(TestPack.engine())
        SuffixChain.setDictionaries(english)
        try {
            block()
        } finally {
            SuffixChain.setDictionaries(null)
            SuffixChain.setEngineForTest(null)
        }
    }

    /** The questions the engine line for [typed] carries. */
    private fun askedAt(typed: String): List<Pair<String, Boolean>> {
        SuffixBar.answer(typed, CapsMode.OFF)
        Recording.engine(typed, null, false, false, false, false, false, false, null, false, false)
        return last("engine")["asked"]!!.jsonArray.map { it.jsonObject }
            .map { it["w"]!!.jsonPrimitive.content to (it["other"]!!.jsonPrimitive.content == "true") }
    }

    @Test fun `the engine line carries the questions asked, each once in a session`() {
        start()
        touch()
        withEnglish {
            val first = askedAt("branchte")
            assertTrue("branch" to true in first, "$first")
            assertTrue("branchte" to false in first, "$first")
            assertEquals(first.size, first.map { it.first }.toSet().size)
            // the same answers once more in this session: nothing is written twice
            assertEquals(emptyList(), askedAt("branchte"))
        }
    }

    @Test fun `a question asked outside an answer is on the next engine line`() {
        start()
        touch()
        withEnglish {
            // whether the space keeps a word is asked apart from the answer for the bar
            SuffixChain.keepsAsTyped("teamde")
            val asked = askedAt("branchte")
            assertTrue("teamde" to false in asked, "$asked")
        }
    }

    @Test fun `a question asked before a recording is not written`() {
        withEnglish {
            SuffixChain.keepsAsTyped("teamde")
            start()
        touch()
            assertFalse("teamde" in askedAt("branchte").map { it.first })
        }
    }

    @Test fun `a word before the cursor is not among the questions`() {
        start()
        touch()
        withEnglish {
            // "yapacak" stands before the cursor, pasted perhaps: it was not typed in this recording
            val before = NgramContext(NgramContext.WordInfo("yapacak"))
            assertTrue(SuffixChain.wordsBeforeShowPackLanguage(before))
            assertFalse("yapacak" in askedAt("branchte").map { it.first })
        }
    }

    @Test fun `the facts of an engine line are not questions of the engine`() {
        start()
        touch()
        withEnglish {
            // the line says by itself whether its word is one of another language
            SuffixChain.factsForRecording("teamde")
            assertFalse("teamde" in askedAt("branchte").map { it.first })
        }
    }

    @Test fun `a tapped slot`() {
        start()
        val typed = info("ya", SuggestedWordInfo.KIND_TYPED, Dictionary.DICTIONARY_USER_TYPED)
        val form = info("yapıyorum", SuggestedWordInfo.KIND_COMPLETION, SuffixChain.SOURCE)
        Recording.pick(suggestions(typed, info("yap", SuggestedWordInfo.KIND_COMPLETION, SuffixChain.SOURCE), form), form, true, true)
        val pick = last("pick")
        assertEquals(listOf("2", "yapıyorum", "continuation", "true", "true"), listOf("slot", "w", "kind", "open", "autoSpace").map { pick.text(it) })

        Recording.pick(suggestions(typed), info("the", SuggestedWordInfo.KIND_CORRECTION, Dictionary.PhonyDictionary("main")), false, false)
        assertEquals("-1", last("pick").text("slot"))
        assertEquals("heliboard", last("pick").text("kind"))
    }

    @Test fun `the field line is written once the dot is on screen`() {
        Recording.toggle(info("a", text))
        // since 0.17.0 the line shows only what was typed in the recording (design 7.23)
        touch()
        Recording.word("before", "before", false, " ")
        touch()
        Recording.word("after", "after", false, " ")
        markOnScreen = false
        lines.clear()
        assertFalse(Recording.owesFieldLine())
        Recording.fieldShown(text, 0, "before", "after") // too early: the dot is not on screen
        assertTrue(lines.isEmpty())

        markOnScreen = true
        assertTrue(Recording.owesFieldLine())
        Recording.fieldShown(text, 3, "before", "after")
        val field = last("field")
        assertEquals(listOf("text", "1", "3", "before", "after"), listOf("kind", "inputType", "imeOptions", "before", "after").map { field.text(it) })

        assertFalse(Recording.owesFieldLine()) // once per field
        Recording.fieldShown(text, 0, "before", "after")
        assertEquals(1, lines.size)

        Recording.fieldOpened(info("a", text)) // the next field of the same app
        assertTrue(Recording.owesFieldLine())
    }

    @Test fun `the emoji view is noted though nothing in it is recorded`() {
        start()
        markOnScreen = false // the view covers the bar
        Recording.view("emoji", true)
        Recording.key(0x1F600, Event.NOT_A_KEY_CODE, 100, 100, false)
        Recording.other("text", 2, "😀")
        Recording.keyboard(emptyKeyboard()) // back to the letters: the view is closed
        assertEquals(listOf("view", "view"), kinds())
        assertEquals(listOf("true", "false"), recorded().map { it.text("open") })
        assertEquals(listOf("emoji", "emoji"), recorded().map { it.text("which") })
        assertFalse(lines.any { "😀" in it })
    }

    @Test fun `from the emoji view straight into the clipboard view`() {
        start()
        Recording.view("emoji", true)
        Recording.view("emoji", true) // shown again: no second line
        Recording.view("clipboard", true)
        Recording.keyboard(emptyKeyboard())
        Recording.keyboard(emptyKeyboard())
        assertEquals(
            listOf("emoji" to "true", "emoji" to "false", "clipboard" to "true", "clipboard" to "false"),
            recorded().map { it.text("which") to it.text("open") },
        )
    }

    @Test fun `no view line in a field that pauses`() {
        start()
        Recording.fieldOpened(info("a", password))
        Recording.view("emoji", true)
        assertTrue(lines.isEmpty())
    }

    @Test fun `a clipboard suggestion leaves only its length`() {
        start()
        Recording.other("clipboard", 9, null)
        Recording.other("text", 9, "gizli şey") // how the keyboard writes the tapped clipboard suggestion
        Recording.other("text", 4, ".com")
        assertEquals(listOf("other", "other"), kinds())
        assertFalse(lines.any { "gizli" in it })
        assertEquals("9", recorded()[0].text("len"))
        assertEquals(".com", recorded()[1].text("w"))
    }

    @Test fun `a clipboard suggestion that closes an open word does not become its separator`() {
        start()
        touch()
        Recording.other("clipboard", 9, null)
        Recording.other("text", 9, "gizli şey")
        Recording.word("yap", "yap", false, "gizli şey") // the open word is closed with the text as its separator
        assertFalse(lines.any { "gizli" in it })
        assertEquals("", last("word").text("sep"))
    }

    @Test fun `after a clipboard suggestion the next word keeps its own separator`() {
        start()
        Recording.other("clipboard", 9, null)
        Recording.other("text", 9, "gizli şey") // no word was open
        Recording.bar(suggestions(info("gel", SuggestedWordInfo.KIND_PREDICTION, SuffixChain.FILL_SOURCE)))
        Recording.pick(suggestions(info("gel", 0, SuffixChain.FILL_SOURCE)), info("gel", 0, SuffixChain.FILL_SOURCE), false, false)
        Recording.word("", "gel", true, " ")
        assertEquals(" ", last("word").text("sep"))
    }

    @Test fun `paste and voice`() {
        start()
        Recording.other("paste", 12, null)
        Recording.other("paste", -1, null)
        Recording.other("slide", 5, "geldi")
        assertEquals("12", recorded()[0].text("len"))
        assertFalse("len" in recorded()[1])
        assertEquals("geldi", recorded()[2].text("w"))
    }

    @Test fun `a cursor move and a change of the table`() {
        start()
        val form = info("yapıyorum", SuggestedWordInfo.KIND_COMPLETION, SuffixChain.SOURCE)
        Recording.pick(suggestions(form), form, true, true) // the form whose automatic space was wrong: tapped, so known
        touch()
        Recording.word("yapıyorumd", "yapıyorumd", false, " ") // since 0.17.0 only what was typed is shown in letters (design 7.23)
        clock = 6000
        Recording.cursor(18, 3, 3, "yap", "ıyorumd")
        Recording.table("spaceWrong", "yapıyorum")
        val cursor = last("cursor")
        assertEquals(listOf("6000", "18", "3", "3", "yap", "ıyorumd"), listOf("t", "from", "to", "selEnd", "before", "after").map { cursor.text(it) })
        assertEquals("spaceWrong", last("table").text("what"))
        assertEquals("yapıyorum", last("table").text("w"))
    }

    @Test fun `nothing of typing is recorded while off or paused`() {
        fun everything() {
            Recording.key('y'.code, Event.NOT_A_KEY_CODE, 588, 70, false)
            Recording.backspace("ya", "y", null, false, false)
            Recording.engine("ya", null, false, false, false, false, false, false, null, false, false)
            Recording.bar(suggestions(info("ya", SuggestedWordInfo.KIND_TYPED, Dictionary.DICTIONARY_USER_TYPED)))
            Recording.pick(suggestions(info("ya", 0, SuffixChain.SOURCE)), info("ya", 0, SuffixChain.SOURCE), true, false)
            Recording.word("ya", "ya", false, " ")
            Recording.undo("autospace", "ya")
            Recording.undo("fix", "ya")
            Recording.cursor(1, 0, 0, "", "ya")
            Recording.other("paste", 3, null)
            Recording.table("learn", "ya")
            Recording.fieldShown(text, 0, "ya", "")
        }
        everything() // off
        assertTrue(lines.isEmpty())

        start()
        markOnScreen = false // no bar
        everything()
        assertTrue(lines.isEmpty())

        markOnScreen = true
        Recording.fieldOpened(info("a", password))
        lines.clear()
        everything()
        assertTrue(lines.isEmpty())
    }

    @Test fun `a fix taken back just before the end is still written`() {
        start()
        touch()
        Recording.word("yaoacak", "yapacak", false, " ") // the fix that is taken back: an undo of a word without a line is left out
        Recording.undo("fix", "yaoacak")
        Recording.toggle(info("a", text))
        assertEquals(listOf("word", "undo", "end"), kinds())
    }

    // ------- since 0.17.0: text that was not typed in the recording is dots (design 7.23) -------

    /**
     * The owner typed a letter here, so the lines about the word the keyboard holds are written
     * (since 0.17.0 they are left out for a word nobody typed, design 7.23). The key's own lines
     * are taken away again: these tests are about the lines that follow.
     */
    private fun touch() {
        val before = lines.size
        Recording.key('x'.code, Event.NOT_A_KEY_CODE, 588, 70, false)
        while (lines.size > before) lines.removeAt(lines.size - 1)
    }

    /** Types [word] key by key and ends it with a space, as the keyboard reports it. */
    private fun typeWord(word: String) {
        word.forEach { Recording.key(it.code, Event.NOT_A_KEY_CODE, 588, 70, false) }
        Recording.word(word, word, false, " ")
    }

    @Test fun `a field line over text that was not typed holds dots`() {
        start()
        Recording.fieldShown(text, 0, "eski yazı ", " sonra")
        assertEquals("•••• •••• ", last("field").text("before"))
        assertEquals(" •••••", last("field").text("after"))
    }

    @Test fun `a cursor line shows typed words and dots for the rest`() {
        start()
        typeWord("masa")
        Recording.cursor(0, 9, 9, "eski masa", " var")
        assertEquals("•••• masa", last("cursor").text("before"))
        assertEquals(" •••", last("cursor").text("after"))
    }

    @Test fun `a backspace through a typed word shows its letters`() {
        start()
        typeWord("masa")
        Recording.backspace("masa", "mas", null, false, false)
        assertEquals("a", last("backspace").text("deleted"))
    }

    @Test fun `a backspace run from typed into pasted text`() {
        start()
        typeWord("masa")
        lines.clear()
        var box = "gizli masa"
        repeat(7) {
            Recording.backspace(box, box.dropLast(1), null, false, true)
            box = box.dropLast(1)
        }
        assertEquals(listOf("a", "s", "a", "m", " ", "•", "•"), recorded().map { it.text("deleted") })
        assertTrue(recorded().all { it.text("what") == "letter" })
        assertFalse(lines.any { "gizli" in it || "li" in it })
    }

    @Test fun `a selection over typed and pasted text`() {
        start()
        typeWord("masa")
        Recording.backspace("", "", "gizli masa", false, false)
        assertEquals("••••• masa", last("backspace").text("deleted"))
        assertEquals("selection", last("backspace").text("what"))
    }

    @Test fun `several pasted words deleted at once are dots of their length`() {
        start()
        Recording.backspace("gizli şey", "gizli ", null, true, false)
        assertEquals("•••", last("backspace").text("deleted"))
        assertEquals("word", last("backspace").text("what"))
    }

    @Test fun `a new recording does not know the words of the one before`() {
        start()
        typeWord("masa")
        Recording.toggle(info("a", text)) // the key stops
        start()
        Recording.cursor(0, 4, 4, "masa", "")
        assertEquals("••••", last("cursor").text("before"))
    }

    @Test fun `a tapped word, a slid word and the letters a fix taken back brings back are known`() {
        start()
        touch()
        val form = info("yapıyorum", SuggestedWordInfo.KIND_COMPLETION, SuffixChain.SOURCE)
        Recording.pick(suggestions(form), form, true, true)
        Recording.other("slide", 5, "geldi")
        touch()
        Recording.word("gelirkem", "gelirken", false, " ")
        Recording.undo("fix", "gelirkem")
        Recording.cursor(0, 30, 30, "gizli yapıyorum geldi gelirkem", "")
        assertEquals("••••• yapıyorum geldi gelirkem", last("cursor").text("before"))
    }

    @Test fun `what the clipboard held is not known, also when the keyboard writes it`() {
        start()
        touch()
        Recording.other("clipboard", 9, null)
        Recording.other("text", 9, "gizli şey")
        Recording.word("yap", "yap", false, "gizli şey")
        Recording.other("paste", 5, null)
        Recording.cursor(0, 13, 13, "yap gizli şey", "")
        assertEquals("yap ••••• •••", last("cursor").text("before"))
    }

    // ------- since 0.17.0: the ring, its tap, and starts by hand (design 7.23) -------

    private fun key(letter: Char = 'y') = Recording.key(letter.code, Event.NOT_A_KEY_CODE, 588, 70, false)
    private fun sessions() = recorded().filter { it.text("e") == "session" }

    @Test fun `the arrow's place in each situation`() {
        val box = info("a", text)
        Recording.fieldOpened(box) // an app not on the list
        assertFalse(Recording.wantsRing)
        assertFalse(Recording.wantsMark)

        Recording.toggle(box) // recording
        assertTrue(Recording.wantsMark)
        assertFalse(Recording.wantsRing)
        Recording.fieldOpened(info("a", password)) // a recording that pauses
        assertFalse(Recording.wantsMark)
        assertFalse(Recording.wantsRing)
        Recording.fieldOpened(box)

        Recording.toggle(box) // stopped: the app is on the list now
        assertTrue(Recording.wantsRing)
        assertFalse(Recording.wantsMark)

        Recording.fieldOpened(info("a", password))
        assertFalse(Recording.wantsRing)
        Recording.fieldOpened(info("a", InputType.TYPE_CLASS_NUMBER))
        assertFalse(Recording.wantsRing)

        prefs.edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true) }
        Recording.fieldOpened(box)
        assertFalse(Recording.wantsRing)
        prefs.edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, false) }

        Recording.fieldOpened(info("b", text)) // another app
        assertFalse(Recording.wantsRing)
        assertFalse(Recording.wantsMark)

        Recording.fieldOpened(box)
        assertTrue(Recording.wantsRing)
    }

    @Test fun `a box that opens redraws the arrow's place, also while nothing is recorded`() {
        Recording.fieldOpened(info("a", text))
        assertEquals(1, marksRefreshed)
        assertTrue(lines.isEmpty())
        assertTrue(messages.isEmpty())
    }

    @Test fun `a tap on the ring starts, the session says ring, and the app need not be tapped twice`() {
        val box = info("a", text)
        Recording.toggle(box)
        Recording.toggle(box)
        Recording.fieldOpened(box) // the app was closed and opened again
        lines.clear()
        messages.clear()
        marksRefreshed = 0

        Recording.markTapped()
        assertTrue(Recording.isOn)
        assertTrue(Recording.wantsMark)
        assertFalse(Recording.wantsRing)
        assertEquals("session", recorded().single().text("e"))
        assertEquals("ring", recorded().single().text("start"))
        assertEquals("a", recorded().single().text("app"))
        assertEquals(listOf(R.string.recording_on), messages)
        assertEquals(1, marksRefreshed)
    }

    @Test fun `a tap on the dot stops with the reason key and a message, the Record key stops without one`() {
        val box = info("a", text)
        Recording.toggle(box)
        messages.clear()
        Recording.markTapped()
        assertFalse(Recording.isOn)
        assertEquals("key", last("end").text("why"))
        assertEquals(listOf(R.string.recording_stopped_dot), messages)
        assertTrue(Recording.wantsRing)

        Recording.markTapped() // the ring
        messages.clear()
        Recording.toggle(box)
        assertFalse(Recording.isOn)
        assertTrue(messages.isEmpty())
    }

    @Test fun `a tap where a recording pauses does nothing`() {
        Recording.toggle(info("a", text))
        Recording.fieldOpened(info("a", password))
        lines.clear()
        messages.clear()
        Recording.markTapped()
        assertTrue(Recording.isOn)
        assertTrue(lines.isEmpty())
        assertTrue(messages.isEmpty())
    }

    @Test fun `an app joins the list at a start by hand`() {
        Recording.toggle(info("a", text)) // the Record key, in a box the recorder was not told about before
        assertEquals(setOf("a"), memory.apps)
        Recording.toggle(info("a", text))
        assertTrue(Recording.wantsRing)

        Recording.toggle(info("b", password)) // no start, no place on the list
        assertEquals(setOf("a"), memory.apps)
        assertEquals(setOf("a"), RecordingMemory(stateFile).apps)
    }

    @Test fun `no start with a full file, a message and no line`() {
        size = RecordingFile.FULL_BYTES
        Recording.toggle(info("b", text)) // the Record key
        assertFalse(Recording.isOn)
        assertFalse(Recording.wantsMark)
        assertTrue(lines.isEmpty())
        assertEquals(listOf(R.string.recording_full), messages)
        assertTrue(memory.apps.isEmpty())

        memory.startedByHand("a")
        Recording.fieldOpened(info("a", text))
        assertTrue(Recording.wantsRing)
        messages.clear()
        Recording.markTapped() // the ring
        assertFalse(Recording.isOn)
        assertTrue(lines.isEmpty())
        assertEquals(listOf(R.string.recording_full), messages)
        assertTrue(Recording.wantsRing)

        size = RecordingFile.FULL_BYTES - 1
        Recording.markTapped()
        assertTrue(Recording.isOn)
    }

    @Test fun `the almost full message once a day`() {
        val box = info("a", text)
        fun startAndStop(): List<Int> {
            messages.clear()
            Recording.toggle(box)
            val said = messages.toList()
            Recording.toggle(box)
            return said
        }
        size = RecordingFile.ALMOST_FULL_BYTES - 1
        assertEquals(listOf(R.string.recording_on), startAndStop())
        size = RecordingFile.ALMOST_FULL_BYTES
        assertEquals(listOf(R.string.recording_on_almost_full), startAndStop())
        assertEquals(listOf(R.string.recording_on), startAndStop())
        Recording.fieldOpened(box)
        messages.clear()
        Recording.markTapped() // the ring, the same day
        assertEquals(listOf(R.string.recording_on), messages)
        Recording.markTapped()
        today = today.plusDays(1)
        assertEquals(listOf(R.string.recording_on_almost_full), startAndStop())
    }

    @Test fun `in an automatic app a start by hand counts from the last line and a stop by hand stays off`() {
        withAutomaticApp()
        val box = info(auto, text)
        Recording.fieldOpened(box)
        assertTrue(Recording.wantsRing) // always on the list
        Recording.toggle(box)
        assertEquals(listOf(R.string.recording_on_here), messages)
        assertEquals("key", sessions().single().text("start"))
        assertTrue(memory.apps.isEmpty()) // without being written on it

        clock = RecordingState.LIMIT_MS - 1
        key()
        clock = 2 * RecordingState.LIMIT_MS - 2
        assertTrue(Recording.live())

        messages.clear()
        Recording.toggle(box)
        assertFalse(Recording.isOn)
        assertEquals("key", last("end").text("why"))
        assertEquals(listOf(R.string.recording_stopped_stays_off), messages)
        assertFalse(memory.startsItself(auto))
        assertTrue(Recording.wantsRing)

        Recording.markTapped() // the ring takes the stop back
        assertEquals("ring", sessions().last().text("start"))
        assertTrue(memory.startsItself(auto))
        messages.clear()
        Recording.markTapped() // the dot
        assertEquals(listOf(R.string.recording_stopped_stays_off), messages)
        assertFalse(memory.startsItself(auto))
        assertFalse(RecordingMemory(stateFile).startsItself(auto))
    }

    @Test fun `a recording begun in an automatic app, left alone, ends with idle and says so`() {
        withAutomaticApp()
        Recording.toggle(info(auto, text))
        clock = 1000
        key()
        messages.clear()
        clock = 1000 + RecordingState.LIMIT_MS
        assertFalse(Recording.live())
        assertFalse(Recording.isOn)
        assertEquals("idle", last("end").text("why"))
        assertEquals(listOf(R.string.recording_stopped_idle), messages)
        assertTrue(memory.startsItself(auto)) // not the owner's stop
    }

    @Test fun `the timer asks again while a recording that counts from its last line is written to`() {
        withAutomaticApp()
        Recording.toggle(info(auto, text))
        clock = RecordingState.LIMIT_MS - 1000
        key()
        clock = RecordingState.LIMIT_MS
        ShadowLooper.idleMainLooper(RecordingState.LIMIT_MS, TimeUnit.MILLISECONDS)
        assertTrue(Recording.isOn)
        clock = 2 * RecordingState.LIMIT_MS - 1000
        ShadowLooper.idleMainLooper(RecordingState.LIMIT_MS - 1000, TimeUnit.MILLISECONDS)
        assertFalse(Recording.isOn)
        assertEquals("idle", last("end").text("why"))
    }

    @Test fun `a stop by hand in an app that is not automatic is not the owner's stop`() {
        val box = info("a", text)
        Recording.toggle(box)
        Recording.markTapped()
        assertFalse("\"stopped\":[\"a" in stateFile.readText())
    }

    @Test fun `a box without an app shows the arrow and never starts`() {
        memory.startedByHand("a")
        for (box in listOf(null, info(null, text))) {
            Recording.fieldOpened(info("a", text))
            assertTrue(Recording.wantsRing)
            Recording.fieldOpened(box)
            assertFalse(Recording.wantsRing)
            assertFalse(Recording.wantsMark)
            Recording.markTapped()
            Recording.toggle(box)
            assertFalse(Recording.isOn)
            assertFalse(Recording.wantsRing)
        }
        assertTrue(lines.isEmpty())
        assertEquals(setOf("a"), memory.apps)
    }

    @Test fun `no ring while the mode is disabled`() {
        val box = info("a", text)
        Recording.setMode(latinIME, true)
        Recording.toggle(box)
        Recording.toggle(box)
        Recording.fieldOpened(box)
        assertTrue(Recording.wantsRing)
        lines.clear()
        messages.clear()

        Recording.setMode(latinIME, false)
        assertFalse(Recording.wantsRing)
        Recording.fieldOpened(box)
        assertFalse(Recording.wantsRing)
        Recording.markTapped()
        assertFalse(Recording.isOn)
        assertTrue(lines.isEmpty())
        assertTrue(messages.isEmpty())

        Recording.setMode(latinIME, true) // the list was kept
        assertTrue(Recording.wantsRing)
    }

    @Test fun `a keyboard that was started again shows the arrow until a box opens`() {
        val box = info("a", text)
        Recording.toggle(box)
        Recording.toggle(box)
        assertTrue(Recording.wantsRing)
        attach()
        assertFalse(Recording.wantsRing)
        Recording.fieldOpened(box)
        assertTrue(Recording.wantsRing)
    }

    // ------- since 0.17.0: the start by itself (design 7.23) -------

    /** A box opens as the keyboard reports it: first the box, then, once its settings are loaded, that it is ready. */
    private fun open(app: String?, type: Int) {
        Recording.fieldOpened(info(app, type))
        Recording.fieldReady()
    }

    @Test fun `a text box of the automatic app starts by itself`() {
        withAutomaticApp()
        open(auto, text)
        assertTrue(Recording.isOn)
        assertTrue(Recording.wantsMark)
        assertFalse(Recording.wantsRing)
        val session = recorded().single()
        assertEquals("session", session.text("e"))
        assertEquals("auto", session.text("start"))
        assertEquals(auto, session.text("app"))
        assertEquals(listOf(R.string.recording_on_auto), messages)
        assertTrue(memory.apps.isEmpty()) // a start by itself adds nothing to the list
        assertTrue(Recording.owesFieldLine())
    }

    @Test fun `nothing starts by itself where a condition does not hold`() {
        withAutomaticApp()
        open("a", text) // another app
        assertFalse(Recording.isOn)
        open(auto, password)
        assertFalse(Recording.isOn)
        open(auto, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        assertFalse(Recording.isOn)
        prefs.edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true) }
        open(auto, text)
        assertFalse(Recording.isOn)
        prefs.edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, false) }
        prefs.edit { putBoolean(Recording.PREF_MODE, false) }
        open(auto, text)
        assertFalse(Recording.isOn)
        prefs.edit { putBoolean(Recording.PREF_MODE, true) }
        assertTrue(lines.isEmpty())
        assertTrue(messages.isEmpty())

        open(auto, text)
        assertTrue(Recording.isOn)
        open(auto, text) // a recording already runs here
        Recording.fieldReady()
        assertEquals(1, sessions().size)
        assertEquals(listOf(R.string.recording_on_auto), messages)
    }

    @Test fun `the built-in automatic app is the Google app`() {
        open("com.google.android.googlequicksearchbox", text)
        assertEquals("auto", sessions().single().text("start"))
    }

    @Test fun `a box without an app does not start by itself`() {
        withAutomaticApp()
        Recording.fieldReady() // before any box
        open(null, text)
        Recording.fieldOpened(null)
        Recording.fieldReady()
        assertFalse(Recording.isOn)
        assertTrue(lines.isEmpty())
        assertTrue(messages.isEmpty())
    }

    @Test fun `the owner's stop holds through a restart, and a tap takes it back`() {
        withAutomaticApp()
        open(auto, text)
        Recording.markTapped() // the dot
        assertFalse(Recording.isOn)
        lines.clear()
        open(auto, text)
        assertFalse(Recording.isOn)
        assertTrue(lines.isEmpty())

        Recording.resetForTest() // the keyboard, or the phone, was started again
        attach()
        startRecorder()
        open(auto, text)
        assertFalse(Recording.isOn)
        assertTrue(lines.isEmpty())
        assertTrue(Recording.wantsRing)

        Recording.markTapped() // the ring
        assertEquals("ring", sessions().single().text("start"))
        open("b", text)
        assertEquals("app", last("end").text("why"))
        lines.clear()
        open(auto, text) // the next visit
        assertEquals("auto", sessions().single().text("start"))
    }

    @Test fun `it ends 15 minutes after its last line and starts again at the next box`() {
        withAutomaticApp()
        open(auto, text)
        clock = RecordingState.LIMIT_MS - 1
        key()
        clock = 2 * RecordingState.LIMIT_MS - 2
        assertTrue(Recording.live())
        clock = 2 * RecordingState.LIMIT_MS - 1 // left alone
        lines.clear()
        messages.clear()
        open(auto, text)
        assertEquals(listOf("end", "session"), kinds())
        assertEquals("idle", last("end").text("why"))
        assertEquals("auto", last("session").text("start"))
        assertEquals("0", last("session").text("t"))
        assertEquals(listOf(R.string.recording_on_auto), messages) // only the start's message
        assertTrue(Recording.live())
    }

    @Test fun `coming from another app only the start's message is shown`() {
        withAutomaticApp()
        Recording.toggle(info("a", text))
        lines.clear()
        messages.clear()
        open(auto, text)
        assertEquals(listOf("end", "session"), kinds())
        assertEquals("app", last("end").text("why"))
        assertEquals("auto", last("session").text("start"))
        assertEquals(listOf(R.string.recording_on_auto), messages)
    }

    @Test fun `leaving the automatic app ends the recording there and says so`() {
        withAutomaticApp()
        open(auto, text)
        messages.clear()
        open("b", text)
        assertFalse(Recording.isOn)
        assertEquals("app", last("end").text("why"))
        assertEquals(listOf(R.string.recording_stopped_app), messages)
        assertTrue(memory.startsItself(auto))
    }

    @Test fun `a recording ended at a box where nothing starts by itself says why`() {
        withAutomaticApp()
        open(auto, text)
        memory.stoppedByHand(auto) // as if the owner had stopped there before; this recording runs on
        clock = RecordingState.LIMIT_MS
        messages.clear()
        open(auto, text)
        assertFalse(Recording.isOn)
        assertEquals(listOf(R.string.recording_stopped_idle), messages)
    }

    @Test fun `the session line holds the settings of its own box`() {
        withAutomaticApp()
        fun load(box: EditorInfo) =
            Settings.getInstance().loadSettings(latinIME, Locale.forLanguageTag("tr"), InputAttributes(box, false, latinIME.packageName))
        load(info("a", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)) // the box before: an address, never corrected
        assertFalse(Settings.getValues().mAutoCorrectEnabled)

        val box = info(auto, text)
        Recording.fieldOpened(box) // the keyboard says so before it loads the new box's settings
        assertTrue(lines.isEmpty())
        load(box)
        Recording.fieldReady()
        assertEquals("true", sessions().single()["settings"]!!.jsonObject.text("autoCorrection"))
    }

    @Test fun `with a full file nothing starts and the message shows once a day`() {
        withAutomaticApp()
        size = RecordingFile.FULL_BYTES
        open(auto, text)
        open(auto, text)
        assertFalse(Recording.isOn)
        assertTrue(lines.isEmpty())
        assertEquals(listOf(R.string.recording_full), messages)
        assertTrue(Recording.wantsRing)
        today = today.plusDays(1)
        open(auto, text)
        assertEquals(listOf(R.string.recording_full, R.string.recording_full), messages)
        assertTrue(lines.isEmpty())
    }

    @Test fun `a start by itself with the file almost full says so once a day`() {
        withAutomaticApp()
        size = RecordingFile.ALMOST_FULL_BYTES
        open(auto, text)
        open("b", text)
        messages.clear()
        open(auto, text)
        assertEquals(listOf(R.string.recording_on_auto), messages)
        assertEquals(listOf("auto", "auto"), sessions().map { it.text("start") })
    }

    @Test fun `the almost full message of a start by itself is the first one of the day`() {
        withAutomaticApp()
        size = RecordingFile.ALMOST_FULL_BYTES
        open(auto, text)
        assertEquals(listOf(R.string.recording_on_almost_full), messages)
    }

    @Test fun `Delete does not set the owner's stop`() {
        withAutomaticApp()
        open(auto, text)
        deleteRecording(latinIME)
        assertFalse(Recording.isOn)
        lines.clear()
        open(auto, text)
        assertEquals("auto", sessions().single().text("start"))
    }

    @Test fun `the mode switched off ends it without the owner's stop`() {
        withAutomaticApp()
        Recording.setMode(latinIME, true)
        open(auto, text)
        Recording.setMode(latinIME, false)
        assertFalse(Recording.isOn)
        assertEquals("off", last("end").text("why"))
        assertTrue(memory.startsItself(auto))
        lines.clear()
        open(auto, text)
        assertTrue(lines.isEmpty()) // the mode is off

        Recording.setMode(latinIME, true)
        open(auto, text)
        assertEquals("auto", sessions().single().text("start"))
    }

    // Seen on the emulator: after a password box the address bar kept the password box's icon while a
    // recording ran, and the first key there was not recorded. The bar draws by the box's settings,
    // which are loaded only after fieldOpened.
    @Test fun `a box whose settings are loaded redraws the arrow's place while a recording runs too`() {
        Recording.toggle(info("a", text))
        Recording.fieldOpened(info("a", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI))
        marksRefreshed = 0
        Recording.fieldReady()
        assertEquals(1, marksRefreshed)
        assertTrue(Recording.isOn)
    }

    @Test fun `a box whose settings are loaded redraws the arrow's place`() {
        Recording.fieldOpened(info("a", text))
        marksRefreshed = 0
        Recording.fieldReady()
        assertEquals(1, marksRefreshed)
    }

    // ---- a word the keyboard takes up at the cursor (seen on the emulator: right after a paste the
    // word the cursor rests behind was in the engine and bar lines, though nobody touched it) ----

    private fun typedBar(word: String, vararg more: String) = suggestions(
        info(word, SuggestedWordInfo.KIND_TYPED, Dictionary.DICTIONARY_USER_TYPED),
        *more.map { info(it, SuggestedWordInfo.KIND_COMPLETION, SuffixChain.SOURCE) }.toTypedArray(),
    )
    private fun engine(typed: String) = Recording.engine(typed, null, false, true, false, false, false, false, null, false, false)

    @Test fun `the lines about a word that was not typed are left out`() {
        start()
        Recording.cursor(0, 18, 18, "kırmızı balon uçtu", "") // a paste through the app's menu
        engine("uçtu")
        Recording.bar(typedBar("uçtu", "uçtuk", "uçtum"))
        Recording.key(' '.code, Event.NOT_A_KEY_CODE, 540, 700, false)
        Recording.word("uçtu", "uçtu", false, " ")
        Recording.table("learn", "uçtu")
        assertEquals(listOf("cursor", "key"), kinds().filter { it != "keyboard" })
        assertFalse(lines.any { "uçt" in it }, lines.toString())
    }

    @Test fun `a fix of a word that was not typed, and its undo, are left out`() {
        start()
        Recording.cursor(0, 3, 3, "teh", "")
        Recording.key(' '.code, Event.NOT_A_KEY_CODE, 540, 700, false)
        Recording.word("teh", "the", false, " ")
        Recording.undo("fix", "teh")
        Recording.backspace("the ", "teh", null, false, false)
        assertFalse(lines.any { "teh" in it || "the" in it }, lines.toString())
    }

    @Test fun `a draft from before the recording is not in the lines either`() {
        start() // the cursor rests behind the draft's last word
        engine("taslak")
        Recording.bar(typedBar("taslak", "taslaklar"))
        assertTrue(kinds().none { it == "engine" || it == "bar" }, kinds().toString())
    }

    @Test fun `once a letter is typed into such a word its lines are written`() {
        start()
        Recording.cursor(0, 4, 4, "uçtu", "")
        Recording.key('m'.code, Event.NOT_A_KEY_CODE, 588, 70, false)
        engine("uçtum")
        Recording.bar(typedBar("uçtum"))
        Recording.key(' '.code, Event.NOT_A_KEY_CODE, 540, 700, false)
        Recording.word("uçtum", "uçtum", false, " ")
        assertEquals(listOf("cursor", "key", "engine", "bar", "key", "word"), kinds().filter { it != "keyboard" })
    }

    @Test fun `once a letter of such a word is deleted its lines are written`() {
        start()
        Recording.cursor(0, 4, 4, "uçtu", "")
        Recording.backspace("uçtu", "uçt", null, false, false)
        engine("uçt")
        assertEquals("uçt", last("engine").text("typed"))
        assertEquals("•", last("backspace").text("deleted")) // what was there is still not shown
    }

    @Test fun `a word of this recording that the keyboard takes up again keeps its lines`() {
        start()
        typeWord("geldim")
        lines.clear()
        Recording.backspace("geldim ", "geldim", null, false, false) // only the space
        engine("geldim")
        Recording.bar(typedBar("geldim", "geldimi"))
        Recording.table("unlearn", "geldim")
        assertEquals(listOf("backspace", "engine", "bar", "table"), kinds())
    }

    @Test fun `another box of the app does not inherit the touch of the word before`() {
        start()
        Recording.key('m'.code, Event.NOT_A_KEY_CODE, 588, 70, false) // a letter, and no word line after it
        Recording.fieldOpened(info("a", text)) // a second box, with a draft
        engine("taslak")
        assertTrue(kinds().none { it == "engine" }, kinds().toString())
    }

    @Test fun `a bar that holds no typed word is written beside text that was not typed`() {
        start()
        Recording.cursor(0, 5, 5, "uçtu ", "")
        Recording.bar(suggestions(info("ve", SuggestedWordInfo.KIND_PREDICTION, SuffixChain.FILL_SOURCE)))
        assertEquals("bar", kinds().last())
    }

    @Test fun `a word dropped on the bin is written though it was not typed`() {
        start()
        Recording.table("forget", "uçtuk")
        assertEquals("forget", last("table").text("what"))
    }

    // ---- found by the review of the branch ----

    @Test fun `what the keyboard asks while it learns a word that was not typed is on no later line`() {
        start()
        withEnglish {
            Recording.cursor(0, 6, 6, "secret", "") // a paste through the app's menu
            Recording.key(' '.code, Event.NOT_A_KEY_CODE, 540, 700, false)
            SuffixChain.keepsAsTyped("secret") // asked where the space decides what it writes
            Recording.word("secret", "secret", false, " ")
            SuffixChain.learn("secret", false)
            Recording.key('b'.code, Event.NOT_A_KEY_CODE, 588, 70, false)
            val asked = askedAt("branchte")
            assertTrue("branch" to true in asked, "$asked")
            assertFalse(lines.any { "secret" in it }, lines.filter { "secret" in it }.toString())
        }
    }

    @Test fun `what the keyboard asks about a word that was not typed is on no later line`() {
        start()
        withEnglish {
            Recording.cursor(0, 6, 6, "secret", "")
            SuffixBar.answer("secret", CapsMode.OFF) // the lookup for the word the keyboard took up
            engine("secret")
            Recording.key('b'.code, Event.NOT_A_KEY_CODE, 588, 70, false)
            askedAt("branchte")
            assertFalse(lines.any { "secret" in it }, lines.filter { "secret" in it }.toString())
        }
    }

    @Test fun `the questions of a typed word are still written after the cursor rests on a word that was not typed`() {
        start()
        withEnglish {
            "branchte".forEach { Recording.key(it.code, Event.NOT_A_KEY_CODE, 588, 70, false) }
            SuffixChain.keepsAsTyped("branchte") // asked on the main thread, written with the next engine line
            Recording.word("branchte", "branchte", false, " ")
            Recording.cursor(9, 6, 6, "secret", " branchte") // the cursor is put behind a pasted word
            engine("secret")
            Recording.key('b'.code, Event.NOT_A_KEY_CODE, 588, 70, false)
            Recording.engine("b", null, false, false, false, false, false, false, null, false, false)
            val asked = last("engine")["asked"]!!.jsonArray.map { it.jsonObject["w"]!!.jsonPrimitive.content }
            assertTrue("branch" in asked, "$asked")
        }
    }

    @Test fun `the table's line of a word typed with a capital is written`() {
        start()
        typeWord("Bugün")
        Recording.table("learn", "bugün") // the table keeps it without the capital that began the sentence
        assertEquals("bugün", last("table").text("w"))
        typeWord("Işık")
        Recording.table("learn", "ışık")
        assertEquals("ışık", last("table").text("w"))
        typeWord("It")
        Recording.table("learn", "it") // by the rules of the other language
        assertEquals("it", last("table").text("w"))
        Recording.table("leaveAlone", "bugün")
        assertEquals("leaveAlone", last("table").text("what"))
    }

    @Test fun `a deletion that ends in front of a word leaves that word untouched`() {
        start()
        Recording.cursor(0, 7, 7, "alpha b", "")
        Recording.backspace("alpha b", "alpha", null, false, true) // a held backspace takes two characters at a time
        engine("alpha")
        Recording.bar(typedBar("alpha", "alphas"))
        assertTrue(kinds().none { it == "engine" || it == "bar" }, lines.toString())
    }

    @Test fun `a selection deleted behind a word leaves that word untouched`() {
        start()
        Recording.cursor(5, 5, 10, "alpha", "")
        Recording.backspace("alpha", "alpha", " beta", false, false) // the text before a selection is the text before its start
        engine("alpha")
        assertTrue(kinds().none { it == "engine" }, lines.toString())
    }

    @Test fun `a start on the ring has the line about its box written at once`() {
        memory.startedByHand("a")
        Recording.fieldOpened(info("a", text))
        fieldLinesAsked = 0
        Recording.markTapped() // the ring
        assertTrue(Recording.isOn)
        assertEquals(1, fieldLinesAsked) // before the first key: the reader drops the word that is open at a field line
        Recording.markTapped() // the dot
        assertEquals(1, fieldLinesAsked)
        Recording.toggle(info("a", text)) // the Record key: the keyboard writes the line on that path itself
        assertEquals(1, fieldLinesAsked)
    }
}
