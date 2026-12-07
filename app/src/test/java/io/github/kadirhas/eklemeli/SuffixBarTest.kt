// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import helium314.keyboard.latin.CapsMode
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class SuffixBarTest {
    private val english: Dictionary = LanguageOnly(Locale.ENGLISH)
    private val turkish: Dictionary = LanguageOnly(Locale.forLanguageTag("tr"))

    private fun info(word: String, source: Dictionary) = SuggestedWordInfo(
        word, "", 100, SuggestedWordInfo.KIND_COMPLETION, source,
        SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE,
    )
    private fun engine(vararg words: String) = words.map { info(it, SuffixChain.SOURCE) }
    private fun words(list: List<SuggestedWordInfo>) = list.map { it.word }

    @BeforeTest
    fun setUp() {
        SuffixChain.setDictionaries(null)
        SuffixChain.setEngineForTest(TestPack.engine())
    }

    @AfterTest
    fun tearDown() = SuffixChain.setEngineForTest(null)

    @Test
    fun withoutEngineEntriesTheStockListIsReturnedAsItIs() {
        val stock = listOf(info("yaps", english), info("yapar", turkish))
        assertSame(stock, SuffixBar.merge("yap", stock, emptyList(), stockWillAutoCorrect = false, engineLanguagePreferred = true))
    }

    @Test
    fun theEngineTakesAllThreeSlotsWhenNoOtherLanguageContinuesTheTypedLetters() {
        // "tap" from English is a correction of "yap", not a continuation of it
        val stock = listOf(info("tap", english), info("yapar", turkish), info("yapı", turkish))
        val merged = SuffixBar.merge("yap", stock, engine("yaptı", "yapacak", "yaptım", "yapar"), false, true)
        assertEquals(listOf("yaptı", "yapacak", "yaptım", "yapar", "tap", "yapı"), words(merged))
    }

    @Test
    fun theSentenceLanguageGetsTwoSlotsAndTheOtherOne() {
        val stock = listOf(info("gelatin", english), info("gels", english), info("geldi", turkish))
        val engine = engine("geliyor", "geliyorum", "geldi")
        assertEquals(
            listOf("geliyor", "geliyorum", "gelatin"),
            words(SuffixBar.merge("gel", stock, engine, false, engineLanguagePreferred = true)).take(3),
        )
        assertEquals(
            listOf("gelatin", "gels", "geliyor"),
            words(SuffixBar.merge("gel", stock, engine, false, engineLanguagePreferred = false)).take(3),
        )
    }

    @Test
    fun nothingIsLostAndNothingIsShownTwice() {
        val stock = listOf(info("gelatin", english), info("gels", english), info("geldi", turkish))
        val merged = words(SuffixBar.merge("gel", stock, engine("geliyor", "geliyorum", "geldi"), false, true))
        assertEquals(merged.toSet().size, merged.size)
        assertEquals(setOf("gelatin", "gels", "geldi", "geliyor", "geliyorum"), merged.toSet())
    }

    @Test
    fun aFixLeadsTheBarEvenWithoutContinuations() {
        // Typed letters that begin a word too far away to be offered, with a fix from the tap.
        val merged = SuffixBar.merge("gek", listOf(info("gekkolar", turkish)), emptyList(), false, true, fix = info("gel", SuffixChain.SOURCE))
        assertEquals(listOf("gel", "gekkolar"), words(merged))
    }

    @Test
    fun anAutoCorrectionKeepsTheCentreSlot() {
        val stock = listOf(info("yapacak", turkish), info("yapay", turkish))
        val merged = SuffixBar.merge("yapaca", stock, engine("yapacak", "yapacağım"), stockWillAutoCorrect = true, engineLanguagePreferred = true)
        assertSame(stock[0], merged[0])
        assertEquals(listOf("yapacak", "yapacağım", "yapay"), words(merged))
    }

    // ---- the word a typed word may have been meant as --------------------------------------------

    private val offer = info("kalın", SuffixChain.SOURCE)

    @Test
    fun anOfferTakesTheThirdSlot() {
        val stock = listOf(info("kalıp", turkish), info("kalıt", turkish), info("kalımlı", turkish))
        val engine = engine("kalımı", "kalıma")
        val without = words(SuffixBar.merge("kalım", stock, engine, false, true))
        val merged = words(SuffixBar.merge("kalım", stock, engine, false, true, offer = offer))
        assertEquals(without.take(2) + "kalın" + without.drop(2), merged)
    }

    @Test
    fun anOfferNeverTakesTheCentre() {
        val stock = listOf(info("kalıp", turkish))
        // HeliBoard is about to write its own correction: it keeps the centre
        val corrected = SuffixBar.merge("kalım", stock, emptyList(), stockWillAutoCorrect = true, engineLanguagePreferred = true, offer = offer)
        assertSame(stock[0], corrected[0])
        assertEquals(listOf("kalıp", "kalın"), words(corrected))
        // nothing else on the bar: the offer still does not lead a bar that has a word
        assertEquals(listOf("kalıp", "kalın"), words(SuffixBar.merge("kalım", stock, emptyList(), false, true, offer = offer)))
        // an empty bar shows the offer
        assertEquals(listOf("kalın"), words(SuffixBar.merge("kalım", emptyList(), emptyList(), false, true, offer = offer)))
    }

    @Test
    fun anOfferAlreadyShownIsNotDoubled() {
        val stock = listOf(info("kalın", turkish), info("kalıp", turkish), info("kalıt", turkish), info("kalımlı", turkish))
        val merged = words(SuffixBar.merge("kalım", stock, emptyList(), false, true, offer = offer))
        assertEquals(listOf("kalın", "kalıp", "kalıt", "kalımlı"), merged)
        // shown only in "more suggestions": it moves up into the third slot
        val late = listOf(info("kalıp", turkish), info("kalıt", turkish), info("kalımlı", turkish), info("kalın", turkish))
        assertEquals(listOf("kalıp", "kalıt", "kalın", "kalımlı"), words(SuffixBar.merge("kalım", late, emptyList(), false, true, offer = offer)))
    }

    @Test
    fun theEnginesAnswerCarriesTheOffer() {
        SuffixChain.setPictureForTest(TurkishKeys.picture)
        val answer = SuffixBar.answer("Kalım", CapsMode.MANUAL, TurkishKeys.points("kalım", 4 to 'n'))
        assertEquals("Kalın", answer.offer?.word) // written the way the user is typing
        assertSame(SuffixChain.SOURCE, answer.offer?.sourceDict)
        assertEquals(null, answer.fix)
        assertEquals(null, SuffixBar.answer("kalım", CapsMode.OFF, TurkishKeys.points("kalım")).offer)
        assertEquals(null, SuffixBar.answer("yaoacak", CapsMode.OFF, TurkishKeys.points("yaoacak", 2 to 'p')).offer) // a fix, not an offer
    }

    @Test
    fun afterAnAutomaticSpaceTwoContinuationsThenTheNextWord() {
        val continuations = engine("yapacağım", "yapacaklar", "yapacaktı")
        val nextWords = listOf(info("ben", turkish), info("bir", turkish))
        assertEquals(
            listOf("yapacağım", "yapacaklar", "ben", "bir", "yapacaktı"),
            words(SuffixBar.afterAutomaticSpace(continuations, nextWords)),
        )
        assertEquals(listOf("yapacağım", "ben", "bir"), words(SuffixBar.afterAutomaticSpace(continuations.take(1), nextWords)))
        assertEquals(listOf("ben", "bir"), words(SuffixBar.afterAutomaticSpace(emptyList(), nextWords)))
    }

    @Test
    fun continuationsAreWrittenTheWayTheUserIsTyping() {
        assertEquals(listOf("yaptı", "yapacak", "yaptım"), words(SuffixBar.continuations("yap", CapsMode.OFF)).take(3))
        assertEquals(listOf("Yaptı", "Yapacak", "Yaptım"), words(SuffixBar.continuations("Yap", CapsMode.MANUAL)).take(3))
        assertEquals(listOf("YAPTI", "YAPACAK", "YAPTIM"), words(SuffixBar.continuations("YAP", CapsMode.MANUAL_LOCKED)).take(3))
        // Turkish capitals: ı becomes I, i becomes İ
        assertEquals(listOf("Işığı"), words(SuffixBar.continuations("Işık", CapsMode.MANUAL)))
        assertEquals(listOf("IŞIĞI"), words(SuffixBar.continuations("IŞIK", CapsMode.MANUAL_LOCKED)))
        assertEquals(listOf("KİTABI"), words(SuffixBar.continuations("KİTAP", CapsMode.MANUAL_LOCKED)))
        assertTrue(SuffixBar.continuations("yap", CapsMode.OFF).all { it.sourceDict === SuffixChain.SOURCE })
    }

    @Test
    fun capsModeIsReadBackFromAWrittenWord() {
        assertEquals(CapsMode.OFF, SuffixBar.capsModeOf("yapacak"))
        assertEquals(CapsMode.MANUAL, SuffixBar.capsModeOf("Yapacak"))
        assertEquals(CapsMode.MANUAL_LOCKED, SuffixBar.capsModeOf("YAPACAK"))
        assertEquals(CapsMode.MANUAL, SuffixBar.capsModeOf("İ"))
        assertEquals(CapsMode.OFF, SuffixBar.capsModeOf(""))
    }

    @Test
    fun theTypedWordWithAnotherCapitalTakesNoSlot() {
        val stock = listOf(info("Gel", english), info("gelatin", english))
        val merged = words(SuffixBar.merge("gel", stock, engine("geliyor", "geliyorum", "geldi"), false, true))
        assertEquals(listOf("geliyor", "geliyorum", "gelatin"), merged.take(3))
        val onlyTheCapital = words(SuffixBar.merge("gel", listOf(info("Gel", english)), engine("geliyor", "geliyorum", "geldi"), false, true))
        assertEquals(listOf("geliyor", "geliyorum", "geldi", "Gel"), onlyTheCapital)
    }

    @Test
    fun emptySlotsBeforeAWordAreFilledWithLikelyWords() {
        val fill = SuffixBar.fill(emptyList(), CapsMode.OFF, null)
        assertEquals(listOf("yap", "kitap", "geliyorum"), words(fill))
        assertTrue(fill.all { it.sourceDict === SuffixChain.SOURCE && it.isKindOf(SuggestedWordInfo.KIND_PREDICTION) })
        // HeliBoard's own guesses come first and are not repeated; neither is the word before the cursor
        val stock = listOf(info("Kitap", turkish))
        assertEquals(listOf("yap", "geliyorum"), words(SuffixBar.fill(stock, CapsMode.OFF, null)))
        assertEquals(listOf("kitap", "geliyorum"), words(SuffixBar.fill(listOf(info("ben", turkish)), CapsMode.OFF, "yap")))
        assertTrue(SuffixBar.fill(listOf(info("a", turkish), info("b", turkish), info("c", turkish)), CapsMode.OFF, null).isEmpty())
    }

    @Test
    fun fillWordsStartWithACapitalAtTheStartOfASentence() {
        assertEquals(listOf("Yap", "Kitap", "Geliyorum"), words(SuffixBar.fill(emptyList(), CapsMode.AUTO, null)))
    }

    @Test
    fun theUsersOwnWordFromAnotherLanguageIsNotMarkedAsAChainWord() {
        repeat(2) { SuffixChain.learn("the", false) }
        val fill = SuffixBar.fill(emptyList(), CapsMode.OFF, null)
        assertEquals(listOf("the", "yap", "kitap"), words(fill))
        assertSame(SuffixChain.FILL_SOURCE, fill[0].sourceDict)
        assertSame(SuffixChain.SOURCE, fill[1].sourceDict)
    }

    @Test
    fun withoutAPackNothingIsFilled() {
        SuffixChain.setEngineForTest(null)
        assertTrue(SuffixBar.fill(emptyList(), CapsMode.OFF, null).isEmpty())
    }
}
