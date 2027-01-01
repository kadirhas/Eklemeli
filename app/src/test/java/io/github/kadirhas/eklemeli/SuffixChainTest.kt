// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import helium314.keyboard.latin.CapsMode
import helium314.keyboard.latin.DictionaryFacilitator
import helium314.keyboard.latin.NgramContext
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import suffixchain.engine.LetterSwaps
import suffixchain.engine.MarkedTwins
import suffixchain.engine.PersonalEngine
import suffixchain.engine.SentenceLanguage
import suffixchain.engine.Sentences
import java.io.File
import java.nio.ByteBuffer
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class SuffixChainTest {
    private val turkish = Locale.forLanguageTag("tr")

    @BeforeTest
    fun setUp() = SuffixChain.setDictionaries(null)

    @AfterTest
    fun tearDown() {
        SuffixChain.setEngineForTest(null)
        SuffixChain.setDictionaries(null)
    }

    @Test
    fun answersFromTheEngineOnceThereIsOne() {
        SuffixChain.setEngineForTest(TestPack.engine())
        assertEquals(listOf("yaptı", "yapacak", "yaptım"), SuffixChain.suggest("yap").take(3).map { it.text })
        assertEquals(turkish, SuffixChain.locale)
    }

    @Test
    fun theSpaceIsAutomaticWhenTheWordEndsThereAtLeastHalfTheTime() {
        SuffixChain.setEngineForTest(TestPack.engine())
        assertTrue(SuffixChain.usuallyEndsAfter("yapacak"))   // 300 of 500
        assertTrue(SuffixChain.usuallyEndsAfter("geliyorum")) // nothing is built on it
        assertFalse(SuffixChain.usuallyEndsAfter("geliyor"))  // 100 of 500
        assertFalse(SuffixChain.usuallyEndsAfter("yap"))      // 1000 of 2500
        assertFalse(SuffixChain.usuallyEndsAfter("zzz"))      // unknown
    }

    @Test
    fun withoutAnEngineEverythingIsEmpty() {
        SuffixChain.setEngineForTest(null)
        assertTrue(SuffixChain.suggest("yap").isEmpty())
        assertFalse(SuffixChain.usuallyEndsAfter("yapacak"))
        assertFalse(SuffixChain.isActiveFor(listOf(turkish), enabledBySetting = true))
        assertNull(SuffixChain.locale)
    }

    @Test
    fun isActiveOnlyForItsLanguageAndWhenSwitchedOn() {
        SuffixChain.setEngineForTest(TestPack.engine())
        assertTrue(SuffixChain.isActiveFor(listOf(turkish), enabledBySetting = true))
        assertTrue(SuffixChain.isActiveFor(listOf(Locale.ENGLISH, Locale.forLanguageTag("tr-TR")), enabledBySetting = true))
        assertFalse(SuffixChain.isActiveFor(listOf(Locale.ENGLISH, Locale.forLanguageTag("sv")), enabledBySetting = true))
        assertFalse(SuffixChain.isActiveFor(listOf(turkish), enabledBySetting = false))
    }

    @Test
    fun aMissingPackIsNotAnError() {
        SuffixChain.setEngineForTest(null)
        SuffixChain.loadFrom(RuntimeEnvironment.getApplication(), "no-such-directory")
        assertTrue(SuffixChain.suggest("yap").isEmpty())
    }

    private fun info(word: String, source: Dictionary, kind: Int = SuggestedWordInfo.KIND_CORRECTION) =
        SuggestedWordInfo(word, "", 100, kind, source, SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE)

    @Test
    fun aTappedWordFollowsTheChainRuleIfTheEngineKnowsItAndItIsNotFromAnotherLanguage() {
        SuffixChain.setEngineForTest(TestPack.engine())
        val fromTurkish = LanguageOnly(turkish)
        val fromEnglish = LanguageOnly(Locale.ENGLISH)
        val noLanguage = Dictionary.PhonyDictionary("typed")
        fun handles(info: SuggestedWordInfo, main: Locale = turkish, secondary: List<Locale> = emptyList(), enabled: Boolean = true) =
            SuffixChain.handles(info, main, secondary, enabled)

        assertTrue(handles(info("yapacak", fromTurkish)))  // HeliBoard's own correction or completion
        assertTrue(handles(info("Yapacak", fromTurkish)))
        assertTrue(handles(info("yapacak", noLanguage)))   // e.g. a suggestion kept from before
        assertTrue(handles(info("yapacak", fromTurkish), main = Locale.ENGLISH, secondary = listOf(turkish)))
        assertTrue(handles(info("yapacak", SuffixChain.SOURCE), main = Locale.ENGLISH)) // the engine's own, always

        assertFalse(handles(info("yapacak", fromEnglish), secondary = listOf(Locale.ENGLISH)))
        assertFalse(handles(info("merhaba", fromTurkish)))                 // not in the pack
        assertFalse(handles(info("yapacak", fromTurkish), main = Locale.ENGLISH)) // Turkish is not being typed
        assertFalse(handles(info("yapacak", fromTurkish), enabled = false))
        assertFalse(handles(info("yapacak", fromTurkish, SuggestedWordInfo.KIND_APP_DEFINED)))
    }

    // ---- how common a word is in the pack's language (design 7.22) ---------------------------

    @Test
    fun `the pack counts its words on the dictionaries' scale`() {
        SuffixChain.setEngineForTest(TestPack.engine())
        val tr = Locale.forLanguageTag("tr")
        val top = TestPack.engine().commonWords(1).first()
        assertEquals(222, SuffixChain.languageCount(top, tr, false))
        assertEquals(222, SuffixChain.languageCount(top.replaceFirstChar { it.titlecase(tr) }, Locale.forLanguageTag("tr-TR"), true))
        assertTrue(SuffixChain.languageCount("yapacaklar", tr, false)!! in 1..221)
        assertEquals(-1, SuffixChain.languageCount("the", tr, false))
        assertEquals(suffixchain.engine.PackScale.KNOWN, SuffixChain.languageCount("the", tr, true))   // the Turkish dictionary has it
        assertNull(SuffixChain.languageCount(top, Locale.ENGLISH, false))
        SuffixChain.setEngineForTest(null)
        assertNull(SuffixChain.languageCount(top, tr, false))
    }

    @Test
    fun `a taught word counts as known to the pack's language`() {
        SuffixChain.setEngineForTest(TestPack.engine())
        val tr = Locale.forLanguageTag("tr")
        assertEquals(-1, SuffixChain.languageCount("slackten", tr, false))
        SuffixChain.learn("slack", false)
        SuffixChain.learn("slackte", false)   // a word written before, now with a suffix: a stem
        assertEquals(suffixchain.engine.PackScale.KNOWN, SuffixChain.languageCount("slackten", tr, false))
    }

    // ---- the personal table ------------------------------------------------------------------

    private fun texts(typed: String) = SuffixChain.suggest(typed).map { it.text }

    /**
     * Dictionaries that know [englishWords], on a layout of [main], in a sentence of [sentence].
     * Each of them is a common word of English, 150 of 255, unless [englishCounts] says otherwise;
     * how common a word is in Turkish is the pack's to say.
     */
    private fun dictionaries(main: Locale, sentence: Locale, vararg englishWords: String, englishCounts: Map<String, Int> = emptyMap()): DictionaryFacilitator {
        val mock = Mockito.mock(DictionaryFacilitator::class.java)
        Mockito.`when`(mock.mainLocale).thenReturn(main)
        Mockito.`when`(mock.currentLocale).thenReturn(sentence)
        Mockito.`when`(mock.languagesWhereCommon(Mockito.anyString())).thenAnswer {
            val word = it.arguments[0] as String
            val counts = mapOf(
                "tr" to (SuffixChain.languageCount(word, turkish, false) ?: -1),
                "en" to (englishCounts[word] ?: if (word in englishWords) 150 else -1),
            )
            SentenceLanguage.commonIn(counts).mapTo(HashSet()) { tag -> if (tag == "tr") turkish else Locale.ENGLISH }
        }
        Mockito.`when`(mock.isValidWord(Mockito.anyString(), Mockito.any(Locale::class.java))).thenAnswer {
            it.arguments[0] in englishWords && (it.arguments[1] as Locale).language == "en"
        }
        // the lists themselves, without the typing history, hold the same words
        Mockito.`when`(mock.isWordOfDictionaries(Mockito.anyString(), Mockito.any(Locale::class.java))).thenAnswer {
            it.arguments[0] in englishWords && (it.arguments[1] as Locale).language == "en"
        }
        return mock
    }

    @Test
    fun aFormTheUserWroteComesFirstAndTheAutomaticSpaceFollowsTheUser() {
        SuffixChain.setEngineForTest(TestPack.engine())
        assertEquals("yaptı", texts("yap")[0])
        SuffixChain.learn("yapar", false)
        assertEquals("yapar", texts("yap")[0])
        SuffixChain.unlearn("yapar")
        assertEquals("yaptı", texts("yap")[0])

        assertTrue(SuffixChain.usuallyEndsAfter("yapacak"))
        SuffixChain.spaceWasWrong("yapacak")
        SuffixChain.learn("yapacaklar", false)
        assertFalse(SuffixChain.usuallyEndsAfter("yapacak"))
        SuffixChain.clearPersonal()
        assertTrue(SuffixChain.usuallyEndsAfter("yapacak"))
        assertEquals("yaptı", texts("yap")[0])
    }

    @Test
    fun aCapitalThatOnlyStartsTheSentenceIsTakenOff() {
        SuffixChain.setEngineForTest(TestPack.engine())
        repeat(2) { SuffixChain.learn("Yapar", true) }
        repeat(2) { SuffixChain.learn("Ankara", true) }
        repeat(3) { SuffixChain.learn("Kitap", false) } // typed with a capital inside a sentence: kept
        assertEquals(listOf("Kitap", "Ankara", "yapar"), SuffixChain.fillWords(3))
    }

    @Test
    fun fillWordsAreTheUsersMostUsedThenThePacksMostFrequent() {
        SuffixChain.setEngineForTest(TestPack.engine())
        assertEquals(listOf("yap", "kitap", "geliyorum"), SuffixChain.fillWords(3))
        repeat(2) { SuffixChain.learn("merhaba", false) }
        SuffixChain.learn("selam", false) // once is not "most used"
        assertEquals(listOf("merhaba", "yap", "kitap"), SuffixChain.fillWords(3))
        // in a sentence of another language the pack's words are left out
        SuffixChain.setDictionaries(dictionaries(main = turkish, sentence = Locale.ENGLISH))
        assertEquals(listOf("merhaba"), SuffixChain.fillWords(3))
    }

    /**
     * The most used words of someone who writes both languages: two of English only, a name, a
     * word of both. Learned before any dictionaries are set, as this test has no settings to
     * allow learning with them.
     */
    private fun learnWordsOfTwoLanguages() {
        SuffixChain.setEngineForTest(TestPack.engine())
        repeat(5) { SuffixChain.learn("the", false) }
        repeat(4) { SuffixChain.learn("to", false) }
        repeat(3) { SuffixChain.learn("zeynep", false) }   // of no language: stays
        repeat(2) { SuffixChain.learn("kitap", false) }    // of both: stays
    }

    /**
     * An English layout with Turkish added: English is the other language. Its lists have "the",
     * "to" and "kitap", the last as common as it is in Turkish.
     */
    private fun englishBesideTurkish(sentence: Locale) = dictionaries(
        main = Locale.ENGLISH, sentence = sentence, "the", "to", "kitap",
        englishCounts = mapOf("kitap" to SuffixChain.languageCount("kitap", turkish, false)!!),
    )

    @Test
    fun inASentenceOfThePackLanguageFillWordsOfAnotherLanguageAreLeftOut() {
        learnWordsOfTwoLanguages()
        assertEquals(listOf("the", "to", "zeynep"), SuffixChain.fillWords(3)) // without dictionaries nothing is known about them
        SuffixChain.setDictionaries(englishBesideTurkish(sentence = turkish))
        assertEquals(listOf("zeynep", "kitap", "yap"), SuffixChain.fillWords(3))
    }

    @Test
    fun inASentenceOfAnotherLanguageFillWordsOfThePackAreLeftOut() {
        learnWordsOfTwoLanguages()
        repeat(6) { SuffixChain.learn("yapar", false) }    // of the pack only
        SuffixChain.setDictionaries(englishBesideTurkish(sentence = Locale.ENGLISH))
        assertEquals(listOf("the", "to", "zeynep", "kitap"), SuffixChain.fillWords(4))
        assertEquals(listOf("the", "to", "zeynep"), SuffixChain.fillWords(3))
    }

    // ---- fill words by where a word is common (design 7.22)

    private val swedish = Locale.forLanguageTag("sv")

    /** A keyboard of Turkish, English and Swedish in a sentence of [sentence]; [counts]: `"tr is" to 121`. */
    private fun commonByCounts(sentence: Locale, vararg counts: Pair<String, Int>): DictionaryFacilitator {
        val byWord = counts.toMap()
        val locales = listOf(turkish, Locale.ENGLISH, swedish)
        val mock = Mockito.mock(DictionaryFacilitator::class.java)
        Mockito.`when`(mock.mainLocale).thenReturn(turkish)
        Mockito.`when`(mock.currentLocale).thenReturn(sentence)
        Mockito.`when`(mock.languagesWhereCommon(Mockito.anyString())).thenAnswer {
            val word = it.arguments[0] as String
            SentenceLanguage.commonIn(locales.associate { locale -> locale.language to (byWord["${locale.language} $word"] ?: -1) })
                .mapTo(HashSet()) { tag -> locales.first { locale -> locale.language == tag } }
        }
        return mock
    }

    private val smallWords = arrayOf(
        "tr is" to 121, "en is" to 200, "tr on" to 147, "en on" to 195, "tr ben" to 200, "sv ben" to 134, "tr de" to 201, "sv de" to 194,
    )

    /** The user's most used words, most used first: is, on, ben, de, zeynep. Learned before any dictionaries are set. */
    private fun learnSmallWords() {
        SuffixChain.setEngineForTest(TestPack.engine())
        listOf("is", "on", "ben", "de", "zeynep").forEachIndexed { at, word -> repeat(9 - at) { SuffixChain.learn(word, false) } }
        assertEquals(listOf("is", "on", "ben", "de", "zeynep"), SuffixChain.fillWords(5))
    }

    @Test
    fun `a word far more common in English is no fill word of a Turkish sentence`() {
        learnSmallWords()
        SuffixChain.setDictionaries(commonByCounts(turkish, *smallWords))
        assertEquals(listOf("ben", "de", "zeynep"), SuffixChain.fillWords(3))
        SuffixChain.setDictionaries(commonByCounts(Locale.ENGLISH, *smallWords))
        assertEquals(listOf("is", "on", "zeynep"), SuffixChain.fillWords(3))
    }

    @Test
    fun `a word about as common in both shows in both`() {
        learnSmallWords()
        SuffixChain.setDictionaries(commonByCounts(turkish, *smallWords))
        assertTrue("de" in SuffixChain.fillWords(3))
        SuffixChain.setDictionaries(commonByCounts(swedish, *smallWords))
        assertTrue("de" in SuffixChain.fillWords(3))
    }

    @Test
    fun `a Turkish word that Swedish has as a rare one is no fill word of a Swedish sentence`() {
        learnSmallWords()
        SuffixChain.setDictionaries(commonByCounts(swedish, *smallWords))
        assertEquals(listOf("de", "zeynep"), SuffixChain.fillWords(3))
        SuffixChain.setDictionaries(commonByCounts(turkish, *smallWords))
        assertTrue("ben" in SuffixChain.fillWords(3))
    }

    @Test
    fun `a name no language has still shows in both`() {
        learnSmallWords()
        for (sentence in listOf(turkish, Locale.ENGLISH, swedish)) {
            SuffixChain.setDictionaries(commonByCounts(sentence, *smallWords))
            assertTrue("zeynep" in SuffixChain.fillWords(3), sentence.language)
        }
    }

    @Test
    fun `a keyboard in a region's spelling of the pack's language is the pack's sentence`() {
        learnSmallWords()
        val regional = Locale.forLanguageTag("tr-TR")
        val mock = Mockito.mock(DictionaryFacilitator::class.java)
        Mockito.`when`(mock.mainLocale).thenReturn(regional)
        Mockito.`when`(mock.currentLocale).thenReturn(regional)
        Mockito.`when`(mock.languagesWhereCommon(Mockito.anyString())).thenAnswer { if (it.arguments[0] == "is") setOf(Locale.ENGLISH) else setOf(regional) }
        SuffixChain.setDictionaries(mock)
        assertEquals(listOf("on", "ben", "de"), SuffixChain.fillWords(3))
    }

    @Test
    fun theTypingHistoryDoesNotMakeAWordBelong() {
        SuffixChain.setEngineForTest(TestPack.engine())
        repeat(2) { SuffixChain.learn("yapar", false) }
        // The history of English has "yapar", typed once in a sentence taken as English; its lists do not.
        val historyKnowsYapar = Mockito.mock(DictionaryFacilitator::class.java)
        Mockito.`when`(historyKnowsYapar.mainLocale).thenReturn(Locale.ENGLISH)
        Mockito.`when`(historyKnowsYapar.currentLocale).thenReturn(Locale.ENGLISH)
        Mockito.`when`(historyKnowsYapar.isValidWord("yapar", Locale.ENGLISH)).thenReturn(true)
        Mockito.`when`(historyKnowsYapar.isWordOfDictionaries("yapar", Locale.ENGLISH)).thenReturn(false)
        // and so the word is common in Turkish alone: the counts are asked of the lists, not of the history
        Mockito.`when`(historyKnowsYapar.languagesWhereCommon("yapar")).thenReturn(setOf(turkish))
        SuffixChain.setDictionaries(historyKnowsYapar)
        assertTrue("yapar" !in SuffixChain.fillWords(3))
    }

    @Test
    fun aWordOfAnotherLanguageTakesTurkishSuffixesInATurkishSentence() {
        SuffixChain.setEngineForTest(TestPack.engine())
        SuffixChain.setDictionaries(dictionaries(main = Locale.ENGLISH, sentence = turkish, "branch", "push"))
        assertEquals(PersonalEngine.Source.GUESSED_WHOLE, SuffixChain.answer("branch").source)
        assertEquals(listOf("brancha", "branchladım", "branche", "branchledim"), texts("branch").take(4))
        assertEquals(listOf("pushu", "pushladım"), texts("Push").take(2))
        assertEquals(PersonalEngine.Source.GUESSED_PART, SuffixChain.answer("brancht").source)
        assertEquals(listOf("branchta", "branchte", "branchten"), texts("brancht"))
        assertTrue(SuffixChain.keepsAsTyped("branchten"))
        assertFalse(SuffixChain.keepsAsTyped("branchxx"))

        SuffixChain.setDictionaries(dictionaries(main = Locale.ENGLISH, sentence = Locale.ENGLISH, "branch", "push"))
        assertEquals(PersonalEngine.Source.NONE, SuffixChain.answer("branch").source)
        assertFalse(SuffixChain.keepsAsTyped("branchten"))
    }

    @Test
    fun aTappedFormOfALearnedStemFollowsTheChainRuleAndFillWordsOfOtherLanguagesDoNot() {
        SuffixChain.setEngineForTest(TestPack.engine())
        val noLanguage = Dictionary.PhonyDictionary("typed")
        assertFalse(SuffixChain.handles(info("slackten", noLanguage), turkish, emptyList(), true))
        SuffixChain.learn("slack", false)
        SuffixChain.learn("slackte", false) // a word written before, now with a suffix: a stem
        assertTrue(SuffixChain.knows("slackten"))
        assertTrue(SuffixChain.handles(info("slackten", noLanguage), turkish, emptyList(), true))
        assertTrue(SuffixChain.usuallyEndsAfter("slackten"))
        assertFalse(SuffixChain.handles(info("yapacak", SuffixChain.FILL_SOURCE), turkish, emptyList(), true))
    }

    @Test
    fun theTableIsWrittenToItsFileAndReadBack() {
        val file = File.createTempFile("personal", ".tsv").also { it.delete() }
        try {
            SuffixChain.setEngineForTest(TestPack.engine(), "tr", file)
            SuffixChain.learn("yapar", false)
            SuffixChain.saveNowForTest()
            assertTrue(file.isFile)
            assertFalse(File(file.path + ".new").exists())
            SuffixChain.setEngineForTest(TestPack.engine(), "tr", file)
            assertEquals("yapar", texts("yap")[0])

            file.writeBytes(byteArrayOf(0, 1, 2, -1, -2))
            SuffixChain.setEngineForTest(TestPack.engine(), "tr", file)
            assertEquals("yaptı", texts("yap")[0])
        } finally {
            file.delete()
        }
    }

    // ---- the spell checker ---------------------------------------------------------------------

    @Test
    fun theSpellCheckerAcceptsWordsOfThePackAndOfTheUser() {
        SuffixChain.setEngineForTest(TestPack.engine())
        assertTrue(SuffixChain.acceptsSpelling("yapacaklar", turkish))
        assertTrue(SuffixChain.acceptsSpelling("Yapacaklar", turkish))
        assertTrue(SuffixChain.acceptsSpelling("YAPACAKLAR", turkish))
        assertFalse(SuffixChain.acceptsSpelling("yapacaklr", turkish))
        assertFalse(SuffixChain.acceptsSpelling("yapacaklar", Locale.ENGLISH)) // not when English is checked
        // the user's own: a word used twice, and forms of a learned stem
        assertFalse(SuffixChain.acceptsSpelling("figma", turkish))
        SuffixChain.learn("figma", false)
        assertFalse(SuffixChain.acceptsSpelling("figma", turkish)) // once could be a typo
        SuffixChain.learn("figma", false)
        assertTrue(SuffixChain.acceptsSpelling("figma", turkish))
        SuffixChain.learn("slack", false)
        SuffixChain.learn("slackte", false)
        assertTrue(SuffixChain.acceptsSpelling("slackten", turkish))
        assertFalse(SuffixChain.acceptsSpelling("slacktan", turkish))
    }

    @Test
    fun theSpellCheckerAcceptsWordsOfEveryLanguageTheKeyboardTypes() {
        SuffixChain.setEngineForTest(TestPack.engine())
        val mock = dictionaries(main = turkish, sentence = turkish)
        Mockito.`when`(mock.isValidSpellingWord("branch")).thenReturn(true)
        SuffixChain.setDictionaries(mock)
        // without other languages on the keyboard, the keyboard's dictionaries are not asked
        assertFalse(SuffixChain.acceptsSpelling("branch", turkish))
        assertTrue(SuffixChain.acceptsSpelling("yapacaklar", turkish))
    }

    @Test
    fun theSpellCheckerAcceptsNothingExtraWithoutAPack() {
        SuffixChain.setEngineForTest(null)
        assertFalse(SuffixChain.acceptsSpelling("yapacaklar", turkish))
    }

    @Test
    fun nothingIsLearnedWithoutAPack() {
        SuffixChain.setEngineForTest(null)
        SuffixChain.learn("yapar", false)
        SuffixChain.unlearn("yapar")
        SuffixChain.spaceWasWrong("yapacak")
        SuffixChain.clearPersonal()
        assertTrue(SuffixChain.fillWords(3).isEmpty())
        assertFalse(SuffixChain.keepsAsTyped("yapar"))
    }

    // ---- a wrong letter ----------------------------------------------------------------------

    private val oToP = LetterSwaps(mapOf('o' to "p"))

    @Test
    fun aWordWithOneWrongLetterIsAnsweredAsTheWordItWasMeantAs() {
        SuffixChain.setEngineForTest(TestPack.engine())
        assertEquals(PersonalEngine.Source.NONE, SuffixChain.answer("yaoacak").source) // no keys known yet
        SuffixChain.setLetterSwapsForTest(oToP)
        val answer = SuffixChain.answer("yaoacak")
        assertEquals(PersonalEngine.Source.CORRECTED, answer.source)
        assertEquals("yapacak", answer.clearFix()?.text)
    }

    @Test
    fun aWordOfHeliBoardsDictionaryInThePacksLanguageIsNotCorrected() {
        SuffixChain.setEngineForTest(TestPack.engine())
        SuffixChain.setLetterSwapsForTest(oToP)
        val mock = dictionaries(main = turkish, sentence = turkish)
        Mockito.`when`(mock.isWordOfDictionaries("yaoacak", turkish)).thenReturn(true)
        SuffixChain.setDictionaries(mock)
        assertFalse(SuffixChain.answer("yaoacak").source == PersonalEngine.Source.CORRECTED)
        assertFalse(SuffixChain.answer("Yaoacak").source == PersonalEngine.Source.CORRECTED) // capital at the start of a sentence
        assertEquals(PersonalEngine.Source.CORRECTED, SuffixChain.answer("yaoacaklar").source)
    }

    @Test
    fun aNameOfHeliBoardsDictionaryIsNotCorrectedInAnyCapitalisation() {
        SuffixChain.setEngineForTest(TestPack.engine())
        SuffixChain.setLetterSwapsForTest(oToP)
        val mock = dictionaries(main = turkish, sentence = turkish)
        Mockito.`when`(mock.isWordOfDictionaries("Yaoacak", turkish)).thenReturn(true) // stored like a name
        SuffixChain.setDictionaries(mock)
        for (typed in listOf("yaoacak", "YAOACAK", "Yaoacak")) {
            assertFalse(SuffixChain.answer(typed).source == PersonalEngine.Source.CORRECTED, typed)
        }
    }

    @Test
    fun aRemovedWordIsForgottenInEveryCapitalisation() {
        SuffixChain.setEngineForTest(TestPack.engine())
        SuffixChain.learn("figma", false)
        SuffixChain.learn("figma", false)
        assertTrue("figma" in texts("fig"))
        SuffixChain.forget("FIGMA") // as another language writes it in capitals; Turkish would read it as "fıgma"
        assertFalse("figma" in texts("fig"))
    }

    // ---- where the letters were touched -------------------------------------------------------

    private fun withThePictureOfTheKeys() {
        SuffixChain.setEngineForTest(TestPack.engine())
        SuffixChain.setPictureForTest(TurkishKeys.picture)
    }

    @Test
    fun twoWrongLettersNearTheirBordersAreAnsweredAsTheWordTheyWereMeantAs() {
        withThePictureOfTheKeys()
        val answer = SuffixChain.answer("yaoacsk", TurkishKeys.points("yaoacsk", 2 to 'p', 5 to 'a'))
        assertEquals(PersonalEngine.Source.CORRECTED, answer.source)
        assertEquals("yapacak", answer.clearFix()?.text)
    }

    @Test
    fun aWrongLetterTappedInTheMiddleOfItsKeyIsOfferedAndNotWritten() {
        withThePictureOfTheKeys()
        val answer = SuffixChain.answer("yaoacak", TurkishKeys.points("yaoacak"))
        assertEquals("yapacak", answer.suggestions[0].text)
        assertNull(answer.clearFix())
    }

    @Test
    fun withoutTouchPointsACommonWordIsStillFixed() {
        withThePictureOfTheKeys()
        assertEquals("yapacak", SuffixChain.answer("yaoacak").clearFix()?.text)
    }

    @Test
    fun aWordAsTypedGetsItsTaps() {
        withThePictureOfTheKeys()
        val mock = dictionaries(main = turkish, sentence = turkish)
        Mockito.`when`(mock.isWordOfDictionaries("kalım", turkish)).thenReturn(true) // HeliBoard's dictionary has the word too
        SuffixChain.setDictionaries(mock)
        val answer = SuffixChain.answer("kalım", TurkishKeys.points("kalım", 4 to 'n'))
        assertTrue(answer.typedIsWord)
        assertEquals("kalın", answer.clearFix()?.text)
        // the suggestions stay those of the word as typed
        assertEquals(SuffixChain.answer("kalım").suggestions.map { it.text }, answer.suggestions.map { it.text })
        // touched in its middle the letter was meant
        assertNull(SuffixChain.answer("kalım", TurkishKeys.points("kalım")).clearFix())
        // the commoner word typed towards the rarer one is left
        assertNull(SuffixChain.answer("kalın", TurkishKeys.points("kalın", 4 to 'm')).clearFix())
    }

    @Test
    fun aDictionaryWordThePackLacksIsLeftAsBefore() {
        withThePictureOfTheKeys()
        val mock = dictionaries(main = turkish, sentence = turkish)
        Mockito.`when`(mock.isWordOfDictionaries("yaoacak", turkish)).thenReturn(true)
        SuffixChain.setDictionaries(mock)
        val answer = SuffixChain.answer("yaoacak", TurkishKeys.points("yaoacak", 2 to 'p'))
        assertFalse(answer.source == PersonalEngine.Source.CORRECTED)
        assertTrue(answer.fixes.isEmpty())
        assertFalse(answer.typedIsWord)
    }

    @Test
    fun aDigitHitForALetterIsFixed() {
        SuffixChain.setEngineForTest(TestPack.engine())
        SuffixChain.setPictureForTest(TurkishKeys.pictureWithNumberRow)
        val answer = SuffixChain.answer("geli5or", TurkishKeys.points("geli5or", low = setOf(4)))
        assertEquals(PersonalEngine.Source.CORRECTED, answer.source)
        assertEquals("geliyor", answer.clearFix()?.text)
        // touched in its middle the digit was meant
        assertNull(SuffixChain.answer("geli5or", TurkishKeys.points("geli5or")).clearFix())
    }

    @Test
    fun aDigitWithoutATouchOnTheNumberRowStays() {
        SuffixChain.setEngineForTest(TestPack.engine())
        SuffixChain.setPictureForTest(TurkishKeys.pictureWithNumberRow)
        val low = TurkishKeys.points("geli5or", low = setOf(4))
        // from the popup of a letter key: no touch point
        val popup = TouchPoints(low.xs.copyOf().also { it[4] = -1 }, low.ys.copyOf().also { it[4] = -1 }, 0)
        assertNull(SuffixChain.answer("geli5or", popup).clearFix())
        // a word reopened by the cursor has no touch points at all
        assertNull(SuffixChain.answer("geli5or", null).clearFix())
        // a keyboard without a number row
        SuffixChain.setPictureForTest(TurkishKeys.picture)
        assertNull(SuffixChain.answer("geli5or", low).clearFix())
    }

    @Test
    fun aTypoThatStillBeginsAWordGetsItsFixFromTheTap() {
        withThePictureOfTheKeys()
        val nearTheBorder = SuffixChain.answer("bie", TurkishKeys.points("bie", 2 to 'r'))
        assertTrue(nearTheBorder.startIsKnown)
        assertTrue("bienal" in nearTheBorder.suggestions.map { it.text })
        assertEquals("bir", nearTheBorder.clearFix()?.text)
        assertNull(SuffixChain.answer("bie", TurkishKeys.points("bie")).clearFix())
    }

    @Test
    fun aBareWordOfAnotherLanguageYieldsToAStartFixInASentenceOfThePacksLanguage() {
        withThePictureOfTheKeys()
        SuffixChain.setDictionaries(dictionaries(main = Locale.ENGLISH, sentence = turkish, "bie"))
        val points = TurkishKeys.points("bie", 2 to 'r')
        assertNull(SuffixChain.answer("bie", points).clearFix())
        assertEquals("bir", SuffixChain.answer("bie", points, packSentence = true).clearFix()?.text)
    }

    @Test
    fun theWordsBeforeShowTheSentencesLanguage() {
        SuffixChain.setEngineForTest(TestPack.engine())
        val mock = dictionaries(main = Locale.ENGLISH, sentence = turkish, "bie", "in", "Ben")
        // HeliBoard's Turkish dictionary has names the pack lacks; "Ben" is a name in English too
        Mockito.`when`(mock.isWordOfDictionaries("Hayriye", turkish)).thenReturn(true)
        Mockito.`when`(mock.isWordOfDictionaries("ben", turkish)).thenReturn(true)
        SuffixChain.setDictionaries(mock)
        fun after(vararg nearestFirst: NgramContext.WordInfo) = SuffixChain.wordsBeforeShowPackLanguage(NgramContext(*nearestFirst))
        fun word(text: String) = NgramContext.WordInfo(text)
        assertTrue(after(word("geliyorum")))
        assertTrue(after(word("Geliyorum")))
        assertFalse(after(word("in"))) // a word of both languages says nothing
        assertFalse(after(word("bie"))) // a word of the other language only
        assertFalse(after(word("zzxq"))) // a word nobody knows
        assertTrue(after(word("hayriye"))) // a name of HeliBoard's Turkish dictionary
        assertFalse(after(word("ben"))) // in that dictionary, but a word elsewhere too
        assertTrue(after(word("in"), word("kitap"))) // the word before the last one counts too
        assertFalse(SuffixChain.wordsBeforeShowPackLanguage(NgramContext.EMPTY_PREV_WORDS_INFO))
        assertFalse(SuffixChain.wordsBeforeShowPackLanguage(NgramContext.BEGINNING_OF_SENTENCE))
        // words before the start of the sentence do not count
        assertFalse(after(NgramContext.WordInfo.BEGINNING_OF_SENTENCE_WORD_INFO, word("kitap")))
    }

    @Test
    fun aPinnedLetterTableStillDecides() {
        withThePictureOfTheKeys()
        SuffixChain.setLetterSwapsForTest(oToP)
        assertEquals("yapacak", SuffixChain.answer("yaoacak", TurkishKeys.points("yaoacak")).clearFix()?.text)
    }

    @Test
    fun plainLettersGetTheBarOfTheirWord() {
        SuffixChain.setEngineForTest(TestPack.engine())
        SuffixChain.setPictureForTest(TurkishKeys.picture)
        val before = SuffixChain.answer("yapt").suggestions.map { it.text }
        assertNull(SuffixChain.answer("yaptim").clearFix())
        // Without the Turkish letters "yapt" still begins the same forms, and "yaptim" is "yaptım".
        SuffixChain.setPictureForTest(UsKeys.picture)
        assertEquals(before, SuffixChain.answer("yapt").suggestions.map { it.text })
        assertTrue(before.containsAll(listOf("yaptı", "yaptım")), before.toString())
        assertEquals("yaptım", SuffixChain.answer("yaptim").clearFix()?.text)
        assertTrue("yapacağım" in SuffixChain.answer("yapacag").suggestions.map { it.text })
    }

    @Test
    fun aWordOfEnglishInsideAndOutsideATurkishSentence() {
        SuffixChain.setEngineForTest(TestPack.engineForPlainTyping())
        SuffixChain.setDictionaries(dictionaries(main = Locale.ENGLISH, sentence = turkish, "gun", "super"))
        // Turkish first: "gün" is counted 10,000 times or more and is written anywhere, "süper" only in a Turkish sentence.
        SuffixChain.setPictureForTest(UsKeys.picture)
        assertEquals("gün", SuffixChain.answer("gun").clearFix()?.text)
        assertNull(SuffixChain.answer("super").clearFix())
        assertEquals("süper", SuffixChain.answer("super").fixes.first().text)
        assertEquals("süper", SuffixChain.answer("super", null, packSentence = true).clearFix()?.text)
        // English first: both stay outside a Turkish sentence.
        SuffixChain.setPictureForTest(UsKeys.pictureOfAnotherLanguage)
        assertNull(SuffixChain.answer("gun").clearFix())
        assertNull(SuffixChain.answer("super").clearFix())
        assertEquals("gün", SuffixChain.answer("gun", null, packSentence = true).clearFix()?.text)
        assertEquals("süper", SuffixChain.answer("super", null, packSentence = true).clearFix()?.text)
    }

    @Test
    fun aWordTheSpaceWouldRestoreIsNotKeptAsTyped() {
        SuffixChain.setEngineForTest(TestPack.engineForPlainTyping())
        SuffixChain.setDictionaries(dictionaries(main = Locale.ENGLISH, sentence = turkish, "kus"))
        // "kus" stands for a word of English, and "kusu" reads as it with a suffix: kept from the keyboard's own correction, as in 0.8.0 ...
        SuffixChain.setPictureForTest(TurkishKeys.picture)
        assertTrue(SuffixChain.keepsAsTyped("kusu", null, true))
        assertTrue(SuffixChain.keepsAsTyped("kusu"))
        // ... but not where the space will write "kuşu".
        SuffixChain.setPictureForTest(UsKeys.picture)
        assertFalse(SuffixChain.keepsAsTyped("kusu", null, true))
        assertFalse(SuffixChain.keepsAsTyped("kusu", UsKeys.points("kusu"), true))
    }

    // ---- a restore that was taken back -----------------------------------------------------------

    @Test
    fun takingBackARestoreLeavesTheWordAlone() {
        SuffixChain.setEngineForTest(TestPack.engine())
        SuffixChain.setPictureForTest(UsKeys.picture)
        assertEquals("yaptım", SuffixChain.answer("yaptim").clearFix()?.text)
        assertFalse(SuffixChain.keepsAsTyped("yaptim", null, false))

        SuffixChain.fixTakenBack("Yaptim", "Yaptım") // the capital that started the sentence changes nothing
        assertNull(SuffixChain.answer("yaptim").clearFix())
        assertTrue(SuffixChain.keepsAsTyped("yaptim", null, false))
        // Only this word: another form of the stem is restored as before.
        assertEquals("yapacağım", SuffixChain.answer("yapacagim").clearFix()?.text)

        SuffixChain.forget("yaptim")
        assertEquals("yaptım", SuffixChain.answer("yaptim").clearFix()?.text)
    }

    @Test
    fun takingBackAFixThatIsNoRestoreMarksNothing() {
        SuffixChain.setEngineForTest(TestPack.engine())
        SuffixChain.setPictureForTest(UsKeys.picture)
        // A wrong key beside the plain letter: the fix changes more than the letters the keyboard lacks.
        val wrongKey = UsKeys.points("yaptom", 4 to 'i')
        assertEquals("yaptım", SuffixChain.answer("yaptom", wrongKey).clearFix()?.text)
        SuffixChain.fixTakenBack("yaptom", "yaptım")
        assertEquals("yaptım", SuffixChain.answer("yaptom", wrongKey).clearFix()?.text)

        // A keyboard with every letter restores nothing, so nothing it takes back is a restore.
        SuffixChain.setPictureForTest(TurkishKeys.picture)
        SuffixChain.fixTakenBack("yaptim", "yaptım")
        SuffixChain.setPictureForTest(UsKeys.picture)
        assertEquals("yaptım", SuffixChain.answer("yaptim").clearFix()?.text)
    }

    // ---- a digit fix that was taken back (design 7.17) -------------------------------------------

    @Test
    fun takingBackADigitFixLeavesTheWordAlone() {
        SuffixChain.setEngineForTest(TestPack.engine())
        SuffixChain.setPictureForTest(TurkishKeys.pictureWithNumberRow)
        val lists = englishWith("together" to 150)
        SuffixChain.setDictionaries(lists)
        // a word of English: "4" touched at its lower edge, straight above "t"
        val english = TurkishKeys.points("toge4her", 4 to 't', low = setOf(4))
        assertEquals("together", SuffixChain.answer("toge4her", english).clearFix()?.text)
        SuffixChain.setDictionaries(null) // without a keyboard around, the test is allowed to learn
        SuffixChain.fixTakenBack("Toge4her", "Together") // the capital that started the sentence changes nothing
        SuffixChain.setDictionaries(lists)
        assertNull(SuffixChain.answer("toge4her", english).clearFix())
        SuffixChain.setDictionaries(null)
        // a word of the pack: "5" touched at its lower edge, over "y"
        val turkish = TurkishKeys.points("geli5or", low = setOf(4))
        assertEquals("geliyor", SuffixChain.answer("geli5or", turkish).clearFix()?.text)
        SuffixChain.fixTakenBack("geli5or", "geliyor")
        assertNull(SuffixChain.answer("geli5or", turkish).clearFix())
        // only these letters: another word with a digit is read as before
        assertEquals("geliyorum", SuffixChain.answer("geli5orum", TurkishKeys.points("geli5orum", low = setOf(4))).clearFix()?.text)

        SuffixChain.forget("toge4her")
        SuffixChain.setDictionaries(lists)
        assertEquals("together", SuffixChain.answer("toge4her", english).clearFix()?.text)
    }

    @Test
    fun aDigitFixThatChangedALetterTooMarksNothing() {
        SuffixChain.setEngineForTest(TestPack.engine())
        SuffixChain.setPictureForTest(TurkishKeys.pictureWithNumberRow)
        val points = TurkishKeys.points("geli5or", low = setOf(4))
        // what was written differs in a letter as well, or in its length: not the typed text with its digits read
        SuffixChain.fixTakenBack("geli5or", "gelıyor")
        SuffixChain.fixTakenBack("geli5or", "geliyorum")
        SuffixChain.fixTakenBack("geli5or", "geli5or")
        assertEquals("geliyor", SuffixChain.answer("geli5or", points).clearFix()?.text)
    }

    @Test
    fun aChangedLetterTakenBackStillMarksNothing() {
        SuffixChain.setEngineForTest(TestPack.engine())
        SuffixChain.setPictureForTest(TurkishKeys.pictureWithNumberRow)
        val wrongKey = TurkishKeys.points("yaoacak", 2 to 'p')
        assertEquals("yapacak", SuffixChain.answer("yaoacak", wrongKey).clearFix()?.text)
        SuffixChain.fixTakenBack("yaoacak", "yapacak")
        assertEquals("yapacak", SuffixChain.answer("yaoacak", wrongKey).clearFix()?.text)
    }

    /** [word] with the "4" at [index] touched just below its key, half way between "r" and "t": the tap speaks for both alike. */
    private fun betweenRAndT(word: String, index: Int): TouchPoints {
        val at = TurkishKeys.lowAt('4', (TurkishKeys.centre('r').first + TurkishKeys.centre('t').first) / 2, depth = 0.52)
        return TurkishKeys.points(word).let { TouchPoints(it.xs.copyOf().also { xs -> xs[index] = at.first }, it.ys.copyOf().also { ys -> ys[index] = at.second }, it.keptLetters) }
    }

    @Test
    fun theCountOfAWordIsTheHighestOfItsTwoSpellings() {
        SuffixChain.setEngineForTest(TestPack.engine())
        SuffixChain.setPictureForTest(TurkishKeys.pictureWithNumberRow)
        // "cat" far more common than "car": the lists decide between two readings the tap leaves open
        SuffixChain.setDictionaries(englishWith("cat" to 180, "car" to 60, "Car" to 90))
        val between = betweenRAndT("ca4", 2)
        assertEquals("cat", SuffixChain.answer("ca4", between).clearFix()?.text)
        // with a capital "car" counts 160: no longer 30 behind, and nothing is written
        SuffixChain.setDictionaries(englishWith("cat" to 180, "car" to 60, "Car" to 160))
        assertNull(SuffixChain.answer("ca4", between).clearFix())
    }

    @Test
    fun theMarkOutlivesTheTablesFile() {
        val file = File.createTempFile("personal", ".tsv").also { it.delete() }
        try {
            SuffixChain.setEngineForTest(TestPack.engine(), "tr", file)
            SuffixChain.setPictureForTest(UsKeys.picture)
            SuffixChain.fixTakenBack("yaptim", "yaptım")
            SuffixChain.saveNowForTest()
            SuffixChain.setEngineForTest(TestPack.engine(), "tr", file)
            SuffixChain.setPictureForTest(UsKeys.picture)
            assertNull(SuffixChain.answer("yaptim").clearFix())
            assertTrue(SuffixChain.keepsAsTyped("yaptim", null, false))
        } finally {
            file.delete()
        }
    }

    // ---- letters that are no word, and the keyboard's own first suggestion (design 7.20) --------------

    /** Dictionaries of English, in a sentence the bar takes for [sentence]: [words] with their counts. */
    private fun englishIn(sentence: Locale, vararg words: Pair<String, Int>): DictionaryFacilitator = englishWith(*words).also {
        Mockito.`when`(it.currentLocale).thenReturn(sentence)
    }

    /**
     * The capital `I` of the Turkish keys is the capital of `ı`, and in small letters by Turkish
     * rules `Its` is `ıts`, which no English list has. Asked that way alone, an English word that
     * starts with a capital `I` was taken for no word, and the rule could write `It's` for it.
     */
    @Test
    fun aWordWithACapitalIIsStillAWordOfAList() {
        SuffixChain.setEngineForTest(TestPack.engine())
        SuffixChain.setPictureForTest(TurkishKeys.pictureWithNumberRow)
        SuffixChain.setDictionaries(englishIn(Locale.ENGLISH, "its" to 180, "it's" to 200, "into" to 170, "intro" to 120))
        fun asked(typed: String, candidate: String): SuffixChain.SuggestionFix? {
            val points = TurkishKeys.points(typed.replace('I', 'ı'))
            return SuffixChain.suggestionFix(typed, candidate, null, points, false, SuffixChain.answer(typed, points, false))
        }
        // letters that are no word are looked at with these candidates
        assertEquals("It's", asked("Itz", "It's")?.word)
        assertEquals("Intro", asked("Inro", "Intro")?.word)
        // a word of the English list, typed with the capital of the Turkish keys, is not asked about
        assertNull(asked("Its", "It's"))
        assertNull(asked("Into", "Intro"))
    }

    @Test
    fun theFactsOfTheSuggestionRule() {
        SuffixChain.setEngineForTest(TestPack.engine())
        SuffixChain.setPictureForTest(TurkishKeys.pictureWithNumberRow)
        val lists = englishIn(Locale.ENGLISH, "what" to 190, "wash" to 120)
        SuffixChain.setDictionaries(lists)
        // "j" lies beside "h" and "s" beside "a": both touched towards the key that was meant
        val towards = TurkishKeys.points("wjst", 1 to 'h', 2 to 'a')
        fun asked(typed: String = "wjst", candidate: String = "what", points: TouchPoints? = towards, packSentence: Boolean = false) =
            SuffixChain.suggestionFix(typed, candidate, null, points, packSentence, SuffixChain.answer(typed, points, packSentence))
        val fix = asked()
        assertEquals("what", fix?.word)
        assertEquals(190, fix?.count)
        assertTrue(fix!!.writes)
        assertTrue(fix.support > 0.0 && fix.support < 1.0, "${fix.support}")
        // touched in the middle of the keys: looked at, and the touches do not speak for it
        val middle = asked(points = TurkishKeys.points("wjst"))!!
        assertFalse(middle.writes)
        assertTrue(middle.support > 0.0 && middle.support < fix.support, "${middle.support}")
        // without touch points the letters cannot be read as the word at all
        val untouched = asked(points = null)!!
        assertFalse(untouched.writes)
        assertEquals(0.0, untouched.support)
        // a candidate that is no word of another language's list
        val noWord = asked(candidate = "whxt")!!
        assertFalse(noWord.writes)
        assertEquals(0, noWord.count)
        // from here on the rule is not asked at all
        // the words before show a Turkish sentence; the bar goes by Turkish
        assertNull(asked(packSentence = true))
        SuffixChain.setDictionaries(englishIn(turkish, "what" to 190))
        assertNull(asked())
        // the typed letters are a word of a list
        SuffixChain.setDictionaries(englishIn(Locale.ENGLISH, "what" to 190, "wjst" to 40))
        assertNull(asked())
        // a word of the user's, written twice
        SuffixChain.setDictionaries(null) // without a keyboard around, the test is allowed to learn
        repeat(2) { SuffixChain.learn("wjst", false) }
        SuffixChain.setDictionaries(lists)
        assertNull(asked())
        SuffixChain.setDictionaries(null)
        SuffixChain.forget("wjst")
        SuffixChain.setDictionaries(lists)
        assertTrue(asked()!!.writes)
    }

    @Test
    fun takingBackASuggestionFixLeavesTheLettersAlone() {
        SuffixChain.setEngineForTest(TestPack.engine())
        SuffixChain.setPictureForTest(TurkishKeys.pictureWithNumberRow)
        val lists = englishIn(Locale.ENGLISH, "what" to 190, "wash" to 190)
        SuffixChain.setDictionaries(lists)
        val towards = TurkishKeys.points("wjst", 1 to 'h', 2 to 'a')
        fun asked() = SuffixChain.suggestionFix("wjst", "what", null, towards, false, SuffixChain.answer("wjst", towards))
        assertTrue(asked()!!.writes)
        SuffixChain.setDictionaries(null) // the test is allowed to learn
        // another word taken back for the same letters is not this rule's fix: nothing is marked
        SuffixChain.fixTakenBack("wjst", "wash")
        SuffixChain.setDictionaries(lists)
        assertTrue(asked()!!.writes)
        SuffixChain.setDictionaries(null)
        SuffixChain.fixTakenBack("Wjst", "What") // the capital that started the sentence changes nothing
        SuffixChain.setDictionaries(lists)
        assertNull(asked())
        // removed from the bar, the letters are read again
        SuffixChain.setDictionaries(null)
        SuffixChain.forget("wjst")
        SuffixChain.setDictionaries(lists)
        assertTrue(asked()!!.writes)
    }

    // ---- names ----------------------------------------------------------------------------------

    /**
     * Dictionaries of English, in a Turkish sentence: [words] with the number the list gives
     * each for how common it is (0 to 255).
     */
    private fun englishWith(vararg words: Pair<String, Int>): DictionaryFacilitator {
        val numbers = mapOf(*words)
        val mock = Mockito.mock(DictionaryFacilitator::class.java)
        Mockito.`when`(mock.mainLocale).thenReturn(Locale.ENGLISH) // the other language is the keyboard's own, as in the tests above
        Mockito.`when`(mock.currentLocale).thenReturn(turkish)
        Mockito.`when`(mock.isValidWord(Mockito.anyString(), Mockito.any(Locale::class.java))).thenAnswer {
            it.arguments[0] in numbers && (it.arguments[1] as Locale).language == "en"
        }
        Mockito.`when`(mock.mainDictionaryFrequency(Mockito.anyString(), Mockito.any(Locale::class.java))).thenAnswer {
            if ((it.arguments[1] as Locale).language == "en") numbers[it.arguments[0]] ?: Dictionary.NOT_A_PROBABILITY else Dictionary.NOT_A_PROBABILITY
        }
        return mock
    }

    /** The pack with names on the Turkish keys, with English beside it if [english] has words. */
    private fun withNames(vararg english: Pair<String, Int>) {
        SuffixChain.setEngineForTest(TestPack.engineForNames())
        SuffixChain.setPictureForTest(TurkishKeys.picture)
        if (english.isNotEmpty()) SuffixChain.setDictionaries(englishWith(*english))
    }

    @Test
    fun aRareSmallWordDoesNotHoldItsNameBack() {
        withNames("bill" to 131, "mike" to 60)
        assertEquals("Mike'ye", SuffixChain.answer("mikeye").clearFix()?.text)
        val common = SuffixChain.answer("billi")
        assertNull(common.clearFix())
        assertTrue("Bill'i" in common.suggestions.map { it.text }, common.suggestions.toString())
        // A word the list has with a capital only ("London") was never in question: here "ankara" is no word of English at all.
        assertEquals("Ankara'ya", SuffixChain.answer("ankaraya").clearFix()?.text)
    }

    @Test fun `a correction with a space in it splits the typed word`() {
        assertTrue(SuffixChain.splitsWord("gelbeniz", "gelme niz"))
        assertTrue(SuffixChain.splitsWord("gelbeniz", "gel be niz"))
        assertFalse(SuffixChain.splitsWord("gelbeniz", "gelmeniz"))
        assertFalse(SuffixChain.splitsWord("gelbeniz", "gelbeniz"))
        assertFalse(SuffixChain.splitsWord("dont", "don't"))
    }

    @Test
    fun aCorrectionThatTakesTheMarkOutIsKnown() {
        withNames()
        assertTrue(SuffixChain.dropsMark("Ankara'da", "Ankarada"))
        assertTrue(SuffixChain.dropsMark("merge'i", "mergei")) // any word, not only a name
        assertTrue(SuffixChain.dropsMark("ANKARA'DA", "Ankarada")) // capitals aside
        assertTrue(SuffixChain.dropsMark("IPHONE'U", "iphoneu")) // also as a language other than Turkish reads capitals
        assertFalse(SuffixChain.dropsMark("dont", "don't"))
        assertFalse(SuffixChain.dropsMark("Ankara'da", "Ankara'da"))
        // Also where the correction changes more than that: the mark the user typed is gone all the same.
        assertTrue(SuffixChain.dropsMark("Ankara'da", "Ankaraya"))
        assertTrue(SuffixChain.dropsMark("merge'i", "merge"))
        assertTrue(SuffixChain.dropsMark("Ankara'da", "Ankarada ya"))
        assertFalse(SuffixChain.dropsMark("merge'u", "merge'i")) // the mark stays
        SuffixChain.setEngineForTest(TestPack.engine()) // a pack without names has no mark
        assertFalse(SuffixChain.dropsMark("Ankara'da", "Ankarada"))
        SuffixChain.setEngineForTest(null)
        assertFalse(SuffixChain.dropsMark("Ankara'da", "Ankarada"))
    }

    @Test
    fun takingBackANameLeavesTheWordAlone() {
        withNames()
        val points = TurkishKeys.points("ankaraya")
        assertEquals("Ankara'ya", SuffixChain.answer("ankaraya", points).clearFix()?.text)
        assertFalse(SuffixChain.keepsAsTyped("ankaraya", points, false))

        SuffixChain.fixTakenBack("Ankaraya", "Ankara'ya") // the capital that started the sentence changes nothing
        assertNull(SuffixChain.answer("ankaraya", points).clearFix())
        assertTrue(SuffixChain.keepsAsTyped("ankaraya", points, false))
        // Only this word: another form of the name is written as before.
        assertEquals("Ankara'da", SuffixChain.answer("ankarada", TurkishKeys.points("ankarada")).clearFix()?.text)

        SuffixChain.forget("ankaraya")
        assertEquals("Ankara'ya", SuffixChain.answer("ankaraya", points).clearFix()?.text)
    }

    @Test
    fun takingBackACapitalBehindATypedMark() {
        withNames()
        assertEquals("Ankara'ya", SuffixChain.answer("ankara'ya").clearFix()?.text)
        SuffixChain.fixTakenBack("ankara'ya", "Ankara'ya")
        assertNull(SuffixChain.answer("ankara'ya").clearFix())
        assertTrue(SuffixChain.keepsAsTyped("ankara'ya", null, false))
        assertEquals("Ankara'ya", SuffixChain.answer("ankaraya").clearFix()?.text) // the joined letters are another word
    }

    @Test
    fun takingBackATypoFixThatMadeANameMarksNothing() {
        withNames()
        val wrongKey = TurkishKeys.points("ankarsya", 5 to 'a')
        assertEquals("Ankara'ya", SuffixChain.answer("ankarsya", wrongKey).clearFix()?.text)
        SuffixChain.fixTakenBack("ankarsya", "Ankara'ya")
        assertEquals("Ankara'ya", SuffixChain.answer("ankarsya", wrongKey).clearFix()?.text)
        assertFalse(SuffixChain.keepsAsTyped("ankarsya", wrongKey, false))
        // Neither does a fix that is no name at all.
        SuffixChain.fixTakenBack("masaya", "masada")
        assertFalse(SuffixChain.keepsAsTyped("masaya", null, false))
    }

    @Test
    fun takingBackARestoredName() {
        SuffixChain.setEngineForTest(TestPack.engineForNames())
        SuffixChain.setPictureForTest(UsKeys.picture)
        assertEquals("Gökhan'ın", SuffixChain.answer("gokhanin").clearFix()?.text)
        SuffixChain.fixTakenBack("gokhanin", "Gökhan'ın")
        assertNull(SuffixChain.answer("gokhanin").clearFix())
        assertTrue(SuffixChain.keepsAsTyped("gokhanin", null, false))
    }

    @Test
    fun theMarkOnANameOutlivesTheTablesFile() {
        val file = File.createTempFile("personal", ".tsv").also { it.delete() }
        try {
            SuffixChain.setEngineForTest(TestPack.engineForNames(), "tr", file)
            SuffixChain.setPictureForTest(TurkishKeys.picture)
            SuffixChain.fixTakenBack("ankaraya", "Ankara'ya")
            SuffixChain.fixTakenBack("ankara'da", "Ankara'da")
            SuffixChain.saveNowForTest()
            SuffixChain.setEngineForTest(TestPack.engineForNames(), "tr", file)
            SuffixChain.setPictureForTest(TurkishKeys.picture)
            assertNull(SuffixChain.answer("ankaraya").clearFix())
            assertTrue(SuffixChain.keepsAsTyped("ankaraya", null, false))
            assertNull(SuffixChain.answer("ankara'da").clearFix())
        } finally {
            file.delete()
        }
    }

    @Test
    fun aNameFormIsLearnedAndForgotten() {
        withNames()
        fun forms() = SuffixChain.suggest("ankara").map { it.text }
        assertTrue(forms().indexOf("Ankara'ya") in 0 until forms().indexOf("Ankara'da"), forms().toString())
        repeat(2) { SuffixChain.learn("Ankara'da", false) }
        assertTrue(forms().indexOf("Ankara'da") in 0 until forms().indexOf("Ankara'ya"), forms().toString())
        SuffixChain.forget("Ankara'da")
        assertTrue(forms().indexOf("Ankara'ya") in 0 until forms().indexOf("Ankara'da"), forms().toString())
    }

    @Test
    fun aTappedFormOfANameEndsTheWordOrGoesOn() {
        withNames()
        assertTrue(SuffixChain.usuallyEndsAfter("Ankara'ya"))  // nothing is built on it
        assertTrue(SuffixChain.usuallyEndsAfter("Ankara'da"))  // 300 of 360
        assertTrue(SuffixChain.continues("Ankara", "Ankara'ya"))
        assertTrue(SuffixChain.continues("Ankara'da", "Ankara'daki"))
        assertFalse(SuffixChain.continues("Ankara", "Ahmet'in"))
        assertFalse(SuffixChain.continues("Ankara'ya", "Ankara'da"))
    }

    @Test
    fun aNameAsTheRuleWritesItIsSpelledRight() {
        withNames()
        for (word in listOf("Ankara", "Ankara'ya", "Ahmetler", "İstanbul'da", "ANKARA'YA")) assertTrue(SuffixChain.acceptsSpelling(word, turkish), word)
        for (word in listOf("Ankara'lar", "zzxqwk", "ankara'ya", "Ankaraya")) assertFalse(SuffixChain.acceptsSpelling(word, turkish), word)
        assertFalse(SuffixChain.acceptsSpelling("Ankara'ya", Locale.GERMAN)) // the engine is not in use for that language
        SuffixChain.setEngineForTest(TestPack.engine())
        assertFalse(SuffixChain.acceptsSpelling("Ankara'ya", turkish))
    }

    // ---- the tables of word pairs (design 7.21) ------------------------------------------------

    /**
     * An English layout with Turkish added, in a sentence of [sentence]. The main dictionaries
     * count the words of [counts], named as language and word; every other word they lack.
     */
    private fun countingDictionaries(sentence: Locale, vararg counts: Pair<String, Int>): DictionaryFacilitator {
        val byWord = counts.toMap()
        val mock = Mockito.mock(DictionaryFacilitator::class.java)
        Mockito.`when`(mock.mainLocale).thenReturn(Locale.ENGLISH)
        Mockito.`when`(mock.currentLocale).thenReturn(sentence)
        Mockito.`when`(mock.mainDictionaryFrequency(Mockito.anyString(), Mockito.any(Locale::class.java))).thenAnswer {
            byWord["${(it.arguments[1] as Locale).language} ${it.arguments[0]}"] ?: Dictionary.NOT_A_PROBABILITY
        }
        return mock
    }

    private val listed = arrayOf("tr güzel" to 120, "tr geldim" to 90, "tr bu" to 200, "en good" to 150, "en I" to 220, "en in" to 210, "en the" to 250)

    private fun withTables(sentence: Locale = turkish, vararg more: Pair<String, Int>) {
        SuffixChain.setEngineForTest(TestPack.engine())
        SuffixChain.setNextWordsForTest(listOf(TestPack.turkishNextWords(), TestPack.englishNextWords()))
        SuffixChain.setDictionaries(countingDictionaries(sentence, *listed, *more))
    }

    @AfterTest
    fun withoutTables() {
        SuffixChain.setNextWordsForTest(emptyList())
        SuffixChain.setBlockOffensiveForTest(null)
    }

    @Test
    fun thePackLanguagesTableAnswersInItsSentence() {
        withTables()
        val answer = SuffixChain.nextWords("çok")!!
        assertEquals("tr", answer.language)
        assertEquals(listOf("güzel", "iyi"), answer.words) // a list has the first, the pack the second; nobody has the third
        assertEquals(listOf("güzel"), SuffixChain.nextWords("Çok", letters = "g")!!.words)
        assertEquals(listOf("güzel"), SuffixChain.nextWords("çok", limit = 1)!!.words)
        assertNull(SuffixChain.nextWords("çok", letters = "x"))
        assertNull(SuffixChain.nextWords(null))
        assertNull(SuffixChain.nextWords("kalem")) // no table has the word before
    }

    /**
     * HeliBoard's own switch decides (the owner, 2026-12-23): a word the table marks as held back
     * is no guess while "Block offensive words" is on, and a guess like any other with it off.
     */
    @Test
    fun aWordTheTableHoldsBackIsAGuessOnlyWithBlockOffensiveWordsOff() {
        withTables()
        SuffixChain.setNextWordsForTest(listOf(TestPack.nextWords("tr", Triple("çok", "güzel", 90L), Triple("çok", "iyi", 80L), heldBack = setOf("güzel"))))
        assertEquals(listOf("iyi"), SuffixChain.nextWords("çok")!!.words) // the switch as it is installed: on
        assertEquals(listOf("iyi"), SuffixChain.nextWords("çok", letters = "")!!.words)
        assertNull(SuffixChain.nextWords("çok", letters = "g"))
        SuffixChain.setBlockOffensiveForTest(false)
        assertEquals(listOf("güzel", "iyi"), SuffixChain.nextWords("çok")!!.words)
        assertEquals(listOf("güzel"), SuffixChain.nextWords("çok", letters = "g")!!.words)
    }

    /** The marks in the tables are what keeps offensive words back (`HeldBackTest` on the PC); this is a second, smaller net. */
    @Test
    fun aWordTheListCountsAsZeroIsNoGuess() {
        withTables(turkish, "tr iyi" to 0) // the list holds the word with a count of 0; the pack knows it
        assertEquals(listOf("güzel"), SuffixChain.nextWords("çok")!!.words)
        SuffixChain.setBlockOffensiveForTest(false) // "Block offensive words" switched off
        assertEquals(listOf("güzel", "iyi"), SuffixChain.nextWords("çok")!!.words)
    }

    @Test
    fun anotherLanguagesTableAnswersForItsWord() {
        withTables()
        val answer = SuffixChain.nextWords("very")!!
        assertEquals("en", answer.language)
        assertEquals(listOf("good"), answer.words)
        assertEquals(listOf("I"), SuffixChain.nextWords("when")!!.words) // the list has it with its capital
    }

    @Test
    fun inASentenceOfAnotherLanguageItsTableIsAskedFirst() {
        withTables(Locale.ENGLISH)
        val start = SuffixChain.nextWords(Sentences.START)!!
        assertEquals("en", start.language)
        assertEquals(listOf("in", "the"), start.words)
        assertEquals("tr", SuffixChain.nextWords("çok")!!.language) // English has nothing behind it
        withTables(turkish)
        assertEquals(listOf("bu", "iyi"), SuffixChain.nextWords(Sentences.START)!!.words)
    }

    /** German beside Turkish and English: it has no table, so its sentence gets no guess from theirs. */
    @Test
    fun aSentenceInALanguageWithoutATableGetsNoGuess() {
        withTables(Locale.GERMAN)
        assertNull(SuffixChain.nextWords("very"))
        assertNull(SuffixChain.nextWords("çok", letters = "g"))
        assertNull(SuffixChain.nextWords(Sentences.START))
    }

    @Test
    fun withoutATableOrDictionariesThereIsNoGuess() {
        withTables()
        SuffixChain.setNextWordsForTest(emptyList())
        assertNull(SuffixChain.nextWords("çok"))
        withTables()
        SuffixChain.setDictionaries(null)
        assertNull(SuffixChain.nextWords("çok"))
        withTables()
        SuffixChain.setEngineForTest(null)
        assertNull(SuffixChain.nextWords("çok"))
    }

    @Test
    fun aDamagedTableIsLeftOutAndTheOthersAreOpened() {
        val good = TestPack.nextWordsBytes("en", Triple("very", "good", 90L))
        val opened = SuffixChain.openTables(listOf("tr.next", "en.next", "sv.next")) { name ->
            when (name) {
                "tr.next" -> ByteBuffer.wrap(ByteArray(10))        // not a table
                "en.next" -> ByteBuffer.wrap(good)
                else -> throw java.io.IOException("cannot be read") // as a file stored compressed would be
            }
        }
        assertEquals(listOf("en"), opened.map { it.language })
        assertTrue(SuffixChain.openTables(emptyList()) { ByteBuffer.wrap(good) }.isEmpty())
    }

    private fun wordsBefore(word: String) = NgramContext(NgramContext.WordInfo(word))

    @Test
    fun theWordBeforeIsReadFromTheTextWithoutTheTypedLetters() {
        val none = NgramContext.EMPTY_PREV_WORDS_INFO
        assertEquals("çok", SuffixChain.wordBefore("çok, g", "g", none)) // across the comma
        assertEquals("çok", SuffixChain.wordBefore("çok ", "", none))
        assertEquals(Sentences.START, SuffixChain.wordBefore("Geldim. ", "", none))
        assertEquals(Sentences.START, SuffixChain.wordBefore("", "", none))
        assertEquals(Sentences.START, SuffixChain.wordBefore("g", "g", none))
        assertNull(SuffixChain.wordBefore("saat 5 g", "g", none)) // a number in between
    }

    @Test
    fun withoutATextTheKeyboardsOwnWordBeforeIsTaken() {
        assertEquals("çok", SuffixChain.wordBefore(null, "", wordsBefore("çok")))
        assertEquals(Sentences.START, SuffixChain.wordBefore(null, "g", NgramContext.BEGINNING_OF_SENTENCE))
        assertNull(SuffixChain.wordBefore(null, "", NgramContext.EMPTY_PREV_WORDS_INFO))
        // a text that does not end with the typed letters is out of step with the typing: it is not read
        assertEquals("çok", SuffixChain.wordBefore("başka bir", "g", wordsBefore("çok")))
    }

    @Test
    fun aWordAtTheStartOfACutTextIsNotTaken() {
        val none = NgramContext.EMPTY_PREV_WORDS_INFO
        val cut = "x".repeat(40) + " güzel g" // as long as the keyboard asks for: the text may begin inside a word
        assertEquals(48, cut.length)
        assertEquals("güzel", SuffixChain.wordBefore(cut, "g", none))
        assertNull(SuffixChain.wordBefore("x".repeat(46) + " g", "g", none))
        assertEquals("xx", SuffixChain.wordBefore("xx g", "g", none))
        assertNull(SuffixChain.wordBefore(" ".repeat(48), "", none)) // nothing can be told from it, not even a start
    }

    @Test
    fun aTappedGuessOfThePackFollowsTheChainRuleAndAnotherDoesNot() {
        withTables()
        fun guess(source: Dictionary) = info("iyi", source, SuggestedWordInfo.KIND_PREDICTION)
        assertTrue(SuffixChain.handles(guess(SuffixChain.NEXT_SOURCE), turkish, emptyList(), enabledBySetting = true))
        assertFalse(SuffixChain.handles(guess(SuffixChain.NEXT_OTHER_SOURCE), turkish, emptyList(), enabledBySetting = true))
        assertTrue(SuffixChain.isFromTable(guess(SuffixChain.NEXT_SOURCE)))
        assertTrue(SuffixChain.isFromTable(guess(SuffixChain.NEXT_OTHER_SOURCE)))
        assertFalse(SuffixChain.isFromTable(guess(SuffixChain.SOURCE)))
    }

    // ---- two words before (design 7.33) ---------------------------------------------------------

    private fun two(text: CharSequence?, typed: String, context: NgramContext = NgramContext.EMPTY_PREV_WORDS_INFO) =
        SuffixChain.wordsBefore(text, typed, context)?.let { it.word to it.twoBack }

    @Test
    fun theTwoWordsBeforeAreReadFromTheText() {
        assertEquals("nice" to "a", two("have a nice ", ""))
        assertEquals("nice" to "a", two("have a nice d", "d"))
        assertEquals("nice" to "a", two("have a, nice ", "")) // across a comma
        assertEquals("Have" to Sentences.START, two("Have ", ""))
        assertEquals("Have" to Sentences.START, two("Done. Have ", ""))
        assertEquals(Sentences.START to null, two("", ""))
        assertEquals("çok" to null, two("saat 5 çok ", "")) // a number before the word before
        assertNull(two("saat 5 g", "g"))
        assertEquals("nice", SuffixChain.wordBefore("have a nice ", "", NgramContext.EMPTY_PREV_WORDS_INFO))
    }

    @Test
    fun aSecondWordBackCutByTheTextTheKeyboardGetsIsNotTold() {
        val long = "b".repeat(16)
        val cut = "a".repeat(30) + " " + long + " " // as long as the keyboard asks for: it may begin inside the second word back
        assertEquals(48, cut.length)
        assertEquals(long to null, two(cut, ""))
        assertEquals(long, SuffixChain.wordBefore(cut, "", NgramContext.EMPTY_PREV_WORDS_INFO)) // the word before as today
        // a shorter text is whole, and so is a second word back behind a space
        assertEquals(long to "a".repeat(29), two(cut.drop(1), ""))
        assertEquals(long to "a".repeat(29), two(" " + cut.drop(1), ""))
    }

    @Test
    fun withoutTextTheTwoWordsComeFromTheNgramContext() {
        fun context(vararg words: String?) =
            NgramContext(*words.map { if (it == null) NgramContext.WordInfo.BEGINNING_OF_SENTENCE_WORD_INFO else NgramContext.WordInfo(it) }.toTypedArray())
        assertEquals("nice" to "a", two(null, "", context("nice", "a")))
        assertEquals("Have" to Sentences.START, two(null, "", context("Have", null)))
        assertEquals("nice" to null, two(null, "", context("nice")))
        assertEquals("nice" to null, two(null, "", context("nice", "")))
        assertEquals(Sentences.START to null, two(null, "g", NgramContext.BEGINNING_OF_SENTENCE))
        assertNull(two(null, "", NgramContext.EMPTY_PREV_WORDS_INFO))
        // a text that does not end with the typed letters is out of step with the typing: it is not read
        assertEquals("nice" to "a", two("another text", "g", context("nice", "a")))
    }

    @Test
    fun aGuessFromTwoWordsBeforeHasItsOwnSource() {
        withTables(Locale.ENGLISH, *TestPack.phraseWords.toList().toTypedArray())
        val guesses = SuffixBar.nextWords("nice", CapsMode.OFF, twoBack = "a")
        assertEquals(listOf("day", "guy", "one"), guesses.map { it.word })
        assertTrue(SuffixChain.isFromTwoWords(guesses[0]) && SuffixChain.isFromTwoWords(guesses[1]))
        assertFalse(SuffixChain.isFromTwoWords(guesses[2])) // a pair's guess
        assertTrue(guesses.all { SuffixChain.isFromTable(it) })
        assertSame(SuffixChain.NEXT_TWO_OTHER_SOURCE, guesses[0].sourceDict)
        assertSame(SuffixChain.NEXT_OTHER_SOURCE, guesses[2].sourceDict)
        assertFalse(SuffixChain.handles(guesses[0], turkish, emptyList(), enabledBySetting = true)) // tapped like a guess of HeliBoard's
        val answer = SuffixChain.nextWords("nice", twoBack = "a")!!
        assertEquals(2, answer.fromTwo)
        assertEquals(120, answer.share) // 60 of 100, of 200
        assertEquals(0, SuffixChain.nextWords("nice")!!.fromTwo)
        // a word of the pack follows the chain rule when tapped, as a pair's guess of the pack does
        withTables(turkish)
        val ofPack = SuffixBar.nextWords("yapacak", CapsMode.OFF, twoBack = "çok").first()
        assertEquals("iyi", ofPack.word)
        assertSame(SuffixChain.NEXT_TWO_SOURCE, ofPack.sourceDict)
        assertTrue(SuffixChain.handles(ofPack, turkish, emptyList(), enabledBySetting = true))
        assertTrue(SuffixChain.isFromTable(ofPack) && SuffixChain.isFromTwoWords(ofPack))
        // the mark of a guess that took the first place is its score, and only on a guess from two words
        assertFalse(SuffixChain.tookTheMiddle(ofPack))
        assertTrue(SuffixChain.tookTheMiddle(SuffixBar.beforeWord(emptyList(), CapsMode.OFF, Sentences.Before("yapacak", "çok")).first()))
        assertFalse(SuffixChain.tookTheMiddle(info("iyi", SuffixChain.NEXT_SOURCE, SuggestedWordInfo.KIND_PREDICTION)))
    }

    @Test
    fun theWordBeforeATappedFormIsReadWhereTheTextEndsWithTheForm() {
        assertEquals("çok", SuffixChain.wordBeforeForm("yapacak", "çok yapacak "))
        assertEquals("çok", SuffixChain.wordBeforeForm("yapacak", "çok, Yapacak ")) // capitals aside, across a comma
        assertEquals(Sentences.START, SuffixChain.wordBeforeForm("yapacak", "Yapacak "))
        assertNull(SuffixChain.wordBeforeForm("yapacak", null))
        assertNull(SuffixChain.wordBeforeForm("yapacak", "çok başka ")) // the text has moved on
        assertNull(SuffixChain.wordBeforeForm("yapacak", "5 yapacak "))
        val cut = "a".repeat(39) + " yapacak " // as long as the keyboard asks for: the word before may be cut
        assertEquals(48, cut.length)
        assertNull(SuffixChain.wordBeforeForm("yapacak", cut))
        assertEquals("a".repeat(38), SuffixChain.wordBeforeForm("yapacak", cut.drop(1)))
    }

    @Test
    fun aTableOfVersionTwoIsLeftOutAndThePackStillLoads() {
        val old = TestPack.nextWordsBytes("en", Triple("very", "good", 90L)).also { it[4] = 2 } // the version of 0.23.1's files
        val good = TestPack.nextWordsBytes("tr", Triple("çok", "iyi", 90L))
        val opened = SuffixChain.openTables(listOf("en.next", "tr.next")) { name -> ByteBuffer.wrap(if (name == "en.next") old else good) }
        assertEquals(listOf("tr"), opened.map { it.language })
        assertTrue(SuffixChain.openTables(listOf("en.next")) { ByteBuffer.wrap(old) }.isEmpty())
    }

    @Test
    fun theBarsLanguageIsTheSentences() {
        withTables(Locale.ENGLISH)
        assertEquals("en", SuffixChain.barLanguage())
        withTables(turkish)
        assertEquals("tr", SuffixChain.barLanguage())
        SuffixChain.setEngineForTest(null)
        assertEquals("", SuffixChain.barLanguage())
    }
    // ---- Swedish å and ä from a plain a (design 7.31) ------------------------------------------

    /** Turkish keys, Swedish with Turkish added, the Swedish table, in a sentence read as [sentence]. */
    private fun withTwins(sentence: Locale, main: Locale = TwinFacts.swedish) {
        SuffixChain.setEngineForTest(TestPack.engine())
        SuffixChain.setPictureForTest(TurkishKeys.picture)
        SuffixChain.setNextWordsForTest(listOf(TwinFacts.table()))
        SuffixChain.setDictionaries(TwinFacts.dictionaries(sentence, main))
    }

    @Test
    fun inASwedishSentenceTheWordBeforeChoosesTheTwin() {
        withTwins(TwinFacts.swedish)
        val answer = SuffixChain.markedTwin("ar", "jag")
        assertEquals("är", answer?.writes)
        assertEquals(MarkedTwins.Step.PAIR, answer?.step)
        assertEquals(MarkedTwins.Place.READ, answer?.place)
        assertEquals("år", SuffixChain.markedTwin("ar", "två")?.writes)
        assertEquals("är", SuffixChain.markedTwin("ar", "två")?.second)
        // the typed letters are what the table has most: the twin is offered
        val typed = SuffixChain.markedTwin("har", "jag")
        assertNull(typed?.writes)
        assertEquals("här", typed?.offer)
        // without a pair the list's count decides, also where no word before can be told
        assertEquals("är", SuffixChain.markedTwin("ar", null)?.writes)
        assertEquals(MarkedTwins.Step.COUNT, SuffixChain.markedTwin("ar", null)?.step)
    }

    @Test
    fun inAnotherSentenceOnlyAClearlySwedishWordBeforeLetsATwinBeWritten() {
        withTwins(turkish)
        val answer = SuffixChain.markedTwin("ar", "jag")
        assertEquals("är", answer?.writes)
        assertEquals(MarkedTwins.Place.BEFORE, answer?.place)
        // `han` is a common word of Turkish too, and the start of a sentence says nothing
        assertNull(SuffixChain.markedTwin("ar", "han"))
        assertNull(SuffixChain.markedTwin("ar", Sentences.START))
        assertNull(SuffixChain.markedTwin("ar", null))
        // behind a clearly Swedish word a count alone writes nothing
        assertNull(SuffixChain.markedTwin("ar", "det"))
    }

    @Test
    fun typedLettersThatAreAWordOfAnotherLanguageStandWithItsCount() {
        withTwins(TwinFacts.swedish)
        // `dar` is a Turkish word of the list (100) and no Swedish one; `där` counts 170
        assertEquals("där", SuffixChain.markedTwin("dar", "jag")?.writes)
        // `da` counts 220 in Turkish, `då` 190 in Swedish: it stays and the twin is offered
        val stays = SuffixChain.markedTwin("da", "jag")
        assertNull(stays?.writes)
        assertEquals("då", stays?.offer)
        // letters that are a word nowhere are the corrector's
        assertNull(SuffixChain.markedTwin("fran", "jag"))
    }

    @Test
    fun aFirstCapitalIsAskedAsTheSmallWordAndAsTheName() {
        withTwins(TwinFacts.swedish)
        assertEquals("är", SuffixChain.markedTwin("Ar", "jag")?.writes)
        assertEquals("åsa", SuffixChain.markedTwin("Asa", "jag")?.writes)
        assertNull(SuffixChain.markedTwin("asa", "jag"))
        assertNull(SuffixChain.markedTwin("AR", "jag"))
    }

    @Test
    fun withoutATableSwedishOrMissingKeysNoTwinIsAsked() {
        withTwins(TwinFacts.swedish)
        SuffixChain.setNextWordsForTest(emptyList())
        assertNull(SuffixChain.markedTwin("ar", "jag"))
        SuffixChain.setNextWordsForTest(listOf(TestPack.turkishNextWords()))
        assertNull(SuffixChain.markedTwin("ar", "jag"))
        // Swedish is not one of the keyboard's languages
        withTwins(TwinFacts.swedish, main = Locale.ENGLISH)
        assertNull(SuffixChain.markedTwin("ar", "jag"))
        // a keyboard with keys for both letters, and one with a key for `ä` alone
        withTwins(TwinFacts.swedish)
        SuffixChain.setPictureForTest(KeyboardLetters.pictureOf(TwinFacts.keysWith("åä"), turkish))
        assertNull(SuffixChain.markedTwin("ar", "jag"))
        SuffixChain.setPictureForTest(KeyboardLetters.pictureOf(TwinFacts.keysWith("ä"), turkish))
        // `är` has a key and is never read from an `a`: behind `jag` only the count of `år` is left to speak
        assertEquals("år", SuffixChain.markedTwin("ar", "jag")?.writes)
        assertEquals(MarkedTwins.Step.COUNT, SuffixChain.markedTwin("ar", "jag")?.step)
        assertNull(SuffixChain.markedTwin("ar", "två")?.second)
        // no dictionaries, no pack
        SuffixChain.setDictionaries(null)
        assertNull(SuffixChain.markedTwin("ar", "två"))
        SuffixChain.setEngineForTest(null)
        assertNull(SuffixChain.markedTwin("ar", "två"))
    }

    @Test
    fun aTwinMarksNothingAsLeftAlone() {
        withTwins(TwinFacts.swedish)
        SuffixChain.fixTakenBack("ar", "är")
        assertEquals("är", SuffixChain.markedTwin("ar", "jag")?.writes)
        assertFalse(SuffixChain.keepsAsTyped("ar", null, false))
    }

    // ---- letters that are a word nowhere (design 7.34) ----

    @Test fun `the order list is read and chooses where no pair speaks`() {
        val read = SuffixChain.readOrder { "ater\täter\tåter\nförlat\tförlåt\tförlät\n".byteInputStream() }
        assertEquals(listOf("äter", "åter"), read.of("ater"))
        assertEquals(2, read.size)
        withTwins(TwinFacts.swedish)
        SuffixChain.setTwinOrderForTest(TwinFacts.order())
        val answer = SuffixChain.markedTwin("ater", "bilen", "åter")
        assertEquals("äter", answer?.writes)
        assertEquals("åter", answer?.second)
        assertEquals(MarkedTwins.Step.ORDER, answer?.step)
        assertEquals(MarkedTwins.Place.CORRECTOR, answer?.place)
        // a pair comes first, and the start of a sentence goes by the order list
        assertEquals("åter", SuffixChain.markedTwin("ater", "kom", "åter")?.writes)
        assertEquals(MarkedTwins.Step.PAIR, SuffixChain.markedTwin("ater", "kom", "äter")?.step)
        assertEquals("förlåt", SuffixChain.markedTwin("Förlat", Sentences.START, "Förlät")?.writes)
        // the sentence's language is not asked
        withTwins(TwinFacts.turkish)
        SuffixChain.setTwinOrderForTest(TwinFacts.order())
        assertEquals("äter", SuffixChain.markedTwin("ater", "bugün", "åter")?.writes)
        // without the corrector's word, with one that is no twin, and for letters with one twin, nothing is asked
        assertNull(SuffixChain.markedTwin("ater", "bugün"))
        assertNull(SuffixChain.markedTwin("ater", "bugün", "after"))
        assertNull(SuffixChain.markedTwin("hjalpa", "bugün", "hjälpa"))
    }

    @Test fun `without an order list the count decides`() {
        withTwins(TwinFacts.swedish)
        val answer = SuffixChain.markedTwin("ater", "bilen", "äter")
        assertEquals("åter", answer?.writes) // 146 over 132
        assertEquals("äter", answer?.second)
        assertEquals(MarkedTwins.Place.CORRECTOR, answer?.place)
    }

    @Test fun `an order list that is missing or cannot be read is no list`() {
        assertEquals(0, SuffixChain.readOrder { null }.size)
        assertEquals(0, SuffixChain.readOrder { throw java.io.IOException("no such file") }.size)
        assertEquals(0, SuffixChain.readOrder { "ater\täter\n".byteInputStream() }.size)
        assertEquals(0, SuffixChain.readOrder { "ater\täter\tåter\nater\tåter\täter\n".byteInputStream() }.size)
    }

    @Test fun `a new engine starts without the order list of the one before`() {
        withTwins(TwinFacts.swedish)
        SuffixChain.setTwinOrderForTest(TwinFacts.order())
        withTwins(TwinFacts.swedish)
        assertEquals("åter", SuffixChain.markedTwin("ater", "bilen", "äter")?.writes)
    }
}
