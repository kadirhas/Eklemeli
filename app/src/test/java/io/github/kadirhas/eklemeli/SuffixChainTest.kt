// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
class SuffixChainTest {
    private val turkish = Locale.forLanguageTag("tr")

    @AfterTest
    fun tearDown() = SuffixChain.setEngineForTest(null)

    @Test
    fun answersFromTheEngineOnceThereIsOne() {
        SuffixChain.setEngineForTest(TestPack.engine())
        assertEquals(listOf("yaptı", "yapacak", "yaptım"), SuffixChain.suggest("yap").take(3).map { it.text })
        assertEquals(turkish, SuffixChain.locale)
    }

    @Test
    fun theSpaceIsAutomaticWhenTheWordEndsThereAtLeastHalfTheTime() {
        SuffixChain.setEngineForTest(TestPack.engine())
        assertTrue(SuffixChain.endsWordAfter("yapacak"))   // 300 of 500
        assertTrue(SuffixChain.endsWordAfter("geliyorum")) // nothing is built on it
        assertFalse(SuffixChain.endsWordAfter("geliyor"))  // 100 of 500
        assertFalse(SuffixChain.endsWordAfter("yap"))      // 1000 of 2500
        assertFalse(SuffixChain.endsWordAfter("zzz"))      // unknown
    }

    @Test
    fun withoutAnEngineEverythingIsEmpty() {
        SuffixChain.setEngineForTest(null)
        assertTrue(SuffixChain.suggest("yap").isEmpty())
        assertFalse(SuffixChain.endsWordAfter("yapacak"))
        assertFalse(SuffixChain.isActiveFor(listOf(turkish), enabledBySetting = true))
        assertNull(SuffixChain.locale)
    }

    @Test
    fun isActiveOnlyForItsLanguageAndWhenSwitchedOn() {
        SuffixChain.setEngineForTest(TestPack.engine())
        assertTrue(SuffixChain.isActiveFor(listOf(turkish), enabledBySetting = true))
        assertTrue(SuffixChain.isActiveFor(listOf(Locale.ENGLISH, Locale.forLanguageTag("tr-TR")), enabledBySetting = true))
        assertFalse(SuffixChain.isActiveFor(listOf(Locale.ENGLISH, Locale.forLanguageTag("sv")), enabledBySetting = true))
        assertFalse(SuffixChain.isActiveFor(listOf(turkish), enabledBySetting = false))
    }

    @Test
    fun aMissingPackIsNotAnError() {
        SuffixChain.setEngineForTest(null)
        SuffixChain.loadFrom(RuntimeEnvironment.getApplication(), "no-such-directory")
        assertTrue(SuffixChain.suggest("yap").isEmpty())
    }
}
