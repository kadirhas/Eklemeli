// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import helium314.keyboard.latin.CapsMode
import helium314.keyboard.latin.NgramContext
import helium314.keyboard.latin.common.ComposedData
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.settings.SettingsValuesForSuggestion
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
    /** A dictionary that only says which language its suggestions belong to. */
    private class LanguageOnly(locale: Locale) : Dictionary("test", locale) {
        override fun getSuggestions(
            composedData: ComposedData, ngramContext: NgramContext, proximityInfoHandle: Long,
            settingsValuesForSuggestion: SettingsValuesForSuggestion, sessionId: Int, weightForLocale: Float,
            inOutWeightOfLangModelVsSpatialModel: FloatArray,
        ): ArrayList<SuggestedWordInfo>? = null

        override fun isInDictionary(word: String) = false
    }

    private val english: Dictionary = LanguageOnly(Locale.ENGLISH)
    private val turkish: Dictionary = LanguageOnly(Locale.forLanguageTag("tr"))

    private fun info(word: String, source: Dictionary) = SuggestedWordInfo(
        word, "", 100, SuggestedWordInfo.KIND_COMPLETION, source,
        SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE,
    )
    private fun engine(vararg words: String) = words.map { info(it, SuffixChain.SOURCE) }
    private fun words(list: List<SuggestedWordInfo>) = list.map { it.word }

    @BeforeTest
    fun setUp() = SuffixChain.setEngineForTest(TestPack.engine())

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
    fun anAutoCorrectionKeepsTheCentreSlot() {
        val stock = listOf(info("yapacak", turkish), info("yapay", turkish))
        val merged = SuffixBar.merge("yapaca", stock, engine("yapacak", "yapacağım"), stockWillAutoCorrect = true, engineLanguagePreferred = true)
        assertSame(stock[0], merged[0])
        assertEquals(listOf("yapacak", "yapacağım", "yapay"), words(merged))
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
}
