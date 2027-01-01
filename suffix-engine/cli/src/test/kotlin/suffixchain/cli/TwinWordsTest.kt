package suffixchain.cli

import kotlin.test.Test
import kotlin.test.assertEquals

class TwinWordsTest {
    private val list = mapOf(
        "har" to 194, "här" to 158, "hår" to 120, "åter" to 146, "äter" to 132, "hjälpa" to 100, "Åsa" to 50, "asa" to 0,
        "Här" to 90, "banan" to 80, "bånän" to 0, "a" to 200, "å" to 180, "kalla-källa" to 10, "källa" to 90, "kalla" to 95,
    )

    @Test
    fun theWordsThatShareTheirPlainSpellingWithAnother() {
        val words = TwinWords.of(list)
        assertEquals(
            listOf("ater:äter:132", "ater:åter:146", "har:har:194", "har:här:158", "har:hår:120", "kalla:kalla:95", "kalla:källa:90"),
            words.map { "${it.plain}:${it.word}:${it.count}" },
        )
    }

    @Test
    fun theLinesAreTabSeparated() {
        assertEquals("ater\täter\t132", TwinWords.lines(TwinWords.of(list))[0])
        assertEquals(TwinWords.of(list).map { it.word }, TwinWords.read(TwinWords.lines(TwinWords.of(list)).asSequence()).map { it.word })
    }
}
