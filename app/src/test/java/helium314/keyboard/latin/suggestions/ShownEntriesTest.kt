// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.suggestions

import io.github.kadirhas.eklemeli.SuffixBar
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.test.Test
import kotlin.test.assertEquals

/** [SuffixBar.shownWhileTyping] against the strip's own arithmetic, which is visible only in this package. */
@RunWith(RobolectricTestRunner::class)
class ShownEntriesTest {
    private val strip = 3
    private val centre = strip / 2 // as SuggestionStripLayoutHelper sets it
    private val typedWhenCorrecting = centre - 1

    @Test
    fun shownWhileTypingIsWhatTheStripShows() {
        for (size in 1..6) for (willAutoCorrect in listOf(false, true)) {
            // the strip's loop: entries in order, one without a place is passed over, until the strip is full
            val shown = mutableListOf<Int>()
            for (index in 0 until size) {
                if (shown.size == strip) break
                val place = SuggestionStripLayoutHelper.getPositionInSuggestionStrip(index, willAutoCorrect, true, centre, typedWhenCorrecting)
                if (place in 0 until strip) shown += index
            }
            assertEquals(shown, SuffixBar.shownWhileTyping(size), "size $size, correction pending $willAutoCorrect")
        }
    }
}
