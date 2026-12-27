// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli.recording

import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The small file the recorder keeps beside the recording (design 7.23). */
class RecordingMemoryTest {
    private val folder: File = Files.createTempDirectory("recording-memory").toFile()
    private val file = File(folder, "recording/state.json")
    private val google = RecordingMemory.BUILT_IN.first()
    private val day = LocalDate.of(2026, 3, 9)

    private fun memory() = RecordingMemory(file)
    private fun fileSays(text: String) {
        file.parentFile!!.mkdirs()
        file.writeText(text)
    }

    @AfterTest fun tearDown() {
        folder.deleteRecursively()
    }

    @Test fun `a new memory is empty and the built-in app starts by itself`() {
        val memory = memory()
        assertTrue(memory.apps.isEmpty())
        assertEquals("com.google.android.googlequicksearchbox", google)
        assertTrue(memory.startsItself(google))
        assertFalse(memory.isListed("a"))
        assertFalse(memory.startsItself("a"))
        assertFalse(file.exists()) // nothing changed, nothing written
    }

    @Test fun `the language course starts by itself as well, and a stop there holds`() {
        val course = "com.duolingo"
        assertTrue(memory().startsItself(course))
        assertTrue(memory().isAutomatic(course))
        // on the list from a start by hand in an older version: it is no longer counted among the apps started by hand
        memory().startedByHand("a")
        fileSays("""{"apps":["a","com.duolingo"],"stopped":[]}""")
        assertEquals(setOf("a"), memory().apps)
        memory().stoppedByHand(course)
        assertFalse(memory().startsItself(course))
        assertTrue(memory().startsItself(google))
    }

    @Test fun `an app joins the list at a start by hand, and stays through a new memory`() {
        memory().startedByHand("a")
        val again = memory()
        assertEquals(setOf("a"), again.apps)
        assertTrue(again.isListed("a"))
        assertFalse(again.isAutomatic("a"))
        assertFalse(again.startsItself("a"))
        assertFalse(again.isListed("b"))
    }

    @Test fun `the built-in app is automatic, listed, and never written on the list`() {
        val memory = memory()
        memory.startedByHand(google)
        assertTrue(memory.apps.isEmpty())
        assertTrue(memory.isListed(google))
        assertTrue(memory.isAutomatic(google))
        assertTrue(memory().apps.isEmpty())
    }

    @Test fun `the owner's stop holds through a new memory and a start by hand takes it back`() {
        val memory = memory()
        assertTrue(memory.startsItself(google))
        memory.stoppedByHand(google)
        assertFalse(memory.startsItself(google))
        assertTrue(memory.isListed(google)) // the ring stands there
        assertFalse(memory().startsItself(google))
        memory().startedByHand(google)
        assertTrue(memory().startsItself(google))
    }

    @Test fun `a stop by hand in another app is not kept`() {
        val memory = memory()
        memory.startedByHand("a")
        memory.stoppedByHand("a")
        assertFalse("stopped\":[\"a" in file.readText())
        assertEquals(setOf("a"), memory().apps)
        assertFalse(memory().startsItself("a"))
    }

    @Test fun `forgetting the apps leaves the owner's stop`() {
        val memory = memory()
        memory.startedByHand("a")
        memory.startedByHand("b")
        memory.stoppedByHand(google)
        memory.forgetApps()
        assertTrue(memory.apps.isEmpty())
        assertFalse(memory.startsItself(google))
        val again = memory()
        assertTrue(again.apps.isEmpty())
        assertFalse(again.startsItself(google))
    }

    @Test fun `a message once a day`() {
        val memory = memory()
        assertTrue(memory.mayShow(DailyMessage.ALMOST_FULL, day))
        assertFalse(memory.mayShow(DailyMessage.ALMOST_FULL, day))
        assertTrue(memory.mayShow(DailyMessage.FULL, day)) // counts on its own
        assertFalse(memory.mayShow(DailyMessage.FULL, day))
        assertFalse(memory().mayShow(DailyMessage.ALMOST_FULL, day)) // the day survives a new memory
        assertFalse(memory().mayShow(DailyMessage.FULL, day))
        assertTrue(memory.mayShow(DailyMessage.ALMOST_FULL, day.plusDays(1)))
        assertFalse(memory().mayShow(DailyMessage.ALMOST_FULL, day.plusDays(1)))
    }

    @Test fun `a list of automatic apps in the file takes the place of the built-in one and survives a write`() {
        fileSays("""{"automatic":["org.example.browser"]}""")
        val memory = memory()
        assertFalse(memory.isAutomatic(google))
        assertFalse(memory.startsItself(google))
        assertTrue(memory.startsItself("org.example.browser"))
        memory.startedByHand("a")
        assertTrue("org.example.browser" in file.readText())
        val again = memory()
        assertTrue(again.startsItself("org.example.browser"))
        assertFalse(again.isAutomatic(google))
        assertEquals(setOf("a"), again.apps)
    }

    @Test fun `without such a list in the file none is written`() {
        memory().startedByHand("a")
        assertFalse("automatic" in file.readText())
    }

    @Test fun `a garbled file is an empty memory`() {
        for (text in listOf("{", "", "[]", """{"apps":3}""", """{"apps":["a"],"stopped":[1]}""", """{"apps":["a"],"almostFull":"soon"}""", """{"apps":["a"],"sto""")) {
            fileSays(text)
            val memory = memory()
            assertTrue(memory.apps.isEmpty(), text)
            assertTrue(memory.startsItself(google), text)
            assertTrue(memory.mayShow(DailyMessage.FULL, day), text)
            memory.startedByHand("b") // a later write replaces the file with a good one
            assertEquals(setOf("b"), memory().apps, text)
        }
    }

    @Test fun `unknown fields are passed over`() {
        fileSays("""{"apps":["a"],"later":{"x":1}}""")
        assertEquals(setOf("a"), memory().apps)
    }

    @Test fun `a folder that cannot be written keeps the memory for this run and throws nothing`() {
        folder.deleteRecursively()
        folder.writeText("a file where the folder should be")
        val memory = memory()
        memory.startedByHand("a")
        assertEquals(setOf("a"), memory.apps)
        folder.delete()
    }
}
