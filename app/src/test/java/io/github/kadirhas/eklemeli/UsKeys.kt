// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

/**
 * The US layout, as someone uses it who writes Turkish without the Turkish letters: no key for
 * "ç ğ ı ö ş ü", which are typed as "c g i o s u".
 */
internal object UsKeys : TestKeys(listOf("qwertyuiop", "asdfghjkl", "zxcvbnm"), TestPack.plainLetters) {
    override fun x(row: Int, n: Int) = when (row) {
        0 -> 54 + 108 * n
        1 -> 108 + 108 * n
        else -> 216 + 108 * n
    }

    /** The same keys on a keyboard whose own language is not the pack's: English first, Turkish added. */
    val pictureOfAnotherLanguage: KeyboardPicture by lazy { KeyboardLetters.pictureOf(keys, turkish, TestPack.plainLetters, ownLanguage = false) }
}
