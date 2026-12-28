package suffixchain.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MarkedTwinsTest {
    private val rule = FixRule.KEYBOARD.withMarkedTwins()

    /** The Swedish list, made up but for the words the design names. */
    private val list = mapOf(
        "har" to 194, "här" to 158, "hår" to 128, "ar" to 105, "är" to 205, "år" to 182, "när" to 171, "åt" to 150,
        "att" to 230, "ätt" to 120, "Åsa" to 90, "igår" to 140, "hjälpa" to 150, "å" to 137, "kar" to 100, "kär" to 100,
        "pa" to 83, "på" to 202, "åäaa" to 100, "ääääå" to 100,
    )

    /** Words of the other enabled languages that the Swedish list lacks. */
    private val others = mapOf("nar" to 90, "at" to 200, "asa" to 50, "igar" to 40, "aaaa" to 10, "aaaaa" to 10)

    private val pairs = mapOf(
        ("det" to "här") to 87, ("det" to "har") to 60, ("jag" to "har") to 90, ("jag" to "är") to 95, ("jag" to "år") to 50,
        ("han" to "är") to 96, ("vi" to "har") to 70, ("vi" to "här") to 70, ("vi" to "kar") to 60, ("vi" to "kär") to 60,
        ("en" to "att") to 80, ("en" to "ätt") to 50, ("du" to "har") to 90, ("du" to "här") to 40,
    )
    private val clearlySwedish = setOf("jag", "det", "du")

    private val asked = ArrayList<String>()

    private fun facts(before: String?, swedish: Boolean = true, lacking: String = "åä") = MarkedTwins.Facts(
        lacking = lacking, before = before, sentenceIsSwedish = swedish,
        count = { asked.add(it); list[it] ?: -1 },
        weight = { word, next -> pairs[word.lowercase() to next] ?: 0 },
        otherCount = { others[it] ?: -1 },
        clearlySwedish = { it.lowercase() in clearlySwedish },
    )

    private fun ask(typed: String, before: String?, swedish: Boolean = true, lacking: String = "åä") =
        MarkedTwins.ask(typed, rule, facts(before, swedish, lacking))

    @Test fun `the word before decides between har and här`() {
        val behindDet = assertNotNull(ask("har", "det"))
        assertEquals("här", behindDet.writes)
        assertEquals(MarkedTwins.Step.PAIR, behindDet.step)
        assertEquals(MarkedTwins.Place.READ, behindDet.place)
        assertNull(behindDet.offer)
        val behindJag = assertNotNull(ask("har", "jag"))
        assertEquals("har", behindJag.chosen)
        assertNull(behindJag.writes)
        // no pair for it behind "jag", and 158 is within 40 of 194
        assertEquals("här", behindJag.offer)
    }

    @Test fun `behind a word the table lacks the list's count decides`() {
        val answer = assertNotNull(ask("ar", "bilen"))
        assertEquals("är", answer.writes)
        assertEquals(MarkedTwins.Step.COUNT, answer.step)
        assertEquals("är", ask("ar", null)?.writes)
        assertEquals("är", ask("ar", Sentences.START)?.writes)
    }

    @Test fun `equal weights go to the list's count and then to the typed letters`() {
        val counted = assertNotNull(ask("har", "vi"))
        assertEquals("har", counted.chosen)
        assertNull(counted.writes)
        val equal = assertNotNull(ask("kar", "vi"))
        assertEquals("kar", equal.chosen)
        assertNull(equal.writes)
        // by the count alone as well
        assertNull(assertNotNull(ask("kar", null)).writes)
    }

    @Test fun `two marked twins`() {
        val both = assertNotNull(ask("ar", "jag"))
        assertEquals("är", both.writes)
        assertEquals("år", both.second)
        val one = assertNotNull(ask("ar", "han"))
        assertEquals("är", one.writes)
        assertNull(one.second)
        // by the count alone no second twin is shown
        assertNull(assertNotNull(ask("ar", null)).second)
    }

    @Test fun `letters of another language's list stand with its count`() {
        assertEquals("när", ask("nar", null)?.writes)
        val at = assertNotNull(ask("at", null))
        assertEquals("at", at.chosen)
        assertNull(at.writes)
        assertNull(at.offer)
    }

    @Test fun `letters that are a word nowhere are not asked`() = assertNull(ask("hjalpa", null))

    @Test fun `a lone a, a digit, an apostrophe and a capital inside are not asked`() {
        assertNull(ask("a", null))
        assertNull(ask("a1r", null))
        assertNull(ask("a'r", null))
        assertNull(ask("hAr", "det"))
        assertNull(ask("AR", null))
        assertNull(ask("", null))
    }

    @Test fun `a first capital is counted as written and in small letters`() {
        assertEquals("är", ask("Ar", null)?.writes)
        assertEquals("åsa", ask("Asa", null)?.writes)
        // in small letters the list has no such word
        assertNull(ask("asa", null)?.writes)
        assertEquals("igår", ask("Igar", null)?.writes)
        assertEquals("igår", ask("\u0130gar", null)?.writes)
    }

    @Test fun `a keyboard with one of the two letters tries the other only`() {
        assertEquals("år", ask("ar", null, lacking = "å")?.writes)
        assertEquals("är", ask("ar", null, lacking = "ä")?.writes)
        assertNull(ask("ar", null, lacking = ""))
    }

    @Test fun `more a than the bound has no twins`() {
        assertEquals("åäaa", ask("aaaa", null)?.writes)
        assertNull(ask("aaaaa", null))
    }

    @Test fun `the offer's bound`() {
        val far = assertNotNull(ask("att", null))
        assertEquals("att", far.chosen)
        assertNull(far.offer)
        val withPair = assertNotNull(ask("att", "en"))
        assertNull(withPair.writes)
        assertEquals("ätt", withPair.offer)
        assertNull(MarkedTwins.ask("har", rule.copy(twinOfferWithin = 30), facts("jag"))?.offer)
    }

    @Test fun `outside a Swedish sentence only a pair behind a clearly Swedish word writes`() {
        val written = assertNotNull(ask("ar", "Jag", swedish = false))
        assertEquals("är", written.writes)
        assertEquals(MarkedTwins.Place.BEFORE, written.place)
        assertEquals("år", written.second)
        // no pair behind that word: the list's count never writes here
        assertNull(ask("pa", "jag", swedish = false))
        asked.clear()
        assertNull(ask("ar", "han", swedish = false))
        assertNull(ask("ar", Sentences.START, swedish = false))
        assertNull(ask("ar", null, swedish = false))
        assertTrue(asked.isEmpty(), "outside a place no list is asked")
        // the pair chose the typed letters: the twin is offered only with a pair of its own
        val offered = assertNotNull(ask("har", "du", swedish = false))
        assertNull(offered.writes)
        assertEquals("här", offered.offer)
        val alone = ask("har", "jag", swedish = false)
        assertNull(alone?.writes)
        assertNull(alone?.offer)
    }

    @Test fun `the rule switched off answers nothing`() = assertNull(MarkedTwins.ask("ar", FixRule.KEYBOARD, facts("jag")))

    @Test fun `the letters a keyboard lacks`() {
        assertEquals("åä", MarkedTwins.lacking("abcdefghijklmnopqrstuvwxyzçğıöşü".toSet()))
        assertEquals("å", MarkedTwins.lacking("abcä".toSet()))
        assertEquals("", MarkedTwins.lacking("abcåä".toSet()))
        assertEquals("", MarkedTwins.lacking("123".toSet()))
    }
}
