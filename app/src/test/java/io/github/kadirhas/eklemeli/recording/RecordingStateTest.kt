// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli.recording

import io.github.kadirhas.eklemeli.recording.FieldKind.EMAIL_ADDRESS
import io.github.kadirhas.eklemeli.recording.FieldKind.NOT_TEXT
import io.github.kadirhas.eklemeli.recording.FieldKind.NO_LEARNING
import io.github.kadirhas.eklemeli.recording.FieldKind.PASSWORD
import io.github.kadirhas.eklemeli.recording.FieldKind.TEXT
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The rules for when the recording mode records (design 7.12), with a clock the test moves. */
class RecordingStateTest {
    private var clock = 0L
    private val state = RecordingState { clock }

    @Test fun `off until started`() {
        assertFalse(state.isOn)
        assertFalse(state.fieldAllows)
        assertFalse(state.expired())
    }

    @Test fun `the key in an ordinary field starts`() {
        assertTrue(state.start("a", TEXT))
        assertTrue(state.isOn)
        assertTrue(state.fieldAllows)
    }

    @Test fun `the key in a password field does not start`() {
        for (kind in listOf(PASSWORD, NO_LEARNING, EMAIL_ADDRESS, NOT_TEXT)) {
            assertFalse(state.start("a", kind), "$kind")
            assertFalse(state.isOn, "$kind")
            assertFalse(state.fieldAllows, "$kind")
        }
    }

    @Test fun `a field of another app stops it`() {
        state.start("a", TEXT)
        assertEquals(StopReason.OTHER_APP, state.fieldOpened("b", TEXT))
        assertFalse(state.isOn)

        state.start("a", TEXT)
        assertEquals(StopReason.OTHER_APP, state.fieldOpened(null, TEXT))
        assertFalse(state.isOn)
    }

    @Test fun `a field opening while off says nothing`() {
        assertNull(state.fieldOpened("b", TEXT))
        assertFalse(state.isOn)
        assertFalse(state.fieldAllows)
    }

    @Test fun `another field of the same app keeps it on`() {
        state.start("a", TEXT)
        assertNull(state.fieldOpened("a", TEXT))
        assertTrue(state.isOn)
    }

    @Test fun `a password field of the same app pauses and an ordinary one resumes`() {
        state.start("a", TEXT)
        assertNull(state.fieldOpened("a", PASSWORD))
        assertTrue(state.isOn)
        assertFalse(state.fieldAllows)

        assertNull(state.fieldOpened("a", TEXT))
        assertTrue(state.fieldAllows)
    }

    @Test fun `fifteen minutes`() {
        state.start("a", TEXT)
        clock = RecordingState.LIMIT_MS - 1
        assertFalse(state.expired())
        clock = RecordingState.LIMIT_MS
        assertTrue(state.expired())
    }

    @Test fun `the pause does not stop the clock`() {
        state.start("a", TEXT)
        state.fieldOpened("a", PASSWORD)
        clock = RecordingState.LIMIT_MS
        assertTrue(state.expired())
    }

    @Test fun `a second start begins a new fifteen minutes`() {
        state.start("a", TEXT)
        state.stop()
        assertFalse(state.isOn)
        clock = 1000
        state.start("a", TEXT)
        assertEquals(1000, state.startedAt)
        clock = RecordingState.LIMIT_MS
        assertFalse(state.expired())
    }

    // ---- since 0.17.0 (design 7.23) ----

    @Test fun `an idle recording ends 15 minutes after its last line, not after its start`() {
        state.start("a", TEXT, idle = true)
        clock = RecordingState.LIMIT_MS - 1
        state.wrote()
        clock = 2 * RecordingState.LIMIT_MS - 2
        assertFalse(state.expired())
        clock += 1
        assertTrue(state.expired())
        assertEquals(StopReason.IDLE, state.expiry)
    }

    @Test fun `an idle recording that wrote nothing ends 15 minutes after its start`() {
        clock = 500
        state.start("a", TEXT, idle = true)
        clock = 500 + RecordingState.LIMIT_MS - 1
        assertFalse(state.expired())
        clock += 1
        assertTrue(state.expired())
    }

    @Test fun `a recording by the rules of 7_12 still ends 15 minutes after its start, whatever was written`() {
        state.start("a", TEXT)
        clock = RecordingState.LIMIT_MS - 1
        state.wrote()
        assertFalse(state.expired())
        clock = RecordingState.LIMIT_MS
        assertTrue(state.expired())
        assertEquals(StopReason.TIME, state.expiry)
    }

    @Test fun `the kind of a recording is fixed at its start`() {
        state.start("a", TEXT, idle = true)
        state.stop()
        state.start("a", TEXT)
        assertEquals(StopReason.TIME, state.expiry)
        clock = RecordingState.LIMIT_MS - 1
        state.wrote()
        clock = RecordingState.LIMIT_MS
        assertTrue(state.expired())
    }

    @Test fun `remaining counts down to 0`() {
        state.start("a", TEXT, idle = true)
        assertEquals(RecordingState.LIMIT_MS, state.remaining())
        clock = 1000
        assertEquals(RecordingState.LIMIT_MS - 1000, state.remaining())
        state.wrote()
        assertEquals(RecordingState.LIMIT_MS, state.remaining())
        clock = 1000 + RecordingState.LIMIT_MS + 5
        assertEquals(0, state.remaining())

        val byStart = RecordingState { clock }
        clock = 0
        byStart.start("a", TEXT)
        clock = 1000
        byStart.wrote()
        assertEquals(RecordingState.LIMIT_MS - 1000, byStart.remaining())
    }

    @Test fun `the words of the reasons and kinds are the ones the file uses`() {
        assertEquals(listOf("key", "app", "time", "size", "file", "off", "idle"), StopReason.entries.map { it.word })
        assertEquals(listOf("key", "ring", "auto"), Start.entries.map { it.word })
        assertEquals(listOf("text", "password", "noLearning", "email", "notText"), FieldKind.entries.map { it.word })
    }
}
