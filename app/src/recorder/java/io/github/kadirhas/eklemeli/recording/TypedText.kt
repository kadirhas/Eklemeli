// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli.recording

/**
 * What the owner wrote through the keyboard in the running recording, and dots for everything
 * else (design 7.23). The lines with the text around the cursor show a box as it is, so a piece
 * pasted through the app's menu, text an app wrote or a draft from before the recording would
 * be readable in the file; [shown] leaves only what was typed here.
 *
 * A run is a longest stretch of letters and digits. A run stays if it is a word that was typed
 * or written in this recording, compared exactly as typed, without folding capitals. Main
 * thread only.
 */
class TypedText {
    /** The runs of everything that was typed or written, each as it was. */
    private val words = HashSet<String>()
    /** Every character that is no letter, digit or blank and that a key or the keyboard wrote. */
    private val signs = HashSet<Int>()
    /** The run the keys are building now. */
    private val open = StringBuilder()

    /** A key wrote [codePoint]. */
    fun key(codePoint: Int) {
        if (Character.isLetterOrDigit(codePoint)) {
            open.appendCodePoint(codePoint)
            return
        }
        closeOpen()
        if (!Character.isWhitespace(codePoint)) signs.add(codePoint)
    }

    /** The keyboard wrote [text] for the owner: the letters typed for a word, the word written for them, a separator, a tapped or slid word, the letters a fix taken back brings back. */
    fun wrote(text: CharSequence) {
        closeOpen()
        val string = text.toString()
        eachPiece(string) { start, end, run ->
            if (run) words.add(string.substring(start, end))
            else string.codePointAt(start).let { if (!Character.isWhitespace(it)) signs.add(it) }
        }
    }

    /** A backspace took [deleted] away from the end of the text before the cursor. */
    fun deleted(deleted: String) {
        if (deleted.isNotEmpty() && open.endsWith(deleted)) open.setLength(open.length - deleted.length)
        else closeOpen()
    }

    /** The cursor was moved: the word being typed is no longer followed. */
    fun moved() = closeOpen()

    /** A new recording knows nothing. */
    fun clear() {
        words.clear()
        signs.clear()
        open.setLength(0)
    }

    /** [text] as the file may hold it. [openStart], [openEnd]: the text may begin, end, in the middle of a word. */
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
