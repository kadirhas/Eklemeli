package suffixchain.cli

import suffixchain.engine.NextWords
import suffixchain.engine.NextWordsWriter
import suffixchain.engine.Sentences
import suffixchain.engine.TwinOrder
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlin.test.Test
import suffixchain.engine.FixRule
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TwinReportTest {
    /** A made-up Swedish list, with the counts the design names where it names them. */
    private val swedish = mapOf(
        "har" to 194, "här" to 158, "ar" to 105, "är" to 205, "år" to 182, "jag" to 200, "det" to 210, "hjälpa" to 150,
        "måla" to 100, "mäla" to 80, "bil" to 120, "han" to 180, "var" to 220, "da" to 60, "då" to 190,
        "a" to 150, "å" to 137,
    )
    private val turkish = mapOf("han" to 150, "var" to 200, "da" to 180, "ben" to 200, "sana" to 170)
    private val english = mapOf("the" to 220)

    private val table: NextWords = run {
        val pairs = listOf(
            Triple("det", "här", 500L), Triple("det", "har", 100L), Triple("jag", "är", 900L), Triple("jag", "har", 800L),
            Triple(Sentences.START, "jag", 1000L), Triple("han", "är", 700L), Triple("var", "då", 300L),
        )
        val out = ByteArrayOutputStream()
        NextWordsWriter.write("sv", pairs.groupBy({ it.first }, { it.second to it.third }), emptyMap(), out)
        NextWords.open(ByteBuffer.wrap(out.toByteArray()))
    }

    private fun counts(word: String): Map<String, Int> {
        val found = LinkedHashMap<String, Int>()
        swedish[word.lowercase()]?.let { found["sv"] = it }
        turkish[word.lowercase()]?.let { found["tr"] = it }
        english[word.lowercase()]?.let { found["en"] = it }
        return found
    }

    private fun bench() = TwinBench(swedish, table, ::counts, listOf("tr", "en"))

    private fun swedishRows(vararg sentences: List<String>) = TwinReport.swedish(sentences.asSequence(), bench())

    @Test fun `a marked word typed plain is counted as today's wrong word and as right under the rule`() {
        val rows = swedishRows(listOf("Jag", "är"))
        assertEquals(2, rows.words)
        assertEquals(1, rows.choices)
        assertEquals(1, rows.today)
        assertEquals(0, rows.missed + rows.changed + rows.wrongTwin)
    }

    @Test fun `a marked word the rule leaves plain and one it writes as the other twin`() {
        // behind "bil" the table says nothing and "är" is the most common: "år" becomes the wrong twin
        val rows = swedishRows(listOf("bil", "år"), listOf("jag", "här"))
        assertEquals(2, rows.choices)
        assertEquals(2, rows.today)
        assertEquals(1, rows.wrongTwin)
        // "har" follows "jag" more often than "här"
        assertEquals(1, rows.missed)
        assertEquals(longArrayOf(1, 1, 1).toList(), rows.spellings.getValue("har").toList())
    }

    @Test fun `a right plain word the rule changes is counted as changed`() {
        val rows = swedishRows(listOf("det", "har"))
        assertEquals(1, rows.choices)
        assertEquals(0, rows.today)
        assertEquals(1, rows.changed)
    }

    @Test fun `letters that are no word go to the corrector's count and are no wrong word`() {
        val rows = swedishRows(listOf("jag", "måla"), listOf("jag", "hjälpa"))
        // "hjälpa" has one spelling in the list: no choice to make
        assertEquals(1, rows.choices)
        assertEquals(1, rows.toCorrector)
        assertEquals(0, rows.today + rows.missed + rows.changed + rows.wrongTwin)
    }

    @Test fun `a marked word the rule is not asked about stays plain and is a wrong word`() {
        // a lone letter is never asked about: "å" typed as "a" stays, and no corrector touches a list word
        val rows = swedishRows(listOf("jag", "å"), listOf("jag", "a"))
        assertEquals(2, rows.choices)
        assertEquals(1, rows.today)
        assertEquals(1, rows.missed)
        assertEquals(1, rows.wrong)
        assertEquals(0, rows.toCorrector)
        assertEquals(longArrayOf(2, 1, 1).toList(), rows.spellings.getValue("a").toList())
    }

    @Test fun `the narrow place writes the second word behind a clearly Swedish first one`() {
        val rows = swedishRows(listOf("jag", "är"), listOf("han", "är"), listOf("det", "har"))
        // "han" is a Turkish word too: nothing is written behind it without the reading
        assertEquals(1, rows.narrowRight)
        assertEquals(1, rows.narrowWrong)
    }

    @Test fun `an offer is counted at the complete word and at each key`() {
        val rows = swedishRows(listOf("jag", "har"))
        assertEquals(1, rows.offersAtWord)
        assertEquals(6, rows.keys)
        assertEquals(1, rows.offersAtKey)
    }

    @Test fun `Turkish text behind a word that is not clearly Swedish is never changed and shows no twin at any key`() {
        val rows = TwinReport.other(sequenceOf(listOf("Ben", "var"), listOf("han", "da"), listOf("var", "da"), listOf("sana", "var")), bench())
        assertEquals(8, rows.words)
        assertEquals(0, rows.changed)
        assertEquals(0, rows.wordsWithTwinOnBar)
    }

    @Test fun `other text behind a clearly Swedish word with a pair is counted as changed`() {
        val rows = TwinReport.other(sequenceOf(listOf("jag", "ar"), listOf("jag", "har")), bench())
        assertEquals(1, rows.changed)
        // "har" keeps its letters: no twin has a pair behind "jag", so nothing is shown either
        assertEquals(1, rows.wordsWithTwinOnBar)
        assertEquals(mapOf("jag ar -> är" to 1L), rows.examples)
    }

    private fun word(
        written: String, before: String?, typed: String = written, kept: Boolean = true, language: String? = "sv", stay: Int = 0,
        by: String? = null, tapped: Boolean = false, cursorInside: Boolean = false,
    ) = WrittenWord(
        stay, "app", written, before == Sentences.START, kept, readAsPack = null, typed = typed, recordedLanguage = language, before = before,
        by = by, tapped = tapped, cursorInside = cursorInside,
    )

    @Test fun `a recording's Swedish row follows a word to what stood there in the end`() {
        val words = listOf(
            word("jag", Sentences.START), word("ar", "jag", kept = false), word("är", "jag"),
            word("det", "är"), word("har", "det"),
        )
        val rows = TwinReport.recordings(words, listOf("sv", null, "sv", "sv", "sv"), bench())
        assertEquals(4, rows.swedishWords)
        assertEquals(2, rows.written)
        assertEquals(1, rows.endedWithTwin)
        assertEquals(1, rows.keptPlainChanged)
        assertEquals(0, rows.keptOther)
    }

    @Test fun `a recording's kept Turkish word that the rule changes is counted`() {
        val words = listOf(
            word("jag", Sentences.START, language = "tr"), word("ar", "jag", language = "tr"), word("var", "ar", language = "tr"),
            // a sentence the keyboard read as Swedish and hindsight takes as Turkish: the recorded reading decides what the rule does
            word("da", "var", language = "sv"),
        )
        val rows = TwinReport.recordings(words, listOf("tr", "tr", "tr", "tr"), bench())
        assertEquals(4, rows.keptOther)
        assertEquals(2, rows.changedOther)
        assertEquals(0, rows.swedishWords)
    }

    @Test fun `an older recording goes by the pack's sentence and then by hindsight`() {
        val pack = WrittenWord(0, "app", "ar", false, true, readAsPack = true, typed = "ar", recordedLanguage = null, before = "jag")
        val other = WrittenWord(0, "app", "ar", false, true, readAsPack = false, typed = "ar", recordedLanguage = null, before = "bil")
        val rows = TwinReport.recordings(listOf(pack, other), listOf("sv", "sv"), bench())
        // read as the pack's language: only the narrow place, and "jag" has the pair; not the pack's: hindsight says Swedish
        assertEquals(2, rows.written)
    }

    // ---- letters that are a word nowhere, and the kept pairs (design 7.34) ----

    private val withTwins = swedish + mapOf("åter" to 146, "äter" to 132)
    private val order = TwinOrder.read(sequenceOf("ater\täter\tåter"))

    private fun tableOf(pairs: List<Triple<String, String, Long>>, kept: Map<String, List<Pair<String, Long>>> = emptyMap()): NextWords {
        val out = ByteArrayOutputStream()
        NextWordsWriter.write("sv", pairs.groupBy({ it.first }, { it.second to it.third }), emptyMap(), out, kept = kept)
        return NextWords.open(ByteBuffer.wrap(out.toByteArray()))
    }

    private val basePairs = listOf(
        Triple("det", "här", 500L), Triple("det", "har", 100L), Triple("jag", "är", 900L), Triple("jag", "har", 800L), Triple(Sentences.START, "jag", 1000L),
    )

    @Test fun `letters that are no word are counted with the corrector's model`() {
        val bench = TwinBench(withTwins, tableOf(basePairs + Triple("jag", "äter", 400L)), ::counts, listOf("tr", "en"), order = order)
        assertEquals("åter", bench.corrector("ater"))
        assertEquals("måla", bench.corrector("mala"))
        assertEquals("hjälpa", bench.corrector("hjalpa"))
        assertEquals(null, bench.corrector("bil"))
        assertTrue(bench.isWordNowhere("ater"))
        assertFalse(bench.isWordNowhere("har"))
        assertFalse(bench.isWordNowhere("sana"))
        val rows = TwinReport.swedish(
            sequenceOf(listOf("jag", "äter"), listOf("bil", "åter"), listOf("bil", "äter"), listOf("jag", "hjälpa"), listOf("jag", "måla")), bench,
        )
        // the model of today writes åter and måla, the higher counts: two of the three "äter" are wrong
        // the rule: a pair behind "jag", the order list behind "bil" (which makes the one "åter" wrong), the count for "mala"
        assertEquals(4, rows.noWord)
        assertEquals(2, rows.noWordToday)
        assertEquals(1, rows.noWordWrong)
        assertEquals(listOf(3L, 2L, 1L), rows.noWordSpellings.getValue("ater").toList())
        assertEquals(listOf(1L, 0L, 0L), rows.noWordSpellings.getValue("mala").toList())
        assertEquals(setOf("ater", "mala"), rows.noWordSpellings.keys)
        // the rows of 7.31 do not count them as wrong words
        assertEquals(0, rows.today + rows.wrong)
        assertEquals(4, rows.toCorrector)
        // the other twin stands on the bar beside the written one: an offer at each of the four complete words
        assertEquals(4, rows.offersAtWord)
    }

    @Test fun `without a corrector's correction the report's older rows are asked as before`() {
        val old = TwinBench(withTwins, tableOf(basePairs), ::counts, listOf("tr", "en"), FixRule.KEYBOARD.withMarkedTwins(), order)
        val rows = TwinReport.swedish(sequenceOf(listOf("jag", "äter"), listOf("bil", "åter")), old)
        // the rule of 0.24.0 is not asked about such letters: the corrector's word stands
        assertEquals(2, rows.noWord)
        assertEquals(1, rows.noWordToday)
        assertEquals(1, rows.noWordWrong)
        assertEquals(0, rows.offersAtWord)
    }

    @Test fun `a kept pair that decides is named`() {
        val kept = mapOf("det" to listOf("äter" to 40L), "bil" to listOf("år" to 30L))
        val bench = TwinBench(withTwins, tableOf(basePairs, kept), ::counts, listOf("tr", "en"), order = TwinOrder.NONE)
        val rows = TwinReport.swedish(
            sequenceOf(listOf("det", "äter"), listOf("det", "äter"), listOf("det", "här"), listOf("bil", "år"), listOf("bil", "äter"), listOf("det", "åter")), bench,
        )
        // "det här" is a pair of the 100; "bil äter" has no pair and goes by the count; "det åter" is decided wrong by the kept pair
        assertEquals(mapOf("det ater -> äter" to 2L, "bil ar -> år" to 1L), rows.keptDecided)
        assertEquals(0, rows.wrong)
        assertEquals(2, rows.noWordWrong)
    }

    @Test fun `the recordings' cases follow a taken-back word to a tap`() {
        val bench = TwinBench(withTwins, tableOf(basePairs), ::counts, listOf("tr", "en"), order = order)
        val words = listOf(
            word("jag", Sentences.START, by = "typed"),
            // taken back and tapped as the other twin: what stood there in the end
            word("åter", "jag", typed = "ater", kept = false, by = "heliboard"),
            word("äter", "jag", typed = "ater", by = "pick", tapped = true),
            // kept as the corrector wrote it: a kept word changed
            word("åter", "bil", typed = "ater", by = "heliboard"),
            // kept, and the cursor stood in it later: cannot be followed
            word("åter", "bil", typed = "ater", by = "heliboard", cursorInside = true),
            // one twin only, and a twin that was tapped: no cases
            word("hjälpa", "jag", typed = "hjalpa", by = "heliboard"),
            word("äter", "bil", typed = "ater", by = "pick"),
            // the corrector wrote what the rule writes
            word("äter", "bil", typed = "ater", by = "heliboard"),
            // other letters: the higher count is the other twin
            word("mäla", "bil", typed = "mala", by = "heliboard"),
            // taken back twice, then typed with its key
            word("Åter", "bil", typed = "Ater", kept = false, by = "heliboard"),
            word("åter", "bil", typed = "ater", kept = false, by = "heliboard"),
            word("äter", "bil", by = "typed"),
            // taken back and left as another word
            word("åter", "bil", typed = "ater", kept = false, by = "heliboard"),
            word("ater", "bil", by = "typed"),
        )
        val truth = List(words.count { !it.tapped }) { "sv" }
        val rows = TwinReport.recordings(words, truth, bench, case = "ater")
        assertEquals(listOf(8, 7, 3, 2, 1, 1), rows.cases.let { listOf(it.found, it.changed, it.ended, it.kept, it.cursor, it.other) })
        assertEquals(listOf(7, 6, 3, 1, 1, 1), rows.named!!.let { listOf(it.found, it.changed, it.ended, it.kept, it.cursor, it.other) })
        assertEquals(7, rows.named!!.firstInOrder)
        assertEquals(7, rows.cases.firstInOrder) // "mala" is not in the order list
        assertEquals(null, TwinReport.recordings(words, truth, bench).named)
        // the tapped word is no word line of the older rows
        assertEquals(13, rows.swedishWords + words.count { !it.tapped && !it.kept })
        // under the rule of 0.24.0 there are no cases
        val old = TwinBench(withTwins, tableOf(basePairs), ::counts, listOf("tr", "en"), FixRule.KEYBOARD.withMarkedTwins(), order)
        assertEquals(0, TwinReport.recordings(words, truth, old, case = "ater").cases.found)
    }

    @Test fun `a case kept in a Turkish sentence and changed counts for the kept words of other languages`() {
        val bench = TwinBench(withTwins, tableOf(basePairs), ::counts, listOf("tr", "en"), order = order)
        val words = listOf(word("ben", Sentences.START, language = "tr"), word("åter", "ben", typed = "ater", language = "tr", by = "heliboard"), word("var", "åter", language = "tr"))
        val rows = TwinReport.recordings(words, listOf("tr", "tr", "tr"), bench)
        assertEquals(3, rows.keptOther)
        assertEquals(1, rows.changedOther)
        assertEquals(1, rows.cases.kept)
    }

    @Test fun `the row of 7_31 follows a taken-back word to a tap too`() {
        val words = listOf(
            word("jag", Sentences.START), word("ar", "jag", kept = false), word("är", "jag", typed = "ar", by = "pick", tapped = true), word("det", "är"),
        )
        val rows = TwinReport.recordings(words, listOf("sv", null, "sv"), bench())
        assertEquals(1, rows.written)
        assertEquals(1, rows.endedWithTwin)
    }
}
