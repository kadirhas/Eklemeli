package suffixchain.engine

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NextWordsTest {
    private fun bytes(
        language: String, vararg pairs: Triple<String, String, Long>, shown: Map<String, String> = emptyMap(), heldBack: Set<String> = emptySet(),
    ): ByteArray {
        val followers = pairs.groupBy({ it.first }, { it.second to it.third })
        return ByteArrayOutputStream().also { NextWordsWriter.write(language, followers, shown, it, heldBack) }.toByteArray()
    }

    private fun table(
        language: String, vararg pairs: Triple<String, String, Long>, shown: Map<String, String> = emptyMap(), heldBack: Set<String> = emptySet(),
    ) = NextWords.open(ByteBuffer.wrap(bytes(language, *pairs, shown = shown, heldBack = heldBack)))

    private val trPairs = arrayOf(
        Triple("çok", "güzel", 900L), Triple("çok", "iyi", 2000L), Triple("çok", "gü", 30L), Triple("çok", "geç", 400L),
        Triple("ışık", "var", 50L), Triple(Sentences.START, "ben", 5000L), Triple(Sentences.START, "bu", 7000L),
    )
    private val tr = table("tr", *trPairs)
    private val en = table(
        "en", Triple("when", "i", 900L), Triple("when", "i'm", 300L), Triple("when", "it", 500L), Triple("i", "am", 100L),
        shown = mapOf("i" to "I", "i'm" to "I'm"),
    )

    @Test fun theMostFrequentWordsComeFirst() = assertEquals(listOf("iyi", "güzel", "geç"), tr.after("çok", 3))

    @Test fun theLimitHolds() = assertEquals(listOf("iyi"), tr.after("çok", 1))

    @Test fun aPairsWeightIsWhatTheWriterStored() {
        assertEquals(NextWordsWriter.weight(2000), tr.weight("çok", "iyi"))
        assertEquals(NextWordsWriter.weight(7000), tr.weight(Sentences.START, "bu"))
        assertEquals(NextWordsWriter.weight(2000), tr.weight("ÇOK", "İYİ"))
        assertTrue(tr.weight("çok", "iyi") > tr.weight("çok", "güzel"))
    }

    @Test fun aPairTheTableLacksWeighsNothing() {
        assertEquals(0, tr.weight("çok", "var"))
        assertEquals(0, tr.weight("çok", "yok"))
        assertEquals(0, tr.weight("yok", "iyi"))
        assertEquals(0, tr.weight("çok", Sentences.START))
        assertEquals(0, NextWordGuesses(listOf(tr)).weight("sv", "çok", "iyi"))
        assertEquals(NextWordsWriter.weight(2000), NextWordGuesses(listOf(tr)).weight("tr", "çok", "iyi"))
    }

    /**
     * A word the keyboard holds back while "Block offensive words" is on is in the table with a
     * mark: it is a next word only for who asks for such words too, and a word before for all.
     */
    @Test
    fun aHeldBackWordComesOnlyWhenAskedFor() {
        val marked = table("tr", *trPairs, heldBack = setOf("iyi", "gü", "ışık", "yok"))
        assertEquals(listOf("güzel", "geç"), marked.after("çok", 3))
        assertEquals(listOf("iyi", "güzel", "geç"), marked.after("çok", 3, heldBack = true))
        assertEquals(listOf("güzel", "geç"), marked.after("çok", 5, "g"))
        assertEquals(listOf("güzel", "geç", "gü"), marked.after("çok", 5, "g", heldBack = true))
        assertEquals(listOf("var"), marked.after("ışık", 3)) // typed by the user: its next words come
        assertEquals(setOf("iyi", "gü", "ışık"), marked.heldBackWords()) // `yok` is no word of the table
        assertEquals(emptySet(), tr.heldBackWords())
        assertEquals(tr.after("çok", 3), tr.after("çok", 3, heldBack = true))
    }

    /** For checking a table that ships: every word it can offer, whatever stands before. */
    @Test
    fun everyWordThatFollowsAnotherIsListed() {
        assertEquals(setOf("güzel", "iyi", "gü", "geç", "var", "ben", "bu"), tr.followers())
        assertEquals(setOf("i", "i'm", "it", "am"), en.followers())
    }

    /** For the PC: every pair of the file with its weight, so that a table built anew can be compared with the one that shipped. */
    @Test
    fun everyPairIsWalked() {
        val small = table("tr", Triple("çok", "iyi", 2000L), Triple("çok", "geç", 400L), Triple("ışık", "var", 50L), Triple(Sentences.START, "bu", 7000L))
        assertEquals(
            setOf(
                Triple("çok", "iyi", NextWordsWriter.weight(2000)), Triple("çok", "geç", NextWordsWriter.weight(400)),
                Triple("ışık", "var", NextWordsWriter.weight(50)), Triple(Sentences.START, "bu", NextWordsWriter.weight(7000)),
            ),
            small.pairs().toSet(),
        )
        assertEquals(4, small.pairs().count())
    }

    @Test fun typedLettersNarrowTheWords() = assertEquals(listOf("güzel", "geç", "gü"), tr.after("çok", 5, "g"))

    @Test fun aWordIsLongerThanTheTypedLetters() = assertEquals(listOf("güzel"), tr.after("çok", 5, "gü"))

    @Test
    fun theWordBeforeIsLoweredByTheLanguagesRules() {
        assertEquals(listOf("var"), tr.after("IŞIK", 3))
        assertEquals(listOf("iyi"), tr.after("Çok", 1))
        assertEquals(listOf("am"), en.after("I", 3))
        assertEquals(listOf("sedan"), table("sv", Triple("år", "sedan", 10L)).after("ÅR", 1))
    }

    @Test
    fun typedCapitalsFindTheWord() {
        assertEquals(listOf("güzel", "geç", "gü"), tr.after("çok", 5, "G"))
        assertEquals(listOf("I", "it", "I'm"), en.after("when", 5, ""))
        assertEquals(listOf("it", "I'm"), en.after("when", 5, "I"))
    }

    @Test fun theStartOfASentenceHasItsWords() = assertEquals(listOf("bu", "ben"), tr.after(Sentences.START, 3))

    @Test
    fun aWordTheTableLacksHasNothing() {
        assertFalse(tr.has("zzz"))
        assertEquals(emptyList(), tr.after("zzz", 3))
        assertTrue(tr.has("çok"))
        assertTrue(tr.has("ÇOK"))
        assertTrue(tr.has(Sentences.START))
    }

    @Test
    fun aNextWordNeedNotHaveWordsBehindIt() {
        assertFalse(tr.has("güzel"))
        assertEquals(emptyList(), tr.after("güzel", 3))
    }

    @Test
    fun theTableSaysWhatItHolds() {
        assertEquals("tr", tr.language)
        assertEquals(7, tr.pairCount)
        assertEquals(9, tr.wordCount)
    }

    @Test
    fun aTableWithoutSentenceStartsAnswersNothingThere() {
        val small = table("tr", Triple("çok", "iyi", 3L))
        assertFalse(small.has(Sentences.START))
        assertEquals(emptyList(), small.after(Sentences.START, 3))
    }

    @Test
    fun aFileCutShortIsRefused() {
        val whole = bytes("tr", *trPairs)
        for (cut in listOf(0, 3, 9, whole.size / 2, whole.size - 1)) {
            assertFailsWith<IllegalArgumentException>("cut at $cut") { NextWords.open(ByteBuffer.wrap(whole, 0, cut).slice()) }
        }
    }

    @Test
    fun aFileWithANumberOutOfPlaceIsRefused() {
        val whole = bytes("tr", *trPairs)
        // the last pair names a word the table does not have
        val broken = whole.copyOf().also { it[it.size - 4] = 0x7F }
        assertFailsWith<IllegalArgumentException> { NextWords.open(ByteBuffer.wrap(broken)) }
    }

    @Test
    fun anotherFileIsRefused() {
        assertFailsWith<IllegalArgumentException> { NextWords.open(ByteBuffer.wrap("not a table of word pairs".toByteArray())) }
    }

    @Test
    fun aThousandQuestionsTakeLessThanAMillisecondEach() {
        val words = List(2000) { "w" + it.toString(26).map { digit -> 'a' + digit.digitToInt(26) }.joinToString("") }
        val followers = words.associateWith { word -> List(100) { words[(word.hashCode().mod(1900)) + it] to (1000L - it) } }
        val big = NextWords.open(ByteBuffer.wrap(ByteArrayOutputStream().also { NextWordsWriter.write("en", followers, emptyMap(), it) }.toByteArray()))
        repeat(200) { big.after(words[it], 3, "w") } // warm
        val start = System.nanoTime()
        var found = 0
        repeat(1000) { found += big.after(words[it * 2], 3, "wb").size + big.after(words[it * 2], 3).size }
        val millis = (System.nanoTime() - start) / 1_000_000
        assertTrue(found > 1000)
        assertTrue(millis < 1000, "1,000 questions took $millis ms")
    }
}
