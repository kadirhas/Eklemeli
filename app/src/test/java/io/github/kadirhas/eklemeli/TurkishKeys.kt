// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import java.util.Locale
import kotlin.math.roundToInt

/**
 * The letter keys of a layout for tests, at their pixel centres on a screen 1080 pixels wide,
 * the number row over them, and touch points on them. The pack's language is Turkish.
 * [rowGap] is the distance between the rows and [numberKeyGap] between the keys of the number row.
 *
 * @param rows the letters of the three rows
 * @param plainLetters the letters a keyboard may lack, as the pack names them; the picture keeps
 *     those these keys do not have
 */
internal abstract class TestKeys(
    val rows: List<String>, private val plainLetters: Map<Char, String>, rowGap: Int = 165, numberKeyGap: Int = 108,
) {
    protected val turkish: Locale = Locale.forLanguageTag("tr")
    val rowY = listOf(NUMBER_ROW_Y + rowGap, NUMBER_ROW_Y + 2 * rowGap, NUMBER_ROW_Y + 3 * rowGap)

    /** Pixel x of the n-th key of a row. */
    abstract fun x(row: Int, n: Int): Int

    /** The keys with the letters of [letterRows] on them, row by row. */
    fun keys(letterRows: List<String>): List<LetterKey> = letterRows.flatMapIndexed { row, letters ->
        letters.mapIndexed { n, letter -> LetterKey(letter.code, x(row, n), rowY[row]) }
    }

    val keys: List<LetterKey> by lazy { keys(rows) }
    val picture: KeyboardPicture by lazy { KeyboardLetters.pictureOf(keys, turkish, plainLetters) }

    /** The number row: ten keys over the top letter row; on the Turkish layout "5" lies over "y" and "8" over "o" and "p". */
    val numberRow: List<LetterKey> = DIGITS.mapIndexed { n, digit -> LetterKey(digit.code, numberKeyGap / 2 + numberKeyGap * n, NUMBER_ROW_Y) }
    val pictureWithNumberRow: KeyboardPicture by lazy { KeyboardLetters.pictureOf(keys + numberRow, turkish, plainLetters) }

    /** A point on the key of [digit] at its lower edge, 48% of the way to the letter row: there the tap speaks for the letter under it. */
    fun lowOn(digit: Char): Pair<Int, Int> = centre(digit).let { (x, y) -> x to (y + 0.48 * (rowY[0] - NUMBER_ROW_Y)).roundToInt() }

    /**
     * A point on the key of [digit] at its lower edge, straight above the key of [letter], which lies under it: where a finger
     * lands that aimed at the letter and went too high. [depth] is the share of the way down to the letter row.
     */
    fun lowOver(digit: Char, letter: Char): Pair<Int, Int> = lowAt(digit, centre(letter).first)

    /** A point at [x], [depth] of the way from the middle of the key of [digit] down to the letter row. */
    fun lowAt(digit: Char, x: Int, depth: Double = 0.48): Pair<Int, Int> = x to (centre(digit).second + depth * (rowY[0] - NUMBER_ROW_Y)).roundToInt()

    /** The centre of the key of [letter]; a capital has the key of its small letter. */
    fun centre(letter: Char): Pair<Int, Int> {
        if (letter in DIGITS) return numberRow[DIGITS.indexOf(letter)].let { it.centreX to it.centreY }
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
     * [towards], which lie towards the key of the given letter, and the digits at the positions
     * in [low], which were touched at the lower edge of their key; a digit that is in both was
     * touched there straight above the given letter ([lowOver]).
     */
    fun points(word: String, vararg towards: Pair<Int, Char>, keptLetters: Int = 0, low: Set<Int> = emptySet()): TouchPoints {
        val at = word.map { centre(it) }.toMutableList()
        for ((index, other) in towards) at[index] = towards(word[index], other)
        val over = towards.toMap()
        for (index in low) at[index] = over[index]?.let { lowOver(word[index], it) } ?: lowOn(word[index])
        return TouchPoints(IntArray(at.size) { at[it].first }, IntArray(at.size) { at[it].second }, keptLetters)
    }

    companion object {
        const val DIGITS = "1234567890"
        const val NUMBER_ROW_Y = 1520
    }
}

/**
 * The Turkish Q layout as a phone held sideways draws it, 2400 pixels wide: keys 200 pixels apart in rows 100 pixels
 * apart. A finger scatters as far down as across, so here the lower part of a digit's key lies nearer to the middle
 * of the letter under it than to its own.
 */
internal object WideTurkishKeys : TestKeys(listOf("qwertyuıopğü", "asdfghjklşi", "zxcvbnmöç"), TestPack.plainLetters, rowGap = 100, numberKeyGap = 240) {
    override fun x(row: Int, n: Int) = when (row) {
        0 -> 100 + 200 * n
        1 -> 110 + 218 * n
        else -> 400 + 200 * n
    }
}

/** The Turkish Q layout: a key for every letter, so the pack's pairs change nothing on it. */
internal object TurkishKeys : TestKeys(listOf("qwertyuıopğü", "asdfghjklşi", "zxcvbnmöç"), TestPack.plainLetters) {
    override fun x(row: Int, n: Int) = when (row) {
        0 -> 45 + 90 * n
        1 -> 50 + 98 * n
        else -> 180 + 90 * n
    }
}
