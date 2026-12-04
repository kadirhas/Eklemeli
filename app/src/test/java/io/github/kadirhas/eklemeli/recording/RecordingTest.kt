// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli.recording

import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.core.content.edit
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.latin.LatinIME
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

    private fun attach() = Recording.attach(latinIME, { markOnScreen }, { marksRefreshed++ }, { messages.add(it) })

    @BeforeTest
    fun setUp() {
        prefs.edit { clear() }
        Recording.resetForTest()
        attach()
        Recording.startForTest(lines, { clock }, { markOnScreen })
        prefs.edit { putBoolean(Recording.PREF_MODE, true) }
        messages.clear()
        marksRefreshed = 0
    }

    @AfterTest
    fun tearDown() = Recording.resetForTest()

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
        assertEquals(listOf(R.string.recording_on), messages)
        assertEquals(1, marksRefreshed)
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
        assertEquals(FieldKind.NOT_TEXT, Recording.fieldKindOf(null, false))
    }
}
