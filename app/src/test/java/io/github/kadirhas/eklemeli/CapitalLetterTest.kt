// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

class CapitalLetterTest {
    private val tr = Locale.forLanguageTag("tr")
    private val en = Locale.forLanguageTag("en-US")
    private val sv = Locale.forLanguageTag("sv")

    private val words = mapOf(
        "tr" to setOf("iyi", "in", "it", "İstanbul", "ılık"),
        "en" to setOf("I", "if", "in", "it", "is", "Istanbul"),
        "sv" to setOf("i", "in", "inte"),
    )

    /** The word as the keyboard should write it; [typed] carries the capital the key gave. */
    private fun decide(typed: String, layout: Locale, languages: List<Locale>, sentence: Locale): String {
        val capital = CapitalLetter.decide(typed.codePointAt(0), typed.substring(1), layout, languages, sentence) { locale, word ->
            words[locale.language]?.contains(word) == true
        }
        return String(Character.toChars(capital)) + typed.substring(1)
    }

    @Test fun `a word only Turkish knows keeps the dotted capital`() {
        assertEquals("İyi", decide("İyi", tr, listOf(tr, en), en))
    }

    @Test fun `a word only English knows gets the English capital on a Turkish layout`() {
        assertEquals("If", decide("İf", tr, listOf(tr, en), tr))
        assertEquals("Is", decide("İs", tr, listOf(tr, en), tr))
    }

    @Test fun `a word both languages know follows the sentence`() {
        assertEquals("İn", decide("İn", tr, listOf(tr, en), tr))
        assertEquals("In", decide("İn", tr, listOf(tr, en), en))
    }

    @Test fun `a word no language knows follows the sentence`() {
        assertEquals("İbo", decide("İbo", tr, listOf(tr, en), tr))
        assertEquals("Ibo", decide("İbo", tr, listOf(tr, en), en))
    }

    @Test fun `a word known only with its capital counts`() {
        assertEquals("I", decide("İ", tr, listOf(tr, en), tr))
        assertEquals("Istanbul", decide("İstanbul", tr, listOf(tr, en), en))
        assertEquals("İstanbul", decide("İstanbul", tr, listOf(tr, en), tr))
    }

    @Test fun `the dotless key is never touched`() {
        assertEquals("Ilık", decide("Ilık", tr, listOf(tr, en), en))
        assertEquals("If", decide("If", tr, listOf(tr, en), tr)) // typed with the ı key: the user's letter
    }

    @Test fun `other letters are never touched`() {
        assertEquals("At", decide("At", tr, listOf(tr, en), en))
        assertEquals("Şu", decide("Şu", tr, listOf(tr, en), en))
    }

    @Test fun `Turkish word on an English layout gets the dotted capital`() {
        assertEquals("İyi", decide("Iyi", en, listOf(en, tr), en))
        assertEquals("If", decide("If", en, listOf(en, tr), tr))
        assertEquals("İn", decide("In", en, listOf(en, tr), tr))
    }

    @Test fun `one language, or languages that agree, change nothing`() {
        assertEquals("İf", decide("İf", tr, listOf(tr), tr))
        assertEquals("Iyi", decide("Iyi", en, listOf(en, sv), sv))
    }

    @Test fun `languages that agree on the capital do not need the sentence`() {
        // English and Swedish both know "in" and both write I; Turkish knows it too, so the sentence decides
        assertEquals("In", decide("İn", tr, listOf(tr, en, sv), sv))
        // only Swedish knows "inte"
        assertEquals("Inte", decide("İnte", tr, listOf(tr, en, sv), tr))
    }

    @Test fun `a sentence language given without its region still matches`() {
        assertEquals("In", decide("İn", tr, listOf(tr, en), Locale.ENGLISH))
    }

    @Test fun `a small letter is left alone`() {
        assertEquals("if", decide("if", tr, listOf(tr, en), en))
    }

    @Test fun `dependsOnLanguage is true only for a capital the languages write differently`() {
        assertEquals(true, CapitalLetter.dependsOnLanguage('İ'.code, tr, listOf(tr, en)))
        assertEquals(false, CapitalLetter.dependsOnLanguage('I'.code, tr, listOf(tr, en)))
        assertEquals(true, CapitalLetter.dependsOnLanguage('I'.code, en, listOf(en, tr)))
        assertEquals(false, CapitalLetter.dependsOnLanguage('A'.code, tr, listOf(tr, en)))
        assertEquals(false, CapitalLetter.dependsOnLanguage('İ'.code, tr, listOf(tr)))
        assertEquals(false, CapitalLetter.dependsOnLanguage('i'.code, tr, listOf(tr, en)))
    }
}
