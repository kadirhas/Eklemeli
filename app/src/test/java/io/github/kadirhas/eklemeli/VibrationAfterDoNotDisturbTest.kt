// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Vibrator
import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.core.content.edit
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowInputMethodService
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.event.HapticEvent
import helium314.keyboard.latin.AudioAndHapticFeedbackManager
import helium314.keyboard.latin.InputAttributes
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.ShadowFacilitator2
import helium314.keyboard.latin.ShadowKeyboardSwitcher
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.prefs
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.Locale
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Key vibration is held back while the phone is in do-not-disturb mode. The keyboard has to notice
 * when that mode begins and ends, also on a phone that changes it without changing the ring mode:
 * there the keyboard used to go on believing the mode was on, and the keys stayed dead until the
 * keyboard was restarted.
 */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [
    ShadowLocaleManagerCompat::class,
    ShadowInputMethodManager2::class,
    ShadowInputMethodService::class,
    ShadowKeyboardSwitcher::class,
    ShadowFacilitator2::class,
])
class VibrationAfterDoNotDisturbTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)
    private val vibrator = latinIME.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    private val field = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT; packageName = "com.example.app" }

    @BeforeTest fun `key vibration is switched on`() {
        latinIME.prefs().edit {
            clear()
            putBoolean(Settings.PREF_VIBRATE_ON, true)
            putInt(Settings.PREF_VIBRATION_DURATION_SETTINGS, 20)
        }
        Settings.getInstance().loadSettings(latinIME, Locale.forLanguageTag("tr"), InputAttributes(field, false, latinIME.packageName))
        AudioAndHapticFeedbackManager.getInstance().onSettingsChanged(Settings.getValues())
    }

    /** what the phone itself keeps: 0 is off, anything else is one of the do-not-disturb modes */
    private fun phoneDoNotDisturb(on: Boolean) {
        android.provider.Settings.Global.putInt(latinIME.contentResolver, "zen_mode", if (on) 1 else 0)
    }

    private fun phoneAnnounces(action: String) {
        latinIME.sendBroadcast(Intent(action))
        ShadowLooper.idleMainLooper()
    }

    private fun aKeyPressVibrates(): Boolean {
        vibrator.cancel()
        AudioAndHapticFeedbackManager.getInstance().performHapticFeedback(null, HapticEvent.KEY_PRESS)
        return shadowOf(vibrator).isVibrating
    }

    /** the way the keyboard always noticed it: the ring mode changes together with do-not-disturb */
    private fun doNotDisturbBeginsWithARingModeChange() {
        phoneDoNotDisturb(true)
        phoneAnnounces(AudioManager.RINGER_MODE_CHANGED_ACTION)
        assertFalse(aKeyPressVibrates())
    }

    @Test fun `keys vibrate again when do-not-disturb ends without a ring mode change`() {
        doNotDisturbBeginsWithARingModeChange()
        phoneDoNotDisturb(false)
        phoneAnnounces(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
        assertTrue(aKeyPressVibrates())
    }

    @Test fun `keys stop vibrating when do-not-disturb begins without a ring mode change`() {
        phoneDoNotDisturb(false)
        phoneAnnounces(AudioManager.RINGER_MODE_CHANGED_ACTION)
        assertTrue(aKeyPressVibrates())
        phoneDoNotDisturb(true)
        phoneAnnounces(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
        assertFalse(aKeyPressVibrates())
    }

    @Test fun `keys vibrate again in the next field when the end of do-not-disturb was never announced`() {
        doNotDisturbBeginsWithARingModeChange()
        phoneDoNotDisturb(false)
        assertFalse(aKeyPressVibrates()) // nothing told the keyboard yet
        latinIME.onStartInput(field, false)
        latinIME.onStartInputView(field, false)
        assertTrue(aKeyPressVibrates())
    }

    @Test fun `keys stop vibrating in the next field when the start of do-not-disturb was never announced`() {
        phoneDoNotDisturb(false)
        phoneAnnounces(AudioManager.RINGER_MODE_CHANGED_ACTION)
        phoneDoNotDisturb(true)
        latinIME.onStartInput(field, false)
        latinIME.onStartInputView(field, false)
        assertFalse(aKeyPressVibrates())
    }
}
