package suffixchain.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SentenceLanguageTest {
    private val keys = listOf("tr", "en", "sv")
    private fun fresh() = SentenceLanguage(keys)
    private val top = SentenceLanguage.LIMIT
    private fun settled(key: String) = fresh().also { r -> repeat(top) { r.written(mapOf(key to 200), false) } }
    private fun numbers(r: SentenceLanguage) = keys.map(r::number)

    @Test fun allStartAtOneAndTheFirstLanguageHasTheTie() { val r = fresh(); assertEquals("tr", r.language); assertEquals(listOf(1, 1, 1), numbers(r)) }

    @Test fun aWordGainsWhereItIsCommonAndCostsTheOthers() {
        val r = fresh(); r.written(mapOf("sv" to 146, "en" to 62), false)
        assertEquals(listOf(0, 0, 2), numbers(r))   // tr lacks it: 1 - 2, en has it lower: 1 - 1
        assertEquals("sv", r.language)
    }

    @Test fun wordsWithinThirtyPointsGainTogether() { val r = fresh(); r.written(mapOf("tr" to 127, "sv" to 109), false); assertEquals(listOf(2, 0, 2), numbers(r)); assertEquals("tr", r.language) }

    @Test fun thirtyOnePointsApartIsNotNear() { val r = fresh(); r.written(mapOf("tr" to 140, "sv" to 109), false); assertEquals(0, r.number("sv")) }

    @Test fun aCountOfZeroIsAWordOfTheList() {
        val r = fresh(); r.written(mapOf("en" to 0, "sv" to 214), false); assertEquals(listOf(0, 0, 2), numbers(r))
        val alone = fresh(); alone.written(mapOf("en" to 0), false); assertEquals(listOf(0, 2, 0), numbers(alone))
    }

    @Test fun aLanguageThatHasTheWordLowerLosesOneAndOneThatLacksItTwo() {
        val r = SentenceLanguage(keys); repeat(2) { r.written(mapOf("tr" to 200, "en" to 195), false) }   // tr 3, en 3, sv 0
        r.written(mapOf("sv" to 200, "en" to 100), false)
        assertEquals(listOf(1, 2, 1), numbers(r))
    }

    @Test fun aWordNoLanguageHasChangesNothing() { val r = settled("tr"); r.written(emptyMap(), false); r.written(mapOf("en" to -1), false); assertEquals(listOf(top, 0, 0), numbers(r)) }

    @Test fun aKeyTheKeyboardDoesNotHaveIsNotCounted() { val r = settled("tr"); r.written(mapOf("de" to 200), false); assertEquals(listOf(top, 0, 0), numbers(r)); assertEquals(0, r.number("de")) }

    @Test fun theNumbersStopAtTheLimit() {
        val r = settled("tr"); r.written(mapOf("tr" to 200), false); assertEquals(6, r.number("tr"))
        val four = SentenceLanguage(keys, limit = 4); repeat(9) { four.written(mapOf("tr" to 200), false) }; assertEquals(4, four.number("tr"))
    }

    @Test fun oneForeignWordInsideASentenceDoesNotTurnIt() { val r = settled("tr"); r.written(mapOf("en" to 150), false); assertEquals("tr", r.language); assertEquals(listOf(top - 2, 1, 0), numbers(r)) }

    @Test fun aSentenceInAnotherLanguageIsFollowedFromItsSecondWord() {
        val r = settled("tr"); r.written(mapOf("sv" to 146, "en" to 62), true)   // tr falls to 3, then loses 2: level with sv, which gained alone
        assertEquals(listOf(1, 0, 1), numbers(r)); assertEquals("sv", r.language)
    }

    // The anti-goal of design 7.22, where the sentence starts: `Bugün meeting var mı` in an empty box.
    @Test fun oneForeignWordAsASentencesSecondWordDoesNotTurnIt() {
        val r = settled("tr"); r.written(mapOf("tr" to 180), true)   // tr falls to 3, then gains: 4
        r.written(mapOf("en" to 150), false)                         // a word Turkish lacks: tr 2, en 1
        assertEquals(listOf(2, 1, 0), numbers(r)); assertEquals("tr", r.language)
    }

    // `Okay ben de geliyorum`: the first word is far more common in English, and Turkish has it too.
    @Test fun aSentenceWhoseFirstWordTheOldLanguageHasAsARarerWordStaysForOneMoreWord() {
        val r = settled("tr"); r.written(mapOf("en" to 170, "tr" to 90), true)
        assertEquals(listOf(2, 1, 0), numbers(r)); assertEquals("tr", r.language)
    }

    @Test fun withoutTheFallItTakesTwoWords() {
        val r = SentenceLanguage(keys, startFall = null); repeat(top) { r.written(mapOf("tr" to 200), false) }
        r.written(mapOf("sv" to 146, "en" to 62), true); assertEquals("tr", r.language)
        r.written(mapOf("sv" to 194), false); assertEquals("sv", r.language)   // level at 2: the tie goes to the one that last gained alone
    }

    @Test fun theFallComesEvenWhenTheFirstWordIsOfNoList() { val r = settled("tr"); r.written(emptyMap(), true); assertEquals(3, r.number("tr")) }

    @Test fun aTieGoesToTheLanguageThatLastGainedAlone() {
        val r = fresh(); r.written(mapOf("en" to 150, "sv" to 10, "tr" to 10), false)   // en 2, tr 0, sv 0
        r.written(mapOf("sv" to 150, "en" to 10), false)                                // sv 1, en 1, tr 0
        assertEquals("sv", r.language)
    }

    @Test fun aTieWithoutThatLanguageGoesByTheKeyboardsOrder() {
        val r = fresh(); r.written(mapOf("en" to 150, "tr" to 10, "sv" to 10), false)   // en 2, tr 0, sv 0
        r.written(mapOf("tr" to 150, "sv" to 150), false)                               // tr 1, sv 1, en 0
        assertEquals("tr", r.language)
    }

    @Test fun eachAppKeepsItsNumbers() {
        val r = fresh(); r.enter("one"); repeat(3) { r.written(mapOf("tr" to 200), false) }
        r.enter("two"); assertEquals(listOf(1, 1, 1), numbers(r)); assertEquals("tr", r.language)
        repeat(2) { r.written(mapOf("en" to 200), false) }; assertEquals("en", r.language)
        r.enter("one"); assertEquals(4, r.number("tr")); assertEquals("tr", r.language)
        r.enter("two"); assertEquals("en", r.language)
    }

    @Test fun anAppNotSeenBeforeGetsTheTieOfTheAppJustLeft() { val r = fresh(); r.enter("one"); r.written(mapOf("sv" to 200), false); r.enter("new"); assertEquals("sv", r.language) }

    @Test fun enteringTheSameAppAgainChangesNothing() { val r = fresh(); r.enter("one"); r.written(mapOf("en" to 200), false); r.enter("one"); assertEquals(2, r.number("en")) }

    @Test fun anAppWithoutANameIsNotRemembered() {
        val r = fresh(); r.enter(null); r.written(mapOf("en" to 200), false); r.enter("one"); r.enter(null)
        assertEquals(listOf(1, 1, 1), numbers(r))
    }

    @Test fun anAppThatMayNotBeKeptLeavesItsStoredNumbersAlone() {
        val r = fresh(); r.enter("one"); r.written(mapOf("tr" to 200), false); r.enter("two"); r.enter("one")
        r.written(mapOf("en" to 200), false); r.written(mapOf("en" to 200), false); r.enter("two", keep = false)
        r.enter("one"); assertEquals("tr", r.language)
    }

    @Test fun theSameAppEnteredWithoutKeepingGoesBackToWhatItHadStored() {
        val r = fresh(); r.enter("one"); r.written(mapOf("tr" to 200), false); r.enter("one")   // the same app, another box: stored
        repeat(2) { r.written(mapOf("en" to 200), false) }; assertEquals("en", r.language)
        r.enter("one", keep = false); assertEquals("tr", r.language); assertEquals(listOf(2, 0, 0), numbers(r))
    }

    @Test fun theMemoryGoesToTextAndBack() {
        val r = fresh(); r.enter("one"); repeat(3) { r.written(mapOf("sv" to 200), false) }; r.enter("two")
        val again = SentenceLanguage(keys, stored = r.stored()); again.enter("one")
        assertEquals("sv", again.language); assertEquals(r.also { it.enter("one") }.number("sv"), again.number("sv"))
        assertEquals(4, again.number("sv"))
    }

    @Test fun theTextHoldsTheAppThatIsOpenUnlessItMayNotBeKept() {
        val r = fresh(); r.enter("one"); r.written(mapOf("tr" to 200), false); r.enter("two"); r.enter("one")
        repeat(2) { r.written(mapOf("en" to 200), false) }
        val with = SentenceLanguage(keys, stored = r.stored()); with.enter("one"); assertEquals("en", with.language)
        val without = SentenceLanguage(keys, stored = r.stored(current = false)); without.enter("one"); assertEquals("tr", without.language)
    }

    @Test fun theTieOfAnAppIsStoredWithIt() {
        val r = fresh(); r.enter("one"); r.written(mapOf("en" to 150, "sv" to 10, "tr" to 10), false); r.written(mapOf("sv" to 150, "en" to 10), false)
        val again = SentenceLanguage(keys, stored = r.stored()); again.enter("one")
        assertEquals(listOf(0, 1, 1), numbers(again)); assertEquals("sv", again.language)
    }

    @Test fun garbledMemoryIsDropped() {
        val r = fresh(); r.enter("one"); repeat(3) { r.written(mapOf("sv" to 200), false) }; r.enter("two"); r.written(mapOf("en" to 200), false)
        val whole = r.stored()
        val cutInHalf = whole.substring(0, whole.length / 2)
        val aboveTheLimit = whole.replace('4', '9')
        assertTrue(aboveTheLimit != whole)
        for (text in listOf("", "x", "one\ttr=9", cutInHalf, whole.dropLast(1), aboveTheLimit, whole.replace("sv", "sv\tsv"), "\u0000\n\n\t\t\t")) {
            val again = SentenceLanguage(keys, stored = text); again.enter("one")
            assertEquals(listOf(1, 1, 1), numbers(again), "for a text of ${text.length} characters")
        }
    }

    @Test fun memoryOfOtherLanguagesIsDropped() {
        val r = SentenceLanguage(listOf("tr", "de")); r.enter("one"); r.written(mapOf("de" to 200), false); r.enter("two")
        val other = SentenceLanguage(keys, stored = r.stored()); other.enter("one"); assertEquals(1, other.number("tr"))
        val order = SentenceLanguage(listOf("en", "tr", "sv"), stored = settledInOne().stored()); order.enter("one"); assertEquals(1, order.number("tr"))
    }

    private fun settledInOne() = fresh().also { r -> r.enter("one"); repeat(4) { r.written(mapOf("tr" to 200), false) } }

    @Test fun memoryMadeWithAnotherLimitIsDroppedWhenItsNumbersAreTooHigh() {
        val higher = SentenceLanguage(keys, limit = top + 2); higher.enter("one"); repeat(top + 2) { higher.written(mapOf("tr" to 200), false) }
        val ours = SentenceLanguage(keys, stored = higher.stored()); ours.enter("one"); assertEquals(1, ours.number("tr"))
    }

    @Test fun onlyTheLastTwoHundredAppsAreRemembered() {
        val r = fresh(); for (i in 0..SentenceLanguage.APPS + 1) { r.enter("app$i"); r.written(mapOf("en" to 200), false) }
        r.enter("app0"); assertEquals(1, r.number("en"))
        val late = fresh(); for (i in 0..SentenceLanguage.APPS + 1) { late.enter("app$i"); late.written(mapOf("en" to 200), false) }
        late.enter("app5"); assertEquals(2, late.number("en"))
    }

    // A private tab's second box, or every box where nothing is ever kept: the reading still follows the typing (design 7.22).
    @Test fun aBoxWithoutLearningAfterAnotherOfTheSameAppKeepsTheReading() {
        val r = fresh(); r.enter("one"); repeat(3) { r.written(mapOf("tr" to 200), false) }   // tr 4
        r.enter("one", keep = true, nextKeeps = false)                                        // a private box opens: the reading goes on
        repeat(3) { r.written(mapOf("sv" to 200), false) }; assertEquals(listOf(0, 0, 3), numbers(r))
        r.enter("one", keep = false, nextKeeps = false)                                       // its next box
        assertEquals(listOf(0, 0, 3), numbers(r)); assertEquals("sv", r.language)
        r.written(mapOf("sv" to 200), false)
        r.enter("one", keep = false, nextKeeps = true)                                        // a box that is kept again: what the app had stored
        assertEquals(listOf(4, 0, 0), numbers(r)); assertEquals("tr", r.language)
    }

    @Test fun anAppWithoutLearningEnteredFromAnotherStartsFromWhatItHadStored() {
        val r = fresh(); r.enter("one"); repeat(3) { r.written(mapOf("tr" to 200), false) }; r.enter("two"); r.written(mapOf("en" to 200), false)
        r.enter("one", keep = true, nextKeeps = false); assertEquals(listOf(4, 0, 0), numbers(r))
    }

    // What is in memory while the typing history is cleared was typed before: the reading keeps following, nothing of it is kept.
    @Test fun forgetDropsWhatIsStoredAndLeavesTheOpenNumbers() {
        val r = fresh(); r.enter("one"); repeat(top) { r.written(mapOf("en" to 200), false) }
        r.forget(); assertEquals("en", r.language); assertEquals(listOf(0, top, 0), numbers(r))
        r.enter("one"); assertEquals(listOf(1, 1, 1), numbers(r))   // a box that is kept: nothing is stored for the app
    }

    @Test fun whatWasTypedBeforeForgetIsNotKeptByTheNextBox() {
        val r = fresh(); r.enter("one"); repeat(2) { r.written(mapOf("en" to 200), false) }; r.forget()
        assertEquals(SentenceLanguage(keys).stored(), r.stored())            // the open app is not in the text
        r.enter("two"); assertEquals(false, r.stored().contains("one"))      // nor is it remembered when it is left
        r.enter("one"); assertEquals(listOf(1, 1, 1), numbers(r))
    }

    @Test fun aBoxWithoutLearningAfterForgetKeepsTheReading() {
        val r = fresh(); r.enter("one"); repeat(2) { r.written(mapOf("en" to 200), false) }
        r.forget(); r.enter("one", keep = false, nextKeeps = false); assertEquals("en", r.language); assertEquals(3, r.number("en"))
    }

    @Test fun forgetLeavesNoAppInTheText() {
        val r = settledInOne(); r.enter("two"); r.forget()
        val again = SentenceLanguage(keys, stored = r.stored()); again.enter("one"); assertEquals(listOf(1, 1, 1), numbers(again))
    }

    @Test fun commonInNamesTheLanguagesNearTheHighestCount() {
        assertEquals(setOf("en"), SentenceLanguage.commonIn(mapOf("tr" to 121, "en" to 200, "sv" to 135)))
        assertEquals(setOf("tr", "sv"), SentenceLanguage.commonIn(mapOf("tr" to 127, "sv" to 109, "en" to -1)))
        assertEquals(emptySet(), SentenceLanguage.commonIn(emptyMap()))
        assertEquals(emptySet(), SentenceLanguage.commonIn(mapOf("en" to -1)))
        assertEquals(setOf("tr", "en", "sv"), SentenceLanguage.commonIn(mapOf("tr" to 121, "en" to 200, "sv" to 135), near = 80))
    }

    @Test fun thePacksCountsComeOntoTheScale() {
        assertEquals(222, PackScale.of(6_000_000, 6_000_000)); assertEquals(212, PackScale.of(3_000_000, 6_000_000))
        assertEquals(1, PackScale.of(1, 6_000_000)); assertEquals(-1, PackScale.of(0, 6_000_000)); assertEquals(60, PackScale.of(0, 6_000_000, knownOtherwise = true))
        assertTrue(PackScale.of(50_000, 6_000_000) in 148..154)
        assertEquals(255, PackScale.of(600_000_000, 6_000_000)); assertEquals(-1, PackScale.of(5, 0))
    }
}
