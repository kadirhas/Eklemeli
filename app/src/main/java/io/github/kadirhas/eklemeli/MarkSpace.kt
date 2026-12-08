// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import java.util.function.IntPredicate

/**
 * What a separator key does to the space next to a mark (design 7.15), with HeliBoard's setting
 * "Autospace after punctuation" on: a comma, dot, `!` or `?` sits directly behind the word, the
 * space behind a mark is written at once, and it is taken back when the next key shows that it
 * is not wanted. The rules only; who may ask, and how a step is carried out, is the caller's.
 */
object MarkSpace {
    /** `after` at the end of the text. */
    const val END = -1

    /** What the next key finds. */
    enum class Leaves {
        /** Whatever the keyboard makes of the key without these rules. */
        AS_BEFORE,
        /** A space the keyboard wrote behind a mark: a backspace deletes it as any character. */
        OWN_SPACE,
        /** A typed space that now stands behind the mark: a backspace puts it back in front. */
        MOVED_TYPED_SPACE,
        /** The keyboard's space, typed over: from here on it is the user's. */
        TYPED_SPACE,
        /** No space in the text; the next word gets one, as after a bracket without these rules. */
        OWED_SPACE,
    }

    /**
     * What a separator key does. [takesSpace]: the space before the cursor is deleted first.
     * [writesKey]: false only for a typed space that is already there. [writesSpace]: a space
     * is written behind what the key wrote.
     */
    data class Step(val takesSpace: Boolean, val writesKey: Boolean, val writesSpace: Boolean, val leaves: Leaves)

    @JvmField val NOTHING = Step(false, true, false, Leaves.AS_BEFORE)

    private const val SPACE = ' '.code
    private const val ENTER = '\n'.code
    private const val DOUBLE_QUOTE = '"'.code
    private const val CLOSING_CURLY_QUOTE = '”'.code
    private const val SLASH = '/'.code

    /** The marks that go in front of a space. A colon or semicolon after a space begins `:)`. */
    private const val IN_FRONT_OF_A_SPACE = ".,!?"
    private const val WITH_A_SPACE_BEHIND = ".,!?;:"

    /**
     * [key]: the separator's code point. [before]: the end of the text before the cursor, three
     * code points or more where there are that many, after a word that was being typed is written.
     * [after]: the code point behind the cursor, or [END]. [behindOwnSpace]: the keyboard wrote
     * the space before the cursor and nothing happened since. [closesQuote]: a `"` typed now
     * would close a quote.
     */
    @JvmStatic
    fun step(
        key: Int, before: CharSequence, after: Int, behindOwnSpace: Boolean, closesQuote: Boolean,
        followedBySpace: IntPredicate, precededBySpace: IntPredicate,
    ): Step {
        val last = if (before.isEmpty()) END else Character.codePointBefore(before, before.length)
        val lengthBeforeLast = if (last == END) 0 else before.length - Character.charCount(last)
        val beforeLast = if (lengthBeforeLast == 0) END else Character.codePointBefore(before, lengthBeforeLast)
        val mark = followedBySpace.test(key) && !precededBySpace.test(key)
        val goesInFront = mark && isOneOf(key, IN_FRONT_OF_A_SPACE)
        if (behindOwnSpace && last == SPACE) {
            return when {
                key == SPACE -> Step(takesSpace = false, writesKey = false, writesSpace = false, Leaves.TYPED_SPACE)
                key == ENTER -> take(Leaves.AS_BEFORE)
                goesInFront -> Step(takesSpace = true, writesKey = true, writesSpace = true, Leaves.OWN_SPACE)
                key == DOUBLE_QUOTE -> if (closesQuote) take(Leaves.OWED_SPACE) else NOTHING
                Character.getType(key) == Character.END_PUNCTUATION.toInt() || key == CLOSING_CURLY_QUOTE ->
                    take(if (followedBySpace.test(key)) Leaves.OWED_SPACE else Leaves.AS_BEFORE)
                key == SLASH -> take(Leaves.AS_BEFORE)
                else -> NOTHING
            }
        }
        val spaceFits = after == END || after == ENTER || Character.isLetterOrDigit(after)
        if (goesInFront && last == SPACE && beforeLast != END && Character.isLetter(beforeLast)) {
            return Step(takesSpace = true, writesKey = true, writesSpace = spaceFits, if (spaceFits) Leaves.MOVED_TYPED_SPACE else Leaves.AS_BEFORE)
        }
        if (mark && isOneOf(key, WITH_A_SPACE_BEHIND) && last != END && Character.isLetter(last) && spaceFits) {
            return Step(takesSpace = false, writesKey = true, writesSpace = true, Leaves.OWN_SPACE)
        }
        return NOTHING
    }

    private fun isOneOf(key: Int, marks: String) = key in 0..Char.MAX_VALUE.code && marks.indexOf(key.toChar()) >= 0

    private fun take(leaves: Leaves) = Step(takesSpace = true, writesKey = true, writesSpace = false, leaves)
}
