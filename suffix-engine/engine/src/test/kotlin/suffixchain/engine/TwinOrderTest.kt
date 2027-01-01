package suffixchain.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class TwinOrderTest {
    @Test
    fun aLineNamesThePlainLettersAndTheirSpellingsInOrder() {
        val order = TwinOrder.read(sequenceOf("ater\täter\tåter", "halla\thålla\thälla\thallå"))
        assertEquals(listOf("äter", "åter"), order.of("ater"))
        assertEquals(listOf("hålla", "hälla", "hallå"), order.of("halla"))
        assertEquals(emptyList(), order.of("hjalpa"))
        assertEquals(emptyList(), order.of("Ater"))
        assertEquals(2, order.size)
    }

    @Test
    fun theLinesThatAreWrittenAreRead() {
        val lists = mapOf("jasa" to listOf("jaså", "jäsa"), "ater" to listOf("äter", "åter"))
        val lines = TwinOrder.lines(lists)
        assertEquals(listOf("ater\täter\tåter", "jasa\tjaså\tjäsa"), lines)
        val order = TwinOrder.read(lines.asSequence())
        for ((plain, spellings) in lists) assertEquals(spellings, order.of(plain))
    }

    @Test
    fun anEmptyLineIsPassedOverAndNoListIsEmpty() {
        assertEquals(1, TwinOrder.read(sequenceOf("", "ater\täter\tåter", "")).size)
        assertEquals(0, TwinOrder.NONE.size)
        assertEquals(emptyList(), TwinOrder.NONE.of("ater"))
    }

    @Test
    fun aLineThatIsNoOrderIsRefused() {
        fun refused(line: String) = assertFailsWith<IllegalArgumentException>(line) { TwinOrder.read(sequenceOf(line)) }
        refused("ater\täter") // one spelling is no choice
        refused("ater")
        refused("ater\töter\tåter") // not the plain letters with a mark
        refused("ater\täter\tater") // the plain letters themselves
        refused("ater\täter\täter")
        refused("åter\täter\tåter") // the plain letters have no mark
        assertFailsWith<IllegalArgumentException> { TwinOrder.read(sequenceOf("ater\täter\tåter", "ater\tåter\täter")) }
    }
}
