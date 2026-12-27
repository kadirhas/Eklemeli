package suffixchain.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Design 7.29: two neighbouring letters typed in the wrong order. All words here are made up as typing; the pack is a small map. */
class SwappedLettersTest {
    private val rule = MadeUpKeys.rule.withSwappedLetters()
    private val pack = mapOf("bugün" to 5000L, "geliyorum" to 800L, "kitap" to 300L, "katip" to 250L, "nadir" to 40L, "elma" to 900L)

    private fun fix(typed: String, words: Map<String, Long> = pack, rule: FixRule = this.rule, facts: SwappedLetters.Facts = SwappedLetters.Facts()) =
        SwappedLetters.fix(typed, rule, facts) { words[it] ?: 0L }

    @Test
    fun twoNeighbouringLettersInTheWrongOrderAreReadAsTheCommonWord() {
        assertEquals("bugün", fix("buügn"))
        assertEquals("bugün", fix("ubgün")) // the first two letters as well
        assertEquals("geliyorum", fix("geliyroum"))
        assertEquals("elma", fix("elam")) // the last two
    }

    @Test
    fun theWordIsGivenInSmallLetters() {
        assertEquals("bugün", fix("Buügn"))
    }

    @Test
    fun lettersFurtherApartOrMoreThanOnePairStay() {
        assertNull(fix("gubün")) // not neighbours
        assertNull(fix("ubgnü")) // two pairs
    }

    @Test
    fun aWordBelowTheCountStays() {
        assertNull(fix("nadri"))
        assertEquals("nadir", fix("nadri", rule = rule.copy(swappedCount = 40)))
    }

    @Test
    fun fewerThanFourLettersStay() {
        assertNull(fix("lema".take(3), words = pack + ("elm" to 900L)))
        assertNull(fix("oln", words = mapOf("onl" to 900L)))
    }

    @Test
    fun twoSwapsThatAreBothCommonWordsLeaveTheLetters() {
        // "kiatp" is one swap from "kitap" only; "kaitp" from neither; letters one swap from two words stay
        assertEquals("kitap", fix("kiatp"))
        assertNull(fix("abcd", words = mapOf("bacd" to 500L, "abdc" to 500L)))
    }

    @Test
    fun anythingButLettersOrACapitalBehindTheFirstStays() {
        assertNull(fix("bu4gn"))
        assertNull(fix("buü'gn"))
        assertNull(fix("BUÜGN"))
        assertNull(fix("buÜgn"))
    }

    @Test
    fun lettersTheOwnerTookBackOrTheEngineKnowsOrAListHasStay() {
        assertNull(fix("buügn", facts = SwappedLetters.Facts(leftAlone = true)))
        assertNull(fix("buügn", facts = SwappedLetters.Facts(engineKnows = true)))
        assertNull(fix("buügn", facts = SwappedLetters.Facts(wordOfAList = true)))
        assertNull(fix("buügn", facts = SwappedLetters.Facts(sentenceInPackLanguage = false)))
    }

    @Test
    fun theSameLetterTwiceIsNoSwap() {
        assertNull(fix("elllma", words = mapOf("elllma" to 0L, "elma" to 900L)))
    }

    @Test
    fun aRuleWithoutTheSwapAsksNothing() {
        assertNull(fix("buügn", rule = MadeUpKeys.rule))
    }

    @Test
    fun aFirstCapitalIIsReadAsEitherSmallLetter() {
        val words = mapOf("ılık" to 400L, "iyilik" to 900L)
        assertEquals("ılık", fix("Ilık".let { "Ilkı" }, words))
        assertEquals("iyilik", fix("Iyiilk", words)) // typed on keys without the dotted capital
        assertEquals("iyilik", fix("İyiilk", words))
    }

    @Test
    fun aWordThePackHasItselfStaysUnlessTheTurnedWordIsFarMoreCommon() {
        // "kavmi" is a rare word of the pack, "kavim" a common one: both are words
        assertNull(fix("kavmi", mapOf("kavmi" to 12L, "kavim" to 300L)))
        // the pack was counted on text with slips in it: four against fifty thousand is a slip
        assertEquals("geliyorum", fix("geliyroum", mapOf("geliyroum" to 4L, "geliyorum" to 50_000L)))
        assertNull(fix("geliyroum", mapOf("geliyroum" to 4L, "geliyorum" to 50_000L), rule = rule.copy(swappedTimes = 100_000)))
    }

    @Test
    fun theQuestionWordWrittenWithoutItsSpaceStays() {
        val words = mapOf("can" to 9000L, "canım" to 7000L, "göz" to 8000L, "gözüm" to 3000L, "elma" to 900L, "alim" to 300L)
        assertNull(fix("canmı", words)) // "can mı", not "canım"
        assertNull(fix("gözmü", words))
        assertNull(fix("Canmı", words))
        // letters before it that are no word: an ordinary slip
        assertEquals("alim", fix("almi", words))
    }

    // ---- what of the engine's answer holds the rule back ----

    private fun answer(source: PersonalEngine.Source, vararg fixes: PersonalEngine.Fix, typedIsWord: Boolean = false, startIsKnown: Boolean = false, restored: Boolean = false) =
        PersonalEngine.Answer(emptyList(), source, fixes.toList(), typedIsWord = typedIsWord, startIsKnown = startIsKnown, restored = restored)

    @Test
    fun aSearchThatFoundNothingClearKnowsNothing() {
        assertFalse(SwappedLetters.engineKnows(answer(PersonalEngine.Source.NONE), keepsAsTyped = false))
        // words one key away, none of them clear enough to be written
        val neighbour = PersonalEngine.Fix("kalın", 2000, 0.2, true)
        assertFalse(SwappedLetters.engineKnows(answer(PersonalEngine.Source.CORRECTED, neighbour), keepsAsTyped = false))
        // nor a name one key away: letters typed with a capital are searched among the names too
        val nameAKeyAway = PersonalEngine.Fix("Kaan", 500, 0.2, true, changed = 1, changes = setOf(Change.NEIGHBOUR, Change.NAME))
        assertFalse(SwappedLetters.engineKnows(answer(PersonalEngine.Source.CORRECTED, nameAKeyAway), keepsAsTyped = false))
    }

    @Test
    fun whatTheEngineReadsAsItIsHoldsTheRuleBack() {
        assertTrue(SwappedLetters.engineKnows(answer(PersonalEngine.Source.NONE), keepsAsTyped = true))
        assertTrue(SwappedLetters.engineKnows(answer(PersonalEngine.Source.PACK), keepsAsTyped = false))
        assertTrue(SwappedLetters.engineKnows(answer(PersonalEngine.Source.GUESSED_WHOLE), keepsAsTyped = false))
        assertTrue(SwappedLetters.engineKnows(answer(PersonalEngine.Source.CORRECTED, typedIsWord = true), keepsAsTyped = false))
        assertTrue(SwappedLetters.engineKnows(answer(PersonalEngine.Source.CORRECTED, startIsKnown = true), keepsAsTyped = false))
        assertTrue(SwappedLetters.engineKnows(answer(PersonalEngine.Source.CORRECTED, restored = true), keepsAsTyped = false))
        // the typed letters are a name as they are, only the capital and the mark to add
        val nameAsTyped = PersonalEngine.Fix("Ankara'ya", 500, 1.0, true, changed = 0, changes = setOf(Change.NAME))
        assertTrue(SwappedLetters.engineKnows(answer(PersonalEngine.Source.CORRECTED, nameAsTyped), keepsAsTyped = false))
    }

    @Test
    fun aReadingBySpellingAloneDoesNotHoldTheRuleBack() {
        // letters kept as typed only because they begin with a word of another language's list ("fel" in "feldi")
        val guessed = answer(PersonalEngine.Source.GUESSED_PART)
        assertTrue(SwappedLetters.engineKnows(guessed, keepsAsTyped = true))
        assertFalse(SwappedLetters.engineKnows(guessed, keepsAsTyped = true, bySpellingAlone = true))
        // an unfinished chain behind such a stem is not kept as typed, and holds as before
        assertTrue(SwappedLetters.engineKnows(guessed, keepsAsTyped = false))
        // nothing else of the answer yields
        assertTrue(SwappedLetters.engineKnows(answer(PersonalEngine.Source.GUESSED_WHOLE), keepsAsTyped = true, bySpellingAlone = true))
        assertTrue(SwappedLetters.engineKnows(answer(PersonalEngine.Source.LEARNED_STEM), keepsAsTyped = true, bySpellingAlone = true))
        assertTrue(SwappedLetters.engineKnows(answer(PersonalEngine.Source.GUESSED_PART, startIsKnown = true), keepsAsTyped = true, bySpellingAlone = true))
    }

    @Test
    fun overAReadingBySpellingTheTurnedWordMustBeVeryCommon() {
        val words = mapOf("bugün" to 50_000L, "yarın" to 900L)
        val guessed = SwappedLetters.Facts(bySpellingAlone = true)
        assertEquals("bugün", fix("buügn", words, facts = guessed))
        assertNull(fix("yaırn", words, facts = guessed))
        // without such a reading the rule's own number decides
        assertEquals("yarın", fix("yaırn", words))
        assertEquals("yarın", fix("yaırn", words, rule = rule.copy(swappedSpellingCount = 900), facts = guessed))
    }

    @Test
    fun overAReadingBySpellingASecondTurnedWordStillMakesTheLettersStay() {
        // two words a turned pair away, as the rule counts them where nobody reads the letters: the higher number does not pick one
        val words = mapOf("saat" to 4_000L, "asta" to 500L)
        assertNull(fix("sata", words))
        assertNull(fix("sata", words, facts = SwappedLetters.Facts(bySpellingAlone = true)))
        assertEquals("saat", fix("sata", mapOf("saat" to 4_000L, "asta" to 50L), facts = SwappedLetters.Facts(bySpellingAlone = true)))
    }
}
