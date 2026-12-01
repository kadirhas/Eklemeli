// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import java.util.Locale
import kotlin.math.roundToInt

/**
 * The letter keys of the Turkish Q layout for tests, at their pixel centres on a screen 1080
 * pixels wide, and touch points on them.
 */
internal object TurkishKeys {
    private val turkish = Locale.forLanguageTag("tr")
    val rows = listOf("qwertyuıopğü", "asdfghjklşi", "zxcvbnmöç")
    val rowY = listOf(1685, 1850, 2015)

    /** Pixel x of the n-th key of a row. */
    fun x(row: Int, n: Int) = when (row) {
        0 -> 45 + 90 * n
        1 -> 50 + 98 * n
        else -> 180 + 90 * n
    }

    /** The keys with the letters of [letterRows] on them, row by row. */
    fun keys(letterRows: List<String>): List<LetterKey> = letterRows.flatMapIndexed { row, letters ->
        letters.mapIndexed { n, letter -> LetterKey(letter.code, x(row, n), rowY[row]) }
    }

    val keys: List<LetterKey> = keys(rows)
    val picture: KeyboardPicture = KeyboardLetters.pictureOf(keys, turkish)

    /** The centre of the key of [letter]; a capital has the key of its small letter. */
    fun centre(letter: Char): Pair<Int, Int> {
        val small = letter.toString().lowercase(turkish)[0]
        val row = rows.indexOfFirst { small in it }
        require(row >= 0) { "no key for $letter" }
        return x(row, rows[row].indexOf(small)) to rowY[row]
    }

    /** A point on the key of [letter], 45% of the way to the centre of the key of [other]: there the tap speaks well for [other]. */
    fun towards(letter: Char, other: Char): Pair<Int, Int> {
        val from = centre(letter)
        val to = centre(other)
        return (from.first + 0.45 * (to.first - from.first)).roundToInt() to (from.second + 0.45 * (to.second - from.second)).roundToInt()
    }

    /**
     * Touch points for [word]: every letter in the middle of its key, except the positions in
     * [towards], which lie towards the key of the given letter.
     */
    fun points(word: String, vararg towards: Pair<Int, Char>, keptLetters: Int = 0): TouchPoints {
        val at = word.map { centre(it) }.toMutableList()
        for ((index, other) in towards) at[index] = towards(word[index], other)
        return TouchPoints(IntArray(at.size) { at[it].first }, IntArray(at.size) { at[it].second }, keptLetters)
    }
}
