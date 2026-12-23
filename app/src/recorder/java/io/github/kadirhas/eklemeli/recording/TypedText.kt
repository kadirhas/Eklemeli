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
            if (run) addRun(string.substring(start, end))
            else string.codePointAt(start).let { if (!Character.isWhitespace(it)) signs.add(it) }
        }
    }

    /**
     * A backspace took [deleted] away; [left] is the text that stands before the cursor now.
     * The word left at the cursor counts as changed only if the deletion cut into it: what went
     * began with a letter or digit, right behind one that stays. A held backspace that takes two
     * characters at a time and ends in front of a word, or a selection deleted behind one, has
     * taken nothing from that word.
     */
    @Synchronized
    fun deleted(deleted: String, left: String) {
        if (deleted.isNotEmpty() && open.endsWith(deleted)) open.setLength(open.length - deleted.length)
        else closeOpen()
        touched = deleted.isNotEmpty() && Character.isLetterOrDigit(deleted.codePointAt(0)) &&
            left.isNotEmpty() && Character.isLetterOrDigit(left.codePointBefore(left.length))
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

    /**
     * As [knows], capitals aside: the table of the owner's words keeps a word without the
     * capital that began its sentence, by the rules of one of the enabled languages.
     */
    @Synchronized
    fun knowsWithoutCapitals(text: String): Boolean = knows(text) || fitsCapitalsAside(text, openEnd = false)

    /**
     * What the keyboard asks its dictionaries on behalf of [word] may be written: the word was
     * typed here (capitals aside, or its beginning was), or it is the word being changed now.
     * The questions about a word nobody typed would name it on a later line.
     */
    @Synchronized
    fun mayAskAbout(word: String): Boolean =
        touched || shown(word, openStart = false, openEnd = true) == word || fitsCapitalsAside(word, openEnd = true)

    private fun fitsCapitalsAside(text: String, openEnd: Boolean): Boolean {
        var fits = true
        eachPiece(text) { start, end, run ->
            if (fits) fits = if (run) {
                val cut = openEnd && end == text.length
                LOCALES.any { locale ->
                    val piece = text.substring(start, end).lowercase(locale)
                    anyWord { known -> known.toString().lowercase(locale).let { if (cut) it.startsWith(piece) else it == piece } }
                }
            } else text.codePointAt(start).let { Character.isWhitespace(it) || it in signs }
        }
        return fits
    }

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
        addRun(open.toString())
        open.setLength(0)
    }

    /**
     * A run is known, and so are its stretches of letters where digits part it: the keyboard
     * takes a word up without the digits beside it (`her` of a `toge4her` whose fix was taken
     * back), and that word's line is the owner's own typing.
     */
    private fun addRun(run: String) {
        words.add(run)
        if (run.none { it.isDigit() }) return
        var start = -1
        for (i in 0..run.length) {
            val letter = i < run.length && !run[i].isDigit()
            if (letter && start < 0) start = i
            if (!letter && start >= 0) {
                words.add(run.substring(start, i))
                start = -1
            }
        }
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
        /** Small letters by no language's rules and by Turkish ones (`I` is `i` or `ı`). */
        private val LOCALES = arrayOf(java.util.Locale.ROOT, java.util.Locale.forLanguageTag("tr"))
    }
}
