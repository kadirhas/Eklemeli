package suffixchain.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class FirstSuggestionTest {
    private val borders = mapOf(1 to MadeUpKeys.towards('j', 'h'), 2 to MadeUpKeys.towards('s', 'a'))

    private fun facts(
        typedIsWordOfAList: Boolean = false, engineKnowsTyped: Boolean = false, leftAlone: Boolean = false,
        packSentence: Boolean = false, barInPackLanguage: Boolean = false, typedCount: Int = 0, behindRespelling: Boolean = false,
    ) = FirstSuggestion.Facts(typedIsWordOfAList, engineKnowsTyped, leftAlone, packSentence, barInPackLanguage, typedCount, behindRespelling)

    /** "wjst" touched towards "h" and "a", asked about "what". */
    private fun what(count: Int = 190, rule: FixRule = MadeUpKeys.rule, facts: FirstSuggestion.Facts = facts()) =
        FirstSuggestion.writes("wjst", "what", count, MadeUpKeys.meantOf("wjst", borders, rule), facts)

    @Test
    fun aCommonWordTheTouchesSpeakForIsWritten() {
        val reading = assertNotNull(what())
        assertEquals(2, reading.wrong)
    }

    @Test
    fun aCommonWordTheTouchesDoNotSpeakForStays() =
        assertNull(FirstSuggestion.writes("wjst", "what", 190, MadeUpKeys.meantOf("wjst"), facts()))

    @Test
    fun aRareWordNeedsMoreFromTheTouches() {
        // touched near the borders, the two wrong letters cost about 8 points
        assertNull(what(count = 5))
        assertNotNull(what(count = 60))
        assertNull(what(count = 60, rule = MadeUpKeys.rule.copy(suggestionFloor = 100.0)))
    }

    @Test
    fun oneKeyHitInItsMiddleIsReadForACommonWordOnly() {
        // a wrong key touched in its middle costs about 104 points: the floor is 0, set on the recordings (docs/wp21-notes.md)
        fun asked(count: Int) = FirstSuggestion.writes("wjat", "what", count, MadeUpKeys.meantOf("wjat"), facts())
        assertNotNull(asked(190))
        assertNull(asked(100))
        assertEquals(0.0, FixRule.KEYBOARD.suggestionFloor)
    }

    @Test
    fun behindARespellingAKeyHitInItsMiddleIsReadForTheCommonestWordsOnly() {
        // design 7.26: the typed letters are an entry of a word list in capitals or with a mark, so a touch that
        // does not lean has to be outweighed by more: the score must reach 60, not 0
        fun asked(count: Int, behind: Boolean) =
            FirstSuggestion.writes("wjat", "what", count, MadeUpKeys.meantOf("wjat"), facts(behindRespelling = behind))
        assertNotNull(asked(150, behind = false))
        assertNull(asked(150, behind = true))
        assertNotNull(asked(190, behind = true))
        // a touch that leans towards the word's letter is read as before
        val leaning = MadeUpKeys.meantOf("wjat", mapOf(1 to MadeUpKeys.towards('j', 'h')))
        assertNotNull(FirstSuggestion.writes("wjat", "what", 100, leaning, facts(behindRespelling = true)))
        assertEquals(60.0, FixRule.KEYBOARD.respellingFloor)
    }

    @Test
    fun theScoreIsTheCountLoweredByTheSupport() {
        val rule = MadeUpKeys.rule
        assertEquals(150.0, FirstSuggestion.score(WordReading(1.0, 1, setOf(Change.NEIGHBOUR)), 150, rule), 1e-9)
        assertEquals(149.0, FirstSuggestion.score(WordReading(1 / 1.08, 1, setOf(Change.NEIGHBOUR)), 150, rule), 1e-9)
        assertEquals(148.0, FirstSuggestion.score(WordReading(1 / 1.05 / 1.05, 1, setOf(Change.NEIGHBOUR)), 150, rule.copy(suggestionPoint = 1.05)), 1e-9)
    }

    @Test
    fun aCandidateWithoutACountIsNeverWritten() = assertNull(what(count = 0))

    @Test
    fun inASentenceOfThePackNothingIsWritten() {
        assertNull(what(facts = facts(packSentence = true)))
        assertNull(what(facts = facts(barInPackLanguage = true)))
        val barOnly = MadeUpKeys.rule.copy(suggestionBarSentence = true)
        assertNotNull(what(rule = barOnly, facts = facts(barInPackLanguage = true)))
        assertNull(what(rule = barOnly, facts = facts(packSentence = true)))
        val any = MadeUpKeys.rule.copy(suggestionAnySentence = true)
        assertNotNull(what(rule = any, facts = facts(packSentence = true, barInPackLanguage = true)))
    }

    @Test
    fun whatTheEngineKnowsOrWasTakenBackStays() {
        assertNull(what(facts = facts(engineKnowsTyped = true)))
        assertNull(what(facts = facts(leftAlone = true)))
        assertNull(what(facts = facts(typedIsWordOfAList = true)))
    }

    @Test
    fun shorterThanThreeStays() {
        val touch = mapOf(1 to MadeUpKeys.towards('r', 'e'))
        assertNull(FirstSuggestion.writes("wr", "we", 190, MadeUpKeys.meantOf("wr", touch), facts()))
        assertNotNull(FirstSuggestion.writes("wr", "we", 190, MadeUpKeys.meantOf("wr", touch, MadeUpKeys.rule.copy(suggestionShortest = 2)), facts()))
    }

    @Test
    fun theRuleSwitchedOffWritesNothing() = assertNull(what(rule = FixRule.KEYBOARD))

    @Test
    fun onlyLettersAndDigitsAreRead() {
        assertNull(FirstSuggestion.writes("wha-t", "what", 190, MadeUpKeys.meantOf("wha-t"), facts()))
        assertNull(FirstSuggestion.writes("123", "the", 190, MadeUpKeys.meantOf("123"), facts()))
    }

    @Test
    fun aKeyBesideIsReadOnlyFromATouch() {
        // no letter has a touch point (a keyboard with real keys, text put in by a program): nothing speaks for "h"
        val untouched = MadeUpKeys.model.reading(emptyList(), MadeUpKeys.rule)
        assertNull(FirstSuggestion.writes("wjat", "what", 190, untouched, facts()))
        assertNull(FirstSuggestion.writes("wjst", "what", 250, untouched, facts()))
        // only the wrong letter lacks its touch point
        val oneMissing = MadeUpKeys.model.reading(listOf(Tap(1.0, 1.0), null, Tap(0.5, 2.0), Tap(4.0, 1.0)), MadeUpKeys.rule)
        assertNull(FirstSuggestion.writes("wjat", "what", 190, oneMissing, facts()))
        // a letter left out is no question of a touch: it is read as before
        assertNotNull(FirstSuggestion.writes("wat", "what", 190, MadeUpKeys.model.reading(emptyList(), MadeUpKeys.rule), facts()))
    }

    @Test
    fun lettersWithADigitBecomeOnlyAWordWithoutOne() {
        // "j" touched towards "h"; the digit stands in the candidate too: a word with a digit is
        // changed only by a fix that leaves no digit in it (design 7.17), whoever names the fix
        val meant = MadeUpKeys.meantOf("wj4t", mapOf(1 to MadeUpKeys.towards('j', 'h')))
        assertNull(FirstSuggestion.writes("wj4t", "wh4t", 190, meant, facts()))
        // the same touch with a letter in the digit's place is read
        assertNotNull(FirstSuggestion.writes("wjat", "what", 190, MadeUpKeys.meantOf("wjat", mapOf(1 to MadeUpKeys.towards('j', 'h'))), facts()))
    }

    @Test
    fun theSameLettersAreNoFix() {
        // only the capital differs: nothing was mistyped
        assertNull(FirstSuggestion.writes("paris", "Paris", 190, MadeUpKeys.meantOf("paris"), facts()))
        // the apostrophe was left out: that is a fix
        assertNotNull(FirstSuggestion.writes("dont", "don't", 190, MadeUpKeys.meantOf("dont"), facts()))
    }

    @Test
    fun aSecondSuggestionCloseBehindHoldsItBack() {
        // "g" touched on its upper edge, as near to "t" as to "y": both words read equally well
        val touch = mapOf(2 to (0.0 to -0.48))
        fun asked(ahead: Double, secondCount: Int) = FirstSuggestion.writes(
            "cag", "cat", 150, MadeUpKeys.meantOf("cag", touch, MadeUpKeys.rule.copy(suggestionAhead = ahead)), facts(), second = "cay" to secondCount,
        )
        assertNull(asked(10.0, 145))
        assertNotNull(asked(10.0, 130))
        assertNotNull(asked(0.0, 145))
        assertNotNull(asked(0.0, 130))
        // a second word the letters cannot be read as holds nothing back
        assertNotNull(
            FirstSuggestion.writes("cag", "cat", 150, MadeUpKeys.meantOf("cag", touch, MadeUpKeys.rule.copy(suggestionAhead = 10.0)), facts(), second = "moon" to 200),
        )
    }

    @Test
    fun aWordOfAnotherListYieldsOnlyOnTheBenchRow() {
        val word = facts(typedIsWordOfAList = true, typedCount = 100)
        val over = MadeUpKeys.rule.copy(suggestionOverWords = true)
        assertNull(what(count = 140, facts = word))
        assertNotNull(what(count = 140, rule = over, facts = word))
        assertNull(what(count = 120, rule = over, facts = word))
        // letters that are no word are written under that row as under the rule
        assertNotNull(what(count = 120, rule = over))
    }
}
