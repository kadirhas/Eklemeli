// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli.recording

import android.content.Context
import android.view.inputmethod.EditorInfo
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import helium314.keyboard.latin.suggestions.SuggestedWords

/**
 * The stand-in for the recording mode (design 7.12) in the normal APK: the same object as in
 * `app/src/recorder/`, with every function empty. Nothing here records, and nothing of the
 * mode can appear, because the shared code asks [AVAILABLE] first.
 */
@Suppress("UNUSED_PARAMETER")
object Recording {
    /** The recorder is not part of this build. */
    const val AVAILABLE = false

    fun attach(context: Context, markOnScreen: () -> Boolean, refreshMark: () -> Unit, show: (Int, String?) -> Unit, fieldLine: () -> Unit) = Unit
    @JvmStatic val isOn: Boolean get() = false
    @JvmStatic val wantsMark: Boolean get() = false
    @JvmStatic val wantsRing: Boolean get() = false
    @JvmStatic fun markTapped() = Unit
    @JvmStatic fun live(): Boolean = false
    @JvmStatic fun asksAbout(word: String): Boolean = false
    fun toggle(editorInfo: EditorInfo?) = Unit
    @JvmStatic fun fieldOpened(editorInfo: EditorInfo?) = Unit
    @JvmStatic fun fieldReady() = Unit

    // what is recorded while typing
    @JvmStatic fun keyboard(keyboard: Keyboard) = Unit
    @JvmStatic fun owesFieldLine(): Boolean = false
    @JvmStatic fun fieldShown(inputType: Int, imeOptions: Int, before: CharSequence?, after: CharSequence?) = Unit
    @JvmStatic fun key(codePoint: Int, keyCode: Int, x: Int, y: Int, repeat: Boolean) = Unit
    @JvmStatic fun backspace(before: CharSequence?, after: CharSequence?, selection: CharSequence?, word: Boolean, repeat: Boolean) = Unit
    @JvmStatic fun engine(
        typed: String, fix: String?, forStart: Boolean, packSentence: Boolean, mayWrite: Boolean,
        stockCorrection: Boolean, continuedPack: Boolean, continuedOther: Boolean, offer: String?, restore: Boolean,
        name: Boolean, suggestion: String? = null, suggestionSupport: Double = 0.0, suggestionCount: Int = 0, suggestionWrites: Boolean = false,
        respelled: String? = null, short: String? = null, swapped: String? = null, twin: String? = null, twinBy: String? = null,
    ) = Unit
    @JvmStatic fun bar(words: SuggestedWords) = Unit
    @JvmStatic fun pick(words: SuggestedWords, picked: SuggestedWordInfo, open: Boolean, autoSpace: Boolean) = Unit
    @JvmStatic fun word(typed: String, written: String, picked: Boolean, separator: String) = Unit
    @JvmStatic fun undo(what: String, back: CharSequence) = Unit
    @JvmStatic fun space(what: String, endsWord: Boolean) = Unit
    @JvmStatic fun cursor(from: Int, to: Int, selEnd: Int, before: CharSequence?, after: CharSequence?) = Unit
    @JvmStatic fun other(kind: String, length: Int, word: String?) = Unit
    @JvmStatic fun view(which: String, open: Boolean) = Unit
    @JvmStatic fun table(what: String, word: String) = Unit
    @JvmStatic fun flush() = Unit
}
