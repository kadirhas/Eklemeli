// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import helium314.keyboard.latin.CapsMode
import helium314.keyboard.latin.InputStyle
import helium314.keyboard.latin.common.StringUtils
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import helium314.keyboard.latin.suggestions.SuggestedWords
import suffixchain.engine.PersonalEngine
import suffixchain.engine.Suggestion
import java.util.Locale

/**
 * Decides what the suggestion bar shows when the suffix engine has something to offer.
 * The lists here are in display order: the first entry goes to the centre slot, the second
 * to the left, the third to the right; later entries are only visible in "more suggestions".
 */
object SuffixBar {
    private const val SLOTS = 3

    /** Below every real next-word guess. */
    private const val FILL_SCORE = 100

    /**
     * Mixes the engine's continuations into HeliBoard's suggestions for the word being typed.
     *
     * @param typed the letters typed so far
     * @param stock HeliBoard's suggestions in display order, without the typed word
     * @param engine continuations from the engine, already capitalised, best first
     * @param stockWillAutoCorrect true when `stock[0]` is about to replace the typed word
     * @param engineLanguagePreferred true when the sentence is in the pack's language
     * @return the list to show; [stock] itself when [engine] is empty
     */
    fun merge(
        typed: String,
        stock: List<SuggestedWordInfo>,
        engine: List<SuggestedWordInfo>,
        stockWillAutoCorrect: Boolean,
        engineLanguagePreferred: Boolean,
    ): List<SuggestedWordInfo> {
        if (engine.isEmpty()) return stock
        val packLanguage = SuffixChain.locale?.language
        // A suggestion from another language says "this could also be a word there" only if it
        // continues the typed letters; a mere spelling correction does not count, and neither
        // does the typed word itself with another capital ("Branch" for "branch").
        val others = stock.filter { info ->
            info.sourceDict.mLocale?.language != packLanguage && info.word.startsWith(typed, ignoreCase = true)
                && !info.word.equals(typed, ignoreCase = true)
        }
        val head = when {
            stockWillAutoCorrect && stock.isNotEmpty() -> listOf(stock[0]) + engine
            others.isEmpty() -> engine.take(SLOTS)
            engineLanguagePreferred -> engine.take(SLOTS - 1) + others.take(1)
            else -> others.take(SLOTS - 1) + engine.take(1)
        }
        return (head + engine + stock).distinctBy { it.word }
    }

    /**
     * The bar right after an automatic space: the word just tapped may still go on, or the
     * next word may start. Two continuations of the word (centre and left) and the best guess
     * for the next word (right).
     */
    fun afterAutomaticSpace(
        continuations: List<SuggestedWordInfo>,
        nextWords: List<SuggestedWordInfo>,
    ): List<SuggestedWordInfo> =
        (continuations.take(SLOTS - 1) + nextWords + continuations.drop(SLOTS - 1)).distinctBy { it.word }

    /**
     * The whole bar after an automatic space behind [form]: [predictions] are HeliBoard's
     * next-word guesses. Returns [predictions] itself when [form] has no continuations.
     */
    @JvmStatic
    fun barAfterAutomaticSpace(form: String, predictions: SuggestedWords): SuggestedWords {
        val continuations = continuations(form, capsModeOf(form))
        if (continuations.isEmpty()) return predictions
        val entries = ArrayList(afterAutomaticSpace(continuations, predictions.suggestedWordInfoList))
        return SuggestedWords(entries, null, null, false, false, false, InputStyle.PREDICTION, predictions.sequenceNumber)
    }

    /** Engine suggestions for [typed] as suggestion entries, written the way the user is typing. */
    fun continuations(typed: String, capsMode: CapsMode): List<SuggestedWordInfo> = answer(typed, capsMode).first

    /** As [continuations], together with where the suggestions come from. */
    fun answer(typed: String, capsMode: CapsMode): Pair<List<SuggestedWordInfo>, PersonalEngine.Source> {
        val locale = SuffixChain.locale ?: return emptyList<SuggestedWordInfo>() to PersonalEngine.Source.NONE
        val answer = SuffixChain.answer(typed)
        return entries(answer.suggestions, capsMode, locale) to answer.source
    }

    private fun entries(suggestions: List<Suggestion>, capsMode: CapsMode, locale: Locale): List<SuggestedWordInfo> =
        suggestions.mapIndexed { rank, suggestion ->
            SuggestedWordInfo(
                capitalize(suggestion.text, capsMode, locale), "",
                // Only the order matters; HeliBoard does not sort again after the merge.
                SuggestedWordInfo.MAX_SCORE - 1 - rank,
                SuggestedWordInfo.KIND_COMPLETION, SuffixChain.SOURCE,
                SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE,
            )
        }

    /**
     * Words for the slots HeliBoard's next-word guesses leave empty before a word is typed:
     * the user's most used words, then the pack's most frequent ones. Returns only the words
     * to add behind [stock]; the word right before the cursor is not offered again.
     */
    fun fill(stock: List<SuggestedWordInfo>, capsMode: CapsMode, previousWord: String?): List<SuggestedWordInfo> {
        val missing = SLOTS - stock.size
        val locale = SuffixChain.locale
        if (missing <= 0 || locale == null) return emptyList()
        val taken = stock.mapTo(HashSet()) { it.word.lowercase(locale) }
        previousWord?.let { taken.add(it.lowercase(locale)) }
        return SuffixChain.fillWords(SLOTS + taken.size).filter { it.lowercase(locale) !in taken }.take(missing).mapIndexed { rank, word ->
            // A word of the pack's language follows the chain rule when tapped; any other word is
            // picked the way HeliBoard picks its own guesses.
            val inPackLanguage = SuffixChain.knows(word)
            SuggestedWordInfo(
                capitalize(word, capsMode, if (inPackLanguage) locale else Locale.ROOT), "",
                FILL_SCORE - rank, SuggestedWordInfo.KIND_PREDICTION,
                if (inPackLanguage) SuffixChain.SOURCE else SuffixChain.FILL_SOURCE,
                SuggestedWordInfo.NOT_AN_INDEX, SuggestedWordInfo.NOT_A_CONFIDENCE,
            )
        }
    }

    /** The caps mode that reproduces how [word] is written: all capitals, first capital, or plain. */
    fun capsModeOf(word: String): CapsMode = when {
        word.length > 1 && word.all { !it.isLetter() || it.isUpperCase() } && word.any(Char::isLetter) -> CapsMode.MANUAL_LOCKED
        word.isNotEmpty() && word[0].isUpperCase() -> CapsMode.MANUAL
        else -> CapsMode.OFF
    }

    private fun capitalize(word: String, capsMode: CapsMode, locale: Locale): String = when (capsMode) {
        CapsMode.MANUAL_LOCKED, CapsMode.AUTO_LOCKED -> word.uppercase(locale)
        CapsMode.MANUAL, CapsMode.AUTO -> StringUtils.capitalizeFirstCodePoint(word, locale)
        CapsMode.OFF -> word
    }
}
