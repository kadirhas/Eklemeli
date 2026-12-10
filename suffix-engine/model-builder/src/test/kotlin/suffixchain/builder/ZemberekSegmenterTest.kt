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

    @Test
    fun namesThatStandAlone() {
        val ankara = segmenter.nameOf("ankara")!!
        assertEquals("Ankara", ankara.spelling)
        assertEquals(NameKind.PLAIN, ankara.kind)
        assertEquals("İstanbul", segmenter.nameOf("istanbul")!!.spelling)
        assertEquals("Hollânda", segmenter.nameOf("hollanda")!!.spelling) // the name list writes it as the text does
        assertEquals(NameKind.DOUBLE, segmenter.nameOf("can")!!.kind)
        assertNull(segmenter.nameOf("ankaraya"))
        assertNull(segmenter.nameOf("buyrun"))
        assertNull(segmenter.nameOf("geldim"))
        // A name that is another name with "-ce" or "-li"; a name that ends in the plural is a place.
        for (word in listOf("türkçe", "ingilizce", "afrikalı")) assertEquals(true, segmenter.nameOf(word)!!.built, word)
        for (word in listOf("ankara", "istanbul", "londra", "sovyetler")) assertEquals(false, segmenter.nameOf(word)!!.built, word)
        assertEquals('\'', segmenter.nameMark)
    }

    @Test
    fun theKindOfAChain() {
        for (ids in listOf(listOf("Dat"), listOf("Loc", "Rel"), listOf("Past"), emptyList())) {
            assertEquals(ChainKind.WITH_MARK, segmenter.chainKind(ids), ids.toString())
        }
        // The letters of "their" after a name are nearly always the plural with an ending ("Türkleri").
        for (ids in listOf(listOf("A3pl", "Dat"), listOf("With"), listOf("Equ"), listOf("P3pl"), listOf("P3pl", "Loc"))) {
            assertEquals(ChainKind.WITHOUT_MARK, segmenter.chainKind(ids), ids.toString())
        }
        for (ids in listOf(listOf("P1sg"), listOf("P2sg", "Gen"))) {
            assertEquals(ChainKind.TYPED_MARK_ONLY, segmenter.chainKind(ids), ids.toString())
        }
    }

    companion object {
        // Loading Zemberek takes a few seconds, so all tests share one instance.
        private val segmenter by lazy { ZemberekSegmenter() }
    }
}
