package suffixchain.cli

import kotlin.test.Test
import kotlin.test.assertEquals

class MixedTypistTest {
    private val chain = mapOf("a" to listOf("ab"), "ab" to listOf("abcd"))
    private fun typist(bar: Map<String, List<String>>, autoSpace: Boolean) =
        MixedTypist({ bar[it] ?: emptyList() }, { autoSpace })

    @Test
    fun withoutAutomaticSpaceTheSpaceIsAlwaysPressed() {
        // key a, tap ab, tap abcd, space
        assertEquals(MixedTypist.Cost(actions = 4, deletedSpaces = 0), typist(chain, autoSpace = false).type("abcd"))
    }

    @Test
    fun anAutomaticSpaceAfterTheLastTapIsFree() {
        assertEquals(MixedTypist.Cost(actions = 3, deletedSpaces = 0), typist(chain, autoSpace = true).type("abcd"))
    }

    @Test
    fun aWrongAutomaticSpaceCostsABackspaceWhenThatIsStillCheaper() {
        // key a, tap abcdefg, delete the space, key h, space
        val bar = mapOf("a" to listOf("abcdefg"))
        assertEquals(MixedTypist.Cost(actions = 5, deletedSpaces = 1), typist(bar, autoSpace = true).type("abcdefgh"))
    }

    @Test
    fun theTypistAvoidsATapWhoseAutomaticSpaceWouldCostMore() {
        // a, b, c, space is 4; tapping "ab" would cost a, tap, backspace, c, space = 5
        val bar = mapOf("a" to listOf("ab"))
        assertEquals(MixedTypist.Cost(actions = 4, deletedSpaces = 0), typist(bar, autoSpace = true).type("abc"))
    }

    @Test
    fun aSlotThatLeadsToASoftenedFormCountsTwoTaps() {
        val bar = mapOf("k" to listOf("kitap"), "kitap" to listOf("kitabı"))
        assertEquals(MixedTypist.Cost(actions = 3, deletedSpaces = 0), typist(bar, autoSpace = true).type("kitabı"))
    }

    @Test
    fun whenTheBarShowsNextWordsAfterAnAutomaticSpaceATapOnTheOldWordNeedsABackspace() {
        // key a, tap abcdef (space added), delete the space, tap abcdefghij (space added).
        // Typing the six letters instead of the first tap would cost more.
        val bar = mapOf("a" to listOf("abcdef"), "abcdef" to listOf("abcdefghij"))
        val strict = MixedTypist({ bar[it] ?: emptyList() }, { true }, tapsAfterAutoSpace = false)
        assertEquals(MixedTypist.Cost(actions = 3, deletedSpaces = 0), MixedTypist({ bar[it] ?: emptyList() }, { true }).type("abcdefghij"))
        assertEquals(MixedTypist.Cost(actions = 4, deletedSpaces = 1), strict.type("abcdefghij"))
    }
}
