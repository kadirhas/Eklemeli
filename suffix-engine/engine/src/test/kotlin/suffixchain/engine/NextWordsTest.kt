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
        twoWords: List<TwoWords> = emptyList(), kept: List<Triple<String, String, Long>> = emptyList(),
    ): ByteArray {
        val followers = pairs.groupBy({ it.first }, { it.second to it.third })
        val keptPairs = kept.groupBy({ it.first }, { it.second to it.third })
        return ByteArrayOutputStream().also { NextWordsWriter.write(language, followers, shown, it, heldBack, twoWords, keptPairs) }.toByteArray()
    }

    private fun table(
        language: String, vararg pairs: Triple<String, String, Long>, shown: Map<String, String> = emptyMap(), heldBack: Set<String> = emptySet(),
        twoWords: List<TwoWords> = emptyList(), kept: List<Triple<String, String, Long>> = emptyList(),
    ) = NextWords.open(ByteBuffer.wrap(bytes(language, *pairs, shown = shown, heldBack = heldBack, twoWords = twoWords, kept = kept)))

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
        val broken = whole.copyOf().also { it[it.size - 12 - 4] = 0x7F } // behind the pairs: two numbers of an empty second level and one of the kept pairs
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

    // ---- the second level (design 7.33): two words in a row and what follows them ----

    private val nicePairs = arrayOf(
        Triple("have", "a", 900L), Triple("a", "nice", 300L), Triple("nice", "to", 80L), Triple("nice", "and", 70L), Triple("nice", "day", 20L),
        Triple("nice", "guy", 10L), Triple("to", "have", 50L),
    )
    private val niceTwo = listOf(
        TwoWords("have", "a", 50, listOf("to" to 10L)),
        TwoWords("a", "nice", 100, listOf("guy" to 25L, "day" to 60L)),
    )
    private val nice = table("en", *nicePairs, twoWords = niceTwo)

    @Test
    fun twoWordsAreFollowedByTheirOwnWords() {
        assertEquals(listOf("to"), nice.afterTwo("have", "a", 3))
        assertEquals(listOf("day", "guy"), nice.afterTwo("a", "nice", 3))
        assertEquals(listOf("day"), nice.afterTwo("a", "nice", 1))
        assertEquals(120, nice.share("a", "nice", "day"))
        assertEquals(50, nice.share("a", "nice", "guy"))
        assertEquals(2, nice.twoCount)
        assertEquals(3, nice.tripleCount)
        assertEquals(nicePairs.size, nice.pairCount)
    }

    @Test
    fun twoWordsTheTableLacksGiveNothingAndAShareOfZero() {
        assertEquals(emptyList(), nice.afterTwo("nice", "a", 3)) // the other way round
        assertEquals(emptyList(), nice.afterTwo("zzz", "nice", 3))
        assertEquals(emptyList(), nice.afterTwo("a", "zzz", 3))
        assertEquals(emptyList(), nice.afterTwo("to", "have", 3)) // a pair, and no two words
        assertEquals(emptyList(), nice.afterTwo("a", Sentences.START, 3))
        assertEquals(emptyList(), nice.afterTwo("a", "nice", 0))
        assertEquals(0, nice.share("a", "nice", "to")) // follows `nice`, not `a nice`
        assertEquals(0, nice.share("a", "nice", "zzz"))
        assertEquals(0, nice.share("zzz", "nice", "day"))
        assertEquals(0, nice.share("a", "zzz", "day"))
        assertEquals(0, nice.share("a", "nice", Sentences.START))
        assertEquals(0, nice.share("a", Sentences.START, "day"))
    }

    @Test
    fun theStartOfASentenceIsAFirstWord() {
        val start = table("tr", Triple("kusura", "bakma", 40L), twoWords = listOf(TwoWords(Sentences.START, "kusura", 10, listOf("bakma" to 6L))))
        assertEquals(listOf("bakma"), start.afterTwo(Sentences.START, "Kusura", 1))
        assertEquals(120, start.share(Sentences.START, "kusura", "bakma"))
        assertEquals(emptyList(), start.afterTwo("kusura", "kusura", 1))
    }

    @Test
    fun twoWordsAreFoundInAnyCapitalsByTheTablesLanguage() {
        val turkish = table("tr", Triple("iyi", "ki", 40L), twoWords = listOf(TwoWords("iyi", "ki", 10, listOf("varsın" to 9L))))
        assertEquals(listOf("varsın"), turkish.afterTwo("İYİ", "Kİ", 1))
        assertEquals(180, turkish.share("İyi", "Ki", "VARSIN"))
        val english = table("en", Triple("thank", "you", 40L), twoWords = listOf(TwoWords("thank", "you", 10, listOf("so" to 4L))))
        assertEquals(listOf("so"), english.afterTwo("Thank", "YOU", 1))
        assertEquals(80, english.share("Thank", "YOU", "So"))
        assertEquals(emptyList(), english.afterTwo("THANK", "YOİ", 1))
    }

    @Test
    fun typedLettersNarrowTheSecondLevel() {
        assertEquals(listOf("guy"), nice.afterTwo("a", "nice", 3, "g"))
        assertEquals(listOf("guy"), nice.afterTwo("a", "nice", 3, "G"))
        assertEquals(emptyList(), nice.afterTwo("a", "nice", 3, "guy")) // a word is longer than the typed letters
        assertEquals(emptyList(), nice.afterTwo("a", "nice", 3, "t")) // `to` follows `nice` alone
    }

    @Test
    fun aHeldBackFollowerComesOnlyWhereAsked() {
        val marked = table("en", *nicePairs, twoWords = niceTwo, heldBack = setOf("day"))
        assertEquals(listOf("guy"), marked.afterTwo("a", "nice", 3))
        assertEquals(listOf("day", "guy"), marked.afterTwo("a", "nice", 3, heldBack = true))
        assertEquals(120, marked.share("a", "nice", "day")) // nothing is offered by a share
    }

    @Test
    fun aHeldBackWordAsOneOfTheTwoWordsIsAnsweredLikeAnyOther() {
        val marked = table("en", *nicePairs, twoWords = niceTwo, heldBack = setOf("a", "nice"))
        assertEquals(listOf("day", "guy"), marked.afterTwo("a", "nice", 3))
    }

    @Test
    fun aShownSpellingIsKeptOnTheSecondLevel() {
        val soon = table(
            "en", Triple("as", "soon", 40L), Triple("soon", "as", 30L),
            twoWords = listOf(TwoWords("as", "soon", 10, listOf("i" to 5L, "as" to 4L))), shown = mapOf("i" to "I"),
        )
        assertEquals(listOf("I", "as"), soon.afterTwo("as", "soon", 2))
        assertEquals(100, soon.share("as", "soon", "I"))
    }

    @Test
    fun aShareIsCappedAtFull() {
        val more = table("en", Triple("a", "b", 9L), twoWords = listOf(TwoWords("a", "b", 5, listOf("c" to 7L))))
        assertEquals(NextWords.SHARE_FULL, more.share("a", "b", "c"))
        assertEquals(200, NextWords.SHARE_FULL)
        assertEquals(200, NextWordsWriter.share(7, 5))
        assertEquals(120, NextWordsWriter.share(60, 100))
        assertEquals(1, NextWordsWriter.share(1, 300))
        assertEquals(0, NextWordsWriter.share(1, 1000))
        assertEquals(0, NextWordsWriter.share(3, 0))
    }

    @Test
    fun aTableWithoutASecondLevelAnswersItsPairsAsBefore() {
        assertEquals(0, tr.twoCount)
        assertEquals(0, tr.tripleCount)
        assertEquals(emptyList(), tr.afterTwo("çok", "iyi", 3))
        assertEquals(emptyList(), tr.afterTwo(Sentences.START, "bu", 3))
        assertEquals(0, tr.share("çok", "iyi", "güzel"))
        assertEquals(listOf("iyi", "güzel", "geç"), tr.after("çok", 3))
        // and the pairs of a table with a second level are those of the table without it
        assertEquals(table("en", *nicePairs).pairs().toSet(), nice.pairs().toSet())
        assertEquals(NextWordsWriter.weight(300), nice.weight("a", "nice"))
    }

    /** 0.23.1's file: the same bytes without a second level, under the version number 2. */
    @Test
    fun aFileOfVersionTwoIsRefused() {
        val whole = bytes("tr", *trPairs)
        val old = whole.copyOf(whole.size - 12).also { it[4] = 2 }
        val refused = assertFailsWith<IllegalArgumentException> { NextWords.open(ByteBuffer.wrap(old)) }
        assertTrue("version 2" in refused.message!!, refused.message)
        assertEquals(4, NextWords.VERSION)
    }

    /** 0.24.0's file: the same bytes without the kept pairs, under the version number 3. */
    @Test
    fun aFileOfVersion3IsRefused() {
        val whole = bytes("tr", *trPairs)
        val old = whole.copyOf(whole.size - 4).also { it[4] = 3 }
        val refused = assertFailsWith<IllegalArgumentException> { NextWords.open(ByteBuffer.wrap(old)) }
        assertTrue("version 3" in refused.message!!, refused.message)
    }

    @Test
    fun aFileCutInsideTheSecondLevelIsRefused() {
        // the second level names no word the pairs lack, so the pairs end where they end without it
        val whole = bytes("en", *nicePairs, twoWords = niceTwo)
        val pairsEnd = bytes("en", *nicePairs).size - 12
        assertEquals(pairsEnd + 4 + 2 * 12 + 4 + 3 * 4 + 4, whole.size)
        for (cut in pairsEnd until whole.size) {
            assertFailsWith<IllegalArgumentException>("cut at $cut") { NextWords.open(ByteBuffer.wrap(whole, 0, cut).slice()) }
        }
        NextWords.open(ByteBuffer.wrap(whole, 0, whole.size).slice())
        // and a file with bytes behind its end
        assertFailsWith<IllegalArgumentException> { NextWords.open(ByteBuffer.wrap(whole + ByteArray(4))) }
    }

    @Test
    fun aTwoWordEntryOutOfOrderOrWithoutFollowersIsRefused() {
        val whole = bytes("en", *nicePairs, twoWords = niceTwo)
        val rows = whole.size - 4 - 3 * 4 - 4 - 2 * 12
        val lastFollower = whole.size - 4 - 4
        fun broken(change: (ByteBuffer) -> Unit) = ByteBuffer.wrap(whole.copyOf()).also(change)
        NextWords.open(broken { })
        // the two rows the other way round
        assertFailsWith<IllegalArgumentException> {
            NextWords.open(broken { for (i in 0 until 8) { val a = it.get(rows + i); it.put(rows + i, it.get(rows + 12 + i)); it.put(rows + 12 + i, a) } })
        }
        // the same two words twice
        assertFailsWith<IllegalArgumentException> { NextWords.open(broken { for (i in 0 until 8) it.put(rows + 12 + i, it.get(rows + i)) }) }
        // the second entry begins where the first does: the first has no follower
        assertFailsWith<IllegalArgumentException> { NextWords.open(broken { it.putInt(rows + 12 + 8, it.getInt(rows + 8)) }) }
        // the last entry begins at the followers' end
        assertFailsWith<IllegalArgumentException> { NextWords.open(broken { it.putInt(rows + 12 + 8, 3) }) }
        // the first entry does not begin at the first follower
        assertFailsWith<IllegalArgumentException> { NextWords.open(broken { it.putInt(rows + 8, 1); it.putInt(rows + 12 + 8, 2) }) }
        // a word before that is the start of a sentence, a first word past it, a follower that is no word
        val words = nice.wordCount
        assertFailsWith<IllegalArgumentException> { NextWords.open(broken { it.putInt(rows + 12 + 4, words) }) }
        assertFailsWith<IllegalArgumentException> { NextWords.open(broken { it.putInt(rows + 12, words + 1) }) }
        assertFailsWith<IllegalArgumentException> { NextWords.open(broken { it.putInt(lastFollower, (words shl 8) or 5) }) }
        // a table that says it has no two words and has followers
        assertFailsWith<IllegalArgumentException> {
            val none = bytes("en", *nicePairs)
            NextWords.open(ByteBuffer.wrap(none.copyOf().also { it[it.size - 5] = 1 } + ByteArray(4)))
        }
    }

    @Test
    fun theWriterRefusesTwoWordsItCannotStore() {
        fun write(vararg two: TwoWords) = bytes("en", *nicePairs, twoWords = two.toList())
        assertFailsWith<IllegalArgumentException> { write(TwoWords("a", "nice", 10, emptyList())) }
        assertFailsWith<IllegalArgumentException> { write(TwoWords("a", Sentences.START, 10, listOf("day" to 3L))) }
        assertFailsWith<IllegalArgumentException> { write(TwoWords("a", "nice", 10, listOf("day" to 3L)), TwoWords("a", "nice", 10, listOf("guy" to 3L))) }
    }

    @Test
    fun followersNamesBothLevels() {
        assertEquals(setOf("a", "nice", "to", "and", "day", "guy", "have"), nice.followers())
        val both = table("en", Triple("so", "much", 9L), twoWords = listOf(TwoWords("thank", "you", 10, listOf("kindly" to 4L))))
        assertEquals(setOf("much", "kindly"), both.followers())
        assertEquals(5, both.wordCount) // words of the second level get numbers like any other
    }

    @Test
    fun aThousandQuestionsToTheSecondLevelTakeLessThanAMillisecondEach() {
        val words = List(2000) { "w" + it.toString(26).map { digit -> 'a' + digit.digitToInt(26) }.joinToString("") }
        val followers = words.associateWith { word -> List(20) { words[(word.hashCode().mod(1900)) + it] to (1000L - it) } }
        val two = words.flatMap { word -> List(20) { n -> TwoWords(word, words[(word.hashCode().mod(1900)) + n], 2000, List(30) { words[(word.hashCode() + 7 * n).mod(1900) + it] to (900L - it) }) } }
        val big = NextWords.open(ByteBuffer.wrap(ByteArrayOutputStream().also { NextWordsWriter.write("en", followers, emptyMap(), it, twoWords = two) }.toByteArray()))
        assertEquals(40_000, big.twoCount)
        repeat(200) { big.afterTwo(two[it].twoBack, two[it].before, 3, "w") } // warm
        val start = System.nanoTime()
        var found = 0
        repeat(1000) {
            val entry = two[it * 37]
            found += big.afterTwo(entry.twoBack, entry.before, 3, "wb").size + big.afterTwo(entry.twoBack, entry.before, 3).size + big.share(entry.twoBack, entry.before, entry.followers[29].first)
        }
        val millis = (System.nanoTime() - start) / 1_000_000
        assertTrue(found > 3000)
        assertTrue(millis < 1000, "1,000 questions took $millis ms")
    }

    // the kept pairs (design 7.34)
    private val svPairs = arrayOf(Triple("jag", "har", 500L), Triple("det", "var", 300L))
    private val svKept = listOf(Triple("jag", "äter", 40L), Triple(Sentences.START, "jaså", 30L))
    private val sv = table("sv", *svPairs, kept = svKept)

    @Test
    fun aKeptPairAnswersWeightAndNoOtherQuestion() {
        assertEquals(NextWordsWriter.weight(40), sv.weight("jag", "äter"))
        assertEquals(NextWordsWriter.weight(30), sv.weight(Sentences.START, "jaså"))
        assertEquals(NextWordsWriter.weight(40), sv.weight("Jag", "ÄTER"))
        assertEquals(NextWordsWriter.weight(500), sv.weight("jag", "har"))
        assertEquals(0, sv.weight("det", "äter"))
        assertEquals(listOf("har"), sv.after("jag", 10))
        assertEquals(emptyList(), sv.after("jag", 10, "ä"))
        assertEquals(emptyList(), sv.after(Sentences.START, 10))
        assertFalse("äter" in sv.followers())
        assertFalse("jaså" in sv.followers())
        assertEquals(table("sv", *svPairs).pairs().toList(), sv.pairs().toList())
        assertEquals(2, sv.pairCount)
        assertEquals(2, sv.keptCount)
        assertTrue(sv.isKept("jag", "äter"))
        assertTrue(sv.isKept(Sentences.START, "Jaså"))
        assertFalse(sv.isKept("jag", "har"))
        assertFalse(sv.isKept("jag", "jaså"))
        assertFalse(sv.isKept("aldrig", "äter"))
    }

    @Test
    fun aWordBeforeWithOnlyKeptPairsHasNoFollowers() {
        val table = table("sv", *svPairs, kept = listOf(Triple("han", "äter", 25L)))
        assertFalse(table.has("han"))
        assertEquals(emptyList(), table.after("han", 3))
        assertEquals(NextWordsWriter.weight(25), table.weight("han", "äter"))
        assertFalse(table.has(Sentences.START))
    }

    @Test
    fun aTableWithoutKeptPairs() {
        assertEquals(0, tr.keptCount)
        assertEquals(0, tr.weight("çok", "var"))
        assertFalse(tr.isKept("çok", "iyi"))
    }

    @Test
    fun aPairOfThe100IsNotKeptTwice() {
        assertFailsWith<IllegalArgumentException> { bytes("sv", *svPairs, kept = listOf(Triple("jag", "har", 40L))) }
        assertFailsWith<IllegalArgumentException> { bytes("sv", *svPairs, kept = listOf(Triple("jag", "äter", 40L), Triple("jag", "äter", 30L))) }
        assertFailsWith<IllegalArgumentException> { bytes("sv", *svPairs, kept = listOf(Triple("jag", Sentences.START, 40L))) }
    }

    @Test
    fun aKeptPartCutShortOrOutOfOrderIsRefused() {
        val whole = bytes("sv", *svPairs, kept = svKept)
        val rows = whole.size - 2 * 8
        for (cut in rows - 4 until whole.size) {
            assertFailsWith<IllegalArgumentException>("cut at $cut") { NextWords.open(ByteBuffer.wrap(whole, 0, cut).slice()) }
        }
        assertFailsWith<IllegalArgumentException> { NextWords.open(ByteBuffer.wrap(whole + ByteArray(8))) }
        fun broken(change: (ByteBuffer) -> Unit) = ByteBuffer.wrap(whole.copyOf()).also(change)
        NextWords.open(broken { })
        // the two rows the other way round, and the same row twice
        assertFailsWith<IllegalArgumentException> {
            NextWords.open(broken { for (i in 0 until 8) { val a = it.get(rows + i); it.put(rows + i, it.get(rows + 8 + i)); it.put(rows + 8 + i, a) } })
        }
        assertFailsWith<IllegalArgumentException> { NextWords.open(broken { for (i in 0 until 8) it.put(rows + 8 + i, it.get(rows + i)) }) }
        // a word before past the start of a sentence, a next word that is no word
        val words = sv.wordCount
        assertFailsWith<IllegalArgumentException> { NextWords.open(broken { it.putInt(rows + 8, words + 1) }) }
        assertFailsWith<IllegalArgumentException> { NextWords.open(broken { it.putInt(rows + 8 + 4, (words shl 8) or 5) }) }
        assertFailsWith<IllegalArgumentException> { NextWords.open(broken { it.putInt(rows - 4, -1) }) }
    }
}
