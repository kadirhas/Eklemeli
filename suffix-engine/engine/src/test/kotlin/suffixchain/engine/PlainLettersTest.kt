package suffixchain.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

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
}
