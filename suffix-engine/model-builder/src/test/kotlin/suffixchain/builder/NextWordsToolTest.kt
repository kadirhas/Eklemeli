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
                // the words the keyboard holds back stay in the table, marked
                val held = File(folder, "$language.held-back.txt").also { it.writeText("geldim\nyok\n", Charsets.UTF_8) }
                main(arrayOf("next-pack", "--pairs", pairs.path, "--names", names.path, "--language", language, "--held-back", held.path, "--out", table.path, "--min-count", "2", "--max-per-word", "100"))
                val marked = NextWords.open(ByteBuffer.wrap(table.readBytes()))
                assertEquals(setOf("geldim"), marked.heldBackWords())
                assertEquals(listOf("de"), marked.after("ben", 1)) // the next one in line
                assertEquals(listOf("geldim"), marked.after("ben", 1, heldBack = true))
            }
        } finally {
            folder.deleteRecursively()
        }
    }

    // ---- triples: two words in a row and the word behind them (design 7.33) ----

    private fun NextWordsTool.Counted.of(twoBack: String, before: String, next: String): Long? =
        triples.firstOrNull { it.twoBack == twoBack && it.before == before && it.next == next }?.count

    private fun pairCount(counted: NextWordsTool.Counted): (String, String) -> Long? = { before, next -> counted.of(before, next) }

    @Test
    fun triplesAreCountedInsideASentenceAndAcrossAComma() {
        val tr = NextWordsTool.count({ lines.asSequence() }, "tr", Long.MAX_VALUE, minCount = 2, minTriples = 2)
        assertEquals(3, tr.of("sen", "de", "gel"))
        assertEquals(3, tr.of("de", "gel", "ali")) // read across the comma
        assertEquals(3, tr.of("gel", "ali", "gelsin"))
        assertEquals(2, tr.of("ali", "veli'yi", "gördü"))
        assertEquals(2, tr.of("ben", "de", "ı")) // lowered by the language's rules
        assertEquals(2, tr.of("de", "ı", "gördüm"))
        assertEquals(10, tr.triples.size)
        assertTrue(tr.triples.all { it.count >= 2 })
        assertEquals(2, NextWordsTool.count({ lines.asSequence() }, "en", Long.MAX_VALUE, minCount = 2, minTriples = 2).of("ben", "de", "i"))
    }

    @Test
    fun aSentencesFirstTwoWordsFollowItsStart() {
        val tr = NextWordsTool.count({ lines.asSequence() }, "tr", Long.MAX_VALUE, minCount = 2, minTriples = 2)
        assertEquals(4, tr.of(Sentences.START, "ben", "geldim")) // three times, and once in capitals
        assertEquals(2, tr.of(Sentences.START, "ben", "de"))
        assertEquals(3, tr.of(Sentences.START, "sen", "de"))
        assertEquals(2, tr.of(Sentences.START, "ali", "veli'yi"))
        assertTrue(tr.triples.none { it.before == Sentences.START || it.next == Sentences.START })
    }

    @Test
    fun noTripleCrossesASentenceEndOrARareWord() {
        val tr = NextWordsTool.count({ lines.asSequence() }, "tr", Long.MAX_VALUE, minCount = 2, minTriples = 1)
        assertNull(tr.of("ben", "geldim", "sen")) // a sentence ended between them
        assertNull(tr.of("geldim", "sen", "de"))
        // with words seen three times or more, `veli'yi`, `gördü`, `ı` and `gördüm` are rare: no triple holds one
        val common = NextWordsTool.count({ lines.asSequence() }, "tr", Long.MAX_VALUE, minCount = 3, minTriples = 2)
        assertEquals(
            setOf(
                Triple(Sentences.START, "ben", "geldim"), Triple(Sentences.START, "sen", "de"), Triple("sen", "de", "gel"), Triple("de", "gel", "ali"),
                Triple("gel", "ali", "gelsin"), Triple(Sentences.START, "ben", "de"),
            ),
            common.triples.mapTo(HashSet()) { Triple(it.twoBack, it.before, it.next) },
        )
        // and a triple seen too rarely is left out
        assertNull(NextWordsTool.count({ lines.asSequence() }, "tr", Long.MAX_VALUE, minCount = 2, minTriples = 3).of("ben", "de", "ı"))
    }

    @Test
    fun withoutMinTriplesNoTripleIsCountedAndThePairsAreAsBefore() {
        val without = counted("tr")
        assertEquals(emptyList(), without.triples)
        val with = NextWordsTool.count({ lines.asSequence() }, "tr", Long.MAX_VALUE, minCount = 2, minTriples = 2)
        assertEquals(without.pairs, with.pairs)
        assertEquals(without.names, with.names)
        assertEquals(without.words, with.words)
    }

    @Test
    fun twoWordsTakeTheirTimesFromThePairsAndDropNames() {
        val tr = NextWordsTool.count({ lines.asSequence() }, "tr", Long.MAX_VALUE, minCount = 2, minTriples = 2)
        val two = NextWordsTool.twoWords("tr", tr.triples.asSequence(), pairCount(tr), tr.names, minCount = 2, keepNames = false)
        fun entry(list: List<suffixchain.engine.TwoWords>, twoBack: String, before: String) = list.singleOrNull { it.twoBack == twoBack && it.before == before }
        val start = entry(two, Sentences.START, "ben")!!
        assertEquals(6, start.times) // the sentences that start with `ben`, also the one that ends behind it and one more word
        assertEquals(setOf("geldim" to 4L, "de" to 2L), start.followers.toSet())
        assertEquals(3, entry(two, "sen", "de")!!.times)
        assertEquals(listOf("gelsin" to 3L), entry(two, "gel", "ali")!!.followers) // a name is one of the two words
        assertNull(entry(two, "de", "gel")) // its only follower was the name
        assertNull(entry(two, Sentences.START, "ali"))
        assertNull(entry(two, "ben", "de")) // `ı` is written with a capital: a name in Turkish
        val kept = NextWordsTool.twoWords("tr", tr.triples.asSequence(), pairCount(tr), tr.names, minCount = 2, keepNames = true)
        assertEquals(listOf("ali" to 3L), entry(kept, "de", "gel")!!.followers)
        // English always writes "I" with a capital: it stays a follower there
        val en = NextWordsTool.count({ lines.asSequence() }, "en", Long.MAX_VALUE, minCount = 2, minTriples = 2)
        val english = NextWordsTool.twoWords("en", en.triples.asSequence(), pairCount(en), en.names + "i", minCount = 2, keepNames = false)
        assertEquals(listOf("i" to 2L), entry(english, "ben", "de")!!.followers)
    }

    @Test
    fun aTripleUnderTheLimitAndAnEntryLeftEmptyAreDropped() {
        val tr = NextWordsTool.count({ lines.asSequence() }, "tr", Long.MAX_VALUE, minCount = 2, minTriples = 2)
        val two = NextWordsTool.twoWords("tr", tr.triples.asSequence(), pairCount(tr), tr.names, minCount = 3, keepNames = false)
        assertEquals(
            setOf(Sentences.START to "ben", Sentences.START to "sen", "sen" to "de", "gel" to "ali"),
            two.mapTo(HashSet()) { it.twoBack to it.before },
        )
        assertEquals(listOf("geldim" to 4L), two.single { it.before == "ben" }.followers) // `de` followed twice
        assertTrue(two.all { it.followers.isNotEmpty() })
        // two words whose count the pairs' file does not have are left out
        val missing = NextWordsTool.twoWords("tr", tr.triples.asSequence(), { before, next -> if (before == "sen") null else tr.of(before, next) }, tr.names, 3, false)
        assertEquals(setOf(Sentences.START to "ben", Sentences.START to "sen", "gel" to "ali"), missing.mapTo(HashSet()) { it.twoBack to it.before })
    }

    @Test
    fun aPackedTableAnswersTheTwoWords() {
        val tr = NextWordsTool.count({ lines.asSequence() }, "tr", Long.MAX_VALUE, minCount = 2, minTriples = 2)
        val followers = NextWordsTool.table("tr", tr.pairs.asSequence(), tr.names, minCount = 2, maxPerWord = 100, keepNames = false)
        val two = NextWordsTool.twoWords("tr", tr.triples.asSequence(), pairCount(tr), tr.names, minCount = 2, keepNames = false)
        val bytes = java.io.ByteArrayOutputStream().also { suffixchain.engine.NextWordsWriter.write("tr", followers, emptyMap(), it, twoWords = two) }.toByteArray()
        val table = NextWords.open(ByteBuffer.wrap(bytes))
        assertEquals(listOf("geldim", "de"), table.afterTwo(Sentences.START, "Ben", 3))
        assertEquals(133, table.share(Sentences.START, "ben", "geldim")) // 4 of 6
        assertEquals(67, table.share(Sentences.START, "ben", "de"))
        assertEquals(listOf("gel"), table.afterTwo("sen", "de", 3))
        assertEquals(200, table.share("sen", "de", "gel"))
        assertEquals(two.size, table.twoCount)
        assertEquals(two.sumOf { it.followers.size }, table.tripleCount)
        // the pairs are those of a table without the second level
        val plain = java.io.ByteArrayOutputStream().also { suffixchain.engine.NextWordsWriter.write("tr", followers, emptyMap(), it) }.toByteArray()
        assertEquals(NextWords.open(ByteBuffer.wrap(plain)).pairs().toSet(), table.pairs().toSet())
    }

    @Test
    fun theCommandsCountAndPackTriples() {
        val folder = Files.createTempDirectory("next-words").toFile()
        try {
            val text = File(folder, "plain.txt").also { it.writeText(lines.joinToString("\n"), Charsets.UTF_8) }
            val pairs = File(folder, "tr.pairs.tsv")
            val names = File(folder, "tr.names.txt")
            val triples = File(folder, "tr.triples.tsv")
            val table = File(folder, "tr.next")
            main(arrayOf("next-count", "--text", text.path, "--language", "tr", "--pairs-out", pairs.path, "--names-out", names.path, "--min-count", "2", "--triples-out", triples.path, "--min-triples", "2"))
            assertTrue(triples.readLines().contains("<s>\tben\tgeldim\t4"))
            assertTrue(triples.readLines().contains("sen\tde\tgel\t3"))
            assertEquals(10, triples.readLines().size)
            // the pairs and names are what the command writes without triples
            val pairsAlone = File(folder, "alone.pairs.tsv")
            val namesAlone = File(folder, "alone.names.txt")
            main(arrayOf("next-count", "--text", text.path, "--language", "tr", "--pairs-out", pairsAlone.path, "--names-out", namesAlone.path, "--min-count", "2"))
            assertEquals(pairsAlone.readText(), pairs.readText())
            assertEquals(namesAlone.readText(), names.readText())
            main(arrayOf("next-pack", "--pairs", pairs.path, "--names", names.path, "--language", "tr", "--out", table.path, "--min-count", "2", "--max-per-word", "100", "--triples", triples.path, "--min-triples", "2"))
            val read = NextWords.open(ByteBuffer.wrap(table.readBytes()))
            assertEquals(listOf("geldim", "de"), read.afterTwo(Sentences.START, "ben", 3))
            assertEquals(133, read.share(Sentences.START, "ben", "geldim"))
            assertEquals(listOf("geldim"), read.after("ben", 1))
            // a higher limit keeps fewer, and without --triples the table has no second level
            main(arrayOf("next-pack", "--pairs", pairs.path, "--names", names.path, "--language", "tr", "--out", table.path, "--min-count", "2", "--max-per-word", "100", "--triples", triples.path, "--min-triples", "3"))
            assertEquals(listOf("geldim"), NextWords.open(ByteBuffer.wrap(table.readBytes())).afterTwo(Sentences.START, "ben", 3))
            main(arrayOf("next-pack", "--pairs", pairs.path, "--names", names.path, "--language", "tr", "--out", table.path, "--min-count", "2", "--max-per-word", "100"))
            assertEquals(0, NextWords.open(ByteBuffer.wrap(table.readBytes())).twoCount)
        } finally {
            folder.deleteRecursively()
        }
    }

    // the kept pairs and the order list (design 7.34)
    private val svLines = List(3) { "Jag äter nu. Jag har det, jag har tid. Åter en dag" } + List(2) { "Jag vet det. Han äter Åter" } + "jag var"

    @Test
    fun keptPairsAreTheCutOnesOfAskedWords() {
        val pairs = sequenceOf(
            Triple("jag", "har", 90L), Triple("jag", "vet", 80L), Triple("jag", "äter", 40L), Triple("jag", "var", 30L), Triple("jag", "åter", 3L),
            Triple("jag", "åsa", 25L), Triple("han", "äter", 25L), Triple(Sentences.START, "jaså", 50L), Triple(Sentences.START, "jag", 900L),
        )
        val asked = setOf("äter", "åter", "jaså", "åsa", "har")
        fun kept(maxPerWord: Int, keepNames: Boolean = false) =
            NextWordsTool.kept("sv", pairs, setOf("åsa"), minCount = 20, maxPerWord = maxPerWord, keepNames = keepNames, asked = asked)
        // behind "jag" the two most frequent stay in the table; of the rest the asked words are kept, a name and a rare pair are not
        assertEquals(mapOf("jag" to listOf("äter" to 40L)), kept(2))
        assertEquals(mapOf("jag" to listOf("äter" to 40L, "åsa" to 25L)), kept(2, keepNames = true))
        // with one next word per word: "jaså" is cut behind the start, "äter" behind "han" is the one that stays
        assertEquals(mapOf("jag" to listOf("äter" to 40L), Sentences.START to listOf("jaså" to 50L)), kept(1))
        assertEquals(emptyMap(), kept(100))
        // and the table itself is the one without kept pairs
        val table = NextWordsTool.table("sv", pairs, setOf("åsa"), minCount = 20, maxPerWord = 2, keepNames = false)
        assertEquals(listOf("har", "vet"), table.getValue("jag").map { it.first })
        for ((before, list) in kept(2)) for ((next, _) in list) assertFalse(next in table.getValue(before).map { it.first })
    }

    @Test
    fun timesAreCountedForTheAskedWords() {
        val counted = NextWordsTool.count({ svLines.asSequence() }, "sv", Long.MAX_VALUE, minCount = 4, timesOf = setOf("äter", "åter", "aldrig", "var"))
        assertEquals(mapOf("äter" to 5L, "åter" to 5L, "aldrig" to 0L, "var" to 1L), counted.times)
        // a word under the pairs' limit is counted all the same, and the pairs are the ones without the question
        val plain = NextWordsTool.count({ svLines.asSequence() }, "sv", Long.MAX_VALUE, minCount = 4)
        assertEquals(plain.pairs.toSet(), counted.pairs.toSet())
        assertEquals(plain.names, counted.names)
        assertEquals(emptyMap(), plain.times)
        // the times are of the words that were read
        assertEquals(3L, NextWordsTool.count({ svLines.asSequence() }, "sv", 30, minCount = 1, timesOf = setOf("äter")).times["äter"])
    }

    @Test
    fun theOrderGoesByTimesThenCount() {
        val words = listOf(
            Triple("ater", "åter", 146), Triple("ater", "äter", 132),
            Triple("jasa", "jäsa", 90), Triple("jasa", "jaså", 47),
            Triple("har", "har", 194), Triple("har", "här", 158), Triple("har", "hår", 120),
            Triple("vagar", "vägar", 100), Triple("vagar", "vågar", 120),
            Triple("arlig", "ärlig", 80), Triple("arlig", "årlig", 80),
        )
        val times = mapOf("äter" to 19445L, "åter" to 2903L, "jaså" to 25301L, "jäsa" to 30L, "här" to 9L, "hår" to 8L, "vägar" to 7L, "vågar" to 7L)
        val order = NextWordsTool.order(words, times)
        assertEquals(listOf("äter", "åter"), order["ater"])
        assertEquals(listOf("jaså", "jäsa"), order["jasa"])
        assertNull(order["har"]) // the plain letters are a word of the list: the rule of 7.31 has them
        assertEquals(listOf("vågar", "vägar"), order["vagar"]) // equal times: the higher count
        assertEquals(listOf("ärlig", "årlig"), order["arlig"]) // no times at all and equal counts: by spelling
        assertEquals(setOf("ater", "jasa", "vagar", "arlig"), order.keys)
    }

    @Test
    fun theCommandsKeepPairsAndWriteTheOrderList() {
        val folder = Files.createTempDirectory("next-kept").toFile()
        try {
            val text = File(folder, "sv.txt").also { it.writeText(svLines.joinToString("\n"), Charsets.UTF_8) }
            val twinWords = File(folder, "sv.twin-words.tsv").also { it.writeText("ater\tåter\t146\nater\täter\t132\n", Charsets.UTF_8) }
            val pairs = File(folder, "sv.pairs.tsv")
            val names = File(folder, "sv.names.txt")
            val times = File(folder, "sv.times.tsv")
            NextWordsTool.countCommand(
                listOf("--text", text.path, "--language", "sv", "--pairs-out", pairs.path, "--names-out", names.path, "--min-count", "2",
                    "--times-of", twinWords.path, "--times-out", times.path),
            )
            assertEquals(setOf("åter\t5", "äter\t5"), times.readLines(Charsets.UTF_8).toSet())
            times.writeText("åter\t5\näter\t9\n", Charsets.UTF_8)
            val table = File(folder, "sv.next")
            val order = File(folder, "sv.order")
            NextWordsTool.packCommand(
                listOf("--pairs", pairs.path, "--names", names.path, "--language", "sv", "--out", table.path, "--min-count", "2", "--max-per-word", "1",
                    "--keep-names", "true", "--twin-words", twinWords.path, "--times", times.path, "--order-out", order.path),
            )
            val opened = NextWords.open(ByteBuffer.wrap(table.readBytes()))
            // behind "jag": "har" 6 times stays, "äter" 3 times is cut and kept
            assertEquals(listOf("har"), opened.after("jag", 5))
            assertTrue(opened.isKept("jag", "äter"))
            assertTrue(opened.weight("jag", "äter") > 0)
            assertEquals(listOf("ater\täter\tåter"), order.readLines(Charsets.UTF_8))
        } finally {
            folder.deleteRecursively()
        }
    }
}
