package suffixchain.cli

import java.util.Locale

/**
 * The words a table of word pairs never offers (design 7.21: "a word HeliBoard holds back as
 * offensive"). The keyboard's dictionary marks such words one by one; the bar would show them
 * unasked, so they are left out when the table is made, whatever the setting says on the phone.
 */
object HeldBack {
    /**
     * @param language whose rules make small letters
     * @param heldBack the words the dictionaries of [language] hold back, as they spell them
     * @param inDictionary every word of those dictionaries, as they spell them
     * @param stemsOf for a language with a pack: the bare words a form is built on
     *     (`CompiledPack.stemsOf`). A form built on a held-back word is held back too (the
     *     dictionary has the bare word, a text has it with its suffixes), unless the dictionary
     *     has that form as a word of its own and does not hold it back
     * @param nextWords the words a table could offer, in small letters
     * @return the held-back words in small letters, and the held-back forms among [nextWords]
     */
    fun of(language: String, heldBack: Set<String>, inDictionary: Set<String>, stemsOf: ((String) -> List<String>)?, nextWords: Set<String>): Set<String> {
        val locale = Locale.forLanguageTag(language)
        val held = heldBack.mapTo(HashSet()) { it.lowercase(locale) }
        if (stemsOf == null) return held
        val harmless = inDictionary.mapTo(HashSet()) { it.lowercase(locale) } - held
        val forms = nextWords.filter { word ->
            word !in held && word !in harmless && stemsOf(word).any { it.lowercase(locale) in held }
        }
        return held + forms
    }
}
