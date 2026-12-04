// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli.recording

import kotlin.test.Test
import kotlin.test.assertTrue

/** The tests run against a build type that carries the recorder, not its empty stand-in. */
class RecorderIsHereTest {
    @Test fun `the test build has the recorder`() {
        assertTrue(Recording.AVAILABLE)
    }
}
