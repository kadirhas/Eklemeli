package suffixchain.cli

import suffixchain.engine.Names
import java.util.Locale

/**
 * Reads the words of one of the keyboard's own binary dictionaries (`main_<language>.dict`,
 * format version 2, as `FormatSpec.java` of the keyboard describes it). The replay bench asks
 * these lists "is this a word of another language" for a string the recording never answered.
 */
object DictWords {
    private const val MAGIC = 0x9BC13AFE.toInt()
    private const val HEADER_SIZE_AT = 8
    private const val CHILDREN_MASK = 0xC0
    private const val CHILDREN_ONE_BYTE = 0x40
    private const val CHILDREN_TWO_BYTES = 0x80
    private const val CHILDREN_THREE_BYTES = 0xC0
    private const val SEVERAL_LETTERS = 0x20
    private const val IS_A_WORD_END = 0x10
    private const val HAS_SHORTCUTS = 0x08
    private const val HAS_NEXT_WORDS = 0x04
    private const val NOT_A_WORD = 0x02
    private const val HELD_BACK = 0x01 // the keyboard's FLAG_IS_POSSIBLY_OFFENSIVE
    private const val LETTERS_END = 0x1F
    private const val SMALLEST_ONE_BYTE_LETTER = 0x20
    private const val LINK_HAS_NEXT = 0x80
    private const val LINK_ADDRESS_MASK = 0x30

    /** Every word of the dictionary in [bytes], as it is spelled there. */
    fun read(bytes: ByteArray): Set<String> = readCounted(bytes).keys

    /**
     * Every word of the dictionary in [bytes], as it is spelled there, with the number the list
     * gives it for how common it is: 0 to 255, and 0 for a word the keyboard does not suggest.
     */
    fun readCounted(bytes: ByteArray): Map<String, Int> = HashMap<String, Int>().also { words -> walk(bytes) { word, number, _ -> words[word] = number } }

    /**
     * The words of the dictionary in [bytes] that the keyboard holds back while "Block offensive
     * words" is on: it suggests such a word only when it was typed out in full. The mark is one
     * of the word's own; its number says nothing of it.
     */
    fun readHeldBack(bytes: ByteArray): Set<String> = HashSet<String>().also { words -> walk(bytes) { word, _, heldBack -> if (heldBack) words.add(word) } }

    /** Calls [found] for every word of the dictionary in [bytes]: its spelling, its number and whether it is held back. */
    private fun walk(bytes: ByteArray, found: (word: String, number: Int, heldBack: Boolean) -> Unit) {
        fun byte(at: Int) = bytes[at].toInt() and 0xFF
        fun number(at: Int, size: Int): Int = (0 until size).fold(0) { sum, i -> (sum shl 8) or byte(at + i) }
        require(bytes.size > HEADER_SIZE_AT + 4 && number(0, 4) == MAGIC) { "not a dictionary of the keyboard" }
        // node arrays still to read: where each starts and the letters that lead to it
        val open = ArrayDeque<Pair<Int, String>>()
        open.add(number(HEADER_SIZE_AT, 4) to "")
        try {
            while (open.isNotEmpty()) {
                val (start, before) = open.removeLast()
                var at = start
                var nodes = byte(at++)
                if (nodes and 0x80 != 0) nodes = ((nodes and 0x7F) shl 8) or byte(at++)
                repeat(nodes) {
                    val flags = byte(at++)
                    val letters = StringBuilder(before)
                    do {
                        val first = byte(at)
                        if (first == LETTERS_END) {
                            at++
                            break
                        }
                        if (first < SMALLEST_ONE_BYTE_LETTER) {
                            letters.appendCodePoint(number(at, 3))
                            at += 3
                        } else {
                            letters.appendCodePoint(first)
                            at++
                        }
                    } while (flags and SEVERAL_LETTERS != 0)
                    val ends = flags and IS_A_WORD_END != 0
                    val number = if (ends) byte(at++) else 0 // how common the word is
                    val size = when (flags and CHILDREN_MASK) {
                        CHILDREN_ONE_BYTE -> 1
                        CHILDREN_TWO_BYTES -> 2
                        CHILDREN_THREE_BYTES -> 3
                        else -> 0
                    }
                    // the address counts from where it is written; 0 says there are no children
                    val children = if (size == 0) 0 else number(at, size)
                    if (children != 0) open.add(at + children to letters.toString())
                    at += size
                    if (flags and HAS_SHORTCUTS != 0) at += number(at, 2)
                    if (flags and HAS_NEXT_WORDS != 0) {
                        do {
                            val link = byte(at++)
                            at += (link and LINK_ADDRESS_MASK) shr 4
                        } while (link and LINK_HAS_NEXT != 0)
                    }
                    if (ends && flags and NOT_A_WORD == 0) found(letters.toString(), number, flags and HELD_BACK != 0)
                }
            }
        } catch (e: IndexOutOfBoundsException) {
            throw IllegalArgumentException("not a dictionary of the keyboard: it ends inside a word")
        }
    }

    /**
     * Answers as the keyboard does (`SuffixChain.otherWords`): a word, given in small letters,
     * is a word of one of [lists] as it stands or with a capital first letter.
     */
    fun asker(lists: List<Set<String>>): (String) -> Boolean = { word ->
        val capital = word.replaceFirstChar { it.titlecase(Locale.ROOT) }
        lists.any { word in it || capital in it }
    }

    /**
     * Answers as the keyboard does (`SuffixChain.otherWordCounts`) how common a word, given in small
     * letters, is: the highest number one of [lists] gives it as it stands or with a capital first
     * letter, 0 to 255; 0 if none has it. Asked about two words that typed letters with a digit
     * read as, to tell which was meant (design 7.17).
     */
    fun counter(lists: List<Map<String, Int>>): (String) -> Int = { word ->
        val capital = word.replaceFirstChar { it.titlecase(Locale.ROOT) }
        lists.maxOfOrNull { maxOf(it[word] ?: 0, it[capital] ?: 0) } ?: 0
    }

    /**
     * Answers as the keyboard does for a name that is a word of another language in small
     * letters: the word as it stands is in one of [lists] with a number of at least [from]. A
     * rarer word no longer holds its name back (the owner's decision of 2026-12-11).
     */
    fun smallAsker(lists: List<Map<String, Int>>, from: Int = Names.SMALL_WORD_HOLDS_FROM): (String) -> Boolean = { word ->
        lists.any { list -> list[word]?.let { it >= from } == true }
    }
}
