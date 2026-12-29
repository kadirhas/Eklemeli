// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import helium314.keyboard.latin.settings.Defaults
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** When the bar is refreshed after a key: with the field's report of the key, or after HeliBoard's wait (design 7.32). */
class BarRefreshTest {
    @Test fun `a key gets its bar with the field's report`() = assertTrue(BarRefresh.comesWithTheReport(true, false, false, false))

    @Test fun `a held key keeps the wait`() = assertFalse(BarRefresh.comesWithTheReport(true, true, false, false))

    @Test fun `a backspace keeps the wait`() = assertFalse(BarRefresh.comesWithTheReport(true, false, true, false))

    @Test fun `a look for the word at the cursor keeps the wait`() = assertFalse(BarRefresh.comesWithTheReport(true, false, false, true))

    @Test fun `switched off it is the old wait in every case`() {
        for (held in listOf(false, true)) for (backspace in listOf(false, true)) for (look in listOf(false, true))
            assertFalse(BarRefresh.comesWithTheReport(false, held, backspace, look))
    }

    @Test fun `the default is without the wait`() = assertTrue(Defaults.PREF_BAR_WITHOUT_WAIT)
}
