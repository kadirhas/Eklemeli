package suffixchain.cli

import suffixchain.engine.NextWords
import suffixchain.engine.NextWordsWriter
import suffixchain.engine.Sentences
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertEquals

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

    private fun word(written: String, before: String?, typed: String = written, kept: Boolean = true, language: String? = "sv", stay: Int = 0) =
        WrittenWord(stay, "app", written, before == Sentences.START, kept, readAsPack = null, typed = typed, recordedLanguage = language, before = before)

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
}
