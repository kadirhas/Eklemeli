package suffixchain.engine

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CapitalsTest {
    @Test fun capitalsDoNotCount() {
        assertTrue(Capitals.same("Gelir", "gelir"))
        assertTrue(Capitals.same("ÇOK", "çok"))
        assertTrue(Capitals.same("Är", "är"))
        assertFalse(Capitals.same("gelir", "gelin"))
        assertFalse(Capitals.same("gel", "geli"))
    }

    @Test fun theTwoIsAreTwoLetters() {
        assertFalse(Capitals.same("sınır", "sinir"))
        assertFalse(Capitals.same('ı', 'i'))
        assertFalse(Capitals.same('İ', 'ı'))
    }

    @Test fun aCapitalIStandsForEitherSmallLetter() {
        assertTrue(Capitals.same("Işık", "ışık")) // by Turkish rules
        assertTrue(Capitals.same("Is", "is")) // by no language's rules
        assertTrue(Capitals.same("İyi", "iyi"))
    }

    @Test fun beginsAsksForTheStartOnly() {
        assertTrue(Capitals.begins("Kısaca", "kısa"))
        assertTrue(Capitals.begins("kısa", "kısa"))
        assertFalse(Capitals.begins("kısaca", "kisa"))
        assertFalse(Capitals.begins("kı", "kısa"))
        assertTrue(Capitals.begins("gel", ""))
    }
}
