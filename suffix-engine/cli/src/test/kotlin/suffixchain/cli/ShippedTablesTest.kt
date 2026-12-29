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
}

/**
 * Where the tables under test lie: the app's assets, or the folder that `NEXT_TABLES` names, so
 * that tables built with other limits are checked before they go into the app.
 */
object ShippedTables {
    fun folder(): File = System.getenv("NEXT_TABLES")?.takeIf { it.isNotEmpty() }?.let(::File) ?: File("../../app/src/main/assets/suffixchain")
}
