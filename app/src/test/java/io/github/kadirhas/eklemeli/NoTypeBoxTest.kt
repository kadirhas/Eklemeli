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
 * stays as it was, and so does one whose marks may mean something else or that asks for no suggestions.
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
        for (app in listOf("com.example.app", contacts)) {
            val values = valuesFor(InputType.TYPE_NULL, app)
            assertLeftAlone(values, app)
            assertTrue(values.mInputAttributes.isTypeNull, app)
        }
    }

    @Test fun `a number box and a phone box stay what they are`() {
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
        for (mark in listOf(InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
                InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD)) {
            val values = valuesFor(mark)
            assertTrue(values.mInputAttributes.mIsPasswordField, "$mark")
            assertFalse(values.mSuggestionsEnabled, "$mark")
            assertFalse(values.needsToLookupSuggestions(), "$mark")
            assertTrue(values.mIncognitoModeEnabled, "$mark")
        }
    }

    // the same number marks a web address in a text box, a password in a number box and a date in a date box
    @Test fun `a mark that means a password or a time in another kind of box is left alone`() {
        for (type in listOf(InputType.TYPE_NUMBER_VARIATION_PASSWORD, InputType.TYPE_DATETIME_VARIATION_TIME,
                InputType.TYPE_NUMBER_VARIATION_PASSWORD or InputType.TYPE_TEXT_FLAG_CAP_WORDS)) {
            val values = valuesFor(type)
            assertLeftAlone(values, "$type")
            assertEquals(type, values.mInputAttributes.mInputType)
        }
    }

    @Test fun `a box that asks for no suggestions and names no kind is left alone`() {
        for (type in listOf(InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS,
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)) {
            val values = valuesFor(type)
            assertLeftAlone(values, "$type")
            assertEquals(type, values.mInputAttributes.mInputType)
        }
    }

    @Test fun `a box for a person's name that leaves the kind out gets words and corrections`() {
        val type = InputType.TYPE_TEXT_VARIATION_PERSON_NAME or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        val values = valuesFor(type)
        assertWrittenAsText(values, "a name")
        assertEquals(type or InputType.TYPE_CLASS_TEXT, values.mInputAttributes.mInputType)
    }

    // the app hands the same box over again when it restarts its input: that is no new box
    @Test fun `the same box handed over again is the same box`() {
        fun box(type: Int) = EditorInfo().apply { inputType = type; packageName = "com.example.app" }
        val capitals = InputType.TYPE_TEXT_FLAG_CAP_WORDS
        assertTrue(attributesFor(capitals).isSameInputType(box(capitals)))
        assertFalse(attributesFor(capitals).isSameInputType(box(InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)))
        assertFalse(attributesFor(capitals).isSameInputType(box(InputType.TYPE_CLASS_NUMBER)))
        val text = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        assertTrue(attributesFor(text).isSameInputType(box(text)))
        assertTrue(attributesFor(InputType.TYPE_NULL).isSameInputType(box(InputType.TYPE_NULL)))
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
