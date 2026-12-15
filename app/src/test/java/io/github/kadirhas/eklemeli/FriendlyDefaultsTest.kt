// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.core.content.edit
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.latin.InputAttributes
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsValues
import helium314.keyboard.latin.utils.prefs
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * What a phone does where nobody touched a setting (design 7.18): the space corrects, the bar shows
 * words and a mark gets its space also where the app's field did not ask for it, and the fields
 * that must refuse still do.
 */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowLocaleManagerCompat::class, ShadowInputMethodManager2::class])
class FriendlyDefaultsTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val text = InputType.TYPE_CLASS_TEXT

    private fun valuesFor(inputType: Int, stored: Map<String, Boolean> = emptyMap()): SettingsValues {
        latinIME.prefs().edit {
            clear()
            stored.forEach { (key, value) -> putBoolean(key, value) }
        }
        val field = EditorInfo().apply { this.inputType = inputType; packageName = "com.example.app" }
        Settings.getInstance().loadSettings(latinIME, Locale.forLanguageTag("tr"), InputAttributes(field, false, latinIME.packageName))
        return Settings.getValues()
    }

    @Test fun `a plain field is corrected and gets the mark's space`() {
        val values = valuesFor(text)
        assertTrue(values.mAutoCorrectEnabled)
        assertTrue(values.mAutospaceAfterPunctuation)
        assertTrue(values.shouldInsertSpacesAutomatically())
        assertTrue(values.mSuggestionsEnabled)
        assertTrue(values.needsToLookupSuggestions())
    }

    @Test fun `a field that asks for no suggestions shows them`() {
        val values = valuesFor(text or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
        assertTrue(values.mSuggestionsEnabled)
        assertTrue(values.needsToLookupSuggestions())
        assertTrue(values.mAutoCorrectEnabled)
    }

    @Test fun `a web text field shows them too`() {
        val values = valuesFor(text or InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
        assertTrue(values.mSuggestionsEnabled)
        assertTrue(values.needsToLookupSuggestions())
        assertTrue(values.mAutoCorrectEnabled)
    }

    @Test fun `a password field shows and corrects nothing`() {
        for (variation in listOf(InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
                InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD)) {
            val values = valuesFor(text or variation)
            assertFalse(values.mSuggestionsEnabled, "$variation")
            // no word is tracked, so there is nothing the space could correct
            assertFalse(values.needsToLookupSuggestions(), "$variation")
            assertFalse(values.shouldInsertSpacesAutomatically(), "$variation")
            assertTrue(values.mIncognitoModeEnabled, "$variation")
        }
    }

    @Test fun `a number password shows and corrects nothing`() {
        val values = valuesFor(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        assertFalse(values.mSuggestionsEnabled)
        assertFalse(values.needsToLookupSuggestions())
        assertFalse(values.shouldInsertSpacesAutomatically())
    }

    @Test fun `an address field is not corrected`() {
        for (variation in listOf(InputType.TYPE_TEXT_VARIATION_URI, InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
                InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS)) {
            val values = valuesFor(text or variation or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)
            assertFalse(values.mAutoCorrectEnabled, "$variation")
            // an e-mail field takes no automatic space at all; in a field for a web address the input
            // logic keeps it out of the address (InputLogicTest, noAutospaceInUrlField)
            if (variation != InputType.TYPE_TEXT_VARIATION_URI)
                assertFalse(values.shouldInsertSpacesAutomatically(), "$variation")
        }
    }

    @Test fun `a field for numbers has no suggestions`() {
        for (type in listOf(InputType.TYPE_CLASS_NUMBER, InputType.TYPE_CLASS_PHONE, InputType.TYPE_CLASS_DATETIME)) {
            val values = valuesFor(type)
            assertFalse(values.mSuggestionsEnabled, "$type")
            assertFalse(values.needsToLookupSuggestions(), "$type")
        }
    }

    @Test fun `a switch set off by hand stays off`() {
        val values = valuesFor(text or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS, mapOf(
            Settings.PREF_MORE_AUTO_CORRECTION to false,
            Settings.PREF_ALWAYS_SHOW_SUGGESTIONS to false,
            Settings.PREF_AUTOSPACE_AFTER_PUNCTUATION to false,
        ))
        assertFalse(values.mAutoCorrectEnabled)
        assertFalse(values.mSuggestionsEnabled)
        assertFalse(values.needsToLookupSuggestions())
        assertFalse(values.mAutospaceAfterPunctuation)
    }

    @Test fun `the switch for web fields set by hand keeps the bar out of them`() {
        val values = valuesFor(text or InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,
            mapOf(Settings.PREF_ALWAYS_SHOW_SUGGESTIONS_EXCEPT_WEB_TEXT to true))
        assertFalse(values.mSuggestionsEnabled)
        assertFalse(values.needsToLookupSuggestions())
    }
}
