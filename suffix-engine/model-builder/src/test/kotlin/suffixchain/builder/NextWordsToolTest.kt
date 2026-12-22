package suffixchain.builder

import suffixchain.engine.NextWords
import suffixchain.engine.Sentences
import java.io.File
import java.nio.ByteBuffer
import java.nio.file.Files
import java.util.zip.GZIPOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NextWordsToolTest {
    private val lines = List(3) { "Ben geldim. Sen de gel, Ali gelsin!" } + List(2) { "Ali Veli'yi gördü. Ben de I gördüm" } + "ben GELDİM"

    private fun counted(language: String, maxWords: Long = Long.MAX_VALUE, minCount: Int = 2) =
        NextWordsTool.count({ lines.asSequence() }, language, maxWords, minCount)

    private fun NextWordsTool.Counted.of(before: String, next: String): Long? = pairs.firstOrNull { it.first == before && it.second == next }?.third

    @Test
    fun pairsAreCountedInsideASentence() {
        val tr = counted("tr")
        assertEquals(6, tr.of(Sentences.START, "ben"))
        assertEquals(4, tr.of("ben", "geldim"))
        assertEquals(3, tr.of("gel", "ali")) // read across the comma
        assertEquals(2, tr.of("ali", "veli'yi"))
        assertNull(tr.of("geldim", "sen")) // a sentence ended between them
        assertEquals(13, tr.pairs.size)
        assertTrue(tr.pairs.all { it.third >= 2 })
        assertEquals(37, tr.words)
    }

    @Test
    fun aPairSeenTooRarelyIsLeftOut() {
        val tr = counted("tr", minCount = 4)
        assertEquals(setOf(Triple(Sentences.START, "ben", 6L), Triple("ben", "geldim", 4L)), tr.pairs.toSet())
    }

    @Test
    fun turkishCapitalsAreLowered() {
        assertEquals(4, counted("tr").of("ben", "geldim"))
        assertEquals(3, counted("en").of("ben", "geldim"))
        assertEquals(2, counted("tr").of("de", "ı"))
        assertEquals(2, counted("en").of("de", "i"))
    }

    @Test
    fun aWordWrittenWithACapitalInsideSentencesIsAName() {
        assertEquals(setOf("ali", "veli'yi", "ı"), counted("tr").names)
        // English always writes "I" with a capital: it is no name there
        assertEquals(setOf("ali", "veli'yi"), counted("en").names)
    }

    @Test
    fun readingStopsAtTheWordLimit() {
        assertEquals(7, counted("tr", maxWords = 7, minCount = 1).words)
        assertEquals(14, counted("tr", maxWords = 8, minCount = 1).words)
        assertEquals(1, counted("tr", maxWords = 7, minCount = 1).of("ben", "geldim"))
    }

    @Test
    fun aNameIsNoNextWordButStaysAWordBefore() {
        val tr = counted("tr")
        val table = NextWordsTool.table("tr", tr.pairs.asSequence(), tr.names, minCount = 2, maxPerWord = 100, keepNames = false)
        assertNull(table["gel"]) // its only next word was the name
        assertEquals(listOf("gelsin"), table.getValue("ali").map { it.first })
        assertFalse("ali" in table.getValue(Sentences.START).map { it.first })
        val kept = NextWordsTool.table("tr", tr.pairs.asSequence(), tr.names, minCount = 2, maxPerWord = 100, keepNames = true)
        assertTrue("ali" in kept.getValue("gel").map { it.first })
    }

    /** A word the keyboard holds back is no next word, with names kept too; it stays a word before. */
    @Test
    fun aHeldBackWordIsNoNextWordButStaysAWordBefore() {
        val tr = counted("tr")
        val all = NextWordsTool.table("tr", tr.pairs.asSequence(), emptySet(), minCount = 2, maxPerWord = 100, keepNames = true)
        assertTrue("gelsin" in all.getValue("ali").map { it.first })
        val table = NextWordsTool.table("tr", tr.pairs.asSequence(), emptySet(), minCount = 2, maxPerWord = 100, keepNames = true, heldBack = setOf("gelsin", "ali"))
        assertNull(table["gel"]) // its only next word is held back
        assertFalse(table.values.any { list -> list.any { it.first == "gelsin" || it.first == "ali" } })
        assertEquals(all.keys - "gel", table.keys) // `ali` stays a word before: another word follows it too
        assertEquals(listOf("veli'yi"), table.getValue("ali").map { it.first })
    }

    @Test
    fun aWordAlwaysWrittenWithACapitalIsKept() {
        val en = counted("en")
        val table = NextWordsTool.table("en", en.pairs.asSequence(), en.names + "i", minCount = 2, maxPerWord = 100, keepNames = false)
        assertEquals(listOf("gel", "i"), table.getValue("de").map { it.first })
    }

    @Test
    fun theTableKeepsTheMostFrequentPerWord() {
        val tr = counted("tr")
        val table = NextWordsTool.table("tr", tr.pairs.asSequence(), emptySet(), minCount = 2, maxPerWord = 1, keepNames = false)
        assertEquals(listOf("geldim" to 4L), table.getValue("ben"))
        assertTrue(table.values.all { it.size == 1 })
        val common = NextWordsTool.table("tr", tr.pairs.asSequence(), emptySet(), minCount = 3, maxPerWord = 100, keepNames = false)
        assertEquals(listOf("geldim" to 4L), common.getValue("ben"))
    }

    @Test
    fun theCommandsWriteATableTheEngineReads() {
        val folder = Files.createTempDirectory("next-words").toFile()
        try {
            for ((name, language) in listOf("plain.txt" to "tr", "packed.txt.gz" to "en")) {
                val text = File(folder, name)
                if (name.endsWith(".gz")) {
                    GZIPOutputStream(text.outputStream()).bufferedWriter(Charsets.UTF_8).use { writer -> lines.forEach { writer.write(it + "\n") } }
                } else {
                    text.writeText(lines.joinToString("\n"), Charsets.UTF_8)
                }
                val pairs = File(folder, "$language.pairs.tsv")
                val names = File(folder, "$language.names.txt")
                val table = File(folder, "$language.next")
                main(arrayOf("next-count", "--text", text.path, "--language", language, "--pairs-out", pairs.path, "--names-out", names.path, "--min-count", "2"))
                assertTrue(pairs.readLines().contains("<s>\tben\t6"))
                main(arrayOf("next-pack", "--pairs", pairs.path, "--names", names.path, "--language", language, "--out", table.path, "--min-count", "2", "--max-per-word", "100"))
                val read = NextWords.open(ByteBuffer.wrap(table.readBytes()))
                assertEquals(language, read.language)
                assertEquals(listOf("geldim"), read.after("ben", 1))
                assertEquals(listOf("ben", "sen"), read.after(Sentences.START, 5)) // "ali" is a name
                if (language == "en") assertEquals(listOf("gel", "I"), read.after("de", 3))
            }
        } finally {
            folder.deleteRecursively()
        }
    }
}
