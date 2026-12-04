// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import android.text.InputType
import android.view.inputmethod.EditorInfo
import helium314.keyboard.ShadowInputMethodManager2
import helium314.keyboard.ShadowLocaleManagerCompat
import helium314.keyboard.latin.LatinIME
import helium314.keyboard.latin.SingleDictionaryFacilitator
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.utils.GestureDataGatheringSettings
import helium314.keyboard.latin.utils.GestureDataGatheringSettings.filterBackgroundGatheringToolbarKeys
import helium314.keyboard.latin.utils.JniUtils
import helium314.keyboard.latin.utils.dictTestImeOption
import helium314.keyboard.latin.utils.gestureDataActiveFacilitator
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.latin.utils.setUseBackgroundGathering
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * HeliBoard's swipe-typing study is switched off in Eklemeli. Every test sets up what would
 * make the study run in HeliBoard (the swipe library is there, the study's switch is on), so
 * that only Eklemeli's constant holds it back.
 */
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [ShadowLocaleManagerCompat::class, ShadowInputMethodManager2::class])
class StudyIsOffTest {
    private val latinIME = Robolectric.setupService(LatinIME::class.java)

    @BeforeTest
    fun everythingTheStudyNeeds() {
        JniUtils.sHaveGestureLib = true
        GestureDataGatheringSettings.setBackgroundGatheringEnabled(latinIME.prefs(), true)
        GestureDataGatheringSettings.setAppIncludeByDefault(latinIME, true)
    }

    @AfterTest
    fun tearDown() {
        JniUtils.sHaveGestureLib = false
        gestureDataActiveFacilitator = null
    }

    @Test fun `the study never records`() {
        val textField = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT
            packageName = "com.example.chat"
        }
        assertFalse(setUseBackgroundGathering(latinIME, textField))
    }

    @Test fun `the study's test field is an ordinary field`() {
        gestureDataActiveFacilitator = SingleDictionaryFacilitator(Dictionary.PhonyDictionary("main"))
        val studyField = EditorInfo().apply { privateImeOptions = dictTestImeOption }
        assertFalse(GestureDataGatheringSettings.isInActiveGatheringMode(studyField))
    }

    @Test fun `the study's toolbar key is never offered`() {
        assertEquals("", "BACKGROUND_GATHERING:true".filterBackgroundGatheringToolbarKeys(latinIME.prefs()))
    }
}
