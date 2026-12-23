// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.latin.DictionaryFacilitatorImpl
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.NgramContext
import helium314.keyboard.latin.common.ComposedData
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.dictionary.ExpandableBinaryDictionary
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsValuesForSuggestion
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import helium314.keyboard.latin.utils.prefs
import org.junit.After
import org.junit.Before
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import suffixchain.engine.SentenceLanguage
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.math.roundToInt

/** A main dictionary for tests: words with the number that says how common each is. */
private class CountedWords(locale: Locale, private val words: Map<String, Int>) : Dictionary(TYPE_MAIN, locale) {
    override fun getSuggestions(
        composedData: ComposedData, ngramContext: NgramContext, proximityInfoHandle: Long,
        settingsValuesForSuggestion: SettingsValuesForSuggestion, sessionId: Int, weightForLocale: Float,
        inOutWeightOfLangModelVsSpatialModel: FloatArray,
    ): ArrayList<SuggestedWordInfo>? = null

    override fun isInDictionary(word: String) = word in words
    override fun getFrequency(word: String) = words[word] ?: NOT_A_PROBABILITY
}

/**
 * The sentence's language in the keyboard (design 7.22): the wrapper that asks every language
 * how common a word is, and HeliBoard's uses of its language number, which read the reading.
 */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowLocaleManagerCompat::class, ShadowInputMethodManager2::class])
class LanguageReadingTest {
    private val tr = Locale.forLanguageTag("tr")
    private val en = Locale.forLanguageTag("en-US")
    private val gb = Locale.forLanguageTag("en-GB")
    private val sv = Locale.forLanguageTag("sv")

    private val turkish = mapOf("geldim" to 150, "ben" to 200, "var" to 195, "bugün" to 180, "is" to 121, "im" to 150, "ışık" to 150)
    private val english = mapOf("the" to 222, "meeting" to 120, "is" to 200, "Monday" to 150, "I" to 196, "jag" to 62, "fika" to 60, "yap" to 120)
    private val british = mapOf("the" to 222, "colour" to 150)
    private val swedish = mapOf("jag" to 146, "har" to 194, "ben" to 134, "im" to 140)
    private val lists = mapOf(tr to turkish, en to english, gb to british, sv to swedish)

    // without a pack the lists above answer for Turkish too; the tests of the pack set one
    @Before fun noPack() = SuffixChain.setEngineForTest(null)
    @Before fun nothingStored() { latinIME.prefs().edit().remove(Settings.PREF_LANGUAGE_PER_APP).commit() }
    @After fun tearDown() = SuffixChain.setEngineForTest(null)

    // ---- the wrapper alone

    private val asked = ArrayList<Pair<String, Locale>>()
    private val saved = ArrayList<String>()
    private fun reading(vararg locales: Locale, stored: String? = null) =
        LanguageReading(locales.toList(), { word, locale -> asked.add(word to locale); lists.getValue(locale)[word] ?: -1 }, stored, { saved.add(it) })
    private fun askedOf(locale: Locale) = asked.filter { it.second == locale }.map { it.first }.toSet()

    @Test fun `a word is asked of every locale and the sentence follows`() {
        val reading = reading(tr, en, sv)
        assertEquals(tr, reading.locale)
        reading.written("jag", false)   // Swedish 146, English 62
        reading.written("har", false)   // Swedish alone
        assertEquals(sv, reading.locale)
        assertEquals(listOf(0, 0, 3), listOf(tr, en, sv).map(reading::number))
    }

    @Test fun `a capital is undone by each language's own rules`() {
        val reading = reading(tr, en)
        reading.written("Is", true)
        assertEquals(setOf("Is", "ıs"), askedOf(tr))
        assertEquals(setOf("Is", "is"), askedOf(en))
        assertEquals(en, reading.locale)   // English has "is"; Turkish has neither "Is" nor "ıs"
        assertEquals(listOf(0, 2), listOf(tr, en).map(reading::number))

        val alone = reading(tr, en); alone.written("I", false)
        assertEquals(2, alone.number(en))

        val capitals = reading(tr, en); capitals.written("IŞIK", false)   // small by Turkish rules: ışık
        assertEquals(listOf(2, 0), listOf(tr, en).map(capitals::number))

        val listed = reading(tr, en); listed.written("monday", false)     // listed with its capital only
        assertEquals(2, listed.number(en))
    }

    @Test fun twoLocalesOfOneLanguageBothGain() {
        val reading = reading(tr, en, gb)
        reading.written("the", false)
        assertEquals(listOf(0, 2, 2), listOf(tr, en, gb).map(reading::number))
        assertEquals(en, reading.locale)    // level: the keyboard's order
        reading.written("colour", false)    // only the British list has it
        assertEquals(listOf(0, 0, 3), listOf(tr, en, gb).map(reading::number))
        assertEquals(gb, reading.locale)
    }

    @Test fun `commonIn names the locales within thirty points`() {
        val reading = reading(tr, en, sv)
        assertEquals(setOf(en), reading.commonIn("is"))       // English 200, Turkish 121
        assertEquals(setOf(tr, sv), reading.commonIn("im"))   // Turkish 150, Swedish 140
        assertEquals(setOf(tr), reading.commonIn("Ben"))      // Turkish 200, Swedish 134
        assertEquals(emptySet(), reading.commonIn("zzxq"))
    }

    // ---- each app keeps its language: the wrapper

    @Test fun `the wrapper hands over the numbers when the app changes and when asked, and only when they changed`() {
        val reading = reading(tr, en)
        reading.enter("one", false)
        val atStart = saved.size
        reading.written("the", false); reading.written("meeting", false)
        assertEquals(atStart, saved.size)             // a written word saves nothing by itself
        reading.store()
        assertEquals(atStart + 1, saved.size)
        reading.store()
        assertEquals(atStart + 1, saved.size)         // nothing new to save
        reading.enter("two", false)
        reading.written("geldim", false)
        reading.enter("one", false)
        assertEquals(en, reading.locale)
        val again = reading(tr, en, stored = saved.last())
        again.enter("two", false)
        assertEquals(listOf(2, 0), listOf(tr, en).map(again::number))
        again.enter("one", false)
        assertEquals(listOf(0, 3), listOf(tr, en).map(again::number))
    }

    @Test fun `what is typed in a box that asks for no learning is not handed over`() {
        val reading = reading(tr, en)
        reading.enter("one", false)
        reading.written("geldim", false)
        reading.enter("one", true)                     // a private box of the same app
        reading.written("the", false); reading.written("meeting", false); reading.written("the", false)
        assertEquals(en, reading.locale)               // the sentence is still read
        reading.store()
        reading.enter("two", false)
        val again = reading(tr, en, stored = saved.last())
        again.enter("one", false)
        assertEquals(listOf(2, 0), listOf(tr, en).map(again::number))
        reading.enter("one", false)                    // and the app itself goes back to what it had
        assertEquals(listOf(2, 0), listOf(tr, en).map(reading::number))
    }

    // ---- HeliBoard's uses, on a real facilitator with the lists above for dictionaries

    private val latinIME = Robolectric.setupService(LatinIME::class.java)

    private fun facilitator(vararg locales: Locale, others: Map<Locale, Map<String, ExpandableBinaryDictionary>> = emptyMap(), without: Locale? = null) =
        DictionaryFacilitatorImpl().also { facilitator ->
            facilitator.setDictionariesForTest(locales.map { it to if (it == without) null else CountedWords(it, lists.getValue(it)) }, others, latinIME)
        }

    private val storedText get() = latinIME.prefs().getString(Settings.PREF_LANGUAGE_PER_APP, null)

    private fun knowing(vararg words: String): ExpandableBinaryDictionary = Mockito.mock(ExpandableBinaryDictionary::class.java).also { dictionary ->
        Mockito.`when`(dictionary.isValidWord(Mockito.anyString())).thenAnswer { it.arguments[0] in words }
    }

    private fun DictionaryFacilitatorImpl.write(vararg words: String) = words.forEach { adjustConfidences(it, false, false) }

    /** The weight of each language's suggestions, in thousandths. */
    private fun DictionaryFacilitatorImpl.weights(vararg locales: Locale) = locales.map { (weightForTest(it) * 1000).roundToInt() }

    @Test fun `the preferred language is the reading's`() {
        val facilitator = facilitator(tr, en, sv)
        assertEquals(tr, facilitator.currentLocale)
        facilitator.write("bugün", "geldim", "var")
        assertEquals("tr 4, en_US 0, sv 0", facilitator.localesAndConfidences())
        facilitator.write("the")
        assertEquals(tr, facilitator.currentLocale)   // one word of another language does not turn the sentence
        facilitator.write("meeting")
        assertEquals(en, facilitator.currentLocale)
        assertEquals("tr 0, en_US 2, sv 0", facilitator.localesAndConfidences())
    }

    @Test fun `the weight of a language follows its number`() {
        val facilitator = facilitator(tr, en, sv)
        assertEquals(listOf(850, 850, 850), facilitator.weights(tr, en, sv))   // all at 1
        facilitator.write("geldim")                                             // tr 2, the others 0
        assertEquals(listOf(1000, 700, 700), facilitator.weights(tr, en, sv))
        facilitator.write("ben")                                                // tr 3, sv has it far lower
        facilitator.write("the", "the")                                         // tr 0, en 2
        facilitator.write("im", "im")                                           // tr 2, en 0, sv 2
        assertEquals("tr 2, en_US 0, sv 2", facilitator.localesAndConfidences())
        assertEquals(listOf(925, 700, 925), facilitator.weights(tr, en, sv))   // two languages level at the top
    }

    @Test fun `a word in the contacts changes nothing`() {
        val facilitator = facilitator(tr, en, others = mapOf(tr to mapOf(Dictionary.TYPE_CONTACTS to knowing("the"))))
        facilitator.write("the")
        assertEquals("tr 1, en_US 1", facilitator.localesAndConfidences())
        facilitator.write("meeting")
        assertEquals("tr 0, en_US 2", facilitator.localesAndConfidences())
    }

    @Test fun `a contact's name at the start of a sentence still lets the numbers fall`() {
        val facilitator = facilitator(tr, en, others = mapOf(tr to mapOf(Dictionary.TYPE_CONTACTS to knowing("Deniz"))))
        repeat(SentenceLanguage.LIMIT) { facilitator.write("geldim") }
        facilitator.adjustConfidences("Deniz", false, true)
        assertEquals("tr ${SentenceLanguage.START_FALL}, en_US 0", facilitator.localesAndConfidences())
    }

    @Test fun `a word with a separator in it changes nothing`() {
        val facilitator = facilitator(tr, en)
        facilitator.write("the meeting")
        assertEquals("tr 1, en_US 1", facilitator.localesAndConfidences())
    }

    @Test fun `a language without a main dictionary counts a known word as 100`() {
        val facilitator = facilitator(en, sv, without = sv, others = mapOf(sv to mapOf(Dictionary.TYPE_USER to knowing("fika", "Sverige"))))
        facilitator.write("fika")       // English 60; Swedish, by its personal dictionary, 100: more than 30 apart
        assertEquals("en_US 0, sv 2", facilitator.localesAndConfidences())
        facilitator.write("sverige")    // found with its capital
        assertEquals("en_US 0, sv 3", facilitator.localesAndConfidences())
        facilitator.write("har")        // Swedish, but no dictionary here has it: nothing changes
        assertEquals("en_US 0, sv 3", facilitator.localesAndConfidences())
    }

    @Test fun `the typing history alone does not make a word known`() {
        val facilitator = facilitator(en, sv, without = sv, others = mapOf(sv to mapOf(Dictionary.TYPE_USER_HISTORY to knowing("fika"))))
        facilitator.write("fika")
        assertEquals("en_US 2, sv 0", facilitator.localesAndConfidences())
    }

    @Test fun `one language stores nothing`() {
        val facilitator = facilitator(tr)
        facilitator.write("geldim", "the")
        assertNull(facilitator.localesAndConfidences())
        assertEquals(tr, facilitator.currentLocale)
        assertEquals(setOf(tr), facilitator.languagesWhereCommon("geldim"))
        assertEquals(emptySet(), facilitator.languagesWhereCommon("the"))
        assertEquals(listOf(1000), facilitator.weights(tr))
        facilitator.enterApp("one", false)
        facilitator.saveSentenceLanguage()
        assertNull(storedText)
    }

    @Test fun `without a pack the dictionaries alone decide`() {
        SuffixChain.setEngineForTest(null)
        val facilitator = facilitator(en, sv)
        facilitator.write("jag", "har")
        assertEquals(sv, facilitator.currentLocale)
        assertEquals(setOf(sv), facilitator.languagesWhereCommon("jag"))
    }

    @Test fun `the pack's count stands in for the Turkish dictionary's`() {
        SuffixChain.setEngineForTest(TestPack.engine())
        val common = TestPack.engine().commonWords(1).first()
        val facilitator = DictionaryFacilitatorImpl().also {
            // the Turkish list counts the pack's most common word far lower than the English list does
            it.setDictionariesForTest(listOf(tr to CountedWords(tr, mapOf(common to 50)), en to CountedWords(en, mapOf(common to 120))))
        }
        assertEquals(setOf(tr), facilitator.languagesWhereCommon(common))
        facilitator.write(common)
        assertEquals("tr 2, en_US 0", facilitator.localesAndConfidences())
        // a word the pack does not count: the Turkish dictionary has it, so it is known at 60
        val known = DictionaryFacilitatorImpl().also {
            it.setDictionariesForTest(listOf(tr to CountedWords(tr, mapOf("zzxq" to 200)), en to CountedWords(en, mapOf("zzxq" to 100))))
        }
        assertEquals(setOf(en), known.languagesWhereCommon("zzxq"))
    }

    @Test fun `the first word of a sentence lets the numbers fall`() {
        val facilitator = facilitator(tr, en)
        repeat(SentenceLanguage.LIMIT) { facilitator.write("geldim") }
        assertEquals("tr ${SentenceLanguage.LIMIT}, en_US 0", facilitator.localesAndConfidences())
        facilitator.adjustConfidences("the", false, true)
        assertEquals("tr ${SentenceLanguage.START_FALL - 2}, en_US 1", facilitator.localesAndConfidences())   // level: English gained alone
        assertEquals(en, facilitator.currentLocale)
    }

    @Test fun `the typing history counts a word at the start of a sentence as one`() {
        val facilitator = facilitator(tr, en)
        repeat(SentenceLanguage.LIMIT) { facilitator.write("geldim") }
        facilitator.addToUserHistory("the", false, NgramContext.BEGINNING_OF_SENTENCE, 0L, false)
        assertEquals(en, facilitator.currentLocale)
    }

    // ---- each app keeps its language: the facilitator and the phone's memory

    @Test fun `an app opened again starts with its own language`() {
        val facilitator = facilitator(tr, en)
        facilitator.enterApp("one", false)
        facilitator.write("the", "meeting")
        facilitator.enterApp("two", false)
        assertEquals("tr 1, en_US 1", facilitator.localesAndConfidences())
        assertEquals(en, facilitator.currentLocale)      // an app not seen before: level, and as in the app just left
        facilitator.write("geldim", "bugün")
        assertEquals(tr, facilitator.currentLocale)
        facilitator.enterApp("one", false)
        assertEquals("tr 0, en_US 3", facilitator.localesAndConfidences())
        facilitator.enterApp("two", false)
        assertEquals("tr 3, en_US 0", facilitator.localesAndConfidences())
    }

    @Test fun `numbers survive a new facilitator`() {
        val first = facilitator(tr, en)
        first.enterApp("one", false)
        first.write("the", "meeting")
        first.saveSentenceLanguage()                     // the keyboard is hidden
        val second = facilitator(tr, en)
        second.enterApp("one", false)
        assertEquals("tr 0, en_US 3", second.localesAndConfidences())
        // the app is known before the dictionaries are: the numbers are there all the same
        val third = DictionaryFacilitatorImpl()
        third.enterApp("one", false)
        third.setDictionariesForTest(listOf(tr, en).map { it to CountedWords(it, lists.getValue(it)) }, emptyMap(), latinIME)
        assertEquals("tr 0, en_US 3", third.localesAndConfidences())
    }

    @Test fun `an incognito box stores nothing`() {
        val first = facilitator(tr, en)
        first.enterApp("one", false)
        first.write("geldim", "bugün")
        first.enterApp("one", true)
        first.write("the", "meeting", "the")
        assertEquals(en, first.currentLocale)
        first.saveSentenceLanguage()
        val second = facilitator(tr, en)
        second.enterApp("one", false)
        assertEquals("tr 3, en_US 0", second.localesAndConfidences())
        first.enterApp("two", false)                     // leaving the private box stores nothing either
        val third = facilitator(tr, en)
        third.enterApp("one", false)
        assertEquals("tr 3, en_US 0", third.localesAndConfidences())
    }

    @Test fun `stored numbers of other languages are dropped when the dictionaries are set`() {
        val first = facilitator(tr, en)
        first.enterApp("one", false)
        first.write("the", "meeting")
        first.saveSentenceLanguage()
        val second = facilitator(tr, sv)
        second.enterApp("one", false)
        assertEquals("tr 1, sv 1", second.localesAndConfidences())
        second.write("jag")
        second.saveSentenceLanguage()
        val third = facilitator(tr, sv)
        third.enterApp("one", false)
        assertEquals("tr 0, sv 2", third.localesAndConfidences())
    }

    @Test fun `clearing the typing history forgets every app`() {
        val facilitator = facilitator(tr, en)
        facilitator.enterApp("one", false)
        facilitator.write("the", "meeting")
        facilitator.enterApp("two", false)
        facilitator.write("the")
        assertTrue(storedText != null)
        facilitator.clearUserHistoryDictionary(latinIME)
        assertNull(storedText)
        assertEquals("tr 0, en_US 2", facilitator.localesAndConfidences())   // the open numbers stay: the reading follows the typing
        facilitator.saveSentenceLanguage()                                   // the keyboard hides: what was typed before is not written
        assertNull(storedText)
        facilitator.enterApp("one", false)
        assertEquals("tr 1, en_US 1", facilitator.localesAndConfidences())
        assertEquals(false, storedText.orEmpty().contains("two"))            // nor when its app is left
    }

    // A private tab's second box: 7.22 says the reading still follows the typing there.
    @Test fun `a box without learning after another of the same app keeps the reading`() {
        val facilitator = facilitator(tr, en)
        facilitator.enterApp("one", false)
        facilitator.write("geldim", "bugün")
        facilitator.enterApp("one", true)
        facilitator.write("the", "meeting", "the")
        assertEquals(en, facilitator.currentLocale)
        val numbers = facilitator.localesAndConfidences()
        facilitator.enterApp("one", true)                // the next box of the private tab
        assertEquals(numbers, facilitator.localesAndConfidences())
        assertEquals(en, facilitator.currentLocale)
        facilitator.enterApp("one", false)               // a normal tab: what the app had stored
        assertEquals("tr 3, en_US 0", facilitator.localesAndConfidences())
    }

    // "Personalized suggestions" off: LatinIME clears the typing history whenever the settings load, before every box.
    @Test fun `where nothing is ever kept the reading goes from box to box and nothing is written`() {
        val facilitator = facilitator(tr, en)
        facilitator.enterApp("one", false)
        facilitator.write("the", "meeting")
        facilitator.saveSentenceLanguage()
        assertTrue(storedText != null)
        facilitator.clearUserHistoryDictionary(latinIME)
        facilitator.enterApp("one", true)
        assertNull(storedText)
        assertEquals("tr 0, en_US 3", facilitator.localesAndConfidences())
        facilitator.write("the")
        facilitator.clearUserHistoryDictionary(latinIME)
        facilitator.enterApp("one", true)
        assertEquals("tr 0, en_US 4", facilitator.localesAndConfidences())
        assertEquals(en, facilitator.currentLocale)
        facilitator.saveSentenceLanguage()
        assertNull(storedText)
    }

    @Test fun `saving the languages does not load the keyboard's settings again`() {
        val before = Settings.getValues()
        latinIME.prefs().edit().putString(Settings.PREF_LANGUAGE_PER_APP, "x").commit()
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        assertSame(before, Settings.getValues())
    }
}
