// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import java.util.Locale
import io.github.kadirhas.eklemeli.LanguageReading
import io.github.kadirhas.eklemeli.LanguageOnly
import io.github.kadirhas.eklemeli.SuffixBar
import io.github.kadirhas.eklemeli.SuffixChain
import io.github.kadirhas.eklemeli.KeyboardPicture
import io.github.kadirhas.eklemeli.TestKeys
import io.github.kadirhas.eklemeli.TurkishKeys
import io.github.kadirhas.eklemeli.TwinFacts
import io.github.kadirhas.eklemeli.WideTurkishKeys
import io.github.kadirhas.eklemeli.UsKeys
import suffixchain.engine.EngineOptions
import suffixchain.engine.LanguagePack
import suffixchain.engine.LetterSwaps
import suffixchain.engine.PackEntry
import suffixchain.engine.SentenceLanguage
import suffixchain.engine.SuffixEngine
import io.github.kadirhas.eklemeli.TestPack
import android.os.Handler
import android.os.Message
import android.text.InputType
import android.text.TextUtils
import android.view.inputmethod.*
import androidx.core.content.edit
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.ShadowInputMethodService.Companion.composingEnd
import helium314.keyboard.ShadowInputMethodService.Companion.composingStart
import helium314.keyboard.ShadowInputMethodService.Companion.selectedText
import helium314.keyboard.ShadowInputMethodService.Companion.selectionEnd
import helium314.keyboard.ShadowInputMethodService.Companion.selectionStart
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.event.Event
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.KeyboardElement
import helium314.keyboard.keyboard.KeyboardLayoutSet
import helium314.keyboard.keyboard.internal.KeyboardParams
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.MainKeyboardView
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.ShadowFacilitator2.Companion.lastAddedWord
import helium314.keyboard.latin.common.ComposedData
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.common.LocaleUtils.constructLocale
import helium314.keyboard.latin.common.StringUtils
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.inputlogic.InputLogic
import helium314.keyboard.latin.inputlogic.SpaceState
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsValuesForSuggestion
import helium314.keyboard.latin.suggestions.SuggestedWords
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import helium314.keyboard.latin.suggestions.SuggestionResults
import helium314.keyboard.latin.utils.ScriptUtils
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.getTimestampFormatter
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.latin.utils.TextAtCursor
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.annotation.RealObject
import org.robolectric.shadow.api.Shadow
import org.robolectric.util.ReflectionHelpers.ClassParameter
import helium314.keyboard.latin.settings.SettingsSubtype.Companion.toSettingsSubtype
import org.robolectric.shadows.ShadowLog
import java.util.*
import kotlin.math.min
import kotlin.streams.asSequence
import io.github.kadirhas.eklemeli.recording.KeyRect
import io.github.kadirhas.eklemeli.recording.Recording
import io.github.kadirhas.eklemeli.recording.RecordingLines
import io.github.kadirhas.eklemeli.recording.StopReason
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(shadows = [
    ShadowLocaleManagerCompat::class,
    ShadowInputMethodManager2::class,
    ShadowInputMethodService::class,
    ShadowKeyboardSwitcher::class,
    ShadowHandler::class,
    ShadowFacilitator2::class,
])
class InputLogicTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val settingsValues get() = Settings.getValues()
    private val inputLogic get() = latinIME.mInputLogic
    private val connection: RichInputConnection get() = inputLogic.mConnection
    private val composerReader = InputLogic::class.java.getDeclaredField("mWordComposer").apply { isAccessible = true }
    private val composer get() = composerReader.get(inputLogic) as WordComposer
    private val spaceStateReader = InputLogic::class.java.getDeclaredField("mSpaceState").apply { isAccessible = true }
    private val spaceState get() = spaceStateReader.get(inputLogic) as Int
    private val beforeComposingReader = RichInputConnection::class.java.getDeclaredField("mCommittedTextBeforeComposingText").apply { isAccessible = true }
    private val connectionTextBeforeComposingText get() = (beforeComposingReader.get(connection) as CharSequence).toString()
    private val composingReader = RichInputConnection::class.java.getDeclaredField("mComposingText").apply { isAccessible = true }
    private val connectionComposingText get() = (composingReader.get(connection) as CharSequence).toString()

    private val textBeforeCursor get() = ShadowInputMethodService.textBeforeCursor
    private val textAfterCursor get() = ShadowInputMethodService.textAfterCursor
    private val composingText get() = ShadowInputMethodService.composingText
    private val text get() = ShadowInputMethodService.text
    private val cursor get() = ShadowInputMethodService.cursor
    private var currentInputType get() = ShadowInputMethodService.currentInputType
        set(value) { ShadowInputMethodService.currentInputType = value }

    init {
        ShadowLog.setupLogging()
        ShadowLog.stream = System.out
    }

    @Test fun inputCode() {
        input('c')
        assertEquals("c", textBeforeCursor)
        assertEquals("c", getTextFromConnection())
        assertEquals("", textAfterCursor)
        assertEquals("c", composingText)
        latinIME.mHandler.onFinishInput()
        assertEquals("", composingText)
    }

    // Eklemeli: each app keeps its language (design 7.22)
    @Test fun `a text box tells the dictionaries its app, and the hidden keyboard saves the languages`() {
        reset()
        // the service goes back to this one at the start of every text box
        val field = LatinIME::class.java.getDeclaredField("mOriginalDictionaryFacilitator").apply { isAccessible = true }
        val real = field.get(latinIME)
        val facilitator = Mockito.mock(DictionaryFacilitator::class.java)
        field.set(latinIME, facilitator)
        fun open() {
            val box = EditorInfo().apply { packageName = "com.example.chat"; inputType = currentInputType }
            latinIME.mHandler.onStartInput(box, false)
            latinIME.mHandler.onStartInputView(box, false)
            handleMessages()
        }
        try {
            open()
            Mockito.verify(facilitator).enterApp("com.example.chat", false)
            latinIME.mHandler.onFinishInputView(true)
            Mockito.verify(facilitator).saveSentenceLanguage()

            // nothing of a box is kept while the keyboard learns nothing
            latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true) }
            open()
            Mockito.verify(facilitator).enterApp("com.example.chat", true)
            Mockito.clearInvocations(facilitator)
            latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, false); putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, false) }
            open()
            Mockito.verify(facilitator).enterApp("com.example.chat", true)
        } finally {
            field.set(latinIME, real)
            latinIME.setGestureDataGatheringMode(EditorInfo(), false) // back to the real one
        }
    }

    @Test fun delete() {
        setText("hello there ")
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hello there", text)
        assertEquals("there", composingText)
    }

    @Test fun deleteMultiCodepointText() {
        setText("hello there \uD83E\uDF00")
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hello there ", text)
    }

    @Test fun deleteCombinedText() {
        setText("hello there э́")
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hello there ", text)

        setText("hello there H̵̛͕̞̦̰̜͍̰̥̟͆̏͂̌͑́ͅ")
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hello there ", text)
    }

    @Test fun deleteInsideWord() {
        setText("hello you there")
        setCursorPosition(8) // after o in you
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hello yu there", text)
        assertEquals("yu", composingText)
    }

    @Test fun insertLetterIntoWord() {
        setText("hello")
        setCursorPosition(3) // after first l
        input('i')
        assertEquals("helilo", getWordAtCursor())
        assertEquals("helilo", getTextFromConnection())
        assertEquals(4, getCursorPosition())
        assertEquals(4, cursor)
        assertEquals("", composingText)
    }

    @Test fun insertLetterIntoWordWithWeirdEditor() {
        currentInputType = 180225 // should not change much, but just to be sure
        setText("hello")
        setCursorPosition(3, weirdTextField = true) // after first l
        input('i')
        assertEquals("helilo", getWordAtCursor())
        assertEquals("helilo", getTextFromConnection())
        assertEquals(4, getCursorPosition())
        assertEquals(4, cursor)
    }

    @Test fun insertLetterIntoOneOfSeveralWords() {
        setText("hello my friend")
        setCursorPosition(7) // between m and y
        input('a')
        assertEquals("may", getWordAtCursor())
        assertEquals("hello may friend", getTextFromConnection())
        assertEquals(8, getCursorPosition())
        assertEquals(8, cursor)
    }

    @Test fun combineHangul() {
        val ko = SubtypeSettings.getResourceSubtypesForLocale("ko".constructLocale()).first()
        latinIME.switchToSubtype(ko)
        chainInput("ㅂㄱㅑ")
        assertEquals("ㅂ갸", text)
    }

    @Test fun emojiHangul() {
        val ko = SubtypeSettings.getResourceSubtypesForLocale("ko".constructLocale()).first()
        latinIME.switchToSubtype(ko)
        input(0x1F970)
        assertEquals("\uD83E\uDD70", text)
    }

    // todo: make it work, but it might not be that simple because adding is done in combiner
    //  https://github.com/HeliBorg/HeliBoard/issues/214
    @Test fun insertLetterIntoWordHangulFails() {
        if (BuildConfig.BUILD_TYPE == "runTests") return
        latinIME.switchToSubtype(SubtypeSettings.getResourceSubtypesForLocale("ko".constructLocale()).first())
        chainInput("ㅛㅎㄹㅎㅕㅛ")
        setCursorPosition(3)
        input('ㄲ') // fails, as expected from the hangul issue when processing the event in onCodeInput
        assertEquals("ㅛㅎㄹㄲ혀ㅛ", getWordAtCursor())
        assertEquals("ㅛㅎㄹㄲ혀ㅛ", getTextFromConnection())
        assertEquals("ㅛㅎㄹㄲ혀ㅛ", textBeforeCursor + textAfterCursor)
        assertEquals(4, getCursorPosition())
        assertEquals(4, cursor)
    }

    // see issue 1447
    @Test fun separatorAfterHangul() {
        latinIME.switchToSubtype(SubtypeSettings.getResourceSubtypesForLocale("ko".constructLocale()).first())
        chainInput("ㅛ.")
        assertEquals("ㅛ.", text)
    }

    @Test fun deleteHangulInDebugMode() { // issue 1551, later only happened on phone
        latinIME.switchToSubtype(SubtypeSettings.getResourceSubtypesForLocale("ko".constructLocale()).first())
        setText("ㅛㅛ ")
        functionalKeyPress(KeyCode.DELETE)
        functionalKeyPress(KeyCode.DELETE)
        functionalKeyPress(KeyCode.DELETE)
    }

    @Test fun separatorUnselectsWord() {
        setText("hello")
        assertEquals("hello", composingText)
        input('.')
        assertEquals("", composingText)
    }

    @Test fun autospace() {
        markSpaceOff()
        setText("hello")
        input('.')
        input('a')
        assertEquals("hello.a", textBeforeCursor)
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, true) }
        setText("hello")
        input('.')
        input('a')
        assertEquals("hello. a", textBeforeCursor)
    }

    @Test fun autospaceButWithTextAfter() {
        markSpaceOff()
        setText("hello there")
        setCursorPosition(5) // after hello
        input('.')
        input('a')
        assertEquals("hello.a", textBeforeCursor)
        assertEquals("hello.a there", text)
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, true) }
        setText("hello there")
        setCursorPosition(5) // after hello
        input('.')
        input('a')
        assertEquals("hello. a", textBeforeCursor)
        assertEquals("hello. a there", text)
    }

    @Test fun noAutospaceInUrlField() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, true) }
        chainInput("example.net")
        assertEquals("example. net", text)
        lastAddedWord = ""
        setText("")
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        chainInput("example.net")
        assertEquals("", lastAddedWord)
        assertEquals("example.net", text)
        assertEquals("example.net", composingText)
    }

    @Test fun noAutospaceInUrlFieldWhenPickingSuggestion() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        chainInput("exam")
        pickSuggestion("example")
        assertEquals("example", text)
        input('.')
        assertEquals("example.", text)
    }

    @Test fun noAutospaceForDetectedUrl() { // "light" version, should work without url detection
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, true) }
        chainInput("http://example.net")
        assertEquals("http://example.net", text)
        assertEquals("http", lastAddedWord)
        assertEquals("example.net", composingText)
    }

    @Test fun noAutospaceForDetectedEmail() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, true) }
        chainInput("mail@example.com")
        assertEquals("mail@example.com", text)
        assertEquals("mail@example", lastAddedWord) // todo: do we want this? not really nice, but don't want to be too aggressive with URL detection disabled
        assertEquals("com", composingText) // todo: maybe this should still see the whole address as a single word? or don't be too aggressive?
        setText("")
        lastAddedWord = ""
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        chainInput("mail@example.com")
        assertEquals("", lastAddedWord)
        assertEquals("mail@example.com", composingText)
    }

    @Test fun urlDetectionThings() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        markSpaceOff()
        chainInput("...h")
        assertEquals("...h", text)
        assertEquals("h", composingText)
        reset()
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        markSpaceOff()
        chainInput("bla..")
        assertEquals("bla..", text)
        assertEquals("", composingText)
        reset()
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        markSpaceOff()
        chainInput("bla.c")
        assertEquals("bla.c", text)
        assertEquals("bla.c", composingText)
        reset()
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, true) }
        latinIME.prefs().edit { putBoolean(Settings.PREF_SHIFT_REMOVES_AUTOSPACE, true) }
        input("bla")
        input('.')
        functionalKeyPress(KeyCode.SHIFT) // should remove the phantom space (in addition to normal effect)
        input('c')
        assertEquals("bla.c", text)
        assertEquals("bla.c", composingText)
    }

    @Test fun stripSeparatorsBeforeAddingToHistoryWithURLDetection() {
        markSpaceOff()
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        chainInput("example.com.")
        assertEquals("example.com.", composingText)
        input(' ')
        assertEquals("example.com", lastAddedWord)
    }

    @Test fun dontSelectConsecutiveSeparatorsWithURLDetection() {
        markSpaceOff()
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        chainInput("bla..")
        assertEquals("", composingText)
        assertEquals("bla..", text)
    }

    @Test fun selectDoesSelect() {
        setText("this is some text")
        setCursorPosition(3, 8)
        assertEquals("s is ", text.substring(3, 8))
    }

    @Test fun noComposingForPasswordFields() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)
        input('a')
        input('b')
        assertEquals("", composingText)
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        input('.')
        input('c')
        assertEquals("", composingText)
    }

    @Test fun `don't select whole thing as composing word if URL detection disabled`() {
        setText("http://example.com")
        setCursorPosition(13) // between l and e
        assertEquals("example", composingText)
    }

    @Test fun `select whole thing except http(s) as composing word if URL detection enabled and selecting`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        setText("http://example.com")
        setCursorPosition(13) // between l and e
        assertEquals("example.com", composingText)
        setText("http://bla.com http://example.com ")
        setCursorPosition(29) // between l and e
        assertEquals("example.com", composingText)
    }

    @Test fun `select whole thing except http(s) as composing word if URL detection enabled and typing`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        chainInput("http://example.com")
        assertEquals("example.com", composingText)
    }

    @Test fun `don't add partial URL to history`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        setText("http:/") // just so lastAddedWord isn't set to http
        chainInput("/bla.com")
        assertEquals("", lastAddedWord)
    }

    @Test fun urlProperlySelected() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        setText("http://example.com/here")
        setCursorPosition(18) // after .com
        functionalKeyPress(KeyCode.DELETE)
        functionalKeyPress(KeyCode.DELETE)
        functionalKeyPress(KeyCode.DELETE) // delete com
        // todo: do we really want no composing text?
        //  probably not... try not to break composing
        assertEquals("", composingText)
        chainInput("net")
        assertEquals("example.net", composingText)
    }

    @Test fun urlProperlySelectedWhenNotDeletingFullTld() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        setText("http://example.com/here")
        setCursorPosition(18) // after .com
        functionalKeyPress(KeyCode.DELETE)
        functionalKeyPress(KeyCode.DELETE) // delete om
        // todo: this is a weird difference to deleting the full TLD (see urlProperlySelected)
        //  what do we want here? (probably consistency)
        assertEquals("example.c/here", composingText)
        chainInput("z")
        assertEquals("", composingText) // todo: this is a weird difference to deleting the full TLD
//        assertEquals("example.cz", composingText) // fails, but probably would be better than above
    }

    @Test fun dontCommitPartialUrlBeforeFirstPeriod() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        // type http://bla. -> bla not selected, but clearly url, also means http://bla is committed which we probably don't want
        chainInput("http://bla.")
        assertEquals("bla.", composingText)
    }

    @Test fun `intermediate commits in text field without protocol`() {
        chainInput("bla.")
        assertEquals("bla", lastAddedWord)
        chainInput("com/")
        assertEquals("com", lastAddedWord)
        chainInput("img.jpg")
        assertEquals("img", lastAddedWord)
        assertEquals("jpg", composingText)
    }

    @Test fun `intermediate commit in text field without protocol and with URL detection`() {
        markSpaceOff()
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        chainInput("bla.com/img.jpg")
        assertEquals("bla", lastAddedWord)
        assertEquals("bla.com/img.jpg", composingText)
    }

    @Test fun `only protocol commit in text field with protocol and URL detection`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        chainInput("http://bla.com/img.jpg")
        assertEquals("http", lastAddedWord)
        assertEquals("bla.com/img.jpg", composingText)
    }

    @Test fun `no intermediate commit in URL field with protocol`() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        chainInput("http://bla.com/img.jpg")
        assertEquals("http", lastAddedWord) // todo: somehow avoid?
        assertEquals("http://bla.com/img.jpg", text)
        assertEquals("bla.com/img.jpg", composingText)
    }

    @Test fun `no intermediate commit in URL field with protocol and URL detection`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        chainInput("http://bla.com/img.jpg")
        assertEquals("http", lastAddedWord) // todo: somehow avoid?
        assertEquals("http://bla.com/img.jpg", text)
        assertEquals("bla.com/img.jpg", composingText)
    }

    @Test fun `no intermediate commit in URL field without protocol`() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        chainInput("bla.com/img.jpg")
        assertEquals("", lastAddedWord)
        assertEquals("bla.com/img.jpg", text)
        assertEquals("bla.com/img.jpg", composingText)
    }

    @Test fun `no intermediate commit in URL field without protocol and with URL detection`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        chainInput("bla.com/img.jpg")
        assertEquals("", lastAddedWord)
        assertEquals("bla.com/img.jpg", text)
        assertEquals("bla.com/img.jpg", composingText)
    }

    @Test fun `don't accidentally detect some other text fields as URI`() {
        // see comment in InputLogic.textBeforeCursorMayBeUrlOrSimilar
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, true) }
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_LONG_MESSAGE)
        chainInput("Hey,why")
        assertEquals("Hey, why", text)
    }

    @Test fun `URL detection does not trigger on non-words`() {
        // first make sure it works without URL detection
        chainInput("15:50-17")
        assertEquals("15:50-17", text)
        assertEquals("", composingText)
        // then with URL detection
        reset()
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        chainInput("15:50-17")
        assertEquals("15:50-17", text)
        assertEquals("", composingText)
    }

    @Test fun `autospace after selecting a suggestion`() {
        pickSuggestion("this")
        input('b')
        assertEquals("this b", text)
        assertEquals("b", composingText)
    }

    @Test fun `autospace works in URL field when input isn't URL`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        pickSuggestion("this")
        input('b')
        assertEquals("this b", text)
        assertEquals("b", composingText)
    }

    // https://github.com/HeliBorg/HeliBoard/issues/215
    // https://github.com/HeliBorg/HeliBoard/issues/229
    @Test fun `autospace works in URL field when input isn't URL, also for multiple suggestions`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        pickSuggestion("this")
        pickSuggestion("is")
        assertEquals("this is", text)
        pickSuggestion("not")
        assertEquals("this is not", text)
        input('c')
        assertEquals("this is not c", text)
        assertEquals("c", composingText)
    }

    @Test fun `emoji is added to dictionary`() {
        // check both text and codepoint input
        chainInput("hello ")
        input(0x1F36D)
        assertEquals(StringUtils.newSingleCodePointString(0x1F36D), lastAddedWord)
        reset()
        chainInput("hello ")
        input("🤗")
        assertEquals("\uD83E\uDD17", lastAddedWord)

        reset()
        chainInput("hello ")
        input("why 🤗 ") // not added because it's not only emoji (input can come from pasting)
        assertEquals("hello", lastAddedWord)
    }

    @Test fun `emoji uses phantom space`() {
        // check both text and codepoint input
        pickSuggestion("hi")
        input("🤗")
        assertEquals("\uD83E\uDD17", lastAddedWord)
        assertEquals("hi \uD83E\uDD17", text)
        reset()
        pickSuggestion("hi")
        input(0x1F36D)
        assertEquals(StringUtils.newSingleCodePointString(0x1F36D), lastAddedWord)
        assertEquals("hi ${StringUtils.newSingleCodePointString(0x1F36D)}", text)
    }

    // https://github.com/HeliBorg/HeliBoard/issues/230
    @Test fun `no autospace after opening quotes`() {
        chainInput("\"Hi\" \"h")
        assertEquals("\"Hi\" \"h", text)
        assertEquals("h", composingText)
        reset()
        chainInput("\"Hi\", \"h")
        assertEquals("\"Hi\", \"h", text)
        assertEquals("h", composingText)
    }

    @Test fun `autospace works in URL field when starting with quotes`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_URL_DETECTION, true) }
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        input("\"")
        pickSuggestion("this")
        input("i")
        assertEquals("\"this i", text)
    }

    @Test fun `double space results in period and space, and delete removes the period`() {
        chainInput("hello")
        input(' ')
        input(' ')
        assertEquals("hello. ", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hello ", text)
    }

    @Test fun `no weird space inside multi-"`() {
        chainInput("\"\"\"")
        assertEquals("\"\"\"", text)

        reset()
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, true) }
        chainInput("\"\"\"")
        assertEquals("\"\"\"", text)
    }

    @Test fun `autospace still happens after "`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, true) }
        chainInput("\"hello\"you")
        assertEquals("\"hello\" you", text)
    }

    @Test fun `autospace still happens after " if next word is in quotes`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, true) }
        chainInput("\"hello\"\"you\"")
        assertEquals("\"hello\" \"you\"", text)
    }

    @Test fun `autospace propagates over "`() {
        input('"')
        pickSuggestion("hello")
        assertEquals(spaceState, SpaceState.PHANTOM) // picking a suggestion sets phantom space state
        chainInput("\"you")
        assertEquals("\"hello\" you", text)
    }

    @Test fun `autospace still happens after " if nex word is in " and after comma`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, true) }
        chainInput("\"hello\",\"you\"")
        assertEquals("\"hello\", \"you\"", text)
    }

    @Test fun `autospace in json editor`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, true) }
        chainInput("{\"label\":\"")
        assertEquals("{\"label\": \"", text)
        input('c')
        assertEquals("{\"label\": \"c", text)
    }

    @Test fun `text input and delete`() {
        input("hello")
        assertEquals("hello", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hell", text)

        reset()
        input("hello ")
        assertEquals("hello ", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hello", text)
    }

    @Test fun `emoji text input and delete`() {
        input("🕵🏼")
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("", text)

        reset()
        input("\uD83D\uDD75\uD83C\uDFFC")
        input(' ')
        assertEquals("🕵🏼 ", text)
        functionalKeyPress(KeyCode.DELETE)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("", text)
    }

    // emoRegex update to unicode 16.0 was required, https://github.com/HeliBorg/HeliBoard/issues/1760
    @Test fun `emojis deleted one by one`() {
        chainInput("\uD83E\uDEC6\uD83E\uDEC6\uD83E\uDEC6")
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("\uD83E\uDEC6\uD83E\uDEC6", text)
    }

    @Test fun `revert autocorrect on delete`() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        chainInput("hullo")
        getAutocorrectedWithSpaceAfter("hello", "hullo")
        assertEquals("hello ", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hullo", text)

        reset()
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        latinIME.prefs().edit { putBoolean(Settings.PREF_BACKSPACE_REVERTS_AUTOCORRECT, false) }
        chainInput("hullo")
        getAutocorrectedWithSpaceAfter("hello", "hullo")
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hello", text)
    }

    @Test fun `remove glide typing word on delete`() {
        glideTypingInput("hello")
        assertEquals("hello", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("", text)

        // todo: now we want some way to disable delete-all on backspace, either per setting or something else
        //  need to avoid getting into the mWordComposer.isBatchMode() part of handleBackspaceEvent
    }

    @Test fun timestamp() {
        chainInput("hello")
        functionalKeyPress(KeyCode.TIMESTAMP)
        assertEquals(Calendar.getInstance().time.time.toDouble(),
            getTimestampFormatter(latinIME).parse(text.substring(5))!!.time.toDouble(), 1000.0)
    }

    @Test fun inlineEmojiSearchStart() {
        assertEquals(true, InputLogic.isStartOfInlineEmojiSearch('t'.code, ':'.code, ' '.code, settingsValues))
        assertEquals(false, InputLogic.isStartOfInlineEmojiSearch(' '.code, ':'.code, ' '.code, settingsValues))
        assertEquals(true, InputLogic.isStartOfInlineEmojiSearch('t'.code, ':'.code, '.'.code, settingsValues))
        assertEquals(true, InputLogic.isStartOfInlineEmojiSearch('t'.code, ':'.code, "🌍".codePoints().asSequence().last(), settingsValues))
        assertEquals(false, InputLogic.isStartOfInlineEmojiSearch('t'.code, ':'.code, 't'.code, settingsValues))
        assertEquals(false, InputLogic.isStartOfInlineEmojiSearch('t'.code, ':'.code, '3'.code, settingsValues))
    }

    @Test fun inlineEmojiSearchString() {
        assertEquals("test", InputLogic.getInlineEmojiSearchString(":test"))
        assertEquals(null, InputLogic.getInlineEmojiSearchString("test"))
        assertEquals("test", InputLogic.getInlineEmojiSearchString(" :test"))
        assertEquals(null, InputLogic.getInlineEmojiSearchString("t:test"))
        assertEquals(null, InputLogic.getInlineEmojiSearchString("6:test"))
        assertEquals("test", InputLogic.getInlineEmojiSearchString("🌍:test"))
        assertEquals("test", InputLogic.getInlineEmojiSearchString(",:test"))
        assertEquals(null, InputLogic.getInlineEmojiSearchString(":test\nt"))
        assertEquals("/48", InputLogic.getInlineEmojiSearchString("2606:127.0.0.1::/48")) // do we want this?
    }

    @Test fun moveCursorHorizontally() {
        chainInput("hello")
        assertEquals(5, cursor)
        latinIME.mKeyboardActionListener.onHorizontalSpaceSwipe(-2)
        assertEquals(3, cursor)
        latinIME.mKeyboardActionListener.onHorizontalSpaceSwipe(-5)
        assertEquals(0, cursor)
        latinIME.mKeyboardActionListener.onHorizontalSpaceSwipe(-1)
        assertEquals(0, cursor)
        latinIME.mKeyboardActionListener.onHorizontalSpaceSwipe(3)
        assertEquals(3, cursor)
        latinIME.mKeyboardActionListener.onHorizontalSpaceSwipe(3)
        assertEquals(5, cursor)
        latinIME.mKeyboardActionListener.onHorizontalSpaceSwipe(1)
        assertEquals(5, cursor)
    }

    // ------- Eklemeli: suffix-chain continuations (see TestPack for the end shares) ---------

    // like tapping a continuation offered by the suffix engine
    private fun pickContinuation(form: String) {
        SuffixChain.setEngineForTest(TestPack.engine())
        val info = SuggestedWordInfo(form, "", 0, SuggestedWordInfo.KIND_COMPLETION, SuffixChain.SOURCE, 0, 0)
        latinIME.pickSuggestionManually(info)
        handleMessages()
        checkConnectionConsistency()
    }

    // a key press that is allowed to insert nothing, unlike input()
    private fun press(char: Char) {
        latinIME.onEvent(Event.createEventForCodePointFromUnknownSource(char.code))
        handleMessages()
        checkConnectionConsistency()
    }

    @Test fun `continuation that rarely ends the word gets the space too`() {
        chainInput("gel")
        pickContinuation("geliyor")
        assertEquals("geliyor ", text)
        assertEquals("", composingText)
        input('b') // the next word stands apart
        assertEquals("geliyor b", text)
        assertEquals("b", composingText)
    }

    @Test fun `a mark after the space behind a form below the share attaches to the word`() {
        markSpaceOff()
        chainInput("gel")
        pickContinuation("geliyor")
        press('.')
        assertEquals("geliyor.", text)
    }

    @Test fun `enter after the space behind a tapped form leaves no space`() {
        ShadowInputMethodService.currentImeOptions = EditorInfo.IME_FLAG_NO_ENTER_ACTION // Enter writes a line break
        chainInput("gel")
        pickContinuation("geliyor")
        press('\n')
        assertEquals("geliyor\n", text)
    }

    @Test fun `a space typed after the space behind a form below the share is not doubled`() {
        chainInput("gel")
        pickContinuation("geliyor")
        press(' ')
        assertEquals("geliyor ", text)
    }

    @Test fun `a longer form tapped after the space behind a form below the share replaces both`() {
        chainInput("gel")
        pickContinuation("geliyor")
        pickContinuation("geliyorum")
        assertEquals("geliyorum ", text)
    }

    @Test fun `a form below the share stays open where HeliBoard adds no space`() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        setText("example.com/")
        chainInput("gel")
        pickContinuation("geliyor")
        assertEquals("example.com/geliyor", text)
        assertEquals("geliyor", composingText)
    }

    @Test fun `a held backspace after a tap deletes cleanly`() {
        chainInput("gel")
        pickContinuation("geliyor")
        repeat(4) { functionalKeyPress(KeyCode.DELETE) }
        assertEquals("geli", text)
    }

    @Test fun `continuation that usually ends the word gets a space at once`() {
        chainInput("yap")
        pickContinuation("yapacak")
        assertEquals("yapacak ", text)
        assertEquals("", composingText)
    }

    @Test fun `continuation tapped after the automatic space replaces the form and the space`() {
        setText("ben ")
        chainInput("yap")
        pickContinuation("yapacak")
        assertEquals("ben yapacak ", text)
        pickContinuation("yapacağım")
        assertEquals("ben yapacağım ", text)
        assertEquals("", composingText)
    }

    @Test fun `chain of taps from an open form to a final one`() {
        chainInput("ge")
        pickContinuation("gel")
        assertEquals("gel ", text)
        assertEquals("", composingText)
        pickContinuation("geliyor")
        assertEquals("geliyor ", text)
        assertEquals("", composingText)
        pickContinuation("geliyorum")
        assertEquals("geliyorum ", text)
        assertEquals("", composingText)
    }

    @Test fun `backspace after the automatic space opens the word again`() {
        chainInput("yap")
        pickContinuation("yapacak")
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("yapacak", text)
        assertEquals("yapacak", composingText)
        chainInput("lar")
        assertEquals("yapacaklar", text)
    }

    @Test fun `letter after the automatic space starts the next word`() {
        chainInput("yap")
        pickContinuation("yapacak")
        input('b')
        assertEquals("yapacak b", text)
        assertEquals("b", composingText)
    }

    @Test fun `space typed after the automatic space is not doubled`() {
        chainInput("yap")
        pickContinuation("yapacak")
        press(' ')
        assertEquals("yapacak ", text)
        press(' ') // only the first one is swallowed
        assertEquals("yapacak  ", text.replace(". ", "  "))
    }

    @Test fun `punctuation after the automatic space attaches to the word`() {
        markSpaceOff()
        chainInput("yap")
        pickContinuation("yapacak")
        press('.')
        assertEquals("yapacak.", text)
    }

    @Test fun `continuation that became stale is an ordinary pick and deletes nothing`() {
        chainInput("yap")
        pickContinuation("yapacak")
        assertEquals("yapacak ", text)
        setText("abcdefg ") // the app replaced the text; the cursor is where it was, the form is gone
        pickContinuation("yapacaklar")
        assert(text.startsWith("abcdefg ")) { text }
        assert(text.contains("yapacaklar")) { text }
    }

    @Test fun `continuation tapped with the cursor inside a word is an ordinary pick`() {
        chainInput("yap")
        pickContinuation("yapacak")
        setCursorPosition(0) // HeliBoard now offers to replace the word under the cursor
        pickContinuation("yapacaklar")
        assertEquals("yapacaklar ", text) // replaced once, and no second space
    }

    @Test fun `no automatic space where HeliBoard adds none`() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        setText("example.com/")
        chainInput("yap")
        pickContinuation("yapacak")
        assertEquals("example.com/yapacak", text)
    }

    // from here on Turkish is the typing language, as it would be on a phone set up for Turkish
    private fun typeTurkish() {
        latinIME.switchToSubtype(SubtypeSettings.getResourceSubtypesForLocale("tr".constructLocale()).first())
        SuffixChain.setEngineForTest(TestPack.engine())
    }

    @Test fun `HeliBoard's own Turkish suggestion gets the automatic space too`() {
        typeTurkish()
        chainInput("yapscak") // a typo; HeliBoard offers the correction
        pickSuggestion("yapacak")
        assertEquals("yapacak ", text)
        assertEquals("", composingText)
    }

    @Test fun `HeliBoard's own Turkish suggestion that rarely ends the word gets the space too`() {
        typeTurkish()
        chainInput("gwliyor")
        pickSuggestion("geliyor")
        assertEquals("geliyor ", text)
        assertEquals("", composingText)
    }

    @Test fun `tapped next-word guess follows the same rule`() {
        setText("ben ") // setText restarts the input and with it the typing language, so it comes first
        typeTurkish()
        pickSuggestion("yapacak")
        assertEquals("ben yapacak ", text)
        pickSuggestion("yapacaklar") // continues the word after its automatic space
        assertEquals("ben yapacaklar ", text)
    }

    @Test fun `tapped next-word guess that rarely ends the word gets the space too`() {
        setText("ben ")
        typeTurkish()
        pickSuggestion("geliyor")
        assertEquals("ben geliyor ", text)
        assertEquals("", composingText)
    }

    @Test fun `suggestion from another language is written by HeliBoard's pick and gets its space`() {
        typeTurkish()
        chainInput("yapscak")
        latinIME.pickSuggestionManually(SuggestedWordInfo("yapacak", "", 0, 0, LanguageOnly(Locale.ENGLISH), 0, 0))
        checkConnectionConsistency()
        assertEquals("yapacak ", text) // HeliBoard's own pick, and the space at once (design 7.30)
        assertEquals("", composingText)
    }

    @Test fun `word the engine does not know is written by HeliBoard's pick and gets its space`() {
        typeTurkish()
        chainInput("merhsba")
        pickSuggestion("merhaba")
        assertEquals("merhaba ", text)
        assertEquals("", composingText)
    }

    @Test fun `ordinary suggestions are untouched by the suffix engine`() {
        SuffixChain.setEngineForTest(TestPack.engine())
        chainInput("yap")
        pickSuggestion("yapacak") // not from the engine: HeliBoard's own pick with its phantom space
        assertEquals("yapacak", text)
        assertEquals("", composingText)
        input('b')
        assertEquals("yapacak b", text)
    }

    // ------- Eklemeli: the personal table learns from typing ---------

    // like pickContinuation, but keeps what the engine has learned so far
    private fun tapContinuation(form: String) {
        latinIME.pickSuggestionManually(SuggestedWordInfo(form, "", 0, SuggestedWordInfo.KIND_COMPLETION, SuffixChain.SOURCE, 0, 0))
        handleMessages()
        checkConnectionConsistency()
    }

    private fun chainSuggestions(typed: String) = SuffixChain.suggest(typed).map { it.text }

    @Test fun `a word typed in full is offered first from then on`() {
        typeTurkish()
        assertEquals("yaptı", chainSuggestions("yap")[0])
        chainInput("yapar ")
        assertEquals("yapar ", text)
        assertEquals("yapar", chainSuggestions("yap")[0])
    }

    @Test fun `backspacing into the word takes back what was learned from it`() {
        typeTurkish()
        chainInput("yapar ")
        functionalKeyPress(KeyCode.DELETE)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("yapa", text)
        assertEquals("yaptı", chainSuggestions("yap")[0])
    }

    @Test fun `nothing is learned in incognito mode or with personalised suggestions off`() {
        typeTurkish()
        latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true) }
        chainInput("yapar ")
        assertEquals("yaptı", chainSuggestions("yap")[0])
        latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, false); putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, false) }
        chainInput("yapar ")
        assertEquals("yaptı", chainSuggestions("yap")[0])
    }

    @Test fun `a tapped form is learned and a tapped continuation after its space replaces it`() {
        typeTurkish()
        chainInput("yap")
        tapContinuation("yapacak")
        assertEquals("yapacak ", text)
        tapContinuation("yapacaklar")
        assertEquals("yapacaklar ", text)
        // "yapacak" was not the word after all: only the longer form counts as written, so it
        // leads; had both been learned, the shorter one would come first
        assertEquals(listOf("yapacaklar", "yapacak"), chainSuggestions("yapac").take(2))
    }

    @Test fun `a longer form tapped for the only word of a box that starts over when emptied is written`() {
        typeTurkish()
        ShadowInputMethodService.startsOverWhenEmptied = true
        chainInput("yap")
        tapContinuation("yapacak")
        assertEquals("yapacak ", text)
        tapContinuation("yapacaklar")
        assertEquals("yapacaklar ", text)
        assertEquals(listOf("yapacaklar", "yapacak"), chainSuggestions("yapac").take(2))
    }

    @Test fun `a longer form that softens the last letter of the tapped form replaces it from that letter on`() {
        typeTurkish()
        ShadowInputMethodService.startsOverWhenEmptied = true
        chainInput("kit")
        tapContinuation("kitap")
        assertEquals("kitap ", text)
        tapContinuation("kitabı")
        assertEquals("kitabı ", text)
    }

    @Test fun `a longer form tapped behind other words keeps them`() {
        typeTurkish()
        ShadowInputMethodService.startsOverWhenEmptied = true
        chainInput("bugün yap")
        tapContinuation("yapacak")
        tapContinuation("yapacaklar")
        assertEquals("bugün yapacaklar ", text)
    }

    @Test fun `a fill word tapped after an automatic space is the next word`() {
        typeTurkish()
        chainInput("yap")
        tapContinuation("yapacak")
        assertEquals("yapacak ", text)
        tapContinuation("kitap") // offered as a likely next word, not as a longer form of "yapacak"
        assertEquals("yapacak kitap ", text)
        assertEquals("yapacak", chainSuggestions("yapa")[0]) // and "yapacak" stays learned
    }

    @Test fun `a sentence capital does not keep a word from being taken back`() {
        typeTwoLanguages("tr", "en")
        wordsByLanguage = mapOf("en" to setOf("it", "item"))
        repeat(2) { SuffixChain.learn("It", true) } // stored as the English "it"
        assert(SuffixChain.fillWords(3).none { it == "it" }) // a word of English only: not before a word of a Turkish sentence
        sentenceLocale = english // it is asked where it shows, in an English sentence
        assertEquals(listOf("it"), SuffixChain.fillWords(1))
        SuffixChain.unlearn("It")
        SuffixChain.unlearn("It")
        assert(SuffixChain.fillWords(3).none { it == "it" })
    }

    // ---- found by reading the code in the night of 2026-12-23: each failed before its fix ----

    // The space behind a tapped form goes away for a mark that attaches to the word. An emoji is no
    // mark, and a quote that opens does not belong to the word before it: HeliBoard's own rule and
    // the rule for the space behind a mark both keep the space there.
    @Test fun `an opening quote or an emoji after a tapped form keeps the tap's space`() {
        chainInput("gel")
        pickContinuation("geliyor")
        assertEquals("geliyor ", text)
        press('"')
        assertEquals("geliyor \"", text, "an opening quote was glued to the tapped word")

        reset()
        chainInput("gel")
        pickContinuation("geliyor")
        // one code point, sent as a key: what the emoji page does for most emoji
        latinIME.onEvent(Event.createEventForCodePointFromUnknownSource(0x1F36D))
        handleMessages()
        assertEquals("geliyor ${StringUtils.newSingleCodePointString(0x1F36D)}", text, "an emoji was glued to the tapped word")
    }

    @Test fun `a quote that closes after a tapped form still attaches to it`() {
        chainInput("\"gel")
        pickContinuation("geliyor")
        assertEquals("\"geliyor ", text)
        press('"')
        assertEquals("\"geliyor\"", text.trimEnd())
    }

    // The keyboard remembers that the last capital it made came from the i key, to decide between
    // I and İ when the word ends. A word that is only taken up again was not capitalised in this go.
    @Test fun `a word the cursor went back into keeps its first letter`() {
        typeTwoLanguages("tr", "en-US")
        sentenceLocale = Locale.forLanguageTag("tr")
        setText("Irmak geldi. ") // stood there before, with the capital of the ı key; no list has the word
        typeShifted("İyi") // the i key at the start of a sentence: the keyboard remembers that key's capital
        assertEquals("Irmak geldi. İyi", text)
        setCursorPosition(5) // behind "Irmak": the keyboard takes that word up again
        assertEquals("Irmak", composingText)
        press(' ')
        assertEquals("Irmak", text.substringBefore(' '), "the first letter of a word that was only gone back into was rewritten")
    }

    @Test fun `a word taken up again by backspace keeps its first letter`() {
        typeTwoLanguages("tr", "en-US")
        sentenceLocale = Locale.forLanguageTag("tr")
        setText("Ispanak\n") // a list, one word a line; written with the ı key
        typeShifted("İ") // the next line begins with the i key by mistake
        functionalKeyPress(KeyCode.DELETE) // the letter
        functionalKeyPress(KeyCode.DELETE) // the line break: the keyboard takes "Ispanak" up again
        assertEquals("Ispanak", composingText)
        press(' ')
        assertEquals("Ispanak ", text, "the first letter of a word taken up again by backspace was rewritten")
    }

    // The word being typed is sometimes marked again without having ended (the cursor reported
    // elsewhere and back, an app that restarts the input): its first letter is still decided at its end.
    @Test fun `a word that is marked again while it is typed still gets its capital decided`() {
        typeTwoLanguages("tr", "en-US")
        typeShifted("İ")
        setCursorPosition(0)
        setCursorPosition(1)
        typeShifted("f", CapsMode.OFF)
        assertEquals("If", text)
    }

    @Test fun `in incognito mode a deleted automatic space is not remembered for the form`() {
        typeTurkish()
        latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true) }
        assert(SuffixChain.usuallyEndsAfter("yaptı")) // the pack's 0.53
        chainInput("yap")
        tapContinuation("yaptı")
        assertEquals("yaptı ", text)
        functionalKeyPress(KeyCode.DELETE)
        chainInput("m ")
        assertEquals("yaptım ", text)
        // nothing else is learned in incognito mode, so one counted space alone gives 3.2 of 7
        assert(SuffixChain.usuallyEndsAfter("yaptı")) { "a space deleted in incognito mode was written into the table of learned words" }
    }

    @Test fun `a deleted automatic space is remembered for the form`() {
        typeTurkish()
        assert(SuffixChain.usuallyEndsAfter("yapacak"))
        chainInput("yap")
        tapContinuation("yapacak")
        assertEquals("yapacak ", text)
        functionalKeyPress(KeyCode.DELETE)
        chainInput("lar ")
        assertEquals("yapacaklar ", text)
        assert(!SuffixChain.usuallyEndsAfter("yapacak"))
        // that moves the bar's third slot behind the space; the tap still gets its space
        chainInput("yap")
        tapContinuation("yapacak")
        assertEquals("yapacaklar yapacak ", text)
        assertEquals("", composingText)
    }

    // The tap itself counts as one more use that ended at the form. What the bar shows behind
    // its space is decided by the share as it was before that, as the space was until 0.12.
    @Test fun `the share as it was before the tap decides the bar behind its space`() {
        typeTurkish()
        val guess = SuggestedWords(arrayListOf(SuggestedWordInfo("ben", "", 0, SuggestedWordInfo.KIND_PREDICTION, dict, 0, 0)),
            null, null, false, false, false, InputStyle.PREDICTION, 0)
        chainInput("yap ") // one use that ended at the form: with the pack's 0.40 its share is 3.4 of 7
        assert(!SuffixChain.usuallyEndsAfter("yap"))
        chainInput("ya")
        tapContinuation("yap")
        assertEquals("yap yap ", text)
        assert(SuffixChain.usuallyEndsAfter("yap")) // the tap is the second such use: 4.4 of 8
        val bar = inputLogic.barBehindTheTapsSpace(guess, true, null).let { words -> (0 until words.size).map { words.getWord(it) } }
        assertEquals(3, bar.indexOf("ben"), "three longer forms, then the guess: $bar")
    }

    // The guesses for the next word come back on another thread, and can come after the next key
    // has taken the tap's space: then there is no form to build the bar from.
    @Test fun `the bar behind a tap's space is asked for after the space is gone`() {
        typeTurkish()
        val guess = SuggestedWords(arrayListOf(SuggestedWordInfo("ben", "", 0, SuggestedWordInfo.KIND_PREDICTION, dict, 0, 0)),
            null, null, false, false, false, InputStyle.PREDICTION, 0)
        chainInput("gel")
        tapContinuation("geliyor")
        press(',')
        assert(text.startsWith("geliyor,")) { text }
        assertEquals(guess, inputLogic.barBehindTheTapsSpace(guess, true, null))
    }

    // After a tap the first typed space is the one that is there already. It still counts as the
    // first of two spaces that make a dot (the owner's decision of 2026-12-17).
    @Test fun `a space typed twice after a tap makes a dot`() {
        // the test clock starts near zero, where every space counts as the second of two
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMinutes(10))
        typeTurkish()
        chainInput("gel")
        tapContinuation("geliyor")
        press(' ')
        assertEquals("geliyor ", text)
        press(' ')
        assertEquals("geliyor. ", text)
        reset()
        typeTurkish()
        chainInput("gel")
        tapContinuation("geliyor")
        press(' ')
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofSeconds(5)) // too late for a dot
        press(' ')
        assertEquals("geliyor  ", text)
    }

    // A tap on a word in the middle of a text: what stands behind it has its space or its mark.
    @Test fun `a tap in front of a space or a mark writes no second space`() {
        typeTurkish()
        setText("gel yarın")
        setCursorPosition(3)
        tapContinuation("geliyor")
        assertEquals("geliyor yarın", text)
        reset()
        typeTurkish()
        setText("yap yarın") // also for a form at which the word usually ends, which 0.12 doubled
        setCursorPosition(3)
        tapContinuation("yapacak")
        assertEquals("yapacak yarın", text)
        reset()
        typeTurkish()
        setText("yarın gel.")
        setCursorPosition(9)
        tapContinuation("geliyor")
        assertEquals("yarın geliyor.", text)
    }

    @Test fun `an automatic space deleted to delete the word says nothing about the space`() {
        typeTurkish()
        chainInput("yap")
        tapContinuation("yapacak")
        functionalKeyPress(KeyCode.DELETE)
        functionalKeyPress(KeyCode.DELETE)
        chainInput("k ")
        assertEquals("yapacak ", text)
        assert(SuffixChain.usuallyEndsAfter("yapacak"))
    }

    @Test fun `a word of another language typed with a Turkish suffix teaches its stem`() {
        typeTwoLanguages("tr", "en")
        wordsByLanguage = mapOf("en" to setOf("branch"))
        assertEquals(listOf("brancha", "branchladım"), chainSuggestions("branch").take(2)) // by its spelling
        chainInput("branche ")
        assertEquals("branche ", text)
        assertEquals(listOf("branchte", "branchten"), chainSuggestions("brancht"))
        assertEquals("branche", chainSuggestions("branch")[0])
        // and a tapped form of it follows the chain rule
        chainInput("branch")
        tapContinuation("branchten")
        assertEquals("branche branchten ", text)
    }

    @Test fun `a tapped form of a word nobody taught yet ends the word and teaches the stem`() {
        typeTwoLanguages("tr", "en")
        wordsByLanguage = mapOf("en" to setOf("push"))
        chainInput("push")
        tapContinuation("pushladım")
        assertEquals("pushladım ", text)
        assertEquals("", composingText)
        assertEquals("pushladım", chainSuggestions("push")[0])
    }

    @Test fun `in a sentence of the other language its words get no Turkish suffixes`() {
        typeTwoLanguages("tr", "en")
        wordsByLanguage = mapOf("en" to setOf("branch"))
        sentenceLocale = english
        assert(chainSuggestions("branch").isEmpty())
        chainInput("branche ")
        sentenceLocale = null
        assertEquals(listOf("brancha", "branchladım"), chainSuggestions("branch").take(2)) // nothing was learned
    }

    @Test fun `the spell checker accepts words of the other languages on the keyboard`() {
        typeTwoLanguages("tr", "en-US")
        wordsByLanguage = mapOf("en" to setOf("branch"))
        val turkish = "tr".constructLocale()
        assert(SuffixChain.acceptsSpelling("branch", turkish))
        assert(SuffixChain.acceptsSpelling("yapacak", turkish))
        assert(!SuffixChain.acceptsSpelling("branhc", turkish))
        assert(!SuffixChain.acceptsSpelling("branch", Locale.GERMAN)) // not the language this keyboard types
    }

    // ------- Eklemeli: a word with one wrong letter (a table that reads "o" as "p") ---------

    private fun typeTurkishWithWrongLetters() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        typeTurkish()
        SuffixChain.setLetterSwapsForTest(LetterSwaps(mapOf('o' to "p")))
    }

    // The test service shows no keyboard, so the bar is not computed by itself: it is computed
    // here by the real Suggest and handed to InputLogic, as HeliBoard's own revert test does.
    private fun typeWord(word: String) {
        chainInput(word)
        handBarOver()
    }

    /** @param before the word before the one being typed, if the bar is to know it: the harness reads no text before the cursor */
    private fun handBarOver(before: String? = null) {
        val params = KeyboardParams()
        params.GRID_HEIGHT = 1
        params.GRID_WIDTH = 1
        params.mId = KeyboardLayoutSet.getFakeKeyboardId(KeyboardElement.ALPHABET)
        val wordsBefore = if (before == null) NgramContext.EMPTY_PREV_WORDS_INFO else NgramContext(NgramContext.WordInfo(before))
        val words = inputLogic.mSuggest.getSuggestedWords(composer.copy(), null, wordsBefore,
            Keyboard(params), settingsValues.mSettingsValuesForSuggestion, settingsValues.mAutoCorrectEnabled, InputStyle.TYPING, 0)
        inputLogic.setSuggestedWords(words)
        if (barIsRecorded) Recording.bar(words)
    }

    /** True if [handBarOver] also hands the bar to the recorder, as `LatinIME` does when it shows it. */
    private var barIsRecorded = false

    @Test fun `a word with one wrong letter is fixed at the space`() {
        typeTurkishWithWrongLetters()
        typeWord("yaoacak")
        press(' ')
        assertEquals("yapacak ", text)
    }

    // design 7.18: "More auto-correction" is on where nobody touched it, so the field need not ask
    @Test fun `with untouched settings a wrong letter is fixed in a field that asks for no correction`() {
        typeTurkish()
        SuffixChain.setLetterSwapsForTest(LetterSwaps(mapOf('o' to "p")))
        typeWord("yaoacak")
        press(' ')
        assertEquals("yapacak ", text)
    }

    @Test fun `with more auto-correction switched off such a field is left as typed`() {
        moreCorrectionOff()
        typeTurkish()
        SuffixChain.setLetterSwapsForTest(LetterSwaps(mapOf('o' to "p")))
        typeWord("yaoacak")
        press(' ')
        assertEquals("yaoacak ", text)
    }

    @Test fun `backspace right after a fix puts the typed letters back`() {
        typeTurkishWithWrongLetters()
        typeWord("yaoacak")
        press(' ')
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("yaoacak", text)
    }

    @Test fun `a typo kept twice is left alone`() {
        typeTurkishWithWrongLetters()
        repeat(2) { round ->
            typeWord("yaoacak")
            press(' ')
            assertEquals("yapacak ", text.takeLast(8), "round ${round + 1}: one use is not enough to trust a word")
            functionalKeyPress(KeyCode.DELETE) // keeps the typed letters
            press(' ')
            chainInput("ve ")
        }
        typeWord("yaoacak")
        press(' ')
        assertEquals("yaoacak ve yaoacak ve yaoacak ", text)
    }

    @Test fun `a wrong letter typed after a tap and a backspace is fixed at the space`() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        typeTurkish()
        SuffixChain.setLetterSwapsForTest(LetterSwaps(mapOf('i' to "u")))
        chainInput("ge")
        tapContinuation("geliyor")
        functionalKeyPress(KeyCode.DELETE) // takes the tap's space away: the word is open again
        assertEquals("geliyor", composingText)
        typeWord("im")
        press(' ')
        assertEquals("geliyorum ", text)
    }

    // ------- Eklemeli: where the letters were touched (the picture of the Turkish keys) ---------

    private fun typeTurkishWithTouchPoints() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        typeTurkish()
        SuffixChain.setPictureForTest(TurkishKeys.picture)
    }

    /** A key press as the keyboard view sends it: the letter and where its key was touched. */
    private fun tap(letter: Char, at: Pair<Int, Int>) {
        latinIME.onEvent(Event.createSoftwareKeypressEvent(letter.code, 0, at.first, at.second, false))
        handleMessages()
        checkConnectionConsistency()
    }

    /**
     * Types [word] with every letter in the middle of its key, except the positions in [towards], which lie towards that key,
     * and the digits at the positions in [low], which are touched at the lower edge of their key; a digit that is in both is
     * touched there straight above the given letter.
     */
    private fun typeTapped(word: String, vararg towards: Pair<Int, Char>, low: Set<Int> = emptySet(), before: String? = null) {
        val other = towards.toMap()
        word.forEachIndexed { index, letter ->
            if (letter == '\'') return@forEachIndexed press(letter) // no key on the letters: it comes without a place
            tap(letter, when {
                index in low -> other[index]?.let { keys.lowOver(letter, it) } ?: keys.lowOn(letter)
                else -> other[index]?.let { keys.towards(letter, it) } ?: keys.centre(letter)
            })
        }
        handBarOver(before)
    }

    /** The keys that [typeTapped] types on. */
    private var keys: TestKeys = TurkishKeys

    // ------- Eklemeli: names of the pack (TestPack's names; the Turkish keys, then a US layout) ---------

    private fun typeTurkishWithNames(engine: SuffixEngine = TestPack.engineForNames()) {
        typeTurkishWithTouchPoints()
        SuffixChain.setEngineForTest(engine)
        SuffixChain.setPictureForTest(TurkishKeys.picture)
    }

    /** As [typeTurkishWithNames], with another language added to the Turkish keys; its words are [wordsByLanguage]. */
    private fun typeNamesBeside(language: String, vararg words: String) {
        typeTwoLanguages("tr", language)
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        SuffixChain.setEngineForTest(TestPack.engineForNames())
        SuffixChain.setPictureForTest(TurkishKeys.picture)
        wordsByLanguage = mapOf(language to setOf(*words))
    }

    private fun typeNamesOnUsKeys() {
        typePlainTurkish()
        SuffixChain.setEngineForTest(TestPack.engineForNames())
        SuffixChain.setPictureForTest(UsKeys.picture)
    }

    @Test fun `a joined name is written with its capital and mark`() {
        typeTurkishWithNames()
        assertEquals("Ankara'ya ", typePlain("ankaraya"))
        assertEquals("İstanbul'da ", typePlain("istanbulda"))
        val before = text
        typeTapped("ankaraya")
        press(',')
        assertEquals("Ankara'ya,", text.removePrefix(before).trimEnd())
    }

    @Test fun `a name alone gets its capital`() {
        typeTurkishWithNames()
        assertEquals("Ankara ", typePlain("ankara"))
    }

    @Test fun `a plural and a word-building suffix take no mark`() {
        typeTurkishWithNames()
        assertEquals("Ahmetler ", typePlain("ahmetler"))
        assertEquals("Ankaralı ", typePlain("ankaralı"))
    }

    @Test fun `a typed apostrophe is kept`() {
        typeTurkishWithNames()
        assertEquals("Ankara'ya ", typePlain("Ankara'ya"))
        assertEquals("merge'i ", typePlain("merge'i"))
        assertEquals("ankara' ", typePlain("ankara'"))
    }

    @Test fun `a name in small letters before a typed apostrophe gets its capital`() {
        typeTurkishWithNames()
        assertEquals("Ankara'ya ", typePlain("ankara'ya"))
    }

    @Test fun `an ordinary word that reads as a name stays`() {
        typeTurkishWithNames()
        assertEquals("bana ", typePlain("bana"))
        assertEquals("canın ", typePlain("canın"))
    }

    @Test fun `a double word is a name only behind a typed apostrophe`() {
        typeTurkishWithNames()
        assertEquals("Can'ın ", typePlain("can'ın"))
    }

    @Test fun `my and your only behind a typed apostrophe`() {
        typeTurkishWithNames()
        assertEquals("ankaram ", typePlain("ankaram"))
        assertEquals("Ankara'm ", typePlain("ankara'm"))
    }

    @Test fun `a name that is a common word of English is offered and not written`() {
        typeNamesBeside("en", "bill", "mike")
        frequenciesByLanguage = mapOf("en" to mapOf("mike" to 60))
        assertEquals("billi ", typePlain("billi"))
        assertEquals("Mike'ye ", typePlain("mikeye"))
    }

    @Test fun `letters that are a word of another language stay`() {
        typeNamesBeside("sv", "ahmete")
        assertEquals("ahmete ", typePlain("ahmete"))
        assertEquals("Ahmet'in ", typePlain("ahmetin"))
    }

    @Test fun `a word of English with an apostrophe stays`() {
        typeNamesBeside("en", "can't", "can")
        assertEquals("can't ", typePlain("can't"))
    }

    @Test fun `two names that are about as likely stay`() {
        typeTurkishWithNames()
        assertEquals("hayriye ", typePlain("hayriye"))
    }

    @Test fun `a joined form learned before is written with its mark`() {
        typeNamesBeside("en", "Ankara") // a word of English by its capital, so 0.10.1 took "ankara" for a stem
        repeat(3) { SuffixChain.learn("ankaraya", false) }
        assertEquals("Ankara'ya ", typePlain("ankaraya"))
    }

    @Test fun `a wrong key that makes a name is fixed as a typo`() {
        typeTurkishWithNames()
        assertEquals("ama ", typePlain("ana", 1 to 'm')) // "ana" is the name "Ana"; the tap speaks for the far more common word
    }

    @Test fun `a name with a wrong key is fixed`() {
        typeTurkishWithNames()
        assertEquals("Ankara'ya ", typePlain("ankarsya", 5 to 'a'))
    }

    @Test fun `plain letters and a name`() {
        typeNamesOnUsKeys()
        assertEquals("İstanbul'a ", typePlain("istanbula"))
        assertEquals("Gökhan'ın ", typePlain("gokhanin"))
        assertEquals("Ankara'yı ", typePlain("Ankara'yi"))
    }

    @Test fun `no name where corrections are off`() {
        moreCorrectionOff()
        typeTurkish() // the field does not ask for corrections
        SuffixChain.setEngineForTest(TestPack.engineForNames())
        SuffixChain.setPictureForTest(TurkishKeys.picture)
        assertEquals("ankaraya ", typePlain("ankaraya"))
    }

    @Test fun `a pack without names writes no name`() {
        typeTurkishWithNames(TestPack.engine())
        assertEquals("ankaraya ", typePlain("ankaraya"))
    }

    @Test fun `a name taken back is left alone from then on`() {
        typeTurkishWithNames()
        assertEquals("Ankara'ya ", typePlain("ankaraya"))
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("ankaraya", text)
        press(' ')
        assertEquals("ankaraya ", typePlain("ankaraya"))
        assertEquals("ankaraya ankaraya ", text)
        assertEquals("Ankara'da ", typePlain("ankarada")) // only that word
    }

    @Test fun `a name whose capital is another letter is taken back whole`() {
        typeTurkishWithNames()
        assertEquals("İstanbul'da ", typePlain("istanbulda"))
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("istanbulda", text)
        press(' ')
        assertEquals("istanbulda ", typePlain("istanbulda"))
        assertEquals("istanbulda istanbulda ", text)
    }

    @Test fun `a capital taken back behind a typed apostrophe is left alone from then on`() {
        typeTurkishWithNames()
        assertEquals("Ankara'ya ", typePlain("ankara'ya"))
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("ankara'ya", text)
        press(' ')
        assertEquals("ankara'ya ", typePlain("ankara'ya"))
        assertEquals("Ankara'ya ", typePlain("ankaraya")) // the joined letters are another word
    }

    @Test fun `a name taken back in incognito mode leaves no mark`() {
        typeTurkishWithNames()
        latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true) }
        assertEquals("Ankara'ya ", typePlain("ankaraya"))
        functionalKeyPress(KeyCode.DELETE)
        press(' ')
        assertEquals("Ankara'ya ", typePlain("ankaraya")) // nothing of what is typed there is kept, the word neither
    }

    @Test fun `a name taken back with personalised suggestions off leaves no mark`() {
        typeTurkishWithNames()
        latinIME.prefs().edit { putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, false) }
        assertEquals("Ankara'ya ", typePlain("ankaraya"))
        functionalKeyPress(KeyCode.DELETE)
        press(' ')
        assertEquals("Ankara'ya ", typePlain("ankaraya"))
    }

    /** The bar right behind the space the keyboard wrote after [form], as `InputLogic` asks for it. */
    private fun barAfterTheSpaceBehind(form: String) =
        SuffixBar.barAfterAutomaticSpace(form, SuggestedWords.emptyInstance, SuffixChain.usuallyEndsAfter(form)).let { words -> (0 until words.size).map { words.getWord(it) } }

    @Test fun `a tapped form of a name goes on with the chain`() {
        typeTurkishWithNames()
        typeTapped("ankara")
        assert("Ankara'da" in wordsOnTheBar()) { wordsOnTheBar() }
        tapContinuation("Ankara'da")
        assertEquals("Ankara'da ", text) // the word ends here 300 of 360 times: the space is written
        assert("Ankara'daki" in barAfterTheSpaceBehind("Ankara'da")) { barAfterTheSpaceBehind("Ankara'da") }
        tapContinuation("Ankara'daki")
        assertEquals("Ankara'daki ", text) // in place of the shorter form and its space
    }

    @Test fun `a tapped name alone`() {
        typeTurkishWithNames()
        typeTapped("ankar")
        assert("Ankara" in wordsOnTheBar()) { wordsOnTheBar() }
        tapContinuation("Ankara")
        assertEquals("Ankara ", text) // half its uses end here
        assert("Ankara'ya" in barAfterTheSpaceBehind("Ankara")) { barAfterTheSpaceBehind("Ankara") }
        tapContinuation("Ankara'ya")
        assertEquals("Ankara'ya ", text)
    }

    @Test fun `letters typed after a tapped form of a name`() {
        typeTurkishWithNames()
        typeTapped("ankara")
        tapContinuation("Ankara'da")
        assertEquals("Ankara'da ", text)
        functionalKeyPress(KeyCode.DELETE) // the space the keyboard wrote: the word is open again
        assertEquals("Ankara'da", text)
        assertEquals("Ankara'daki ", typePlain("ki").let { text })
    }

    // ------- Eklemeli: Turkish typed without the Turkish letters (TestPack's words for plain typing, a US layout) ---------

    private fun typePlainTurkish(picture: KeyboardPicture = UsKeys.picture, withEnglish: Boolean = false) {
        if (withEnglish) {
            typeTwoLanguages("tr", "en")
            setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        } else {
            setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
            typeTurkish()
        }
        SuffixChain.setEngineForTest(TestPack.engineForPlainTyping())
        SuffixChain.setPictureForTest(picture)
        keys = UsKeys
    }

    private fun typePlain(word: String, vararg towards: Pair<Int, Char>): String {
        val before = text
        typeTapped(word, *towards)
        press(' ')
        return text.removePrefix(before)
    }

    @Test fun `a plain word is written with its letters`() {
        typePlainTurkish()
        assertEquals("yaptım ", typePlain("yaptim"))
    }

    @Test fun `a long plain form is written with its letters`() {
        typePlainTurkish()
        assertEquals("yapacağım ", typePlain("yapacagim"))
    }

    @Test fun `a word with two readings stays`() {
        typePlainTurkish()
        assertEquals("oldu ", typePlain("oldu"))
    }

    @Test fun `plain letters after a tapped form are read too`() {
        typePlainTurkish()
        typeTapped("geli")
        tapContinuation("geliyor")
        functionalKeyPress(KeyCode.DELETE) // takes the tap's space away
        assertEquals("geliyor", text) // open again: more is built on it
        typePlain("mus")
        assertEquals("geliyormuş ", text)
    }

    @Test fun `a word of English at the start of a sentence`() {
        typePlainTurkish(withEnglish = true)
        wordsByLanguage = mapOf("en" to setOf("gun", "super", "bug"))
        assertEquals("gün ", typePlain("gun")) // the Turkish word is counted 10,000 times or more
        assertEquals("super ", typePlain("super")) // this one is not
    }

    @Test fun `with English first a word of English stays at the start of a sentence`() {
        typePlainTurkish(UsKeys.pictureOfAnotherLanguage, withEnglish = true)
        wordsByLanguage = mapOf("en" to setOf("gun", "super", "bug"))
        assertEquals("gun ", typePlain("gun"))
        assertEquals("yaptım ", typePlain("yaptim")) // no word of English: restored as with Turkish first
    }

    @Test fun `plain letters with a wrong key are fixed`() {
        typePlainTurkish()
        assertEquals("yaptım ", typePlain("yaptom", 4 to 'i'))
    }

    @Test fun `a capital is kept`() {
        typePlainTurkish()
        assertEquals("Yaptım ", typePlain("Yaptim"))
    }

    @Test fun `plain letters on a Turkish layout stay`() {
        typePlainTurkish(TurkishKeys.picture)
        keys = TurkishKeys
        assertEquals("yaptim ", typePlain("yaptim"))
        assertEquals("yapacagim ", typePlain("yapacagim"))
        assertEquals("gun ", typePlain("gun"))
    }

    @Test fun `a restore taken back is left alone from then on`() {
        typePlainTurkish()
        assertEquals("yaptım ", typePlain("yaptim"))
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("yaptim", text)
        press(' ')
        assertEquals("yaptim ", typePlain("yaptim"))
        assertEquals("yaptim yaptim ", text)
        assertEquals("yapacağım ", typePlain("yapacagim")) // only that word
    }

    @Test fun `a restore taken back in incognito mode leaves no mark`() {
        typePlainTurkish()
        latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true) }
        assertEquals("yaptım ", typePlain("yaptim"))
        functionalKeyPress(KeyCode.DELETE)
        press(' ')
        assertEquals("yaptım ", typePlain("yaptim")) // nothing of what is typed there is kept, the word neither
    }

    @Test fun `a restore taken back with personalised suggestions off leaves no mark`() {
        typePlainTurkish()
        latinIME.prefs().edit { putBoolean(Settings.PREF_KEY_USE_PERSONALIZED_DICTS, false) }
        assertEquals("yaptım ", typePlain("yaptim"))
        functionalKeyPress(KeyCode.DELETE)
        press(' ')
        assertEquals("yaptım ", typePlain("yaptim"))
    }

    // Design 7.29. On the emulator the letters were written as the word again after the backspace.
    @Test fun `swapped letters taken back are left alone from then on`() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        typeTurkish()
        SuffixChain.setPictureForTest(TurkishKeys.picture)
        typeWord("geliyroum")
        press(' ')
        assertEquals("geliyorum ", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("geliyroum", text)
        press(' ')
        typeWord("geliyroum")
        press(' ')
        assertEquals("geliyroum geliyroum ", text)
    }

    @Test fun `a typo fix taken back is not left alone`() {
        typeTurkishWithWrongLetters()
        typeWord("yaoacak")
        press(' ')
        functionalKeyPress(KeyCode.DELETE)
        press(' ')
        typeWord("yaoacak")
        press(' ')
        assertEquals("yaoacak yapacak ", text) // fixed again, as in 0.8.0: only the second time it is kept counts
    }

    @Test fun `a plain word learned before is still restored`() {
        typePlainTurkish(withEnglish = true)
        wordsByLanguage = mapOf("en" to setOf("kus")) // stands for a word of English
        // What 0.8.0 left behind: the plain word with two uses, and "kus" taught as a stem by it.
        repeat(2) { SuffixChain.learn("kusu", false) }
        assertEquals("kusa", chainSuggestions("kus").firstOrNull { it == "kusa" }) // the stem was taught
        assert("kusu" !in chainSuggestions("kus")) { chainSuggestions("kus") }
        assertEquals("kuşu ", typePlain("kusu"))
    }

    @Test fun `the space leaves a word that has an offer`() {
        typeTurkishWithTouchPoints()
        typeTapped("kalım", 4 to 'n')
        press(' ')
        assertEquals("kalım ", text)
    }

    @Test fun `a tap on the offer writes it`() {
        typeTurkishWithTouchPoints()
        typeTapped("kalım", 4 to 'n')
        tapContinuation("kalın")
        assertEquals("kalın", text.trim())
    }

    @Test fun `a digit fix is written and taken back`() {
        typeTurkishWithTouchPoints()
        SuffixChain.setPictureForTest(TurkishKeys.pictureWithNumberRow)
        typeTapped("geli5or", low = setOf(4))
        press(' ')
        assertEquals("geliyor ", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("geli5or", text)
    }

    @Test fun `a digit touched in its middle stays`() {
        typeTurkishWithTouchPoints()
        SuffixChain.setPictureForTest(TurkishKeys.pictureWithNumberRow)
        typeTapped("geli5or")
        press(' ')
        assertEquals("geli5or ", text)
    }

    // ------- Eklemeli: a digit hit for a letter in a word of another language (design 7.17) ---------

    /**
     * The Turkish keys with the number row and English beside Turkish; on them "4" lies over "r" and "t". A slip is typed as a
     * finger makes it: on the digit's lower edge, straight above the letter that was meant.
     */
    private fun typeDigitsBesideEnglish() {
        typeTwoLanguages("tr", "en")
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        SuffixChain.setPictureForTest(TurkishKeys.pictureWithNumberRow)
        wordsByLanguage = mapOf("en" to setOf("together", "cat", "car", "into", "mp3"))
    }

    @Test fun `a digit in a word of English is fixed and taken back`() {
        typeDigitsBesideEnglish()
        typeTapped("toge4her", 4 to 't', low = setOf(4))
        press(' ')
        assertEquals("together ", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("toge4her", text)
    }

    @Test fun `a digit fix of English taken back is left alone`() {
        typeDigitsBesideEnglish()
        typeTapped("toge4her", 4 to 't', low = setOf(4))
        press(' ')
        functionalKeyPress(KeyCode.DELETE)
        press(' ')
        typeTapped("toge4her", 4 to 't', low = setOf(4))
        press(' ')
        assertEquals("toge4her toge4her ", text)
    }

    @Test fun `a digit touched in its middle stays in a word of English`() {
        typeDigitsBesideEnglish()
        typeTapped("toge4her")
        press(' ')
        assertEquals("toge4her ", text)
    }

    @Test fun `a listed word with a digit stays`() {
        typeDigitsBesideEnglish()
        typeTapped("mp3", 2 to 'e', low = setOf(2))
        press(' ')
        assertEquals("mp3 ", text)
    }

    @Test fun `a digit fix of English keeps the capital of its language`() {
        typeDigitsBesideEnglish()
        typeTapped("In4o", 2 to 't', low = setOf(2)) // the capital of the key "ı": in Turkish the small letter of "I" has no dot
        press(' ')
        assertEquals("Into ", text)
    }

    @Test fun `with Turkish alone a digit in an English word stays`() {
        typeTurkishWithTouchPoints()
        SuffixChain.setPictureForTest(TurkishKeys.pictureWithNumberRow)
        wordsByLanguage = mapOf("en" to setOf("together", "cat", "car", "into", "mp3"))
        typeTapped("toge4her", 4 to 't', low = setOf(4))
        press(' ')
        assertEquals("toge4her ", text)
    }

    // The touches of `a digit in a word of English is fixed and taken back`, which writes "together": the 4 low,
    // straight above the t. Here the word is left one letter short, opened again and completed. No fix was
    // written on the way ("togethe" is no word), so nothing was taken back and no mark holds the word.
    @Test fun `a reopened word with a digit is left`() {
        typeDigitsBesideEnglish()
        typeTapped("toge4he", 4 to 't', low = setOf(4))
        press(' ')
        assertEquals("toge4he ", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("toge4he", text)
        tap('r', keys.centre('r'))
        handBarOver()
        press(' ')
        assertEquals("toge4her ", text)
    }

    @Test fun `with correction switched off a digit in a word of English stays`() {
        typeDigitsBesideEnglish()
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTO_CORRECTION, false) }
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        typeTapped("toge4her", 4 to 't', low = setOf(4))
        press(' ')
        assertEquals("toge4her ", text)
    }

    @Test fun `in a field that takes no suggestions a digit in a word of English stays`() {
        typeDigitsBesideEnglish()
        barOnlyWhereAsked()
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
        typeTapped("toge4her", 4 to 't', low = setOf(4))
        press(' ')
        assertEquals("toge4her ", text)
    }

    // A phone held sideways has wide, low keys: the lower part of the 4 lies nearer to the middle of the t than to
    // its own. A touch there is on the digit's key, and the digit was meant.
    @Test fun `a digit touched on its key stays on wide low keys`() {
        typeDigitsBesideEnglish()
        SuffixChain.setPictureForTest(WideTurkishKeys.pictureWithNumberRow)
        keys = WideTurkishKeys
        try {
            fun typeWithFourAt(depth: Double) {
                "toge4her".forEach { tap(it, if (it == '4') keys.lowAt('4', keys.centre('t').first, depth) else keys.centre(it)) }
                handBarOver()
            }
            // below the key, almost half of the way down to the letters: a slip
            typeWithFourAt(0.48)
            press(' ')
            assertEquals("together ", text)
            // a third of the way down: on the key, and nearer to the middle of the t than to the 4's own
            typeWithFourAt(0.33)
            press(' ')
            assertEquals("together toge4her ", text)
        } finally {
            keys = TurkishKeys
        }
    }

    // ------- Eklemeli: letters that are no word, and the keyboard's own first suggestion (design 7.20) ---------

    /**
     * English beside Turkish on the Turkish keys with the number row, in a sentence the bar takes for English. The keyboard's own
     * list suggests "what" for "wjst" ("j" lies beside "h", "s" beside "a") and "together" for "toge4jer" ("4" lies over "t").
     */
    private fun typeEnglishWithSuggestions() {
        typeDigitsBesideEnglish()
        sentenceLocale = english
        wordsByLanguage = mapOf("en" to setOf("today", "what", "wash", "together", "hear", "heat"))
        frequenciesByLanguage = mapOf("en" to mapOf("what" to 190))
        stockSuggestions = mapOf(
            "wjst" to listOf("what" to "en", "wash" to "en"),
            "toge4jer" to listOf("together" to "en"),
            "hea4" to listOf("heat" to "en", "hear" to "en"),
        )
    }

    /** "wjst" with the two wrong keys touched towards the keys that were meant. */
    private fun typeWjstTowardsWhat(word: String = "wjst") = typeTapped(word, 1 to 'h', 2 to 'a')

    private fun typeToday() {
        typeTapped("today")
        press(' ')
    }

    @Test fun `letters that are no word become the first suggestion`() {
        typeEnglishWithSuggestions()
        typeToday()
        typeWjstTowardsWhat()
        press(' ')
        assertEquals("today what ", text)
    }

    @Test fun `a string typed in the middle of its keys stays`() {
        typeEnglishWithSuggestions()
        typeToday()
        typeTapped("wjst")
        press(' ')
        assertEquals("today wjst ", text)
    }

    @Test fun `a suggestion fix keeps the typed capital`() {
        typeEnglishWithSuggestions()
        typeWjstTowardsWhat("Wjst")
        press(' ')
        assertEquals("What ", text)
    }

    @Test fun `a digit and a second mistake are fixed`() {
        typeEnglishWithSuggestions()
        typeToday()
        typeTapped("toge4jer", 4 to 't', 5 to 'h', low = setOf(4))
        press(' ')
        assertEquals("today together ", text)
    }

    // The engine reads "hea4" as "hear" and as "heat" and decides for neither (design 7.17): both stay on the bar,
    // and the rule does not write the one the keyboard's own list puts first.
    @Test fun `two words for a digit stay undecided`() {
        typeEnglishWithSuggestions()
        typeToday()
        "hea".forEach { tap(it, keys.centre(it)) }
        tap('4', keys.lowAt('4', (keys.centre('r').first + keys.centre('t').first) / 2, 0.52))
        handBarOver()
        press(' ')
        assertEquals("today hea4 ", text)
    }

    @Test fun `a suggestion fix taken back is left alone`() {
        typeEnglishWithSuggestions()
        typeToday()
        typeWjstTowardsWhat()
        press(' ')
        assertEquals("today what ", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("today wjst", text)
        press(' ')
        typeWjstTowardsWhat()
        press(' ')
        assertEquals("today wjst wjst ", text)
    }

    // "w" is no letter of the pack's alphabet; neither a digit nor the capital of the sentence's start changes what is left alone.
    @Test fun `a taken-back string with w is left alone`() {
        typeEnglishWithSuggestions()
        typeTapped("toge4jer", 4 to 't', 5 to 'h', low = setOf(4))
        press(' ')
        assertEquals("together ", text)
        functionalKeyPress(KeyCode.DELETE)
        press(' ')
        typeTapped("toge4jer", 4 to 't', 5 to 'h', low = setOf(4))
        press(' ')
        assertEquals("toge4jer toge4jer ", text)
        // taken back with the capital of the sentence's start, typed again without it
        setText("")
        typeWjstTowardsWhat("Wjst")
        press(' ')
        assertEquals("What ", text)
        functionalKeyPress(KeyCode.DELETE)
        press(' ')
        typeWjstTowardsWhat()
        press(' ')
        assertEquals("Wjst wjst ", text)
    }

    @Test fun `where the bar's language is the pack's nothing is written`() {
        typeEnglishWithSuggestions()
        sentenceLocale = null // the bar goes by Turkish, the layout's language
        typeToday()
        typeWjstTowardsWhat()
        press(' ')
        assertEquals("today wjst ", text)
    }

    @Test fun `after a word only Turkish has nothing is written`() {
        typeEnglishWithSuggestions()
        typeTapped("geliyorum")
        press(' ')
        typeTapped("wjst", 1 to 'h', 2 to 'a', before = "geliyorum")
        press(' ')
        assertEquals("geliyorum wjst ", text)
        // the same letters after a word of both languages' sentences are read
        setText("")
        typeToday()
        typeTapped("wjst", 1 to 'h', 2 to 'a', before = "today")
        press(' ')
        assertEquals("today what ", text)
    }

    @Test fun `with Turkish alone letters that are no word stay`() {
        typeTurkishWithTouchPoints()
        SuffixChain.setPictureForTest(TurkishKeys.pictureWithNumberRow)
        sentenceLocale = english
        wordsByLanguage = mapOf("en" to setOf("today", "what", "wash"))
        stockSuggestions = mapOf("wjst" to listOf("what" to "en", "wash" to "en"))
        typeToday()
        typeWjstTowardsWhat()
        press(' ')
        assertEquals("today wjst ", text)
    }

    // One letter short the word is left ("wjs" has no suggestion); opened again and completed, it is a reopened word.
    @Test fun `a reopened word is left by the suggestion rule`() {
        typeEnglishWithSuggestions()
        typeTapped("wjs", 1 to 'h', 2 to 'a')
        press(' ')
        assertEquals("wjs ", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("wjs", text)
        tap('t', keys.centre('t'))
        handBarOver()
        press(' ')
        assertEquals("wjst ", text)
    }

    @Test fun `a continued word is left by the suggestion rule`() {
        typeEnglishWithSuggestions()
        stockSuggestions = mapOf("wjst" to listOf("what" to "en", "wjstle" to "en"))
        typeToday()
        typeWjstTowardsWhat()
        press(' ')
        assertEquals("today wjst ", text)
    }

    @Test fun `with correction off the suggestion rule writes nothing`() {
        typeEnglishWithSuggestions()
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTO_CORRECTION, false) }
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        typeToday()
        typeWjstTowardsWhat()
        press(' ')
        assertEquals("today wjst ", text)
    }

    @Test fun `two wrong letters near their borders are fixed at the space`() {
        typeTurkishWithTouchPoints()
        typeTapped("yaoacsk", 2 to 'p', 5 to 'a')
        press(' ')
        assertEquals("yapacak ", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("yaoacsk", text)
    }

    @Test fun `a wrong letter tapped in the middle of its key stays`() {
        typeTurkishWithTouchPoints()
        typeTapped("yaoacak")
        press(' ')
        assertEquals("yaoacak ", text)
    }

    @Test fun `a letter deleted and typed again counts where it was touched last`() {
        typeTurkishWithTouchPoints()
        "yao".forEach { tap(it, TurkishKeys.centre(it)) }
        functionalKeyPress(KeyCode.DELETE)
        tap('o', TurkishKeys.towards('o', 'p'))
        typeTapped("acak")
        press(' ')
        assertEquals("yapacak ", text)
    }

    @Test fun `letters typed after a tapped form are read by their taps`() {
        typeTurkishWithTouchPoints()
        chainInput("ge")
        tapContinuation("geliyor")
        functionalKeyPress(KeyCode.DELETE) // takes the tap's space away: the word is open again
        typeTapped("ım", 0 to 'u')
        press(' ')
        assertEquals("geliyorum ", text)
    }

    @Test fun `a typo that still begins a word is fixed when its tap speaks for it`() {
        typeTurkishWithTouchPoints()
        typeTapped("bie", 2 to 'r')
        press(' ')
        assertEquals("bir ", text)
    }

    @Test fun `a typo that still begins a word stays when it was tapped in the middle of its key`() {
        typeTurkishWithTouchPoints()
        typeTapped("bie")
        press(' ')
        assertEquals("bie ", text)
    }

    @Test fun `a typo that begins a word with nothing to offer is fixed too`() {
        typeTurkishWithTouchPoints()
        typeTapped("gek", 2 to 'l') // "gek" begins a word that is too many steps away to be offered
        press(' ')
        assertEquals("gel ", text)
    }

    @Test fun `a word with a capital is fixed with its capital`() {
        typeTurkishWithTouchPoints()
        typeTapped("Yaoacsk", 2 to 'p', 5 to 'a')
        press(' ')
        assertEquals("Yapacak ", text)
    }

    // ------- Eklemeli: the letters of a tapped form are remembered as kept ---------

    @Test fun `a tapped form opened again by a backspace counts its letters as kept`() {
        typeTurkish()
        chainInput("ge")
        tapContinuation("geliyor")
        functionalKeyPress(KeyCode.DELETE) // takes the tap's space away
        assertEquals("geliyor", composingText)
        assertEquals(7, composer.keptLetters)
        chainInput("um")
        assertEquals(7, composer.keptLetters)
    }

    @Test fun `backspace into a tapped form shortens what is kept`() {
        typeTurkish()
        chainInput("ge")
        tapContinuation("geliyor")
        functionalKeyPress(KeyCode.DELETE) // takes the tap's space away
        functionalKeyPress(KeyCode.DELETE)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals(5, composer.keptLetters)
        chainInput("or")
        assertEquals(5, composer.keptLetters)
    }

    @Test fun `a typed word keeps nothing`() {
        typeTurkish()
        chainInput("gel")
        assertEquals(0, composer.keptLetters)
        tapContinuation("geliyor")
        chainInput("um ")
        assertEquals(0, composer.keptLetters)
    }

    @Test fun `removing a word from the bar forgets it`() {
        typeTurkish()
        chainInput("figma figma ")
        assert("figma" in chainSuggestions("fig"))
        latinIME.removeSuggestion("figma")
        assert("figma" !in chainSuggestions("fig"))
    }

    // ------- Eklemeli: the next word from the word before (design 7.21) ---------

    /**
     * Turkish with English added and the made-up tables of word pairs. The lists know the tables'
     * words but `zzzq`; of them the made-up pack has `iyi` and `kitap`. Call after [setText],
     * which restarts the input and with it the typing language.
     */
    private fun typeWithTables() {
        val subtype = SubtypeSettings.getResourceSubtypesForLocale("tr".constructLocale()).first().toSettingsSubtype()
            .with(Constants.Subtype.ExtraValue.SECONDARY_LOCALES, "en-US")
        latinIME.prefs().edit { putString(Settings.PREF_ADDITIONAL_SUBTYPES, SubtypeSettings.createPrefSubtypes(listOf(subtype))) }
        latinIME.switchToSubtype(subtype.toAdditionalSubtype())
        SuffixChain.setEngineForTest(TestPack.engine())
        SuffixChain.setNextWordsForTest(listOf(TestPack.turkishNextWords(), TestPack.englishNextWords()))
        wordsByLanguage = mapOf("tr" to setOf("güzel", "geldim", "bu", "çok"), "en" to setOf("good", "I", "in", "the", "very", "when"))
    }

    /** The bar as the keyboard builds it now: the text before the cursor is read from the field, as on a phone. */
    private fun barFromTheField(): List<SuggestedWordInfo> {
        val params = KeyboardParams()
        params.GRID_HEIGHT = 1
        params.GRID_WIDTH = 1
        params.mId = KeyboardLayoutSet.getFakeKeyboardId(KeyboardElement.ALPHABET)
        val wordsBefore = inputLogic.mConnection.getNgramContextFromNthPreviousWord(settingsValues.mSpacingAndPunctuations, if (composer.isComposingWord) 2 else 1)
        composer.adviseCapitalizedModeBeforeFetchingSuggestions(keyboardCapsMode) // as the keyboard does before it asks: what its shift key shows
        val words = inputLogic.mSuggest.getSuggestedWords(composer.copy(), TextAtCursor(textBeforeCursor, ""), wordsBefore,
            Keyboard(params), settingsValues.mSettingsValuesForSuggestion, settingsValues.mAutoCorrectEnabled, InputStyle.TYPING, 0)
        inputLogic.setSuggestedWords(words)
        if (barIsRecorded) Recording.bar(words)
        return words.suggestedWordInfoList
    }

    /** The words the strip shows of [barFromTheField]: three before a word, the three behind the typed letters while one is typed. */
    private fun shownFromTheField(): List<String> = barFromTheField().let { bar ->
        (if (composer.isComposingWord) bar.drop(1) else bar).take(SuffixBar.SLOTS).map { it.word }
    }

    private fun tapOnTheBar(word: String) {
        latinIME.pickSuggestionManually(barFromTheField().first { it.word == word })
        handleMessages()
        checkConnectionConsistency()
    }

    @Test fun `before a word the bar shows the word that follows the word before`() {
        setText("çok ")
        typeWithTables()
        assertEquals(listOf("güzel", "iyi"), shownFromTheField().take(2)) // HeliBoard has no guess here: the table's words lead, fill words follow
        assert("zzzq" !in barFromTheField().map { it.word }) // a word nobody knows is no guess
    }

    @Test fun `the word before is read across a comma`() {
        setText("çok, ")
        typeWithTables()
        assert("güzel" in shownFromTheField())
    }

    @Test fun `behind a number there is no guess from the table`() {
        setText("çok 5 ")
        typeWithTables()
        assert(barFromTheField().none { SuffixChain.isFromTable(it) })
    }

    @Test fun `at the start of a field the bar shows a word that starts sentences`() {
        typeWithTables()
        keyboardCapsMode = CapsMode.AUTO // the shift key is lit at the start of a field
        assertEquals(listOf("Bu", "İyi"), shownFromTheField().take(2))
        setText("Geldim. ")
        typeWithTables()
        keyboardCapsMode = CapsMode.AUTO
        assertEquals(listOf("Bu", "İyi"), shownFromTheField().take(2))
    }

    @Test fun `a tapped guess that is a word of the pack is written with its space`() {
        setText("çok ")
        typeWithTables()
        tapOnTheBar("iyi")
        assertEquals("çok iyi ", text)
        assertEquals("", composingText)
    }

    @Test fun `a tapped guess that only a list has gets its space as well`() { // HeliBoard's own pick, with its space at once (design 7.30)
        setText("çok ")
        typeWithTables()
        tapOnTheBar("güzel")
        assertEquals("çok güzel ", text)
        assertEquals("", composingText)
        input('b')
        assertEquals("çok güzel b", text)
    }

    @Test fun `while a word is typed the bar shows the word the word before points to`() {
        setText("çok ")
        typeWithTables()
        chainInput("i")
        assert("iyi" in shownFromTheField()) { shownFromTheField() }
        tapOnTheBar("iyi")
        assertEquals("çok iyi ", text)
        assertEquals("", composingText)
    }

    @Test fun `a guess of a word only a list has is tapped while typing`() {
        setText("çok ")
        typeWithTables()
        chainInput("g")
        assertEquals("güzel", shownFromTheField().first()) // before the chain's own entries for "g"
        tapOnTheBar("güzel")
        assertEquals("çok güzel ", text)
        assertEquals("", composingText)
    }

    @Test fun `in an English sentence the guess is tapped like a suggestion`() {
        setText("very ")
        typeWithTables()
        sentenceLocale = english
        assert("good" in shownFromTheField())
        chainInput("g")
        assert("good" in shownFromTheField()) { shownFromTheField() }
        tapOnTheBar("good")
        assertEquals("very good ", text)
        input('b')
        assertEquals("very good b", text)
    }

    // ------- Eklemeli: the space after every tap, whatever the word (design 7.30) ---------

    @Test fun `a tapped word of another language gets its space at once`() {
        typeTurkish()
        pickSuggestion("hello")
        assertEquals("hello ", text)
        assertEquals("", composingText)
        input('b')
        assertEquals("hello b", text)
    }

    @Test fun `a tapped word nobody knows gets its space at once`() {
        typeTurkish()
        chainInput("qwrtz")
        pickSuggestion("qwrtz")
        assertEquals("qwrtz ", text)
        assertEquals("", composingText)
    }

    @Test fun `a tapped entry of several words gets one space`() {
        typeTurkish()
        chainInput("birşey")
        pickSuggestion("bir şey")
        assertEquals("bir şey ", text)
        assertEquals("", composingText)
    }

    @Test fun `a tap behind another tap's space leaves one space`() {
        typeTurkish()
        chainInput("gel")
        tapContinuation("geliyor")
        pickSuggestion("hello")
        assertEquals("geliyor hello ", text)
        pickSuggestion("you")
        assertEquals("geliyor hello you ", text)
    }

    @Test fun `a space still owed is written once before a tap`() {
        typeTurkish()
        pickSuggestion(lollipop) // an emoji from the bar owes its space, as before
        assertEquals(lollipop, text)
        pickSuggestion("hello")
        assertEquals("$lollipop hello ", text)
    }

    @Test fun `a comma behind HeliBoard's tapped word takes the tap's space and gets its own`() {
        typeTurkish()
        pickSuggestion("hello")
        chainInput(",you")
        assertEquals("hello, you", text)
    }

    @Test fun `a space typed twice behind HeliBoard's tapped word makes a dot`() {
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMinutes(10)) // see `a space typed twice after a tap makes a dot`
        typeTurkish()
        pickSuggestion("hello")
        press(' ')
        assertEquals("hello ", text)
        press(' ')
        assertEquals("hello. ", text)
    }

    @Test fun `enter behind HeliBoard's tapped word leaves no space`() {
        ShadowInputMethodService.currentImeOptions = EditorInfo.IME_FLAG_NO_ENTER_ACTION // Enter writes a line break
        typeTurkish()
        pickSuggestion("hello")
        press('\n')
        assertEquals("hello\n", text)
    }

    // HeliBoard deletes the longer text in the box itself and does not count the letters it took:
    // behind such an entry the keyboard does not know where the cursor is, so the space stays owed.
    @Test fun `an entry that replaces more than the typed letters owes its space as before`() {
        setText("ben qw ") // a new field, so before the language is set
        typeTurkish()
        chainInput("rtz")
        assert(turkishIsTyped())
        latinIME.pickSuggestionManually(SuggestedWordInfo("qwrtz", "", 0, 0, dict, 0, 0).apply { wordToReplace = "qw rtz" })
        assertEquals("ben qwrtz", text)
    }

    @Test fun `in an address HeliBoard's tapped word gets no space`() {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        setText("example.com/")
        typeTurkish()
        chainInput("hel")
        assert(turkishIsTyped())
        pickSuggestion("hello")
        assertEquals("example.com/hello", text)
    }

    @Test fun `in front of a space HeliBoard's tapped word gets no second one`() {
        setText("hel yarın")
        typeTurkish()
        setCursorPosition(3)
        assert(turkishIsTyped())
        pickSuggestion("hello")
        assertEquals("hello yarın", text)
    }

    @Test fun `an emoji tapped on the bar owes its space as before`() {
        typeTurkish()
        assert(turkishIsTyped())
        pickSuggestion(lollipop)
        assertEquals(lollipop, text)
        input('b')
        assertEquals("$lollipop b", text)
    }

    @Test fun `with HeliBoard's switch for the space after a suggestion off a tapped word gets none`() {
        typeTurkish()
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_SUGGESTION, false) }
        assert(turkishIsTyped())
        pickSuggestion("hello")
        assertEquals("hello", text)
        input('b')
        assertEquals("hellob", text)
    }

    @Test fun `a tap with the cursor inside a word replaces the word and writes no space`() {
        setText("helo yarın")
        typeTurkish()
        setCursorPosition(2)
        assert(turkishIsTyped())
        pickSuggestion("hello")
        assertEquals("hello yarın", text)
    }

    @Test fun `without the pack's language HeliBoard's tapped word owes its space as before`() {
        pickSuggestion("hello") // the layout of the tests is English, and no language of the pack is added
        assertEquals("hello", text)
        input('b')
        assertEquals("hello b", text)
    }

    @Test fun `HeliBoard's tapped word is recorded with its space`() {
        typeTurkish()
        chainInput("hel")
        startRecording()
        pickSuggestion("hello")
        handleMessages()
        val pick = recorded("pick").single()
        assertEquals(listOf("hello", "false", "true"), listOf("w", "open", "autoSpace").map { pick.string(it) })
    }

    // ------- Eklemeli: behind the space of HeliBoard's tapped word (design 7.30) ---------

    private fun tapFromAnotherLanguage(word: String) {
        latinIME.pickSuggestionManually(SuggestedWordInfo(word, "", 0, 0, LanguageOnly(Locale.ENGLISH), 0, 0))
        handleMessages()
        checkConnectionConsistency()
    }

    private val facilitatorReader = InputLogic::class.java.getDeclaredField("mDictionaryFacilitator").apply { isAccessible = true }

    /** What the keyboard asks before it writes a tap's space at once: a test that sets a new text afterwards loses the language. */
    private fun turkishIsTyped() = SuffixChain.isActiveFor((facilitatorReader.get(inputLogic) as DictionaryFacilitator).mainLocale,
        settingsValues.mSecondaryLocales, settingsValues.mSuffixSuggestionsEnabled)

    private val aGuess get() = SuggestedWords(arrayListOf(SuggestedWordInfo("ben", "", 0, SuggestedWordInfo.KIND_PREDICTION, dict, 0, 0)),
        null, null, false, false, false, InputStyle.PREDICTION, 0)

    @Test fun `a backspace behind HeliBoard's tapped word takes the space and opens the word`() {
        typeTurkish()
        chainInput("hel")
        startRecording()
        pickSuggestion("hello")
        handleMessages()
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hello", text)
        assertEquals("hello", composingText)
        val undo = recorded("undo").single()
        assertEquals(listOf("autospace", "hello"), listOf("what", "back").map { undo.string(it) })
        input('s')
        assertEquals("hellos", text)
    }

    // The count of a deleted space only moves the bar behind a later tap of the same form
    // (docs/wp34-notes.md): no word and no stem comes of it.
    @Test fun `a deleted space behind a word nobody knows teaches no word`() {
        typeTurkish()
        val offered = chainSuggestions("qwrtz")
        chainInput("qwr")
        pickSuggestion("qwrtz")
        val knownByTheTap = SuffixChain.knows("qwrtz")
        functionalKeyPress(KeyCode.DELETE)
        input('a')
        assertEquals("qwrtza", text)
        assertEquals(knownByTheTap, SuffixChain.knows("qwrtz"))
        assert(!SuffixChain.knows("qwrtza"))
        assertEquals(offered, chainSuggestions("qwrtz"))
    }

    @Test fun `letters typed onto HeliBoard's tapped word after a backspace stay as typed in an English sentence`() {
        setText("very ")
        typeWithTables()
        sentenceLocale = english
        chainInput("g")
        tapOnTheBar("good")
        assertEquals("very good ", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("very good", text)
        chainInput("s ")
        assertEquals("very goods ", text)
    }

    @Test fun `a held backspace behind HeliBoard's tapped word deletes cleanly`() {
        setText("ben ") // a new field, so before the language is set
        typeTurkish()
        chainInput("hel")
        pickSuggestion("hello")
        assertEquals("ben hello ", text)
        repeat(4) { backspaceRepeats() }
        assertEquals("ben he", text)
        assertEquals("", composingText)
        handleMessages()
        checkConnectionConsistency()
    }

    @Test fun `backspace pressed again and again behind HeliBoard's tapped word deletes cleanly`() {
        typeTurkish()
        chainInput("hel")
        pickSuggestion("hello")
        repeat(4) { functionalKeyPress(KeyCode.DELETE) }
        assertEquals("he", text)
    }

    @Test fun `held backspace behind HeliBoard's tapped word in a field that drops the composing region deletes cleanly`() {
        setText("ben ")
        typeTurkish()
        functionalKeyPress(KeyCode.DELETE)
        appDropsComposingRegion() // the field has shown that it takes the mark off
        press(' ')
        chainInput("hel")
        pickSuggestion("hello")
        assertEquals("ben hello ", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("ben hello", text)
        assertEquals("", composingText) // not marked again in this field
        assertEquals(false, composer.isKeptOpenAfterTap)
        repeat(3) { functionalKeyPress(KeyCode.DELETE) }
        assertEquals("ben he", text)
    }

    @Test fun `behind a tapped word of another language in a Turkish sentence the bar offers its longer forms`() {
        typeTwoLanguages("tr", "en")
        wordsByLanguage = mapOf("en" to setOf("branch"))
        setText("ben ")
        chainInput("bran")
        tapFromAnotherLanguage("branch")
        assertEquals("ben branch ", text)
        val bar = inputLogic.barBehindTheTapsSpace(aGuess, true, null).let { words -> (0 until words.size).map { words.getWord(it) } }
        assert("brancha" in bar) { bar }
        tapContinuation("brancha")
        assertEquals("ben brancha ", text)
        assertEquals("", composingText)
    }

    @Test fun `behind HeliBoard's tapped word in an English sentence the bar is the guesses`() {
        typeTwoLanguages("tr", "en")
        wordsByLanguage = mapOf("en" to setOf("branch", "the"))
        sentenceLocale = english
        setText("the ")
        chainInput("bran")
        tapFromAnotherLanguage("branch")
        assertEquals("the branch ", text)
        val guess = aGuess
        assertEquals(guess, inputLogic.barBehindTheTapsSpace(guess, true, null))
    }

    // The engine answers for any letters: for an English word that also begins Turkish words
    // (`is`: `iste`), and for letters that are no word with its corrections. Neither is a longer
    // form of what was tapped (the review of package 34).
    @Test fun `behind HeliBoard's tapped word in an English sentence the bar holds no Turkish look-alike`() {
        setText("the ")
        typeTwoLanguages("tr", "en")
        wordsByLanguage = mapOf("en" to setOf("is", "the"))
        sentenceLocale = english
        chainInput("i")
        tapFromAnotherLanguage("is")
        assertEquals("the is ", text)
        val guess = aGuess
        assertEquals(guess, inputLogic.barBehindTheTapsSpace(guess, true, null))
        tapContinuation("iste") // however it got on the bar: it is the next word there
        assertEquals("the is iste ", text)
    }

    private fun barBehindTheTap() = inputLogic.barBehindTheTapsSpace(aGuess, true, null).let { words -> (0 until words.size).map { words.getWord(it) } }

    // With a wrong key the engine can put right, its answer for the tapped letters is the correction's forms.
    @Test fun `behind a tapped word nobody knows the bar holds no correction of it`() {
        typeTurkishWithWrongLetters()
        chainInput("yaoacak")
        assert(turkishIsTyped())
        pickSuggestion("yaoacak")
        assertEquals("yaoacak ", text)
        val bar = barBehindTheTap()
        assert(bar.none { it.startsWith("yap") }) { bar }
    }

    @Test fun `in incognito mode the bar behind a tapped word nobody knows holds no correction of it`() {
        typeTurkishWithWrongLetters()
        latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true) }
        chainInput("yaoacak")
        assert(turkishIsTyped())
        pickSuggestion("yaoacak")
        assertEquals("yaoacak ", text)
        val bar = barBehindTheTap()
        assert(bar.none { it.startsWith("yap") }) { bar }
    }

    // A word tapped whole is a word that ended: a guess for the next word stays in sight beside
    // the endings the engine reads onto its letters.
    @Test fun `behind a tapped word nobody knows a guess for the next word stays in sight`() {
        typeTurkish()
        chainInput("yaoacak")
        pickSuggestion("yaoacak")
        assertEquals("yaoacak ", text)
        val bar = barBehindTheTap()
        assert(bar.indexOf("ben") in 0 until SuffixBar.SLOTS) { bar }
        assert(bar.all { it == "ben" || it.startsWith("yaoacak") }) { bar }
    }

    // HeliBoard owed no space in front of a mark that joins words; a space written at once must not stand there either.
    @Test fun `an apostrophe typed behind HeliBoard's tapped word joins the word`() {
        typeTurkish()
        chainInput("hel")
        pickSuggestion("hello")
        chainInput("'s")
        assertEquals("hello's", text)
    }

    @Test fun `a hyphen typed behind HeliBoard's tapped word joins the word`() {
        typeTurkish()
        chainInput("hel")
        pickSuggestion("hello")
        chainInput("-you")
        assertEquals("hello-you", text)
    }

    @Test fun `an apostrophe typed behind a typed space is not moved`() {
        typeTurkish()
        chainInput("hel")
        pickSuggestion("hello")
        chainInput(" 's")
        assertEquals("hello 's", text)
    }

    @Test fun `a tapped entry of several words is followed like one word`() {
        typeTurkish()
        pickSuggestion("bir şey")
        chainInput(",")
        assertEquals("bir şey, ", text)
        setText("")
        typeTurkish()
        pickSuggestion("bir şey")
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("bir şey", text)
        chainInput("i ")
        assertEquals("bir şeyi ", text)
    }

    // The engine writes its forms in small letters, with the first capital or all capitals of what
    // was typed: a capital inside a word (a brand's name) would be lost in a longer form.
    @Test fun `behind a tapped word with a capital inside the bar is the guesses`() {
        setText("ben ")
        typeTwoLanguages("tr", "en")
        wordsByLanguage = mapOf("en" to setOf("branch"))
        chainInput("bRa")
        tapFromAnotherLanguage("bRanch")
        assertEquals("ben bRanch ", text)
        assertEquals(listOf("ben"), barBehindTheTap())
        tapContinuation("brancha") // however it got on the bar: it is the next word there
        assertEquals("ben bRanch brancha ", text)
    }

    @Test fun `a word of the chain tapped behind HeliBoard's tapped word is the next word`() {
        typeTurkish()
        chainInput("hel")
        pickSuggestion("hello")
        tapContinuation("geliyor")
        assertEquals("hello geliyor ", text)
    }

    private val lollipop = StringUtils.newSingleCodePointString(0x1F36D)

    @Test fun `the space after a guess that was only shown writes the typed letters`() {
        setText("çok ")
        typeWithTables()
        chainInput("g")
        assert("güzel" in shownFromTheField())
        press(' ')
        assertEquals("çok g ", text)
    }

    @Test fun `with the suffix bar off the table is not asked`() {
        setText("çok ")
        typeWithTables()
        latinIME.prefs().edit { putBoolean(Settings.PREF_SUFFIX_SUGGESTIONS, false) }
        val before = barFromTheField().map { it.word }
        chainInput("g")
        val typing = barFromTheField().map { it.word }
        SuffixChain.setNextWordsForTest(emptyList())
        assertEquals(barFromTheField().map { it.word }, typing)
        assert("güzel" !in before && "güzel" !in typing)
    }

    @Test fun `with next-word suggestions off no guess is shown`() {
        setText("çok ")
        typeWithTables()
        latinIME.prefs().edit { putBoolean(Settings.PREF_BIGRAM_PREDICTIONS, false) }
        assert(barFromTheField().none { SuffixChain.isFromTable(it) })
        chainInput("g")
        assert(barFromTheField().none { SuffixChain.isFromTable(it) })
        // and none behind a tapped form
        setText("")
        typeWithTables()
        latinIME.prefs().edit { putBoolean(Settings.PREF_BIGRAM_PREDICTIONS, false) }
        val bar = inputLogic.barBehindTheTapsSpace(SuggestedWords.emptyInstance, settingsValues.mBigramPredictionEnabled, null)
        assert(bar.suggestedWordInfoList.none { SuffixChain.isFromTable(it) })
    }

    @Test fun `behind a tapped form the one guess is the table's word`() {
        typeWithTables()
        chainInput("yap")
        tapContinuation("yapacak")
        assertEquals("yapacak ", text)
        val bar = inputLogic.barBehindTheTapsSpace(SuggestedWords.emptyInstance, true, null).suggestedWordInfoList
        assertEquals(listOf("yapacağım", "yapacaklar", "kitap"), bar.take(3).map { it.word })
        assert(SuffixChain.isFromTable(bar[2]))
        val without = inputLogic.barBehindTheTapsSpace(SuggestedWords.emptyInstance, false, null).suggestedWordInfoList
        assert(without.none { SuffixChain.isFromTable(it) })
    }

    // ------- Eklemeli: the bar looks two words back (design 7.33; the second level of TestPack's tables) ---------

    /** [typeWithTables] in an English sentence; the lists also know the words of the tables' second level. */
    private fun typeEnglishWithTables() {
        typeWithTables()
        wordsByLanguage = mapOf(
            "tr" to setOf("güzel", "geldim", "bu", "çok"),
            "en" to setOf("good", "I", "in", "the", "very", "when", "day", "guy", "one", "between", "is", "people", "possible", "have", "a", "nice", "as", "soon"),
        )
        sentenceLocale = english
    }

    @Test fun `a tapped strong guess is written with its space and nothing else changes`() {
        setText("have a nice ")
        typeEnglishWithTables()
        val bar = barFromTheField()
        assertEquals("day", bar.first().word)
        assert(SuffixChain.tookTheMiddle(bar.first()))
        tapOnTheBar("day")
        assertEquals("have a nice day ", text)
        assertEquals("", composingText)
        input('b')
        assertEquals("have a nice day b", text)
    }

    @Test fun `the space behind a shown guess writes the typed letters`() {
        setText("have a nice ")
        typeEnglishWithTables()
        assertEquals("day", shownFromTheField().first())
        chainInput("d")
        assert("day" in shownFromTheField()) { shownFromTheField() }
        press(' ')
        assertEquals("have a nice d ", text)
    }

    @Test fun `a tapped Turkish form gets its guess from the word before it too`() {
        setText("çok ")
        typeWithTables()
        chainInput("yap")
        tapContinuation("yapacak")
        assertEquals("çok yapacak ", text)
        val bar = inputLogic.barBehindTheTapsSpace(SuggestedWords.emptyInstance, true, textBeforeCursor).suggestedWordInfoList
        assertEquals(listOf("yapacağım", "yapacaklar", "iyi"), bar.take(3).map { it.word })
        assert(SuffixChain.isFromTwoWords(bar[2]) && !SuffixChain.tookTheMiddle(bar[2]))
        // without the text, or with a text that does not end with the form, the pair answers
        assertEquals("kitap", inputLogic.barBehindTheTapsSpace(SuggestedWords.emptyInstance, true, null).suggestedWordInfoList[2].word)
        assertEquals("kitap", inputLogic.barBehindTheTapsSpace(SuggestedWords.emptyInstance, true, "çok başka ").suggestedWordInfoList[2].word)
        // with next-word suggestions off no table is asked
        assert(inputLogic.barBehindTheTapsSpace(SuggestedWords.emptyInstance, false, textBeforeCursor).suggestedWordInfoList.none { SuffixChain.isFromTable(it) })
    }

    @Test fun `in incognito mode the table still answers`() {
        setText("çok ")
        typeWithTables()
        latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_INCOGNITO_MODE, true) }
        assert("güzel" in shownFromTheField())
    }

    @Test fun `beside the typed word shown in the middle the guess keeps a place`() {
        setText("çok ")
        typeWithTables()
        latinIME.prefs().edit { putBoolean(Settings.PREF_CENTER_SUGGESTION_TEXT_TO_ENTER, true) }
        chainInput("g")
        assertEquals(listOf("g", "güzel"), shownFromTheField().take(2)) // the typed letters, the guess, one of the chain's entries
    }

    @Test fun `a recorded bar marks the table's guess and names its language`() {
        setText("çok ")
        typeWithTables()
        startRecording()
        barIsRecorded = true
        tapOnTheBar("iyi")
        val bar = recorded("bar").first()
        assertEquals("tr", bar.string("lang"))
        assertEquals(listOf("next", "next"), bar["words"]!!.jsonArray.take(2).map { it.jsonObject.string("kind") })
        assertEquals("next", recorded("pick").single().string("kind"))
    }

    // ------- Eklemeli: Swedish å and ä from a plain a (design 7.31) ---------

    /** The Turkish layout with Swedish added through the settings, as its owner has it; the sentence is read as Swedish. */
    private fun typeSwedishOnTurkishKeys() {
        typeTwoLanguages("tr", "sv")
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        SuffixChain.setPictureForTest(TurkishKeys.picture)
        SuffixChain.setNextWordsForTest(listOf(TwinFacts.table()))
        wordsByLanguage = mapOf("sv" to setOf("jag", "ar", "är", "år"), "tr" to emptySet())
        frequenciesByLanguage = mapOf("sv" to mapOf("jag" to 200, "ar" to 105, "är" to 205, "år" to 182))
        sentenceLocale = Locale.forLanguageTag("sv")
    }

    /** Types [word] and shows the bar as the keyboard builds it from the text in the field. */
    private fun typeWithBar(word: String) {
        chainInput(word)
        barFromTheField()
    }

    @Test fun `the space writes the twin behind the word before`() {
        typeSwedishOnTurkishKeys()
        typeWithBar("jag")
        press(' ')
        typeWithBar("ar")
        press(' ')
        assertEquals("jag är ", text)
    }

    @Test fun `a twin the space writes and one that is offered are recorded`() {
        typeSwedishOnTurkishKeys()
        barIsRecorded = true
        startRecording()
        typeWithBar("jag")
        press(' ')
        typeWithBar("ar")
        press(' ')
        assertEquals("jag är ", text)
        val engine = recorded("engine").last()
        assertEquals("""{"w":"är","by":"read"}""", engine["twin"].toString())
        assertEquals("false", engine.string("mayWrite")) // the engine's own fix: it has none
        assertEquals(listOf("ar", "är", "twin"), listOf("typed", "written", "by").map { recorded("word").last().string(it) })
        assertEquals("1", recorded("bar").last().string("willWrite"))
        // `jag` itself has no twin: its line has no such field
        assert(recorded("engine").none { it.string("typed") == "jag" && "twin" in it })
        barIsRecorded = false
    }

    @Test fun `a twin taken back is written again the next time`() {
        typeSwedishOnTurkishKeys()
        typeWithBar("jag")
        press(' ')
        typeWithBar("ar")
        press(' ')
        assertEquals("jag är ", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("jag ar", text)
        assert(!SuffixChain.keepsAsTyped("ar", null, false)) // nothing is left alone
        press(' ')
        typeWithBar("jag")
        press(' ')
        typeWithBar("ar")
        press(' ')
        assertEquals("jag ar jag är ", text)
    }

    @Test fun `a tap on the typed letters keeps them`() {
        typeSwedishOnTurkishKeys()
        typeWithBar("jag")
        press(' ')
        chainInput("ar")
        assertEquals(listOf("är", "ar"), shownFromTheField().take(2))
        tapOnTheBar("ar")
        assertEquals("jag ar ", text)
    }

    // ------- Eklemeli: an automatic capital I or İ follows the word's language ---------

    private val english = Locale.forLanguageTag("en-US")

    // a layout for one language with a second language added, at the start of a sentence
    private fun typeTwoLanguages(layout: String, added: String) {
        val subtype = SubtypeSettings.getResourceSubtypesForLocale(layout.constructLocale()).first().toSettingsSubtype()
            .with(Constants.Subtype.ExtraValue.SECONDARY_LOCALES, added)
        latinIME.prefs().edit { putString(Settings.PREF_ADDITIONAL_SUBTYPES, SubtypeSettings.createPrefSubtypes(listOf(subtype))) }
        latinIME.switchToSubtype(subtype.toAdditionalSubtype())
        SuffixChain.setEngineForTest(TestPack.engine())
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
        wordsByLanguage = mapOf("en" to setOf("I", "if", "is", "in", "it", "iste"), "tr" to setOf("it"))
    }

    // types a word whose first letter comes from a keyboard in the given shift state; after
    // each letter the suggestions arrive, as they do on a phone
    private fun typeShifted(word: String, shift: CapsMode = CapsMode.AUTO, suggestions: SuggestedWords = SuggestedWords.emptyInstance) {
        word.forEachIndexed { index, char ->
            keyboardCapsMode = if (index == 0) shift else CapsMode.OFF
            press(char)
            inputLogic.decideAutomaticCapitalWhileTyping(settingsValues, suggestions)
            checkConnectionConsistency()
        }
        keyboardCapsMode = CapsMode.OFF
    }

    @Test fun `a word of the other language keeps its own capital although it could take Turkish suffixes`() {
        typeTwoLanguages("tr", "en-US")
        wordsByLanguage = mapOf("en" to setOf("issue"))
        assert(SuffixChain.suggest("issue").isNotEmpty()) // offered Turkish suffixes by its spelling
        typeShifted("İssue")
        assertEquals("Issue", text)
    }

    @Test fun `automatic capital of a Turkish word keeps its dot`() {
        typeTwoLanguages("tr", "en-US")
        typeShifted("İyi")
        assertEquals("İyi", text)
        assertEquals("İyi", composingText)
        press(' ')
        assertEquals("İyi ", text)
    }

    @Test fun `automatic capital of an English word loses its dot while the word is typed`() {
        typeTwoLanguages("tr", "en-US")
        typeShifted("İf")
        assertEquals("If", text)
        assertEquals("If", composingText)
        typeShifted("s", CapsMode.OFF) // no longer a word of either language: the sentence decides
        assertEquals("İfs", text)
    }

    @Test fun `a word of both languages follows the sentence`() {
        typeTwoLanguages("tr", "en-US")
        typeShifted("İn")
        assertEquals("İn", text)
        press(' ')
        assertEquals("İn ", text)

        reset()
        typeTwoLanguages("tr", "en-US")
        sentenceLocale = english
        typeShifted("İn")
        assertEquals("In", text)
        press(' ')
        assertEquals("In ", text)
    }

    @Test fun `a single i waits for the space, then is the English I`() {
        typeTwoLanguages("tr", "en-US")
        typeShifted("İ")
        assertEquals("İ", text) // Turkish words start like this too
        press(' ')
        assertEquals("I ", text)
        assertEquals("", composingText)
    }

    @Test fun `backspace after the space puts the key's own capital back`() {
        typeTwoLanguages("tr", "en-US")
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        typeShifted("İ")
        press(' ')
        assertEquals("I ", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("İ", text)
    }

    @Test fun `a word another language's dictionary can still complete counts for that language`() {
        typeTwoLanguages("tr", "en-US")
        typeShifted("İnt")
        assertEquals("İnt", text) // nobody knows it: the sentence is Turkish

        reset()
        typeTwoLanguages("tr", "en-US")
        val internet = SuggestedWordInfo("Internet", "", 100, SuggestedWordInfo.KIND_COMPLETION, LanguageOnly(english), 0, 0)
        val typed = SuggestedWordInfo("İnt", "", 100, SuggestedWordInfo.KIND_TYPED, Dictionary.DICTIONARY_USER_TYPED, 0, 0)
        typeShifted("İnt", suggestions = SuggestedWords(arrayListOf(typed, internet), null, typed, false, false, false, InputStyle.TYPING, 0))
        assertEquals("Int", text)
    }

    @Test fun `a capital typed with shift is the user's choice`() {
        typeTwoLanguages("tr", "en-US")
        typeShifted("İf", CapsMode.MANUAL)
        assertEquals("İf", text)
        press(' ')
        assertEquals("İf ", text)
    }

    @Test fun `the dotless key's capital is never changed`() {
        typeTwoLanguages("tr", "en-US")
        sentenceLocale = english
        typeShifted("If") // the ı key
        assertEquals("If", text)
        press('s')
        inputLogic.decideAutomaticCapitalWhileTyping(settingsValues, SuggestedWords.emptyInstance)
        assertEquals("Ifs", text)
    }

    @Test fun `a tapped suggestion keeps its own capital`() {
        typeTwoLanguages("tr", "en-US")
        sentenceLocale = english
        typeShifted("İ")
        assertEquals("I", text)
        pickContinuation("İste") // English is said to know it too
        functionalKeyPress(KeyCode.DELETE) // takes the tap's space away: the word is open again
        inputLogic.decideAutomaticCapitalWhileTyping(settingsValues, SuggestedWords.emptyInstance)
        assertEquals("İste", text)
        assertEquals("İste", composingText)
    }

    @Test fun `with one language the capital is the layout's`() {
        typeTurkish()
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
        wordsByLanguage = mapOf("en" to setOf("if"))
        typeShifted("İf")
        press(' ')
        assertEquals("İf ", text)
    }

    @Test fun `Turkish word on an English layout gets its dot`() {
        typeTwoLanguages("en-US", "tr")
        typeShifted("Iyi")
        assertEquals("İyi", text)
        assertEquals("İyi", composingText)
        press(' ')
        assertEquals("İyi ", text)

        reset()
        typeTwoLanguages("en-US", "tr")
        typeShifted("If")
        press(' ')
        assertEquals("If ", text)
    }

    @Test fun `the first letter changes without disturbing the rest of the word`() {
        typeTwoLanguages("tr", "en-US")
        setText("ok. ")
        typeShifted("İf")
        assertEquals("ok. If", text)
        assertEquals("If", composingText)
        assertEquals(true, composer.wasAutoCapitalized())
        assertEquals(false, composer.isResumed)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("ok. I", text)
    }

    // ------- Eklemeli: apps that take the mark off the word being typed ---------

    // Some text fields (search bars that rewrite their own text) remove the composing region and
    // report it with an unchanged cursor. The keyboard marks the word again 100 ms later; a held
    // backspace repeats every 50 ms, so the next key comes first. Here the report is delivered
    // and the delayed message is left waiting until after the next key.
    private fun appDropsComposingRegion() {
        composingStart = -1
        composingEnd = -1
        latinIME.onUpdateSelection(selectionStart, selectionEnd, selectionStart, selectionEnd, -1, -1)
    }

    @Test fun `a letter right after the app dropped the composing region does not write the word twice`() {
        chainInput("mur")
        appDropsComposingRegion()
        press('a')
        press('t')
        assertEquals("murat", text)
    }

    @Test fun `held backspace after the app dropped the composing region does not write the word twice`() {
        setText("yapıyorum ")
        functionalKeyPress(KeyCode.DELETE) // removes the space and opens the word again
        assertEquals("yapıyorum", composingText)
        appDropsComposingRegion()
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("yapıyoru", text)
        functionalKeyPress(KeyCode.DELETE)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("yapıyo", text)
    }

    @Test fun `backspace while typing after the app dropped the composing region does not write the word twice`() {
        chainInput("murat")
        appDropsComposingRegion()
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("mura", text)
    }

    // The field takes the mark off again after every key, and its report may come later than
    // the next repeat of a held backspace. Once a field has shown that it does this, the
    // keyboard must stop marking words in it, or one late report writes the word twice.
    @Test fun `held backspace in a field that keeps dropping the composing region and reports late`() {
        setText("yapıyorumdur ")
        functionalKeyPress(KeyCode.DELETE) // removes the space and opens the word again
        assertEquals("yapıyorumdur", composingText)
        appDropsComposingRegion() // the first report arrives before the key starts repeating
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("yapıyorumdu", text)
        // the field drops the mark again; this time the next repeat comes before its report
        composingStart = -1
        composingEnd = -1
        latinIME.onEvent(Event.createSoftwareKeypressEvent(Event.NOT_A_CODE_POINT, KeyCode.DELETE, 0,
            Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false))
        handleMessages()
        assertEquals("yapıyorumd", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("yapıyorum", text)
    }

    // Every tap gets its space (design 7.19), so a held backspace after a tap is an everyday
    // case in such a field too: the space goes, the word is not marked again, the rest deletes.
    @Test fun `held backspace after a tap in a field that drops the composing region deletes cleanly`() {
        setText("ben ")
        functionalKeyPress(KeyCode.DELETE)
        appDropsComposingRegion() // the field has shown that it takes the mark off
        press(' ')
        chainInput("gel") // a newly typed word is marked as always
        pickContinuation("geliyor")
        assertEquals("ben geliyor ", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("ben geliyor", text)
        assertEquals("", composingText) // not marked again in this field
        assertEquals(false, composer.isKeptOpenAfterTap)
        repeat(3) { functionalKeyPress(KeyCode.DELETE) }
        assertEquals("ben geli", text)
    }

    @Test fun `a new field marks words again`() {
        setText("yapıyorum ")
        functionalKeyPress(KeyCode.DELETE)
        appDropsComposingRegion()
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("", composingText) // not marked again in this field
        setText("geliyor ") // another field
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("geliyor", composingText)
    }

    // ------- Eklemeli: a held backspace over words that are not open (docs/wp19-notes.md, "Changed in 0.14.1") ---------

    // One repeat of a held backspace. Only what the keyboard does at once is done; its delayed
    // steps wait, as they do between two repeats 50 ms apart. A field that answers late has
    // caught up before the next repeat.
    private fun backspaceRepeats() {
        latinIME.onEvent(Event.createSoftwareKeypressEvent(Event.NOT_A_CODE_POINT, KeyCode.DELETE, 0,
            Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, true))
        handleImmediateMessages()
        ShadowInputMethodService.catchUp()
    }

    private fun handleImmediateMessages() {
        while (messages.isNotEmpty()) {
            latinIME.mHandler.handleMessage(messages.first())
            messages.removeAt(0)
        }
    }

    // A delayed step of the keyboard comes due; a newer one of its kind replaces the older ones.
    private fun delayedStepComesDue(what: Int) {
        val due = delayedMessages.filter { it.what == what }
        delayedMessages.removeAll(due)
        due.lastOrNull()?.let { latinIME.mHandler.handleMessage(it) }
        handleImmediateMessages()
    }
    private val theBarIsUpdated = 2 // MSG_UPDATE_SUGGESTION_STRIP
    private val theWordAtTheCursorIsMarked = 4 // MSG_RESUME_SUGGESTIONS

    // ------- Eklemeli: the bar without the wait (design 7.32) ---------

    // The field reports the cursor where its text has it now.
    private fun theFieldReports(cursorBefore: Int = selectionStart - 1) =
        latinIME.onUpdateSelection(cursorBefore, cursorBefore, selectionStart, selectionEnd, composingStart, composingEnd)

    // A refresh of the bar that runs as soon as the keyboard is free, not after the wait.
    private fun theBarIsDueAtOnce() = messages.any { it.what == theBarIsUpdated }

    @Test fun `the bar is refreshed as soon as the field has reported the key`() {
        reset()
        lastBarWait = null
        chainInput("ya")
        assertEquals(100L, lastBarWait) // the latest moment, as before 0.23.1
        assertEquals(false, theBarIsDueAtOnce())
        theFieldReports()
        assertEquals(true, theBarIsDueAtOnce())
        handleImmediateMessages()
        theFieldReports() // a second report of the same key brings no second bar
        assertEquals(false, theBarIsDueAtOnce())
    }

    @Test fun `a report that is behind the keys does not bring the bar`() {
        reset()
        chainInput("ya")
        latinIME.onUpdateSelection(0, 0, 1, 1, 0, 1) // the first letter's report, after the second letter
        assertEquals(false, theBarIsDueAtOnce())
    }

    @Test fun `a held backspace keeps the wait of the bar`() {
        reset()
        chainInput("yapacak")
        backspaceRepeats()
        theFieldReports(cursorBefore = 7)
        assertEquals(false, theBarIsDueAtOnce())
    }

    @Test fun `a single backspace keeps the wait of the bar`() {
        reset()
        chainInput("yapacak")
        functionalKeyPress(KeyCode.DELETE)
        theFieldReports(cursorBefore = 7)
        assertEquals(false, theBarIsDueAtOnce())
    }

    @Test fun `with the setting off the bar waits as before`() {
        reset()
        latinIME.prefs().edit { putBoolean(Settings.PREF_BAR_WITHOUT_WAIT, false) }
        chainInput("ya")
        theFieldReports()
        assertEquals(false, theBarIsDueAtOnce())
    }

    // The field's report of a lost mark closes the word (0.3.1). The bar is refreshed after that
    // report, never before it: a refresh that still saw the word open could write it again into
    // a field that holds no mark.
    @Test fun `in a field that takes the mark off the bar is refreshed after the word is closed`() {
        reset()
        chainInput("mur")
        appDropsComposingRegion()
        assertEquals(true, theBarIsDueAtOnce())
        assertEquals(false, composer.isComposingWord)
        handleImmediateMessages()
        press('a')
        press('t')
        assertEquals("murat", text)
    }

    // Firefox's address bar answers with the text from before a deletion for a moment. A single
    // backspace in a typed word asks the field nothing; the bar's refresh does, so it waits.
    @Test fun `after a single backspace in a field that answers late the bar waits until the field has caught up`() {
        reset()
        chainInput("geliyor")
        ShadowInputMethodService.answersLate = true
        latinIME.onEvent(Event.createSoftwareKeypressEvent(Event.NOT_A_CODE_POINT, KeyCode.DELETE, 0,
            Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false))
        handleImmediateMessages()
        theFieldReports(cursorBefore = 7) // it reports the deletion while it still answers with the old text
        assertEquals(false, theBarIsDueAtOnce())
        ShadowInputMethodService.catchUp()
        delayedStepComesDue(theBarIsUpdated)
        press('r')
        assertEquals("geliyor", text)
    }

    // Firefox's address bar on the emulator, in the order of its log: the keyboard deleted a
    // letter, asked for the word at the cursor, got the one from before the deletion and marked
    // that; the bar's update then read the right text and emptied the keyboard's copy of the
    // marked word; the next repeat counted the whole word as new, the mark was asked for behind
    // the end of the text, the field took it off, and the repeat after that wrote the word again.
    @Test fun `a held backspace in a field that answers late does not write the word again`() {
        setText("geliyorlar ")
        ShadowInputMethodService.answersLate = true
        backspaceRepeats() // takes the space
        latinIME.onUpdateSelection(11, 11, 10, 10, composingStart, composingEnd) // the field reports it
        handleImmediateMessages()
        assertEquals("geliyorlar", text)
        backspaceRepeats()
        assertEquals("geliyorla", text)
        delayedStepComesDue(theBarIsUpdated)
        backspaceRepeats()
        assertEquals("geliyorl", text)
        delayedStepComesDue(theWordAtTheCursorIsMarked)
        backspaceRepeats()
        assertEquals("geliyor", text)
        backspaceRepeats()
        assertEquals("geliyo", text)
        handleMessages()
        checkConnectionConsistency()
    }

    @Test fun `a held backspace marks no word until the hold is over`() {
        setText("ben geliyorlar ")
        repeat(3) {
            backspaceRepeats()
            assertEquals("", composingText)
        }
        assertEquals("ben geliyorl", text)
        delayedStepComesDue(theWordAtTheCursorIsMarked)
        assertEquals("geliyorl", composingText)
        handleMessages()
        checkConnectionConsistency()
    }

    @Test fun `a held backspace goes through the words before without marking them`() {
        setText("ben ")
        chainInput("gel")
        repeat(6) { backspaceRepeats() }
        assertEquals("b", text)
        assertEquals("", composingText)
        handleMessages()
        assertEquals("b", composingText)
        checkConnectionConsistency()
    }

    @Test fun `a held backspace shortens a word that is being typed as before`() {
        chainInput("geliyorum")
        repeat(3) { backspaceRepeats() }
        assertEquals("geliyo", text)
        assertEquals("geliyo", composingText)
        assertEquals(false, composer.isResumed)
        handleMessages()
        checkConnectionConsistency()
    }

    // A hold so short that it only takes the space of a tap is the single backspace of design 7.19.
    @Test fun `one repeat of the backspace after a tap opens the tapped form like a single backspace`() {
        chainInput("gel")
        pickContinuation("geliyor")
        assertEquals("geliyor ", text)
        backspaceRepeats()
        assertEquals("geliyor", text)
        delayedStepComesDue(theWordAtTheCursorIsMarked)
        assertEquals("geliyor", composingText)
        assertEquals(true, composer.isKeptOpenAfterTap)
        handleMessages()
        checkConnectionConsistency()
    }

    // ------- helper functions ---------

    // should be called before every test, so the same state is guaranteed
    // ------- Eklemeli: the recording mode ---------

    private val recordedLines: MutableList<String> = java.util.Collections.synchronizedList(mutableListOf())
    private var recordingMarkOnScreen = true

    /** Switches recording on in the field as it is now. A field opened afterwards by the test helpers counts as another app. */
    private fun startRecording() {
        Recording.startForTest(recordedLines, { 0 }, { recordingMarkOnScreen }, timer = false)
        latinIME.prefs().edit { putBoolean(Recording.PREF_MODE, true) }
        Recording.toggle(EditorInfo().apply { packageName = "com.example.chat"; inputType = InputType.TYPE_CLASS_TEXT })
        recordedLines.clear() // the session line
    }

    private fun recorded(): List<JsonObject> = recordedLines.toList().map { Json.parseToJsonElement(it).jsonObject }
    private fun recorded(kind: String) = recorded().filter { it.string("e") == kind }
    private fun kinds() = recorded().map { it.string("e") }
    private fun JsonObject.string(name: String) = this[name]!!.jsonPrimitive.content

    private fun heldDelete() {
        latinIME.onEvent(Event.createSoftwareKeypressEvent(Event.NOT_A_CODE_POINT, KeyCode.DELETE, 0,
            Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, true))
        handleMessages()
        checkConnectionConsistency()
    }

    @Test fun `typed letters are recorded with their touch points`() {
        typeTurkishWithTouchPoints()
        startRecording()
        tap('y', 588 to 70)
        val keys = recorded("key")
        assertEquals(1, keys.size)
        assertEquals(listOf("y", "588", "70", "false", "false"), listOf("out", "x", "y", "repeat", "popup").map { keys[0].string(it) })
    }

    @Test fun `a fix at the space and taking it back are recorded`() {
        typeTurkishWithTouchPoints()
        startRecording()
        typeTapped("yaoacak", 2 to 'p')
        press(' ')
        assertEquals("yapacak ", text)
        val word = recorded("word").single()
        assertEquals(listOf("yaoacak", "yapacak", "engine", " "), listOf("typed", "written", "by", "sep").map { word.string(it) })
        val engine = recorded("engine").last()
        assertEquals(listOf("yaoacak", "yapacak", "true"), listOf("typed", "fix", "mayWrite").map { engine.string(it) })
        assertEquals("yapacak", engine["fixes"]!!.jsonArray.first().jsonObject.string("w"))

        functionalKeyPress(KeyCode.DELETE)
        assertEquals("yaoacak", text)
        assertEquals(listOf("backspace", "undo"), kinds().takeLast(2))
        assertEquals("yapacak ", recorded("backspace").single().string("deleted"))
        val undo = recorded("undo").single()
        assertEquals(listOf("fix", "yaoacak"), listOf("what", "back").map { undo.string(it) })
        // the order of a whole word: its keys, the engine's answer, the space, the word, what was
        // learned from it; taking the fix back first takes back what was learned
        assertEquals(listOf("key", "engine", "key", "word", "table", "table", "backspace", "undo"), kinds().takeLast(8))
        assertEquals(listOf("learn" to "yapacak", "unlearn" to "yapacak"), recorded("table").map { it.string("what") to it.string("w") })
    }

    @Test fun `a restore and taking it back are recorded`() {
        typePlainTurkish()
        startRecording()
        assertEquals("yaptım ", typePlain("yaptim"))
        val engine = recorded("engine").last()
        assertEquals(listOf("yaptim", "yaptım", "true", "true", "false"), listOf("typed", "fix", "mayWrite", "restore", "forStart").map { engine.string(it) })
        assertEquals(listOf("RESTORED"), engine["changes"]!!.jsonArray.map { it.jsonPrimitive.content })
        assertEquals(listOf("yaptim", "yaptım", "engine"), listOf("typed", "written", "by").map { recorded("word").single().string(it) })

        functionalKeyPress(KeyCode.DELETE)
        assertEquals("yaptim", text)
        // the word is left alone before what was learned from the restored word is taken back
        assertEquals(
            listOf("learn" to "yaptım", "leaveAlone" to "yaptim", "unlearn" to "yaptım"),
            recorded("table").map { it.string("what") to it.string("w") },
        )
    }

    @Test fun `a fix that is no restore is recorded as none`() {
        typePlainTurkish()
        startRecording()
        assertEquals("yaptım ", typePlain("yaptom", 4 to 'i')) // a wrong key beside plain letters
        val wrongKey = recorded("engine").last()
        assertEquals(listOf("yaptom", "yaptım", "true", "false"), listOf("typed", "fix", "mayWrite", "restore").map { wrongKey.string(it) })
        assertEquals("oldu ", typePlain("oldu")) // two readings: the other is offered, nothing is written
        val offered = recorded("engine").last()
        assertEquals(listOf("oldu", "false", "false", "öldü"), listOf("typed", "mayWrite", "restore", "offer").map { offered.string(it) })
        assertEquals(JsonNull, offered["fix"])
    }

    /**
     * The made-up recording of 0.9.0 that the bench on the PC replays (`MadeUpReplay` in
     * `suffix-engine/cli`): a session on a US layout, typed here and written by the recorder. The
     * test service shows no keyboard, so the keyboard's line is made here from the keys typed on,
     * with what the bridge says about them; the bar is handed to the recorder as `LatinIME` does.
     */
    @Test fun `the made-up recording for the bench is what the keyboard writes`() {
        val resources = java.io.File("../suffix-engine/cli/src/test/resources")
        val words = java.io.File(resources, "made-up-words-0.9.tsv").readLines().filter { it.isNotEmpty() }.map { line ->
            val (key, surface, count) = line.split('\t')
            PackEntry(key.substringBefore('|'), key.split('|').drop(1), surface, count.toLong())
        }
        typePlainTurkish(withEnglish = true)
        wordsByLanguage = mapOf("en" to setOf("gun", "super"))
        SuffixChain.setEngineForTest(SuffixEngine(LanguagePack.of("tr", words, null, TestPack.plainLetters), EngineOptions(slots = 6)))
        SuffixChain.setPictureForTest(UsKeys.picture)
        var clock = 0L
        Recording.startForTest(recordedLines, { clock.also { clock += 40 } }, { true }, timer = false)
        latinIME.prefs().edit { putBoolean(Recording.PREF_MODE, true) }
        markSpaceOff() // as a recording of that version says, unless the switch was set
        Recording.toggle(EditorInfo().apply { packageName = "com.example.chat"; inputType = InputType.TYPE_CLASS_TEXT })
        barIsRecorded = true

        typePlain("super") // a word of English where no sentence is known: stays, "süper" is offered
        typePlain("gun") // also one, but the Turkish word is counted 10,000 times or more
        typePlain("yaptim")
        functionalKeyPress(KeyCode.DELETE) // the restore is taken back ...
        press(' ')
        typePlain("yapacagim")
        typePlain("oldu") // two readings, neither three times the other
        typePlain("gub", 2 to 'n') // a wrong key beside a plain letter
        typePlain("yaptim") // ... and not made again
        assertEquals("super gün yaptim yapacağım oldu gün yaptim ", text)
        Recording.stop(StopReason.KEY)

        val (lacks, ownLanguage) = SuffixChain.keyboardForRecording(Keyboard(KeyboardParams().apply {
            GRID_HEIGHT = 1
            GRID_WIDTH = 1
            mId = KeyboardLayoutSet.getFakeKeyboardId(KeyboardElement.ALPHABET)
        }))
        assertEquals("c:ç g:ğ i:ı o:ö s:ş u:ü" to true, lacks to ownLanguage)
        val keyboard = RecordingLines.keyboard(
            0, "alphabet", 1080, 495, 1,
            UsKeys.keys.map { KeyRect(it.code, it.code.toChar().toString(), it.centreX - 54, it.centreY - 82, 108, 164) }, lacks, ownLanguage,
        )
        // 0.9.0 did not say whether a fix is a name (since 0.11.0): its lines end with "restore".
        val written = recordedLines.toList().map(::withoutFieldsOf015).map { withoutFieldsOf012(withoutFieldsOf014(it)).replace(""","name":false}""", "}") }.toMutableList().also { it.add(1, keyboard) }
        // What differs from run to run or from version to version is made up as well.
        written[0] = withTheShareBefore013(written[0]).replace(Regex(""""at":"[^"]*","version":"[^"]*","versionCode":\d+"""), """"at":"2026-03-09T20:15:00","version":"0.9.0-recording","versionCode":14""")
        java.io.File("build/made-up-recording-0.9.txt").writeText(written.joinToString("\n", postfix = "\n"))
        assertEquals(java.io.File(resources, "made-up-recording-0.9.txt").readLines().filter { it.isNotEmpty() }, written)
    }

    /**
     * The made-up recording of 0.11.0 that the bench on the PC replays (`MadeUpReplay` in
     * `suffix-engine/cli`): a session on the Turkish keys with English added, typed here with the
     * pack of [TestPack.engineForNames] and written by the recorder. The bench reads the same pack
     * from `made-up-pack-0.11.txt`, which must be that pack's text. The keyboard's line is made
     * here, as for the recording of 0.9.0.
     */
    @Test fun `the made-up recording of names for the bench is what the keyboard writes`() {
        val resources = java.io.File("../suffix-engine/cli/src/test/resources")
        java.io.File("build/made-up-pack-0.11.txt").writeText(TestPack.namesPackText())
        assertEquals(java.io.File(resources, "made-up-pack-0.11.txt").readText(), TestPack.namesPackText())
        typeNamesBeside("en", "bill") // a common word of English in small letters: its name is offered, not written
        var clock = 0L
        Recording.startForTest(recordedLines, { clock.also { clock += 40 } }, { true }, timer = false)
        latinIME.prefs().edit { putBoolean(Recording.PREF_MODE, true) }
        markSpaceOff() // as a recording of that version says, unless the switch was set
        Recording.toggle(EditorInfo().apply { packageName = "com.example.chat"; inputType = InputType.TYPE_CLASS_TEXT })
        barIsRecorded = true

        typePlain("ankaraya") // a name with its suffix, typed in one piece
        typePlain("ankara") // a name alone: the capital
        typePlain("ahmetler") // a plural takes no mark
        typePlain("ankara'ya") // the mark was typed: the capital
        typePlain("billi") // held back by the word of English
        typePlain("istanbulda")
        functionalKeyPress(KeyCode.DELETE) // the name is taken back ...
        press(' ')
        typePlain("yaoacak", 2 to 'p') // an ordinary word with a wrong key
        typePlain("istanbulda") // ... and not written again
        assertEquals("Ankara'ya Ankara Ahmetler Ankara'ya billi istanbulda yapacak istanbulda ", text)
        Recording.stop(StopReason.KEY)

        val (lacks, ownLanguage) = SuffixChain.keyboardForRecording(Keyboard(KeyboardParams().apply {
            GRID_HEIGHT = 1
            GRID_WIDTH = 1
            mId = KeyboardLayoutSet.getFakeKeyboardId(KeyboardElement.ALPHABET)
        }))
        assertEquals("" to true, lacks to ownLanguage)
        val keyboard = RecordingLines.keyboard(
            0, "alphabet", 1080, 495, 1,
            TurkishKeys.keys.map { KeyRect(it.code, it.code.toChar().toString(), it.centreX - 45, it.centreY - 82, 90, 164) }, lacks, ownLanguage,
        )
        // 0.11.0 did not say which words the strip shows, nor where the typed word stands (since 0.12.0).
        val written = recordedLines.toList().map(::withoutFieldsOf015).map { withoutFieldsOf012(withoutFieldsOf014(it)) }.toMutableList().also { it.add(1, keyboard) }
        // What differs from run to run or from version to version is made up as well.
        written[0] = withTheShareBefore013(written[0]).replace(Regex(""""at":"[^"]*","version":"[^"]*","versionCode":\d+"""), """"at":"2026-05-11T20:15:00","version":"0.11.0-recording","versionCode":17""")
        java.io.File("build/made-up-recording-0.11.txt").writeText(written.joinToString("\n", postfix = "\n"))
        assertEquals(java.io.File(resources, "made-up-recording-0.11.txt").readLines().filter { it.isNotEmpty() }, written)
    }

    /** A session line as a recorder before 0.13.0 wrote it: a tap got its space from an end share of 50%, since then every tap gets it. */
    private fun withTheShareBefore013(line: String) = line.replace(""""autoSpaceShare":0,""", """"autoSpaceShare":50,""")

    /** A line as a recorder before 0.15.0 wrote it: a `bar` line without the language the bar went by. */
    private fun withoutFieldsOf015(line: String) = withoutFieldsOf016(line).replace(Regex(""","lang":"[a-z]*"}$"""), "}")

    /** A line as a recorder before 0.16.0 wrote it: a `word` line without the language the sentence was read as and the languages' numbers. */
    private fun withoutFieldsOf016(line: String) = withoutFieldsOf017(line).replace(Regex(""","lang":"[A-Za-z-]*","numbers":"[^"]*"}$"""), "}")

    /** A line as a recorder before 0.17.0 wrote it: a `session` line without how it was started, a `field` line without the box's `imeOptions` (design 7.23). */
    private fun withoutFieldsOf017(line: String) = when {
        line.startsWith("""{"e":"session"""") -> line.replace(Regex(""","start":"[a-z]*""""), "")
        line.startsWith("""{"e":"field"""") -> line.replace(Regex(""","imeOptions":-?\d+"""), "")
        else -> line
    }

    /** A line as a recorder before 0.14.0 wrote it: an `engine` line without the suggestion the rule looked at, which none of the older sessions has. */
    private fun withoutFieldsOf014(line: String) = line.replace(""","suggestion":null}""", "}")

    /** A line as a recorder before 0.12.0 wrote it: without the entries the strip shows and without the typed word's place. */
    private fun withoutFieldsOf012(line: String) = line.replace(Regex(""","shown":\[[0-9,]*]"""), "").replace(""","typedWordShown":false""", "")

    /**
     * The made-up recording of 0.12.0 that the bench on the PC replays (`MadeUpReplay` in
     * `suffix-engine/cli`): a session on the Turkish keys with the number row and English added,
     * typed here with the pack of [TestPack.engineForNames] (the bench reads it from
     * `made-up-pack-0.11.txt`) and written by the recorder. A digit hit for a letter of an
     * English word, a digit with two readings, a listed word with a digit, a digit in a word of
     * the pack, a digit fix taken back and the word typed again, and an ordinary wrong key.
     */
    @Test fun `the made-up recording of digits for the bench is what the keyboard writes`() {
        val resources = java.io.File("../suffix-engine/cli/src/test/resources")
        typeDigitsBesideEnglish()
        SuffixChain.setEngineForTest(TestPack.engineForNames())
        SuffixChain.setPictureForTest(TurkishKeys.pictureWithNumberRow)
        var clock = 0L
        Recording.startForTest(recordedLines, { clock.also { clock += 40 } }, { true }, timer = false)
        latinIME.prefs().edit { putBoolean(Recording.PREF_MODE, true) }
        Recording.toggle(EditorInfo().apply { packageName = "com.example.chat"; inputType = InputType.TYPE_CLASS_TEXT })
        barIsRecorded = true

        fun slip(word: String, at: Int, meant: Char) {
            typeTapped(word, at to meant, low = setOf(at))
            press(' ')
        }
        slip("toge4her", 4, 't') // a word of English
        "ca".forEach { tap(it, keys.centre(it)) } // "cat" or "car": touched half way between the two, and the lists count them alike
        tap('4', TurkishKeys.lowAt('4', (TurkishKeys.centre('r').first + TurkishKeys.centre('t').first) / 2, depth = 0.52))
        handBarOver()
        press(' ')
        slip("mp3", 2, 'e') // a word a list has with its digit
        slip("geli5or", 4, 'y') // a word of the pack, as since 0.8.0
        slip("toge4her", 4, 't')
        functionalKeyPress(KeyCode.DELETE) // the fix is taken back ...
        press(' ')
        slip("toge4her", 4, 't') // ... and not made again
        typeTapped("yaoacak", 2 to 'p') // an ordinary word with a wrong key
        press(' ')
        assertEquals("together ca4 mp3 geliyor toge4her toge4her yapacak ", text)
        Recording.stop(StopReason.KEY)

        val (lacks, ownLanguage) = SuffixChain.keyboardForRecording(Keyboard(KeyboardParams().apply {
            GRID_HEIGHT = 1
            GRID_WIDTH = 1
            mId = KeyboardLayoutSet.getFakeKeyboardId(KeyboardElement.ALPHABET)
        }))
        assertEquals("" to true, lacks to ownLanguage)
        val keyboard = RecordingLines.keyboard(
            0, "alphabet", 1080, 660, 1,
            TurkishKeys.numberRow.map { KeyRect(it.code, it.code.toChar().toString(), it.centreX - 54, it.centreY - 82, 108, 164) } +
                TurkishKeys.keys.map { KeyRect(it.code, it.code.toChar().toString(), it.centreX - 45, it.centreY - 82, 90, 164) },
            lacks, ownLanguage,
        )
        // 0.12.0 did not name the suggestion the rule of 0.14.0 looked at.
        val written = recordedLines.toList().map(::withoutFieldsOf015).map { withoutFieldsOf014(it) }.toMutableList().also { it.add(1, keyboard) }
        // What differs from run to run or from version to version is made up as well.
        written[0] = withTheShareBefore013(written[0]).replace(Regex(""""at":"[^"]*","version":"[^"]*","versionCode":\d+"""), """"at":"2026-06-08T20:15:00","version":"0.12.0-recording","versionCode":20""")
        java.io.File("build/made-up-recording-0.12.txt").writeText(written.joinToString("\n", postfix = "\n"))
        assertEquals(java.io.File(resources, "made-up-recording-0.12.txt").readLines().filter { it.isNotEmpty() }, written)
    }

    /**
     * The made-up recording of 0.14.0 that the bench on the PC replays (`MadeUpReplay` in
     * `suffix-engine/cli`): a session on the Turkish keys with the number row and English added, in
     * a sentence the bar takes for English, typed here with the pack of [TestPack.engineForNames]
     * and written by the recorder. Letters that are no word become the first suggestion; the same
     * letters touched in the middle of their keys stay; a word with a digit and a second mistake
     * is fixed, taken back and, typed again, left alone.
     */
    @Test fun `the made-up recording of the first suggestion for the bench is what the keyboard writes`() {
        val resources = java.io.File("../suffix-engine/cli/src/test/resources")
        typeEnglishWithSuggestions()
        SuffixChain.setEngineForTest(TestPack.engineForNames())
        SuffixChain.setPictureForTest(TurkishKeys.pictureWithNumberRow)
        var clock = 0L
        Recording.startForTest(recordedLines, { clock.also { clock += 40 } }, { true }, timer = false)
        latinIME.prefs().edit { putBoolean(Recording.PREF_MODE, true) }
        Recording.toggle(EditorInfo().apply { packageName = "com.example.chat"; inputType = InputType.TYPE_CLASS_TEXT })
        barIsRecorded = true

        typeToday()
        typeWjstTowardsWhat() // the rule writes the first suggestion
        press(' ')
        typeTapped("wjst") // the touches do not speak for it
        press(' ')
        fun slip() {
            typeTapped("toge4jer", 4 to 't', 5 to 'h', low = setOf(4))
            press(' ')
        }
        slip()
        functionalKeyPress(KeyCode.DELETE) // the word is taken back ...
        press(' ')
        slip() // ... and its letters are left alone
        assertEquals("today what wjst toge4jer toge4jer ", text)
        Recording.stop(StopReason.KEY)

        val (lacks, ownLanguage) = SuffixChain.keyboardForRecording(Keyboard(KeyboardParams().apply {
            GRID_HEIGHT = 1
            GRID_WIDTH = 1
            mId = KeyboardLayoutSet.getFakeKeyboardId(KeyboardElement.ALPHABET)
        }))
        val keyboard = RecordingLines.keyboard(
            0, "alphabet", 1080, 660, 1,
            TurkishKeys.numberRow.map { KeyRect(it.code, it.code.toChar().toString(), it.centreX - 54, it.centreY - 82, 108, 164) } +
                TurkishKeys.keys.map { KeyRect(it.code, it.code.toChar().toString(), it.centreX - 45, it.centreY - 82, 90, 164) },
            lacks, ownLanguage,
        )
        val written = recordedLines.toList().map(::withoutFieldsOf015).toMutableList().also { it.add(1, keyboard) }
        // the rule's word, with what the rule knew of it; the same letters in the middle of their keys are looked at and left
        val engine = written.filter { it.startsWith("""{"e":"engine"""") && """"typed":"wjst"""" in it }
        assertEquals(listOf(true, false), engine.map { """"suggestion":{"w":"what",""" in it && """"count":190,"writes":true}""" in it })
        assertEquals(listOf(false, true), engine.map { """"suggestion":{"w":"what",""" in it && """"count":190,"writes":false}""" in it })
        // today, the rule's word, the letters left for their touches, the rule's word, the letters that came back, the same letters left alone
        assertEquals(listOf("typed", "suggestion", "typed", "suggestion", "typed", "typed"),
            written.filter { it.startsWith("""{"e":"word"""") }.map { Regex(""""by":"([a-z]+)"""").find(it)!!.groupValues[1] })
        // What differs from run to run or from version to version is made up as well.
        written[0] = written[0].replace(Regex(""""at":"[^"]*","version":"[^"]*","versionCode":\d+"""), """"at":"2026-07-06T20:15:00","version":"0.14.0-recording","versionCode":24""")
        java.io.File("build/made-up-recording-0.14.txt").writeText(written.joinToString("\n", postfix = "\n"))
        assertEquals(java.io.File(resources, "made-up-recording-0.14.txt").readLines().filter { it.isNotEmpty() }, written)
    }

    @Test fun `a tapped form with its automatic space, and the space deleted, are recorded`() {
        typeTurkish()
        chainInput("yap")
        startRecording()
        pickContinuation("yapacak")
        assertEquals("yapacak ", text)
        val pick = recorded("pick").single()
        assertEquals(listOf("yapacak", "continuation", "true", "true"), listOf("w", "kind", "open", "autoSpace").map { pick.string(it) })

        functionalKeyPress(KeyCode.DELETE)
        assertEquals(listOf("backspace", "undo"), kinds().takeLast(2))
        assertEquals(" ", recorded("backspace").single().string("deleted"))
        val undo = recorded("undo").single()
        assertEquals(listOf("autospace", "yapacak"), listOf("what", "back").map { undo.string(it) })

        press('l')
        val table = recorded("table").single { it.string("what") == "spaceWrong" }
        assertEquals(listOf("spaceWrong", "yapacak"), listOf("what", "w").map { table.string(it) })
    }

    @Test fun `a tapped form below the share is recorded with its automatic space`() {
        typeTurkish()
        chainInput("gel")
        startRecording()
        pickContinuation("geliyor")
        val pick = recorded("pick").single()
        assertEquals(listOf("geliyor", "true", "true"), listOf("w", "open", "autoSpace").map { pick.string(it) })
    }

    @Test fun `HeliBoard's own tapped suggestion is recorded as a pick and a word`() {
        chainInput("hel")
        startRecording()
        latinIME.pickSuggestionManually(SuggestedWordInfo("hello", "", 0, SuggestedWordInfo.KIND_CORRECTION, dict, 0, 0))
        handleMessages()
        val pick = recorded("pick").single()
        assertEquals(listOf("hello", "heliboard", "false", "false"), listOf("w", "kind", "open", "autoSpace").map { pick.string(it) })
        val word = recorded("word").single()
        assertEquals(listOf("hel", "hello", "pick"), listOf("typed", "written", "by").map { word.string(it) })
    }

    @Test fun `a held backspace is recorded as repeats`() {
        startRecording()
        chainInput("yapacak") // since 0.17.0 only what was typed in the recording is shown in letters (design 7.23)
        recordedLines.clear()
        functionalKeyPress(KeyCode.DELETE)
        heldDelete()
        heldDelete()
        assertEquals("yapa", text)
        val backspaces = recorded("backspace")
        assertEquals(listOf("k", "a", "c"), backspaces.map { it.string("deleted") })
        assertEquals(listOf("false", "true", "true"), backspaces.map { it.string("repeat") })
        assertEquals(listOf("letter", "letter", "letter"), backspaces.map { it.string("what") })
        assertTrue(recorded("key").isEmpty())
    }

    @Test fun `a cursor move is recorded with the text around it`() {
        startRecording()
        chainInput("yap gel") // since 0.17.0 only what was typed in the recording is shown in letters (design 7.23)
        setCursorPosition(3)
        val cursor = recorded("cursor").single()
        assertEquals(listOf("7", "3", "3", "yap", " gel"), listOf("from", "to", "selEnd", "before", "after").map { cursor.string(it) })
    }

    // since 0.17.0 (design 7.23): what stood in the box before the recording is not readable in the file
    @Test fun `text that was not typed in the recording is dots around the cursor and in what a backspace deletes`() {
        setText("gizli yazı")
        startRecording()
        setCursorPosition(5)
        val cursor = recorded("cursor").single()
        assertEquals(listOf("10", "5", "•••••", " ••••"), listOf("from", "to", "before", "after").map { cursor.string(it) })
        functionalKeyPress(KeyCode.DELETE)
        heldDelete()
        assertEquals("giz yazı", text)
        assertEquals(listOf("•", "•"), recorded("backspace").map { it.string("deleted") })
        chainInput("li")
        setCursorPosition(text.length)
        assertFalse(recordedLines.any { "gizli" in it || "yazı" in it || "giz" in it })
        assertEquals("••••• ••••", recorded("cursor").last().string("before"))
    }

    // Found by the review of 0.17.0: a tap on the ring reaches no code but the recorder, and the line
    // about the box was written after the first key, where the PC reader drops the word that is open.
    @Test fun `a recording started on the ring writes the line about its box before the first key`() {
        reset()
        startRecording() // by the key: the app is on the list
        Recording.toggle(EditorInfo().apply { packageName = "com.example.chat"; inputType = InputType.TYPE_CLASS_TEXT })
        assertTrue(Recording.wantsRing)
        recordedLines.clear()
        Recording.markTapped()
        chainInput("gel")
        val kinds = recorded().map { it.string("e") }.filter { it != "keyboard" }
        assertEquals(listOf("session", "field", "key"), kinds.take(3), kinds.toString())
        assertEquals("", recorded("field").single().string("before"))
    }

    // Seen on the emulator: the keyboard takes up the word the cursor rests on, also one that was
    // pasted or stood there before the recording, and its engine, bar and word lines named it.
    @Test fun `a word from before the recording that the keyboard takes up is in no line`() {
        setText("gizli yazı")
        startRecording()
        barIsRecorded = true
        setCursorPosition(5) // behind the first word
        setCursorPosition(10) // behind the last
        handleMessages()
        chainInput(" ") // a space behind it, as after a paste
        chainInput("geldim ")
        assertEquals("gizli yazı geldim ", text)
        assertFalse(recordedLines.any { "gizli" in it || "yazı" in it }, recordedLines.filter { "gizli" in it || "yazı" in it }.toString())
        assertEquals(listOf("geldim"), recorded("word").map { it.string("typed") })
        assertEquals(8, recorded("key").size) // the keys themselves are all there: a space, six letters, a space
    }

    @Test fun `typing does not count as a cursor move`() {
        startRecording()
        chainInput("yap gel ")
        assertTrue(recorded("cursor").isEmpty())
        assertEquals(8, recorded("key").size)
    }

    @Test fun `pasted text leaves only its length`() {
        val clipboard = latinIME.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("", "gizli şey"))
        startRecording()
        functionalKeyPress(KeyCode.CLIPBOARD_PASTE)
        assertEquals("gizli şey", text)
        val paste = recorded("other").single()
        assertEquals(listOf("paste", "9"), listOf("kind", "len").map { paste.string(it) })
        assertFalse(recordedLines.any { "gizli" in it })
    }

    @Test fun `a clipboard suggestion tapped while a word is open leaves only its length`() {
        startRecording()
        chainInput("yap")
        assertTrue(composer.isComposingWord)
        // what the bar's clipboard suggestion does when it is tapped (ClipboardHistoryManager)
        Recording.other("clipboard", 9, null)
        input("gizli şey")
        assertEquals("yapgizli şey", text)
        assertFalse(recordedLines.any { "gizli" in it }, recordedLines.joinToString("\n"))
        val clip = recorded("other").single()
        assertEquals(listOf("clipboard", "9"), listOf("kind", "len").map { clip.string(it) })
        val word = recorded("word").single()
        assertEquals(listOf("yap", "yap", ""), listOf("typed", "written", "sep").map { word.string(it) })
    }

    @Test fun `text written by one key keeps its text as the separator of an open word`() {
        startRecording()
        chainInput("yap")
        input(".com")
        assertEquals(".com", recorded("word").single().string("sep"))
    }

    @Test fun `text written by one key is recorded as text`() {
        startRecording()
        input(".com")
        val other = recorded("other").single()
        assertEquals(listOf("text", "4", ".com"), listOf("kind", "len", "w").map { other.string(it) })
    }

    @Test fun `a word learned from typing is recorded as a change of the table`() {
        typeTurkish()
        startRecording()
        chainInput("geliyorum ")
        chainInput("geliyorum ")
        assertTrue(recorded("table").any { it.string("what") == "learn" && it.string("w") == "geliyorum" })
    }

    @Test fun `nothing is recorded while paused`() {
        startRecording()
        recordingMarkOnScreen = false
        chainInput("yap ")
        functionalKeyPress(KeyCode.DELETE)
        assertTrue(recordedLines.isEmpty())
        recordingMarkOnScreen = true
        input('y')
        assertEquals(1, recorded("key").size)
    }

    @Test fun `off, typing writes nothing`() {
        Recording.startForTest(recordedLines, { 0 }, { true }, timer = false)
        chainInput("yap gel ")
        functionalKeyPress(KeyCode.DELETE)
        setCursorPosition(2)
        assertTrue(recordedLines.isEmpty())
    }

    // ---- package 10: a space next to a mark (design 7.15) -----------------------------------------

    private fun markSpaceOn() = latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, true) }
    // Eklemeli (design 7.18): the three switches are on where nobody touched them. A test that was written
    // for one of them off says so.
    private fun markSpaceOff() = latinIME.prefs().edit { putBoolean(Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION, false) }
    private fun moreCorrectionOff() = latinIME.prefs().edit { putBoolean(Settings.PREF_MORE_AUTO_CORRECTION, false) }
    private fun barOnlyWhereAsked() = latinIME.prefs().edit { putBoolean(Settings.PREF_ALWAYS_SHOW_SUGGESTIONS, false) }

    @Test fun `with the setting off every row is as before`() {
        for ((typed, held) in listOf(
            "hello,you" to "hello,you", "hello.you" to "hello.you", "hello ,you" to "hello ,you", "hello .you" to "hello .you",
            "hello..." to "hello...", "ne?!" to "ne?!", "(geldim.)" to "(geldim.)", "geldim.:)" to "geldim.:)", "3,5" to "3,5",
            "http://" to "http://", "tamam:)" to "tamam:)", "tamam,  " to "tamam,  ",
        )) {
            reset(); markSpaceOff()
            chainInput(typed)
            assertEquals(held, text, typed)
        }
        reset()
        pickSuggestion("hello")
        chainInput(",you")
        assertEquals("hello, you", text) // HeliBoard's remembered space after a tapped word, as before
    }

    @Test fun `a mark behind a typed word gets its space at once`() {
        for (mark in ".,!?;:") {
            reset(); markSpaceOn()
            chainInput("hello$mark")
            assertEquals("hello$mark ", text)
            assertEquals(SpaceState.AFTER_MARK, spaceState)
            chainInput("you")
            assertEquals("hello$mark you", text)
        }
    }

    @Test fun `a picked word and a mark get one space`() {
        markSpaceOn()
        pickSuggestion("hello")
        input(',')
        assertEquals("hello, ", text)
        chainInput("you")
        assertEquals("hello, you", text)
    }

    @Test fun `a mark behind a tapped form with its automatic space gets the space`() {
        markSpaceOn()
        chainInput("yap")
        pickContinuation("yapacak")
        assertEquals("yapacak ", text)
        input(',')
        assertEquals("yapacak, ", text)
        assertEquals(SpaceState.AFTER_MARK, spaceState) // the user typed no space: a backspace deletes it plainly
        chainInput("sonra")
        assertEquals("yapacak, sonra", text)
    }

    @Test fun `a slid word and a mark get one space`() {
        markSpaceOn()
        glideTypingInput("hello")
        input(',')
        chainInput("you")
        assertEquals("hello, you", text)
    }

    @Test fun `no space where one follows the cursor`() {
        markSpaceOn()
        setText("hello there"); setCursorPosition(5)
        input(',')
        assertEquals("hello, there", text)
        assertEquals("hello,", textBeforeCursor)
    }

    @Test fun `a space is written in front of a letter behind the cursor`() {
        markSpaceOn()
        setText("hellothere"); setCursorPosition(5)
        input(',')
        assertEquals("hello, there", text)
    }

    @Test fun `a mark behind a digit or a sign is left to HeliBoard`() {
        for ((typed, held) in listOf("3,5" to "3,5", "10.30" to "10.30", "(hello).you" to "(hello). you")) {
            reset(); markSpaceOn()
            chainInput(typed)
            assertEquals(held, text, typed)
        }
    }

    @Test fun `a mark takes the place of a typed space`() {
        for (mark in ".,!?") {
            reset(); markSpaceOn()
            chainInput("hello $mark")
            assertEquals("hello$mark ", text)
            assertEquals(SpaceState.SWAP_PUNCTUATION, spaceState)
            chainInput("you")
            assertEquals("hello$mark you", text)
        }
        reset(); markSpaceOn()
        setText("hello ")
        input('.')
        assertEquals("hello. ", text) // a space that stood there counts as typed
    }

    @Test fun `a colon or semicolon after a typed space stays behind it`() {
        for (typed in listOf("geldim :)", "geldim ;)")) {
            reset(); markSpaceOn()
            chainInput(typed)
            assertEquals(typed, text)
        }
        reset(); markSpaceOn()
        setText("hello  ") // two spaces: neither is taken
        input('.')
        assertEquals("hello  .", text)
    }

    // design 7.18: the mark's space is on from the start, so an address typed in a message must not
    // come out as ali@ornek.Com: no capital where no space will be written (the http row passed before
    // the fix too, its word is still being typed; it stays as a guard)
    @Test fun `no capital after a dot inside an address`() {
        for (typed in listOf("ali@ornek.", "http://ornek.")) {
            reset()
            setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
            chainInput(typed)
            assertEquals(typed, text)
            assertEquals(0, latinIME.mInputLogic.getCurrentAutoCapsState(settingsValues), typed)
            chainInput("com")
            assertEquals(typed + "com", text)
        }
    }

    @Test fun `the next word starts with a capital after a dot and not after a comma`() {
        markSpaceOn()
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
        chainInput("tamam.")
        assertEquals(TextUtils.CAP_MODE_SENTENCES, latinIME.mInputLogic.getCurrentAutoCapsState(settingsValues))
        reset(); markSpaceOn()
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
        chainInput("tamam,")
        assertEquals(0, latinIME.mInputLogic.getCurrentAutoCapsState(settingsValues))
    }

    private fun wordsOnTheBar() = latinIME.mInputLogic.mSuggestedWords.let { words -> (0 until words.size).map { words.getWord(it) } }

    @Test fun `the bar after a mark is the bar after a typed space`() {
        chainInput("hello, "); handleMessages() // setting off: the space is typed
        val afterTypedSpace = wordsOnTheBar()
        reset(); markSpaceOn()
        chainInput("hello,"); handleMessages()
        assertEquals(afterTypedSpace, wordsOnTheBar())
    }

    // ---- found by the review of package 10

    @Test fun `shift that takes the keyboard's space takes it from what a backspace puts back`() {
        markSpaceOn()
        latinIME.prefs().edit { putBoolean(Settings.PREF_SHIFT_REMOVES_AUTOSPACE, true) }
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        chainInput("ben hullo")
        autocorrectedBy("hello", "hullo", ',')
        assertEquals("ben hello, ", text)
        functionalKeyPress(KeyCode.SHIFT)
        assertEquals("ben hello,", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("ben hullo,", text)
    }

    @Test fun `shift that takes the keyboard's space is recorded as part of the word`() {
        markSpaceOn()
        latinIME.prefs().edit { putBoolean(Settings.PREF_SHIFT_REMOVES_AUTOSPACE, true) }
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        startRecording() // after the field is set: a new field is a new session
        chainInput("ben hullo")
        autocorrectedBy("hello", "hullo", ',')
        functionalKeyPress(KeyCode.SHIFT)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals(listOf("written", "taken"), recorded("space").map { it.string("what") })
        assertEquals("hello,", recorded("backspace").last().string("deleted"))
        assertEquals("word", recorded("backspace").last().string("what"))
    }

    // a word that is corrected by text put in whole (a key that writes several characters, the clipboard), then one backspace
    private fun correctedByTextThenBackspace(textPutIn: String) {
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        chainInput("hullo")
        val info = SuggestedWordInfo("hello", "", 0, 0, dict, 0, 0)
        val typedInfo = SuggestedWordInfo("hullo", "", 0, 0, dict, 0, 0)
        latinIME.mInputLogic.setSuggestedWords(SuggestedWords(ArrayList(listOf(typedInfo, info)), null, typedInfo, false, true, false, InputStyle.NONE, 0))
        latinIME.onTextInput(textPutIn)
        handleMessages()
        assertEquals("hello$textPutIn", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hullo$textPutIn", text)
    }

    @Test fun `with the setting off a space that came with text put in whole is not the keyboard's`() {
        latinIME.prefs().edit { putBoolean(Settings.PREF_SHIFT_REMOVES_AUTOSPACE, true) }
        correctedByTextThenBackspace("ok ")
        assertEquals(SpaceState.NONE, spaceState)
        functionalKeyPress(KeyCode.SHIFT)
        assertEquals("hullook ", text)
    }

    @Test fun `a space that came with text put in whole is not the keyboard's`() {
        correctedByTextThenBackspace("ok ")
        press(' ')
        val withTheSettingOff = text // HeliBoard's own rule for two spaces
        assertTrue(withTheSettingOff != "hullook ", withTheSettingOff)
        reset(); markSpaceOn()
        correctedByTextThenBackspace("ok ")
        press(' ')
        assertEquals(withTheSettingOff, text) // the typed space is not swallowed: the one before it was not the keyboard's
    }

    @Test fun `a field that takes no suggestions is left as before`() {
        // HeliBoard's remembered space needs a word that was being typed, and in such a field (user names,
        // file names, code) none is: 0.9.0 writes no space there, and a typed space stays where it is.
        // Since 0.11.2 that is a field where "Always show suggestions" was switched off (design 7.18).
        for (typed in listOf("ali.veli", "rapor.pdf", "a,b:c", "ali ,veli", "tamam.")) {
            reset(); markSpaceOn(); barOnlyWhereAsked()
            setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
            typed.forEach { press(it) }
            assertEquals(typed, text, typed)
        }
    }

    @Test fun `a field that takes no suggestions is treated as any text field when the bar shows there`() {
        // design 7.18: with untouched settings the bar shows in such a field too, so a word is tracked
        // there and a mark gets its space, also inside a file name or a user name
        for ((typed, written) in listOf("ali.veli" to "ali. veli", "rapor.pdf" to "rapor. pdf", "tamam." to "tamam. ")) {
            reset()
            setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
            typed.forEach { press(it) }
            assertEquals(written, text, typed)
        }
    }

    @Test fun `no space behind a mark in a password field`() {
        markSpaceOn()
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        chainInput("hello,you")
        assertEquals("hello,you", text)
    }

    // a mark tapped on the bar of marks, as LatinIME hands it on
    private fun tapMarkOnBar(mark: Char) {
        latinIME.onEvent(Event.createPunctuationSuggestionPickedEvent(SuggestedWordInfo(mark.toString(), "", 0, 0, dict, 0, 0)))
        handleMessages()
        checkConnectionConsistency()
    }

    @Test fun `a mark typed behind the keyboard's space moves in front of it`() {
        for ((typed, held) in listOf("tamam..." to "tamam... ", "ne?!" to "ne?! ", "ne ?!" to "ne?! ", "tamam.," to "tamam., ")) {
            reset(); markSpaceOn()
            chainInput(typed)
            assertEquals(held, text, typed)
            assertEquals(SpaceState.AFTER_MARK, spaceState, typed)
        }
    }

    @Test fun `a colon behind the keyboard's space is written behind it`() {
        markSpaceOn()
        chainInput("geldim.:)")
        assertEquals("geldim. :)", text)
    }

    @Test fun `a closing bracket or quote takes the place of the keyboard's space`() {
        for ((typed, held) in listOf("(geldim.)sonra" to "(geldim.) sonra", "\"geldim.\"sonra" to "\"geldim.\" sonra", "tamam:)" to "tamam:)")) {
            reset(); markSpaceOn()
            chainInput(typed)
            assertEquals(held, text, typed)
        }
    }

    @Test fun `a slash takes the place of the keyboard's space`() {
        markSpaceOn()
        chainInput("http://")
        assertEquals("http://", text)
    }

    @Test fun `enter takes the keyboard's space away`() {
        markSpaceOn()
        chainInput("tamam.")
        // the test's field has an action for enter; shift and enter write the new line the same way
        functionalKeyPress(KeyCode.SHIFT_ENTER)
        assertEquals("tamam.\n", text)
    }

    @Test fun `a typed space behind the keyboard's space is not added`() {
        markSpaceOn()
        chainInput("tamam,")
        press(' ')
        assertEquals("tamam, ", text)
        assertEquals(SpaceState.WEAK, spaceState)
        input(' ') // from here on the space counts as typed
        assertEquals("tamam,  ", text)
    }

    @Test fun `one backspace deletes the keyboard's space and the next the mark`() {
        markSpaceOn()
        chainInput("tamam,")
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("tamam,", text)
        chainInput("x")
        assertEquals("tamam,x", text) // nothing writes the space again
        reset(); markSpaceOn()
        chainInput("tamam,")
        functionalKeyPress(KeyCode.DELETE); functionalKeyPress(KeyCode.DELETE)
        assertEquals("tamam", text)
    }

    @Test fun `a backspace after a mark took a typed space's place puts the space back`() {
        markSpaceOn()
        chainInput("add .")
        assertEquals("add. ", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("add .", text)
        chainInput("x")
        assertEquals("add .x", text)
    }

    @Test fun `a mark tapped from the bar gets one space`() {
        markSpaceOn()
        chainInput("hello ")
        tapMarkOnBar('.')
        assertEquals("hello. ", text)
        chainInput("you")
        assertEquals("hello. you", text)
        reset(); markSpaceOn()
        chainInput("hello")
        tapMarkOnBar(',')
        assertEquals("hello, ", text)
    }

    @Test fun `after the cursor moved the space is the user's`() {
        markSpaceOn()
        chainInput("tamam.")
        setCursorPosition(0); setCursorPosition(7)
        input(' ')
        assertEquals("tamam.  ", text)
        reset(); markSpaceOn()
        chainInput("tamam.")
        setCursorPosition(0); setCursorPosition(7)
        input('.')
        assertEquals("tamam. .", text)
    }

    @Test fun `the dot of two typed spaces stays HeliBoard's`() {
        markSpaceOn()
        chainInput("hello")
        input(' '); input(' ')
        assertEquals("hello. ", text)
        assertEquals(SpaceState.DOUBLE, spaceState)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hello ", text) // as `double space results in period and space, and delete removes the period`
    }

    @Test fun `one backspace after a correction by a mark puts the typed letters back`() {
        markSpaceOn()
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        chainInput("hullo")
        autocorrectedBy("hello", "hullo", ',')
        assertEquals("hello, ", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hullo, ", text)
        press(' ')
        assertEquals("hullo, ", text) // still the keyboard's space
        chainInput("you")
        assertEquals("hullo, you", text)
    }

    @Test fun `a correction in front of a space is taken back whole`() {
        markSpaceOn()
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        setText(" there"); setCursorPosition(0)
        chainInput("hullo")
        autocorrectedBy("hello", "hullo", ',')
        assertEquals("hello, there", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hullo, there", text)
    }

    @Test fun `with the setting off a correction by a mark is taken back as before`() {
        markSpaceOff()
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        chainInput("hullo")
        autocorrectedBy("hello", "hullo", ',')
        assertEquals("hello,", text)
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hullo,", text)
    }

    @Test fun `the recording says what happened to the space next to a mark`() {
        for ((typed, lines) in listOf(
            "hello," to listOf("written"), "hello ." to listOf("moved"), "tamam.." to listOf("written", "moved"),
            "(geldim.)" to listOf("written", "taken"), "geldim.:" to listOf("written"), "3,5" to emptyList(),
        )) {
            reset(); markSpaceOn(); startRecording()
            chainInput(typed)
            assertEquals(lines, recorded("space").map { it.string("what") }, typed)
        }
        reset(); markSpaceOn(); startRecording()
        chainInput("tamam,"); press(' ')
        assertEquals(listOf("written", "kept"), recorded("space").map { it.string("what") })
        assertEquals(listOf("word", "space"), kinds().filter { it == "word" || it == "space" }.take(2)) // behind the word's line
    }

    @Test fun `a tapped form's automatic space that a mark moves is recorded as moved`() {
        markSpaceOn(); startRecording()
        chainInput("yap")
        pickContinuation("yapacak")
        input(',')
        assertEquals(listOf("moved"), recorded("space").map { it.string("what") })
    }

    @Test fun `a correction taken back behind a mark is recorded with all that went`() {
        markSpaceOn()
        setInputType(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT)
        startRecording() // after the field is set: a new field is a new session
        chainInput("hullo")
        autocorrectedBy("hello", "hullo", ',')
        functionalKeyPress(KeyCode.DELETE)
        assertEquals("hullo, ", text)
        assertEquals(listOf("word", "space", "backspace", "undo"), kinds().filter { it in setOf("word", "space", "backspace", "undo") })
        assertEquals("hello, ", recorded("backspace").single().string("deleted"))
        assertEquals("fix", recorded("undo").single().string("what"))
    }

    @Test fun `with the setting off no space line is recorded`() {
        for (typed in listOf("hello,you", "hello .", "tamam...", "(geldim.)")) {
            reset(); markSpaceOff(); startRecording()
            chainInput(typed)
            assertEquals(emptyList(), recorded("space"), typed)
        }
    }

    // ------- Eklemeli: a box that declares flags but no type (design 7.24) ---------

    @Test fun `in a box that asks for several lines without saying it is a text box a word stays open while it is typed`() {
        reset()
        setInputType(InputType.TYPE_TEXT_FLAG_MULTI_LINE)
        chainInput("hello")
        assertEquals("hello", composingText)
        assertEquals("hello", text)
    }

    @Test fun `in a box that says nothing at all every letter is written at once`() {
        reset()
        setInputType(InputType.TYPE_NULL)
        chainInput("hello")
        assertEquals("", composingText)
        assertEquals("hello", text)
    }

    @BeforeTest
    fun reset() {
        // reset input connection & facilitator
        currentScript = ScriptUtils.SCRIPT_LATIN
        ShadowInputMethodService.reset()
        lastAddedWord = ""
        SuffixChain.setEngineForTest(null) // Eklemeli
        Recording.stop(StopReason.KEY) // Eklemeli: a recording never runs on into the next test
        recordedLines.clear()
        recordingMarkOnScreen = true
        keyboardCapsMode = CapsMode.OFF
        wordsByLanguage = null
        frequenciesByLanguage = null
        sentenceLocale = null
        stockSuggestions = null

        // reset settings
        latinIME.prefs().edit { clear() }

        setText("") // (re)sets selection and composing word
    }

    private fun chainInput(text: String) = text.forEach { input(it.code) }

    private fun input(char: Char) = input(char.code)

    private fun input(codePoint: Int) {
        require(codePoint > 0) { "not a codePoint: $codePoint" }
        val oldBefore = textBeforeCursor
        val oldAfter = textAfterCursor
        val insert = StringUtils.newSingleCodePointString(codePoint)
        val phantomSpaceToInsert = if (spaceState == SpaceState.PHANTOM) " " else ""
        val oldIsAtEnd = !composer.isCursorFrontOrMiddleOfComposingWord

        latinIME.onEvent(Event.createEventForCodePointFromUnknownSource(codePoint))
        handleMessages()

        if (!latinIME.prefs().getString(Settings.PREF_SELECTED_SUBTYPE, "")!!.contains("CombiningRules") // check fails if combiner merges symbols
            && !(codePoint == Constants.CODE_SPACE && oldBefore.lastOrNull() == ' ') // check fails when 2 spaces are converted into a period
            && !latinIME.mInputLogic.mSuggestedWords.willAutoCorrect // autocorrect obviously creates inconsistencies
            ) {
            if (settingsValues.mAutospaceAfterPunctuation && textBeforeCursor in withASpaceNextToTheMark(oldBefore, insert)) {
                // Eklemeli: with the setting on a mark may write a space behind it, or move or take the one in front (design 7.15)
            } else if (phantomSpaceToInsert.isEmpty())
                assertEquals(oldBefore + insert, textBeforeCursor)
            else // in some cases autospace might be suppressed
                assert(oldBefore + phantomSpaceToInsert + insert == textBeforeCursor || oldBefore + insert == textBeforeCursor)
        }
        assertEquals(oldAfter, textAfterCursor)
        assertEquals(textBeforeCursor + textAfterCursor, getTextFromConnection())
        if (composer.isComposingWord) // if we're not composing any more cursor is always at the end
            assertEquals(oldIsAtEnd, !composer.isCursorFrontOrMiddleOfComposingWord)
        checkConnectionConsistency()
    }

    // Eklemeli: what the rules for a space next to a mark may make of a key, besides writing it
    private fun withASpaceNextToTheMark(oldBefore: String, insert: String): List<String> {
        val withoutSpace = oldBefore.removeSuffix(" ")
        return if (oldBefore.endsWith(" ")) listOf("$withoutSpace$insert ", "$withoutSpace$insert", oldBefore.takeIf { insert == " " } ?: "$oldBefore$insert")
        else listOf("$oldBefore$insert ")
    }

    private fun functionalKeyPress(keyCode: Int) {
        require(keyCode < 0) { "not a functional key code: $keyCode" }
        latinIME.onEvent(Event.createSoftwareKeypressEvent(Event.NOT_A_CODE_POINT, keyCode, 0, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE, false))
        handleMessages()
        checkConnectionConsistency()
    }

    // almost the same as codePoint input, but calls different latinIME function
    private fun input(insert: String) {
        val oldBefore = textBeforeCursor
        val oldAfter = textAfterCursor
        val phantomSpaceToInsert = if (spaceState == SpaceState.PHANTOM) " " else ""

        latinIME.onTextInput(insert)
        handleMessages()

        if (phantomSpaceToInsert.isEmpty())
            assertEquals(oldBefore + insert, textBeforeCursor)
        else // in some cases autospace might be suppressed
            assert(oldBefore + phantomSpaceToInsert + insert == textBeforeCursor || oldBefore + insert == textBeforeCursor)
        assert(oldBefore + insert == textBeforeCursor || "$oldBefore $insert" == textBeforeCursor)
        assertEquals(oldAfter, textAfterCursor)
        assertEquals(textBeforeCursor + textAfterCursor, getTextFromConnection())
        checkConnectionConsistency()
    }

    private fun getWordAtCursor() = connection.textAtCursor?.getWordAtCursor(settingsValues.mSpacingAndPunctuations)?.word

    private fun setCursorPosition(start: Int, end: Int = start, weirdTextField: Boolean = false) {
        val ei = EditorInfo()
        ei.inputType = currentInputType
        ei.initialSelStart = start
        ei.initialSelEnd = end
        // imeOptions should not matter

        // adjust text in inputConnection first, otherwise fixLyingCursorPosition will move cursor
        // to the end of the text
        val fullText = textBeforeCursor + selectedText + textAfterCursor
        assertEquals(fullText, getTextFromConnection())

        // need to update ic before, otherwise when reloading text cache from ic, ric will load wrong text before cursor
        val oldStart = selectionStart
        val oldEnd = selectionEnd
        selectionStart = start
        selectionEnd = end
        assertEquals(fullText, textBeforeCursor + selectedText + textAfterCursor)

        latinIME.onUpdateSelection(oldStart, oldEnd, start, end, composingStart, composingEnd)
        handleMessages()

        if (weirdTextField) {
            latinIME.mHandler.onStartInput(ei, true) // essentially does nothing
            latinIME.mHandler.onStartInputView(ei, true) // does the thing
            handleMessages()
        }

        assertEquals(fullText, getTextFromConnection())
        assertEquals(start, selectionStart)
        assertEquals(end, selectionEnd)
        checkConnectionConsistency()
    }

    // assumes we have nothing selected
    private fun getCursorPosition(): Int {
        assertEquals(cursor, connection.expectedSelectionStart)
        assertEquals(cursor, connection.expectedSelectionEnd)
        return cursor
    }

    // just sets the text and starts input so connection it set up correctly
    private fun setText(newText: String) {
        ShadowInputMethodService.text = newText
        selectionStart = newText.length
        selectionEnd = selectionStart
        composingStart = -1
        composingStart = -1

        // we need to start input to notify that something changed
        // restarting is false, so this is seen as a new text field
        val ei = EditorInfo()
        ei.inputType = currentInputType
        latinIME.mHandler.onStartInput(ei, false)
        latinIME.mHandler.onStartInputView(ei, false)
        handleMessages() // this is important so the composing span is set correctly
        checkConnectionConsistency()
    }

    private val dict = Dictionary.PhonyDictionary("null")
    // like selecting a suggestion from strip
    private fun pickSuggestion(suggestion: String) {
        val info = SuggestedWordInfo(suggestion, "", 0, 0, dict, 0, 0)
        latinIME.pickSuggestionManually(info)
        checkConnectionConsistency()
    }

    // only works when autocorrect is on, separator after word is required
    private fun getAutocorrectedWithSpaceAfter(suggestion: String, typedWord: String) = autocorrectedBy(suggestion, typedWord, ' ')

    // Eklemeli: the same with any separator
    private fun autocorrectedBy(suggestion: String, typedWord: String, separator: Char) {
        val info = SuggestedWordInfo(suggestion, "", 0, 0, dict, 0, 0)
        val typedInfo = SuggestedWordInfo(typedWord, "", 0, 0, dict, 0, 0)
        val sw = SuggestedWords(ArrayList(listOf(typedInfo, info)), null, typedInfo, false, true, false, InputStyle.NONE, 0)
        latinIME.mInputLogic.setSuggestedWords(sw) // this prepares for autocorrect
        // input() expects the typed letters to stay unless the bar still says that it corrects; after a mark the bar shows marks
        if (separator == ' ') input(' ') else press(separator)
        checkConnectionConsistency()
    }

    private fun glideTypingInput(word: String) {
        val info = SuggestedWordInfo(word, "", 0, 0, dict, 0, 0)
        val sw = SuggestedWords(ArrayList(listOf(info)), null, info, true, false, false, InputStyle.NONE, 0)
        latinIME.mInputLogic.onUpdateTailBatchInputCompleted(settingsValues, sw, KeyboardSwitcher.getInstance())
    }

    private fun checkConnectionConsistency() {
        // RichInputConnection only has composing text up to cursor, but InputConnection has full composing text
        val expectedConnectionComposingText = if (composingStart == -1 || composingEnd == -1) ""
        else text.substring(composingStart, min(composingEnd, selectionEnd))
        assert(composingText.startsWith(expectedConnectionComposingText))
        // RichInputConnection only returns text up to cursor
        val textBeforeComposingText = if (composingStart == -1) textBeforeCursor else text.substring(0, composingStart)

        println("consistency: $selectionStart, ${connection.expectedSelectionStart}, $selectionEnd, ${connection.expectedSelectionEnd}, $textBeforeComposingText, " +
                "$connectionTextBeforeComposingText, $composingText, $connectionComposingText, $textBeforeCursor, ${connection.getTextBeforeCursor(textBeforeCursor.length, 0)}" +
                ", $textAfterCursor, ${connection.getTextAfterCursor(textAfterCursor.length, 0)}")
        assertEquals(selectionStart, connection.expectedSelectionStart)
        assertEquals(selectionEnd, connection.expectedSelectionEnd)
        assertEquals(textBeforeComposingText, connectionTextBeforeComposingText)
        assertEquals(expectedConnectionComposingText, connectionComposingText)
        assertEquals(textBeforeCursor, connection.getTextBeforeCursor(textBeforeCursor.length, 0).toString())
        assertEquals(textAfterCursor, connection.getTextAfterCursor(textAfterCursor.length, 0).toString())
    }

    private fun getTextFromConnection() =
        connection.getTextBeforeCursor(100, 0).toString() + (connection.getSelectedText(0) ?: "") + connection.getTextAfterCursor(100, 0)

    private fun setInputType(inputType: Int) {
        // set text to actually apply input type
        currentInputType = inputType
        setText(text)
    }

    // always need to handle messages for proper simulation
    private fun handleMessages() {
        while (messages.isNotEmpty()) {
            latinIME.mHandler.handleMessage(messages.first())
            messages.removeAt(0)
        }
        while (delayedMessages.isNotEmpty()) {
            val msg = delayedMessages.first()
            if (msg.what != 2) // MSG_UPDATE_SUGGESTION_STRIP, we want to ignore it because it's irrelevant and has a 500 ms timeout
                latinIME.mHandler.handleMessage(delayedMessages.first())
            delayedMessages.removeAt(0)
            // delayed messages may post further messages, handle before next delayed message
            while (messages.isNotEmpty()) {
                latinIME.mHandler.handleMessage(messages.first())
                messages.removeAt(0)
            }
        }
        assertEquals(0, messages.size)
        assertEquals(0, delayedMessages.size)
    }

}

private var currentScript = ScriptUtils.SCRIPT_LATIN
private var keyboardCapsMode = CapsMode.OFF // Eklemeli: what the keyboard's shift key shows
private var wordsByLanguage: Map<String, Set<String>>? = null // Eklemeli: stands in for the dictionaries
// Eklemeli: how common a word of wordsByLanguage is in its list (0 to 255); a word without a number counts 150
private var frequenciesByLanguage: Map<String, Map<String, Int>>? = null
private var sentenceLocale: Locale? = null // Eklemeli: the language the sentence is in, if not the layout's
// Eklemeli: what the dictionaries themselves suggest for typed letters (in small letters), best first: each word with the language of its list
private var stockSuggestions: Map<String, List<Pair<String, String>>>? = null

/** A word list of [locale] that only says whose suggestion an entry is. */
private class StockList(locale: Locale) : Dictionary(TYPE_MAIN, locale) {
    override fun getSuggestions(
        composedData: ComposedData?, ngramContext: NgramContext?, proximityInfoHandle: Long,
        settingsValuesForSuggestion: SettingsValuesForSuggestion?, sessionId: Int, weightForLocale: Float,
        inOutWeightOfLangModelVsSpatialModel: FloatArray?,
    ): ArrayList<SuggestedWordInfo> = ArrayList()

    override fun isInDictionary(word: String?): Boolean = false
}
private val messages = mutableListOf<Message>() // for latinIME / ShadowInputMethodService
private val delayedMessages = mutableListOf<Message>() // for latinIME / ShadowInputMethodService
private var lastBarWait: Long? = null // Eklemeli: the wait of the last refresh of the bar that was asked for

// Shadows are handled by Robolectric. @Implementation overrides built-in functionality.
// This is used for avoiding crashes (LocaleManagerCompat, InputMethodManager, KeyboardSwitcher)
// and for simulating system stuff (InputMethodService for controlling the InputConnection, which
// more or less is the contents of the text field), and for setting the current script in
// KeyboardSwitcher without having to care about InputMethodSubtypes

@Implements(Handler::class)
class ShadowHandler {
    @Implementation
    fun sendMessage(message: Message) {
        messages.add(message)
    }
    @Implementation
    fun sendMessageDelayed(message: Message, delay: Long) {
        delayedMessages.add(message)
        if (message.what == 2) lastBarWait = delay // Eklemeli: MSG_UPDATE_SUGGESTION_STRIP
    }
}

@Implements(KeyboardSwitcher::class)
class ShadowKeyboardSwitcher {
    @Implementation
    // basically only needed for null check
    fun getMainKeyboardView(): MainKeyboardView = Mockito.mock(MainKeyboardView::class.java)
    @Implementation
    // only affects view
    fun setKeyboard(keyboardId: Int, toggleState: KeyboardSwitcher.KeyboardSwitchState) = Unit
    @Implementation
    // only affects view
    fun setOneHandedModeEnabled(enabled: Boolean, force: Boolean) = Unit
    @Implementation
    fun getCurrentKeyboardScript() = currentScript
    @Implementation
    fun getKeyboardCapsMode() = keyboardCapsMode
}

@Implements(DictionaryFacilitatorImpl::class)
class ShadowFacilitator2 {
    @RealObject
    lateinit var real: DictionaryFacilitatorImpl
    @Implementation
    fun isValidWord(word: String, locale: Locale): Boolean {
        val words = wordsByLanguage ?: return Shadow.directlyOn<Boolean, DictionaryFacilitatorImpl>(
            real, DictionaryFacilitatorImpl::class.java, "isValidWord",
            ClassParameter.from(String::class.java, word), ClassParameter.from(Locale::class.java, locale))
        return words[locale.language]?.contains(word) == true
    }
    // Eklemeli: the lists themselves, without the typing history, hold the words of wordsByLanguage too
    @Implementation
    fun isWordOfDictionaries(word: String, locale: Locale): Boolean {
        val words = wordsByLanguage ?: return Shadow.directlyOn<Boolean, DictionaryFacilitatorImpl>(
            real, DictionaryFacilitatorImpl::class.java, "isWordOfDictionaries",
            ClassParameter.from(String::class.java, word), ClassParameter.from(Locale::class.java, locale))
        return words[locale.language]?.contains(word) == true
    }
    @Implementation
    fun mainDictionaryFrequency(word: String, locale: Locale): Int {
        val words = wordsByLanguage ?: return Shadow.directlyOn<Int, DictionaryFacilitatorImpl>(
            real, DictionaryFacilitatorImpl::class.java, "mainDictionaryFrequency",
            ClassParameter.from(String::class.java, word), ClassParameter.from(Locale::class.java, locale))
        frequenciesByLanguage?.get(locale.language)?.get(word)?.let { return it }
        return if (words[locale.language]?.contains(word) == true) 150 else Dictionary.NOT_A_PROBABILITY
    }
    // Eklemeli: the reading's count of a word in one language (design 7.22): the list's, and the pack's for its own language
    @Implementation
    fun languageCount(word: String, locale: Locale): Int {
        if (wordsByLanguage == null) return Shadow.directlyOn<Int, DictionaryFacilitatorImpl>(
            real, DictionaryFacilitatorImpl::class.java, "languageCount",
            ClassParameter.from(String::class.java, word), ClassParameter.from(Locale::class.java, locale))
        val listed = mainDictionaryFrequency(word, locale)
        return SuffixChain.languageCount(word, locale, listed >= 0) ?: listed
    }
    // Eklemeli: where a word is common (design 7.22), by the same lists: each language is asked for the
    // word's spellings as the facilitator asks, the count is mainDictionaryFrequency's above, and the pack
    // answers for its own language
    @Implementation
    fun languagesWhereCommon(word: String): Set<Locale> {
        if (wordsByLanguage == null) return Shadow.directlyOn<Set<Locale>, DictionaryFacilitatorImpl>(
            real, DictionaryFacilitatorImpl::class.java, "languagesWhereCommon", ClassParameter.from(String::class.java, word))
        val locales = (listOf(real.mainLocale) + Settings.getValues().mSecondaryLocales).distinctBy { it.toLanguageTag() }
        val counts = locales.associate { locale ->
            locale.toLanguageTag() to LanguageReading.spellings(word, locale).maxOf { spelling ->
                val listed = mainDictionaryFrequency(spelling, locale)
                SuffixChain.languageCount(spelling, locale, listed >= 0) ?: listed
            }
        }
        // a test names the sentence's language with a tag of its own (en-US on a keyboard with en): the same language here
        return SentenceLanguage.commonIn(counts).mapTo(HashSet()) { tag ->
            val locale = locales.first { it.toLanguageTag() == tag }
            sentenceLocale?.takeIf { it.language == locale.language } ?: locale
        }
    }
    @Implementation
    fun isValidSpellingWord(word: String): Boolean = wordsByLanguage?.values?.any { word in it } ?: false
    // Eklemeli: the suggestions of the dictionaries themselves, for the letters stockSuggestions names
    @Implementation
    fun getSuggestionResults(
        composedData: ComposedData, ngramContext: NgramContext, keyboard: Keyboard,
        settingsValuesForSuggestion: SettingsValuesForSuggestion, sessionId: Int, inputStyle: InputStyle,
    ): SuggestionResults {
        val stock = stockSuggestions?.get(composedData.mTypedWord.lowercase(Locale.ROOT))
            ?: return Shadow.directlyOn<SuggestionResults, DictionaryFacilitatorImpl>(
                real, DictionaryFacilitatorImpl::class.java, "getSuggestionResults",
                ClassParameter.from(ComposedData::class.java, composedData), ClassParameter.from(NgramContext::class.java, ngramContext),
                ClassParameter.from(Keyboard::class.java, keyboard),
                ClassParameter.from(SettingsValuesForSuggestion::class.java, settingsValuesForSuggestion),
                ClassParameter.from(Int::class.javaPrimitiveType, sessionId), ClassParameter.from(InputStyle::class.java, inputStyle))
        return SuggestionResults(18, ngramContext, false).apply {
            stock.forEachIndexed { rank, (word, language) ->
                add(SuggestedWordInfo(word, "", 1000 - rank, SuggestedWordInfo.KIND_CORRECTION, StockList(Locale.forLanguageTag(language)),
                    SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE))
            }
        }
    }
    @Implementation
    fun getCurrentLocale(): Locale =
        sentenceLocale ?: Shadow.directlyOn<Locale, DictionaryFacilitatorImpl>(real, DictionaryFacilitatorImpl::class.java, "getCurrentLocale")
    @Implementation
    fun addToUserHistory(suggestion: String, wasAutoCapitalized: Boolean,
                         ngramContext: NgramContext, timeStampInSeconds: Long,
                         blockPotentiallyOffensive: Boolean) {
        lastAddedWord = suggestion
    }
    companion object {
        var lastAddedWord = ""
    }
}
