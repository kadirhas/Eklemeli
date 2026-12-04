// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli.recording

import android.content.Context
import android.view.inputmethod.EditorInfo

/**
 * The stand-in for the recording mode (design 7.12) in the normal APK: the same object as in
 * `app/src/recorder/`, with every function empty. Nothing here records, and nothing of the
 * mode can appear, because the shared code asks [AVAILABLE] first.
 */
@Suppress("UNUSED_PARAMETER")
object Recording {
    /** The recorder is not part of this build. */
    const val AVAILABLE = false

    fun attach(context: Context, markOnScreen: () -> Boolean, refreshMark: () -> Unit, show: (Int) -> Unit) = Unit
    @JvmStatic val isOn: Boolean get() = false
    @JvmStatic val wantsMark: Boolean get() = false
    @JvmStatic fun live(): Boolean = false
    fun toggle(editorInfo: EditorInfo?) = Unit
    @JvmStatic fun fieldOpened(editorInfo: EditorInfo?) = Unit
}
