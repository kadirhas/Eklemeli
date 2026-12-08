package suffixchain.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlainLettersTest {
    private val turkish = mapOf('c' to "ç", 'g' to "ğ", 'i' to "ı", 'o' to "ö", 's' to "ş", 'u' to "ü")

    @Test
    fun pairsSurviveTheirText() {
        assertEquals("c:ç g:ğ i:ı o:ö s:ş u:ü", PlainLetters.encode(turkish))
        assertEquals(turkish, PlainLetters.decode(PlainLetters.encode(turkish)))
        assertEquals(emptyMap(), PlainLetters.decode(""))
        assertEquals(mapOf('a' to "åä"), PlainLetters.decode("a:åä"))
        assertFailsWith<IllegalArgumentException> { PlainLetters.decode("c") }
        assertFailsWith<IllegalArgumentException> { PlainLetters.decode("cç:x") }
    }

    @Test
    fun whatAKeyboardLacks() {
        assertEquals(turkish, PlainLetters.lacking(turkish, "qwertyuiopasdfghjklzxcvbnm".toSet()))
        assertEquals(emptyMap(), PlainLetters.lacking(turkish, "qwertyuıopğüasdfghjklşizxcvbnmöç".toSet()))
        assertEquals(mapOf('g' to "ğ"), PlainLetters.lacking(mapOf('g' to "ğ", 'o' to "ö"), "goö".toSet()))
        assertEquals(mapOf('a' to "ä"), PlainLetters.lacking(mapOf('a' to "åä"), "aå".toSet()))
    }

    @Test
    fun aWordIsARestoreOfItsPlainLetters() {
        assertTrue(PlainLetters.isRestoreOf("yaptim", "yaptım", turkish))
        assertTrue(PlainLetters.isRestoreOf("gorusuruz", "görüşürüz", turkish))
        assertFalse(PlainLetters.isRestoreOf("yaptim", "yaptim", turkish), "nothing differs")
        assertFalse(PlainLetters.isRestoreOf("yaptim", "yaptın", turkish), "another letter differs too")
        assertFalse(PlainLetters.isRestoreOf("yaptom", "yaptım", turkish), "o does not stand for ı")
        assertFalse(PlainLetters.isRestoreOf("yaptim", "yaptımı", turkish), "another length")
        assertFalse(PlainLetters.isRestoreOf("yaptım", "yaptim", turkish), "a pair goes one way")
        assertFalse(PlainLetters.isRestoreOf("yaptim", "yaptım", emptyMap()))
        assertFalse(PlainLetters.isRestoreOf("", "", turkish))
    }
}
