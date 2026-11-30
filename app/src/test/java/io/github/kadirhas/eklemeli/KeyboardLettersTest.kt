// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import suffixchain.engine.LetterSwaps
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class KeyboardLettersTest {
    private val turkish = Locale.forLanguageTag("tr")
    private val rows = listOf("qwertyuıopğü", "asdfghjklşi", "zxcvbnmöç")
    private val capitalRows = listOf("QWERTYUIOPĞÜ", "ASDFGHJKLŞİ", "ZXCVBNMÖÇ")

    /** Pixel x of the n-th key in each row and pixel y of each row, as on a screen 1080 pixels wide. */
    private fun x(row: Int, n: Int) = when (row) {
        0 -> 45 + 90 * n
        1 -> 50 + 98 * n
        else -> 180 + 90 * n
    }
    private val y = listOf(1685, 1850, 2015)

    private fun keys(letterRows: List<String>) = letterRows.flatMapIndexed { row, letters ->
        letters.mapIndexed { n, letter -> LetterKey(letter.code, x(row, n), y[row]) }
    }

    /** The same keys in key widths and rows, as the terminal tools give them. */
    private val expected = LetterSwaps.fromKeyCentres(
        rows.flatMapIndexed { row, letters -> letters.mapIndexed { n, letter -> letter to (x(row, n) / 90.0 to row.toDouble()) } }.toMap(),
    )

    private fun assertSameTable(actual: LetterSwaps) {
        for (letter in rows.joinToString("")) assertEquals(expected.of(letter), actual.of(letter), "neighbours of $letter")
    }

    @Test fun `the Turkish layout in pixels gives the terminal's table`() {
        val swaps = KeyboardLetters.swapsOf(keys(rows), turkish)
        assertSameTable(swaps)
        assertTrue('p' in swaps.of('o'))
    }

    @Test fun `capital keys give the neighbours of their small letters`() =
        assertSameTable(KeyboardLetters.swapsOf(keys(capitalRows), turkish))

    @Test fun `keys that are not letters are left out`() =
        assertSameTable(KeyboardLetters.swapsOf(keys(rows) + LetterKey(','.code, 215, 2180) + LetterKey(' '.code, 540, 2180), turkish))
}
