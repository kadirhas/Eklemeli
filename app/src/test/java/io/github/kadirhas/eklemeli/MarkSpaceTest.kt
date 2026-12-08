// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import java.util.function.IntPredicate
import kotlin.test.Test
import kotlin.test.assertEquals

/** The rules for a space next to a mark (design 7.15), row by row. */
class MarkSpaceTest {
    private val write = MarkSpace.Step(false, true, true, MarkSpace.Leaves.OWN_SPACE)
    private val swap = MarkSpace.Step(true, true, true, MarkSpace.Leaves.MOVED_TYPED_SPACE)
    private val move = MarkSpace.Step(true, true, true, MarkSpace.Leaves.OWN_SPACE)
    private fun take(leaves: MarkSpace.Leaves) = MarkSpace.Step(true, true, false, leaves)

    private fun step(
        key: Char, before: String, after: Int = MarkSpace.END, own: Boolean = false, closesQuote: Boolean = false,
        followed: String = ".,;:!?)]}&$€£", preceded: String = "([{&",
    ) = MarkSpace.step(
        key.code, before, after, own, closesQuote,
        IntPredicate { followed.indexOf(it.toChar()) >= 0 }, IntPredicate { preceded.indexOf(it.toChar()) >= 0 },
    )

    @Test fun aMarkBehindAWordGetsASpace() {
        for (mark in ".,!?;:") assertEquals(write, step(mark, "Gelirken"), "$mark")
        assertEquals(write, step('.', "yaptı"))
        assertEquals(write, step(',', "hello", after = 't'.code))
        assertEquals(write, step(',', "hello", after = '5'.code))
        assertEquals(write, step(',', "hello", after = '\n'.code))
    }

    @Test fun noSpaceWhereOneFollowsOrASignDoes() {
        assertEquals(MarkSpace.NOTHING, step(',', "hello", after = ' '.code))
        assertEquals(MarkSpace.NOTHING, step(',', "hello", after = ')'.code))
    }

    @Test fun aMarkBehindADigitASignOrNothingIsLeftAlone() {
        for (before in listOf("3", "10", "\"hello\"", "(geldim)", "", "5 ", "a  ", "Tamam. "))
            for (mark in ".,") assertEquals(MarkSpace.NOTHING, step(mark, before), "$before$mark")
    }

    @Test fun aMarkTakesThePlaceOfOneSpaceBehindAWord() {
        for (mark in ".,!?") assertEquals(swap, step(mark, "Gelirken "), "$mark")
        assertEquals(MarkSpace.NOTHING, step(';', "geldim "))
        assertEquals(MarkSpace.NOTHING, step(':', "geldim "))
        assertEquals(take(MarkSpace.Leaves.AS_BEFORE), step(',', "hello ", after = ' '.code))
    }

    @Test fun otherKeysAreLeftAlone() {
        for (key in "()&$-/\" \n") assertEquals(MarkSpace.NOTHING, step(key, "geldim"), "$key")
        assertEquals(MarkSpace.NOTHING, step('\n', "geldim "))
        assertEquals(MarkSpace.NOTHING, step(' ', "geldim "))
    }

    @Test fun behindTheKeyboardsSpace() {
        for (mark in ".,!?") assertEquals(move, step(mark, "Tamam. ", own = true), "$mark")
        assertEquals(MarkSpace.NOTHING, step(':', "Geldim. ", own = true))
        assertEquals(MarkSpace.NOTHING, step(';', "Geldim. ", own = true))
        for (bracket in ")]}") assertEquals(take(MarkSpace.Leaves.OWED_SPACE), step(bracket, "(geldim. ", own = true), "$bracket")
        assertEquals(take(MarkSpace.Leaves.OWED_SPACE), step('"', "\"geldim. ", own = true, closesQuote = true))
        assertEquals(take(MarkSpace.Leaves.AS_BEFORE), step('”', "“geldim. ", own = true))
        assertEquals(MarkSpace.NOTHING, step('"', "Tamam. ", own = true))
        assertEquals(take(MarkSpace.Leaves.AS_BEFORE), step('/', "http: ", own = true))
        assertEquals(take(MarkSpace.Leaves.AS_BEFORE), step('\n', "Tamam. ", own = true))
        assertEquals(MarkSpace.Step(false, false, false, MarkSpace.Leaves.TYPED_SPACE), step(' ', "Tamam. ", own = true))
        for (key in "(-&$@") assertEquals(MarkSpace.NOTHING, step(key, "Tamam. ", own = true), "$key")
    }

    @Test fun theStateSaysOwnSpaceButTheTextDoesNotEndWithOne() {
        assertEquals(write, step(',', "Tamam", own = true))
        assertEquals(MarkSpace.NOTHING, step(' ', "Tamam", own = true))
    }

    @Test fun aLanguageThatWritesASpaceInFrontOfAMark() { // French
        val preceded = "([{&;:!?"
        assertEquals(MarkSpace.NOTHING, step('?', "Bonjour", preceded = preceded))
        assertEquals(MarkSpace.NOTHING, step('?', "Bonjour ", preceded = preceded))
        assertEquals(MarkSpace.NOTHING, step('!', "Bonjour. ", own = true, preceded = preceded))
        assertEquals(write, step(',', "Bonjour", preceded = preceded))
        assertEquals(swap, step('.', "Bonjour ", preceded = preceded))
        assertEquals(MarkSpace.NOTHING, step(',', "hello", followed = ""))
    }
}
