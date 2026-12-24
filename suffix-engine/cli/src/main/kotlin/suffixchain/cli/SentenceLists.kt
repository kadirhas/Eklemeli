package suffixchain.cli

import suffixchain.engine.PersonalEngine
import suffixchain.engine.SentenceLanguage
import suffixchain.engine.SuffixEngine
import java.io.File
import java.util.IdentityHashMap
import java.util.Locale

/**
 * Design 7.26 on the bench: for a word of a recording, whether the word lists of the language
 * its sentence was read as have a spelling. The language is the one the file recorded for the
 * word (since 0.16.0); for an older file it is the reading of design 7.22 run over the file's
 * written words, from the start of the file.
 */
class SentenceLists(
    private val lists: Map<String, Map<String, Int>>, private val languages: List<String?>, private val words: List<WrittenWord>,
    private val packLanguage: String? = null, private val packKnows: (String) -> Boolean = { false },
) {
    private var tied: IdentityHashMap<Case, Int>? = null

    /** How many of [cases] have a word line, and how many of them a language. */
    fun tiedOf(cases: List<Case>): Pair<Int, Int> {
        val ties = ties(cases)
        val whole = cases.filter { it.sort == Sort.WHOLE }
        return whole.count { it in ties } to whole.count { case -> ties[case]?.let { languages[it] } != null }
    }

    private fun ties(cases: List<Case>): IdentityHashMap<Case, Int> = tied ?: tie(cases, words).also { tied = it }

    /** Null where the word has no word line the bench could tie it to, or its language has no list here. */
    fun has(cases: List<Case>, case: Case, word: String): Boolean? {
        val at = ties(cases)[case] ?: return null
        val list = lists[languages[at] ?: return null] ?: return null
        return word in list
    }

    /**
     * Design 7.27: how common [word], in small letters, is in the list of the language the
     * sentence of [case] was read as, 0 to 255; below 0 if it is no word there. A word the pack
     * knows and its language's list does not count is a word, counted 0. Null as for [has].
     */
    fun count(cases: List<Case>, case: Case, word: String): Int? {
        val at = ties(cases)[case] ?: return null
        val language = languages[at] ?: return null
        val list = lists[language] ?: return null
        return list[word] ?: if (language == packLanguage && packKnows(word)) 0 else -1
    }

    companion object {
        /**
         * Ties each whole word of [cases] to its `word` line: in each session, in the file's
         * order, the next line with the case's typed letters and the word the phone wrote.
         */
        fun tie(cases: List<Case>, words: List<WrittenWord>): IdentityHashMap<Case, Int> {
            val ties = IdentityHashMap<Case, Int>()
            val next = HashMap<Int, Int>()
            val bySession = words.indices.groupBy { words[it].stay }
            for (case in cases) {
                if (case.sort != Sort.WHOLE) continue
                val lines = bySession[case.session] ?: continue
                var at = next[case.session] ?: 0
                while (at < lines.size && !(words[lines[at]].typed == case.typed && words[lines[at]].written == case.phoneWrote)) at++
                if (at == lines.size) continue
                ties[case] = lines[at]
                next[case.session] = at + 1
            }
            return ties
        }

        /** The language the sentence of every word of [words] was read as while it was typed. */
        fun languages(words: List<WrittenWord>, counts: (String) -> Map<String, Int>, order: List<String>): List<String?> {
            val setting = LanguageSetting()
            val reading = SentenceLanguage(order, setting.near, setting.limit, setting.startFall)
            var stay = Int.MIN_VALUE
            return words.map { word ->
                if (word.stay != stay) {
                    stay = word.stay
                    if (setting.perApp) reading.enter(word.app)
                }
                val read = reading.language
                reading.written(counts(word.written), word.startsSentence)
                word.recordedLanguage ?: read
            }
        }

        /** For the sessions of one file, with the keyboard's dictionaries in [dicts] (the pack's language among them). */
        fun of(sessions: List<RecSession>, engine: SuffixEngine, packTag: String, dicts: File): SentenceLists {
            val packLanguage = Locale.forLanguageTag(packTag).language
            val tags = listOf(packTag) + ReplayArgs.otherLanguages(sessions, packTag)
            val lists = LinkedHashMap<String, Map<String, Int>>()
            for (tag in tags) ReplayArgs.dictionary(dicts, tag)?.let { lists[Locale.forLanguageTag(tag).language] = DictWords.readCounted(it.readBytes()) }
            val order = tags.map { Locale.forLanguageTag(it).language }.distinct()
            val personal = PersonalEngine(engine)
            val top = engine.commonWords(1).firstOrNull()?.let(engine::wordCount) ?: 0L
            val ownList = lists[packLanguage] ?: emptyMap()
            // as the keyboard: the pack's language knows a word the pack does not count if the engine reads it or its own dictionary has it
            val packKnows = { word: String -> personal.knows(word) || LanguageReport.spellings(word, packLanguage).any { it in ownList } }
            val asked = HashMap<String, Map<String, Int>>()
            val counts = { word: String -> asked.getOrPut(word) { LanguageReport.counts(word, lists, packLanguage, engine::wordCount, top, packKnows) } }
            val words = LanguageWords.of(sessions)
            return SentenceLists(lists, languages(words, counts, order), words, packLanguage, packKnows)
        }
    }
}
