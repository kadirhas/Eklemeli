// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin

import io.github.kadirhas.eklemeli.KeyboardLetters
import io.github.kadirhas.eklemeli.PhraseFacts
import io.github.kadirhas.eklemeli.SuffixBar
import io.github.kadirhas.eklemeli.SuffixChain
import io.github.kadirhas.eklemeli.TestPack
import io.github.kadirhas.eklemeli.TouchPoints
import io.github.kadirhas.eklemeli.TurkishKeys
import io.github.kadirhas.eklemeli.TwinFacts
import io.github.kadirhas.eklemeli.UsKeys
import androidx.core.content.edit
import helium314.keyboard.ShadowBinaryDictionaryUtils
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.event.Event
import io.github.kadirhas.eklemeli.recording.Recording
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.KeyboardElement
import helium314.keyboard.keyboard.KeyboardLayoutSet
import helium314.keyboard.keyboard.internal.KeyboardParams
import helium314.keyboard.latin.common.ComposedData
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.common.CoordinateUtils
import helium314.keyboard.latin.common.InputPointers
import helium314.keyboard.latin.common.StringUtils
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsValuesForSuggestion
import helium314.keyboard.latin.suggestions.SuggestedWords
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import helium314.keyboard.latin.suggestions.SuggestedWordInfo.Companion.KIND_FLAG_APPROPRIATE_FOR_AUTO_CORRECTION
import helium314.keyboard.latin.suggestions.SuggestedWordInfo.Companion.KIND_SHORTCUT
import helium314.keyboard.latin.suggestions.SuggestedWordInfo.Companion.KIND_WHITELIST
import helium314.keyboard.latin.suggestions.SuggestionResults
import helium314.keyboard.latin.utils.TextAtCursor
import helium314.keyboard.latin.utils.prefs
import org.junit.runner.RunWith
import org.mockito.Mockito
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowLog
import suffixchain.engine.LetterSwaps
import java.util.*
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@Suppress("NonAsciiCharacters")
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [
    ShadowLocaleManagerCompat::class,
    ShadowInputMethodManager2::class,
    ShadowBinaryDictionaryUtils::class,
    ShadowFacilitator::class,
])
class SuggestTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val suggest get() = latinIME.mInputLogic.mSuggest

    private val confidenceModest = 0.24f
    private val confidenceAggressive = 0.65f
    private val confidenceVeryAggressive = 0.9f

    init {
        ShadowLog.setupLogging()
        ShadowLog.stream = System.out
    }

    @BeforeTest fun reset() {
        latinIME.prefs().edit { clear() }
        currentTypingLocale = Locale.ENGLISH
        tapTypingSuggestions = suggestionResults(emptyList())
        glideTypingSuggestions = suggestionResults(emptyList())
        nextWordSuggestions = suggestionResults(emptyList())
        SuffixChain.setEngineForTest(null) // Eklemeli
    }

    @Test fun `'on' to 'in' if 'in' was used before in this context`() {
        val locale = Locale.ENGLISH
        val result = shouldBeAutoCorrected(
            "on",
            listOf(suggestion("on", 1800000, locale), suggestion("in", 600000, locale)),
            suggestion("in", 240, locale),
            null, // never typed "on" in this context
            locale,
            confidenceModest
        )
        assert(!result.last()) // should not be corrected
        // not corrected because first suggestion score is too low
    }

    @Test fun `'ill' to 'I'll' if 'ill' not used before in this context, and I'll is whitelisted`() {
        val locale = Locale.ENGLISH
        val result = shouldBeAutoCorrected(
            "ill",
            listOf(suggestion("I'll", Int.MAX_VALUE, locale), suggestion("ill", 1500000, locale)),
            null,
            null,
            locale,
            confidenceModest
        )
        assert(result.last()) // should be corrected
        // correction because both empty scores are 0, which should be fine (next check is comparing empty scores)
    }

    @Test fun `not 'ill' to 'I'll' if only 'ill' was used before in this context`() {
        val locale = Locale.ENGLISH
        val result = shouldBeAutoCorrected(
            "ill",
            listOf(suggestion("I'll", Int.MAX_VALUE, locale), suggestion("ill", 1500000, locale)),
            null,
            suggestion("ill", 200, locale),
            locale,
            confidenceModest
        )
        assert(!result.last()) // should not be corrected
        // not corrected because first empty score not high enough
    }

    @Test fun `'ill' to 'I'll' if both have same ngram score`() {
        val locale = Locale.ENGLISH
        val result = shouldBeAutoCorrected(
            "ill",
            listOf(suggestion("I'll", Int.MAX_VALUE, locale), suggestion("ill", 1500000, locale)),
            suggestion("I'll", 200, locale),
            suggestion("ill", 200, locale),
            locale,
            confidenceModest
        )
        assert(result.last()) // should be corrected
    }

    @Test fun `no 'ill' to 'I'll' if 'ill' has somewhat better ngram score`() {
        val locale = Locale.ENGLISH
        val result = shouldBeAutoCorrected(
            "ill",
            listOf(suggestion("I'll", Int.MAX_VALUE, locale), suggestion("ill", 1500000, locale)),
            suggestion("I'll", 200, locale),
            suggestion("ill", 211, locale),
            locale,
            confidenceModest
        )
        assert(!result.last()) // should not be corrected
    }

    @Test fun `no English 'I' for Polish 'i' when typing in Polish`() {
        val result = shouldBeAutoCorrected(
            "i",
            listOf(suggestion("I", Int.MAX_VALUE, Locale.ENGLISH), suggestion("i", 1500000, Locale("pl"))),
            null,
            null,
            Locale("pl"),
            confidenceVeryAggressive
        )
        assert(!result.last()) // should not be corrected
        // not even checking at modest and aggressive thresholds, this is a locale thing
        // if very aggressive, still no correction because locale matches with typed word only
    }

    @Test fun `English 'I' instead of Polish 'i' when typing in English`() {
        val result = shouldBeAutoCorrected(
            "i",
            listOf(suggestion("I", Int.MAX_VALUE, Locale.ENGLISH), suggestion("i", 1500000, Locale("pl"))),
            null,
            null,
            Locale.ENGLISH,
            confidenceModest
        )
        assert(result.last()) // should be corrected
    }

    @Test fun `no English 'in' instead of French 'un' when typing in French`() {
        val result = shouldBeAutoCorrected(
            "un",
            listOf(suggestion("in", Int.MAX_VALUE, Locale.ENGLISH), suggestion("un", 1500000, Locale.FRENCH)),
            null,
            null,
            Locale.FRENCH,
            confidenceModest
        )
        assert(!result.last()) // should not be corrected
        // not corrected because of locale matching
    }

    @Test fun `no 'né' instead of 'ne'`() {
        val result = shouldBeAutoCorrected(
            "ne",
            listOf(suggestion("ne", 1900000, Locale.FRENCH), suggestion("né", 1900000-1, Locale.FRENCH)),
            null,
            null,
            Locale.FRENCH,
            confidenceModest
        )
        assert(!result.last()) // should not be corrected
        // not corrected because score is lower
    }

    @Test fun `'né' instead of 'ne' if 'né' in ngram context`() {
        val locale = Locale.FRENCH
        val result = shouldBeAutoCorrected(
            "ne",
            listOf(suggestion("ne", 1900000, locale), suggestion("né", 1900000-1, locale)),
            suggestion("né", 200, locale),
            null,
            locale,
            confidenceModest
        )
        assert(result.last()) // should be corrected
    }

    @Test fun `'né' instead of 'ne' if 'né' has clearly better score in ngram context`() {
        val locale = Locale.FRENCH
        val result = shouldBeAutoCorrected(
            "ne",
            listOf(suggestion("ne", 1900000, locale), suggestion("né", 1900000-1, locale)),
            suggestion("né", 215, locale),
            suggestion("ne", 200, locale),
            locale,
            confidenceModest
        )
        assert(result.last()) // should be corrected
    }

    @Test fun `no 'né' instead of 'ne' if both with same score in ngram context`() {
        val locale = Locale.FRENCH
        val result = shouldBeAutoCorrected(
            "ne",
            listOf(suggestion("ne", 1900000, locale), suggestion("né", 1900000-1, locale)),
            suggestion("né", 200, locale),
            suggestion("ne", 200, locale),
            locale,
            confidenceModest
        )
        assert(!result.last()) // should not be corrected
    }

    @Test fun `no 'ne' instead of 'né'`() {
        val locale = Locale.FRENCH
        val result = shouldBeAutoCorrected(
            "né",
            listOf(suggestion("ne", 600000, locale), suggestion("né", 1600000, locale)),
            suggestion("né", 200, locale),
            suggestion("ne", 200, locale),
            locale,
            confidenceModest
        )
        assert(!result.last()) // should not be corrected
        // not even allowed to check because of low score for ne
    }

    @Test fun `shortcuts might be autocorrected by default`() {
        val locale = Locale.ENGLISH
        val result = shouldBeAutoCorrected(
            "gd",
            listOf(suggestion("good", 700000, locale, true)),
            null,
            null,
            locale,
            confidenceAggressive
        )
        assert(result.last()) // should be corrected

        val result2 = shouldBeAutoCorrected(
            "gd",
            listOf(suggestion("good", 300000, locale, true)),
            null,
            null,
            locale,
            confidenceModest
        )
        assert(!result2.last()) // should not be corrected
    }

    @Test fun `shortcuts are not autocorrected when setting is off`() {
        val prefs = latinIME.prefs()
        prefs.edit { putBoolean(Settings.PREF_AUTOCORRECT_SHORTCUTS, false) }
        val locale = Locale.ENGLISH
        val result = shouldBeAutoCorrected(
            "gd",
            listOf(suggestion("good", 12000000, locale, true)),
            null,
            null,
            locale,
            confidenceAggressive
        )
        assert(!result.last()) // should not be corrected
    }

    @Test fun `typed word is first suggestion`() { // first suggestion will not be shown to the user
        tapTypingSuggestions = suggestionResults(listOf(suggestion("hello", 123, currentTypingLocale)))
        val results = getSuggestedWords(false, "henlo", CapsMode.OFF)
        assertEquals(listOf("henlo", "hello"), results.suggestedWordInfoList.map { it.word })

        tapTypingSuggestions = suggestionResults(listOf(suggestion("hello", 123, currentTypingLocale)))
        val results2 = getSuggestedWords(false, "hello", CapsMode.OFF)
        assertEquals(listOf("hello"), results2.suggestedWordInfoList.map { it.word })
    }

    @Test fun `typed word is second suggestion if autocorrect is pending`() {
        enableAutocorrect(confidenceVeryAggressive)
        tapTypingSuggestions = suggestionResults(listOf(
            suggestion("hello", 650000, currentTypingLocale), // 600000 is the limit
            suggestion("hell", 620000, currentTypingLocale),
            suggestion("hem", 100000, currentTypingLocale),
        ))
        val results = getSuggestedWords(false, "henlo", CapsMode.OFF)
        assert(results.willAutoCorrect)
        assertEquals(5, results.suggestedWordInfoList.size)
        assertEquals("henlo", results.suggestedWordInfoList[0].word) // typed word, not shown
        assertEquals("hello", results.suggestedWordInfoList[1].word) // autocorrection is first suggestion
        assertEquals("henlo", results.suggestedWordInfoList[2].word) // if autocorrection is pending, typed word is next suggestion
        assertEquals("hell", results.suggestedWordInfoList[3].word)
        assertEquals("hem", results.suggestedWordInfoList[4].word)
    }

    @Test fun `CenterSuggestionTextToEnter has typed text or autocorrect as first suggestion`() {
        tapTypingSuggestions = suggestionResults(listOf(
            suggestion("surge", 1000),
            suggestion("sure", 935),
            suggestion("siege", 925),
        ))
        val results = getSuggestedWords(false, "suge", CapsMode.OFF)
        assertEquals(listOf("suge", "surge", "sure", "siege"), results.suggestedWordInfoList.map { it.word })

        latinIME.prefs().edit { putBoolean(Settings.PREF_CENTER_SUGGESTION_TEXT_TO_ENTER, true) }
        // first suggestion duplicated because the first element in the list is not shown to the user
        val results2 = getSuggestedWords(false, "suge", CapsMode.OFF)
        assertEquals(listOf("suge", "suge", "surge", "sure", "siege"), results2.suggestedWordInfoList.map { it.word })
    }

    @Test fun `empty typed word gives next word suggestions`() {
        nextWordSuggestions = suggestionResults(listOf(
            suggestion("another", 24, currentTypingLocale),
            suggestion("next", 123, currentTypingLocale),
        ))
        val results = getSuggestedWords(false, "", CapsMode.OFF)
        assertEquals(listOf("next", "another"), results.suggestedWordInfoList.map { it.word })
    }

    @Test fun `single letter suggestions are suppressed dependent on score of other suggestions`() {
        glideTypingSuggestions = suggestionResults(listOf(
            suggestion("a", 100),
            suggestion("next", 95), // more than 94% -> moved to top
        ))
        val results = getSuggestedWords(true, "", CapsMode.OFF)
        assertEquals(listOf("next", "a"), results.suggestedWordInfoList.map { it.word })
        assertEquals(2, results.suggestedWordInfoList.size)
        assertEquals(93, results.suggestedWordInfoList[1].score) // score is 93% of original

        glideTypingSuggestions = suggestionResults(listOf(
            suggestion("a", 100),
            suggestion("next", 90),
        ))
        val results2 = getSuggestedWords(true, "", CapsMode.OFF)
        assertEquals(listOf("a", "next"), results2.suggestedWordInfoList.map { it.word })
    }

    @Test fun `prefer next word suggestions`() {
        glideTypingSuggestions = suggestionResults(listOf(
            suggestion("ab", 1000),
            suggestion("next", 935),
            suggestion("something", 925), // not used because less than 93%
        ))
        nextWordSuggestions = suggestionResults(listOf(
            suggestion("next", 180),
            suggestion("something", 175),
            suggestion("ab", 160), // not used because less than 170
        ))
        val results = getSuggestedWords(true, "", CapsMode.OFF)
        assertEquals(listOf("next", "ab", "something"), results.suggestedWordInfoList.map { it.word })
        assertEquals(listOf(935, 1000, 925), results.suggestedWordInfoList.map { it.score })

        nextWordSuggestions = suggestionResults(listOf(
            suggestion("next", 180),
            suggestion("something", 175),
            suggestion("ab", 172), // now it's used
        ))
        assertEquals("ab", getSuggestedWords(true, "", CapsMode.OFF).suggestedWordInfoList[0].word)
    }

    @Test fun `single quotes at end are attached to suggestions`() {
        // the single quote is a word connector, so it's part of the typed word if at the end (or in the middle, but we're not interested in that)
        // the suggestions are for the normal word without ', and then the ' is attached
        // this has weird effects, because there are suggestions where the ' does not fit
        //  e.g. for emoji suggestions and languages where ' isn't used in words
        // todo: improve the situation on this!
        //  disable for shortcuts?
        //  maybe also could be removed from word connectors for a bunch of languages

        tapTypingSuggestions = suggestionResults(listOf(
            suggestion("ab", 1000),
            suggestion("next", 935),
            suggestion("something", 925),
            suggestion("🎄", 924),
        ))
        val results = getSuggestedWords(false, "someword'", CapsMode.OFF)
        assertEquals(listOf("someword'", "ab'", "next'", "something'", "🎄'"), results.suggestedWordInfoList.map { it.word })
    }

    @Test fun `tap typing suggestions depend on typed word capitalization, ignoring automatic caps modes`() {
        tapTypingSuggestions = suggestionResults(listOf(
            suggestion("but", 100),
            suggestion("buy", 95),
            suggestion("bit", 90),
            suggestion("😢", 85),
            suggestion("Butter", 80),
        ))

        listOf(CapsMode.OFF, CapsMode.AUTO, CapsMode.AUTO_LOCKED).forEach { mode ->
            // not capitalized -> original suggestions
            assertEquals(listOf("but", "buy", "bit", "😢", "Butter"),
                getSuggestedWords(false, "but", mode).suggestedWordInfoList.map { it.word })

            // capitalized -> capitalized suggestions
            assertEquals(listOf("But", "Buy", "Bit", "😢", "Butter"),
                getSuggestedWords(false, "But", mode).suggestedWordInfoList.map { it.word })

            // more than one uppercase character, but not all -> original suggestions
            assertEquals(listOf("BuT", "but", "buy", "bit", "😢", "Butter"),
                getSuggestedWords(false, "BuT", mode).suggestedWordInfoList.map { it.word })

            // full uppercase typed word -> uppercase suggestions
            assertEquals(listOf("BUT", "BUY", "BIT", "😢", "BUTTER"),
                getSuggestedWords(false, "BUT", mode).suggestedWordInfoList.map { it.word })
        }
    }

    @Test fun `next word and glide typing suggestions use automatic caps modes`() {
        glideTypingSuggestions = suggestionResults(listOf(
            suggestion("but", 100),
            suggestion("buy", 95),
            suggestion("bit", 90),
            suggestion("😢", 85),
            suggestion("Butter", 80),
        ))
        assertEquals(listOf("but", "buy", "bit", "😢", "Butter"),
            getSuggestedWords(true, "", CapsMode.OFF).suggestedWordInfoList.map { it.word })
        assertEquals(listOf("But", "Buy", "Bit", "😢", "Butter"),
            getSuggestedWords(true, "", CapsMode.AUTO).suggestedWordInfoList.map { it.word })
        assertEquals(listOf("BUT", "BUY", "BIT", "😢", "BUTTER"),
            getSuggestedWords(true, "", CapsMode.AUTO_LOCKED).suggestedWordInfoList.map { it.word })

        nextWordSuggestions = glideTypingSuggestions
        assertEquals(listOf("but", "buy", "bit", "😢", "Butter"),
            getSuggestedWords(false, "", CapsMode.OFF).suggestedWordInfoList.map { it.word })
        assertEquals(listOf("But", "Buy", "Bit", "😢", "Butter"),
            getSuggestedWords(false, "", CapsMode.AUTO).suggestedWordInfoList.map { it.word })
        assertEquals(listOf("BUT", "BUY", "BIT", "😢", "BUTTER"),
            getSuggestedWords(false, "", CapsMode.AUTO_LOCKED).suggestedWordInfoList.map { it.word })
    }

    @Test fun `no autocorrect if more than one uppercase character in typed word, but not all uppercase`() {
        enableAutocorrect(confidenceVeryAggressive)
        tapTypingSuggestions = suggestionResults(listOf(
            suggestion("but", 650000),
            suggestion("bit", 620000),
            suggestion("buy", 500000),
            suggestion("😢", 100000),
            suggestion("Butter", 80000),
        ))

        val result = getSuggestedWords(false, "bur", CapsMode.OFF)
        assert(result.willAutoCorrect)
        assertEquals(listOf("bur", "but", "bur", "bit", "buy", "😢", "Butter"), result.suggestedWordInfoList.map { it.word })

        val result2 = getSuggestedWords(false, "Bur", CapsMode.OFF)
        assert(result2.willAutoCorrect)
        assertEquals(listOf("Bur", "But", "Bur", "Bit", "Buy", "😢", "Butter"), result2.suggestedWordInfoList.map { it.word })

        val result3 = getSuggestedWords(false, "BUr", CapsMode.OFF)
        assert(!result3.willAutoCorrect)
        assertEquals(listOf("BUr", "but", "bit", "buy", "😢", "Butter"), result3.suggestedWordInfoList.map { it.word })

        val result4 = getSuggestedWords(false, "BUR", CapsMode.OFF)
        assert(result4.willAutoCorrect)
        assertEquals(listOf("BUR", "BUT", "BUR", "BIT", "BUY", "😢", "BUTTER"), result4.suggestedWordInfoList.map { it.word })
    }

    @Test fun `suggestions use manual caps modes`() {
        // added in https://github.com/HeliBorg/HeliBoard/pull/1807 / cb0eae695f0cbd061e5bbcc416d6e14d18d869d8
        // manual caps mode can be set any time, even if there are already suggestions
        // on the phone this will give different suggestions because there is different proximityInfo (coming from keyboard, which is different when shifted)
        // Eklemeli (design 7.18): written for a field that is not corrected; with correction see the next test
        latinIME.prefs().edit { putBoolean(Settings.PREF_MORE_AUTO_CORRECTION, false) }
        tapTypingSuggestions = suggestionResults(listOf(
            suggestion("but", 100),
            suggestion("buy", 95),
            suggestion("bit", 90),
            suggestion("😢", 85),
            suggestion("Butter", 80),
        ))

        // shift -> capitalized suggestions
        val result = getSuggestedWords(false, "but", CapsMode.MANUAL)
        assert(!result.willAutoCorrect)
        assertEquals(listOf("but", "But", "Buy", "Bit", "😢", "Butter"), result.suggestedWordInfoList.map { it.word })

        // caps lock -> uppercase suggestions
        assertEquals(listOf("but", "BUT", "BUY", "BIT", "😢", "BUTTER"),
            getSuggestedWords(false, "but", CapsMode.MANUAL_LOCKED).suggestedWordInfoList.map { it.word })

        // same for glide typing
        glideTypingSuggestions = tapTypingSuggestions
        val result2 = getSuggestedWords(true, "", CapsMode.MANUAL)
        assert(!result2.willAutoCorrect)
        assertEquals(listOf("But", "Buy", "Bit", "😢", "Butter"), result2.suggestedWordInfoList.map { it.word })
        assertEquals(listOf("BUT", "BUY", "BIT", "😢", "BUTTER"),
            getSuggestedWords(true, "", CapsMode.MANUAL_LOCKED).suggestedWordInfoList.map { it.word })

        // same for next word suggestions
        nextWordSuggestions = tapTypingSuggestions
        assertEquals(listOf("But", "Buy", "Bit", "😢", "Butter"),
            getSuggestedWords(false, "", CapsMode.MANUAL).suggestedWordInfoList.map { it.word })
        assertEquals(listOf("BUT", "BUY", "BIT", "😢", "BUTTER"),
            getSuggestedWords(false, "", CapsMode.MANUAL_LOCKED).suggestedWordInfoList.map { it.word })
    }

    @Test fun `autocorrect will "correct" capitalization with manual caps modes`() {
        enableAutocorrect(confidenceAggressive)
        tapTypingSuggestions = suggestionResults(listOf(
            suggestion("but", 100),
            suggestion("buy", 95),
            suggestion("bit", 90),
            suggestion("😢", 85),
            suggestion("Butter", 80),
        ))

        // shift -> capitalized suggestions
        val result = getSuggestedWords(false, "but", CapsMode.MANUAL)
        assert(result.willAutoCorrect)
        assertEquals(listOf("but", "But", "Buy", "Bit", "😢", "Butter"), result.suggestedWordInfoList.map { it.word })

        // caps lock -> uppercase suggestions
        val result2 = getSuggestedWords(false, "but", CapsMode.MANUAL_LOCKED)
        assert(result2.willAutoCorrect)
        assertEquals(listOf("but", "BUT", "BUY", "BIT", "😢", "BUTTER"), result2.suggestedWordInfoList.map { it.word })

        glideTypingSuggestions = tapTypingSuggestions
        val result3 = getSuggestedWords(true, "", CapsMode.MANUAL)
        // mWillAutoCorrect is true on phone, because after glide typing is done, the result is set as typed word
        // when pressing shift to capitalize it, autocorrect will only work if the typed word changes when capitalized. this does not work without typed word
        //assert(result3.mWillAutoCorrect)
        assertEquals("but", result3.typedWordInfo?.word)
        assertEquals(listOf("But", "Buy", "Bit", "😢", "Butter"), result3.suggestedWordInfoList.map { it.word })
    }

    @Test fun `no caps mode autocorrect if word has many uppercase letters`() {
        // bug report in https://github.com/HeliBorg/HeliBoard/issues/2162
        enableAutocorrect(confidenceAggressive)
        tapTypingSuggestions = suggestionResults(listOf(
            suggestion("but", 100),
            suggestion("buy", 95),
            suggestion("bit", 90),
            suggestion("😢", 85),
            suggestion("Butter", 80),
        ))

        // shift -> capitalized suggestions
        val result = getSuggestedWords(false, "buT", CapsMode.MANUAL)
        assert(!result.willAutoCorrect)
        assertEquals(listOf("buT", "BuT", "But", "Buy", "Bit", "😢", "Butter"), result.suggestedWordInfoList.map { it.word })

        // caps lock -> uppercase suggestions
        val result2 = getSuggestedWords(false, "buT", CapsMode.MANUAL_LOCKED)
        assert(!result2.willAutoCorrect)
        assertEquals(listOf("buT", "BUT", "BUY", "BIT", "😢", "BUTTER"), result2.suggestedWordInfoList.map { it.word })
    }

    @Test fun `normal autocorrect works with manual caps modes`() {
        enableAutocorrect(confidenceAggressive)
        tapTypingSuggestions = suggestionResults(listOf(
            suggestion("but", 650000),
            suggestion("bit", 620000),
            suggestion("buy", 500000),
            suggestion("😢", 100000),
            suggestion("Butter", 80000),
        ))

        // shift -> capitalized suggestions
        val result = getSuggestedWords(false, "bur", CapsMode.MANUAL)
        assert(result.willAutoCorrect)
        assertEquals(listOf("bur", "But", "Bur", "Bit", "Buy", "😢", "Butter"), result.suggestedWordInfoList.map { it.word })

        // caps lock -> uppercase suggestions
        val result2 = getSuggestedWords(false, "bur", CapsMode.MANUAL_LOCKED)
        assert(result2.willAutoCorrect)
        assertEquals(listOf("bur", "BUT", "BUR", "BIT", "BUY", "😢", "BUTTER"), result2.suggestedWordInfoList.map { it.word })

        // score too low will correct to capitalized typed word (except if using very aggressive threshold)
        tapTypingSuggestions = suggestionResults(listOf(
            suggestion("but", 6500),
            suggestion("bit", 6200),
            suggestion("buy", 5000),
            suggestion("😢", 1000),
            suggestion("Butter", 800),
        ))
        val result3 = getSuggestedWords(false, "bur", CapsMode.MANUAL)
        assert(result3.willAutoCorrect)
        assertEquals(listOf("bur", "Bur", "But", "Bit", "Buy", "😢", "Butter"), result3.suggestedWordInfoList.map { it.word })

        val result4 = getSuggestedWords(false, "bur", CapsMode.MANUAL_LOCKED)
        assert(result4.willAutoCorrect)
        assertEquals(listOf("bur", "BUR", "BUT", "BIT", "BUY", "😢", "BUTTER"), result4.suggestedWordInfoList.map { it.word })
    }

    // ------- Eklemeli: suffix-chain continuations in the bar (see TestPack) ---------

    private val turkish = Locale.forLanguageTag("tr")
    private fun words(results: SuggestedWords) = results.suggestedWordInfoList.map { it.word }

    @Test fun `continuations fill the bar for a Turkish word`() {
        SuffixChain.setEngineForTest(TestPack.engine())
        currentTypingLocale = turkish
        tapTypingSuggestions = suggestionResults(listOf(suggestion("yapı", 1000, turkish)))
        val results = getSuggestedWords(false, "yap", CapsMode.OFF)
        // the typed word comes first and is not shown; then centre, left, right
        assertEquals(listOf("yap", "yaptı", "yapacak", "yaptım"), words(results).take(4))
        assert(results.suggestedWordInfoList.subList(1, 4).all { it.sourceDict === SuffixChain.SOURCE })
        assert("yapı" in words(results)) // HeliBoard's own suggestion is still there, further back
        assert(!results.willAutoCorrect)
    }

    // The space never splits one typed word into several (docs/wp31-notes.md); the bar goes on offering them.
    @Test fun `the space does not write several words for one typed word`() {
        SuffixChain.setEngineForTest(TestPack.engine())
        currentTypingLocale = turkish
        enableAutocorrect(confidenceVeryAggressive)
        tapTypingSuggestions = suggestionResults(listOf(suggestion("gelme niz", 650000, turkish)))
        val split = getSuggestedWords(false, "gelbeniz", CapsMode.OFF)
        assert(!split.willAutoCorrect)
        assert("gelme niz" in words(split))
        // one word for the same letters is written as before
        tapTypingSuggestions = suggestionResults(listOf(suggestion("gelmeniz", 650000, turkish)))
        assert(getSuggestedWords(false, "gelbeniz", CapsMode.OFF).willAutoCorrect)
    }

    @Test fun `without the pack several words for one typed word are written as HeliBoard does`() {
        SuffixChain.setEngineForTest(null)
        enableAutocorrect(confidenceVeryAggressive)
        tapTypingSuggestions = suggestionResults(listOf(suggestion("thank you", 650000, currentTypingLocale)))
        assert(getSuggestedWords(false, "thankyou", CapsMode.OFF).willAutoCorrect)
    }

    @Test fun `no continuations when the setting is off`() {
        SuffixChain.setEngineForTest(TestPack.engine())
        currentTypingLocale = turkish
        latinIME.prefs().edit { putBoolean(Settings.PREF_SUFFIX_SUGGESTIONS, false) }
        tapTypingSuggestions = suggestionResults(listOf(suggestion("yapı", 1000, turkish)))
        assertEquals(listOf("yap", "yapı"), words(getSuggestedWords(false, "yap", CapsMode.OFF)))
    }

    @Test fun `no continuations when Turkish is not being typed`() {
        SuffixChain.setEngineForTest(TestPack.engine())
        tapTypingSuggestions = suggestionResults(listOf(suggestion("yaps", 1000, Locale.ENGLISH)))
        assertEquals(listOf("yap", "yaps"), words(getSuggestedWords(false, "yap", CapsMode.OFF)))
    }

    @Test fun `no continuations while the pack is not loaded`() {
        SuffixChain.setEngineForTest(null)
        currentTypingLocale = turkish
        tapTypingSuggestions = suggestionResults(listOf(suggestion("yapı", 1000, turkish)))
        assertEquals(listOf("yap", "yapı"), words(getSuggestedWords(false, "yap", CapsMode.OFF)))
    }

    @Test fun `an auto-correction keeps the centre slot and continuations follow`() {
        SuffixChain.setEngineForTest(TestPack.engine())
        currentTypingLocale = turkish
        enableAutocorrect(confidenceVeryAggressive)
        tapTypingSuggestions = suggestionResults(listOf(suggestion("yapacak", 650000, turkish)))
        val results = getSuggestedWords(false, "yapaca", CapsMode.OFF)
        assert(results.willAutoCorrect)
        assertEquals("yapaca", results.suggestedWordInfoList[0].word)
        assertEquals("yapacak", results.suggestedWordInfoList[1].word)
        assert(results.suggestedWordInfoList[1].sourceDict !== SuffixChain.SOURCE) // HeliBoard's own entry
        assert("yapacağım" in words(results))
    }

    @Test fun `capitalised typing gives capitalised continuations`() {
        SuffixChain.setEngineForTest(TestPack.engine())
        currentTypingLocale = turkish
        tapTypingSuggestions = suggestionResults(emptyList())
        assertEquals(listOf("Yaptı", "Yapacak", "Yaptım"), words(getSuggestedWords(false, "Yap", CapsMode.OFF)).drop(1).take(3))
        assertEquals(listOf("Işığı"), words(getSuggestedWords(false, "Işık", CapsMode.OFF)).filter { it != "Işık" })
    }

    @Test fun `a word that another language also continues shares the bar`() {
        SuffixChain.setEngineForTest(TestPack.engine())
        currentTypingLocale = turkish // the sentence is Turkish: two slots for Turkish, one for English
        tapTypingSuggestions = suggestionResults(listOf(suggestion("gelatin", 1000, Locale.ENGLISH)))
        assertEquals(listOf("gel", "geliyor", "geliyorum", "gelatin"), words(getSuggestedWords(false, "gel", CapsMode.OFF)))
    }

    // ------- Eklemeli: a word with one wrong letter (TestPack, a table that reads "o" as "p") ---------

    private fun typeWithWrongLetters() {
        SuffixChain.setEngineForTest(TestPack.engine())
        SuffixChain.setLetterSwapsForTest(LetterSwaps(mapOf('o' to "p")))
        currentTypingLocale = turkish
        enableAutocorrect(confidenceVeryAggressive)
    }

    @Test fun `a clear fix goes to the centre and is written at the space`() {
        typeWithWrongLetters()
        val results = getSuggestedWords(false, "yaoacak", CapsMode.OFF)
        assert(results.willAutoCorrect)
        assertEquals("yapacak", results.suggestedWordInfoList[1].word)
        assert(results.suggestedWordInfoList[1].sourceDict === SuffixChain.SOURCE)
        assertEquals("yaoacak", results.suggestedWordInfoList[2].word) // the typed word, to keep it
    }

    @Test fun `no fix at the space with auto-correction off`() {
        typeWithWrongLetters()
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTO_CORRECTION, false) }
        val results = getSuggestedWords(false, "yaoacak", CapsMode.OFF)
        assert(!results.willAutoCorrect)
        assertEquals("yapacak", results.suggestedWordInfoList[1].word) // still offered
    }

    @Test fun `HeliBoard's own auto-correction stays`() {
        typeWithWrongLetters()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("yapacam", 650000, turkish)))
        val results = getSuggestedWords(false, "yaoacak", CapsMode.OFF)
        assert(results.willAutoCorrect)
        assertEquals("yapacam", results.suggestedWordInfoList[1].word)
        assert(results.suggestedWordInfoList[1].sourceDict !== SuffixChain.SOURCE)
    }

    @Test fun `a completion of the typed letters wins over a correction`() {
        typeWithWrongLetters()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("yaoacakx", 1000, Locale.ENGLISH)))
        val results = getSuggestedWords(false, "yaoacak", CapsMode.OFF)
        assert(!results.willAutoCorrect)
        assertEquals("yaoacakx", results.suggestedWordInfoList[1].word)
        assert("yapacak" in words(results).subList(1, 4))
    }

    @Test fun `no fix for a resumed word`() {
        typeWithWrongLetters()
        val results = getSuggestedWords(false, "yaoacak", CapsMode.OFF, resumed = true)
        assert(!results.willAutoCorrect)
        assert("yapacak" in words(results))
    }

    @Test fun `a fix at the start of a sentence gets the capital`() {
        typeWithWrongLetters()
        val results = getSuggestedWords(false, "Yaoacak", CapsMode.OFF)
        assert(results.willAutoCorrect)
        assertEquals("Yapacak", results.suggestedWordInfoList[1].word)
    }

    // ------- Eklemeli: the personal table and the bar that is never empty ---------

    @Test fun `likely words fill the bar before a word is typed`() {
        SuffixChain.setEngineForTest(TestPack.engine())
        currentTypingLocale = turkish
        assertEquals(listOf("yap", "kitap", "geliyorum"), words(getSuggestedWords(false, "", CapsMode.OFF)))
        nextWordSuggestions = suggestionResults(listOf(suggestion("ben", 1000, turkish)))
        val results = getSuggestedWords(false, "", CapsMode.OFF)
        assertEquals(listOf("ben", "yap", "kitap"), words(results)) // HeliBoard's own guess first
        assert(!results.willAutoCorrect)
        assert(results.suggestedWordInfoList[1].sourceDict === SuffixChain.SOURCE)
    }

    @Test fun `nothing is filled in when the setting is off or Turkish is not being typed`() {
        SuffixChain.setEngineForTest(TestPack.engine())
        nextWordSuggestions = suggestionResults(listOf(suggestion("the", 1000, Locale.ENGLISH)))
        assertEquals(listOf("the"), words(getSuggestedWords(false, "", CapsMode.OFF)))
        currentTypingLocale = turkish
        latinIME.prefs().edit { putBoolean(Settings.PREF_SUFFIX_SUGGESTIONS, false) }
        assertEquals(listOf("the"), words(getSuggestedWords(false, "", CapsMode.OFF)))
    }

    @Test fun `a word the user wrote twice is not auto-corrected`() {
        SuffixChain.setEngineForTest(TestPack.engine())
        currentTypingLocale = turkish
        enableAutocorrect(confidenceVeryAggressive)
        tapTypingSuggestions = suggestionResults(listOf(suggestion("firma", 650000, turkish)))
        assert(getSuggestedWords(false, "figma", CapsMode.OFF).willAutoCorrect)
        SuffixChain.learn("figma", false)
        assert(getSuggestedWords(false, "figma", CapsMode.OFF).willAutoCorrect) // once could be a typo
        SuffixChain.learn("figma", false)
        val results = getSuggestedWords(false, "figma", CapsMode.OFF)
        assert(!results.willAutoCorrect)
        assert("firma" in words(results)) // still offered, just not applied
    }

    // ------- Eklemeli: where the letters were touched (TestPack, the picture of the Turkish keys) ---------

    private fun typeWithTouchPoints() {
        SuffixChain.setEngineForTest(TestPack.engine())
        SuffixChain.setPictureForTest(TurkishKeys.picture)
        currentTypingLocale = turkish
        enableAutocorrect(confidenceVeryAggressive)
    }

    private fun typed(word: String, vararg towards: Pair<Int, Char>, resumed: Boolean = false, before: String? = null, low: Set<Int> = emptySet(),
                      caps: CapsMode = CapsMode.OFF, style: InputStyle = InputStyle.NONE) =
        getSuggestedWords(false, word, caps, resumed, TurkishKeys.points(word, *towards, low = low),
            if (before == null) NgramContext.EMPTY_PREV_WORDS_INFO else NgramContext(NgramContext.WordInfo(before)), style)

    @Test fun `two wrong letters near their borders are fixed at the space`() {
        typeWithTouchPoints()
        val results = typed("yaoacsk", 2 to 'p', 5 to 'a')
        assert(results.willAutoCorrect)
        assertEquals("yapacak", results.suggestedWordInfoList[1].word)
        assert(results.suggestedWordInfoList[1].sourceDict === SuffixChain.SOURCE)
        assertEquals("yaoacsk", results.suggestedWordInfoList[2].word) // the typed word, to keep it
    }

    @Test fun `a wrong letter tapped in the middle of its key is offered and not written`() {
        typeWithTouchPoints()
        val results = typed("yaoacak")
        assert(!results.willAutoCorrect)
        assert("yapacak" in words(results).subList(1, 4))
    }

    @Test fun `a typo that still begins a word is fixed when its tap speaks for it`() {
        typeWithTouchPoints()
        val results = typed("bie", 2 to 'r')
        assert(results.willAutoCorrect)
        // the typed word, the fix, the typed word again to keep it, the continuation
        assertEquals(listOf("bie", "bir", "bie", "bienal"), words(results).take(4))
        assert(results.suggestedWordInfoList[1].sourceDict === SuffixChain.SOURCE)
    }

    @Test fun `a start fix is the word the space writes also when no continuation is offered`() {
        typeWithTouchPoints()
        // "gek" begins a word of the pack that is too many steps away to be offered
        val alone = typed("gek", 2 to 'l')
        assert(alone.willAutoCorrect)
        assertEquals(listOf("gek", "gel", "gek"), words(alone))
        tapTypingSuggestions = suggestionResults(listOf(suggestion("gekkolar", 1000, turkish), suggestion("gene", 900, turkish)))
        val withStock = typed("gek", 2 to 'l')
        assert(withStock.willAutoCorrect)
        assertEquals("gel", withStock.suggestedWordInfoList[1].word)
        assert(withStock.suggestedWordInfoList[1].sourceDict === SuffixChain.SOURCE)
    }

    @Test fun `the same typo tapped in the middle keeps its continuations`() {
        typeWithTouchPoints()
        val results = typed("bie")
        assert(!results.willAutoCorrect)
        assert("bir" !in words(results))
        assertEquals("bienal", results.suggestedWordInfoList[1].word)
    }

    @Test fun `a start fix is not shown with auto-correction off`() {
        typeWithTouchPoints()
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTO_CORRECTION, false) }
        val results = typed("bie", 2 to 'r')
        assert(!results.willAutoCorrect)
        assert("bir" !in words(results))
    }

    @Test fun `a word of another language that continues the letters holds a start fix back`() {
        typeWithTouchPoints()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("biennial", 1000, Locale.ENGLISH)))
        val results = typed("bie", 2 to 'r')
        assert(!results.willAutoCorrect)
        assert("bir" !in words(results))
    }

    @Test fun `after a Turkish word a continuation in another language does not hold a start fix back`() {
        typeWithTouchPoints()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("biennial", 1000, Locale.ENGLISH)))
        val results = typed("bie", 2 to 'r', before = "geliyorum")
        assert(results.willAutoCorrect)
        assertEquals("bir", results.suggestedWordInfoList[1].word)
        // tapped in the middle of the key, the other language keeps its place
        val centre = typed("bie", before = "geliyorum")
        assert(!centre.willAutoCorrect)
        assert("biennial" in words(centre))
    }

    @Test fun `after a Turkish word a continuation in another language still holds back a fix for letters that begin nothing`() {
        typeWithTouchPoints()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("yaoacskx", 1000, Locale.ENGLISH)))
        assert(!typed("yaoacsk", 2 to 'p', 5 to 'a', before = "geliyorum").willAutoCorrect)
    }

    @Test fun `a Turkish continuation from HeliBoard does not hold a start fix back`() {
        typeWithTouchPoints()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("bienal", 1000, turkish)))
        val results = typed("bie", 2 to 'r')
        assert(results.willAutoCorrect)
        assertEquals("bir", results.suggestedWordInfoList[1].word)
    }

    @Test fun `a Turkish continuation from HeliBoard still holds back a fix for letters that begin nothing`() {
        typeWithTouchPoints()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("yaoacskx", 1000, turkish)))
        val results = typed("yaoacsk", 2 to 'p', 5 to 'a')
        assert(!results.willAutoCorrect)
    }

    @Test fun `HeliBoard's own correction stays for a typo that begins a word`() {
        typeWithTouchPoints()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("bit", 650000, turkish)))
        val results = typed("bie", 2 to 'r')
        assert(results.willAutoCorrect)
        assertEquals("bit", results.suggestedWordInfoList[1].word)
        assert("bir" !in words(results))
    }

    // ------- Eklemeli: a digit of the number row hit for the letter under it ---------

    private fun typeWithTheNumberRow() {
        typeWithTouchPoints()
        SuffixChain.setPictureForTest(TurkishKeys.pictureWithNumberRow)
    }

    @Test fun `the space writes a fix that replaces the digit`() {
        typeWithTheNumberRow()
        val results = typed("geli5or", low = setOf(4))
        assert(results.willAutoCorrect)
        assertEquals("geliyor", results.suggestedWordInfoList[1].word)
        assert(results.suggestedWordInfoList[1].sourceDict === SuffixChain.SOURCE)
    }

    @Test fun `a digit that was meant stays`() {
        typeWithTheNumberRow()
        for (word in listOf("a4", "mp3", "2024", "geli5or")) assert(!typed(word).willAutoCorrect) { word } // every key touched in its middle
        assert(!typed("a4", low = setOf(1)).willAutoCorrect)
        assert(!typed("mp3", low = setOf(2)).willAutoCorrect)
    }

    @Test fun `a digit that was meant stays beside a word the keyboard learned`() {
        typeWithTheNumberRow()
        repeat(2) { SuffixChain.learn("zety", false) }
        // every key touched in its middle: the 5 was meant, although "zety" is one of the owner's words
        assert(!typed("zet5").willAutoCorrect)
        // touched at its lower edge, over the y, it is still fixed
        val low = typed("zet5", low = setOf(3))
        assert(low.willAutoCorrect)
        assertEquals("zety", low.suggestedWordInfoList[1].word)
    }

    @Test fun `the keyboard's own correction still leaves a word with a digit`() {
        typeWithTheNumberRow()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("gelin", 650000, turkish)))
        val results = typed("geli5") // touched in its middle: the engine has no fix, HeliBoard would have one
        assert(!results.willAutoCorrect)
    }

    // ------- Eklemeli: Turkish typed without the Turkish letters (TestPack's words for plain typing, a US layout) ---------

    private fun typePlain() {
        SuffixChain.setEngineForTest(TestPack.engineForPlainTyping())
        SuffixChain.setPictureForTest(UsKeys.picture)
        currentTypingLocale = turkish
        enableAutocorrect(confidenceVeryAggressive)
    }

    private fun typedPlain(word: String, vararg towards: Pair<Int, Char>, before: String? = null) =
        getSuggestedWords(false, word, CapsMode.OFF, false, UsKeys.points(word, *towards),
            if (before == null) NgramContext.EMPTY_PREV_WORDS_INFO else NgramContext(NgramContext.WordInfo(before)))

    @Test fun `plain letters are written with the letters the keyboard lacks`() {
        typePlain()
        val results = typedPlain("yaptim")
        assert(results.willAutoCorrect)
        // the typed word, the restored word, the typed word again to keep it
        assertEquals(listOf("yaptim", "yaptım", "yaptim"), words(results).take(3))
        assert(results.suggestedWordInfoList[1].sourceDict === SuffixChain.SOURCE)
    }

    @Test fun `a restore is written although the keyboard has a correction of its own`() {
        typePlain()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("yaptık", 650000, turkish)))
        val results = typedPlain("yaptim")
        assert(results.willAutoCorrect)
        assertEquals("yaptım", results.suggestedWordInfoList[1].word)
        assert(results.suggestedWordInfoList[1].sourceDict === SuffixChain.SOURCE)
        assert("yaptık" in words(results)) { words(results) } // still on the bar
    }

    @Test fun `a restore is written although a suggestion continues the letters`() {
        typePlain()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("yaptimx", 1000, Locale.ENGLISH), suggestion("yaptimy", 1000, turkish)))
        val results = typedPlain("yaptim")
        assert(results.willAutoCorrect)
        assertEquals("yaptım", results.suggestedWordInfoList[1].word)
    }

    @Test fun `a word with two readings is left and the other is on the bar`() {
        typePlain()
        val results = typedPlain("oldu")
        assert(!results.willAutoCorrect)
        assert("öldü" in words(results).drop(1).take(3)) { words(results) }
    }

    @Test fun `a wrong key beside plain letters yields to the keyboard's own correction`() {
        typePlain()
        val alone = typedPlain("gub", 2 to 'n')
        assert(alone.willAutoCorrect)
        assertEquals("gün", alone.suggestedWordInfoList[1].word)
        tapTypingSuggestions = suggestionResults(listOf(suggestion("gup", 650000, turkish)))
        val results = typedPlain("gub", 2 to 'n')
        assert(results.willAutoCorrect)
        assertEquals("gup", results.suggestedWordInfoList[1].word)
        assert(results.suggestedWordInfoList[1].sourceDict !== SuffixChain.SOURCE)
    }

    @Test fun `no restore with auto-correction off`() {
        typePlain()
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTO_CORRECTION, false) }
        val results = typedPlain("yaptim")
        assert(!results.willAutoCorrect)
        assert("yaptım" in words(results).drop(1).take(3)) { words(results) } // still offered
    }

    @Test fun `a word left alone is kept against the keyboard's own correction`() {
        typePlain()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("yaptık", 650000, turkish)))
        assert(typedPlain("yaptim").willAutoCorrect)
        SuffixChain.fixTakenBack("yaptim", "yaptım")
        val results = typedPlain("yaptim")
        assert(!results.willAutoCorrect) { words(results) }
        assert("yaptık" in words(results)) { words(results) } // still on the bar
    }

    @Test fun `plain letters on a Turkish layout get no restore`() {
        typeWithTouchPoints()
        SuffixChain.setEngineForTest(TestPack.engineForPlainTyping())
        SuffixChain.setPictureForTest(TurkishKeys.picture)
        for (word in listOf("yaptim", "yapacagim", "gun", "bugun")) {
            val results = typed(word)
            assert(!results.willAutoCorrect) { word }
        }
    }

    // ------- Eklemeli: typed letters that are a word, and the far more common word they may have been meant as ---------

    @Test fun `a word that may be a typo gets an offer and no correction`() {
        typeWithTouchPoints()
        val results = typed("kalım", 4 to 'n')
        assert(!results.willAutoCorrect)
        assert("kalın" in words(results).drop(1).take(3)) { words(results) } // one of the three slots; the typed word comes first
        assert(results.suggestedWordInfoList.first { it.word == "kalın" }.sourceDict === SuffixChain.SOURCE)
        // touched in its middle: no offer
        assert("kalın" !in words(typed("kalım")))
    }

    @Test fun `an offer leaves HeliBoard's own correction in the centre`() {
        typeWithTouchPoints()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("kalıp", 650000, turkish)))
        val results = typed("kalım", 4 to 'n')
        assert(results.willAutoCorrect)
        assertEquals("kalıp", results.suggestedWordInfoList[1].word)
        assert("kalın" in words(results))
    }

    // ------- Eklemeli: a digit hit for a letter in a word of another language (7.17) ---------

    @Test fun `two readings without a clear one are both offered`() {
        typeWithTouchPoints()
        SuffixChain.setPictureForTest(TurkishKeys.pictureWithNumberRow)
        // English beside Turkish: the engine asks these lists; each of the two words is counted 150 of 255
        val english = Mockito.mock(DictionaryFacilitator::class.java)
        Mockito.`when`(english.mainLocale).thenReturn(Locale.ENGLISH)
        Mockito.`when`(english.currentLocale).thenReturn(turkish)
        Mockito.`when`(english.isValidWord(Mockito.anyString(), Mockito.any(Locale::class.java))).thenAnswer {
            it.arguments[0] in setOf("cat", "car") && (it.arguments[1] as Locale).language == "en"
        }
        Mockito.`when`(english.mainDictionaryFrequency(Mockito.anyString(), Mockito.any(Locale::class.java))).thenAnswer {
            if (it.arguments[0] in setOf("cat", "car") && (it.arguments[1] as Locale).language == "en") 150 else Dictionary.NOT_A_PROBABILITY
        }
        SuffixChain.setDictionaries(english) // the next test's keyboard sets its own again
        // "4" lies over "r" and "t": touched just below its key, half way between the two
        val between = TurkishKeys.lowAt('4', (TurkishKeys.centre('r').first + TurkishKeys.centre('t').first) / 2, depth = 0.52)
        val points = TurkishKeys.points("ca4").let { TouchPoints(it.xs.copyOf().also { xs -> xs[2] = between.first }, it.ys.copyOf().also { ys -> ys[2] = between.second }, 0) }
        val results = getSuggestedWords(false, "ca4", CapsMode.OFF, false, points)
        assert(!results.willAutoCorrect)
        assert("cat" in words(results) && "car" in words(results)) { words(results) }
        // touched straight above "t", the same lists: the tap decides
        val clear = getSuggestedWords(false, "ca4", CapsMode.OFF, false, TurkishKeys.points("ca4", 2 to 't', low = setOf(2)))
        assert(clear.willAutoCorrect)
        assertEquals("cat", words(clear)[1])
    }

    // ------- Eklemeli: letters that are no word, and the keyboard's own first suggestion (7.20) ---------

    /** English beside Turkish in a sentence the bar takes for English: the lists count "what" 190 of 255, "when" 150 and "wash" 120. */
    private fun typeEnglishBesideTurkish() {
        typeWithTouchPoints()
        SuffixChain.setPictureForTest(TurkishKeys.pictureWithNumberRow)
        val counts = mapOf("what" to 190, "when" to 150, "wash" to 120, "in" to 240, "im" to 40, "Ib" to 60)
        val english = Mockito.mock(DictionaryFacilitator::class.java)
        Mockito.`when`(english.mainLocale).thenReturn(Locale.ENGLISH)
        Mockito.`when`(english.currentLocale).thenReturn(Locale.ENGLISH)
        Mockito.`when`(english.isValidWord(Mockito.anyString(), Mockito.any(Locale::class.java))).thenAnswer {
            it.arguments[0] in counts && (it.arguments[1] as Locale).language == "en"
        }
        Mockito.`when`(english.mainDictionaryFrequency(Mockito.anyString(), Mockito.any(Locale::class.java))).thenAnswer {
            if ((it.arguments[1] as Locale).language == "en") counts[it.arguments[0]] ?: Dictionary.NOT_A_PROBABILITY else Dictionary.NOT_A_PROBABILITY
        }
        SuffixChain.setDictionaries(english) // the next test's keyboard sets its own again
    }

    @Test fun `the suggestion fix leads the bar and the typed word stays within reach`() {
        typeEnglishBesideTurkish()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("what", 1000, Locale.ENGLISH), suggestion("wash", 900, Locale.ENGLISH)))
        val results = typed("wjst", 1 to 'h', 2 to 'a')
        assert(results.willAutoCorrect)
        assertEquals("what", results.suggestedWordInfoList[SuggestedWords.INDEX_OF_AUTO_CORRECTION].word)
        assert(results.suggestedWordInfoList[SuggestedWords.INDEX_OF_AUTO_CORRECTION].sourceDict === SuffixChain.SOURCE)
        assertEquals("wjst", results.suggestedWordInfoList[2].word) // the typed word, to keep it
        assertEquals(1, words(results).count { it == "what" })
        // touched in the middle of the keys the same bar writes nothing
        val middle = typed("wjst")
        assert(!middle.willAutoCorrect)
        assertEquals(listOf("wjst", "what", "wash"), words(middle))
    }

    @Test fun `a word HeliBoard corrects itself is its own`() {
        typeEnglishBesideTurkish()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("what", 650000, Locale.ENGLISH), suggestion("wash", 900, Locale.ENGLISH)))
        val results = typed("wjst", 1 to 'h', 2 to 'a')
        assert(results.willAutoCorrect)
        val written = results.suggestedWordInfoList[SuggestedWords.INDEX_OF_AUTO_CORRECTION]
        assertEquals("what", written.word)
        assert(written.sourceDict !== SuffixChain.SOURCE) // the entry of the dictionary itself, as before the rule
        assertEquals(listOf("wjst", "what", "wjst", "wash"), words(results))
    }

    @Test fun `a suggestion of the pack's language is not written by the rule`() {
        typeEnglishBesideTurkish()
        // the same word, but from the Turkish list: the candidate has to be a word of another language's list
        tapTypingSuggestions = suggestionResults(listOf(suggestion("what", 1000, turkish), suggestion("wash", 900, Locale.ENGLISH)))
        val results = typed("wjst", 1 to 'h', 2 to 'a')
        assert(!results.willAutoCorrect)
        assertEquals(listOf("wjst", "what", "wash"), words(results))
    }

    // ------- Eklemeli: a correction of the keyboard's own that only respells the typed letters (7.26) ---------

    /** What the space will write, and whether it is the engine's entry. */
    private fun written(results: SuggestedWords) = results.suggestedWordInfoList[SuggestedWords.INDEX_OF_AUTO_CORRECTION]

    @Test fun `a correction that only writes capitals yields to the next suggestion`() {
        typeEnglishBesideTurkish()
        // some list has the same letters as an abbreviation: HeliBoard's corrector takes it for the typed word
        tapTypingSuggestions = suggestionResults(listOf(suggestion("WJST", Int.MAX_VALUE, Locale.ENGLISH),
            suggestion("what", 1000, Locale.ENGLISH), suggestion("wash", 900, Locale.ENGLISH)))
        val results = typed("wjst", 1 to 'h', 2 to 'a')
        assert(results.willAutoCorrect)
        assertEquals("what", written(results).word)
        assert(written(results).sourceDict === SuffixChain.SOURCE)
        assertEquals("wjst", results.suggestedWordInfoList[2].word) // the typed word, to keep it
        assert("WJST" in words(results)) // the capitals stay within reach
    }

    @Test fun `a correction that only puts a mark on a letter yields to the next suggestion`() {
        typeEnglishBesideTurkish()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("wjşt", 650000, Locale.forLanguageTag("sv")),
            suggestion("what", 1000, Locale.ENGLISH), suggestion("wash", 900, Locale.ENGLISH)))
        val results = typed("wjst", 1 to 'h', 2 to 'a')
        assert(results.willAutoCorrect)
        assertEquals("what", written(results).word)
        assert(written(results).sourceDict === SuffixChain.SOURCE)
    }

    @Test fun `a respelling is written as before where the touches speak for no other word`() {
        typeEnglishBesideTurkish()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("WJST", Int.MAX_VALUE, Locale.ENGLISH),
            suggestion("what", 1000, Locale.ENGLISH), suggestion("wash", 900, Locale.ENGLISH)))
        val results = typed("wjst") // every key touched in its middle
        assert(results.willAutoCorrect)
        assertEquals("WJST", written(results).word)
        assert(written(results).sourceDict !== SuffixChain.SOURCE)
    }

    @Test fun `an abbreviation typed on the middles of its keys keeps its capitals beside a common word`() {
        typeEnglishBesideTurkish()
        // `when` is one key away and common (150): for letters that are no entry of any list the rule of 7.20 reads a key
        // hit in its middle for it
        tapTypingSuggestions = suggestionResults(listOf(suggestion("when", 1000, Locale.ENGLISH)))
        assertEquals("when", written(typed("wjen")).word)
        tapTypingSuggestions = suggestionResults(listOf(suggestion("WJEN", Int.MAX_VALUE, Locale.ENGLISH),
            suggestion("when", 1000, Locale.ENGLISH)))
        val middle = typed("wjen")
        assert(middle.willAutoCorrect)
        assertEquals("WJEN", written(middle).word)
        // the touch leans towards `h`: the next suggestion is written
        tapTypingSuggestions = suggestionResults(listOf(suggestion("WJEN", Int.MAX_VALUE, Locale.ENGLISH),
            suggestion("when", 1000, Locale.ENGLISH)))
        assertEquals("when", written(typed("wjen", 1 to 'h')).word)
    }

    @Test fun `a respelling yields to the engine's fix`() {
        typeWithTouchPoints()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("YAOACSK", Int.MAX_VALUE, turkish)))
        val results = typed("yaoacsk", 2 to 'p', 5 to 'a')
        assert(results.willAutoCorrect)
        assertEquals("yapacak", written(results).word)
        assert(written(results).sourceDict === SuffixChain.SOURCE)
        // a wrong letter touched in the middle of its key: the engine writes nothing, the capitals are written as before
        tapTypingSuggestions = suggestionResults(listOf(suggestion("YAOACAK", Int.MAX_VALUE, turkish)))
        val middle = typed("yaoacak")
        assert(middle.willAutoCorrect)
        assertEquals("YAOACAK", written(middle).word)
    }

    @Test fun `a correction to another word does not yield`() {
        typeEnglishBesideTurkish()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("wast", 650000, Locale.ENGLISH),
            suggestion("what", 1000, Locale.ENGLISH), suggestion("wash", 900, Locale.ENGLISH)))
        val results = typed("wjst", 1 to 'h', 2 to 'a')
        assert(results.willAutoCorrect)
        assertEquals("wast", written(results).word)
    }

    // ------- Eklemeli: a short word with one key beside the meant one (7.27) ---------

    @Test fun `a short word is written as the common word one key away when the touch leans towards it`() {
        typeEnglishBesideTurkish()
        // `ibis` continues the letters, as some word does for every two letters: it does not hold the rule back
        tapTypingSuggestions = suggestionResults(listOf(suggestion("ibis", 1000, Locale.ENGLISH)))
        val results = typed("ib", 1 to 'n')
        assert(results.willAutoCorrect)
        assertEquals("in", written(results).word)
        assert(written(results).sourceDict === SuffixChain.SOURCE)
        assert("ib" in words(results)) // the typed letters stay within reach
    }

    @Test fun `a short word touched on the middles of its keys stays`() {
        typeEnglishBesideTurkish()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("ibis", 1000, Locale.ENGLISH)))
        val results = typed("ib")
        assert(!results.willAutoCorrect)
    }

    @Test fun `a short word that is a word of the sentence's language stays`() {
        typeEnglishBesideTurkish()
        tapTypingSuggestions = suggestionResults(emptyList())
        val results = typed("im", 1 to 'n')
        assert(!results.willAutoCorrect)
    }

    @Test fun `a name typed with its capital stays`() {
        typeEnglishBesideTurkish()
        // the list has `Ib` with a capital only: typed small it is no word, typed with the capital it is that entry
        tapTypingSuggestions = suggestionResults(emptyList())
        assertEquals("in", written(typed("ib", 1 to 'n')).word)
        tapTypingSuggestions = suggestionResults(emptyList())
        assert(!typed("Ib", 1 to 'n').willAutoCorrect)
    }

    @Test fun `a short word yields to a correction of the keyboard's own to another word`() {
        typeEnglishBesideTurkish()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("ibn", 650000, Locale.ENGLISH)))
        val results = typed("ib", 1 to 'n')
        assert(results.willAutoCorrect)
        assertEquals("ibn", written(results).word)
    }

    @Test fun `a short word is read where the keyboard's own correction only writes capitals`() {
        typeEnglishBesideTurkish()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("IB", Int.MAX_VALUE, Locale.ENGLISH)))
        val results = typed("ib", 1 to 'n')
        assert(results.willAutoCorrect)
        assertEquals("in", written(results).word)
        assert("IB" in words(results))
        // touched on the middles of its keys, the capitals are written as before
        tapTypingSuggestions = suggestionResults(listOf(suggestion("IB", Int.MAX_VALUE, Locale.ENGLISH)))
        assertEquals("IB", written(typed("ib")).word)
    }

    // ------- Eklemeli: two neighbouring letters in the wrong order (7.29) ---------

    @Test fun `letters with two neighbours in the wrong order are written as the common word`() {
        typeWithTouchPoints()
        tapTypingSuggestions = suggestionResults(emptyList())
        val results = typed("geliyroum")
        assert(results.willAutoCorrect)
        assertEquals("geliyorum", written(results).word)
        assert(written(results).sourceDict === SuffixChain.SOURCE)
        assert("geliyroum" in words(results)) // the typed letters stay within reach
    }

    @Test fun `swapped letters keep the capital they were typed with`() {
        typeWithTouchPoints()
        tapTypingSuggestions = suggestionResults(emptyList())
        assertEquals("Geliyorum", written(typed("Geliyroum", caps = CapsMode.AUTO)).word)
    }

    @Test fun `swapped letters yield to a correction of the keyboard's own`() {
        typeWithTouchPoints()
        enableAutocorrect(confidenceVeryAggressive)
        tapTypingSuggestions = suggestionResults(listOf(suggestion("geliyordum", 650000, turkish)))
        val results = typed("geliyroum")
        assert(results.willAutoCorrect)
        assertEquals("geliyordum", written(results).word)
    }

    @Test fun `swapped letters stand behind a correction that only respells them`() {
        typeWithTouchPoints()
        enableAutocorrect(confidenceVeryAggressive)
        // some list has the same letters in capitals: the keyboard's own correction is not another word, and stands
        tapTypingSuggestions = suggestionResults(listOf(suggestion("GELİYROUM", Int.MAX_VALUE, turkish)))
        val results = typed("geliyroum")
        assert("geliyorum" !in words(results)) { words(results) }
    }

    @Test fun `swapped letters stay while a suggestion continues them`() {
        typeWithTouchPoints()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("geliyroumlar", 1000, turkish)))
        assert(!typed("geliyroum").willAutoCorrect)
    }

    @Test fun `swapped letters stay in a sentence read as another language`() {
        typeEnglishBesideTurkish()
        tapTypingSuggestions = suggestionResults(emptyList())
        assert(!typed("geliyroum").willAutoCorrect)
    }

    /**
     * English beside Turkish in a sentence the bar takes for Turkish; the English list has [words]. The pack with the
     * common words. [first] is what the user wrote before: while the test's own keyboard is still around, which learns.
     */
    private fun typeTurkishWithEnglishWords(vararg words: String, first: () -> Unit = {}) {
        typeWithTouchPoints()
        SuffixChain.setEngineForTest(TestPack.engineForPlainTyping())
        first()
        val english = Mockito.mock(DictionaryFacilitator::class.java)
        Mockito.`when`(english.mainLocale).thenReturn(Locale.ENGLISH)
        Mockito.`when`(english.currentLocale).thenReturn(turkish)
        Mockito.`when`(english.isValidWord(Mockito.anyString(), Mockito.any(Locale::class.java))).thenAnswer {
            it.arguments[0] in words && (it.arguments[1] as Locale).language == "en"
        }
        Mockito.`when`(english.mainDictionaryFrequency(Mockito.anyString(), Mockito.any(Locale::class.java))).thenReturn(Dictionary.NOT_A_PROBABILITY)
        SuffixChain.setDictionaries(english) // the next test's keyboard sets its own again
    }

    @Test fun `swapped letters are read over a word of another language with a chain behind it`() {
        // "sata" reads as English "sat" with a Turkish ending, by spelling alone; "saat" is one of the pack's common words
        typeTurkishWithEnglishWords("sat")
        tapTypingSuggestions = suggestionResults(emptyList())
        val results = typed("sata")
        assert(results.willAutoCorrect)
        assertEquals("saat", written(results).word)
        assert(written(results).sourceDict === SuffixChain.SOURCE)
    }

    @Test fun `swapped letters stay where the stem of another language is one the user taught`() {
        // the user wrote the word and a form of it: the stem is theirs now, with or without a list
        typeTurkishWithEnglishWords("sat") {
            SuffixChain.learn("sat", false)
            SuffixChain.learn("satlar", false)
        }
        tapTypingSuggestions = suggestionResults(emptyList())
        assert(!typed("sata").willAutoCorrect)
    }

    @Test fun `over a word of another language with a chain the turned word must be very common`() {
        // "kitap" is counted 500 times: enough for letters nobody reads, not against a reading
        typeTurkishWithEnglishWords("kitp")
        tapTypingSuggestions = suggestionResults(emptyList())
        assert(!typed("kitpa").willAutoCorrect)
        typeTurkishWithEnglishWords()
        tapTypingSuggestions = suggestionResults(emptyList())
        assertEquals("kitap", written(typed("kitpa")).word)
    }

    @Test fun `swapped letters taken back before stay`() {
        typeWithTouchPoints()
        tapTypingSuggestions = suggestionResults(emptyList())
        assertEquals("geliyorum", written(typed("geliyroum")).word)
        SuffixChain.fixTakenBack("geliyroum", "geliyorum")
        tapTypingSuggestions = suggestionResults(emptyList())
        assert(!typed("geliyroum").willAutoCorrect)
    }

    // ------- Eklemeli: the offer stands where the strip shows it (7.17) ---------

    /** While a word is typed: the entries a strip of three shows hold the offer `kalın` for `kalım`. */
    private fun assertOfferShown(results: SuggestedWords, offer: String = "kalın") {
        val index = words(results).indexOf(offer)
        assert(index in SuffixBar.shownWhileTyping(results.size)) { "$offer at $index of ${words(results)}" }
    }

    /** Words of the language that continue `kalım`, so that the bar is full without the offer. */
    private fun aFullBar() {
        tapTypingSuggestions = suggestionResults(listOf(suggestion("kalımlı", 1000, turkish), suggestion("kalımsız", 900, turkish),
            suggestion("kalımlık", 800, turkish)))
    }

    @Test fun `the offer is shown with the typed word hidden`() {
        typeWithTouchPoints()
        aFullBar()
        val results = typed("kalım", 4 to 'n', style = InputStyle.TYPING)
        assert(!results.willAutoCorrect)
        assertOfferShown(results)
    }

    @Test fun `the offer is shown with the typed word in the middle`() {
        typeWithTouchPoints()
        latinIME.prefs().edit { putBoolean(Settings.PREF_CENTER_SUGGESTION_TEXT_TO_ENTER, true) }
        aFullBar()
        val results = typed("kalım", 4 to 'n', style = InputStyle.TYPING)
        assertEquals("kalım", words(results)[1]) // the typed word a second time: the strip shows it in the middle
        assertOfferShown(results)
    }

    @Test fun `the offer is shown with a correction pending`() {
        typeWithTouchPoints()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("kalıp", 650000, turkish), suggestion("kalımlı", 1000, turkish),
            suggestion("kalımsız", 900, turkish)))
        val results = typed("kalım", 4 to 'n', style = InputStyle.TYPING)
        assert(results.willAutoCorrect)
        assertEquals(listOf("kalım", "kalıp", "kalım"), words(results).take(3)) // HeliBoard's correction in the middle, the typed word to keep it
        assertOfferShown(results)
    }

    @Test fun `the offer is shown with a typed capital`() {
        typeWithTouchPoints()
        aFullBar()
        val results = typed("kalım", 4 to 'n', caps = CapsMode.MANUAL, style = InputStyle.TYPING)
        assertEquals("Kalım", words(results)[1]) // the typed word with its capital, a second time
        assertOfferShown(results, "Kalın")
    }

    @Test fun `a bar of two words with an offer is left`() {
        typeWithTouchPoints()
        val results = typed("kalım", 4 to 'n', style = InputStyle.TYPING)
        val plain = typed("kalım", 4 to 'n')
        assertEquals(words(plain), words(results))
        assert(results.size <= 4) { words(results) }
        assertOfferShown(results)
    }

    @Test fun `no fix for a resumed word, wherever its points lie`() {
        typeWithTouchPoints()
        val results = typed("yaoacsk", 2 to 'p', 5 to 'a', resumed = true)
        assert(!results.willAutoCorrect)
        assert("yapacak" in words(results))
    }

    @Test fun `the user's own form leads the continuations`() {
        SuffixChain.setEngineForTest(TestPack.engine())
        currentTypingLocale = turkish
        SuffixChain.learn("yapar", false)
        assertEquals(listOf("yap", "yapar", "yaptı", "yapacak"), words(getSuggestedWords(false, "yap", CapsMode.OFF)).take(4))
    }

    // ------- Eklemeli: names of the pack (TestPack's names, the picture of the Turkish keys) ---------

    private fun typeNames() {
        SuffixChain.setEngineForTest(TestPack.engineForNames())
        SuffixChain.setPictureForTest(TurkishKeys.picture)
        currentTypingLocale = turkish
        enableAutocorrect(confidenceVeryAggressive)
    }

    /** As [typed]; the apostrophe has no key on the letters, so text with one comes without touch points. */
    private fun typedName(word: String, vararg towards: Pair<Int, Char>) =
        getSuggestedWords(false, word, CapsMode.OFF, false, if (word.all(Char::isLetter)) TurkishKeys.points(word, *towards) else null)

    @Test fun `a name is written although the keyboard has a correction of its own`() {
        typeNames()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("ankara ya", 650000, turkish)))
        val results = typedName("ankaraya")
        assert(results.willAutoCorrect)
        // the typed word, the name, the typed word again to keep it
        assertEquals(listOf("ankaraya", "Ankara'ya", "ankaraya"), words(results).take(3))
        assert(results.suggestedWordInfoList[1].sourceDict === SuffixChain.SOURCE)
        assert("ankara ya" in words(results)) { words(results) } // still on the bar
    }

    @Test fun `a correction that drops the mark is not written`() {
        typeNames()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("Ankarada", 650000, turkish)))
        assert(!typedName("Ankara'da").willAutoCorrect)
        tapTypingSuggestions = suggestionResults(listOf(suggestion("mergei", 650000, Locale.ENGLISH)))
        assert(!typedName("merge'i").willAutoCorrect)
        // nor one that drops the mark and changes more than that
        tapTypingSuggestions = suggestionResults(listOf(suggestion("merge", 650000, Locale.ENGLISH)))
        assert(!typedName("merge'i").willAutoCorrect)
        // a correction that keeps the mark is written as before, also one that puts a mark in
        tapTypingSuggestions = suggestionResults(listOf(suggestion("merge'i", 650000, Locale.ENGLISH)))
        val other = typedName("merge'u")
        assert(other.willAutoCorrect)
        assertEquals("merge'i", other.suggestedWordInfoList[1].word)
        tapTypingSuggestions = suggestionResults(listOf(suggestion("don't", 650000, Locale.ENGLISH)))
        val withMark = typedName("dont")
        assert(withMark.willAutoCorrect)
        assertEquals("don't", withMark.suggestedWordInfoList[1].word)
    }

    // The keyboard's own corrector learns the forms the user writes, and offered one for another (design 7.29).
    @Test fun `a name typed with its mark is not changed into another form of the name`() {
        typeNames()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("Ankara'ya", 650000, turkish)))
        val kept = typedName("Ankara'da")
        assert(!kept.willAutoCorrect)
        assert("Ankara'ya" in words(kept)) // still on the bar
        // typed small, the capital is the engine's own fix and nothing else changes
        tapTypingSuggestions = suggestionResults(listOf(suggestion("Ankara'ya", 650000, turkish)))
        val small = typedName("ankara'da")
        assert(small.willAutoCorrect)
        assertEquals("Ankara'da", small.suggestedWordInfoList[1].word)
        // letters behind the mark that are no chain of the name are left to the corrector as before
        tapTypingSuggestions = suggestionResults(listOf(suggestion("Ankara'ya", 650000, turkish)))
        val other = typedName("Ankara'yx")
        assert(other.willAutoCorrect)
        assertEquals("Ankara'ya", other.suggestedWordInfoList[1].word)
    }

    @Test fun `a typo fix held back does not let the name through`() {
        typeNames()
        // "ana" is the name "Ana", and one key from the far more common "ama", with the tap towards that key
        val alone = typedName("ana", 1 to 'm')
        assert(alone.willAutoCorrect)
        assertEquals("ama", alone.suggestedWordInfoList[1].word)
        tapTypingSuggestions = suggestionResults(listOf(suggestion("anı", 650000, turkish)))
        val results = typedName("ana", 1 to 'm')
        assert(results.willAutoCorrect)
        assertEquals("anı", results.suggestedWordInfoList[1].word)
        assert(results.suggestedWordInfoList[1].sourceDict !== SuffixChain.SOURCE)
    }

    @Test fun `a name taken back is kept against the keyboard's own correction`() {
        typeNames()
        tapTypingSuggestions = suggestionResults(listOf(suggestion("ankara ya", 650000, turkish)))
        assert(typedName("ankaraya").willAutoCorrect)
        SuffixChain.fixTakenBack("ankaraya", "Ankara'ya")
        val results = typedName("ankaraya")
        assert(!results.willAutoCorrect) { words(results) }
        assert("ankara ya" in words(results)) { words(results) } // still on the bar
    }

    // ------- Eklemeli: the bar looks two words back (design 7.33; the second level of TestPack's tables) ---------

    /** The Turkish keys in an English sentence, the made-up tables, lists that count their words, and three guesses of HeliBoard's. */
    private fun typeEnglishWithTables() {
        SuffixChain.setEngineForTest(TestPack.engine())
        currentTypingLocale = turkish
        SuffixChain.setNextWordsForTest(listOf(TestPack.turkishNextWords(), TestPack.englishNextWords()))
        SuffixChain.setDictionaries(PhraseFacts.dictionaries(Locale.ENGLISH)) // the next test's keyboard sets its own again
        nextWordSuggestions = suggestionResults(
            listOf(suggestion("to", 1000, Locale.ENGLISH), suggestion("and", 900, Locale.ENGLISH), suggestion("of", 800, Locale.ENGLISH)),
        )
    }

    private fun beforeAWord(text: String) = getSuggestedWords(false, "", CapsMode.OFF, text = text)

    @Test fun `before a word the bar looks two words back`() {
        typeEnglishWithTables()
        val bar = beforeAWord("have a nice ")
        assertEquals(listOf("day", "to", "and"), words(bar).take(3))
        assert(SuffixChain.tookTheMiddle(bar.suggestedWordInfoList[0]))
        assert(!bar.willAutoCorrect)
        // a guess under the share keeps the table's place
        val weak = beforeAWord("what is the difference ")
        assertEquals(listOf("to", "and", "between"), words(weak).take(3))
        assert(weak.suggestedWordInfoList.none { SuffixChain.tookTheMiddle(it) })
        // at a sentence's first word, and where the two words have no entry, the pairs answer
        assertEquals(listOf("to", "and", "one"), words(beforeAWord("Nice ")).take(3))
        assertEquals(listOf("to", "and", "one"), words(beforeAWord("very nice ")).take(3))
        SuffixChain.setNextWordsForTest(emptyList())
    }

    @Test fun `while a word is typed the guess is the word that follows the two words before`() {
        typeEnglishWithTables()
        val typing = getSuggestedWords(false, "p", CapsMode.OFF, text = "as soon as p")
        assert("possible" in words(typing).drop(1).take(3)) { words(typing) }
        assert(!typing.willAutoCorrect)
        assert(typing.suggestedWordInfoList.none { SuffixChain.tookTheMiddle(it) })
        // behind one word the pair's word
        val pair = getSuggestedWords(false, "p", CapsMode.OFF, text = "As p")
        assert("people" in words(pair).drop(1).take(3)) { words(pair) }
        SuffixChain.setNextWordsForTest(emptyList())
    }

    @Test fun `with next-word suggestions off no table guess is shown`() {
        typeEnglishWithTables()
        latinIME.prefs().edit { putBoolean(Settings.PREF_BIGRAM_PREDICTIONS, false) }
        val bar = beforeAWord("have a nice ")
        assert(bar.suggestedWordInfoList.none { SuffixChain.isFromTable(it) }) { words(bar) }
        val typing = getSuggestedWords(false, "p", CapsMode.OFF, text = "as soon as p")
        assert(typing.suggestedWordInfoList.none { SuffixChain.isFromTable(it) }) { words(typing) }
        SuffixChain.setNextWordsForTest(emptyList())
    }

    @Test fun `with the suffix bar off the bar is HeliBoard's`() {
        typeEnglishWithTables()
        latinIME.prefs().edit { putBoolean(Settings.PREF_SUFFIX_SUGGESTIONS, false) }
        assertEquals(listOf("to", "and", "of"), words(beforeAWord("have a nice ")))
        val typing = getSuggestedWords(false, "p", CapsMode.OFF, text = "as soon as p")
        assert(typing.suggestedWordInfoList.none { SuffixChain.isFromTable(it) }) { words(typing) }
        SuffixChain.setNextWordsForTest(emptyList())
    }

    // ------- Eklemeli: Swedish å and ä from a plain a (design 7.31; the lists and the table of TwinFacts) ---------

    /** The Turkish keys, Swedish with Turkish added, in a sentence read as [sentence]. */
    private fun typeSwedishOnTurkishKeys(sentence: Locale = TwinFacts.swedish) {
        typeWithTouchPoints()
        SuffixChain.setNextWordsForTest(listOf(TwinFacts.table()))
        SuffixChain.setDictionaries(TwinFacts.dictionaries(sentence)) // the next test's keyboard sets its own again
        tapTypingSuggestions = suggestionResults(emptyList())
    }

    private fun marked(results: SuggestedWords) = words(results).filter { word -> word.any { it in "åäÅÄ" } }

    @Test fun `in a Swedish sentence the space writes the twin the word before speaks for`() {
        typeSwedishOnTurkishKeys()
        val results = typed("har", before = "det")
        assert(results.willAutoCorrect) { words(results) }
        assertEquals("här", written(results).word)
        assert(written(results).sourceDict === SuffixChain.SOURCE)
        assertEquals("har", results.suggestedWordInfoList[2].word) // the typed letters, to keep them
        assertEquals(SuggestedWordInfo.KIND_CORRECTION, written(results).kind)
    }

    @Test fun `the twin is written before HeliBoard's own correction`() {
        typeSwedishOnTurkishKeys()
        // the keyboard's own corrector would write another word
        tapTypingSuggestions = suggestionResults(listOf(suggestion("hat", Int.MAX_VALUE, TwinFacts.swedish)))
        val results = typed("har", before = "det")
        assert(results.willAutoCorrect)
        assertEquals("här", written(results).word)
        assertEquals(1, words(results).count { it == "här" })
        // on keys with both letters that correction is written, as before
        SuffixChain.setPictureForTest(KeyboardLetters.pictureOf(TwinFacts.keysWith("åä"), turkish))
        tapTypingSuggestions = suggestionResults(listOf(suggestion("hat", Int.MAX_VALUE, TwinFacts.swedish)))
        assertEquals("hat", written(typed("har", before = "det")).word)
    }

    @Test fun `where the rule chose the typed letters the twin is offered and not written`() {
        typeSwedishOnTurkishKeys()
        val results = typed("har", before = "jag")
        assert(!results.willAutoCorrect) { words(results) }
        assert("här" in words(results).drop(1).take(3)) { words(results) } // on the strip
        assertEquals(listOf("här"), marked(results))
    }

    @Test fun `a second marked twin with a pair takes the third place`() {
        typeSwedishOnTurkishKeys()
        val results = typed("ar", before = "två")
        assert(results.willAutoCorrect)
        // the typed letters, the twin the space writes, the typed letters to keep them, the other twin
        assertEquals(listOf("ar", "år", "ar", "är"), words(results).take(4))
        // behind `jag` the table has `är` alone: no second twin
        assertEquals(listOf("är"), marked(typed("ar", before = "jag")))
    }

    @Test fun `a Turkish sentence keeps da and var and shows no twin at any key of sana`() {
        typeSwedishOnTurkishKeys(turkish)
        for (word in listOf("da", "var", "sana")) {
            for (length in 1..word.length) {
                val results = typed(word.take(length), before = "bugün")
                assertEquals(emptyList(), marked(results), word.take(length))
                if (length == word.length) assert(!results.willAutoCorrect) { "$word: ${words(results)}" }
            }
        }
        // also behind a word that Swedish and Turkish both have
        assertEquals(emptyList(), marked(typed("da", before = "han")))
        assert(!typed("var", before = "han").willAutoCorrect)
    }

    @Test fun `the second word of a first Swedish sentence is written behind a clearly Swedish word`() {
        typeSwedishOnTurkishKeys(turkish) // the reading has not turned yet
        val results = typed("ar", before = "jag")
        assert(results.willAutoCorrect) { words(results) }
        assertEquals("är", written(results).word)
        // a first word has no word before it: it stays, and no twin is shown
        val first = typed("Ar")
        assert(!first.willAutoCorrect) { words(first) }
        assertEquals(emptyList(), marked(first))
        // behind a clearly Swedish word a count alone shows nothing either
        assertEquals(emptyList(), marked(typed("ar", before = "det")))
    }

    @Test fun `letters on the way to a longer word show the twin and lose it again`() {
        typeSwedishOnTurkishKeys()
        val short = typed("sa", before = "vi")
        assert(short.willAutoCorrect)
        assertEquals("så", written(short).word)
        val longer = typed("sak", before = "vi")
        assertEquals(emptyList(), marked(longer))
        assert(!longer.willAutoCorrect) { words(longer) }
        val whole = typed("saker", before = "vi")
        assertEquals(emptyList(), marked(whole))
        assert(!whole.willAutoCorrect) { words(whole) }
    }

    @Test fun `with correction off or a reopened word the twin is only offered`() {
        typeSwedishOnTurkishKeys()
        // the word was reopened by the cursor
        val reopened = typed("ar", before = "jag", resumed = true)
        assert(!reopened.willAutoCorrect) { words(reopened) }
        assert("är" in words(reopened).drop(1).take(3)) { words(reopened) }
        // correction is switched off
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTO_CORRECTION, false) }
        val off = typed("ar", before = "jag")
        assert(!off.willAutoCorrect) { words(off) }
        assert("är" in words(off).drop(1).take(3)) { words(off) }
    }

    @Test fun `a first capital stays on the twin`() {
        typeSwedishOnTurkishKeys()
        val results = typed("Ar", before = "jag")
        assert(results.willAutoCorrect) { words(results) }
        assertEquals("Är", written(results).word)
        // a name the list has with its capital only
        assertEquals("Åsa", written(typed("Asa", before = "jag")).word)
        // letters all in capitals are left as they are
        assertEquals(emptyList(), marked(typed("AR", before = "jag", caps = CapsMode.MANUAL_LOCKED)))
    }

    @Test fun `the Swedish layout is never asked`() {
        typeSwedishOnTurkishKeys()
        SuffixChain.setPictureForTest(KeyboardLetters.pictureOf(TwinFacts.keysWith("åä"), turkish))
        val results = typed("ar", before = "jag")
        assert(!results.willAutoCorrect) { words(results) }
        assertEquals(emptyList(), marked(results))
    }

    // ------- Eklemeli: letters that are a word nowhere (design 7.34; the lists, the table and the order list of TwinFacts) ---------

    /** As [typeSwedishOnTurkishKeys], with the order list; the keyboard's own corrector is about to write [corrector] and suggests [more] behind it. */
    private fun typeWithCorrector(corrector: String, vararg more: String, sentence: Locale = TwinFacts.swedish) {
        typeSwedishOnTurkishKeys(sentence)
        SuffixChain.setTwinOrderForTest(TwinFacts.order())
        tapTypingSuggestions = suggestionResults(
            listOf(suggestion(corrector, Int.MAX_VALUE, TwinFacts.swedish)) + more.mapIndexed { n, word -> suggestion(word, 1000 - n, TwinFacts.swedish) },
        )
    }

    private fun ours(results: SuggestedWords) = results.suggestedWordInfoList.filter { it.sourceDict === SuffixChain.SOURCE }.map { it.word }

    @Test fun `the rule writes in the place of the corrector's twin`() {
        typeWithCorrector("åter", "äter")
        val results = typed("ater", before = "bilen")
        assert(results.willAutoCorrect) { words(results) }
        assertEquals("äter", written(results).word)
        assert(written(results).sourceDict === SuffixChain.SOURCE)
        // the typed letters, the twin the space writes, the typed letters to keep them, the other twin
        assertEquals(listOf("ater", "äter", "ater", "åter"), words(results).take(4))
        assertEquals(listOf(1, 1), listOf("åter", "äter").map { twin -> words(results).count { it == twin } })
        // behind a word with a pair in the table that pair's twin, whatever the order list says
        typeWithCorrector("äter", "åter")
        val paired = typed("ater", before = "kom")
        assertEquals("åter", written(paired).word)
        assertEquals(listOf("ater", "åter", "ater", "äter"), words(paired).take(4))
    }

    @Test fun `the corrector's own twin is written by the corrector, with the other twin in the third place`() {
        typeWithCorrector("äter", "åter")
        val results = typed("ater", before = "bilen")
        assert(results.willAutoCorrect) { words(results) }
        assertEquals("äter", written(results).word)
        assert(written(results).sourceDict !== SuffixChain.SOURCE) { "the keyboard's own correction writes" }
        assertEquals("åter", results.suggestedWordInfoList[3].word)
        assertEquals(listOf(1, 1), listOf("åter", "äter").map { twin -> words(results).count { it == twin } })
        // the corrector suggested one twin only: the rule still shows the other
        typeWithCorrector("äter")
        assertEquals(listOf("åter"), ours(typed("ater", before = "bilen")))
    }

    @Test fun `a word the corrector leaves stays, and so does one it corrects to another word`() {
        typeSwedishOnTurkishKeys()
        SuffixChain.setTwinOrderForTest(TwinFacts.order())
        // suggestions that are not sure enough to be written
        tapTypingSuggestions = suggestionResults(listOf(suggestion("åter", 1000, TwinFacts.swedish), suggestion("äter", 900, TwinFacts.swedish)))
        val left = typed("ater", before = "bilen")
        assert(!left.willAutoCorrect) { words(left) }
        assertEquals(emptyList(), ours(left).filter { it in listOf("åter", "äter") })
        // a correction that is no twin of the letters
        typeWithCorrector("after", "äter")
        val other = typed("ater", before = "bilen")
        assertEquals(emptyList(), ours(other).filter { it in listOf("åter", "äter") })
        // letters with one marked spelling: the corrector's word, as in 0.24.0
        typeWithCorrector("hjälpa")
        val one = typed("hjalpa", before = "jag")
        assertEquals("hjälpa", written(one).word)
        assertEquals(emptyList(), ours(one))
    }

    @Test fun `the engine's fix is written before the twin is asked about`() {
        // the corrector is about to write the spelling with the lower count: the rule would choose the other and write it
        typeWithCorrector("yäoacak", "yåoacak", sentence = turkish)
        val results = typed("yaoacak", 2 to 'p')
        assert(results.willAutoCorrect) { words(results) }
        assertEquals("yapacak", written(results).word)
        assertEquals(emptyList(), ours(results).filter { word -> word.any { it in "åä" } })
    }

    @Test fun `the recording names the chosen twin, the other twin as an offer, and none where another rule writes`() {
        val lines = java.util.Collections.synchronizedList(mutableListOf<String>())
        Recording.resetForTest()
        Recording.attach(latinIME, { true }, {}, { _, _ -> }, {})
        Recording.startForTest(lines)
        latinIME.prefs().edit { putBoolean(Recording.PREF_MODE, true) }
        try {
            Recording.toggle(android.view.inputmethod.EditorInfo().apply { packageName = "a"; inputType = android.text.InputType.TYPE_CLASS_TEXT })
            /** The `twin` field of the keyboard's line for [word], typed key by key; null where the line has none. */
            fun twinOf(word: String, ask: () -> SuggestedWords): String? {
                word.forEach { Recording.key(it.code, Event.NOT_A_KEY_CODE, 588, 70, false) }
                lines.clear()
                val results = ask()
                val line = lines.toList().map { Json.parseToJsonElement(it).jsonObject }.last { it["e"]!!.jsonPrimitive.content == "engine" }
                assertEquals(word, line["typed"]!!.jsonPrimitive.content)
                Recording.word(word, written(results).word, false, " ")
                return line["twin"]?.toString()
            }
            // the rule chose another spelling than the corrector's: the space writes it, and the line says by what
            typeWithCorrector("åter", "äter")
            assertEquals("""{"w":"äter","by":"corrector"}""", twinOf("ater") { typed("ater", before = "bilen") })
            // the rule chose the corrector's own spelling: the corrector writes it, the other one is an offer
            typeWithCorrector("äter", "åter")
            assertEquals("""{"w":"åter"}""", twinOf("ater") { typed("ater", before = "bilen") })
            // the engine's fix is written: no twin of the corrector's place is named
            typeWithCorrector("yäoacak", "yåoacak", sentence = turkish)
            assertEquals(null, twinOf("yaoacak") { typed("yaoacak", 2 to 'p') })
        } finally {
            Recording.resetForTest()
        }
    }

    @Test fun `with correction off or a reopened word the corrector has no word and nothing is asked`() {
        typeWithCorrector("åter", "äter")
        val reopened = typed("ater", before = "bilen", resumed = true)
        assert(!reopened.willAutoCorrect) { words(reopened) }
        assertEquals(emptyList(), ours(reopened).filter { it in listOf("åter", "äter") })
        latinIME.prefs().edit { putBoolean(Settings.PREF_AUTO_CORRECTION, false) }
        tapTypingSuggestions = suggestionResults(listOf(suggestion("åter", Int.MAX_VALUE, TwinFacts.swedish), suggestion("äter", 1000, TwinFacts.swedish)))
        val off = typed("ater", before = "bilen")
        assert(!off.willAutoCorrect) { words(off) }
        assertEquals(emptyList(), ours(off).filter { it in listOf("åter", "äter") })
    }

    @Test fun `the first word of a box in a sentence read as Turkish is chosen too`() {
        typeWithCorrector("Förlät", "Förlåt", sentence = turkish)
        val results = typed("Förlat")
        assert(results.willAutoCorrect) { words(results) }
        assertEquals("Förlåt", written(results).word)
        assertEquals("Förlät", results.suggestedWordInfoList[3].word)
        // and a later word behind a Turkish one
        typeWithCorrector("åter", "äter", sentence = turkish)
        assertEquals("äter", written(typed("ater", before = "bugün")).word)
    }

    @Test fun `a chosen twin that was taken back is written again`() {
        typeWithCorrector("åter", "äter")
        assertEquals("äter", written(typed("ater", before = "bilen")).word)
        SuffixChain.fixTakenBack("ater", "äter")
        typeWithCorrector("åter", "äter")
        assertEquals("äter", written(typed("ater", before = "bilen")).word)
    }

    @Test fun `letters that are a word are asked about as in 0_24_0, whatever the corrector says`() {
        typeWithCorrector("hår", "här")
        val results = typed("har", before = "det")
        assertEquals("här", written(results).word)
        assert(written(results).sourceDict === SuffixChain.SOURCE)
        // where the rule of 7.31 chose the typed letters, the corrector's word is written as before
        typeWithCorrector("hår", "här")
        assertEquals("hår", written(typed("har", before = "jag")).word)
    }

    private fun getSuggestedWords(gesture: Boolean, typedWord: String, capsMode: CapsMode, resumed: Boolean = false,
                                  points: TouchPoints? = null, // Eklemeli: where the letters were touched
                                  ngramContext: NgramContext = NgramContext.EMPTY_PREV_WORDS_INFO, // Eklemeli: the words before
                                  style: InputStyle = InputStyle.NONE, // Eklemeli: TYPING is the style while a word is typed
                                  text: String? = null): SuggestedWords { // Eklemeli: the text before the cursor, the typed letters at its end
        val wc = WordComposer()
        if (gesture) wc.setBatchInputPointers(InputPointers(1))
        if (resumed) { // Eklemeli: as when the cursor is moved into a word
            val codePoints = StringUtils.toCodePointArray(typedWord)
            val coordinates = CoordinateUtils.newCoordinateArray(codePoints.size, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE)
            if (points != null) codePoints.indices.forEach { CoordinateUtils.setXYInArray(coordinates, it, points.xs[it], points.ys[it]) }
            wc.setComposingWord(codePoints, coordinates)
        } else if (typedWord.isNotEmpty()) {
            StringUtils.toCodePointArray(typedWord).forEachIndexed { index, it ->
                val e = Event.createEventForCodePointFromAlreadyTypedText(it,
                    points?.xs?.get(index) ?: Constants.NOT_A_COORDINATE, points?.ys?.get(index) ?: Constants.NOT_A_COORDINATE)
                wc.applyProcessedEvent(wc.processEvent(e))
            }
        }
        // we ignore the special treatment of CapsMode.AUTO here (depends on settings, input type, and text before cursor)
        if (gesture)
            wc.setCapitalizedModeAtStartComposingTime(capsMode) // done in inputlogic when entering batch mode
        wc.adviseCapitalizedModeBeforeFetchingSuggestions(capsMode) // done in inputLogic before getSuggestedWords

        val params = KeyboardParams()
        val elementId = when (capsMode) {
            CapsMode.MANUAL_LOCKED -> KeyboardElement.ALPHABET_SHIFT_LOCKED
            CapsMode.MANUAL -> KeyboardElement.ALPHABET_MANUAL_SHIFTED
            CapsMode.AUTO -> KeyboardElement.ALPHABET_AUTOMATIC_SHIFTED
            else -> KeyboardElement.ALPHABET // off
        }
        params.GRID_HEIGHT = 1
        params.GRID_WIDTH = 1
        params.mId = KeyboardLayoutSet.getFakeKeyboardId(elementId)

        suggest.clearNextWordSuggestionsCache()
        return suggest.getSuggestedWords(
            wc, text?.let { TextAtCursor(it, "") }, ngramContext, Keyboard(params), Settings.getValues().mSettingsValuesForSuggestion, // Eklemeli: the text
            Settings.getValues().mAutoCorrectEnabled, style, 0
        )
    }

    private fun enableAutocorrect(autoCorrectThreshold: Float) {
        latinIME.prefs().edit {
            putBoolean(Settings.PREF_AUTO_CORRECTION, true)
            putFloat(Settings.PREF_AUTO_CORRECT_CONFIDENCE, autoCorrectThreshold)
            putBoolean(Settings.PREF_MORE_AUTO_CORRECTION, true)
        }
        suggest.setAutoCorrectionThreshold(Settings.getValues().mAutoCorrectionThreshold)
    }

    private fun shouldBeAutoCorrected(word: String, // typed word
                              suggestions: List<SuggestedWordInfo>, // suggestions ordered by score, including suggestion for typed word if in dictionary
                              firstSuggestionForEmpty: SuggestedWordInfo?, // first suggestion if typed word would be empty (null if none)
                              typedWordSuggestionForEmpty: SuggestedWordInfo?, // suggestion for actually typed word if typed word would be empty (null if none)
                              typingLocale: Locale, // used for checking whether suggestion locale is the same, relevant e.g. for English i -> I shortcut, but we want Polish i
                              autoCorrectThreshold: Float
    ): List<Boolean> {
        enableAutocorrect(autoCorrectThreshold)
        currentTypingLocale = typingLocale
        val suggestionsContainer = ArrayList<SuggestedWordInfo>().apply { addAll(suggestions) }
        val suggestionResults = SuggestionResults(suggestions.size, NgramContext.EMPTY_PREV_WORDS_INFO, false)
        suggestions.forEach { suggestionResults.add(it) }

        // store the original SuggestedWordInfo for typed word, as it will be removed
        // we may want to re-add it in case auto-correction happens, so that the original word can at least be selected
        val typedWordFirstOccurrenceWordInfo: SuggestedWordInfo? = suggestionsContainer.firstOrNull { it.word == word }

        val firstOccurrenceOfTypedWordInSuggestions =
            SuggestedWordInfo.removeDupsAndTypedWord(word, suggestionsContainer)

        return suggest.shouldBeAutoCorrected(
            StringUtils.getTrailingSingleQuotesCount(word),
            word,
            suggestionsContainer.firstOrNull(), // todo: get from suggestions? mostly it's just removing the typed word, right?
            { firstSuggestionForEmpty to typedWordSuggestionForEmpty },
            true, // doesn't make sense otherwise
            WordComposer.getComposerForTest(false),
            suggestionResults,
            firstOccurrenceOfTypedWordInSuggestions,
            typedWordFirstOccurrenceWordInfo
        ).toList()
    }
}

private var currentTypingLocale = Locale.ENGLISH
private var tapTypingSuggestions = suggestionResults(emptyList())
private var glideTypingSuggestions = suggestionResults(emptyList())
private var nextWordSuggestions = suggestionResults(emptyList())

fun suggestion(word: String, score: Int, locale: Locale = currentTypingLocale, shortcut: Boolean = false) =
    SuggestedWordInfo(
        word,
        "", // irrelevant

        // typically IntMax for whitelisted, 1.5M for exact match, 600k for close match
        // when previous word context is empty, scores are usually 200+ if word is known and somewhat often used, 0 if unknown
        score,
        if (score == Int.MAX_VALUE) KIND_WHITELIST
            else if (shortcut) KIND_SHORTCUT // whitelist & shortcut only counts a whitelist
            else KIND_FLAG_APPROPRIATE_FOR_AUTO_CORRECTION, // shortcuts seem to never have this flag
        TestDict(locale),
        0, // irrelevant
        0 // irrelevant?
    )

fun suggestionResults(suggestions: List<SuggestedWordInfo>, isBeginningOfSentence: Boolean = false) =
    SuggestionResults(18, if (isBeginningOfSentence) NgramContext.BEGINNING_OF_SENTENCE else NgramContext.EMPTY_PREV_WORDS_INFO, false).apply { addAll(suggestions) }

@Implements(DictionaryFacilitatorImpl::class)
class ShadowFacilitator {
    @Implementation
    fun getCurrentLocale(): Locale = currentTypingLocale
    @Implementation
    fun getMainLocale(): Locale = currentTypingLocale
    @Implementation
    fun hasAtLeastOneInitializedMainDictionary() = true // otherwise no autocorrect
    @Implementation
    // what is relevant for facilitator?
    // only detecting whether we want next word suggestions (typed word empty and not batch mode)
    fun getSuggestionResults(composedData: ComposedData, ngramContext: NgramContext, keyboard: Keyboard,
                             settingsValuesForSuggestion: SettingsValuesForSuggestion, sessionId: Int, inputStyle: InputStyle
    ): SuggestionResults = when {
        composedData.mIsBatchMode -> glideTypingSuggestions
        composedData.mTypedWord.isEmpty() -> nextWordSuggestions
        else -> tapTypingSuggestions
    }
}

private class TestDict(locale: Locale) : Dictionary(TYPE_MAIN, locale) {
    override fun getSuggestions(
        composedData: ComposedData?,
        ngramContext: NgramContext?,
        proximityInfoHandle: Long,
        settingsValuesForSuggestion: SettingsValuesForSuggestion?,
        sessionId: Int,
        weightForLocale: Float,
        inOutWeightOfLangModelVsSpatialModel: FloatArray?
    ): ArrayList<SuggestedWordInfo> {
        return ArrayList()
    }

    override fun isInDictionary(word: String?): Boolean = false
}
