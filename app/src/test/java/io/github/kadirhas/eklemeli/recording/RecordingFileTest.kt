// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli.recording

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.LocalDate
import java.util.Collections
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The recording file: written in the background, with a size limit (design 7.12). */
class RecordingFileTest {
    @get:Rule val folder = TemporaryFolder()

    private val stops: MutableList<StopReason> = Collections.synchronizedList(mutableListOf())
    private val file get() = File(folder.root, "recording/recording.txt")
    private fun recordingFile(limit: Long = RecordingFile.LIMIT_BYTES, at: File = file) =
        RecordingFile(at, limit) { stops.add(it) }

    @Test fun `lines are appended in order, one per line`() {
        val recording = recordingFile()
        recording.append("a")
        recording.append("b")
        recording.awaitWritten()
        assertEquals("a\nb\n", file.readText())
        assertEquals(4, recording.size)
        assertTrue(stops.isEmpty())
    }

    @Test fun `a second file object continues the same file`() {
        recordingFile().apply { append("a"); awaitWritten() }
        recordingFile().apply { append("ğ"); awaitWritten() }
        assertEquals("a\nğ\n", file.readText(Charsets.UTF_8))
    }

    @Test fun `flush writes without being waited for`() {
        val recording = recordingFile()
        recording.append("a")
        recording.flush()
        val until = System.nanoTime() + 5_000_000_000
        while (!file.exists() && System.nanoTime() < until) Thread.sleep(5)
        recording.awaitWritten()
        assertEquals("a\n", file.readText())
    }

    @Test fun `at the limit recording is told to stop and the line that does not fit is not written`() {
        val recording = recordingFile(limit = 10)
        recording.append("12345")
        recording.append("123456")
        recording.append("1")
        recording.awaitWritten()
        assertEquals(listOf(StopReason.SIZE), stops)
        assertEquals("12345\n", file.readText())

        recording.append("2") // queued after the stop: dropped
        recording.awaitWritten()
        assertEquals(listOf(StopReason.SIZE), stops)
        assertEquals("12345\n", file.readText())
    }

    @Test fun `the last line of a session is written even at the limit`() {
        val recording = recordingFile(limit = 10)
        recording.append("12345")
        recording.append("123456")
        recording.appendLast("end")
        recording.awaitWritten()
        assertEquals("12345\nend\n", file.readText())
        assertEquals(listOf(StopReason.SIZE), stops)
    }

    @Test fun `a new session is accepted again after a stop, as far as it fits`() {
        val recording = recordingFile(limit = 10)
        recording.append("12345")
        recording.append("123456")
        recording.awaitWritten()
        recording.delete()
        recording.begin()
        recording.append("abc")
        recording.awaitWritten()
        assertEquals("abc\n", file.readText())
        assertEquals(listOf(StopReason.SIZE), stops)
    }

    @Test fun `a file that cannot be written stops recording and does not throw`() {
        val plainFile = folder.newFile("plain")
        val recording = recordingFile(at = File(plainFile, "recording/recording.txt"))
        recording.append("a")
        recording.awaitWritten()
        recording.append("b")
        recording.appendLast("end")
        recording.awaitWritten()
        assertEquals(listOf(StopReason.FILE), stops)
        assertEquals(0, recording.size)
    }

    @Test fun `delete removes the file and size is 0`() {
        val recording = recordingFile()
        recording.append("a")
        recording.awaitWritten()
        assertTrue(file.exists())
        recording.append("queued and never written")
        recording.delete()
        recording.awaitWritten()
        assertFalse(file.exists())
        assertEquals(0, recording.size)
    }

    @Test fun `a copy made while lines are queued holds whole lines only`() {
        val recording = recordingFile()
        repeat(1000) { recording.append("line $it with some text in it") }
        val copy = recording.copyTo(folder.newFolder("share"), LocalDate.of(2026, 1, 5))!!
        assertEquals("eklemeli-recording-2026-01-05.txt", copy.name)
        val text = copy.readText()
        assertTrue(text.endsWith("\n"))
        assertTrue(text.lines().dropLast(1).all { it.endsWith("with some text in it") })
        recording.awaitWritten()
        assertTrue(file.readText().startsWith(text))
    }

    @Test fun `an older copy is removed when a new one is made`() {
        val recording = recordingFile()
        recording.append("a")
        val share = folder.newFolder("share")
        recording.copyTo(share, LocalDate.of(2026, 1, 5))
        recording.copyTo(share, LocalDate.of(2026, 1, 6))
        assertEquals(listOf("eklemeli-recording-2026-01-06.txt"), share.list()!!.toList())
    }

    @Test fun `a copy that cannot be made gives no file and does not throw`() {
        val recording = recordingFile()
        recording.append("a")
        val inTheWay = folder.newFile("share") // a file where the folder should be: nothing can be written below it
        val copy: File? = recording.copyTo(inTheWay, LocalDate.of(2026, 1, 5))
        assertEquals<File?>(null, copy)
        recording.awaitWritten()
        assertEquals("a\n", file.readText()) // the recording itself is unharmed
        assertTrue(stops.isEmpty()) // and recording goes on
    }

    @Test fun `append returns while the disk is slow`() {
        val recording = recordingFile()
        val line = "x".repeat(200)
        val start = System.nanoTime()
        repeat(10_000) { recording.append(line) }
        val ms = (System.nanoTime() - start) / 1_000_000
        assertTrue(ms < 200, "10,000 appends took $ms ms")
        recording.awaitWritten()
        assertEquals(10_000L * 201, recording.size)
    }
}
