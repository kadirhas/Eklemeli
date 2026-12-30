// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import helium314.keyboard.latin.CapsMode
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.DictionaryFacilitator
import helium314.keyboard.latin.InputStyle
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import helium314.keyboard.latin.suggestions.SuggestedWords
import suffixchain.engine.Sentences
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.robolectric.RobolectricTestRunner
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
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

    /** Dictionaries of a keyboard with English first and Turkish added, in a Turkish sentence; [words] are English. */
    private fun englishWords(vararg words: String): DictionaryFacilitator {
        val mock = Mockito.mock(DictionaryFacilitator::class.java)
        Mockito.`when`(mock.mainLocale).thenReturn(Locale.ENGLISH)
        Mockito.`when`(mock.currentLocale).thenReturn(Locale.forLanguageTag("tr"))
        Mockito.`when`(mock.isValidWord(Mockito.anyString(), Mockito.any(Locale::class.java))).thenAnswer {
            it.arguments[0] in words && (it.arguments[1] as Locale).language == "en"
        }
        // Each of them a common word of English: the list counts it 150 of 255.
        Mockito.`when`(mock.mainDictionaryFrequency(Mockito.anyString(), Mockito.any(Locale::class.java))).thenAnswer {
            if (it.arguments[0] in words && (it.arguments[1] as Locale).language == "en") 150 else Dictionary.NOT_A_PROBABILITY
        }
        return mock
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

    // ------- the offer stands where the strip shows it (7.17) ---------

    private fun bar(vararg words: String) = words.map { info(it, turkish) }.toMutableList()

    @Test
    fun anOfferBehindTheShownEntriesMovesUp() {
        // the typed word twice (the second one is shown in the middle), two words, the offer, one more
        val list = bar("kalım", "kalım", "kalımı", "kalıma", "kalın", "kalımlı")
        SuffixBar.keepOfferShown(list, "kalın", 3)
        assertEquals(listOf("kalım", "kalım", "kalımı", "kalın", "kalıma", "kalımlı"), words(list))
        // from further back as well; nothing is lost and nothing doubled
        val late = bar("kalım", "kalım", "kalımı", "kalıma", "kalımlı", "kalın")
        SuffixBar.keepOfferShown(late, "kalın", 3)
        assertEquals(listOf("kalım", "kalım", "kalımı", "kalın", "kalıma", "kalımlı"), words(late))
    }

    @Test
    fun anOfferInFrontStays() {
        val last = bar("kalım", "kalımı", "kalıma", "kalın", "kalımlı")
        SuffixBar.keepOfferShown(last, "kalın", 3)
        assertEquals(listOf("kalım", "kalımı", "kalıma", "kalın", "kalımlı"), words(last))
        val earlier = bar("kalım", "kalımı", "kalın", "kalıma", "kalımlı")
        SuffixBar.keepOfferShown(earlier, "kalın", 3)
        assertEquals(listOf("kalım", "kalımı", "kalın", "kalıma", "kalımlı"), words(earlier))
    }

    @Test
    fun aShortListIsLeft() {
        val short = bar("kalım", "kalıp", "kalın")
        SuffixBar.keepOfferShown(short, "kalın", 3)
        assertEquals(listOf("kalım", "kalıp", "kalın"), words(short))
        // a list without the word, and a bar without an offer
        val without = bar("kalım", "kalım", "kalımı", "kalıma", "kalımlı")
        SuffixBar.keepOfferShown(without, "kalın", 3)
        assertEquals(listOf("kalım", "kalım", "kalımı", "kalıma", "kalımlı"), words(without))
        SuffixBar.keepOfferShown(without, null, 3)
        assertEquals(listOf("kalım", "kalım", "kalımı", "kalıma", "kalımlı"), words(without))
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
            words(SuffixBar.afterAutomaticSpace(continuations, nextWords, usuallyEnds = true)),
        )
        assertEquals(listOf("yapacağım", "ben", "bir"), words(SuffixBar.afterAutomaticSpace(continuations.take(1), nextWords, usuallyEnds = true)))
        assertEquals(listOf("ben", "bir"), words(SuffixBar.afterAutomaticSpace(emptyList(), nextWords, usuallyEnds = true)))
    }

    @Test
    fun behindAFormThatUsuallyGoesOnThreeContinuationsThenTheNextWord() {
        val continuations = engine("geliyorum", "geliyorsun", "geliyormuş", "geliyordu")
        val nextWords = listOf(info("ben", turkish))
        assertEquals(
            listOf("geliyorum", "geliyorsun", "geliyormuş", "ben", "geliyordu"),
            words(SuffixBar.afterAutomaticSpace(continuations, nextWords, usuallyEnds = false)),
        )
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

    // ---- Turkish typed without the Turkish letters (a US layout) ---------------------------------

    private fun typePlain(picture: KeyboardPicture = UsKeys.picture) {
        SuffixChain.setEngineForTest(TestPack.engineForPlainTyping())
        SuffixChain.setPictureForTest(picture)
    }

    private fun plain(typed: String, capsMode: CapsMode = CapsMode.OFF, vararg towards: Pair<Int, Char>) =
        SuffixBar.answer(typed, capsMode, UsKeys.points(typed, *towards))

    @Test
    fun aRestoreIsTheBarsFix() {
        typePlain()
        val answer = plain("yaptim")
        assertEquals("yaptım", answer.fix?.word)
        assertTrue(answer.fixIsRestore)
        assertFalse(answer.fixIsForStart)
        assertEquals(null, answer.offer)
        // On a Turkish layout the same letters get no fix, and the answer is not called a restore.
        SuffixChain.setPictureForTest(TurkishKeys.picture)
        val onTurkishKeys = SuffixBar.answer("yaptim", CapsMode.OFF, TurkishKeys.points("yaptim"))
        assertEquals(null, onTurkishKeys.fix)
        assertFalse(onTurkishKeys.fixIsRestore)
    }

    @Test
    fun aRestoreKeepsTheCapitals() {
        typePlain()
        assertEquals("Yaptım", plain("Yaptim", CapsMode.MANUAL).fix?.word)
        assertEquals("YAPTIM", plain("YAPTİM", CapsMode.MANUAL_LOCKED).fix?.word) // the "i" key writes "İ" in Turkish
        assertEquals("Gün", plain("Gun", CapsMode.AUTO).fix?.word)
    }

    @Test
    fun theOtherReadingIsOffered() {
        typePlain()
        val answer = plain("oldu")
        assertEquals(null, answer.fix)
        assertFalse(answer.fixIsRestore)
        assertEquals("öldü", answer.offer?.word)
        val bar = words(SuffixBar.merge("oldu", emptyList(), answer.entries, false, true, answer.fix, false, answer.offer))
        assertTrue("öldü" in bar.take(3), bar.toString())
        assertEquals(1, bar.count { it == "öldü" })
    }

    @Test
    fun aWordThatIsOnlyOfferedARestoreShowsIt() {
        // English first: "gun" stays at the start of a sentence, and "gün" is on the bar.
        typePlain(UsKeys.pictureOfAnotherLanguage)
        SuffixChain.setDictionaries(englishWords("gun"))
        val answer = plain("gun")
        assertEquals(null, answer.fix)
        assertEquals("gün", answer.offer?.word)
    }

    @Test
    fun theRestoredWordIsShownOnce() {
        typePlain()
        val answer = plain("yaptim")
        val bar = words(SuffixBar.merge("yaptim", listOf(info("yaptık", turkish)), answer.entries, false, true, answer.fix, false, answer.offer))
        assertEquals("yaptım", bar[0])
        assertEquals(1, bar.count { it == "yaptım" })
    }

    @Test
    fun aWrongKeyBesidePlainLettersIsAFixForTheStartOfAWord() {
        typePlain()
        val answer = plain("gub", CapsMode.OFF, 2 to 'n')
        assertEquals("gün", answer.fix?.word)
        assertFalse(answer.fixIsRestore)
        assertTrue(answer.fixIsForStart)
        // touched in the middle of the key, "güb" only begins a word
        assertEquals(null, plain("gub").fix)
    }

    // ---- names of the pack (TestPack's names, the picture of the Turkish keys) -------------------

    private fun typeNames(vararg english: String) {
        SuffixChain.setEngineForTest(TestPack.engineForNames())
        SuffixChain.setPictureForTest(TurkishKeys.picture)
        if (english.isNotEmpty()) SuffixChain.setDictionaries(englishWords(*english))
    }

    /** The answer for [typed]; the apostrophe has no key on the letters, so text with one comes without touch points. */
    private fun named(typed: String, capsMode: CapsMode = CapsMode.OFF) =
        SuffixBar.answer(typed, capsMode, if (typed.all(Char::isLetter)) TurkishKeys.points(typed) else null)

    @Test
    fun aNameIsTheBarsFix() {
        typeNames()
        val answer = named("ankaraya")
        assertEquals("Ankara'ya", answer.fix?.word)
        assertTrue(answer.fixIsName)
        assertFalse(answer.fixIsRestore)
        assertFalse(answer.fixIsForStart)
        // A wrong key in a name is a guess about a mistake, as any typo fix is.
        val typo = SuffixBar.answer("ankarsya", CapsMode.OFF, TurkishKeys.points("ankarsya", 5 to 'a'))
        assertEquals("Ankara'ya", typo.fix?.word)
        assertFalse(typo.fixIsName)
    }

    @Test
    fun aNameKeepsTheTypedCapitals() {
        typeNames()
        assertEquals("ANKARA'YA", named("ANKARAYA", CapsMode.MANUAL_LOCKED).fix?.word)
        assertEquals("Ankara'ya", named("Ankaraya", CapsMode.MANUAL).fix?.word)
    }

    @Test
    fun aNameHeldBackIsOnTheBarAndIsNoFix() {
        typeNames("bill")
        val answer = named("billi")
        assertEquals(null, answer.fix)
        assertFalse(answer.fixIsName)
        assertTrue("Bill'i" in words(answer.entries), words(answer.entries).toString())
    }

    @Test
    fun aRestoreBehindANameThatIsOnlyOfferedIsARestore() {
        typeNames()
        SuffixChain.setPictureForTest(UsKeys.picture)
        repeat(2) { SuffixChain.learn("banın", false) } // before the dictionaries: with them a test has no settings to allow learning
        SuffixChain.setDictionaries(englishWords("ban"))
        // "ban" is a common word of English: the name is offered, and the user's word is written with its letter restored.
        val answer = SuffixBar.answer("banin", CapsMode.OFF, UsKeys.points("banin"), packSentence = true)
        assertEquals("banın", answer.fix?.word)
        assertTrue("Ban'ın" in words(answer.entries), words(answer.entries).toString())
        assertTrue(answer.fixIsRestore)
        assertFalse(answer.fixIsForStart)
        assertFalse(answer.fixIsName)
    }

    @Test
    fun theBarAfterANameShowsItsForms() {
        typeNames()
        val after = words(named("Ankara", CapsMode.MANUAL).entries)
        assertEquals(listOf("Ankara'ya", "Ankara'da"), after.take(2))
        assertTrue(after[2].startsWith("Ankara"), after.toString())
        assertEquals(listOf("Ankara'ya", "Ankara'da"), words(named("Ankara'", CapsMode.MANUAL).entries).take(2))
    }

    @Test
    fun theStartOfANameThatBeginsAWordIsNotOffered() {
        typeNames()
        assertFalse("Kitty" in words(named("kit").entries)) // "kitap" goes on from here
        assertTrue("Kitty" in words(named("kitt").entries))
    }

    // ---- the tables of word pairs (design 7.21) ------------------------------------------------

    /** Turkish with English added, the two made-up tables, and lists that count their words. */
    private fun withTables(sentence: Locale = Locale.forLanguageTag("tr")) {
        val counts = mapOf("tr güzel" to 120, "tr geldim" to 90, "tr bu" to 200, "en good" to 150, "en I" to 220, "en in" to 210, "en the" to 250) +
            TestPack.phraseWords
        val mock = Mockito.mock(DictionaryFacilitator::class.java)
        Mockito.`when`(mock.mainLocale).thenReturn(Locale.ENGLISH)
        Mockito.`when`(mock.currentLocale).thenReturn(sentence)
        Mockito.`when`(mock.mainDictionaryFrequency(Mockito.anyString(), Mockito.any(Locale::class.java))).thenAnswer {
            counts["${(it.arguments[1] as Locale).language} ${it.arguments[0]}"] ?: Dictionary.NOT_A_PROBABILITY
        }
        SuffixChain.setDictionaries(mock)
        SuffixChain.setNextWordsForTest(listOf(TestPack.turkishNextWords(), TestPack.englishNextWords()))
    }

    @AfterTest
    fun withoutTables() = SuffixChain.setNextWordsForTest(emptyList())

    private fun stock(vararg words: String) = words.map { info(it, turkish) }

    /** One word before, the second not told. */
    private fun one(word: String?) = word?.let { Sentences.Before(it, null) }

    @Test
    fun beforeAWordTheTablesBestStandsThird() {
        withTables()
        assertEquals(listOf("a", "b", "güzel", "c", "iyi"), words(SuffixBar.beforeWord(stock("a", "b", "c"), CapsMode.OFF, one("çok"))))
        assertEquals(listOf("a", "güzel", "iyi"), words(SuffixBar.beforeWord(stock("a"), CapsMode.OFF, one("çok"))))
        assertEquals(listOf("güzel", "iyi"), words(SuffixBar.beforeWord(emptyList(), CapsMode.OFF, one("çok"))))
        // a guess the keyboard has itself is not shown twice, and the table's next one takes the place
        assertEquals(listOf("Güzel", "b", "iyi", "c"), words(SuffixBar.beforeWord(stock("Güzel", "b", "c"), CapsMode.OFF, one("çok"))))
        assertTrue(SuffixBar.beforeWord(emptyList(), CapsMode.OFF, one("çok")).all { it.isKindOf(SuggestedWordInfo.KIND_PREDICTION) })
    }

    @Test
    fun withoutATableTheBarBeforeAWordIsAsItWas() {
        val own = stock("a", "b", "c")
        assertSame(own, SuffixBar.beforeWord(own, CapsMode.OFF, one("çok")))
        withTables()
        assertSame(own, SuffixBar.beforeWord(own, CapsMode.OFF, one("kalem"))) // no table has the word before
        assertSame(own, SuffixBar.beforeWord(own, CapsMode.OFF, null))
    }

    @Test
    fun aGuessGetsTheCapitalOfItsPlaceAndLanguage() {
        withTables()
        assertEquals(listOf("Bu", "İyi"), words(SuffixBar.nextWords(Sentences.START, CapsMode.AUTO)))
        assertEquals(listOf("bu", "iyi"), words(SuffixBar.nextWords(Sentences.START, CapsMode.OFF)))
        assertEquals(listOf("I"), words(SuffixBar.nextWords("when", CapsMode.OFF)))
        assertEquals(listOf("I"), words(SuffixBar.nextWords("when", CapsMode.AUTO)))
        withTables(Locale.ENGLISH)
        assertEquals(listOf("In", "The"), words(SuffixBar.nextWords(Sentences.START, CapsMode.AUTO))) // not "İn"
        assertEquals(listOf("IN", "THE"), words(SuffixBar.nextWords(Sentences.START, CapsMode.MANUAL_LOCKED)))
    }

    @Test
    fun aGuessOfThePackIsMarkedAsOneAndAnotherAsOther() {
        withTables()
        val turkishGuesses = SuffixBar.nextWords("çok", CapsMode.OFF)
        assertSame(SuffixChain.NEXT_OTHER_SOURCE, turkishGuesses.single { it.word == "güzel" }.sourceDict) // only a list has it
        assertSame(SuffixChain.NEXT_SOURCE, turkishGuesses.single { it.word == "iyi" }.sourceDict)
        assertSame(SuffixChain.NEXT_OTHER_SOURCE, SuffixBar.nextWords("very", CapsMode.OFF).single().sourceDict)
        assertTrue(SuffixBar.nextWords("çok", CapsMode.OFF, letters = "g").single().isKindOf(SuggestedWordInfo.KIND_COMPLETION))
    }

    private fun guess(word: String) = SuggestedWordInfo(
        word, "", 50, SuggestedWordInfo.KIND_COMPLETION, SuffixChain.NEXT_OTHER_SOURCE, SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE,
    )

    @Test
    fun whileTypingTheGuessTakesTheFirstFreePlace() {
        val merged = SuffixBar.merge("g", emptyList(), engine("gel", "git", "gör"), false, true, guess = guess("güzel"), places = 2)
        assertEquals(listOf("güzel", "gel", "git", "gör"), words(merged))
        // a guess the bar already shows stays where it is
        val shown = SuffixBar.merge("g", emptyList(), engine("gel", "güzel", "gör"), false, true, guess = guess("güzel"), places = 2)
        assertEquals(listOf("gel", "güzel", "gör"), words(shown))
        // one that stands behind the places moves up
        val behind = SuffixBar.merge("g", emptyList(), engine("gel", "git", "güzel"), false, true, guess = guess("güzel"), places = 2)
        assertEquals(listOf("güzel", "gel", "git"), words(behind))
    }

    @Test
    fun inAnotherLanguageTheGuessStandsBeforeTheKeyboardsSuggestions() {
        val own = listOf(info("got", english), info("go", english))
        assertEquals(listOf("good", "got", "go"), words(SuffixBar.merge("g", own, emptyList(), false, false, guess = guess("good"), places = 3)))
    }

    @Test
    fun besideAFixTheGuessTakesThePlaceThatIsLeft() {
        val fix = info("geldi", SuffixChain.SOURCE)
        val merged = SuffixBar.merge("feldi", emptyList(), engine("geldiler"), false, true, fix = fix, guess = guess("feldispat"), places = 2)
        assertEquals(listOf("geldi", "feldispat", "geldiler"), words(merged))
        val noPlace = SuffixBar.merge("feldi", emptyList(), engine("geldiler"), false, true, fix = fix, guess = guess("feldispat"), places = 1)
        assertEquals(listOf("geldi", "geldiler"), words(noPlace))
    }

    @Test
    fun besideTheKeyboardsCorrectionTheGuessDoesNotLead() {
        val own = listOf(info("great", english), info("grease", english))
        val merged = SuffixBar.merge("grea", own, engine("greave"), stockWillAutoCorrect = true, engineLanguagePreferred = false, guess = guess("greater"), places = 2)
        assertEquals(listOf("great", "greater"), words(merged).take(2))
    }

    @Test
    fun anOfferKeepsTheLastPlace() {
        val offer = info("kalın", SuffixChain.SOURCE)
        val three = SuffixBar.merge("kalım", emptyList(), engine("kalımı", "kalıma"), false, true, offer = offer, guess = guess("kalımlar"), places = 3)
        assertEquals(listOf("kalımlar", "kalımı", "kalın"), words(three).take(3))
        // two places, one of them the fix's, the other the offer's: none is left for a guess
        val fix = info("kalın", SuffixChain.SOURCE)
        val full = SuffixBar.merge("kalım", emptyList(), engine("kalımı"), false, true, fix = fix, offer = info("kalem", SuffixChain.SOURCE),
            guess = guess("kalımlar"), places = 2)
        assertFalse("kalımlar" in words(full), words(full).toString())
        assertEquals(listOf("kalın", "kalımı", "kalem"), words(full))
    }

    @Test
    fun aLearnedPairComesBeforeTheTablesWord() {
        withTables()
        val learned = listOf(info("ben", turkish), info("Gelir", turkish))
        assertSame(learned[1], SuffixBar.guessWhileTyping("g", CapsMode.OFF, one("çok"), learned))
        assertEquals("güzel", SuffixBar.guessWhileTyping("g", CapsMode.OFF, one("çok"), listOf(info("ben", turkish)))?.word)
        assertEquals("Güzel", SuffixBar.guessWhileTyping("G", CapsMode.MANUAL, one("çok"), emptyList())?.word)
        assertEquals(null, SuffixBar.guessWhileTyping("x", CapsMode.OFF, one("çok"), emptyList()))
        assertEquals(null, SuffixBar.guessWhileTyping("güzel", CapsMode.OFF, one("çok"), emptyList())) // the word itself is no guess
    }

    // ---- two words before (design 7.33; the second level of TestPack's tables) -------------------

    private fun two(word: String, twoBack: String?) = Sentences.Before(word, twoBack)
    private fun own(vararg words: String) = words.map { info(it, english) }

    @Test
    fun aStrongGuessTakesTheMiddleBeforeHeliBoardsGuesses() {
        withTables(Locale.ENGLISH)
        val bar = SuffixBar.beforeWord(own("to", "and", "of"), CapsMode.OFF, two("nice", "a"))
        assertEquals(listOf("day", "to", "and", "of", "guy", "one"), words(bar))
        assertEquals(SuffixBar.STRONG_SCORE, bar[0].score)
        assertTrue(SuffixChain.tookTheMiddle(bar[0]))
        assertTrue(bar.drop(1).none { SuffixChain.tookTheMiddle(it) })
        assertTrue(bar[0].isKindOf(SuggestedWordInfo.KIND_PREDICTION))
        // with the capital its place asks for
        assertEquals("Day", SuffixBar.beforeWord(own("to", "and", "of"), CapsMode.MANUAL, two("nice", "a")).first().word)
    }

    @Test
    fun aStrongGuessThatHeliBoardHasSecondMovesFirstAndStandsOnce() {
        withTables(Locale.ENGLISH)
        val bar = SuffixBar.beforeWord(own("to", "day", "of"), CapsMode.OFF, two("nice", "a"))
        assertEquals(listOf("day", "to", "guy", "of", "one"), words(bar))
        assertTrue(SuffixChain.tookTheMiddle(bar[0]))
        // the recording can tell that the word was HeliBoard's second guess, so that the bar of 0.23.1 can be put together again
        assertTrue(SuffixChain.tookTheMiddleFromTheSecondPlace(bar[0]))
        assertFalse(SuffixChain.tookTheMiddleFromTheSecondPlace(SuffixBar.beforeWord(own("to", "and", "of"), CapsMode.OFF, two("nice", "a"))[0]))
    }

    // HeliBoard's first guess already: nothing is moved, its own entry keeps the place and no entry carries the mark.
    @Test
    fun aStrongGuessThatHeliBoardHasFirstLeavesHeliBoardsEntryThere() {
        withTables(Locale.ENGLISH)
        val stock = own("day", "to", "of")
        val bar = SuffixBar.beforeWord(stock, CapsMode.OFF, two("nice", "a"))
        assertEquals(listOf("day", "to", "guy", "of", "one"), words(bar))
        assertSame(stock[0], bar[0])
        assertFalse(SuffixChain.isFromTable(bar[0]))
        assertTrue(bar.none { SuffixChain.tookTheMiddle(it) })
        assertEquals(words(bar).size, words(bar).map { it.lowercase() }.toSet().size)
    }

    @Test
    fun aGuessUnderTheShareKeepsTheThirdPlace() {
        withTables(Locale.ENGLISH)
        val bar = SuffixBar.beforeWord(own("to", "and", "of"), CapsMode.OFF, two("difference", "the"))
        assertEquals(listOf("to", "and", "between", "of", "is"), words(bar))
        assertTrue(SuffixChain.isFromTwoWords(bar[2]))
        assertTrue(bar.none { SuffixChain.tookTheMiddle(it) })
        assertTrue(bar.all { it.score < SuffixBar.STRONG_SCORE })
    }

    @Test
    fun withoutHeliBoardsGuessesTheGuessIsFirstAndFillWordsFollow() {
        withTables(Locale.ENGLISH)
        val strong = SuffixBar.beforeWord(emptyList(), CapsMode.OFF, two("nice", "a"))
        assertEquals(listOf("day", "guy", "one"), words(strong))
        val weak = SuffixBar.beforeWord(emptyList(), CapsMode.OFF, two("difference", "the"))
        assertEquals(listOf("between", "is"), words(weak))
        // the fill words come behind them, as behind any bar that leaves a place free
        withTables()
        val turkishBar = SuffixBar.beforeWord(emptyList(), CapsMode.OFF, two("yapacak", "çok"))
        assertEquals(listOf("iyi", "kitap"), words(turkishBar))
        val filled = turkishBar + SuffixBar.fill(turkishBar, CapsMode.OFF, "yapacak")
        assertEquals(listOf("iyi", "kitap"), words(filled).take(2))
        assertEquals(SuffixBar.SLOTS, filled.size)
    }

    @Test
    fun withoutASecondWordBackTheBarIsThePairs() {
        withTables(Locale.ENGLISH)
        val pairs = SuffixBar.beforeWord(own("to", "and", "of"), CapsMode.OFF, two("nice", null))
        assertEquals(listOf("to", "and", "one", "of", "day"), words(pairs))
        assertTrue(pairs.none { SuffixChain.isFromTwoWords(it) })
        // two words the table has no entry for: the same bar
        assertEquals(words(pairs), words(SuffixBar.beforeWord(own("to", "and", "of"), CapsMode.OFF, two("nice", "very"))))
        assertEquals(words(pairs), words(SuffixBar.beforeWord(own("to", "and", "of"), CapsMode.OFF, two("nice", Sentences.START))))
    }

    @Test
    fun whileTypingALearnedPairComesBeforeTheTwoWordsGuess() {
        withTables(Locale.ENGLISH)
        val learned = listOf(info("people", english))
        assertSame(learned[0], SuffixBar.guessWhileTyping("p", CapsMode.OFF, two("as", "soon"), learned))
    }

    @Test
    fun whileTypingTheTwoWordsGuessComesBeforeThePairs() {
        withTables(Locale.ENGLISH)
        val guess = SuffixBar.guessWhileTyping("p", CapsMode.OFF, two("as", "soon"), emptyList())!!
        assertEquals("possible", guess.word)
        assertTrue(SuffixChain.isFromTwoWords(guess))
        assertFalse(SuffixChain.tookTheMiddle(guess))
        assertTrue(guess.isKindOf(SuggestedWordInfo.KIND_COMPLETION))
        assertEquals("people", SuffixBar.guessWhileTyping("p", CapsMode.OFF, two("as", null), emptyList())?.word)
        assertEquals("people", SuffixBar.guessWhileTyping("pe", CapsMode.OFF, two("as", "soon"), emptyList())?.word) // the pairs follow
    }

    @Test
    fun behindATappedFormTheGuessLooksTwoWordsBackAndKeepsItsPlace() {
        withTables()
        fun bar(beforeForm: String?) = SuffixBar.barAfterAutomaticSpace(
            "yapacak", SuggestedWords(ArrayList(listOf(info("ama", turkish))), null, null, false, false, false, InputStyle.PREDICTION, 0), usuallyEnds = true,
            beforeForm = beforeForm,
        ).suggestedWordInfoList
        assertEquals(listOf("yapacağım", "yapacaklar", "iyi", "ama"), words(bar("çok")))
        assertTrue(SuffixChain.isFromTwoWords(bar("çok")[2]))
        assertTrue(bar("çok").none { SuffixChain.tookTheMiddle(it) }) // 91 times of 100, and still at the side
        assertEquals(listOf("yapacağım", "yapacaklar", "kitap", "ama"), words(bar(null)))
        assertEquals(listOf("yapacağım", "yapacaklar", "kitap", "ama"), words(bar("ben")))
    }

    @Test
    fun behindATappedFormTheTablesWordIsTheGuess() {
        withTables()
        fun bar(form: String) = SuffixBar.barAfterAutomaticSpace(
            form, SuggestedWords(ArrayList(listOf(info("ama", turkish))), null, null, false, false, false, InputStyle.PREDICTION, 0), usuallyEnds = true,
        ).suggestedWordInfoList.map { it.word }
        assertEquals(listOf("yapacağım", "yapacaklar", "kitap", "ama"), bar("yapacak"))
        assertEquals(listOf("Yapacağım", "Yapacaklar", "kitap", "ama"), bar("Yapacak")) // the guess is a new word inside the sentence
        assertEquals(listOf("geliyorum", "ama"), bar("geliyor")) // the table has nothing behind it
        // with "Next-word suggestions" off the table is not asked
        val off = SuffixBar.barAfterAutomaticSpace("yapacak", SuggestedWords.emptyInstance, usuallyEnds = true, nextWordGuesses = false)
        assertEquals(listOf("yapacağım", "yapacaklar"), off.suggestedWordInfoList.map { it.word })
    }

    @Test fun `a word with the other i does not continue the typed letters`() {
        assertTrue(SuffixBar.continuesTyped("Kısaca", "kısa")) // capitals do not matter
        assertTrue(SuffixBar.continuesTyped("Istanbul", "is")) // a capital I is the capital of both
        assertTrue(SuffixBar.continuesTyped("İstanbul", "is"))
        assertFalse(SuffixBar.continuesTyped("kısaca", "kisa"), "ı and i are two letters")
        assertFalse(SuffixBar.continuesTyped("isim", "ıs"), "ı and i are two letters")
        assertFalse(SuffixBar.continuesTyped("kısa", "kısa")) // longer than the typed letters
    }

    // On a keyboard without the Turkish letters an i is typed for ı too: there a word with ı goes on from it, as before.
    @Test fun `on a keyboard without Turkish letters a typed i may stand for the other one`() {
        assertTrue(SuffixBar.continuesTyped("kısaca", "kisa", plainKeyboard = true))
        assertFalse(SuffixBar.continuesTyped("kısaca", "kisa", plainKeyboard = false))
        assertTrue(SuffixBar.continuesTyped("Kısaca", "kısa", plainKeyboard = false))
        assertFalse(SuffixBar.continuesTyped("kısa", "kisa", plainKeyboard = true)) // longer than the typed letters
    }

    // ---- Swedish å and ä from a plain a (design 7.31) ------------------------------------------

    private fun withTwins() {
        SuffixChain.setPictureForTest(TurkishKeys.picture)
        SuffixChain.setNextWordsForTest(listOf(TwinFacts.table()))
        SuffixChain.setDictionaries(TwinFacts.dictionaries(TwinFacts.swedish))
    }

    @Test
    fun aTwinTheSpaceWritesIsTheFixAndASecondOneTheOffer() {
        withTwins()
        val entries = SuffixBar.twin("ar", CapsMode.OFF, "två", spaceMayWrite = true)!!
        assertEquals("år", entries.fix?.word)
        assertEquals("är", entries.offer?.word)
        assertSame(SuffixChain.SOURCE, entries.fix?.sourceDict)
        assertSame(SuffixChain.SOURCE, entries.offer?.sourceDict)
        assertEquals(SuggestedWordInfo.KIND_CORRECTION, entries.fix?.kind)
        assertEquals("år", entries.answer.writes)
        val alone = SuffixBar.twin("ar", CapsMode.OFF, "jag", spaceMayWrite = true)!!
        assertEquals("är", alone.fix?.word)
        assertEquals(null, alone.offer)
    }

    @Test
    fun whereTheSpaceMayNotWriteTheChosenTwinIsTheOffer() {
        withTwins()
        val entries = SuffixBar.twin("ar", CapsMode.OFF, "två", spaceMayWrite = false)!!
        assertEquals(null, entries.fix)
        assertEquals("år", entries.offer?.word)
        assertEquals("år", entries.answer.writes) // what the rule chose, for the recording
    }

    @Test
    fun whereTheTypedLettersAreChosenTheTwinIsTheOffer() {
        withTwins()
        val entries = SuffixBar.twin("har", CapsMode.OFF, "jag", spaceMayWrite = true)!!
        assertEquals(null, entries.fix)
        assertEquals("här", entries.offer?.word)
        assertEquals(null, SuffixBar.twin("sak", CapsMode.OFF, "jag", spaceMayWrite = true))
        assertEquals(null, SuffixBar.twin("saker", CapsMode.OFF, "jag", spaceMayWrite = true))
    }

    @Test
    fun aTwinGetsTheTypedCapitalByNoLanguagesRules() {
        withTwins()
        assertEquals("Är", SuffixBar.twin("Ar", CapsMode.MANUAL, "jag", spaceMayWrite = true)?.fix?.word)
        assertEquals("Åsa", SuffixBar.twin("Asa", CapsMode.MANUAL, "jag", spaceMayWrite = true)?.fix?.word)
        // the Turkish layout's capital of `i` is `İ`: the twin of `Ica` would not get it
        assertEquals("Här", SuffixBar.twin("Har", CapsMode.MANUAL, "det", spaceMayWrite = true)?.fix?.word)
    }
}
