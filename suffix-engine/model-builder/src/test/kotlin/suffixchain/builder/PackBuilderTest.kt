package suffixchain.builder

import suffixchain.engine.PackEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PackBuilderTest {
    /** Knows a handful of words; everything else is unknown, as a real analyser would report. */
    private val segmenter = object : Segmenter {
        override val language = "tr"
        private val known = mapOf(
            "kitap" to Segmentation("kitap", "Noun", emptyList()),
            "kitabı" to Segmentation("kitap", "Noun", listOf(Piece("Acc", "ı"))),
            "geleceğim" to Segmentation("gel", "Verb", listOf(Piece("Fut", "eceğ"), Piece("A1sg", "im"))),
            "gelicem" to Segmentation("gel", "Verb", listOf(Piece("Fut", "ice"), Piece("A1sg", "m"))),
        )
        override fun segment(word: String): Segmentation? = known[word]
    }

    private fun build(vararg words: Pair<String, Long>, minCount: Long = 1): List<PackEntry> =
        PackBuilder.build(words.asSequence(), segmenter, minCount)

    @Test
    fun keysAreLemmaWithWordTypeThenSuffixIds() {
        assertEquals(
            listOf(PackEntry("kitap#Noun", listOf("Acc"), "kitabı", 7)),
            build("kitabı" to 7L),
        )
    }

    @Test
    fun twoSpellingsOfOneKeyAreBothKept() {
        // "gelicem" is the colloquial spelling of "geleceğim". The rarer spelling must stay
        // typeable, so it becomes an entry of its own instead of disappearing into the other.
        assertEquals(
            listOf(
                PackEntry("gel#Verb", listOf("Fut", "A1sg"), "geleceğim", 20),
                PackEntry("gel#Verb~gelicem", emptyList(), "gelicem", 5),
            ),
            build("gelicem" to 5L, "geleceğim" to 20L),
        )
    }

    @Test
    fun theSameWordTwiceAddsItsCounts() {
        assertEquals(listOf(PackEntry("kitap#Noun", emptyList(), "kitap", 9)), build("kitap" to 4L, "kitap" to 5L))
    }

    @Test
    fun wordsBelowMinCountAreLeftOut() {
        assertEquals(listOf("kitap"), build("kitap" to 3L, "kitabı" to 2L, minCount = 3).map { it.surface })
    }

    @Test
    fun wordsWithNonLettersAndUnknownWordsAreSkipped() {
        assertTrue(build("kitap2" to 9L, "kitap'ı" to 9L, "qwrtz" to 9L).isEmpty())
    }

    @Test
    fun capitalsAreLoweredWithTheLanguagesRules() {
        assertEquals(listOf("kitap"), build("KİTAP" to 1L).map { it.surface })
    }
}
