// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import suffixchain.engine.SentenceLanguage
import java.util.Locale

/**
 * The sentence's language for a keyboard with several languages (design 7.22): the engine's
 * [SentenceLanguage] with the keyboard's locales for keys. It asks every language how common a
 * written word is, in the spellings the word may have there, and leaves the rule to the engine.
 *
 * @param locales the languages of the keyboard in its order, at least one
 * @param count how common a word, spelled exactly so, is in a language: 0 to 255, below 0 where
 *     the language lacks it
 * @param stored the text an earlier reading gave to [save]; one that cannot be used is dropped
 * @param save takes the numbers of every app as a text, to be kept on the phone
 */
class LanguageReading(
    locales: List<Locale>,
    private val count: (String, Locale) -> Int,
    stored: String? = null,
    private val save: (String) -> Unit = {},
) {
    val locales: List<Locale> = locales.distinctBy { it.toLanguageTag() }
    private val keys = this.locales.map { it.toLanguageTag() }
    private val language = SentenceLanguage(keys, stored = stored)
    /** The open text box asks for no learning. */
    private var incognito = false
    /** The text last given to [save], or the one this reading started from. */
    private var saved: String? = stored

    /** The language the sentence is in now. */
    val locale: Locale get() = locales[keys.indexOf(language.language).coerceAtLeast(0)]

    /** The number of [locale], 0 to [SentenceLanguage.LIMIT]; 0 for a language the keyboard does not have. */
    fun number(locale: Locale): Int = language.number(locale.toLanguageTag())

    /** A word was written. [startsSentence]: it is the first word of a sentence. */
    fun written(word: String, startsSentence: Boolean) = language.written(counts(word), startsSentence)

    /** A word was written that says nothing of the language (a contact's name): only the start of a sentence counts. */
    fun writtenWithoutLanguage(startsSentence: Boolean) = language.written(emptyMap(), startsSentence)

    /**
     * A text box of [app] opened; null for an app without a name. [incognito]: the box asks for
     * no learning, so nothing written in it is kept: its app keeps the numbers it had before.
     * The reading still follows the typing there, from one such box to the next too; the first
     * box of the app that is kept again starts from what the app had stored.
     * The numbers are handed to [save] here, and at [store]; a written word saves nothing by itself.
     */
    @Synchronized
    fun enter(app: String?, incognito: Boolean) {
        language.enter(app, keep = !this.incognito, nextKeeps = !incognito)
        this.incognito = incognito
        store()
    }

    /** Hands the numbers of every app to [save], if they changed since the last time. */
    @Synchronized
    fun store() {
        val text = language.stored(current = !incognito)
        if (text == saved) return
        saved = text
        save(text)
    }

    /**
     * No app is remembered, and what was typed in the open box up to now will not be; the open
     * numbers stay. The stored text is the caller's to remove: nothing is handed to [save] until
     * there is something to keep again.
     */
    @Synchronized
    fun forget() {
        language.forget()
        saved = language.stored(current = false)
    }

    /** The languages in which [word] is within 30 points of its highest count; none if no language has it. */
    fun commonIn(word: String): Set<Locale> = SentenceLanguage.commonIn(counts(word)).mapTo(LinkedHashSet()) { locales[keys.indexOf(it)] }

    /** For each language the highest count among the word as written, in small letters by its rules, and with a first capital. */
    private fun counts(word: String): Map<String, Int> {
        val found = HashMap<String, Int>()
        locales.forEachIndexed { at, locale -> found[keys[at]] = spellings(word, locale).maxOf { count(it, locale) } }
        return found
    }

    companion object {
        /** The word as written, in small letters by the language's rules, and with a first capital. */
        fun spellings(word: String, locale: Locale): Set<String> {
            val small = word.lowercase(locale)
            return linkedSetOf(word, small, small.replaceFirstChar { it.titlecase(locale) })
        }
    }
}
