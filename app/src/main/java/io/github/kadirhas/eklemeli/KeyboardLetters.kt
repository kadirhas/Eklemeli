// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import helium314.keyboard.keyboard.Keyboard
import suffixchain.engine.LetterSwaps
import java.lang.ref.WeakReference
import java.util.Locale

/** A key as [KeyboardLetters] needs it: its code and the centre of the key, in pixels. */
internal class LetterKey(val code: Int, val centreX: Int, val centreY: Int)

/**
 * Which letter a typed letter may have been meant as, taken from the letter keys the keyboard
 * shows: the keys around each key, as [LetterSwaps.fromKeyCentres] decides them.
 */
object KeyboardLetters {
    private class Cached(val keyboard: WeakReference<Keyboard>, val locale: Locale, val swaps: LetterSwaps)

    @Volatile
    private var cached: Cached? = null

    /** The table for [keyboard]; capital keys count as their small letters in [locale]. */
    fun swapsOf(keyboard: Keyboard, locale: Locale): LetterSwaps {
        cached?.let { if (it.keyboard.get() === keyboard && it.locale == locale) return it.swaps }
        val keys = keyboard.sortedKeys.map { LetterKey(it.code, it.x + it.width / 2, it.y + it.height / 2) }
        return swapsOf(keys, locale).also { cached = Cached(WeakReference(keyboard), locale, it) }
    }

    /**
     * The table for [keys]. Distances are measured in the keyboard's own units: across, the
     * usual gap between neighbouring keys of a row; down, the usual gap between rows.
     */
    internal fun swapsOf(keys: List<LetterKey>, locale: Locale): LetterSwaps {
        val letters = keys.mapNotNull { key ->
            if (key.code <= 0 || !Character.isLetter(key.code)) return@mapNotNull null
            val small = String(Character.toChars(key.code)).lowercase(locale)
            if (small.length == 1) small[0] to key else null
        }
        if (letters.isEmpty()) return LetterSwaps(emptyMap())
        val rows = letters.map { it.second }.groupBy { it.centreY }.toSortedMap()
        val across = median(rows.values.flatMap { row -> row.map { it.centreX }.sorted().zipWithNext { a, b -> b - a } })
        val down = median(rows.keys.toList().zipWithNext { a, b -> b - a })
        return LetterSwaps.fromKeyCentres(
            letters.associate { (letter, key) -> letter to (key.centreX / across to key.centreY / down) },
        )
    }

    /** The middle value of [gaps], or 1 if there are none, so that a single key or row still works. */
    private fun median(gaps: List<Int>): Double {
        val positive = gaps.filter { it > 0 }.sorted()
        return if (positive.isEmpty()) 1.0 else positive[positive.size / 2].toDouble()
    }
}
