package suffixchain.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** A correction of the keyboard's own that changes no letter of the typed word (design 7.26). */
class StockRuleTest {
    @Test
    fun `small letters written all in capitals are a respelling in capitals`() {
        assertEquals(Respelling.CAPITALS, StockRule.respelling("tc", "TC"))
        assertEquals(Respelling.CAPITALS, StockRule.respelling("abd", "ABD"))
        // the first capital came from the automatic shift at the start of a sentence
        assertEquals(Respelling.CAPITALS, StockRule.respelling("Tc", "TC"))
    }

    @Test
    fun `the capital of i is the capital of both its letters`() {
        assertEquals(Respelling.CAPITALS, StockRule.respelling("ki", "KI"))
        assertEquals(Respelling.CAPITALS, StockRule.respelling("kı", "KI"))
        assertEquals(Respelling.CAPITALS, StockRule.respelling("ki", "Kİ"))
    }

    @Test
    fun `a first capital alone is none`() {
        assertNull(StockRule.respelling("ali", "Ali"))
        assertNull(StockRule.respelling("i", "I"))
        assertNull(StockRule.respelling("istanbul", "İstanbul"))
        assertNull(StockRule.respelling("i'm", "I'm"))
        assertNull(StockRule.respelling("iphone", "iPhone"))
    }

    @Test
    fun `capitals the typist wrote are left to the typist`() {
        assertNull(StockRule.respelling("tC", "TC"))
        assertNull(StockRule.respelling("TC", "TC"))
        assertNull(StockRule.respelling("tc", "tc"))
    }

    @Test
    fun `a mark put on a letter or taken off it is a respelling with marks`() {
        assertEquals(Respelling.MARKS, StockRule.respelling("dor", "dör"))
        assertEquals(Respelling.MARKS, StockRule.respelling("ar", "är"))
        assertEquals(Respelling.MARKS, StockRule.respelling("pa", "på"))
        assertEquals(Respelling.MARKS, StockRule.respelling("cok", "çok"))
        assertEquals(Respelling.MARKS, StockRule.respelling("dağ", "dag"))
        assertEquals(Respelling.MARKS, StockRule.respelling("kiz", "kız"))
        assertEquals(Respelling.MARKS, StockRule.respelling("isik", "ışık"))
        // with a capital as well: the mark decides
        assertEquals(Respelling.MARKS, StockRule.respelling("Ar", "Är"))
        assertEquals(Respelling.MARKS, StockRule.respelling("or", "ÖR"))
    }

    @Test
    fun `another letter, a letter more or less, or a sign is no respelling`() {
        assertNull(StockRule.respelling("yaoacak", "yapacak"))
        assertNull(StockRule.respelling("dor", "door"))
        assertNull(StockRule.respelling("dor", "för"))
        assertNull(StockRule.respelling("dont", "don't"))
        assertNull(StockRule.respelling("ankaraya", "Ankara'ya"))
        assertNull(StockRule.respelling("", ""))
        assertNull(StockRule.respelling("a", "A"))
    }
}
