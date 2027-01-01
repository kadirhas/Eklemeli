package suffixchain.cli

import java.util.Locale

/**
 * One `word` line of a recording, as the reading of the sentence's language needs it (design 7.22).
 *
 * @param stay the number of its session, counted over all files: one stay in an app
 * @param app the app the session was recorded in
 * @param written the word as the keyboard wrote it
 * @param startsSentence the first word of a text box, the first behind a moved cursor, or a word
 *     behind a mark that ends a sentence
 * @param kept letters, and not taken back by a backspace; a word typed again counts once
 * @param readAsPack the recorded `barSentence` of the word's first `engine` line: the keyboard
 *     took the sentence for one of the pack's language; null for a word without such a line
 * @param typed the letters as they were typed
 * @param recordedLanguage the language the keyboard read the sentence as while the word was
 *     typed, of all its languages (the `lang` of the word's line, since 0.16.0), as a language
 *     code; null for a file without the field and for a keyboard with one language
 * @param before the word before it in its sentence, also across a comma, as the keyboard asks the
 *     tables of word pairs with it: `Sentences.START` at the start of a sentence, null where none can be told
 * @param by who decided what was written, as the word's line names it; `pick` for a tapped word
 * @param tapped no `word` line: a word that a tap finished with its space, listed only where taps are asked for
 * @param cursorInside the cursor stood in the word or right behind it later: what became of it cannot be followed
 */
class WrittenWord(
    val stay: Int, val app: String, val written: String, val startsSentence: Boolean, val kept: Boolean, val readAsPack: Boolean?,
    val typed: String = written, val recordedLanguage: String? = null, val before: String? = null,
    val by: String? = null, val tapped: Boolean = false, val cursorInside: Boolean = false,
)

/** Every written word of a recording, the ones taken back too: the reading counts each of them. */
object LanguageWords {
    /**
     * @param firstStay the number of the first of [sessions]
     * @param withTaps also the words that a tap finished with its space ([WrittenWord.tapped]), each where it was tapped
     */
    fun of(sessions: List<RecSession>, firstStay: Int = 0, withTaps: Boolean = false): List<WrittenWord> {
        val apps = sessions.map { session -> session.lines.firstOrNull { it.kind == "session" }?.text("app") ?: "" }
        return NextPlaces.written(sessions, firstStay, withTaps).map { word ->
            WrittenWord(
                word.session, apps[word.session - firstStay], word.written, word.startsSentence, word.kept, word.barSentence, word.typed,
                word.language?.let { Locale.forLanguageTag(it).language }?.takeIf { it.isNotEmpty() }, word.before,
                word.by, word.tapped, word.cursorInside,
            )
        }
    }
}
