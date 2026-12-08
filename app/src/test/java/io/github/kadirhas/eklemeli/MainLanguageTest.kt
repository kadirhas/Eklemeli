// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import androidx.core.content.edit
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.latin.DictionaryFacilitatorImpl
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.prefs
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The dictionaries' main language is the language of the keyboard, whatever was added to it.
 * The suffix engine asks "is this a word of another language" about every enabled language
 * but the pack's, and takes the list from the added languages and the main one: with Turkish
 * named as the main language of an English keyboard, no word of English would be known as one.
 */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowLocaleManagerCompat::class, ShadowInputMethodManager2::class])
class MainLanguageTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)

    private fun mainLanguageOf(language: String, added: String): Locale {
        val subtype = "$language§KeyboardLayoutSet=MAIN:qwerty,SecondaryLocales=$added,SupportTouchPositionCorrection"
        latinIME.prefs().edit {
            putString(Settings.PREF_ADDITIONAL_SUBTYPES, subtype)
            putString(Settings.PREF_ENABLED_SUBTYPES, subtype)
            putString(Settings.PREF_SELECTED_SUBTYPE, subtype)
        }
        SubtypeSettings.reloadEnabledSubtypes(latinIME)
        val facilitator = DictionaryFacilitatorImpl()
        facilitator.resetDictionaries(latinIME, Locale.forLanguageTag(language), false, false, false, false, "", null)
        return facilitator.mainLocale
    }

    @Test fun `an English keyboard with Turkish added has English as its main language`() {
        assertEquals(Locale.forLanguageTag("en-US"), mainLanguageOf("en-US", added = "tr"))
    }

    @Test fun `a Turkish keyboard with English added has Turkish as its main language`() {
        assertEquals(Locale.forLanguageTag("tr"), mainLanguageOf("tr", added = "en-US"))
    }

    @Test fun `a Turkish keyboard with two more languages has Turkish as its main language`() {
        assertEquals(Locale.forLanguageTag("tr"), mainLanguageOf("tr", added = "en-US:sv"))
    }
}
