// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import helium314.keyboard.latin.NgramContext
import helium314.keyboard.latin.common.ComposedData
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.settings.SettingsValuesForSuggestion
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import suffixchain.engine.EngineOptions
import suffixchain.engine.LanguagePack
import suffixchain.engine.PackEntry
import suffixchain.engine.SuffixEngine

/**
 * A hand-made Turkish pack for tests. End shares, which decide the automatic space:
 * yap 0.40, gel 0.09, geliyor 0.20, iste 0.33 stay open; yapacak 0.60, yaptı 0.53, kitap 0.71 and every
 * form with nothing built on it (yapar, yaptım, geliyorum, kitabı ...) get the space.
 */
object TestPack {
    private val entries = listOf(
        entry("yap", "yap", 1000),
        entry("yap|Fut", "yapacak", 300),
        entry("yap|Fut|A3pl", "yapacaklar", 80),
        entry("yap|Fut|A1sg", "yapacağım", 120),
        entry("yap|Aor", "yapar", 250),
        entry("yap|Past", "yaptı", 400),
        entry("yap|Past|A1sg", "yaptım", 350),
        entry("kitap", "kitap", 500),
        entry("kitap|Acc", "kitabı", 200),
        entry("ışık", "ışık", 60),
        entry("ışık|Acc", "ışığı", 20),
        entry("gel", "gel", 50),
        entry("gel|Prog", "geliyor", 100),
        entry("gel|Prog|A1sg", "geliyorum", 400),
        entry("iyi", "iyi", 300),
        entry("iyi|A1sg", "iyiyim", 50),
        entry("in", "in", 200),
        entry("iste", "iste", 100),
        entry("iste|Prog", "istiyor", 200),
    )

    fun engine(): SuffixEngine = SuffixEngine(LanguagePack.of("tr", entries), EngineOptions(slots = 6))

    private fun entry(key: String, surface: String, count: Long): PackEntry {
        val parts = key.split('|')
        return PackEntry(parts[0], parts.drop(1), surface, count)
    }
}

/** A dictionary for tests that only says which language its suggestions belong to. */
class LanguageOnly(locale: java.util.Locale) : Dictionary("test", locale) {
    override fun getSuggestions(
        composedData: ComposedData, ngramContext: NgramContext, proximityInfoHandle: Long,
        settingsValuesForSuggestion: SettingsValuesForSuggestion, sessionId: Int, weightForLocale: Float,
        inOutWeightOfLangModelVsSpatialModel: FloatArray,
    ): ArrayList<SuggestedWordInfo>? = null

    override fun isInDictionary(word: String) = false
}
