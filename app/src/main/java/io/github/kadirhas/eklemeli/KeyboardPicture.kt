// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import helium314.keyboard.latin.WordComposer
import suffixchain.engine.FixRule
import suffixchain.engine.KeyGrid
import suffixchain.engine.MarkedTwins
import suffixchain.engine.Meant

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
 * against them. The reading itself is the engine module's [KeyGrid], which the replay bench
 * uses too.
 */
class KeyboardPicture internal constructor(private val grid: KeyGrid, internal val ownLanguage: Boolean = true) {
    /**
     * The letters of the pack's language that this keyboard has no key for, each under the plain
     * letter typed instead; empty on a keyboard that has them all, such as a Turkish layout.
     */
    val lacking: Map<Char, String> get() = grid.lacking

    /**
     * The rule this keyboard asks under. With a key for every letter it is [FixRule.KEYBOARD],
     * as before letters were restored. Without, [FixRule.PLAIN]; and if the keyboard's own
     * language is not the pack's, a word of another language always stays outside a sentence of
     * the pack's language: whoever sets English first writes English sentences. Since 0.11.0
     * every one of them also reads the names of the pack ([FixRule.withNames]); a pack without
     * names answers as before. Since 0.12.0 every one of them reads a digit as a letter of a word
     * of another enabled language ([FixRule.withOtherLanguageDigits]); a keyboard without another
     * language, or without digits on it, answers as before. Since 0.14.0 every one of them may
     * write the first suggestion of the keyboard's own list for letters that are no word
     * ([FixRule.withFirstSuggestion], design 7.20); a keyboard without another language answers as before.
     * Since 0.21.0 two or three letters are read as a common word one key away ([FixRule.withShortWords],
     * design 7.27), and since 0.21.2 letters that are no word as the common word with two neighbouring
     * letters in the other order ([FixRule.withSwappedLetters], design 7.29); since 0.21.3 also over a
     * reading of the letters by spelling alone ([FixRule.withSwapsOverSpelling]). Since 0.23.0 plain
     * letters that are a word may be written as their twin with a Swedish `å` or `ä`
     * ([FixRule.withMarkedTwins], design 7.31); a keyboard without Swedish, or with keys for both
     * letters ([twinLetters]), answers as before. Since 0.25.0 the same keyboards choose among
     * the marked spellings of letters that are a word nowhere, where their own corrector was about
     * to write one of them ([FixRule.withTwinsOfNoWord], design 7.34).
     */
    val rule: FixRule = when {
        grid.lacking.isEmpty() -> FixRule.KEYBOARD
        ownLanguage -> FixRule.PLAIN
        else -> FixRule.PLAIN.copy(restoreOtherFrom = Long.MAX_VALUE)
    }.withNames().withOtherLanguageDigits().withFirstSuggestion().withShortWords().withSwappedLetters().withSwapsOverSpelling().withMarkedTwins().withTwinsOfNoWord()

    /**
     * Of the Swedish letters `å` and `ä` those this keyboard has no key for, while it has a key
     * for `a` (design 7.31); empty on a Swedish layout, and on a page without letters.
     */
    val twinLetters: String = MarkedTwins.lacking(grid.letters)

    /**
     * What the letters of [typed] may have been meant as, from where each was touched, under
     * this keyboard's [rule]. Without [points] no letter has a touch point.
     */
    fun reading(points: TouchPoints?, typed: String): Meant =
        grid.reading(points?.xs, points?.ys, points?.keptLetters ?: 0, typed, rule)

    /**
     * For every letter of [typed] how far it was touched from the middle of its own key, across
     * and down in the picture's units, "-" without a touch point. It names no letter.
     */
    internal fun offsets(points: TouchPoints?, typed: String): String = grid.offsets(points?.xs, points?.ys, typed)
}
