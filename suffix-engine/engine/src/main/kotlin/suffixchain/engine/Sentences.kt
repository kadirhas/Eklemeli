package suffixchain.engine

/**
 * Text as sentences of words, for the table of word pairs (design 7.21): the tool that counts
 * the pairs and the keyboard that asks for the word before the cursor read text the same way.
 *
 * A word is letters, with apostrophes inside it ("don't", "Ankara'ya"). A dot, a question mark,
 * an exclamation mark, an ellipsis and a line break end a sentence. Every other character, a
 * comma, a quote, a bracket, a digit, only stands between two words.
 */
object Sentences {
    /** The start of a sentence, where a word before is asked for. */
    const val START = ""

    private val WORD = Regex("""\p{L}+(?:'\p{L}+)*""")
    private val SENTENCE_END = Regex("""[.?!…\n\r]+""")

    /** The sentences of [line], each as its words as written; a sentence without a word is left out. */
    fun of(line: String): List<List<String>> {
        val text = if (line.indexOf('’') >= 0) line.replace('’', '\'') else line
        val sentences = ArrayList<List<String>>()
        for (piece in SENTENCE_END.split(text)) {
            val words = WORD.findAll(piece).map { it.value }.toList()
            if (words.isNotEmpty()) sentences.add(words)
        }
        return sentences
    }

    /**
     * For [text], what stands in front of the cursor: the last word of the sentence the cursor is
     * in, as written. [START] where the text is empty or the last sentence has ended. Null where
     * no word can be told: a number stands between the word and the cursor, or the word touches a
     * digit, an `@`, an underscore or a slash and is a part of something else.
     */
    fun wordBefore(text: CharSequence): String? {
        var end = text.length
        while (end > 0) {
            val c = text[end - 1]
            if (c.isLetter()) break
            if (isSentenceEnd(c)) return START
            if (c.isDigit()) return null
            end--
        }
        if (end == 0) return START
        if (end < text.length && glues(text[end])) return null
        var start = end
        while (start > 0) {
            val c = text[start - 1]
            if (c.isLetter() || (isApostrophe(c) && start >= 2 && text[start - 2].isLetter())) start-- else break
        }
        if (start > 0) {
            val c = text[start - 1]
            if (c.isDigit() || glues(c)) return null
            if (isApostrophe(c) && start >= 2 && text[start - 2].isDigit()) return null
        }
        return text.substring(start, end).replace('’', '\'')
    }

    private fun isSentenceEnd(c: Char) = c == '.' || c == '?' || c == '!' || c == '…' || c == '\n' || c == '\r'
    private fun isApostrophe(c: Char) = c == '\'' || c == '’'
    private fun glues(c: Char) = c == '@' || c == '_' || c == '/'
}
