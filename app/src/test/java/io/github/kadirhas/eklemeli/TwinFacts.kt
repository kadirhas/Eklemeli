// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import helium314.keyboard.latin.DictionaryFacilitator
import helium314.keyboard.latin.dictionary.Dictionary
import org.mockito.Mockito
import suffixchain.engine.NextWords
import suffixchain.engine.SentenceLanguage
import suffixchain.engine.TwinOrder
import java.util.Locale

/**
 * Made-up lists and a made-up table for the tests of Swedish `å` and `ä` typed as a plain `a`
 * (design 7.31): Swedish is the keyboard's first language and the pack's language is added.
 */
internal object TwinFacts {
    val swedish: Locale = Locale.forLanguageTag("sv")
    val turkish: Locale = Locale.forLanguageTag("tr")

    /** Language and word, with the count of that language's main list. `han` is a common word of both. */
    val counts = mapOf(
        "sv jag" to 200, "sv det" to 210, "sv han" to 190, "sv vi" to 180,
        "sv ar" to 105, "sv är" to 205, "sv år" to 182, "sv har" to 194, "sv här" to 158, "sv hår" to 128,
        "sv sa" to 130, "sv så" to 178, "sv sak" to 120, "sv saker" to 125, "sv där" to 170, "sv Åsa" to 90, "sv Asa" to 20,
        "tr han" to 180, "tr dar" to 100, "tr da" to 220, "tr var" to 230, "tr sana" to 200, "sv då" to 190, "sv vår" to 160,
        // design 7.34: spellings of letters that are a word nowhere, with the counts of the shipped list
        "sv åter" to 146, "sv äter" to 132, "sv förlåt" to 77, "sv förlät" to 79, "sv hjälpa" to 150, "sv kom" to 170, "tr bugün" to 210,
        // made up: letters that the pack's engine fixes as a typo, with two marked spellings in the Swedish list
        "sv yåoacak" to 50, "sv yäoacak" to 40,
    )

    /** The order list of design 7.34: text has `äter` and `förlåt` more often, whatever the counts above say. */
    fun order(): TwinOrder = TwinOrder.read(sequenceOf("ater\täter\tåter", "förlat\tförlåt\tförlät"))

    /** `jag är`, `jag har`, `det här`, `han är`, `vi så`: `är` and `år` are both in the table behind `två`; `kom åter` for 7.34. */
    fun table(): NextWords = TestPack.nextWords(
        "sv",
        Triple("jag", "är", 900L), Triple("jag", "har", 800L), Triple("jag", "här", 20L), Triple("det", "här", 700L), Triple("det", "har", 300L),
        Triple("han", "är", 600L), Triple("två", "år", 500L), Triple("två", "är", 40L), Triple("vi", "så", 50L),
        Triple("kom", "åter", 300L),
    )

    /**
     * Dictionaries of a Swedish keyboard with the pack's language added, in a sentence read as
     * [sentence]; with another [main] language Swedish is not among the keyboard's languages.
     */
    fun dictionaries(sentence: Locale, main: Locale = swedish): DictionaryFacilitator {
        fun count(word: Any?, locale: Any?) = counts["${(locale as Locale).language} $word"] ?: Dictionary.NOT_A_PROBABILITY
        val mock = Mockito.mock(DictionaryFacilitator::class.java)
        Mockito.`when`(mock.mainLocale).thenReturn(main)
        Mockito.`when`(mock.currentLocale).thenReturn(sentence)
        Mockito.`when`(mock.mainDictionaryFrequency(Mockito.anyString(), Mockito.any(Locale::class.java))).thenAnswer { count(it.arguments[0], it.arguments[1]) }
        Mockito.`when`(mock.languageCount(Mockito.anyString(), Mockito.any(Locale::class.java))).thenAnswer { count(it.arguments[0], it.arguments[1]) }
        Mockito.`when`(mock.isValidWord(Mockito.anyString(), Mockito.any(Locale::class.java))).thenAnswer { count(it.arguments[0], it.arguments[1]) >= 0 }
        Mockito.`when`(mock.languagesWhereCommon(Mockito.anyString())).thenAnswer {
            val found = mapOf("sv" to count(it.arguments[0], swedish), "tr" to count(it.arguments[0], turkish))
            SentenceLanguage.commonIn(found).mapTo(HashSet()) { tag -> if (tag == "sv") swedish else turkish }
        }
        return mock
    }

    /** The Turkish keys with keys for [more] letters in a fourth row. */
    fun keysWith(more: String): List<LetterKey> = TurkishKeys.keys + more.mapIndexed { n, letter -> LetterKey(letter.code, 45 + 90 * n, TurkishKeys.rowY[2] + 165) }
}
