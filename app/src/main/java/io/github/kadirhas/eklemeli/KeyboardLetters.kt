// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import helium314.keyboard.keyboard.Keyboard
import suffixchain.engine.DrawnKey
import suffixchain.engine.KeyGrid
import java.lang.ref.WeakReference
import java.util.Locale

/** A key as [KeyboardLetters] needs it: its code and the centre of the key, in pixels. */
internal typealias LetterKey = DrawnKey

/**
 * The letter keys the keyboard shows, and the digits of its number row if it has one, measured
 * for the suffix engine: where the middle of each key lies, in the keyboard's own units.
 */
object KeyboardLetters {
    private class Cached(
        val keyboard: WeakReference<Keyboard>, val locale: Locale, val plainLetters: Map<Char, String>, val picture: KeyboardPicture,
    )

    @Volatile
    private var cached: Cached? = null

    /**
     * The picture of the letter keys of [keyboard]; capital keys count as their small letters in [locale].
     *
     * @param locale the language of the pack
     * @param plainLetters the letters of that language a keyboard may lack, under the plain letter
     *     typed instead, as the pack names them; the picture keeps those [keyboard] has no key for
     */
    fun pictureOf(keyboard: Keyboard, locale: Locale, plainLetters: Map<Char, String>): KeyboardPicture {
        cached?.let { if (it.keyboard.get() === keyboard && it.locale == locale && it.plainLetters == plainLetters) return it.picture }
        val keys = keyboard.sortedKeys.map { LetterKey(it.code, it.x + it.width / 2, it.y + it.height / 2) }
        val ownLanguage = keyboard.mId.locale.language == locale.language
        return pictureOf(keys, locale, plainLetters, ownLanguage).also { cached = Cached(WeakReference(keyboard), locale, plainLetters, it) }
    }

    /**
     * The picture of [keys]: every key's middle is its drawn centre, in the keyboard's own units.
     * Digit keys join it, so that a digit touched at its lower edge can be read as the letter
     * under it; the units come from the letter keys alone.
     *
     * @param plainLetters as for a keyboard, above
     * @param ownLanguage true if the keyboard's own language is the pack's
     */
    internal fun pictureOf(
        keys: List<LetterKey>, locale: Locale, plainLetters: Map<Char, String> = emptyMap(), ownLanguage: Boolean = true,
    ): KeyboardPicture = KeyboardPicture(KeyGrid.of(keys, locale, withDigits = true, plainLetters = plainLetters), ownLanguage)
}
