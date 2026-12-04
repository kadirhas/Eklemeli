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

    @Test fun `the words of the reasons and kinds are the ones the file uses`() {
        assertEquals(listOf("key", "app", "time", "size", "file", "off"), StopReason.entries.map { it.word })
        assertEquals(listOf("text", "password", "noLearning", "email", "notText"), FieldKind.entries.map { it.word })
    }
}
