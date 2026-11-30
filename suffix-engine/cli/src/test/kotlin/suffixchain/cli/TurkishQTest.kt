package suffixchain.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TurkishQTest {
    @Test
    fun oMayHaveBeenMeantAsTheKeysAroundIt() = assertEquals(setOf('ı', 'p', 'k', 'l'), TurkishQ.swaps.of('o').toSet())

    @Test
    fun eMayHaveBeenMeantAsTheKeysAroundIt() = assertEquals(setOf('w', 'r', 'd', 's'), TurkishQ.swaps.of('e').toSet())

    @Test
    fun twoRowsApartIsNotANeighbour() = assertTrue('m' !in TurkishQ.swaps.of('o'))
}
