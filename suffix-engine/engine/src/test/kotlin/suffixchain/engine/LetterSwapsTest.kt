package suffixchain.engine

import kotlin.test.Test
import kotlin.test.assertEquals

class LetterSwapsTest {
    @Test
    fun neighboursAreTheKeysWithinReach() {
        // x in key widths, y in rows
        val swaps = LetterSwaps.fromKeyCentres(
            mapOf('a' to (0.0 to 0.0), 'b' to (1.0 to 0.0), 'c' to (2.0 to 0.0), 'd' to (0.5 to 1.0), 'e' to (3.5 to 1.0)),
        )
        assertEquals("bd", swaps.of('a')) // b at 1.0, d at 1.118: nearest first
        assertEquals("acd", swaps.of('b')) // a and c at 1.0 (equal distance: by letter), d at 1.118
        assertEquals("b", swaps.of('c')) // d and e are 1.80 away
        assertEquals("", swaps.of('e'))
    }

    @Test
    fun aLetterIsNeverItsOwnAlternative() = assertEquals("b", LetterSwaps(mapOf('a' to "ab")).of('a'))

    @Test
    fun anUnknownLetterHasNone() = assertEquals("", LetterSwaps(mapOf('a' to "b")).of('z'))

    @Test
    fun aLetterTableSupportsEveryNeighbourFully() {
        val swaps = LetterSwaps(mapOf('o' to "pl"))
        assertEquals(listOf('p' to 1.0, 'l' to 1.0), swaps.at(3, 'o').map { it.letter to it.support })
        assertEquals(Int.MAX_VALUE, swaps.rule.twoWrongFrom)
    }
}
