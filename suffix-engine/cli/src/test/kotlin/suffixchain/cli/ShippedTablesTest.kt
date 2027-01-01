package suffixchain.cli

import java.io.File
import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import suffixchain.engine.NextWords

/**
 * The pairs of the tables the app ships are those of 0.23.1, with the same weights (design 7.33):
 * the Swedish letters of 7.31 and the bench's numbers for 7.21 lean on them. Each constant is the
 * SHA-256 of `cli next-dump` of 0.23.1's file, taken before the file got its second level.
 */
class ShippedTablesTest {
    private val pairsOf0231 = mapOf(
        "tr" to "f6801c4d1532466d56eedccf42fcf2a66c7095eb21d8800ae516cf3d76caa0e3",
        "en" to "bfa22849b9071d2ffd06e8e0b423f8d0c60ba02e0a3d1a846be7aea2fe89f858",
        "sv" to "480428e47fa9f1e284537719e89f99dae7f0fdbc466be50e09e5d2b9021e37c0",
    )

    @Test
    fun thePairsOfTheShippedTablesAreThoseOf0231() {
        for ((language, expected) in pairsOf0231) {
            val file = File(ShippedTables.folder(), "$language.next")
            assertTrue(file.isFile, "the shipped table is at ${file.absolutePath}")
            assertEquals(expected, NextDump.sha256(NextWords.open(ByteBuffer.wrap(file.readBytes()))), "$language: the pairs and their weights")
        }
    }

    /** Design 7.33: every language's table has its second level, and the three together are at most 4,000,000 bytes larger than 0.23.1's 5,250,559. */
    @Test
    fun theShippedTablesHaveASecondLevelWithinTheSizeTheDesignAllows() {
        var bytes = 0L
        for (language in pairsOf0231.keys) {
            val file = File(ShippedTables.folder(), "$language.next")
            val table = NextWords.open(ByteBuffer.wrap(file.readBytes()))
            assertTrue(table.twoCount > 0, "$language: two words in a row have followers")
            assertTrue(table.tripleCount >= table.twoCount, "$language: each of them at least one")
            bytes += file.length()
        }
        assertTrue(bytes <= 5_250_559L + 4_000_000L, "the three tables are $bytes bytes")
    }

    /**
     * Design 7.34: the Swedish table keeps the pairs its limit cut away for the words the twin rule
     * asks about, within 250,000 bytes over 0.24.0's 1,754,374; the other two keep none. The
     * order list beside it has the spellings that text has first where the list's counts say otherwise.
     */
    @Test
    fun theSwedishTableKeepsPairsAndHasItsOrderList() {
        val swedish = File(ShippedTables.folder(), "sv.next")
        val table = NextWords.open(ByteBuffer.wrap(swedish.readBytes()))
        assertTrue(table.keptCount in 10_000..25_000, "the Swedish table keeps ${table.keptCount} pairs")
        assertTrue(swedish.length() <= 1_754_374L + 250_000L, "the Swedish table is ${swedish.length()} bytes")
        assertTrue(table.isKept("jag", "äter") && table.weight("jag", "äter") > 0, "jag äter is a kept pair")
        assertEquals(emptyList(), table.after("jag", 200, "äte"))
        for (language in listOf("tr", "en")) {
            assertEquals(0, NextWords.open(ByteBuffer.wrap(File(ShippedTables.folder(), "$language.next").readBytes())).keptCount, language)
        }
        val order = File(ShippedTables.folder(), "sv.order").useLines(Charsets.UTF_8) { suffixchain.engine.TwinOrder.read(it) }
        assertTrue(order.size in 200..320, "the order list has ${order.size} lines")
        assertEquals(listOf("äter", "åter"), order.of("ater"))
        assertEquals("förlåt", order.of("förlat").first())
        assertEquals("jaså", order.of("jasa").first())
        assertEquals(emptyList(), order.of("har"))
    }

    /** The share the proof of package 37 chose on the recordings: 40% of the times the two words stood in a row. */
    @Test
    fun theShareOfAStrongGuessIsTheOneTheProofChose() {
        assertEquals(80, suffixchain.engine.NextWordBar.STRONG_SHARE)
    }
}

/**
 * Where the tables under test lie: the app's assets, or the folder that `NEXT_TABLES` names, so
 * that tables built with other limits are checked before they go into the app.
 */
object ShippedTables {
    fun folder(): File = System.getenv("NEXT_TABLES")?.takeIf { it.isNotEmpty() }?.let(::File) ?: File("../../app/src/main/assets/suffixchain")
}
