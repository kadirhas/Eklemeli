// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard

import android.text.TextUtils
import helium314.keyboard.keyboard.internal.KeyboardState
import helium314.keyboard.keyboard.internal.ShiftMode
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.common.Constants
import kotlin.test.Test
import kotlin.test.assertEquals

/** Eklemeli: the letters shown when the page of symbols is left (design section 7.15, goal 3). */
class KeyboardStateTest {
    private val shown = mutableListOf<String>()
    private val state = KeyboardState(object : KeyboardState.SwitchActions {
        override fun setAlphabetKeyboard(shiftMode: ShiftMode) { shown += "letters $shiftMode" }
        override fun setEmojiKeyboard() { shown += "emoji" }
        override fun setClipboardKeyboard() { shown += "clipboard" }
        override fun setNumpadKeyboard() { shown += "numpad" }
        override fun setDpadKeyboard() { shown += "dpad" }
        override fun setSymbolsKeyboard() { shown += "symbols" }
        override fun setSymbolsShiftedKeyboard() { shown += "more symbols" }
        override fun startDoubleTapShiftKeyTimer() {}
        override fun popDoubleTapShiftKeyTimer() = false
        override fun cancelDoubleTapShiftKeyTimer() {}
        override fun setOneHandedModeEnabled(enabled: Boolean) {}
        override fun switchOneHandedMode() {}
        override fun setFloatingKeyboardEnabled(enabled: Boolean) {}
    })

    private val noCapital = Constants.TextUtils.CAP_MODE_OFF
    private val capital = TextUtils.CAP_MODE_SENTENCES

    private fun tap(code: Int, capsOfTheText: Int) {
        state.onPressKey(code, 1, capsOfTheText, null)
        state.onReleaseKey(code, false, capsOfTheText, null)
    }

    @Test fun `letters left in the middle of a word come back with a capital when the text now asks for one`() {
        // "ne", the page of symbols, a question mark with the keyboard's space behind it, back to the letters
        tap(KeyCode.SYMBOL_ALPHA, noCapital)
        assertEquals("symbols", shown.last())
        tap(KeyCode.SYMBOL_ALPHA, capital)
        assertEquals("letters AUTOMATIC", shown.last())
    }

    @Test fun `letters left in the middle of a word come back small when the text asks for no capital`() {
        tap(KeyCode.SYMBOL_ALPHA, noCapital)
        tap(KeyCode.SYMBOL_ALPHA, noCapital)
        assertEquals("letters UNSHIFT", shown.last())
    }

    @Test fun `letters left with an automatic capital come back small when the text asks for none any more`() {
        state.onUpdateShiftState(capital, null)
        assertEquals("letters AUTOMATIC", shown.last())
        tap(KeyCode.SYMBOL_ALPHA, capital)
        tap(KeyCode.SYMBOL_ALPHA, noCapital)
        assertEquals("letters UNSHIFT", shown.last())
    }

    @Test fun `letters left with the capitals locked come back locked`() {
        tap(KeyCode.CAPS_LOCK, noCapital)
        assertEquals("letters LOCKED", shown.last())
        tap(KeyCode.SYMBOL_ALPHA, noCapital)
        tap(KeyCode.SYMBOL_ALPHA, noCapital)
        assertEquals("letters LOCKED", shown.last())
    }

    @Test fun `letters left with a capital chosen by shift come back with it where the text asks for none`() {
        tap(KeyCode.SHIFT, noCapital)
        assertEquals("letters MANUAL", shown.last())
        tap(KeyCode.SYMBOL_ALPHA, noCapital)
        tap(KeyCode.SYMBOL_ALPHA, noCapital)
        assertEquals("letters MANUAL", shown.last())
    }
}
