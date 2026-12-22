package suffixchain.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The words of a binary dictionary of the keyboard, read from a handmade one. */
class DictWordsTest {
    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    /** The words `at`, `ate`, `Bo` and `ş`; `atx` is marked as not a word. */
    private val dict = bytes(
        0x9B, 0xC1, 0x3A, 0xFE, 0x00, 0xCA, 0x00, 0x00, 0x00, 0x00, 0x00, 0x0C, // header of 12 bytes
        0x03, // three nodes
        0x70, 'a'.code, 't'.code, 0x1F, 0x50, 0x12, // several letters, a word, children 18 bytes on
        0x34, 'B'.code, 'o'.code, 0x1F, 0x83, 0x12, 0x07, // a word with one link to a next word
        0x18, 0x00, 0x01, 0x5F, 0x50, 0x00, 0x05, 0x01, 0x02, 0x03, // a letter of three bytes, a word with a shortcut list of 5 bytes
        0x02, // the children of `at`
        0x10, 'e'.code, 0x3C,
        0x12, 'x'.code, 0x50,
    )

    @Test
    fun readsTheWordsAndSkipsWhatIsNotAWord() = assertEquals(setOf("at", "ate", "Bo", "ş"), DictWords.read(dict))

    /** The keyboard holds a word back by a mark of its own on the word (`FLAG_IS_POSSIBLY_OFFENSIVE`), not by its number. */
    @Test
    fun theWordsTheListHoldsBackAreRead() {
        assertEquals(emptySet(), DictWords.readHeldBack(dict))
        val marked = dict.copyOf()
        val ate = marked.indexOfLast { it == 0x3C.toByte() } - 2 // the flags of `e` under `at`
        assertEquals(0x10, marked[ate].toInt())
        marked[ate] = 0x11
        marked[1 + 12] = 0x71 // and `at` itself
        assertEquals(setOf("at", "ate"), DictWords.readHeldBack(marked))
        assertEquals(DictWords.readCounted(dict), DictWords.readCounted(marked)) // the numbers say nothing of it
    }

    @Test
    fun anotherFileIsRefused() {
        assertFailsWith<IllegalArgumentException> { DictWords.read(bytes(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13)) }
    }

    @Test
    fun asksAsTheKeyboardDoesAlsoWithACapital() {
        val isWord = DictWords.asker(listOf(setOf("at"), setOf("Bo")))
        assertTrue(isWord("at"))
        assertTrue(isWord("bo"))
        assertFalse(isWord("ta"))
    }

    @Test
    fun aWordComesWithItsNumber() {
        assertEquals(mapOf("at" to 80, "ate" to 60, "Bo" to 131, "ş" to 80), DictWords.readCounted(dict))
        val isSmall = DictWords.smallAsker(listOf(mapOf("bill" to 131, "nick" to 83)))
        assertTrue(isSmall("bill"))
        assertFalse(isSmall("nick"))
        assertFalse(isSmall("Bill"))
        assertFalse(isSmall("london"))
        // Asked with another number: from 80 on "nick" holds its name back too.
        assertTrue(DictWords.smallAsker(listOf(mapOf("bill" to 131), mapOf("nick" to 83)), from = 80)("nick"))
    }

    @Test
    fun counterGivesTheHighestCountOfTheLists() {
        val count = DictWords.counter(listOf(mapOf("cat" to 150, "Bo" to 131, "bo" to 40), mapOf("cat" to 90, "car" to 160, "At" to 0)))
        assertEquals(150, count("cat"))
        assertEquals(160, count("car"))
        // in small letters or with a first capital, the higher of the two
        assertEquals(131, count("bo"))
        // a word no list has, and a word a list has with the number 0
        assertEquals(0, count("cow"))
        assertEquals(0, count("at"))
        assertEquals(0, DictWords.counter(emptyList())("cat"))
    }
}
