// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import androidx.core.content.edit
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.common.LocaleUtils.constructLocale
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.getSecondaryLocales
import helium314.keyboard.latin.utils.locale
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
 * The languages asked for at first start (draft of design 7.24): what the page offers and ticks,
 * and the keyboards the ticks become. One keyboard with the Turkish letters and the other
 * languages added to it, so that nobody has to find "multilingual typing" in the settings.
 */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowLocaleManagerCompat::class, ShadowInputMethodManager2::class])
class FirstLanguagesTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java).also { it.prefs().edit { clear() } }
    private fun locales(vararg tags: String) = tags.map { it.constructLocale() }
    private fun tags(locales: List<Locale>) = locales.map { it.toLanguageTag() }

    @Test fun `Turkish is offered first, then the phone's languages, then the others`() {
        val offered = tags(FirstLanguages.offered(latinIME, locales("sv-SE", "en-US")))
        assertEquals(listOf("tr", "sv", "en-US"), offered.take(3))
        assertTrue(offered.containsAll(listOf("de", "fr", "ru", "en-GB")), "$offered")
        assertEquals(offered.size, offered.toSet().size)
    }

    @Test fun `only languages with a word list in the app are offered`() {
        val offered = tags(FirstLanguages.offered(latinIME, locales("fi")))
        assertFalse("fi" in offered, "$offered")
        assertEquals("tr", offered[0])
    }

    @Test fun `Turkish and the phone's languages are ticked`() {
        fun ticked(vararg phone: String) = tags(FirstLanguages.tickedAtStart(FirstLanguages.offered(latinIME, locales(*phone)), locales(*phone)))
        assertEquals(listOf("tr"), ticked("tr-TR"))
        assertEquals(listOf("tr", "en-GB"), ticked("en-GB"))
        assertEquals(listOf("tr", "sv", "en-US"), ticked("sv-SE", "en-US"))
        // a phone language without a word list ticks nothing of its own
        assertEquals(listOf("tr"), ticked("fi-FI"))
        // English of a country without its own list is the same English on every phone
        assertEquals(listOf("tr", "en-GB"), ticked("en-SE"))
        assertEquals(listOf("tr", "en-GB"), ticked("en-AU"))
        assertEquals(listOf("tr", "pt-BR"), ticked("pt-AO"))
    }

    @Test fun `the ticked languages become one Turkish keyboard with the others added`() {
        val keyboards = FirstLanguages.keyboards(locales("tr", "en-US", "sv"))
        assertEquals(
            listOf("tr§KeyboardLayoutSet=MAIN:turkish,SecondaryLocales=en-US:sv,SupportTouchPositionCorrection"),
            keyboards.map { it.toPref() },
        )
    }

    @Test fun `Turkish alone is the Turkish keyboard as it ships`() {
        val keyboards = FirstLanguages.keyboards(locales("tr"))
        assertEquals(1, keyboards.size)
        assertTrue(keyboards[0].isSameAsDefault(), keyboards[0].toPref())
    }

    @Test fun `a language with other letters gets a keyboard of its own`() {
        val keyboards = FirstLanguages.keyboards(locales("tr", "ru", "en-US"))
        assertEquals(listOf("tr", "ru"), keyboards.map { it.locale.toLanguageTag() })
        assertEquals(locales("en-US"), getSecondaryLocales(keyboards[0].extraValues))
        assertEquals(emptyList(), getSecondaryLocales(keyboards[1].extraValues))
    }

    @Test fun `without Turkish the first ticked language has the keyboard and the others are added`() {
        val keyboards = FirstLanguages.keyboards(locales("en-US", "de"))
        assertEquals(listOf("en-US"), keyboards.map { it.locale.toLanguageTag() })
        assertEquals(locales("de"), getSecondaryLocales(keyboards[0].extraValues))
    }

    @Test fun `saving makes that keyboard the only one, and the selected one`() {
        FirstLanguages.save(latinIME, locales("tr", "en-US", "sv"))
        val enabled = SubtypeSettings.getEnabledSubtypes()
        assertEquals(listOf("tr"), enabled.map { it.locale().toLanguageTag() })
        assertEquals(locales("en-US", "sv"), getSecondaryLocales(enabled[0].extraValue))
        assertEquals(enabled[0], SubtypeSettings.getSelectedSubtype(latinIME.prefs()))
        // the layouts HeliBoard ships as "additional" are still there
        val additional = latinIME.prefs().getString(Settings.PREF_ADDITIONAL_SUBTYPES, "")!!
        Defaults.PREF_ADDITIONAL_SUBTYPES.split(";").filter { it.isNotEmpty() }.forEach { assertTrue(it in additional, "$it in $additional") }
    }

    @Test fun `saving Turkish alone leaves a Turkish keyboard on a phone in English`() {
        FirstLanguages.save(latinIME, locales("tr"))
        assertEquals(listOf("tr"), SubtypeSettings.getEnabledSubtypes().map { it.locale().toLanguageTag() })
    }

    @Test fun `the question is owed once, and only where nobody chose languages`() {
        assertTrue(FirstLanguages.isOwed(latinIME.prefs()))
        FirstLanguages.save(latinIME, locales("tr", "en-US"))
        assertFalse(FirstLanguages.isOwed(latinIME.prefs()))
    }

    @Test fun `a keyboard whose languages were chosen in the settings is not asked`() {
        latinIME.prefs().edit { putString(Settings.PREF_ENABLED_SUBTYPES, "en-US§KeyboardLayoutSet=MAIN:qwerty,SupportTouchPositionCorrection") }
        assertFalse(FirstLanguages.isOwed(latinIME.prefs()))
    }
}
