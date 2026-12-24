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
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * A box whose app says how to write in it (capitals, several lines) but not that it is a text box
 * (design 7.24): it is a text box. A box that says nothing at all wants the keys themselves and
 * stays as it was, except in Google's contact app.
 */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowLocaleManagerCompat::class, ShadowInputMethodManager2::class])
class NoTypeBoxTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val contacts = "com.google.android.contacts"

    private fun attributesFor(inputType: Int, app: String = "com.example.app", imeOptions: Int = 0): InputAttributes {
        val field = EditorInfo().apply { this.inputType = inputType; this.imeOptions = imeOptions; packageName = app }
        return InputAttributes(field, false, latinIME.packageName)
    }

    private fun valuesFor(inputType: Int, app: String = "com.example.app"): SettingsValues {
        latinIME.prefs().edit { clear() }
        Settings.getInstance().loadSettings(latinIME, Locale.forLanguageTag("tr"), attributesFor(inputType, app))
        return Settings.getValues()
    }

    private fun assertWrittenAsText(values: SettingsValues, what: String) {
        assertTrue(values.mSuggestionsEnabled, what)
        assertTrue(values.needsToLookupSuggestions(), what)
        assertTrue(values.mAutoCorrectEnabled, what)
        assertTrue(values.shouldInsertSpacesAutomatically(), what)
        assertFalse(values.mIncognitoModeEnabled, what)
    }

    private fun assertLeftAlone(values: SettingsValues, what: String) {
        assertFalse(values.mInputAttributes.mShouldShowSuggestions, what)
        assertFalse(values.needsToLookupSuggestions(), what)
        assertFalse(values.shouldInsertSpacesAutomatically(), what)
    }

    @Test fun `a box that asks for capitals without saying it is a text box gets words and corrections`() {
        for (flags in listOf(InputType.TYPE_TEXT_FLAG_CAP_WORDS, InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE)) {
            val values = valuesFor(flags)
            assertWrittenAsText(values, "$flags")
            assertTrue(values.mInputAttributes.mIsGeneralTextInput, "$flags")
            assertFalse(values.mInputAttributes.isTypeNull, "$flags")
            // what the app asked for is kept
            assertEquals(flags or InputType.TYPE_CLASS_TEXT, values.mInputAttributes.mInputType)
        }
    }

    @Test fun `a box that says nothing at all wants the keys themselves and stays as it was`() {
        val values = valuesFor(InputType.TYPE_NULL)
        assertLeftAlone(values, "nothing declared")
        assertTrue(values.mInputAttributes.isTypeNull)
    }

    @Test fun `in Google's contact app a box that says nothing at all is a text box too`() {
        assertWrittenAsText(valuesFor(InputType.TYPE_NULL, contacts), "nothing declared")
        assertWrittenAsText(valuesFor(InputType.TYPE_TEXT_FLAG_CAP_WORDS, contacts), "capitals only")
    }

    @Test fun `a number box and a phone box stay what they are, in the contact app too`() {
        for (app in listOf("com.example.app", contacts)) {
            for (type in listOf(InputType.TYPE_CLASS_NUMBER, InputType.TYPE_CLASS_PHONE, InputType.TYPE_CLASS_DATETIME,
                    InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL)) {
                val values = valuesFor(type, app)
                assertLeftAlone(values, "$app $type")
                assertEquals(type, values.mInputAttributes.mInputType)
            }
        }
    }

    @Test fun `a box without a type that marks itself as a password is a password box`() {
        val values = valuesFor(InputType.TYPE_TEXT_VARIATION_PASSWORD)
        assertTrue(values.mInputAttributes.mIsPasswordField)
        assertFalse(values.mSuggestionsEnabled)
        assertFalse(values.needsToLookupSuggestions())
        assertTrue(values.mIncognitoModeEnabled)
    }

    @Test fun `a box without a type that asks for no learning is not learned from`() {
        val attributes = attributesFor(InputType.TYPE_TEXT_FLAG_CAP_WORDS, imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)
        assertTrue(attributes.mNoLearning)
    }

    @Test fun `an ordinary text box is what it was`() {
        val type = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        assertEquals(type, attributesFor(type).mInputType)
        assertEquals(type, attributesFor(type, contacts).mInputType)
    }
}
