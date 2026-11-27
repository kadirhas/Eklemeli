package suffixchain.cli

import suffixchain.engine.EngineOptions
import suffixchain.engine.SuffixEngine
import suffixchain.engine.TinyPack
import kotlin.test.Test
import kotlin.test.assertEquals

class SimulatorTest {
    private val engine = SuffixEngine(TinyPack.pack(), EngineOptions(maxSteps = 2, preferDistinct = true))
    private val typist = Simulator { typed -> engine.suggest(typed).map { it.text } }

    @Test
    fun walksAChainOfTaps() {
        // key y, then taps yap, yapacak, yapacaklar
        assertEquals(TypingCost(keys = 1, taps = 3, endedWithTap = true), typist.type("yapacaklar"))
    }

    @Test
    fun tapsAFormThatLeadsToASoftenedSpelling() {
        // key y, tap yap, tap yapacak (the word is offered right after it), tap yapacağım
        assertEquals(TypingCost(keys = 1, taps = 3, endedWithTap = true), typist.type("yapacağım"))
    }

    @Test
    fun typesEveryLetterWhenTheBarNeverHelps() {
        assertEquals(TypingCost(keys = 3, taps = 0, endedWithTap = false), typist.type("xyz"))
    }

    @Test
    fun finishesByKeysWhenTheLastLettersAreNotOffered() {
        // key y, tap yap, then the letters s and a: no slot ever matches "yapsa"
        assertEquals(TypingCost(keys = 3, taps = 1, endedWithTap = false), typist.type("yapsa"))
    }

    @Test
    fun asksForNoSuggestionsBeforeTheFirstLetter() {
        val asked = ArrayList<String>()
        Simulator { typed -> asked.add(typed); listOf("abc") }.type("abc")
        assertEquals(listOf("a"), asked)
    }

    @Test
    fun aBarThatAlwaysShowsTheWordCostsOneKeyAndOneTap() {
        assertEquals(TypingCost(1, 1, true), Simulator { listOf("merhaba") }.type("merhaba"))
    }

    @Test
    fun actionsCountTheSpaceUnlessATapCanSupplyIt() {
        val cost = TypingCost(keys = 2, taps = 1, endedWithTap = true)
        assertEquals(4, cost.actions(tapAddsSpace = false))
        assertEquals(3, cost.actions(tapAddsSpace = true))
        assertEquals(4, TypingCost(3, 0, false).actions(tapAddsSpace = true))
    }

    @Test
    fun withoutPrefixTapsOnlyASlotThatIsTheWholeWordIsTapped() {
        // An ordinary keyboard ends the word on every tap, so tapping "ab" on the way to
        // "abcd" is not possible there.
        val bar = mapOf("a" to listOf("ab"), "abc" to listOf("abcd"))
        val suggest = { typed: String -> bar[typed] ?: emptyList() }
        assertEquals(TypingCost(keys = 3, taps = 1, endedWithTap = true), Simulator(prefixTaps = false, suggest = suggest).type("abcd"))
        assertEquals(TypingCost(keys = 2, taps = 2, endedWithTap = true), Simulator(prefixTaps = true, suggest = suggest).type("abcd"))
    }

    @Test
    fun whenALetterAfterATapStartsTheNextWordTheTypistTapsOnlyIfTapsReachTheWord() {
        // The variant where the keyboard adds the space by itself after tapped words: once a
        // slot is tapped, the next letter belongs to the next word.
        val leadsThere = mapOf("a" to listOf("ab"), "ab" to listOf("abcd"))
        assertEquals(
            TypingCost(keys = 1, taps = 2, endedWithTap = true),
            Simulator(lettersAfterTap = false) { leadsThere[it] ?: emptyList() }.type("abcd"),
        )
        val deadEnd = mapOf("a" to listOf("ab"))
        assertEquals(
            TypingCost(keys = 3, taps = 0, endedWithTap = false),
            Simulator(lettersAfterTap = false) { deadEnd[it] ?: emptyList() }.type("abc"),
        )
        assertEquals(
            TypingCost(keys = 2, taps = 1, endedWithTap = false),
            Simulator(lettersAfterTap = true) { deadEnd[it] ?: emptyList() }.type("abc"),
        )
    }

    @Test
    fun tapsOnlyModeStillFollowsSoftenedForms() {
        // key y, then yap, yapacak, yapacağım by taps alone
        val tapsOnly = Simulator(lettersAfterTap = false) { typed -> engine.suggest(typed).map { it.text } }
        assertEquals(TypingCost(keys = 1, taps = 3, endedWithTap = true), tapsOnly.type("yapacağım"))
    }
}
