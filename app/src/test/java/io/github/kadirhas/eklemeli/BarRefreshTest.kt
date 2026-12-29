// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import helium314.keyboard.latin.settings.Defaults
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** When the bar is refreshed after a key: at once, or after HeliBoard's wait (design 7.32). */
class BarRefreshTest {
    @Test fun `a key gets its bar at once`() = assertEquals(0, BarRefresh.delayMs(true, false, false, 100))

    @Test fun `a held key keeps the wait`() = assertEquals(100, BarRefresh.delayMs(true, true, false, 100))

    @Test fun `a word taken up again keeps the wait`() = assertEquals(100, BarRefresh.delayMs(true, false, true, 100))

    @Test fun `switched off it is the old wait in every case`() {
        for (held in listOf(false, true)) for (again in listOf(false, true))
            assertEquals(100, BarRefresh.delayMs(false, held, again, 100))
    }

    @Test fun `the default is without the wait`() = assertTrue(Defaults.PREF_BAR_WITHOUT_WAIT)
}
