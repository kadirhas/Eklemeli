// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli.recording

import android.content.Intent
import android.net.Uri
import androidx.core.content.edit
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ToolbarKey
import helium314.keyboard.latin.utils.ToolbarMode
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.preferences.backupFilePatterns
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import kotlin.test.AfterTest
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.text.InputType
import android.view.inputmethod.EditorInfo
import org.robolectric.Shadows
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The lines of the recording mode on the debug page: enabling it, the size, Share and Delete. */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowLocaleManagerCompat::class, ShadowInputMethodManager2::class])
class RecordingShareTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val prefs get() = latinIME.prefs()

    @BeforeTest fun clean() {
        Recording.resetForTest()
        prefs.edit { clear() }
        RecordingFile.of(latinIME).delete()
        RecordingMemory.of(latinIME).delete()
    }

    @AfterTest fun tearDown() {
        Recording.resetForTest()
        RecordingFile.of(latinIME).delete()
        RecordingMemory.of(latinIME).delete()
    }

    private fun write(vararg lines: String) {
        val file = Recording.file(latinIME)
        file.begin()
        lines.forEach { file.append(it) }
        file.awaitWritten()
    }

    @Test fun `the share intent carries the file and nothing else`() {
        write("{\"e\":\"session\",\"t\":0}", "{\"e\":\"end\",\"t\":5,\"why\":\"key\"}")
        val copy = shareCopy(latinIME, LocalDate.of(2026, 1, 5))!!
        val chooser = shareIntent(latinIME, copy)
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)

        @Suppress("DEPRECATION")
        val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals(Intent.ACTION_SEND, send.action)
        assertEquals("text/plain", send.type)
        @Suppress("DEPRECATION")
        val stream = send.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)!!
        assertEquals("content", stream.scheme)
        assertEquals(latinIME.packageName + ".recording", stream.authority)
        assertEquals("eklemeli-recording-2026-01-05.txt", stream.lastPathSegment)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        // nothing is filled in: no address, no subject, no text
        assertEquals(setOf(Intent.EXTRA_STREAM), send.extras!!.keySet())
        assertFalse(send.hasExtra(Intent.EXTRA_EMAIL))
        assertFalse(send.hasExtra(Intent.EXTRA_SUBJECT))
        assertFalse(send.hasExtra(Intent.EXTRA_TEXT))
        assertNull(send.data)
        assertNull(send.component)
    }

    @Test fun `the shared copy holds the recording and sits in the cache folder`() {
        write("{\"e\":\"session\",\"t\":0}", "{\"e\":\"end\",\"t\":5,\"why\":\"key\"}")
        val copy = shareCopy(latinIME, LocalDate.of(2026, 1, 5))!!
        assertEquals(File(File(latinIME.cacheDir, "recording"), "eklemeli-recording-2026-01-05.txt"), copy)
        assertEquals(RecordingFile.of(latinIME).readText(), copy.readText())
        assertTrue(RecordingFile.of(latinIME).exists()) // sharing does not delete
    }

    @Test fun `the recording is outside the settings backup`() {
        val file = RecordingFile.of(latinIME)
        assertTrue("no_backup" in file.path, file.path)
        assertFalse(file.startsWith(latinIME.filesDir))
        // HeliBoard's settings backup takes the files below the app's files folder that match its patterns
        val asIfBelowFiles = "recording" + File.separator + file.name
        assertTrue(backupFilePatterns.none { asIfBelowFiles.matches(it) || file.name.matches(it) })
        assertTrue(backupFilePatterns.isNotEmpty())
    }

    @Test fun `the mode cannot be enabled without a bar`() {
        prefs.edit { putString(Settings.PREF_TOOLBAR_MODE, ToolbarMode.HIDDEN.name) }
        assertFalse(switchMode(latinIME, true))
        assertFalse(prefs.getBoolean(Recording.PREF_MODE, false))
        assertFalse(ToolbarKey.RECORD.name + ":true" in prefs.getString(Settings.PREF_TOOLBAR_KEYS, "")!!)
    }

    @Test fun `with a bar the switch enables the mode and puts the Record key into the toolbar`() {
        assertTrue(switchMode(latinIME, true))
        assertTrue(prefs.getBoolean(Recording.PREF_MODE, false))
        assertTrue(prefs.getString(Settings.PREF_TOOLBAR_KEYS, "")!!.startsWith(ToolbarKey.RECORD.name + ":true"))

        assertTrue(switchMode(latinIME, false))
        assertFalse(prefs.getBoolean(Recording.PREF_MODE, true))
    }

    @Test fun `the mode can be switched off without a bar`() {
        assertTrue(switchMode(latinIME, true))
        prefs.edit { putString(Settings.PREF_TOOLBAR_MODE, ToolbarMode.HIDDEN.name) }
        assertTrue(switchMode(latinIME, false))
        assertFalse(prefs.getBoolean(Recording.PREF_MODE, true))
    }

    @Test fun `delete removes the file and ends a running recording`() {
        val lines = mutableListOf<String>()
        write("{\"e\":\"session\",\"t\":0}")
        Recording.attach(latinIME, { true }, {}, { _, _ -> }, {})
        Recording.startForTest(lines)
        prefs.edit { putBoolean(Recording.PREF_MODE, true) }
        Recording.toggle(android.view.inputmethod.EditorInfo().apply {
            packageName = "com.example.chat"
            inputType = android.text.InputType.TYPE_CLASS_TEXT
        })
        assertTrue(Recording.isOn)

        deleteRecording(latinIME)
        assertFalse(Recording.isOn)
        assertFalse(RecordingFile.of(latinIME).exists())
        assertEquals(0, Recording.file(latinIME).size)
    }

    @Test fun `delete also removes the copy that was made for sharing`() {
        write("{\"e\":\"session\",\"t\":0}")
        val copy = shareCopy(latinIME, LocalDate.of(2026, 1, 5))!!
        assertTrue(copy.exists())
        deleteRecording(latinIME)
        assertFalse(copy.exists())
        assertTrue(File(latinIME.cacheDir, "recording").listFiles().isNullOrEmpty())
    }

    @Test fun `with no way to make the copy there is nothing to share and nothing is thrown`() {
        write("{\"e\":\"session\",\"t\":0}")
        val inTheWay = File(latinIME.cacheDir, "recording")
        inTheWay.deleteRecursively()
        inTheWay.writeText("a file where the folder should be")
        try {
            assertNull(shareCopy(latinIME, LocalDate.of(2026, 1, 5)))
            assertTrue(RecordingFile.of(latinIME).exists())
        } finally {
            inTheWay.delete()
        }
    }

    @Test fun `the size is shown in KB and MB`() {
        assertEquals("0 KB", sizeText(0))
        assertEquals("1 KB", sizeText(1))
        assertEquals("1 KB", sizeText(1024))
        assertEquals("2 KB", sizeText(1025))
        assertEquals("1023 KB", sizeText(1024 * 1023))
        assertEquals("1.0 MB", sizeText(1024 * 1024))
        assertEquals("9.5 MB", sizeText(10 * 1024 * 1024 - 512 * 1024))
    }

    // ------- since 0.17.0: "Forget the apps" (design 7.23) -------

    private val google = RecordingMemory.BUILT_IN.first()
    private fun memory() = Recording.memory(latinIME)

    @Test fun `forgetting empties the list, leaves the owner's stop and the recording`() {
        write("{\"e\":\"session\",\"t\":0}", "{\"e\":\"end\",\"t\":5,\"why\":\"key\"}")
        val size = Recording.file(latinIME).size
        memory().startedByHand("a")
        memory().stoppedByHand(google)

        forgetApps(latinIME)
        assertTrue(memory().apps.isEmpty())
        assertFalse(memory().startsItself(google))
        assertEquals(size, Recording.file(latinIME).size)
        // also for a keyboard that is started again
        val again = RecordingMemory(RecordingMemory.of(latinIME))
        assertTrue(again.apps.isEmpty())
        assertFalse(again.startsItself(google))
    }

    @Test fun `forgetting takes the ring away where it stood`() {
        var redrawn = 0
        Recording.attach(latinIME, { true }, { redrawn++ }, { _, _ -> }, {})
        prefs.edit { putBoolean(Recording.PREF_MODE, true) }
        memory().startedByHand("a")
        Recording.fieldOpened(EditorInfo().apply { packageName = "a"; inputType = InputType.TYPE_CLASS_TEXT })
        assertTrue(Recording.wantsRing)
        redrawn = 0
        forgetApps(latinIME)
        assertFalse(Recording.wantsRing)
        assertEquals(1, redrawn)
    }

    @Test fun `an app the phone does not know is named by its package`() {
        memory().startedByHand("org.example.gone")
        assertEquals(listOf("org.example.gone"), listedApps(latinIME))
    }

    @Test fun `an app the phone knows is named as the phone shows it, and the names are sorted`() {
        val chat = PackageInfo().apply {
            packageName = "org.example.zzz"
            applicationInfo = ApplicationInfo().apply { packageName = "org.example.zzz"; nonLocalizedLabel = "Chat" }
        }
        Shadows.shadowOf(latinIME.packageManager).installPackage(chat)
        memory().startedByHand("org.example.zzz")
        memory().startedByHand("org.example.gone")
        memory().startedByHand("b.example")
        assertEquals(listOf("b.example", "Chat", "org.example.gone"), listedApps(latinIME))
    }

    @Test fun `the automatic app is not named`() {
        memory().startedByHand(google)
        memory().stoppedByHand(google)
        assertTrue(listedApps(latinIME).isEmpty())
        memory().startedByHand("a")
        assertEquals(listOf("a"), listedApps(latinIME))
    }

    @Test fun `deleting the recording leaves the list`() {
        write("{\"e\":\"session\",\"t\":0}")
        memory().startedByHand("a")
        memory().stoppedByHand(google)
        deleteRecording(latinIME)
        assertEquals(0, Recording.file(latinIME).size)
        assertEquals(setOf("a"), memory().apps)
        assertFalse(memory().startsItself(google))
        assertEquals(setOf("a"), RecordingMemory(RecordingMemory.of(latinIME)).apps)
    }
}
