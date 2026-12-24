package suffixchain.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Design 7.27: a word of two or three letters with one key beside the meant one. All words here are made up as typing; the lists are small maps. */
class ShortWordTest {
    private val rule = MadeUpKeys.rule.withShortWords()
    private val list = mapOf("to" to 250, "in" to 240, "on" to 230, "the" to 255, "ob" to 160, "tip" to 120)

    private fun count(words: Map<String, Int>): (String) -> Int = { words[it] ?: -1 }

    /** [typed] with the letter at each index of [leans] touched that share of the way towards the named key. */
    private fun fix(
        typed: String, vararg leans: Pair<Int, Pair<Char, Double>>, words: Map<String, Int> = list, rule: FixRule = this.rule, kept: Int = 0,
        facts: ShortWord.Facts = ShortWord.Facts(),
    ): String? {
        val touches = leans.associate { (index, lean) -> index to MadeUpKeys.towards(typed[index].lowercaseChar(), lean.first, lean.second) }
        return ShortWord.fix(typed, MadeUpKeys.meantOf(typed, touches, rule, kept), facts, count(words))
    }

    @Test
    fun lettersTheOwnerTookBackOrTheEngineKeepsOrHasAFixForStay() {
        assertNull(fix("ti", 1 to ('o' to 0.3), facts = ShortWord.Facts(leftAlone = true)))
        assertNull(fix("ti", 1 to ('o' to 0.3), facts = ShortWord.Facts(keptAsTyped = true)))
        assertNull(fix("ti", 1 to ('o' to 0.3), facts = ShortWord.Facts(engineDecides = true)))
    }

    @Test
    fun aNameTypedWithItsCapitalStays() {
        // the list has the letters with a capital only: typed so, it is that entry; typed small, it is no word
        val names = list + ("Ti" to 90)
        assertNull(fix("Ti", 1 to ('o' to 0.3), words = names))
        assertEquals("to", fix("ti", 1 to ('o' to 0.3), words = names))
    }

    @Test
    fun aKeyBesideIsReadWhereTheTouchLeansTowardsIt() {
        assertEquals("to", fix("ti", 1 to ('o' to 0.3)))
        assertEquals("the", fix("thr", 2 to ('e' to 0.3)))
    }

    @Test
    fun aTouchInTheMiddleOfItsKeyIsNotRead() = assertNull(fix("ti"))

    @Test
    fun aTouchThatLeansLessThanAQuarterOfTheWayIsNotRead() {
        assertNull(fix("ti", 1 to ('o' to 0.2)))
        assertEquals("to", fix("ti", 1 to ('o' to 0.26)))
    }

    @Test
    fun aTouchThatLeansToAnotherKeyIsNotRead() = assertNull(fix("ti", 1 to ('u' to 0.4)))

    @Test
    fun lettersThatAreAWordOfTheSentencesLanguageStay() = assertNull(fix("ti", 1 to ('o' to 0.3), words = list + ("ti" to 0)))

    @Test
    fun onlyACommonWordIsWritten() {
        assertNull(fix("ti", 1 to ('o' to 0.3), words = mapOf("to" to 149)))
        assertEquals("to", fix("ti", 1 to ('o' to 0.3), words = mapOf("to" to 150)))
        assertEquals(150, FixRule.KEYBOARD.shortWordCount)
    }

    @Test
    fun ofTwoCandidatesTheMoreCommonIsWritten() {
        assertEquals("in", fix("ib", 0 to ('o' to 0.3), 1 to ('n' to 0.3)))
        assertEquals("ob", fix("ib", 0 to ('o' to 0.3), 1 to ('n' to 0.3), words = mapOf("ob" to 250, "in" to 240)))
    }

    @Test
    fun onlyTwoAndThreeLettersAreAsked() {
        assertNull(fix("tipd", 3 to ('s' to 0.3), words = mapOf("tips" to 250)))
        assertNull(fix("y", 0 to ('t' to 0.3), words = mapOf("t" to 250)))
        assertNull(fix("t1", 1 to ('o' to 0.3)))
    }

    @Test
    fun aFirstCapitalIsReadAndACapitalBehindItIsNot() {
        assertEquals("to", fix("Ti", 1 to ('o' to 0.3)))
        assertNull(fix("tI", 1 to ('o' to 0.3)))
        // the list has the typed letters in small letters: a word
        assertNull(fix("Ti", 1 to ('o' to 0.3), words = list + ("ti" to 3)))
    }

    @Test
    fun theLettersOfATappedFormAreNotReplaced() = assertNull(fix("ti", 1 to ('o' to 0.3), kept = 2))

    @Test
    fun underARuleWithoutItNothingIsRead() = assertNull(fix("ti", 1 to ('o' to 0.3), rule = MadeUpKeys.rule))
}
