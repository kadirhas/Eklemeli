package suffixchain.builder

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ZemberekSegmenterTest {
    private fun surfaces(word: String) = segmenter.segment(word)!!.pieces.map { it.surface }

    @Test
    fun splitsAVerbIntoStemAndSuffixes() {
        val result = segmenter.segment("yapacaklar")!!
        assertEquals("yap", result.lemma)
        assertEquals("Verb", result.pos)
        assertEquals(listOf("acak", "lar"), result.pieces.map { it.surface })
    }

    @Test
    fun lemmaIsTheDictionaryFormEvenWhenTheStemSoftens() {
        val result = segmenter.segment("kitabı")!!
        assertEquals("kitap", result.lemma)
        assertEquals(listOf("ı"), result.pieces.map { it.surface })
    }

    @Test
    fun aBareStemHasNoPieces() {
        assertEquals(emptyList(), surfaces("kitap"))
        assertEquals(emptyList(), surfaces("yap"))
    }

    @Test
    fun everyPieceHasAnIdAndANonEmptySurface() {
        for (piece in segmenter.segment("yapacaklarınızdandı")!!.pieces) {
            assert(piece.id.isNotEmpty() && piece.surface.isNotEmpty()) { piece.toString() }
        }
        assertEquals("yapacaklarınızdandı", "yap" + surfaces("yapacaklarınızdandı").joinToString(""))
    }

    @Test
    fun unknownWordsAndProperNounsAreNotSegmented() {
        assertNull(segmenter.segment("qwrtz"))
        assertNull(segmenter.segment("ankara"))
    }

    @Test
    fun theTurkishSegmenterNamesItsPlainLetters() {
        assertEquals(
            mapOf('c' to "ç", 'g' to "ğ", 'i' to "ı", 'o' to "ö", 's' to "ş", 'u' to "ü"),
            segmenter.plainLetters,
        )
    }

    companion object {
        // Loading Zemberek takes a few seconds, so all tests share one instance.
        private val segmenter by lazy { ZemberekSegmenter() }
    }
}
