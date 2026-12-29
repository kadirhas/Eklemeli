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

    /** The sentences of [line], each as its words as written; a sentence without a word is left out. */
    fun of(line: String): List<List<String>> {
        val text = if (line.indexOf('’') >= 0) line.replace('’', '\'') else line
        val sentences = ArrayList<List<String>>()
        var words = ArrayList<String>()
        var start = -1 // where the word being read begins
        for (i in 0..text.length) {
            val c = if (i < text.length) text[i] else '\n'
            if (c.isLetter()) {
                if (start < 0) start = i
                continue
            }
            // an apostrophe between two letters belongs to the word
            if (start >= 0 && c == '\'' && i + 1 < text.length && text[i + 1].isLetter()) continue
            if (start >= 0) {
                words.add(text.substring(start, i))
                start = -1
            }
            if (isSentenceEnd(c) && words.isNotEmpty()) {
                sentences.add(words)
                words = ArrayList()
            }
        }
        return sentences
    }

    /**
     * The two words in front of the cursor (design 7.33). [word] is what [wordBefore] gives;
     * [twoBack] is the word before it in the same sentence, as written: [START] where [word] is
     * the sentence's first word, null where it cannot be told or [word] is [START].
     */
    class Before(val word: String, val twoBack: String?)

    /**
     * For [text], what stands in front of the cursor: the last word of the sentence the cursor is
     * in, as written. [START] where the text is empty or the last sentence has ended. Null where
     * no word can be told: a number stands between the word and the cursor, or the word touches a
     * digit, an `@`, an underscore or a slash and is a part of something else.
     */
    fun wordBefore(text: CharSequence): String? = before(text)?.word

    /**
     * For [text], the two words in front of the cursor; null where [wordBefore] is null. The
     * second word back is read by the rules of the first: other characters between the two words
     * are skipped, a sentence's end or the text's start gives [START], and a number in between, or
     * a word that touches a digit, an `@`, an underscore or a slash, leaves it untold.
     */
    fun before(text: CharSequence): Before? {
        val first = wordEndingBy(text, text.length)
        if (first == NO_WORD) return null
        if (first == AT_START) return Before(START, null)
        val start = (first ushr 32).toInt()
        val word = text.substring(start, first.toInt()).replace('’', '\'')
        val second = wordEndingBy(text, start)
        return Before(
            word,
            when (second) {
                NO_WORD -> null
                AT_START -> START
                else -> text.substring((second ushr 32).toInt(), second.toInt()).replace('’', '\'')
            },
        )
    }

    /**
     * The last word of [text] before [from], in the same sentence: its start and its end in one
     * number, [AT_START] where a sentence starts there, [NO_WORD] where no word can be told.
     */
    private fun wordEndingBy(text: CharSequence, from: Int): Long {
        var end = from
        while (end > 0) {
            val c = text[end - 1]
            if (c.isLetter()) break
            if (isSentenceEnd(c)) return AT_START
            if (c.isDigit()) return NO_WORD
            end--
        }
        if (end == 0) return AT_START
        if (end < text.length && glues(text[end])) return NO_WORD
        var start = end
        while (start > 0) {
            val c = text[start - 1]
            if (c.isLetter() || (isApostrophe(c) && start >= 2 && text[start - 2].isLetter())) start-- else break
        }
        if (start > 0) {
            val c = text[start - 1]
            if (c.isDigit() || glues(c)) return NO_WORD
            if (isApostrophe(c) && start >= 2 && text[start - 2].isDigit()) return NO_WORD
        }
        return (start.toLong() shl 32) or end.toLong()
    }

    private const val AT_START = -1L
    private const val NO_WORD = -2L

    private fun isSentenceEnd(c: Char) = c == '.' || c == '?' || c == '!' || c == '…' || c == '\n' || c == '\r'
    private fun isApostrophe(c: Char) = c == '\'' || c == '’'
    private fun glues(c: Char) = c == '@' || c == '_' || c == '/'
}
