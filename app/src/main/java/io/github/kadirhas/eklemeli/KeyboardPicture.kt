// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import helium314.keyboard.latin.WordComposer
import suffixchain.engine.Meant
import suffixchain.engine.Tap
import suffixchain.engine.TapModel
import java.util.Locale
import kotlin.math.abs

/**
 * Where the letters of the word being typed were touched, in the pixels of the keys: one x and
 * one y per letter, negative for a letter that was not touched (a long-press letter, a hardware
 * keyboard).
 *
 * @param keptLetters the first this many letters came from a tapped form and not from keys
 */
class TouchPoints(val xs: IntArray, val ys: IntArray, val keptLetters: Int) {
    companion object {
        /**
         * The touch points of the word in [composer], copied; null if the word has none that
         * say anything: it was written by sliding over the keys, or it was reopened by moving
         * the cursor into it, which gives every letter the middle of its key.
         */
        @JvmStatic
        fun of(composer: WordComposer): TouchPoints? {
            if (composer.isBatchMode || (composer.isResumed && !composer.isKeptOpenAfterTap)) return null
            val pointers = composer.inputPointers
            val count = minOf(composer.size(), pointers.pointerSize)
            return TouchPoints(pointers.xCoordinates.copyOf(count), pointers.yCoordinates.copyOf(count), composer.keptLetters)
        }
    }
}

/**
 * The letter keys of the keyboard on screen as fingers hit them, and a word's touch points read
 * against them.
 *
 * @param centres the middle of each letter's key, x in [across] and y in [down]
 * @param across the usual gap between neighbouring keys of a row, in pixels
 * @param down the usual gap between rows, in pixels
 * @param locale its rules turn typed capitals into the small letters the keys are known by
 */
class KeyboardPicture internal constructor(
    private val centres: Map<Char, Pair<Double, Double>>,
    private val across: Double,
    private val down: Double,
    private val locale: Locale,
) {
    // Round on the glass: a finger scatters as far down as across, and rows are further apart than keys.
    private val model = TapModel.fromKeyCentres(centres, TapModel.SPREAD, TapModel.SPREAD * across / down)

    /**
     * What the letters of [typed] may have been meant as, from where each was touched. Without
     * [points] no letter has a touch point.
     */
    fun reading(points: TouchPoints?, typed: String): Meant =
        model.reading(taps(points, typed), keptLetters = points?.keptLetters ?: 0)

    /**
     * For every letter of [typed] how far it was touched from the middle of its own key, across
     * and down in the picture's units, "-" without a touch point. It names no letter.
     */
    internal fun offsets(points: TouchPoints?, typed: String): String {
        val small = typed.lowercase(locale)
        val taps = taps(points, typed)
        return small.indices.joinToString(" ") { index ->
            val tap = taps.getOrNull(index) ?: return@joinToString "-"
            val centre = centres.getValue(small[index])
            String.format(Locale.ROOT, "%.2f,%.2f", tap.x - centre.first, tap.y - centre.second)
        }
    }

    /** The touch point of every letter of [typed] in the picture's units; null where there is none to go by. */
    private fun taps(points: TouchPoints?, typed: String): List<Tap?> {
        if (points == null) return emptyList()
        val small = typed.lowercase(locale)
        // The points are counted by typed letter. If the small letters are not one per typed
        // letter, nothing says which point belongs to which.
        if (small.length != typed.length || typed.codePointCount(0, typed.length) != typed.length) return emptyList()
        return List(small.length) { index -> tapOf(small[index], points, index) }
    }

    private fun tapOf(letter: Char, points: TouchPoints, index: Int): Tap? {
        if (index >= points.xs.size || index >= points.ys.size) return null
        val x = points.xs[index]
        val y = points.ys[index]
        if (x < 0 || y < 0) return null
        val centre = centres[letter] ?: return null
        val tap = Tap(x / across, y / down)
        // A point that far from its own key was not made on this keyboard as it is now (it was
        // turned or resized since): it says nothing about the keys around the letter.
        if (abs(tap.x - centre.first) > OWN_KEY_REACH || abs(tap.y - centre.second) > OWN_KEY_REACH) return null
        return tap
    }

    private companion object {
        /** How far from the middle of its own key a touch point may lie, in key gaps across and row gaps down; a key ends at 0.5. */
        const val OWN_KEY_REACH = 0.75
    }
}
