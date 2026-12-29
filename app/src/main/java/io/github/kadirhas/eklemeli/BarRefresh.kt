// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

/** When the bar is refreshed after a key (design 7.32). */
object BarRefresh {
    /**
     * The wait before a refresh of the bar that was just asked for.
     *
     * Without the wait a key gets its bar as soon as the key's own work is done. Two cases keep
     * HeliBoard's wait: a key that repeats while it is held (a long delete should not work out a bar
     * for every deleted letter), and a word under the cursor that is taken up again.
     *
     * @param withoutWait the setting "Suggestions without a wait"
     * @param heldKey the refresh was asked for by a key that repeats while held
     * @param recorrection the refresh is for a word taken up again under the cursor
     * @param stockDelayMs HeliBoard's own wait
     */
    @JvmStatic
    fun delayMs(withoutWait: Boolean, heldKey: Boolean, recorrection: Boolean, stockDelayMs: Int): Int =
        if (withoutWait && !heldKey && !recorrection) 0 else stockDelayMs
}
