package suffixchain.builder

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Which words of a counted list become names of the pack. Every word here is made up or a well-known place. */
class NameListTest {
    private class MadeUp(private val names: Map<String, NameReading>, private val words: Set<String> = emptySet()) : Segmenter {
        override val language = "tr"
        override fun segment(word: String): Segmentation? = if (word in words) Segmentation(word, "Noun", emptyList()) else null
        override fun nameOf(word: String): NameReading? = names[word]
    }

    private fun plain(spelling: String) = NameReading(spelling, NameKind.PLAIN)

    private fun double(spelling: String) = NameReading(spelling, NameKind.DOUBLE)

    @Test
    fun aPlainNameNeedsTheLeastCount() {
        val segmenter = MadeUp(mapOf("ankara" to plain("Ankara"), "ordu" to plain("Ordu")))
        val names = NameList.build(mapOf("ankara" to 50L, "ordu" to 49L, "masa" to 900L), segmenter, minCount = 50, struck = emptySet())
        assertEquals(listOf("ankara"), names.map { it.letters })
        assertEquals("Ankara", names[0].spelling)
        assertEquals(50, names[0].count)
        assertFalse(names[0].onlyTypedMark)
    }

    @Test
    fun aDoubleWordIsListedWhateverItsCount() {
        val names = NameList.build(mapOf("can" to 3L), MadeUp(mapOf("can" to double("Can"))), minCount = 50, struck = emptySet())
        assertEquals(listOf("can"), names.map { it.letters })
        assertTrue(names[0].onlyTypedMark)
        assertEquals(3, names[0].count)
    }

    @Test
    fun aStruckNameIsLeftOut() {
        val segmenter = MadeUp(mapOf("aber" to plain("Aber"), "ankara" to plain("Ankara"), "taki" to double("Taki")))
        val names = NameList.build(mapOf("aber" to 900L, "ankara" to 600L, "taki" to 70L), segmenter, minCount = 50, struck = setOf("aber", "taki"))
        assertEquals(listOf("ankara"), names.map { it.letters })
    }

    @Test
    fun aNameOfOneLetterIsNotListed() {
        val names = NameList.build(mapOf("a" to 900L, "ab" to 900L), MadeUp(mapOf("a" to plain("A"), "ab" to plain("Ab"))), minCount = 50, struck = emptySet())
        assertEquals(listOf("ab"), names.map { it.letters })
    }

    @Test
    fun aWordWithADigitIsNotListed() {
        val segmenter = MadeUp(mapOf("a4" to plain("A4"), "ab'c" to plain("Ab'c"), "ankara" to plain("Ankara")))
        val names = NameList.build(mapOf("a4" to 900L, "ab'c" to 900L, "ankara" to 600L), segmenter, minCount = 50, struck = emptySet())
        assertEquals(listOf("ankara"), names.map { it.letters })
    }

    @Test
    fun aPlainNameThatIsAlsoAFormOfThePackIsDouble() {
        val segmenter = MadeUp(mapOf("deniz" to plain("Deniz"), "ankara" to plain("Ankara")), words = setOf("deniz"))
        val names = NameList.build(mapOf("deniz" to 20L, "ankara" to 600L), segmenter, minCount = 50, struck = emptySet())
        assertEquals(listOf("ankara", "deniz"), names.map { it.letters })
        assertFalse(names[0].onlyTypedMark)
        assertTrue(names[1].onlyTypedMark)
    }

    @Test
    fun aSpellingThatIsNotTheWordWithCapitalsIsNotListed() {
        val segmenter = MadeUp(mapOf("ankara" to plain("Ankara"), "abd" to plain("A.B.D."), "istanbul" to plain("İstanbul")))
        val names = NameList.build(mapOf("ankara" to 600L, "abd" to 900L, "istanbul" to 1900L), segmenter, minCount = 50, struck = emptySet())
        assertEquals(listOf("ankara", "istanbul"), names.map { it.letters })
    }

    @Test
    fun theCandidatesSayWhyAWordIsOrIsNotListed() {
        val segmenter = MadeUp(mapOf("ankara" to plain("Ankara"), "ordu" to plain("Ordu"), "aber" to plain("Aber"), "can" to double("Can")))
        val counts = mapOf("ankara" to 600L, "ordu" to 49L, "aber" to 900L, "can" to 3000L, "masa" to 5L)
        val candidates = NameList.candidates(counts, segmenter)
        assertEquals(listOf("can", "aber", "ankara", "ordu"), candidates.map { it.letters }) // most frequent first
        assertEquals(listOf(NameKind.DOUBLE, NameKind.PLAIN, NameKind.PLAIN, NameKind.PLAIN), candidates.map { it.kind })
        val lines = NameList.table(candidates, minCount = 50, struck = setOf("aber"))
        assertEquals(listOf("can\tCan\t3000\tdouble\t1", "aber\tAber\t900\tplain\tstruck", "ankara\tAnkara\t600\tplain\t1", "ordu\tOrdu\t49\tplain\t0"), lines)
    }

    @Test
    fun theStruckNamesFileHasOneNameALineAndComments() {
        val struck = NameList.readStruck(sequenceOf("# names struck by hand", "aber # not a name", "", "  taki\t# not a name", "#naber"))
        assertEquals(setOf("aber", "taki"), struck)
    }

    @Test
    fun aSpellingWithACircumflexIsWrittenAsTheWordIs() {
        // The lexicon spells the country with a circumflex that the text does not write.
        val segmenter = MadeUp(mapOf("hollanda" to plain("Hollânda"), "lâle" to plain("Lâle"), "kazim" to plain("Kâzım")))
        val names = NameList.build(mapOf("hollanda" to 900L, "lâle" to 80L, "kazim" to 70L), segmenter, minCount = 50, struck = emptySet())
        assertEquals(listOf("hollanda" to "Hollanda", "lâle" to "Lâle"), names.map { it.letters to it.spelling })
    }

    @Test
    fun aNameBuiltFromAnotherTakesNoMark() {
        val segmenter = MadeUp(mapOf("türkçe" to NameReading("Türkçe", NameKind.PLAIN, built = true), "ankara" to plain("Ankara")))
        val names = NameList.build(mapOf("türkçe" to 900L, "ankara" to 80L), segmenter, minCount = 50, struck = emptySet())
        assertEquals(listOf("ankara" to false, "türkçe" to true), names.map { it.letters to it.noMark })
        // A name that only looks built keeps the mark; so does a double word, which is read only behind a typed mark.
        val counts = mapOf("maurice" to 90L, "çinli" to 70L)
        val looksBuilt = MadeUp(mapOf("maurice" to NameReading("Maurice", NameKind.PLAIN, built = true), "çinli" to NameReading("Çinli", NameKind.DOUBLE, built = true)))
        assertEquals(listOf(false, false), NameList.build(counts, looksBuilt, minCount = 50, struck = emptySet(), withMark = setOf("maurice")).map { it.noMark })
    }
}
