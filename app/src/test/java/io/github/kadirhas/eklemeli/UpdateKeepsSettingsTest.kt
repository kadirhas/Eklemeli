// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import androidx.core.content.edit
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.checkVersionUpgrade
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Eklemeli counts its versions from 1, far below HeliBoard's version codes. An update must not
 * be mistaken for an update from an ancient HeliBoard, whose settings would need converting.
 */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowLocaleManagerCompat::class, ShadowInputMethodManager2::class])
class UpdateKeepsSettingsTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)

    private val turkishWithTwoMore = "tr§KeyboardLayoutSet=MAIN:turkish,SecondaryLocales=en-US:sv,SupportTouchPositionCorrection"
    private val additional = "de§KeyboardLayoutSet=MAIN:qwerty;$turkishWithTwoMore"

    private fun settingsAfterUpdateFrom(versionCode: Int): Map<String, Any?> {
        latinIME.prefs().edit {
            clear()
            putInt(Settings.PREF_VERSION_CODE, versionCode)
            putString(Settings.PREF_ADDITIONAL_SUBTYPES, additional)
            putString(Settings.PREF_ENABLED_SUBTYPES, turkishWithTwoMore)
            putString(Settings.PREF_SELECTED_SUBTYPE, turkishWithTwoMore)
        }
        checkVersionUpgrade(latinIME)
        return latinIME.prefs().all
    }

    @Test fun `an update from an earlier Eklemeli keeps the languages as they are`() {
        val after = settingsAfterUpdateFrom(versionCode = 3)
        assertEquals(additional, after[Settings.PREF_ADDITIONAL_SUBTYPES])
        assertEquals(turkishWithTwoMore, after[Settings.PREF_ENABLED_SUBTYPES])
        assertEquals(turkishWithTwoMore, after[Settings.PREF_SELECTED_SUBTYPE])
        assertEquals(BuildConfig.VERSION_CODE, after[Settings.PREF_VERSION_CODE])
    }

    @Test fun `settings in the format of the HeliBoard this fork is based on are kept too`() {
        val after = settingsAfterUpdateFrom(versionCode = 4301)
        assertEquals(additional, after[Settings.PREF_ADDITIONAL_SUBTYPES])
        assertEquals(turkishWithTwoMore, after[Settings.PREF_SELECTED_SUBTYPE])
    }
}
