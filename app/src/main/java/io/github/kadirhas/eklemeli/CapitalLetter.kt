// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import helium314.keyboard.latin.DictionaryFacilitator
import helium314.keyboard.latin.settings.SettingsValues
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import helium314.keyboard.latin.suggestions.SuggestedWords
import java.util.Locale

/**
 * Decides how to write a first letter that the keyboard capitalised by itself, when the
 * enabled languages capitalise it differently: Turkish writes the capital of `i` as `İ`,
 * English and Swedish write `I`. The key only knows the layout's language; the right capital
 * is the one of the word's language.
 */
object CapitalLetter {
    /**
     * True when [keyed], the capital a key gave on a layout for [keyboardLocale], would be
     * another letter in at least one of [locales].
     */
    @JvmStatic
    fun dependsOnLanguage(keyed: Int, keyboardLocale: Locale, locales: List<Locale>): Boolean =
        capitals(keyed, keyboardLocale, locales) != null

    /**
     * The capital to write for a word that started with the capital [keyed] and goes on with
     * [rest].
     *
     * Each language is asked through [isWordIn] whether it has the word, once with a small
     * first letter and once with that language's capital. If all languages that have it write
     * the same capital, that capital wins. Otherwise the capital of [sentenceLocale] is used.
     *
     * @param keyed the capital the key gave
     * @param keyboardLocale the language of the layout, which says what letter the key stands for
     * @param locales all enabled languages
     * @return the capital to write; [keyed] itself when the languages agree anyway
     */
    fun decide(
        keyed: Int,
        rest: String,
        keyboardLocale: Locale,
        locales: List<Locale>,
        sentenceLocale: Locale,
        isWordIn: (locale: Locale, word: String) -> Boolean,
    ): Int {
        val capitals = capitals(keyed, keyboardLocale, locales) ?: return keyed
        val small = small(keyed, keyboardLocale)
        val withEvidence = capitals.filter { (locale, capital) ->
            isWordIn(locale, small + rest) || isWordIn(locale, text(capital) + rest)
        }
        withEvidence.values.distinct().singleOrNull()?.let { return it }
        return capitals[sentenceLocale]
            ?: capitals.entries.firstOrNull { it.key.language == sentenceLocale.language }?.value
            ?: keyed
    }

    /**
     * The word being typed, [typed], with its automatic capital decided again.
     *
     * @param keyed the capital the key gave for the first letter; the word may show another by now
     * @param suggestions the suggestions for [typed] while the word is still being typed: a
     *   language then also counts when the word may still become one of its words. Null for a
     *   finished word, where only whole words count.
     * @return the word to write, or [typed] itself when nothing changes
     */
    @JvmStatic
    fun redecide(
        typed: String,
        keyed: Int,
        settingsValues: SettingsValues,
        facilitator: DictionaryFacilitator,
        suggestions: SuggestedWords?,
    ): String {
        if (typed.isEmpty()) return typed
        val keyboardLocale = settingsValues.mLocale
        val locales = listOf(keyboardLocale) + settingsValues.mSecondaryLocales
        val capitals = capitals(keyed, keyboardLocale, locales) ?: return typed
        val first = typed.codePointAt(0)
        // Only a word that still starts with one of the candidate capitals is ours to change.
        if (first !in capitals.values) return typed
        val rest = typed.substring(Character.charCount(first))
        val packLanguage = SuffixChain.locale?.language
            ?.takeIf { SuffixChain.isActiveFor(locales, settingsValues.mSuffixSuggestionsEnabled) }
        val offered = suggestions?.suggestedWordInfoList.orEmpty().filter { !it.isKindOf(SuggestedWordInfo.KIND_TYPED) }
        val capital = decide(keyed, rest, keyboardLocale, locales, facilitator.currentLocale) { locale, word ->
            facilitator.isValidWord(word, locale)
                || (locale.language == packLanguage
                    && (SuffixChain.isWordOfPack(word) || (suggestions != null && SuffixChain.mayBecomeWordOfPack(word))))
                || offered.any { info ->
                    info.sourceDict.mLocale?.language == locale.language
                        && info.word.lowercase(locale).startsWith(word.lowercase(locale))
                }
        }
        return if (capital == first) typed else text(capital) + rest
    }

    /** The capital each language writes for the key behind [keyed]; null when they all agree. */
    private fun capitals(keyed: Int, keyboardLocale: Locale, locales: List<Locale>): Map<Locale, Int>? {
        if (locales.size < 2 || !Character.isUpperCase(keyed)) return null
        val small = small(keyed, keyboardLocale)
        if (small.codePointCount(0, small.length) != 1) return null
        val capitals = LinkedHashMap<Locale, Int>()
        for (locale in locales) {
            val capital = small.uppercase(locale)
            if (capital.codePointCount(0, capital.length) != 1) return null
            capitals[locale] = capital.codePointAt(0)
        }
        return if (capitals.values.distinct().size > 1) capitals else null
    }

    /** The letter the key stands for: its capital made small again by the layout's rules. */
    private fun small(keyed: Int, keyboardLocale: Locale): String = text(keyed).lowercase(keyboardLocale)

    private fun text(codePoint: Int): String = String(Character.toChars(codePoint))
}
