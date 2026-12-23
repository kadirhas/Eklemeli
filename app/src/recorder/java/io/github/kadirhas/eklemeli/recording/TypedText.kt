// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli.recording

/**
 * What the owner wrote through the keyboard in the running recording, and dots for everything
 * else (design 7.23). The lines with the text around the cursor show a box as it is, so a piece
 * pasted through the app's menu, text an app wrote or a draft from before the recording would
 * be readable in the file; [shown] leaves only what was typed here.
 *
 * A run is a longest stretch of letters and digits. A run stays if it is a word that was typed
 * or written in this recording, compared exactly as typed, without folding capitals.
 *
 * It also says which word the keyboard holds may be named in a line at all ([hides]): when the
 * cursor lands on a word, the keyboard takes that word up as the one being typed, also a pasted
 * one right after the paste. Asked from the main thread and from the thread that looks up
 * suggestions, so every function is synchronized.
 */
class TypedText {
    /** The runs of everything that was typed or written, each as it was. */
    private val words = HashSet<String>()
    /** Every character that is no letter, digit or blank and that a key or the keyboard wrote. */
    private val signs = HashSet<Int>()
    /** The run the keys are building now. */
    private val open = StringBuilder()
    /** A letter or digit was typed into the word the keyboard holds now, or deleted from it. */
    private var touched = false

    /** A key wrote [codePoint]. */
    @Synchronized
    fun key(codePoint: Int) {
        if (Character.isLetterOrDigit(codePoint)) {
            open.appendCodePoint(codePoint)
            touched = true
            return
        }
        closeOpen() // the touch lasts: the word's line follows its separator's key
        if (!Character.isWhitespace(codePoint)) signs.add(codePoint)
    }

    /** The keyboard wrote [text] for the owner: the letters typed for a word, the word written for them, a separator, a tapped or slid word, the letters a fix taken back brings back. */
    @Synchronized
    fun wrote(text: CharSequence) {
        closeOpen()
        touched = false
        val string = text.toString()
        eachPiece(string) { start, end, run ->
            if (run) words.add(string.substring(start, end))
            else string.codePointAt(start).let { if (!Character.isWhitespace(it)) signs.add(it) }
        }
    }

    /** A backspace took [deleted] away from the end of the text before the cursor. */
    @Synchronized
    fun deleted(deleted: String) {
        if (deleted.isNotEmpty() && open.endsWith(deleted)) open.setLength(open.length - deleted.length)
        else closeOpen()
        touched = deleted.codePoints().anyMatch { Character.isLetterOrDigit(it) }
    }

    /** The cursor was moved: the word being typed is no longer followed. */
    @Synchronized
    fun moved() {
        closeOpen()
        touched = false
    }

    /**
     * The lines about [word], the word the keyboard holds, are left out: nobody typed it in this
     * recording, and no letter was typed into it or deleted from it since the keyboard took it
     * up. The beginning of a typed word counts as typed (a line of the lookup thread can come
     * after its word has grown or ended). Once the owner changes such a word its lines are
     * written (design 7.23, prices).
     */
    @Synchronized
    fun hides(word: String): Boolean = !touched && shown(word, openStart = false, openEnd = true) != word

    /** Every piece of [text] was typed or written in this recording. */
    @Synchronized
    fun knows(text: String): Boolean = shown(text, openStart = false, openEnd = false) == text

    /** A new recording knows nothing. */
    @Synchronized
    fun clear() {
        words.clear()
        signs.clear()
        open.setLength(0)
        touched = false
    }

    /** [text] as the file may hold it. [openStart], [openEnd]: the text may begin, end, in the middle of a word. */
    @Synchronized
    fun shown(text: String, openStart: Boolean, openEnd: Boolean): String {
        val out = StringBuilder(text.length)
        eachPiece(text) { start, end, run ->
            val stays = if (run) {
                val piece = text.substring(start, end)
                val cutAtStart = openStart && start == 0
                val cutAtEnd = openEnd && end == text.length
                when {
                    cutAtStart && cutAtEnd -> anyWord { it.contains(piece) }
                    cutAtStart -> anyWord { it.endsWith(piece) }
                    cutAtEnd -> anyWord { it.startsWith(piece) }
                    else -> piece in words || open.contentEquals(piece)
                }
            } else text.codePointAt(start).let { Character.isWhitespace(it) || it in signs }
            if (stays) out.append(text, start, end) else repeat(end - start) { out.append(DOT) }
        }
        return out.toString()
    }

    /** What a backspace deleted, as the file may hold it; [deleted] is the end of [before]. */
    @Synchronized
    fun shownDeleted(before: String, deleted: String): String = shown(before, openStart = true, openEnd = true).takeLast(deleted.length)

    private fun closeOpen() {
        if (open.isEmpty()) return
        words.add(open.toString())
        open.setLength(0)
    }

    private inline fun anyWord(fits: (CharSequence) -> Boolean): Boolean = (open.isNotEmpty() && fits(open)) || words.any { fits(it) }

    /** [text] piece by piece: a run of letters and digits ([run] is true), or one other character. */
    private inline fun eachPiece(text: String, piece: (start: Int, end: Int, run: Boolean) -> Unit) {
        var i = 0
        while (i < text.length) {
            val first = text.codePointAt(i)
            var end = i + Character.charCount(first)
            val run = Character.isLetterOrDigit(first)
            if (run) while (end < text.length) {
                val next = text.codePointAt(end)
                if (!Character.isLetterOrDigit(next)) break
                end += Character.charCount(next)
            }
            piece(i, end, run)
            i = end
        }
    }

    companion object {
        const val DOT = '•'
    }
}
