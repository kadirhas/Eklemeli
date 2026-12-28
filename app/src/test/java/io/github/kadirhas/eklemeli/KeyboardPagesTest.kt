// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import android.view.inputmethod.EditorInfo
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowProximityInfo
import helium314.keyboard.keyboard.Keyboard
import helium314.keyboard.keyboard.KeyboardElement
import helium314.keyboard.keyboard.KeyboardId
import helium314.keyboard.keyboard.KeyboardLayoutSet
import helium314.keyboard.keyboard.internal.KeyboardBuilder
import helium314.keyboard.keyboard.internal.KeyboardParams
import helium314.keyboard.keyboard.internal.UniqueKeysCache
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.RichInputMethodSubtype
import helium314.keyboard.latin.utils.SubtypeUtilsAdditional
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The keyboards as the app builds them from its layouts, page by page: which of them lacks
 * letters of the pack's language, and what a page of symbols shown over the letters changes.
 */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowInputMethodManager2::class, ShadowProximityInfo::class])
class KeyboardPagesTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val letters = KeyboardElement.ALPHABET
    private val symbols = listOf(KeyboardElement.SYMBOLS, KeyboardElement.SYMBOLS_SHIFTED)

    /** The service's own dictionaries are of another language: without them a mark is kept as in the other tests of the engine. */
    @BeforeTest
    fun setUp() = SuffixChain.setDictionaries(null)

    @AfterTest
    fun tearDown() = SuffixChain.setEngineForTest(null)

    private fun keyboard(language: String, layout: String, page: KeyboardElement): Keyboard {
        val subtype = SubtypeUtilsAdditional.createEmojiCapableAdditionalSubtype(Locale.forLanguageTag(language), layout, true)
        val params = KeyboardLayoutSet.Params()
        fun set(name: String, value: Any) =
            KeyboardLayoutSet.Params::class.java.getDeclaredField(name).apply { isAccessible = true }.set(params, value)
        set("editorInfo", EditorInfo())
        set("subtype", RichInputMethodSubtype.get(subtype))
        set("keyboardWidth", 1080)
        set("keyboardHeight", 700)
        return KeyboardBuilder(latinIME, KeyboardParams(UniqueKeysCache.NO_CACHE)).load(KeyboardId(page, params)).build()
    }

    @Test
    fun aQwertyKeyboardLacksTheLettersAndATurkishOneNone() {
        SuffixChain.setEngineForTest(TestPack.engine())
        assertEquals("c:ç g:ğ i:ı o:ö s:ş u:ü" to true, SuffixChain.keyboardForRecording(keyboard("tr", "qwerty", letters)))
        assertEquals("c:ç g:ğ i:ı o:ö s:ş u:ü" to false, SuffixChain.keyboardForRecording(keyboard("en-US", "qwerty", letters)))
        for (page in listOf(letters, KeyboardElement.ALPHABET_MANUAL_SHIFTED) + symbols) {
            val turkish = keyboard("tr", "turkish", page)
            assertEquals("" to true, SuffixChain.keyboardForRecording(turkish), "$page")
            SuffixChain.useKeyboard(turkish)
            assertFalse(SuffixChain.keyboardLacksLetters(), "$page")
        }
    }

    @Test
    fun aPageOfSymbolsOverAKeyboardThatLacksLettersLacksThemToo() {
        for (page in symbols) {
            SuffixChain.setEngineForTest(TestPack.engine())
            SuffixChain.useKeyboard(keyboard("tr", "qwerty", letters))
            assertTrue(SuffixChain.keyboardLacksLetters(), "the letters, before $page")
            // A space pressed on the page of symbols leaves that page showing, and the bar is filled again there:
            // the word before the space was typed on the letters.
            SuffixChain.useKeyboard(keyboard("tr", "qwerty", page))
            assertTrue(SuffixChain.keyboardLacksLetters(), "$page")
            assertEquals("yaptım", SuffixChain.answer("yaptim").clearFix()?.text, "$page")
        }
    }

    @Test
    fun aPageOfSymbolsKeepsTheLettersPageForTheSwedishLetters() {
        SuffixChain.setEngineForTest(TestPack.engine())
        SuffixChain.setNextWordsForTest(listOf(TwinFacts.table()))
        SuffixChain.setDictionaries(TwinFacts.dictionaries(TwinFacts.swedish))
        SuffixChain.useKeyboard(keyboard("tr", "turkish", letters))
        assertEquals("är", SuffixChain.markedTwin("ar", "jag")?.writes)
        // the space was pressed on a page of symbols: the word was typed on the letters
        for (page in symbols) {
            SuffixChain.useKeyboard(keyboard("tr", "turkish", page))
            assertEquals("är", SuffixChain.markedTwin("ar", "jag")?.writes, "$page")
        }
        // a Swedish layout has the keys, also behind its own symbols
        SuffixChain.useKeyboard(keyboard("sv", "qwerty+", letters))
        assertNull(SuffixChain.markedTwin("ar", "jag"))
        SuffixChain.useKeyboard(keyboard("sv", "qwerty+", symbols[0]))
        assertNull(SuffixChain.markedTwin("ar", "jag"))
        SuffixChain.setDictionaries(null)
    }

    @Test
    fun aRestoreTakenBackOnAPageOfSymbolsIsLeftAlone() {
        for (page in symbols) {
            SuffixChain.setEngineForTest(TestPack.engine())
            val qwerty = keyboard("tr", "qwerty", letters)
            SuffixChain.useKeyboard(qwerty)
            SuffixChain.useKeyboard(keyboard("tr", "qwerty", page))
            SuffixChain.fixTakenBack("yaptim", "yaptım")
            SuffixChain.useKeyboard(qwerty)
            assertNull(SuffixChain.answer("yaptim").clearFix(), "$page")
            assertTrue(SuffixChain.keepsAsTyped("yaptim", null, false), "$page")
        }
    }

    @Test
    fun aPageOfSymbolsOfATurkishLayoutMarksNothing() {
        for (page in symbols) {
            SuffixChain.setEngineForTest(TestPack.engine())
            SuffixChain.useKeyboard(keyboard("tr", "turkish", letters))
            SuffixChain.useKeyboard(keyboard("tr", "turkish", page))
            SuffixChain.fixTakenBack("yaptim", "yaptım")
            SuffixChain.useKeyboard(keyboard("tr", "qwerty", letters))
            assertEquals("yaptım", SuffixChain.answer("yaptim").clearFix()?.text, "$page")
        }
    }
}
