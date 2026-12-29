// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import helium314.keyboard.latin.DictionaryFacilitator
import helium314.keyboard.latin.dictionary.Dictionary
import org.mockito.Mockito
import suffixchain.engine.SentenceLanguage
import java.util.Locale

/**
 * For the tests of the two words before (design 7.33) that go through HeliBoard's own code: word
 * lists that count the words of [TestPack.turkishNextWords] and [TestPack.englishNextWords], the
 * second level's included.
 */
object PhraseFacts {
    private val turkish: Locale = Locale.forLanguageTag("tr")

    val counts = mapOf("tr güzel" to 120, "tr geldim" to 90, "tr bu" to 200, "en good" to 150, "en I" to 220, "en in" to 210, "en the" to 250) +
        TestPack.phraseWords

    /** Dictionaries of a keyboard with English first and the pack's language added, in a sentence read as [sentence]. */
    fun dictionaries(sentence: Locale): DictionaryFacilitator {
        fun count(word: Any?, locale: Any?) = counts["${(locale as Locale).language} $word"] ?: Dictionary.NOT_A_PROBABILITY
        val mock = Mockito.mock(DictionaryFacilitator::class.java)
        Mockito.`when`(mock.mainLocale).thenReturn(Locale.ENGLISH)
        Mockito.`when`(mock.currentLocale).thenReturn(sentence)
        Mockito.`when`(mock.mainDictionaryFrequency(Mockito.anyString(), Mockito.any(Locale::class.java))).thenAnswer { count(it.arguments[0], it.arguments[1]) }
        Mockito.`when`(mock.languageCount(Mockito.anyString(), Mockito.any(Locale::class.java))).thenAnswer { count(it.arguments[0], it.arguments[1]) }
        Mockito.`when`(mock.isValidWord(Mockito.anyString(), Mockito.any(Locale::class.java))).thenAnswer { count(it.arguments[0], it.arguments[1]) >= 0 }
        Mockito.`when`(mock.languagesWhereCommon(Mockito.anyString())).thenAnswer {
            val found = mapOf("en" to count(it.arguments[0], Locale.ENGLISH), "tr" to count(it.arguments[0], turkish))
            SentenceLanguage.commonIn(found).mapTo(HashSet()) { tag -> if (tag == "en") Locale.ENGLISH else turkish }
        }
        return mock
    }
}
