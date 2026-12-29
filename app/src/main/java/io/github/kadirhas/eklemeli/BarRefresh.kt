// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

/** When the bar is refreshed after a key (design 7.32). */
object BarRefresh {
    /**
     * Whether a refresh of the bar that was just asked for comes as soon as the field has reported
     * the key, instead of after HeliBoard's wait. The wait stays the latest moment in every case.
     *
     * The field's report comes first because it can change what the keyboard believes: a field
     * that took the mark off the word closes it with that report. A refresh that ran before it
     * would work on a state the field has already left.
     *
     * Three cases keep the wait: a key that repeats while it is held (a long delete should not
     * work out a bar for every deleted letter), a backspace (some fields answer with the text
     * from before a deletion for a moment), and the refresh that ends a look for the word at the
     * cursor after the cursor moved.
     *
     * @param withoutWait the setting "Suggestions without a wait"
     * @param heldKey the refresh was asked for by a key that repeats while held
     * @param backspace the refresh was asked for by a backspace
     * @param lookAtTheCursor the refresh ends a look for the word at the cursor (HeliBoard's RECORRECTION)
     */
    @JvmStatic
    fun comesWithTheReport(withoutWait: Boolean, heldKey: Boolean, backspace: Boolean, lookAtTheCursor: Boolean): Boolean =
        withoutWait && !heldKey && !backspace && !lookAtTheCursor
}
