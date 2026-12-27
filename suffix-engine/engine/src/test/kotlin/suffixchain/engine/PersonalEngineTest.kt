package suffixchain.engine

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PersonalEngineTest {
    private var now = 0L
    private val english = setOf("branch", "push", "kin", "bran", "the")
    private val isEnglish: (String) -> Boolean = { it in english }
    private fun personal(table: PersonalTable = PersonalTable()) = PersonalEngine(StemPack.engine(), table, slots = 6, clock = { now })

    private fun PersonalEngine.texts(typed: String, turkishSentence: Boolean = true) =
        suggest(typed, turkishSentence, isEnglish).suggestions.map { it.text }

    private fun PersonalEngine.source(typed: String, turkishSentence: Boolean = true) =
        suggest(typed, turkishSentence, isEnglish).source

    private fun PersonalEngine.type(vararg words: String, turkishSentence: Boolean = true) {
        for (word in words) learn(word, turkishSentence, isEnglish)
    }

    // ---- the user's own forms ----------------------------------------------------------------

    @Test
    fun withAnEmptyTableTheAnswerIsThePacks() {
        val engine = personal()
        assertEquals(StemPack.engine().suggest("gönder").map { it.text }, engine.texts("gönder"))
        assertEquals(PersonalEngine.Source.PACK, engine.source("gönder"))
        assertEquals(PersonalEngine.Source.NONE, engine.source("zzz"))
        assertEquals(PersonalEngine.Source.NONE, engine.source("yap2"))
    }

    @Test
    fun aFormTheUserWroteOnceComesFirst() {
        val engine = personal()
        assertEquals(listOf("gönderdi", "gönderiyor", "gönderdim"), engine.texts("gönder").take(3))
        engine.type("göndereyim")
        assertEquals(listOf("göndereyim", "gönderdi", "gönderiyor"), engine.texts("gönder").take(3))
        assertEquals("göndereyim", engine.texts("gönde")[0])
        // one use does not push the common words aside before half the word is typed
        assertEquals(StemPack.engine().suggest("gönd").map { it.text }, engine.texts("gönd"))
        engine.type("göndereyim")
        assertEquals("göndereyim", engine.texts("g")[0])
    }

    @Test
    fun atMostTwoSlotsGoToTheUsersForms() {
        val engine = personal()
        engine.type("göndereyim", "göndereyim", "gönderir", "gönderir", "gönderir", "gönderdim")
        assertEquals(listOf("gönderir", "göndereyim", "gönderdi"), engine.texts("gönder").take(3))
    }

    @Test
    fun aWordThatCannotBeTakenApartNeedsTwoUses() {
        val engine = personal()
        engine.type("figma")
        assertEquals(PersonalEngine.Source.NONE, engine.source("fig"))
        assertTrue(!engine.keepsAsTyped("figma", true, isEnglish))
        engine.type("figma")
        assertEquals(listOf("figma"), engine.texts("fig"))
        assertEquals(PersonalEngine.Source.OWN_WORD, engine.source("fig"))
        assertTrue(engine.keepsAsTyped("figma", true, isEnglish))
        assertTrue(engine.keepsAsTyped("Figma", false, isEnglish))
    }

    @Test
    fun aWordWrittenWithACapitalKeepsIt() {
        val engine = personal()
        engine.type("Ankara", "Ankara")
        assertEquals(listOf("Ankara"), engine.texts("ank"))
        assertEquals(listOf("Ankara"), engine.topWords(3))
    }

    @Test
    fun singleLettersAndWordsWithOtherSignsAreNotLearned() {
        val table = PersonalTable()
        val engine = personal(table)
        engine.type("a", "yap2", "ali'nin", "e-posta", "")
        assertTrue(table.isEmpty)
        assertEquals(0L, engine.changes)
    }

    // ---- stems from outside the pack ---------------------------------------------------------

    @Test
    fun aForeignWordInATurkishSentenceIsTakenByItsSpellingInBothHarmonies() {
        val engine = personal()
        assertEquals(PersonalEngine.Source.GUESSED_WHOLE, engine.source("branch"))
        // noun step and verb as written (a), then as it may be spoken (e)
        assertEquals(listOf("brancha", "branchladım", "branche", "branchledim"), engine.texts("branch").take(4))
        // the small pack has no "ledim" for ö/ü stems, so that class shows its first verb form
        assertEquals(listOf("pushu", "pushladım", "pushü", "pushle"), engine.texts("push").take(4))
        assertEquals(PersonalEngine.Source.GUESSED_PART, engine.source("brancht"))
        assertEquals(listOf("branchta", "branchte", "branchten"), engine.texts("brancht"))
        assertEquals(listOf("pushla", "pushladı", "pushladım"), engine.texts("pushl").filter { "la" in it }.take(3))
    }

    @Test
    fun aWordKeptOnlyForAStemOfAnotherLanguagesListIsKeptBySpellingAlone() {
        val engine = personal()
        assertTrue(engine.keepsAsTyped("branchten", true, isEnglish))
        assertTrue(engine.keepsBySpellingAlone("branchten", true, isEnglish))
        // not kept at all, so not kept for that reason either
        assertFalse(engine.keepsBySpellingAlone("blanchten", true, isEnglish))
        assertFalse(engine.keepsBySpellingAlone("branchten", false, isEnglish))
        // a stem the user has taught is theirs: the word is kept without any list
        engine.type("branchten")
        assertTrue(engine.keepsAsTyped("branchte", true, isEnglish))
        assertFalse(engine.keepsBySpellingAlone("branchte", true, isEnglish))
    }

    @Test
    fun nothingIsGuessedOutsideATurkishSentenceOrForShortOrUnknownStems() {
        val engine = personal()
        assertEquals(PersonalEngine.Source.NONE, engine.source("branch", turkishSentence = false))
        assertEquals(PersonalEngine.Source.NONE, engine.source("brancht", turkishSentence = false))
        assertEquals(PersonalEngine.Source.NONE, engine.source("blanch"))
        assertEquals(PersonalEngine.Source.NONE, engine.source("branc"))
    }

    @Test
    fun typingAFormOnceTeachesTheStemsHarmony() {
        val table = PersonalTable()
        val engine = personal(table)
        engine.type("branche")
        assertEquals(StemPack.E, table.harmonyOf("branch"))
        assertEquals(PersonalEngine.Source.LEARNED_STEM, engine.source("branch"))
        // the user's own form first, then the class: no back-vowel forms any more
        assertEquals(listOf("branche", "branchledim", "branchle", "branchler"), engine.texts("branch").take(4))
        assertTrue(engine.texts("branch").none { it == "brancha" || it == "branchladım" })
        assertEquals(listOf("branchte", "branchten"), engine.texts("brancht"))
        assertTrue(engine.knows("branchten"))
        assertTrue(engine.knows("Branch"))
        assertTrue(!engine.knows("branchta"))
        // learned stems work in any sentence
        assertEquals(listOf("branchte", "branchten"), engine.texts("brancht", turkishSentence = false))
    }

    @Test
    fun aVerbFormTeachesTheStemToo() {
        val table = PersonalTable()
        val engine = personal(table)
        engine.type("pushladım")
        assertEquals(StemPack.U, table.harmonyOf("push"))
        assertEquals("pushladım", engine.texts("push")[0])
        assertEquals(listOf("pushladım", "pushladı", "pushla"), engine.texts("pushl").take(3).sortedByDescending { it.length })
    }

    @Test
    fun aFormOfALearnedStemIsNotAStemOfItsOwn() {
        val engine = personal()
        engine.type("pushladım", "pushladım")
        assertEquals(emptyList(), engine.texts("pushladım"))
        assertEquals(PersonalEngine.Source.NONE, engine.source("pushladım"))
        engine.type("gönderdim", "gönderdim")
        assertEquals(emptyList(), engine.texts("gönderdim"))
        assertTrue(!engine.keepsAsTyped("pushladımlar", true, isEnglish))
    }

    @Test
    fun aLaterFormInAnotherHarmonyChangesTheStem() {
        val table = PersonalTable()
        val engine = personal(table)
        engine.type("brancha")
        assertEquals(StemPack.A, table.harmonyOf("branch"))
        engine.type("branchten")
        assertEquals(StemPack.E, table.harmonyOf("branch"))
        assertEquals("branchten", engine.texts("branch")[0])
    }

    @Test
    fun aStemIsOnlyLearnedInATurkishSentenceAndNotFromWordsOfThePack() {
        val table = PersonalTable()
        val engine = personal(table)
        engine.type("branche", turkishSentence = false)
        engine.type("yaptım", "blanche")
        assertEquals(-1, table.harmonyOf("branch"))
        assertEquals(-1, table.harmonyOf("yap"))
        assertEquals(-1, table.harmonyOf("blanch"))
        assertEquals(1, table.count("branche"))
    }

    @Test
    fun aWordTheUserWroteBeforeCanBecomeAStem() {
        val table = PersonalTable()
        val engine = personal(table)
        engine.type("slack", "slackte")
        assertEquals(StemPack.E, table.harmonyOf("slack"))
        assertEquals(listOf("slackte", "slackten"), engine.texts("slackt"))
    }

    @Test
    fun aStemWithACompleteChainIsNotCorrected() {
        val engine = personal()
        assertTrue(engine.keepsAsTyped("branchten", true, isEnglish))
        assertTrue(engine.keepsAsTyped("pushladım", true, isEnglish))
        assertTrue(!engine.keepsAsTyped("branchten", false, isEnglish))
        assertTrue(!engine.keepsAsTyped("branchxx", true, isEnglish))
        assertTrue(!engine.keepsAsTyped("blanchten", true, isEnglish))
        assertTrue(!engine.keepsAsTyped("yaptım", true, isEnglish)) // the pack's words are HeliBoard's to judge
        engine.type("branche")
        assertTrue(engine.keepsAsTyped("branchten", false, isEnglish))
    }

    // ---- the automatic space -----------------------------------------------------------------

    @Test
    fun oneDeletedAutomaticSpaceStopsItForAFormThatBarelyHadIt() {
        val engine = personal()
        assertEquals(0.6, engine.endShare("yapacak"), 1e-9)
        engine.type("yapacak")          // tapped, the keyboard added the space
        engine.unlearn("yapacak")       // the user deleted it ...
        engine.spaceWasWrong("yapacak") // ... and went on
        engine.type("yapacaklar")
        assertEquals(3.6 / 8, engine.endShare("yapacak"), 1e-9)
        assertTrue(engine.endShare("yapacak") < 0.5)
    }

    @Test
    fun continuingByATapIsAWeakerSignThanADeletedSpace() {
        val engine = personal()
        engine.type("yapacaklar")
        assertEquals(3.6 / 7, engine.endShare("yapacak"), 1e-9)
        assertTrue(engine.endShare("yapacak") >= 0.5)
        engine.type("yapacaklar")
        assertTrue(engine.endShare("yapacak") < 0.5)
    }

    @Test
    fun endingTheWordThereBringsTheSpaceBack() {
        val engine = personal()
        engine.spaceWasWrong("yapacak")
        engine.type("yapacaklar")
        assertTrue(engine.endShare("yapacak") < 0.5)
        engine.type("yapacak", "yapacak")
        assertEquals(5.6 / 10, engine.endShare("yapacak"), 1e-9)
        assertTrue(engine.endShare("Yapacak") >= 0.5)
    }

    @Test
    fun continuingAFormLowersItsShareAndUnknownFormsHaveNone() {
        val engine = personal()
        assertEquals(1000.0 / 2250, engine.endShare("yap"), 1e-9)
        engine.type("yaptım", "yaptım")
        assertEquals((1000.0 / 2250 * 6) / 8, engine.endShare("yap"), 1e-9)
        assertEquals(0.0, engine.endShare("zzz"))
        assertEquals(0.0, engine.endShare("branche"))
        engine.type("branche")
        assertEquals((1.0 * 6 + 1) / 7, engine.endShare("branche"), 1e-9)
    }

    @Test
    fun aFormOfAStemNobodyTaughtYetHasItsClasssEndShareInATurkishSentence() {
        val engine = personal()
        assertEquals(1.0, engine.endShare("pushladım", true, isEnglish), 1e-9)
        assertEquals(250.0 / 350, engine.endShare("branchler", true, isEnglish), 1e-9)
        assertEquals(0.0, engine.endShare("pushladım", false, isEnglish))
        assertEquals(0.0, engine.endShare("pushladım"))
        assertEquals(0.0, engine.endShare("blanchler", true, isEnglish))
    }

    // ---- found in review ---------------------------------------------------------------------

    @Test
    fun aWholeWordOfAnotherLanguageTeachesNoStem() {
        val words = setOf("the", "then", "branch")
        val table = PersonalTable()
        val engine = PersonalEngine(StemPack.engine(), table, slots = 6, clock = { now })
        // If "branche" is itself a word of the other language, it is that word and teaches
        // nothing about "branch", just as "then" teaches nothing about "the".
        engine.learn("branche", true) { it in words + "branche" }
        assertEquals(-1, table.harmonyOf("branch"))
        engine.learn("branche", true) { it in words }
        assertEquals(StemPack.E, table.harmonyOf("branch"))
        assertEquals(0.0, PersonalEngine(StemPack.engine()).endShare("branche", true) { it in words + "branche" })
    }

    @Test
    fun anOwnWordThatCannotBeTakenApartEndsWhereTheUserEndsIt() {
        val engine = personal()
        assertEquals(0.0, engine.endShare("figma"))
        engine.type("figma", "figma")
        assertEquals(1.0, engine.endShare("figma"))
        engine.spaceWasWrong("figma")
        assertEquals(2.0 / 3, engine.endShare("Figma"), 1e-9)
    }

    @Test
    fun aWordTheUserWritesWithACapitalMayStillBeCorrectedToIt() {
        val engine = personal()
        engine.type("Ankara", "Ankara", "figma", "figma")
        assertTrue(!engine.keepsAsTyped("ankara", true, isEnglish))
        assertTrue(engine.keepsAsTyped("Ankara", true, isEnglish))
        assertTrue(engine.keepsAsTyped("figma", true, isEnglish))
        assertTrue(engine.keepsAsTyped("Figma", true, isEnglish))
    }

    @Test
    fun aHarmonyGroupThePackDoesNotHaveCountsAsUnknown() {
        val table = PersonalTable.read(ByteArrayInputStream("#suffixchain-personal 1\ns\tbranch\t9\nw\tbranche\t2\n".toByteArray()))
        val engine = personal(table)
        assertEquals(PersonalEngine.Source.GUESSED_WHOLE, engine.source("branch"))
        assertTrue(engine.texts("branch").isNotEmpty())
        assertTrue(!engine.knows("branchten"))
        assertEquals(0.0, engine.endShare("branchten"))
    }

    @Test
    fun onlyAnOfferedFormCountsAsAContinuation() {
        val engine = personal()
        assertTrue(engine.continues("yapacak", "Yapacaklar", true, isEnglish))
        assertTrue(!engine.continues("yapacak", "bir", true, isEnglish))
        assertTrue(!engine.continues("yapacak", "yapacak", true, isEnglish))
        assertTrue(!engine.continues("yapacak", "yap2", true, isEnglish))
    }

    // ---- taking back, top words, the file ----------------------------------------------------

    @Test
    fun unlearnTakesBackAWordLearnedInTheLastMinuteOnly() {
        val table = PersonalTable()
        val engine = personal(table)
        engine.type("göndereyim")
        now += 10_000
        engine.unlearn("Göndereyim")
        assertEquals(0, table.count("göndereyim"))
        assertEquals(StemPack.engine().suggest("gönder").map { it.text }, engine.texts("gönder"))
        engine.type("göndereyim")
        now += 61_000
        engine.unlearn("göndereyim")
        assertEquals(1, table.count("göndereyim"))
        engine.unlearn("yaptım") // never learned
        assertEquals(1, table.wordCount)
    }

    @Test
    fun theMostUsedWordsNeedTwoUses() {
        val engine = personal()
        engine.type("ve", "ve", "ve", "ben", "ben", "the", "the", "bir")
        assertEquals(listOf("ve", "ben", "the"), engine.topWords(5))
        assertEquals(listOf("ve"), engine.topWords(1))
    }

    @Test
    fun theTableSurvivesBeingWrittenAndRead() {
        val engine = personal()
        engine.type("branche", "göndereyim", "figma", "figma", "Ankara")
        engine.spaceWasWrong("yapacak")
        val bytes = ByteArrayOutputStream()
        engine.write(bytes)
        val restored = personal(PersonalTable.read(ByteArrayInputStream(bytes.toByteArray())))
        for (typed in listOf("branch", "gönder", "fig", "ank", "brancht")) assertEquals(engine.texts(typed), restored.texts(typed), typed)
        assertEquals(engine.endShare("yapacak"), restored.endShare("yapacak"))
        assertEquals(engine.endShare("branche"), restored.endShare("branche"))
    }

    @Test
    fun aDamagedFileGivesAnEmptyOrPartialTableNeverAnError() {
        fun read(text: String) = PersonalTable.read(ByteArrayInputStream(text.toByteArray()))
        assertTrue(read("").isEmpty)
        assertTrue(read("garbage\nw\tyap\t3\n").isEmpty)
        assertTrue(PersonalTable.read(ByteArrayInputStream(byteArrayOf(0x1f, 0x8b.toByte(), 0, -1, -2))).isEmpty)
        val partial = read("#suffixchain-personal 1\nw\tyap\t3\nw\tbroken\nx\ty\t1\nw\tneg\t-4\ns\tbranch\t1\nw\tcut\t")
        assertEquals(3, partial.count("yap"))
        assertEquals(1, partial.wordCount)
        assertEquals(1, partial.harmonyOf("branch"))
    }

    @Test
    fun clearForgetsEverything() {
        val table = PersonalTable()
        val engine = personal(table)
        engine.type("branche", "göndereyim", "figma", "figma")
        engine.spaceWasWrong("yapacak")
        engine.clear()
        assertTrue(table.isEmpty)
        assertEquals(PersonalEngine.Source.GUESSED_WHOLE, engine.source("branch"))
        assertEquals(0.6, engine.endShare("yapacak"), 1e-9)
        assertEquals(emptyList(), engine.topWords(3))
    }

    @Test
    fun aTableThatGrowsTooLargeDropsItsLeastUsedWords() {
        val table = PersonalTable()
        for (i in 0 until 20000) table.add("w" + i.toString().map { 'a' + (it - '0') }.joinToString(""), 1)
        table.add("yaptım", 5)
        val engine = personal(table)
        engine.type("göndereyim", "göndereyim")
        assertEquals(15001, table.wordCount)
        assertEquals(5, table.count("yaptım"))
        assertEquals(2, table.count("göndereyim"))
    }

    // ---- a wrong letter ----------------------------------------------------------------------

    private fun swaps(vararg pairs: Pair<Char, String>) = LetterSwaps(mapOf(*pairs))
    private val oToP = swaps('o' to "p")

    private fun PersonalEngine.fix(typed: String, s: LetterSwaps, turkishSentence: Boolean = true) =
        suggest(typed, turkishSentence, isEnglish, s)

    @Test
    fun aWrongLetterGetsTheWordItWasMeantAs() {
        val answer = personal().fix("yaoacak", oToP)
        assertEquals(PersonalEngine.Source.CORRECTED, answer.source)
        assertEquals("yapacak", answer.suggestions[0].text)
        assertTrue(answer.suggestions.map { it.text }.containsAll(listOf("yapacaklar", "yapacağım")))
        assertEquals("yapacak", answer.clearFix()?.text)
    }

    @Test
    fun halfWayTheBarFollowsTheChangedLetters() {
        val answer = personal().fix("yaoac", oToP)
        assertEquals(PersonalEngine.Source.CORRECTED, answer.source)
        assertEquals("yapacak", answer.suggestions[0].text)
        assertEquals(null, answer.clearFix()) // "yapac" is not a word
    }

    @Test
    fun theFirstLetterMayBeTheWrongOne() =
        assertEquals("yapacak", personal().fix("tapacak", swaps('t' to "y")).suggestions[0].text)

    @Test
    fun aCorrectWordIsNeverCorrected() {
        val engine = personal()
        val complete = engine.fix("yapacaklar", swaps('r' to "t", 'a' to "e")) // nothing follows it in the pack
        assertEquals(PersonalEngine.Source.NONE, complete.source)
        assertTrue(complete.suggestions.isEmpty() && complete.fixes.isEmpty())
        assertEquals(PersonalEngine.Source.PACK, engine.fix("yapacak", oToP).source)
    }

    @Test
    fun atLeastThreeLetters() {
        val wToE = swaps('w' to "e")
        assertEquals("ben", personal().fix("bwn", wToE).clearFix()?.text)
        assertEquals(PersonalEngine.Source.NONE, personal().fix("bw", wToE).source)
    }

    @Test
    fun aCorrectionThatLandsOnAWordTheUserWritesWithACapitalKeepsIt() {
        val engine = personal()
        engine.type("Figma", "Figma")
        val answer = engine.fix("fihma", swaps('h' to "g"))
        assertEquals(PersonalEngine.Source.CORRECTED, answer.source)
        assertEquals("Figma", answer.suggestions[0].text)
        assertEquals("Figma", answer.clearFix()?.text)
    }

    @Test
    fun onlyInASentenceOfThePacksLanguage() =
        assertEquals(PersonalEngine.Source.NONE, personal().fix("yaoacak", oToP, turkishSentence = false).source)

    @Test
    fun aWordOfAnotherLanguageIsNotCorrected() =
        assertEquals(PersonalEngine.Source.NONE, personal().suggest("bwn", true, { it == "bwn" }, swaps('w' to "e")).source)

    @Test
    fun aWordKeptTwiceIsNoLongerCorrected() {
        val engine = personal()
        engine.type("yaoacak")
        assertEquals("yapacak", engine.fix("yaoacak", oToP).clearFix()?.text) // once is not enough
        engine.type("yaoacak")
        assertEquals(null, engine.fix("yaoacak", oToP).clearFix())
        assertEquals(PersonalEngine.Source.OWN_WORD, engine.fix("yaoa", oToP).source)
    }

    @Test
    fun aCorrectionMayLandOnTheUsersOwnWord() {
        val engine = personal()
        engine.type("figma", "figma")
        val answer = engine.fix("figna", swaps('n' to "m"))
        assertEquals("figma", answer.suggestions[0].text)
        assertEquals("figma", answer.clearFix()?.text)
    }

    @Test
    fun aCorrectionMayLandOnAFormOfALearnedStem() {
        val engine = personal()
        engine.type("branche")
        assertEquals("branchten", engine.fix("branchtwn", swaps('w' to "e")).clearFix()?.text)
    }

    @Test
    fun twoCloseCorrectionsAreBothShownAndTheSpaceLeavesTheWord() {
        val pack = LanguagePack.of("tr", listOf(PackEntry("kal", emptyList(), "kal", 100), PackEntry("kel", emptyList(), "kel", 90)))
        val engine = PersonalEngine(SuffixEngine(pack, EngineOptions(slots = 6)), slots = 6)
        val answer = engine.suggest("kwl", true, { false }, swaps('w' to "ae"))
        assertEquals(listOf("kal", "kel"), answer.suggestions.map { it.text })
        assertEquals(listOf("kal", "kel"), answer.fixes.map { it.text })
        assertEquals(null, answer.clearFix())
        assertEquals("kal", answer.clearFix(FixRule(margin = 1.05))?.text)
    }

    @Test
    fun clearFixNeedsTheMargin() {
        fun answer(vararg scores: Long) =
            PersonalEngine.Answer(emptyList(), PersonalEngine.Source.CORRECTED, scores.mapIndexed { i, s -> PersonalEngine.Fix("w$i", s, 1.0, true) }, unknownTail = 5)
        assertEquals("w0", answer(300, 100).clearFix(FixRule(margin = 3.0))?.text)
        assertEquals(null, answer(300, 101).clearFix(FixRule(margin = 3.0)))
        assertEquals("w0", answer(5).clearFix(FixRule(margin = 3.0))?.text)
        assertEquals(null, answer().clearFix(FixRule(margin = 3.0)))
    }

    @Test
    fun theLettersAfterTheLongestKnownStartAreCounted() {
        assertEquals(5, personal().fix("yaoacak", oToP).unknownTail) // "ya" begins words, "yao" does not
        assertEquals(1, personal().fix("yapacaklat", swaps('t' to "r")).unknownTail)
    }

    @Test
    fun theSpaceLeavesAWordWhoseUnknownPartIsShort() {
        val answer = PersonalEngine.Answer(emptyList(), PersonalEngine.Source.CORRECTED, listOf(PersonalEngine.Fix("a", 5, 1.0, true)), unknownTail = 1)
        assertEquals(null, answer.clearFix(FixRule(tail = 1)))
        assertEquals("a", answer.clearFix(FixRule(tail = 0))?.text)
    }

    @Test
    fun theUsersOwnWordsDoNotPushTheRightVersionAside() {
        val pack = LanguagePack.of("tr", listOf(PackEntry("yapacak", emptyList(), "yapacak", 500), PackEntry("yakacak", emptyList(), "yakacak", 50)))
        val engine = PersonalEngine(SuffixEngine(pack, EngineOptions(slots = 6)), slots = 6, clock = { now })
        repeat(2) { engine.learn("yapacakmış", true) { false } }
        // "yapac" leads with the user's word (counted 2), but the pack passes 500 times through it
        val answer = engine.suggest("yaoac", true, { false }, swaps('o' to "pk"))
        assertEquals(listOf("yapacakmış", "yapacak"), answer.suggestions.take(2).map { it.text })
    }

    @Test
    fun lettersThatBeginAWordOnlyBeyondTheStepLimitAreNotCorrected() {
        val pack = LanguagePack.of(
            "tr",
            listOf(PackEntry("kal", emptyList(), "kal", 100), PackEntry("kal", listOf("A", "B"), "kalabc", 50), PackEntry("kela", emptyList(), "kela", 100)),
        )
        val engine = PersonalEngine(SuffixEngine(pack, EngineOptions(slots = 6, maxSteps = 1)), slots = 6, clock = { now })
        // "kala" begins "kalabc", two steps away, so the bar has nothing; it is still not a typo for "kela"
        assertEquals(PersonalEngine.Source.NONE, engine.suggest("kala", true, { false }, swaps('a' to "e")).source)
    }

    @Test
    fun capitalsDoNotMatter() {
        assertEquals("yapacak", personal().fix("Yaoacak", oToP).suggestions[0].text)
        assertEquals("yapacak", personal().fix("YAOACAK", oToP).clearFix()?.text)
    }

    @Test
    fun onlyLettersAreCorrected() {
        assertEquals(PersonalEngine.Source.NONE, personal().fix("yao2", oToP).source)
        assertEquals(PersonalEngine.Source.NONE, personal().fix("o".repeat(65), oToP).source)
    }

    // ---- removing a word ---------------------------------------------------------------------

    @Test
    fun aRemovedWordHasToBeWrittenTwiceAgain() {
        val engine = personal()
        engine.type("figma", "figma")
        assertEquals("figma", engine.texts("fig")[0])
        engine.forget("figma")
        assertEquals(PersonalEngine.Source.NONE, engine.source("fig"))
        engine.type("figma")
        assertEquals(PersonalEngine.Source.NONE, engine.source("fig"))
        engine.type("figma")
        assertEquals("figma", engine.texts("fig")[0])
    }

    @Test
    fun removingCoversEveryCapitalisation() {
        val table = PersonalTable()
        val engine = personal(table)
        engine.type("Figma", "figma", "Figma")
        engine.forget("FİGMA") // "figma" in capitals by Turkish rules; "FIGMA" would be "fıgma"
        assertEquals(0, table.count("Figma") + table.count("figma"))
        assertTrue(engine.topWords(5).isEmpty())
    }

    @Test
    fun removingAPackFormOnlyDropsTheUsersCounts() {
        val engine = personal()
        engine.type("göndereyim")
        engine.forget("göndereyim")
        assertEquals(StemPack.engine().suggest("gönder").map { it.text }, engine.texts("gönder"))
    }

    @Test
    fun aRemovedWordThatWasLearnedAsAStemIsGone() {
        val engine = personal()
        engine.type("yaoacak", "yaoacaklar") // the second teaches "yaoacak" as a stem
        assertTrue(engine.knows("yaoacak"))
        engine.forget("yaoacak")
        assertFalse(engine.knows("yaoacak"))
        assertEquals("yapacak", engine.fix("yaoacak", oToP).clearFix()?.text)
    }

    @Test
    fun removingAnUnknownWordChangesNothing() {
        val engine = personal()
        val before = engine.changes
        engine.forget("zzz")
        assertEquals(before, engine.changes)
        engine.type("figma")
        engine.forget("figma")
        assertTrue(engine.changes > before + 1)
    }

    // ---- several wrong letters, and where the taps landed ---------------------------------------

    private fun meant(rule: FixRule, vararg at: Pair<Int, List<LetterGuess>>) = object : Meant {
        private val byIndex = mapOf(*at)
        override fun at(index: Int, typed: Char) = byIndex[index] ?: emptyList()
        override val rule = rule
    }

    private fun guess(letter: Char, support: Double) = listOf(LetterGuess(letter, support))
    private val twoLetters = FixRule(twoWrongFrom = 6)

    private fun packOf(vararg words: Pair<String, Long>) = PersonalEngine(
        SuffixEngine(LanguagePack.of("tr", words.map { PackEntry(it.first, emptyList(), it.first, it.second) }), EngineOptions(slots = 6)),
        slots = 6, clock = { now },
    )

    private fun PersonalEngine.ask(typed: String, meant: Meant) = suggest(typed, true, isEnglish, meant)

    @Test
    fun twoWrongLettersAreFixed() {
        val answer = personal().ask("yaoacaklsr", meant(twoLetters, 2 to guess('p', 0.5), 8 to guess('a', 0.5)))
        assertEquals(PersonalEngine.Source.CORRECTED, answer.source)
        assertEquals("yapacaklar", answer.clearFix()?.text)
        assertEquals(0.25, answer.fixes[0].support, 1e-9)
        assertTrue(answer.fixes[0].held)
    }

    @Test
    fun twoWrongLettersAnywhere() {
        val engine = personal()
        assertEquals("yapacaklar", engine.ask("yaoscaklar", meant(twoLetters, 2 to guess('p', 0.5), 3 to guess('a', 0.5))).clearFix()?.text)
        assertEquals("yapacaklar", engine.ask("tapacaklat", meant(twoLetters, 0 to guess('y', 0.5), 9 to guess('r', 0.5))).clearFix()?.text)
    }

    @Test
    fun shortWordsGetOnlyOneWrongLetter() {
        val engine = personal()
        val at = arrayOf(2 to guess('p', 0.5), 3 to guess('t', 0.5))
        assertEquals(PersonalEngine.Source.NONE, engine.ask("yaoyı", meant(twoLetters, *at)).source)
        assertEquals("yaptı", engine.ask("yaoyı", meant(FixRule(twoWrongFrom = 5), *at)).clearFix()?.text)
    }

    @Test
    fun aThirdWrongLetterNeedsItsOwnLength() {
        val engine = personal()
        val at = arrayOf(0 to guess('y', 0.5), 2 to guess('p', 0.5), 9 to guess('r', 0.5))
        assertEquals(PersonalEngine.Source.NONE, engine.ask("taoacaklat", meant(twoLetters, *at)).source)
        val answer = engine.ask("taoacaklat", meant(FixRule(twoWrongFrom = 6, threeWrongFrom = 9), *at))
        assertEquals("yapacaklar", answer.clearFix()?.text)
        assertEquals(0.125, answer.fixes[0].support, 1e-9)
    }

    @Test
    fun theTapPicksBetweenTwoFixes() {
        val engine = packOf("yapan" to 300L, "yalan" to 3000L)
        val nearP = engine.ask("yaoan", meant(FixRule(), 2 to listOf(LetterGuess('p', 0.9), LetterGuess('l', 0.01))))
        assertEquals(listOf("yapan", "yalan"), nearP.fixes.map { it.text })
        assertEquals("yapan", nearP.suggestions[0].text)
        assertEquals("yapan", nearP.clearFix()?.text)
        val nearL = engine.ask("yaoan", meant(FixRule(), 2 to listOf(LetterGuess('l', 0.9), LetterGuess('p', 0.01))))
        assertEquals("yalan", nearL.clearFix()?.text)
        // where the tap says nothing, the more common word leads but not clearly enough for the space
        val between = engine.ask("yaoan", meant(FixRule(), 2 to listOf(LetterGuess('l', 0.2), LetterGuess('p', 0.9))))
        assertEquals("yalan", between.fixes[0].text)
        assertEquals(null, between.clearFix())
    }

    @Test
    fun aRareWordNeedsTheTapACommonOneDoesNot() {
        val engine = packOf("yapacak" to 36000L, "tanırdım" to 37L)
        val floor = FixRule(floor = 10.0)
        // a tap in the middle of the key: the common word is still written, the rare one is only offered
        assertEquals("yapacak", engine.ask("yaoacak", meant(floor, 2 to guess('p', 0.001))).clearFix()?.text)
        val rare = engine.ask("tanırdık", meant(floor, 7 to guess('m', 0.001)))
        assertEquals("tanırdım", rare.suggestions[0].text)
        assertEquals(null, rare.clearFix())
        // a tap at the border
        assertEquals("tanırdım", engine.ask("tanırdık", meant(floor, 7 to guess('m', 0.9))).clearFix()?.text)
    }

    @Test
    fun theUsersOwnWordIsNotHeldToTheFloor() {
        val engine = personal()
        engine.type("Figma", "Figma")
        val answer = engine.ask("fihma", meant(FixRule(floor = 10.0), 2 to guess('g', 0.001)))
        assertEquals("Figma", answer.clearFix()?.text)
        assertFalse(answer.fixes[0].held)
    }

    @Test
    fun aFormOfALearnedStemIsNotHeldToTheFloor() {
        val engine = personal()
        engine.type("branche")
        assertEquals("branchten", engine.ask("branchtwn", meant(FixRule(floor = 10.0), 7 to guess('e', 0.001))).clearFix()?.text)
    }

    @Test
    fun twoWrongLettersMayLandOnTheUsersOwnWord() {
        val engine = personal()
        engine.type("kubernetes", "kubernetes")
        assertEquals("kubernetes", engine.ask("kibernwtes", meant(twoLetters, 1 to guess('u', 0.5), 6 to guess('e', 0.5))).clearFix()?.text)
    }

    @Test
    fun twoWrongLettersMayLandOnAFormOfALearnedStem() {
        val engine = personal()
        engine.type("branche")
        assertEquals("branchten", engine.ask("bramchtwn", meant(twoLetters, 3 to guess('n', 0.5), 7 to guess('e', 0.5))).clearFix()?.text)
    }

    @Test
    fun aCompleteWordIsNotChangedByItsTaps() {
        val everyLetter = object : Meant {
            override fun at(index: Int, typed: Char) = "aeıioöuüklmnprt".filter { it != typed }.map { LetterGuess(it, 1.0) }
            override val rule = FixRule(twoWrongFrom = 3)
        }
        val engine = personal()
        for (word in listOf("yapacak", "yapacaklar", "ben", "gönderdim")) {
            val answer = engine.ask(word, everyLetter)
            assertTrue(answer.source != PersonalEngine.Source.CORRECTED, word)
            assertTrue(answer.fixes.isEmpty(), word)
            assertEquals(null, answer.clearFix(), word)
        }
    }

    @Test
    fun aLongWordWithEveryTapNearABorderStaysFast() {
        val word = "abcdefghijklmnoprstuvyzabcdefghijklmnoprstuvyzab" // 48 letters
        assertEquals(48, word.length)
        val variants = word.indices.filter { word[it] != 'z' }.map { word.replaceRange(it, it + 1, "z") to 50L }
        val engine = packOf(word to 100L, *variants.toTypedArray())
        val typed = word.replaceRange(5, 6, "ö").replaceRange(40, 41, "ö")
        val everywhere = object : Meant {
            override fun at(index: Int, typed: Char) = (word[index] + "zabcd").toSet().filter { it != typed }.map { LetterGuess(it, 0.9) }
            override val rule = FixRule(twoWrongFrom = 6, threeWrongFrom = 9)
        }
        assertEquals(word, engine.ask(typed, everywhere).fixes[0].text)
        // The limit is for the search, not for code the JVM has not compiled yet or for a busy PC:
        // warmed up first, then the best of ten.
        repeat(20) { engine.ask(typed, everywhere) }
        val millis = (1..10).minOf {
            val start = System.nanoTime()
            engine.ask(typed, everywhere)
            (System.nanoTime() - start) / 1e6
        }
        assertTrue(millis < 20.0, "took $millis ms")
    }

    @Test
    fun withALetterTableNothingChanged() =
        assertEquals(PersonalEngine.Source.NONE, personal().fix("yaoacaklsr", swaps('o' to "p", 's' to "a")).source)

    @Test
    fun theFloorOnlyHoldsWordsOfThePack() {
        fun answer(held: Boolean) = PersonalEngine.Answer(emptyList(), PersonalEngine.Source.CORRECTED, listOf(PersonalEngine.Fix("a", 100, 0.05, held)), unknownTail = 3)
        assertEquals(null, answer(held = true).clearFix(FixRule(floor = 10.0)))
        assertEquals("a", answer(held = true).clearFix(FixRule(floor = 5.0))?.text)
        assertEquals("a", answer(held = false).clearFix(FixRule(floor = 10.0))?.text)
    }

    // ---- typed letters that begin a known word but are not one -------------------------------------

    private val starts = FixRule(floor = 10.0, startSupport = 0.5)
    private fun startPack() = packOf("geldi" to 5000L, "feldispat" to 20L, "yap" to 1000L, "yapı" to 500L, "kap" to 5000L, "nadir" to 5L, "badire" to 30L)

    @Test
    fun aStartThatIsNotAWordIsFixedWhenTheTapSpeaksForIt() {
        val engine = startPack()
        val answer = engine.ask("feldi", meant(starts, 0 to guess('g', 0.8)))
        val without = engine.suggest("feldi", true, isEnglish)
        assertEquals(PersonalEngine.Source.PACK, answer.source)
        assertEquals(listOf("feldispat"), answer.suggestions.map { it.text })
        assertEquals(without.suggestions, answer.suggestions)
        assertTrue(answer.startIsKnown)
        assertEquals("geldi", answer.clearFix()?.text)
        assertEquals(0.8, answer.fixes[0].support, 1e-9)
    }

    @Test
    fun aStartTypedWithCleanTapsKeepsItsBar() {
        val answer = startPack().ask("feldi", meant(starts, 0 to guess('g', 0.1)))
        assertTrue(answer.fixes.isEmpty())
        assertEquals(null, answer.clearFix())
        assertEquals(listOf("feldispat"), answer.suggestions.map { it.text })
    }

    @Test
    fun aStartNeedsMoreSupportThanTheSearchAsks() {
        val answer = startPack().ask("feldi", meant(starts, 0 to guess('g', 0.3)))
        assertEquals(listOf("geldi"), answer.fixes.map { it.text })
        assertEquals(null, answer.clearFix())
        assertEquals("geldi", answer.clearFix(FixRule(floor = 10.0, startSupport = 0.25))?.text)
    }

    @Test
    fun aRareWordIsNotWrittenOverAStartEither() {
        // "badir" begins "badire"; "nadir" is written 5 times: 5 × 0.9 does not reach the floor
        val answer = startPack().ask("badir", meant(starts, 0 to guess('n', 0.9)))
        assertEquals(listOf("nadir"), answer.fixes.map { it.text })
        assertEquals(null, answer.clearFix())
    }

    @Test
    fun startsAreLeftAloneUnlessTheRuleAsksForThem() {
        val engine = startPack()
        for (answer in listOf(engine.fix("feldi", swaps('f' to "g")), engine.ask("feldi", meant(FixRule(floor = 10.0), 0 to guess('g', 0.9))))) {
            assertFalse(answer.startIsKnown)
            assertTrue(answer.fixes.isEmpty())
            assertEquals(null, answer.clearFix())
        }
    }

    @Test
    fun aCompleteWordThatAlsoBeginsOthersIsLeft() {
        val answer = startPack().ask("yap", meant(starts, 0 to guess('k', 1.0)))
        assertFalse(answer.startIsKnown)
        assertTrue(answer.fixes.isEmpty())
    }

    @Test
    fun aStartThatIsAWordOfAnotherLanguageIsLeft() {
        val answer = startPack().suggest("feldi", true, { it == "feldi" }, meant(starts, 0 to guess('g', 0.9)))
        assertTrue(answer.fixes.isEmpty())
    }

    @Test
    fun aWordOfAnotherLanguageYieldsToAStartFixInASentenceOfThePacksLanguage() {
        val isFeldi: (String) -> Boolean = { it == "feldi" }
        val tap = meant(starts, 0 to guess('g', 0.9))
        val answer = startPack().suggest("feldi", true, isFeldi, tap, packSentence = true)
        assertTrue(answer.startIsKnown)
        assertEquals("geldi", answer.clearFix()?.text)
        // written twice it is the user's word, whatever the sentence
        val engine = startPack()
        repeat(2) { engine.learn("feldi", true, isFeldi) }
        assertTrue(engine.suggest("feldi", true, isFeldi, tap, packSentence = true).fixes.isEmpty())
    }

    @Test
    fun aStartThatOnlyReadsAsAForeignWordWithAnEndingIsStillFixed() {
        // "nete" may be English "net" with a Turkish ending, which nobody has written yet. It also
        // begins a Turkish word, and its tap speaks for "nere": the tap decides.
        val pack = LanguagePack.of(
            "tr",
            StemPack.entries + listOf(PackEntry("netekim", emptyList(), "netekim", 20), PackEntry("nere", emptyList(), "nere", 5000)),
            StemPack.rule,
        )
        val engine = PersonalEngine(SuffixEngine(pack, EngineOptions(slots = 6)), slots = 6, clock = { now })
        val isNet: (String) -> Boolean = { it == "net" }
        assertTrue(engine.keepsAsTyped("nete", true, isNet)) // it does read as "net" with an ending
        val answer = engine.suggest("nete", true, isNet, meant(starts, 2 to guess('r', 0.8)))
        assertTrue(answer.startIsKnown)
        assertEquals("nere", answer.clearFix()?.text)
        // letters that begin nothing Turkish keep the reading: "nett" + ending is left alone
        assertTrue(engine.suggest("nette", true, { it == "nett" }, meant(starts, 3 to guess('r', 0.8))).fixes.isEmpty())
    }

    @Test
    fun aStartIsOnlyFixedInASentenceOfThePacksLanguageAndFromThreeLetters() {
        val engine = packOf("ge" to 10L, "gel" to 5000L, "fel" to 0L + 1, "felç" to 50L, "hele" to 900L, "gele" to 3L, "gelen" to 700L)
        assertTrue(engine.suggest("gele", false, isEnglish, meant(starts, 0 to guess('h', 0.9))).fixes.isEmpty())
        assertTrue(engine.ask("fe", meant(starts, 0 to guess('g', 0.9))).fixes.isEmpty())
    }

    // ---- found by the review of the engine half -------------------------------------------------

    @Test
    fun aLongWordAfterALearnedStemStaysFast() {
        val engine = personal()
        engine.type("branche")
        val typed = "branch" + "xqwzxqwzxqwzxqwzxqwzxqwzxqwzxqwzxqwzxqwz" // 46 letters, no suffix chain
        val everywhere = object : Meant {
            override fun at(index: Int, typed: Char) = "aeıtdnlr".filter { it != typed }.take(6).map { LetterGuess(it, 0.9) }
            override val rule = FixRule(twoWrongFrom = 4, threeWrongFrom = 8)
        }
        engine.ask(typed, everywhere)
        val millis = (1..5).map {
            val start = System.nanoTime()
            engine.ask(typed, everywhere)
            (System.nanoTime() - start) / 1e6
        }.sorted()[2]
        assertTrue(millis < 20.0, "took $millis ms")
    }

    @Test
    fun aFormOfALearnedStemIsStillFoundWithThreeWrongLetters() {
        val engine = personal()
        engine.type("branche")
        val rule = FixRule(twoWrongFrom = 4, threeWrongFrom = 8)
        assertEquals("branchten", engine.ask("bramchtwm", meant(rule, 3 to guess('n', 0.5), 7 to guess('e', 0.5), 8 to guess('n', 0.5))).clearFix()?.text)
    }

    @Test
    fun aWordTheTapsHardlySpeakForIsStillOfferedButNotWritten() {
        val engine = packOf("tanırdım" to 37L, "geliyor" to 50_000L)
        val rule = FixRule(floor = 0.5)
        val rare = engine.ask("tanırdık", meant(rule, 7 to guess('m', 1e-13)))
        assertEquals(PersonalEngine.Source.CORRECTED, rare.source)
        assertEquals("tanırdım", rare.suggestions[0].text)
        assertEquals(null, rare.clearFix())
        val none = engine.ask("geoiyor", meant(rule, 2 to guess('l', 0.0)))
        assertEquals("geliyor", none.suggestions[0].text)
        assertEquals(null, none.clearFix())
    }

    @Test
    fun aKnownStartAsksTheOtherLanguagesNothing() {
        var asked = 0
        val counting: (String) -> Boolean = { asked++; false }
        personal().suggest("yapac", true, counting, oToP)
        assertEquals(0, asked)
        startPack().suggest("feldi", true, counting, meant(starts, 0 to guess('g', 0.1)))
        assertEquals(0, asked)
    }

    @Test
    fun anOwnWordSeveralLettersAwayNeedsTheTaps() {
        val engine = personal()
        engine.type("kubernetes", "kubernetes")
        val rule = FixRule(twoWrongFrom = 4, ownSupport = 0.001)
        val clean = engine.ask("kibernwtes", meant(rule, 1 to guess('u', 0.01), 6 to guess('e', 0.01)))
        assertEquals("kubernetes", clean.suggestions[0].text)
        assertEquals(null, clean.clearFix())
        assertEquals("kubernetes", engine.ask("kibernwtes", meant(rule, 1 to guess('u', 0.5), 6 to guess('e', 0.5))).clearFix()?.text)
        // one changed letter keeps the rule of package 6, whatever the tap says
        assertEquals("kubernetes", engine.ask("kibernetes", meant(rule, 1 to guess('u', 0.00001))).clearFix()?.text)
    }

    // ---- a digit of the number row hit for the letter under it ----------------------------------

    private val digits = FixRule.TAPS.copy(digits = true)

    /** The 8 sits over o and p: the tap speaks for p with [forP]. */
    private fun eightAt(index: Int, rule: FixRule, forP: Double = 0.9) =
        meant(rule, index to listOf(LetterGuess('p', forP, Change.DIGIT), LetterGuess('o', 0.1, Change.DIGIT)))

    private fun fixOf(typed: String, meant: Meant) = personal().ask(typed, meant).clearFix()?.text

    @Test
    fun aDigitTouchedTowardsALetterIsThatLetter() {
        val answer = personal().ask("ya8acak", eightAt(2, digits))
        assertEquals(PersonalEngine.Source.CORRECTED, answer.source)
        assertEquals("yapacak", answer.clearFix()?.text)
        assertEquals("yapacak", fixOf("Ya8acak", eightAt(2, digits)))
    }

    @Test
    fun withoutTheSwitchADigitWordAnswersNothing() {
        val answer = personal().ask("ya8acak", eightAt(2, FixRule.TAPS))
        assertEquals(PersonalEngine.Source.NONE, answer.source)
        assertEquals(emptyList(), answer.fixes)
        assertEquals(emptyList(), answer.suggestions)
    }

    @Test
    fun aDigitThatMakesNoWordIsLeft() {
        // 2 over w and e, 3 over e and r, 4 over r and t
        fun under(index: Int, letters: String) = meant(digits, index to letters.map { LetterGuess(it, 0.9, Change.DIGIT) })
        assertNull(fixOf("yap2", under(3, "we")))
        assertNull(fixOf("mp3", under(2, "er")))
        assertNull(fixOf("a4", under(1, "rt")))
        assertNull(fixOf("123", meant(digits, 0 to guess('q', 0.9), 1 to guess('w', 0.9), 2 to guess('e', 0.9))))
    }

    @Test
    fun aDigitTouchedInTheMiddleStays() { // 300 × 1e-4 is under the floor
        val answer = personal().ask("ya8acak", eightAt(2, digits, forP = 1e-4))
        assertEquals("yapacak", answer.fixes[0].text)
        assertNull(answer.clearFix())
    }

    @Test
    fun theFixSaysItsKind() {
        assertEquals(setOf(Change.DIGIT), personal().ask("ya8acak", eightAt(2, digits)).fixes[0].changes)
        assertEquals(setOf(Change.NEIGHBOUR), personal().ask("yaoacak", meant(digits, 2 to guess('p', 0.9))).fixes[0].changes)
        // a digit and a wrong neighbouring key in one word
        val both = personal().ask("ya8acsk", meant(digits, 2 to listOf(LetterGuess('p', 0.9, Change.DIGIT)), 5 to guess('a', 0.9)))
        assertEquals("yapacak", both.clearFix()?.text)
        assertEquals(setOf(Change.DIGIT, Change.NEIGHBOUR), both.fixes[0].changes)
        assertEquals(2, both.fixes[0].changed)
    }

    @Test
    fun aDigitWithNoLetterUnderItAnswersNothing() {
        assertEquals(PersonalEngine.Source.NONE, personal().ask("ya8", meant(digits)).source)
        assertEquals(emptyList(), personal().ask("ya8acak", meant(digits)).fixes)
    }

    @Test
    fun aDigitWordOfAnotherLanguageStays() {
        val answer = personal().suggest("ya8acak", true, { it == "ya8acak" }, eightAt(2, digits))
        assertEquals(PersonalEngine.Source.NONE, answer.source)
        assertNull(answer.clearFix())
    }

    @Test
    fun outsideASentenceOfThePackADigitWordAnswersNothing() =
        assertEquals(PersonalEngine.Source.NONE, personal().suggest("ya8acak", false, isEnglish, eightAt(2, digits)).source)

    @Test
    fun aRuleIsVariedInOneNumber() {
        assertEquals(FixRule.TAPS, FixRule.TAPS.copy())
        assertFalse(FixRule.TAPS.digits)
        assertFalse(FixRule.ONE_LETTER.digits)
        assertEquals(0.25, FixRule.TAPS.copy(floor = 0.25).floor)
    }

    // ---- a digit hit for a letter in a word of another language (7.17) ----------------------------

    private val other = FixRule.TAPS.copy(digits = true).withOtherLanguageDigits()
    private val otherWords = setOf("together", "cat", "car", "cow", "into", "mp3")
    private val isOther: (String) -> Boolean = { it in otherWords }

    /** A digit at [index] with these letters under it and what the tap says for each. */
    private fun digitUnder(index: Int, rule: FixRule, vararg under: Pair<Char, Double>, kept: Int = 0, depth: Double? = null) = object : Meant {
        override fun at(index: Int, typed: Char) =
            if (index == at) under.sortedByDescending { it.second }.map { LetterGuess(it.first, it.second, Change.DIGIT) } else emptyList()
        private val at = index
        override val rule = rule
        override val keptLetters = kept
        override fun digitDepth(index: Int, typed: Char) = depth.takeIf { index == at }
    }

    /** The 4 sits over r and t; touched [depth] row gaps below its middle, where a test says so. */
    private fun fourAt(index: Int, forT: Double, forR: Double, rule: FixRule = other, depth: Double? = null) =
        digitUnder(index, rule, 't' to forT, 'r' to forR, depth = depth)

    private fun countsOf(vararg counts: Pair<String, Int>): (String) -> Int = { word -> mapOf(*counts)[word] ?: 0 }

    private fun PersonalEngine.askOther(
        typed: String, meant: Meant, turkishSentence: Boolean = false, isOtherWord: (String) -> Boolean = isOther, counts: (String) -> Int = { 0 },
    ) = suggest(typed, turkishSentence, isOtherWord, meant, otherWordCount = counts)

    @Test
    fun aDigitIsReadAsALetterOfAWordOfAnotherLanguage() {
        val answer = personal().askOther("toge4her", fourAt(4, forT = 0.9, forR = 0.4))
        assertEquals(PersonalEngine.Source.CORRECTED, answer.source)
        assertEquals("together", answer.clearFix()?.text)
        assertEquals(listOf("together"), answer.suggestions.map { it.text })
        val fix = answer.fixes.single()
        assertEquals(setOf(Change.DIGIT, Change.OTHER_LANGUAGE), fix.changes)
        assertEquals(1, fix.changed)
        assertFalse(fix.held)
        assertEquals(0.9, fix.support, 1e-9)
        assertEquals(8, answer.unknownTail)
    }

    @Test
    fun theSameInASentenceOfThePack() =
        assertEquals("together", personal().askOther("toge4her", fourAt(4, forT = 0.9, forR = 0.4), turkishSentence = true).clearFix()?.text)

    @Test
    fun aWordOfThePackComesFirst() {
        fun asked(rule: FixRule): Pair<String?, List<String>> {
            val asked = ArrayList<String>()
            val answer = personal().suggest("ya8acak", true, { asked.add(it); it == "yapacak" || it == "yaoacak" }, eightAt(2, rule))
            return answer.clearFix()?.text to asked
        }
        val before = asked(digits)
        val now = asked(other)
        assertEquals("yapacak", now.first)
        // no reading is asked about: the question of 0.8.0 and nothing more
        assertEquals(before, now)
        assertEquals(setOf(Change.DIGIT), personal().ask("ya8acak", eightAt(2, other)).fixes[0].changes)
    }

    @Test
    fun aDigitTouchedInItsMiddleStaysInAWordOfAnotherLanguage() {
        for (turkishSentence in listOf(false, true)) {
            val answer = personal().askOther("toge4her", fourAt(4, forT = 0.04, forR = 0.01), turkishSentence)
            assertNull(answer.clearFix())
            assertEquals(emptyList(), answer.fixes)
            assertEquals(emptyList(), answer.suggestions)
        }
    }

    // On wide, low keys (a phone held sideways) the lower part of a digit's key lies nearer to the
    // letter's middle than to its own: the tap alone would speak for the letter.
    @Test
    fun aDigitTouchedOnItsOwnKeyIsNotReadWhateverTheTapSaysForTheLetter() {
        for (turkishSentence in listOf(false, true)) {
            val onTheKey = personal().askOther("toge4her", fourAt(4, forT = 0.9, forR = 0.4, depth = 0.3), turkishSentence)
            assertNull(onTheKey.clearFix())
            assertEquals(emptyList(), onTheKey.fixes)
            assertEquals(emptyList(), onTheKey.suggestions)
        }
        // from where the key ends it is read as before, and so is a touch nobody can place
        assertEquals("together", personal().askOther("toge4her", fourAt(4, forT = 0.9, forR = 0.4, depth = 0.4)).clearFix()?.text)
        assertEquals("together", personal().askOther("toge4her", fourAt(4, forT = 0.9, forR = 0.4, depth = null)).clearFix()?.text)
        // the bound is the rule's
        val deeper = other.copy(otherLanguageDepth = 0.5)
        assertNull(personal().askOther("toge4her", fourAt(4, forT = 0.9, forR = 0.4, rule = deeper, depth = 0.45)).clearFix())
    }

    @Test
    fun oneDigitOfTwoTouchedOnItsKeyHoldsTheWordBack() {
        fun twoDigits(firstDepth: Double) = object : Meant {
            override fun at(index: Int, typed: Char) = when (index) {
                1 -> listOf(LetterGuess('a', 0.9, Change.DIGIT))
                3 -> listOf(LetterGuess('w', 0.9, Change.DIGIT))
                else -> emptyList()
            }
            override val rule = other
            override fun digitDepth(index: Int, typed: Char) = when (index) { 1 -> firstDepth; 3 -> 0.5; else -> null }
        }
        val words: (String) -> Boolean = { it == "taow" }
        assertEquals("taow", personal().askOther("t1o2", twoDigits(0.5), isOtherWord = words).clearFix()?.text)
        assertNull(personal().askOther("t1o2", twoDigits(0.1), isOtherWord = words).clearFix())
    }

    // One reading is a word of the pack, the other a word of another language, and the tap speaks for the other.
    @Test
    fun ofAWordOfThePackAndAWordOfAnotherLanguage() {
        val words: (String) -> Boolean = { it == "yaoacak" }
        fun eight(forP: Double) = digitUnder(2, other, 'o' to 0.9, 'p' to forP)
        fun fix(forP: Double, turkishSentence: Boolean) =
            personal().askOther("ya8acak", eight(forP), turkishSentence, isOtherWord = words).clearFix()?.text
        // In a sentence of the pack its word is asked first, as since 0.8.0, and is clear by how common it is
        // (300 × 0.01 is above the floor), though the tap speaks for the other letter.
        assertEquals("yapacak", fix(0.01, turkishSentence = true))
        // Under the floor the pack names its word without a clear fix: the word of the other language is written.
        assertEquals("yaoacak", fix(1e-4, turkishSentence = true))
        // In any other sentence the pack is not asked.
        assertEquals("yaoacak", fix(0.01, turkishSentence = false))
    }

    // The reading towards the pack's language is the rule of 0.8.0 and asks as it did.
    @Test
    fun theDepthDoesNotHoldBackAWordOfThePack() {
        val onTheKey = digitUnder(2, other, 'p' to 0.9, 'o' to 0.1, depth = 0.1)
        assertEquals("yapacak", personal().suggest("ya8acak", true, isOther, onTheKey).clearFix()?.text)
    }

    @Test
    fun aListedWordWithADigitStays() {
        val answer = personal().askOther("mp3", digitUnder(2, other, 'e' to 0.9))
        assertEquals(PersonalEngine.Source.NONE, answer.source)
        assertNull(answer.clearFix())
    }

    @Test
    fun aReadingThatIsNoWordIsLeft() {
        val oneAndZero = object : Meant {
            override fun at(index: Int, typed: Char) = when (index) {
                3 -> listOf(LetterGuess('q', 1.0, Change.DIGIT))
                4 -> listOf(LetterGuess('p', 1.0, Change.DIGIT))
                else -> emptyList()
            }
            override val rule = other
        }
        val answer = personal().askOther("win10", oneAndZero)
        assertNull(answer.clearFix())
        assertEquals(emptyList(), answer.suggestions)
    }

    @Test
    fun twoReadingsTheTapDecides() {
        assertEquals("cat", personal().askOther("ca4", fourAt(2, forT = 0.9, forR = 0.2)).clearFix()?.text)
        assertEquals("car", personal().askOther("ca4", fourAt(2, forT = 0.2, forR = 0.9)).clearFix()?.text)
        // both letters are supported and the tap is three times as sure of one: the lists are not asked
        val answer = personal().askOther("ca4", fourAt(2, forT = 0.95, forR = 0.3)) { error("asked how common \"$it\" is") }
        assertEquals("cat", answer.clearFix()?.text)
        assertEquals(listOf("cat", "car"), answer.suggestions.map { it.text })
    }

    @Test
    fun twoReadingsTheCountDecides() {
        val meant = fourAt(2, forT = 0.6, forR = 0.5)
        assertEquals("cat", personal().askOther("ca4", meant, counts = countsOf("cat" to 150, "car" to 110)).clearFix()?.text)
        // the reading the tap speaks less for, when the lists count it far higher; it then leads
        val forCar = personal().askOther("ca4", meant, counts = countsOf("cat" to 110, "car" to 150))
        assertEquals("car", forCar.clearFix()?.text)
        assertEquals(listOf("car", "cat"), forCar.suggestions.map { it.text })
        // 30 points ahead is far enough, 29 is not
        assertEquals("cat", personal().askOther("ca4", meant, counts = countsOf("cat" to 140, "car" to 110)).clearFix()?.text)
        assertNull(personal().askOther("ca4", meant, counts = countsOf("cat" to 139, "car" to 110)).clearFix())
    }

    @Test
    fun twoReadingsNeitherDecides() {
        val answer = personal().askOther("ca4", fourAt(2, forT = 0.6, forR = 0.5), counts = countsOf("cat" to 150, "car" to 160))
        assertNull(answer.clearFix())
        assertEquals(emptyList(), answer.fixes)
        assertEquals(listOf("cat", "car"), answer.suggestions.map { it.text })
        assertEquals(PersonalEngine.Source.CORRECTED, answer.source)
    }

    @Test
    fun anAnswerOfAnotherLanguageSaysSo() {
        // the keyboard writes such words with the capitals of their language, also when two of them are only offered
        assertTrue(personal().askOther("ca4", fourAt(2, forT = 0.6, forR = 0.5), counts = countsOf("cat" to 150, "car" to 160)).otherLanguage)
        assertTrue(personal().askOther("toge4her", fourAt(4, forT = 0.9, forR = 0.4)).otherLanguage)
        // a word of the pack, and letters nobody knows
        assertFalse(personal().suggest("yap", true, { false }).otherLanguage)
        assertFalse(personal().askOther("zzz4zzz", fourAt(3, forT = 0.9, forR = 0.4)).otherLanguage)
    }

    @Test
    fun withoutTheSwitchNothingChanges() {
        val asked = ArrayList<String>()
        val rule = FixRule.KEYBOARD.withNames()
        assertFalse(rule.otherLanguageDigits)
        val outside = personal().suggest("toge4her", false, { asked.add(it); it in otherWords }, fourAt(4, forT = 0.9, forR = 0.4, rule = rule))
        assertEquals(PersonalEngine.Source.NONE, outside.source)
        assertEquals(emptyList(), outside.fixes)
        assertEquals(emptyList(), outside.suggestions)
        val inside = personal().suggest("toge4her", true, { asked.add(it); it in otherWords }, fourAt(4, forT = 0.9, forR = 0.4, rule = rule))
        assertNull(inside.clearFix())
        assertTrue("together" !in asked, asked.toString())
    }

    @Test
    fun withoutAnotherLanguageNothingIsRead() {
        for (turkishSentence in listOf(false, true)) {
            val answer = personal().askOther("toge4her", fourAt(4, forT = 0.9, forR = 0.4), turkishSentence, isOtherWord = { false }) {
                error("asked how common \"$it\" is")
            }
            assertNull(answer.clearFix())
            assertEquals(emptyList(), answer.suggestions)
        }
    }

    @Test
    fun aDigitInsideATappedFormIsNotRead() {
        val answer = personal().askOther("toge4her", digitUnder(4, other, 't' to 0.9, 'r' to 0.4, kept = 5))
        assertNull(answer.clearFix())
        assertEquals(emptyList(), answer.suggestions)
        // behind the tapped form it is read
        assertEquals("together", personal().askOther("toge4her", digitUnder(4, other, 't' to 0.9, 'r' to 0.4, kept = 4)).clearFix()?.text)
    }

    @Test
    fun moreThanThreeDigitsAreNotRead() {
        val asked = ArrayList<String>()
        val everyDigit = object : Meant {
            override fun at(index: Int, typed: Char) = if (typed.isDigit()) listOf(LetterGuess('e', 0.9, Change.DIGIT)) else emptyList()
            override val rule = other
        }
        val answer = personal().suggest("a1b2c3d4", false, { asked.add(it); true }, everyDigit)
        assertNull(answer.clearFix())
        assertEquals(emptyList(), answer.suggestions)
        assertTrue(asked.size <= 1 && asked.all { it == "a1b2c3d4" }, asked.toString())
        // three are read
        val three = personal().suggest("a1b2c3d", false, { it == "aebeced" }, everyDigit)
        assertEquals("aebeced", three.clearFix()?.text)
        assertEquals(3, three.fixes.single().changed)
        assertEquals(0.9 * 0.9 * 0.9, three.fixes.single().support, 1e-9)
    }

    @Test
    fun aCapitalIIsReadAsAnotherLanguageWritesIt() {
        // the pack's rules lower "I" to "ı"; a word of another language is asked about as that language writes it
        for (turkishSentence in listOf(false, true)) {
            assertEquals("into", personal().askOther("In4o", digitUnder(2, other, 't' to 0.9), turkishSentence).clearFix()?.text)
        }
        assertEquals("together", personal().askOther("Toge4her", fourAt(4, forT = 0.9, forR = 0.4)).clearFix()?.text)
    }

    @Test
    fun aTwoLetterWordIsLeft() {
        val answer = personal().suggest("t5", false, { it == "ty" }, digitUnder(1, other, 'y' to 0.9))
        assertNull(answer.clearFix())
        assertEquals(emptyList(), answer.suggestions)
    }

    @Test
    fun aLetterTheTapDoesNotSpeakForIsNoReading() {
        // 0.3 is what a fix for the start of a word needs; a letter under it with less is not tried, whatever the lists say
        assertEquals("cat", personal().askOther("ca4", fourAt(2, forT = 0.3, forR = 0.29), counts = countsOf("car" to 255)).clearFix()?.text)
        assertNull(personal().askOther("ca4", fourAt(2, forT = 0.29, forR = 0.29)).clearFix())
        // a guess of another kind for the digit's place is no letter under the digit
        assertNull(personal().askOther("ca4", meant(other, 2 to guess('t', 0.9))).clearFix())
    }

    // ---- a digit word whose fix was taken back ---------------------------------------------------

    @Test
    fun aDigitWordTakenBackIsLeftAlone() {
        val engine = personal()
        assertFalse(engine.isLeftAlone("toge4her"))
        val before = engine.changes
        engine.leaveAlone("Toge4her")
        assertTrue(engine.isLeftAlone("toge4her"))
        assertTrue(engine.changes > before)
        // nothing is asked about a word that is left alone
        val answer = engine.askOther("toge4her", fourAt(4, forT = 0.9, forR = 0.4), isOtherWord = { error("asked about \"$it\"") })
        assertNull(answer.clearFix())
        assertEquals(emptyList(), answer.fixes)
        assertEquals(emptyList(), answer.suggestions)
        assertEquals(PersonalEngine.Source.NONE, answer.source)
        // the same word with another digit is another word
        assertFalse(engine.isLeftAlone("toge5her"))
        // and for a word of the pack, under the rule of 0.8.0
        engine.leaveAlone("ya8acak")
        val turkish = engine.ask("ya8acak", eightAt(2, digits))
        assertNull(turkish.clearFix())
        assertEquals(emptyList(), turkish.fixes)
        assertEquals(emptyList(), turkish.suggestions)
        // the letters without the digit are not marked by it
        assertFalse(engine.isLeftAlone("yapacak"))
    }

    @Test
    fun theMarkOnADigitWordOutlivesTheTablesFile() {
        val engine = personal()
        engine.leaveAlone("toge4her")
        val bytes = ByteArrayOutputStream().also { engine.write(it) }.toByteArray()
        assertTrue("k\ttoge4her\t1\n" in String(bytes, Charsets.UTF_8))
        val again = personal(PersonalTable.read(ByteArrayInputStream(bytes)))
        assertTrue(again.isLeftAlone("toge4her"))
        assertNull(again.askOther("toge4her", fourAt(4, forT = 0.9, forR = 0.4)).clearFix())
    }

    @Test
    fun forgettingADigitWordEndsTheMark() {
        val engine = personal()
        engine.leaveAlone("toge4her")
        val before = engine.changes
        engine.forget("toge4her")
        assertTrue(engine.changes > before)
        assertFalse(engine.isLeftAlone("toge4her"))
        assertEquals("together", engine.askOther("toge4her", fourAt(4, forT = 0.9, forR = 0.4)).clearFix()?.text)
    }

    @Test
    fun aDigitWordIsStillNotLearned() {
        // marking such a word is all the table does with it: it is no word of the user's
        val engine = personal()
        engine.type("toge4her", "toge4her", "toge4her")
        assertFalse(engine.isLeftAlone("toge4her"))
        assertEquals("together", engine.askOther("toge4her", fourAt(4, forT = 0.9, forR = 0.4)).clearFix()?.text)
        assertEquals(emptyList(), engine.topWords(3))
    }

    // ---- a Turkish letter typed for its partner ---------------------------------------------------

    /** The keys of ı and i as they lie on the keyboard: far apart. */
    private val iKeys = TapModel.fromKeyCentres(mapOf('ı' to (7.5 to 0.0), 'i' to (10.4 to 1.0)), partners = mapOf('ı' to 'i', 'i' to 'ı'))

    private fun mixUp(support: Double) = FixRule.TAPS.copy(mixUpSupport = support)

    @Test
    fun aLetterMixUpIsFixed() { // 400 × 0.1 clears the floor
        val answer = personal().ask("yapti", iKeys.reading(emptyList(), mixUp(0.1)))
        assertEquals("yaptı", answer.clearFix()?.text)
        assertEquals(setOf(Change.MIX_UP), answer.fixes[0].changes)
        assertEquals(0.1, answer.fixes[0].support, 1e-9)
    }

    @Test
    fun withoutTheSwitchAMixUpIsLeft() {
        assertNull(fixOf("yapti", iKeys.reading(emptyList(), FixRule.TAPS)))
        assertEquals(0.0, FixRule.TAPS.mixUpSupport)
    }

    @Test
    fun aLowNumberLeavesARareWord() { // 400 × 0.001 is under the floor
        assertNull(fixOf("yapti", iKeys.reading(emptyList(), mixUp(0.001))))
    }

    @Test
    fun aMixUpIsNoFixForLettersThatBeginAWord() {
        // "sira" begins "sirayet": the user may not be done, and no tap speaks for the other key
        val engine = packOf("sıra" to 5000L, "sirayet" to 20L)
        val answer = engine.ask("sira", iKeys.reading(emptyList(), mixUp(0.5)))
        assertEquals(emptyList(), answer.fixes)
        assertNull(answer.clearFix())
        // without the longer word the same letters begin nothing known, and get it
        assertEquals("sıra", packOf("sıra" to 5000L).ask("sira", iKeys.reading(emptyList(), mixUp(0.5))).clearFix()?.text)
    }

    // ---- a letter too many, a letter missing ------------------------------------------------------

    private val len = FixRule.TAPS.copy(extraSupport = 0.05, extraNearSupport = 0.2, missingSupport = 0.02, lengthChangeFrom = 5)

    @Test
    fun aDoubledLetterIsDropped() {
        val answer = personal().ask("yaptıım", meant(len))
        assertEquals("yaptım", answer.clearFix()?.text)
        // dropping the one ı or the other is the same word: it is there once
        assertEquals(listOf("yaptım"), answer.fixes.map { it.text })
        assertEquals(0.2, answer.fixes[0].support, 1e-9)
        assertEquals(setOf(Change.DROPPED), answer.fixes[0].changes)
        assertEquals(1, answer.fixes[0].changed)
    }

    @Test
    fun aMissingLetterIsAdded() {
        val answer = personal().ask("yapcak", meant(len))
        assertEquals("yapacak", answer.clearFix()?.text)
        assertEquals(0.02, answer.fixes[0].support, 1e-9)
        assertEquals(setOf(Change.ADDED), answer.fixes[0].changes)
        // the first letter may be the missing one
        assertEquals("yapacak", fixOf("apacak", meant(len)))
    }

    @Test
    fun aLetterTooManyThatIsNoNeighbourGetsTheLowerNumber() {
        // an e after the ı: not the same letter, not a key next to it
        val answer = personal().ask("yaptıem", meant(len))
        assertEquals("yaptım", answer.clearFix()?.text)
        assertEquals(0.05, answer.fixes[0].support, 1e-9)
        assertNull(fixOf("yaptıem", meant(len.copy(extraSupport = 0.0))))
    }

    @Test
    fun aLetterTooManyNextToItsNeighbourKeyGetsTheHigherNumber() {
        // an o after the ı: the key beside it, hit along with it; however little the tap of the ı speaks for the o
        val oBesideI = meant(len.copy(extraSupport = 0.0), 4 to guess('o', 1e-9))
        val answer = personal().ask("yaptıom", oBesideI)
        assertEquals("yaptım", answer.clearFix()?.text)
        assertEquals(0.2, answer.fixes[0].support, 1e-9)
        // and before it
        assertEquals("yaptım", fixOf("yaptoım", meant(len.copy(extraSupport = 0.0), 5 to guess('o', 1e-9))))
    }

    @Test
    fun aLengthChangeAndAWrongNeighbour() {
        val answer = personal().ask("yaoacakk", meant(len, 2 to guess('p', 0.9)))
        assertEquals("yapacak", answer.clearFix()?.text)
        assertEquals(setOf(Change.NEIGHBOUR, Change.DROPPED), answer.fixes[0].changes)
        assertEquals(2, answer.fixes[0].changed)
        assertEquals(0.9 * 0.2, answer.fixes[0].support, 1e-9)
        // the tap of the typed letter is asked for at the place the letter was typed at, also behind an added one
        assertEquals("yapacak", fixOf("ypaoak", meant(len, 3 to guess('c', 0.9))))
    }

    @Test
    fun notTwoLengthChanges() {
        assertNull(fixOf("yapcakk", meant(len)))
        assertEquals(emptyList(), personal().ask("yapcakk", meant(len)).fixes)
        assertNull(fixOf("yaptııım", meant(len)))
    }

    @Test
    fun aLengthChangeCountsAsOneOfTheWrongLetters() {
        // a letter too many and a wrong neighbouring key are two wrong letters: only from the length that allows two
        val five = packOf("kalem" to 1000L)
        assertEquals("kalem", five.ask("kallem", meant(len)).clearFix()?.text)
        assertEquals(emptyList(), five.ask("kallwm", meant(len.copy(twoWrongFrom = 7), 4 to guess('e', 0.9))).fixes)
        assertEquals("kalem", five.ask("kallwm", meant(len.copy(twoWrongFrom = 6), 4 to guess('e', 0.9))).fixes.firstOrNull()?.text)
    }

    @Test
    fun notBelowTheLength() {
        assertNull(fixOf("yptı", meant(len)))
        assertNull(fixOf("yaptıı", meant(len.copy(lengthChangeFrom = 7))))
        assertEquals("yaptı", fixOf("yaptıı", meant(len.copy(lengthChangeFrom = 6))))
    }

    @Test
    fun withoutTheSwitchesAsToday() {
        assertNull(fixOf("yaptıım", meant(FixRule.TAPS)))
        assertNull(fixOf("yapcak", meant(FixRule.TAPS)))
        assertEquals(PersonalEngine.Source.NONE, personal().ask("yaptıım", meant(FixRule.TAPS)).source)
        // the numbers alone do nothing without a length to start from
        assertNull(fixOf("yaptıım", meant(len.copy(lengthChangeFrom = Int.MAX_VALUE))))
        assertEquals(Int.MAX_VALUE, FixRule.TAPS.lengthChangeFrom)
        // each number is its own switch
        assertNull(fixOf("yaptıım", meant(len.copy(extraSupport = 0.0, extraNearSupport = 0.0))))
        assertNull(fixOf("yapcak", meant(len.copy(missingSupport = 0.0))))
    }

    @Test
    fun aWordThatBeginsSomethingKnownGetsNoLengthChange() { // on the way to "yapacaklar"
        val answer = personal().ask("yapacakl", meant(len))
        assertNull(answer.clearFix())
        assertEquals(emptyList(), answer.fixes)
    }

    @Test
    fun aLetterMissingAtTheEndIsNotAdded() { // the word may simply not be finished
        val answer = personal().ask("yaoaca", meant(len, 2 to guess('p', 0.9)))
        assertEquals(emptyList(), answer.fixes)
        assertTrue(answer.suggestions.any { it.text == "yapacak" })
    }

    @Test
    fun theLettersOfATappedFormKeepTheirNumber() {
        fun kept(letters: Int) = object : Meant {
            override fun at(index: Int, typed: Char) = emptyList<LetterGuess>()
            override val rule = len
            override val keptLetters = letters
        }
        // "yaptıı" tapped as a form, "m" typed: nothing of the form is dropped
        assertNull(fixOf("yaptıım", kept(6)))
        assertEquals("yaptım", fixOf("yaptıım", kept(5)))
        // "yap" tapped, "cak" typed: a letter may be added behind the form, not inside it
        assertEquals("yapacak", fixOf("yapcak", kept(3)))
        assertNull(fixOf("yapcak", kept(4)))
    }

    @Test
    fun aMissingLetterInOneOfTheUsersOwnWords() {
        val engine = personal()
        engine.type("figma", "figma")
        assertEquals("figma", engine.ask("figa", meant(len.copy(lengthChangeFrom = 4))).fixes.firstOrNull()?.text)
        // and in a form of a learned stem: "branch" with "ten"
        engine.type("branche")
        assertEquals("branchten", engine.ask("branchtn", meant(len)).fixes.firstOrNull()?.text)
        assertEquals("branchten", engine.ask("brnchten", meant(len)).fixes.firstOrNull()?.text)
    }

    @Test
    fun aLongWordStaysFastWithLengthChanges() {
        val word = "abcdefghijklmnoprstuvyzabcdefghijklmnoprstuvyzab" // 48 letters
        val variants = word.indices.filter { word[it] != 'z' }.map { word.replaceRange(it, it + 1, "z") to 50L }
        val engine = packOf(word to 100L, *variants.toTypedArray())
        // a wrong letter, a letter too many and, further on, another wrong letter
        val typed = word.replaceRange(5, 6, "ö").replaceRange(20, 20, "x").replaceRange(41, 42, "ö")
        val everywhere = object : Meant {
            override fun at(index: Int, typed: Char) = ("zabcd" + word.getOrElse(index) { 'z' } + word.getOrElse(index - 1) { 'z' }).toSet().filter { it != typed }.map { LetterGuess(it, 0.9) }
            override val rule = len.copy(twoWrongFrom = 6, threeWrongFrom = 9)
        }
        assertEquals(word, engine.ask(typed, everywhere).fixes[0].text)
        val millis = (1..5).map {
            val start = System.nanoTime()
            engine.ask(typed, everywhere)
            (System.nanoTime() - start) / 1e6
        }.sorted()[2]
        assertTrue(millis < 20.0, "took $millis ms")
    }

    // ---- a typo that is a word itself -------------------------------------------------------------

    private val word = FixRule.TAPS.copy(wordSupport = 0.5, wordTimes = 5.0, mixUpSupport = 0.1)

    private fun wordPack() = packOf(
        "geldim" to 2000L, "geldin" to 100L, "acı" to 500L, "açı" to 20L, "kerim" to 5000L, "ılık" to 5000L, "ilik" to 10L, "ve" to 700L, "vd" to 1L,
    )

    /** The last letter of "geldin" tapped with [support] for the m beside it. */
    private fun lastTapTowards(letter: Char, support: Double = 0.9, rule: FixRule = word) = meant(rule, 5 to guess(letter, support))

    private fun mixUpAt(index: Int, partner: Char, rule: FixRule = word) = meant(rule, index to listOf(LetterGuess(partner, rule.mixUpSupport, Change.MIX_UP)))

    @Test
    fun aWordTappedAtTheBorderOfAMuchCommonerWordIsFixed() {
        val answer = wordPack().ask("geldin", lastTapTowards('m'))
        assertEquals("geldim", answer.clearFix()?.text)
        assertTrue(answer.typedIsWord)
        assertEquals(100L, answer.typedCount)
        assertEquals(setOf(Change.NEIGHBOUR), answer.fixes[0].changes)
        assertFalse(answer.startIsKnown)
        // the bar for the typed word stays as it is
        val today = wordPack().ask("geldin", lastTapTowards('m', rule = FixRule.TAPS))
        assertEquals(today.source, answer.source)
        assertEquals(today.suggestions.map { it.text }, answer.suggestions.map { it.text })
        assertEquals("geldim", wordPack().ask("Geldin", lastTapTowards('m')).clearFix()?.text)
    }

    @Test
    fun aWordTappedInTheMiddleStays() {
        assertEquals(emptyList(), wordPack().ask("geldin", lastTapTowards('m', 0.01)).fixes)
        // a tap that speaks for the other key, but not strongly
        val weak = wordPack().ask("geldin", lastTapTowards('m', 0.3))
        assertEquals(listOf("geldim"), weak.fixes.map { it.text })
        assertNull(weak.clearFix())
        assertEquals("geldim", weak.clearFix(word.copy(wordSupport = 0.3))?.text)
    }

    @Test
    fun theCommonerWordIsNeverChangedIntoTheRarer() {
        val answer = wordPack().ask("geldim", lastTapTowards('n'))
        assertNull(answer.clearFix())
        assertEquals(emptyList(), answer.fixes)
        // 2000 against 100 is twenty times: not enough when the rule asks for more
        assertNull(wordPack().ask("geldin", lastTapTowards('m', rule = word.copy(wordTimes = 21.0))).clearFix())
        assertEquals("geldim", wordPack().ask("geldin", lastTapTowards('m', rule = word.copy(wordTimes = 20.0))).clearFix()?.text)
    }

    @Test
    fun withTodaysRuleAWordIsStillNotChanged() {
        val answer = wordPack().ask("geldin", lastTapTowards('m', rule = FixRule.TAPS))
        assertNull(answer.clearFix())
        assertEquals(emptyList(), answer.fixes)
        assertFalse(answer.typedIsWord)
        assertEquals(Double.POSITIVE_INFINITY, FixRule.TAPS.wordSupport)
        assertEquals(Double.POSITIVE_INFINITY, FixRule.TAPS.wordTimes)
    }

    @Test
    fun aMixUpThatIsAWordIsOfferedAndNeverWritten() { // "açı" and "acı" are both words: 500 against 20
        val answer = wordPack().ask("açı", mixUpAt(1, 'c'))
        assertEquals(listOf("acı"), answer.fixes.map { it.text })
        assertEquals(setOf(Change.MIX_UP), answer.fixes[0].changes)
        assertNull(answer.clearFix())
        assertNull(answer.clearFix(word.copy(wordSupport = 0.0)))
        // the commoner word is offered nothing
        assertTrue(wordPack().ask("acı", mixUpAt(1, 'ç')).fixes.isEmpty())
    }

    @Test
    fun twoMixedUpLettersInAWordAreLeft() { // one letter is changed, not more
        val both = meant(word, 0 to listOf(LetterGuess('ı', 0.1, Change.MIX_UP)), 2 to listOf(LetterGuess('ı', 0.1, Change.MIX_UP)))
        assertEquals(emptyList(), wordPack().ask("ilik", both).fixes)
    }

    @Test
    fun twoCandidatesThatAreNotClearlyApartAreNotWritten() {
        val engine = packOf("geldim" to 2000L, "geldin" to 100L, "geldik" to 1900L)
        val answer = engine.ask("geldin", meant(word, 5 to listOf(LetterGuess('m', 0.9), LetterGuess('k', 0.9))))
        assertEquals(listOf("geldim", "geldik"), answer.fixes.map { it.text })
        assertNull(answer.clearFix())
    }

    @Test
    fun theUsersOwnWordStays() {
        val engine = wordPack()
        engine.type("geldin")
        assertEquals("geldim", engine.ask("geldin", lastTapTowards('m')).clearFix()?.text)
        engine.type("geldin")
        assertEquals(emptyList(), engine.ask("geldin", lastTapTowards('m')).fixes)
    }

    @Test
    fun aWordOfAnotherLanguageStaysOutsideAPackSentence() {
        val engine = wordPack()
        val alsoEnglish: (String) -> Boolean = { it == "geldin" }
        assertEquals(emptyList(), engine.suggest("geldin", true, alsoEnglish, lastTapTowards('m')).fixes)
        assertEquals("geldim", engine.suggest("geldin", true, alsoEnglish, lastTapTowards('m'), packSentence = true).clearFix()?.text)
        // outside a sentence of the pack's language nothing is looked for at all
        assertEquals(emptyList(), engine.suggest("geldin", false, isEnglish, lastTapTowards('m')).fixes)
    }

    @Test
    fun aWordLeftAloneStays() {
        val engine = wordPack()
        assertFalse(engine.isLeftAlone("geldin"))
        val before = engine.changes
        engine.leaveAlone("Geldin")
        assertTrue(engine.isLeftAlone("geldin"))
        assertTrue(engine.changes > before)
        assertEquals(emptyList(), engine.ask("geldin", lastTapTowards('m')).fixes)
        // the other word is not touched by it
        assertFalse(engine.isLeftAlone("geldim"))
        // removing the word from the bar ends it
        engine.forget("geldin")
        assertFalse(engine.isLeftAlone("geldin"))
        assertEquals("geldim", engine.ask("geldin", lastTapTowards('m')).clearFix()?.text)
    }

    @Test
    fun leftAloneSurvivesWritingAndReading() {
        val engine = wordPack()
        engine.leaveAlone("geldin")
        engine.type("figma")
        val bytes = ByteArrayOutputStream().also { engine.write(it) }.toByteArray()
        assertTrue("k\tgeldin\t1\n" in String(bytes, Charsets.UTF_8))
        val table = PersonalTable.read(ByteArrayInputStream(bytes))
        assertFalse(table.isEmpty)
        val again = PersonalEngine(SuffixEngine(LanguagePack.of("tr", listOf(PackEntry("geldin", emptyList(), "geldin", 100L), PackEntry("geldim", emptyList(), "geldim", 2000L))), EngineOptions(slots = 6)), table)
        assertTrue(again.isLeftAlone("geldin"))
        assertEquals(emptyList(), again.ask("geldin", lastTapTowards('m')).fixes)
        // a table with nothing but such a word is not empty, and clearing forgets it
        val only = PersonalTable().also { it.leaveAlone("geldin") }
        assertFalse(only.isEmpty)
        assertTrue(only.copy().isLeftAlone("geldin"))
        only.clear()
        assertFalse(only.isLeftAlone("geldin"))
    }

    @Test
    fun aDictionaryWordThePackLacksStays() {
        val nearI = meant(word, 3 to guess('i', 0.9))
        // letters that begin nothing known get their fix; a word the keyboard's dictionaries have does not
        assertEquals("kerim", wordPack().ask("kerem", nearI).clearFix()?.text)
        val known = wordPack().suggest("kerem", true, isEnglish, nearI, inDictionary = true)
        assertNull(known.clearFix())
        assertEquals(emptyList(), known.fixes)
        // a dictionary word the pack counts as well is looked at
        assertEquals("geldim", wordPack().suggest("geldin", true, isEnglish, lastTapTowards('m'), inDictionary = true).clearFix()?.text)
        assertNull(wordPack().suggest("geldin", true, isEnglish, lastTapTowards('m', rule = FixRule.TAPS), inDictionary = true).clearFix())
    }

    @Test
    fun aShortWordIsLeft() = assertEquals(emptyList(), wordPack().ask("vd", meant(word, 1 to guess('e', 0.9))).fixes)

    // ---- the conditions that held known misses back, each with its switch --------------------------

    private val anySentence = FixRule.TAPS.copy(otherSentences = true)

    @Test
    fun withItsSwitchATypoIsFixedWhateverTheBarsLanguage() {
        val engine = personal()
        // the bar's language is not the pack's: today nothing is looked at
        assertNull(engine.suggest("yaoacak", false, isEnglish, meant(FixRule.TAPS, 2 to guess('p', 0.5))).clearFix())
        val answer = engine.suggest("yaoacak", false, isEnglish, meant(anySentence, 2 to guess('p', 0.5)))
        assertEquals(PersonalEngine.Source.CORRECTED, answer.source)
        assertEquals("yapacak", answer.clearFix()?.text)
        // a digit likewise, with the switch of its own
        assertEquals("yapacak", engine.suggest("ya8acak", false, isEnglish, eightAt(2, anySentence.copy(digits = true))).clearFix()?.text)
        assertNull(engine.suggest("ya8acak", false, isEnglish, eightAt(2, anySentence)).clearFix())
    }

    @Test
    fun withTheSwitchAWordOfAnotherLanguageStillStays() {
        val answer = personal().suggest("yaoacak", false, { it == "yaoacak" }, meant(anySentence, 2 to guess('p', 0.5)))
        assertNull(answer.clearFix())
        assertEquals(emptyList(), answer.fixes)
        // and nothing is read as a stem by its spelling there, as before
        assertEquals(PersonalEngine.Source.NONE, personal().suggest("brancht", false, isEnglish, meant(anySentence)).source)
    }

    @Test
    fun aWordAsTypedIsLookedAtOnlyInTheBarsLanguage() {
        val rule = word.copy(otherSentences = true)
        assertEquals("geldim", wordPack().suggest("geldin", true, isEnglish, lastTapTowards('m', rule = rule)).clearFix()?.text)
        assertEquals(emptyList(), wordPack().suggest("geldin", false, isEnglish, lastTapTowards('m', rule = rule)).fixes)
    }

    private val spelling = FixRule.TAPS.copy(spellingYields = true)

    /** "yapscak" is a word of another language here, so "yapscaklar" reads as that word with a suffix. */
    private val withAStem: (String) -> Boolean = { it == "yapscak" }

    @Test
    fun aCompleteWordReadBySpellingAloneIsFixedOnlyWithItsSwitch() {
        val engine = personal()
        assertTrue(engine.keepsAsTyped("yapscaklar", true, withAStem))
        assertNull(engine.suggest("yapscaklar", true, withAStem, meant(FixRule.TAPS, 3 to guess('a', 0.5))).clearFix())
        val answer = engine.suggest("yapscaklar", true, withAStem, meant(spelling, 3 to guess('a', 0.5)))
        assertEquals(PersonalEngine.Source.CORRECTED, answer.source)
        assertEquals("yapacaklar", answer.clearFix()?.text)
    }

    /** The small pack with "kurul"; "kurs" is a word of another language, so "kursl" reads as it with the start of a suffix. */
    private fun withKurul() = PersonalEngine(
        SuffixEngine(LanguagePack.of("tr", StemPack.entries + PackEntry("kurul", emptyList(), "kurul", 5000), StemPack.rule), EngineOptions(slots = 6)),
        slots = 6, clock = { now },
    )

    private val isKurs: (String) -> Boolean = { it == "kurs" }

    @Test
    fun anUnfinishedWordReadBySpellingAloneIsFixedOnlyWithItsSwitch() {
        val engine = withKurul()
        val today = engine.suggest("kursl", true, isKurs, meant(FixRule.TAPS, 3 to guess('u', 0.5)))
        assertEquals(PersonalEngine.Source.GUESSED_PART, today.source)
        assertNull(today.clearFix())
        val answer = engine.suggest("kursl", true, isKurs, meant(spelling, 3 to guess('u', 0.5)))
        assertEquals(PersonalEngine.Source.CORRECTED, answer.source)
        assertEquals("kurul", answer.clearFix()?.text)
    }

    @Test
    fun withTheSwitchAReadingBySpellingStaysWhereNoFixIsClear() {
        val engine = withKurul()
        // no tap speaks for another letter: the bar keeps the forms of the stem
        val answer = engine.suggest("kursl", true, isKurs, meant(spelling))
        assertEquals(PersonalEngine.Source.GUESSED_PART, answer.source)
        assertEquals(engine.suggest("kursl", true, isKurs).suggestions.map { it.text }, answer.suggestions.map { it.text })
        assertEquals(PersonalEngine.Source.NONE, personal().suggest("yapscaklar", true, withAStem, meant(spelling)).source)
        // the word of the other language itself, and a word the user wrote twice, stay
        assertNull(personal().suggest("yapscak", true, withAStem, meant(spelling, 3 to guess('a', 0.5))).clearFix())
        val taught = personal()
        taught.learn("yapscaklar", true, withAStem)
        taught.learn("yapscaklar", true, withAStem)
        assertNull(taught.suggest("yapscaklar", true, withAStem, meant(spelling, 3 to guess('a', 0.5))).clearFix())
    }

    @Test
    fun twoLettersAreLookedAtOnlyWithTheirSwitch() {
        val engine = personal()
        assertNull(engine.ask("vr", meant(FixRule.TAPS, 1 to guess('e', 0.9))).clearFix())
        assertEquals("ve", engine.ask("vr", meant(FixRule.TAPS.copy(shortest = 2), 1 to guess('e', 0.9))).clearFix()?.text)
        assertNull(engine.ask("v", meant(FixRule.TAPS.copy(shortest = 2), 0 to guess('b', 0.9))).clearFix())
        // a digit among two letters too
        assertNull(engine.ask("v3", meant(digits, 1 to listOf(LetterGuess('e', 0.9, Change.DIGIT)))).clearFix())
        assertEquals("ve", engine.ask("v3", meant(digits.copy(shortest = 2), 1 to listOf(LetterGuess('e', 0.9, Change.DIGIT)))).clearFix()?.text)
    }

    // ---- the rule with the kinds the replay bench found worth switching on -----------------------

    @Test
    fun theKeyboardsRuleIsTheMeasuredOneWithAnOfferForAWord() =
        assertEquals(FixRule.MISSED.copy(wordSupport = 0.3, wordTimes = 10.0), FixRule.KEYBOARD)

    @Test
    fun theMeasuredRuleIsTodaysWithDigits() {
        val missed = FixRule.MISSED
        assertEquals(FixRule.TAPS.copy(digits = true), missed)
        assertEquals("yapacak", fixOf("ya8acak", eightAt(2, missed)))
        // a letter too many passed on the recording and failed in simulated typing: it stays off
        assertNull(fixOf("yapacaak", meant(missed)))
    }

    // ---- found by the review of the branch ----------------------------------------------------------

    @Test
    fun aDigitIsNotDroppedAsALetterTooMany() {
        val both = FixRule.TAPS.copy(digits = true, extraSupport = 0.025, extraNearSupport = 0.1, lengthChangeFrom = 5)
        // no tap speaks for a letter under the digit: it was meant, wherever it stands
        assertNull(fixOf("yapacak5", meant(both)))
        assertNull(fixOf("yap5acak", meant(both)))
        assertNull(fixOf("gönderdim3", meant(both)))
        // a digit touched towards a letter is still that letter, and a doubled letter is still dropped
        assertEquals("yapacak", fixOf("ya8acak", eightAt(2, both)))
        assertEquals("yapacak", fixOf("yapacaak", meant(both)))
    }

    // ---- found by the review of the keyboard half: a digit that was meant, and words the keyboard learned ----

    /** A digit at [index] with one letter under it; the tap speaks for that letter with [support]. */
    private fun digitAt(index: Int, letter: Char, support: Double) =
        meant(FixRule.KEYBOARD, index to listOf(LetterGuess(letter, support, Change.DIGIT)))

    @Test
    fun aDigitInTheMiddleOfItsKeyIsNotReadIntoAFormOfALearnedStem() {
        val engine = personal()
        engine.learn("branchte", true, isEnglish)
        // "branche" is a form of the learned stem that no pack counts, so no floor holds it back
        assertNull(engine.ask("branch3", digitAt(6, 'e', 1e-12)).clearFix())
        // touched at its lower edge the digit is still the letter under it
        assertEquals("branche", engine.ask("branch3", digitAt(6, 'e', 0.2)).clearFix()?.text)
    }

    @Test
    fun aDigitInTheMiddleOfItsKeyIsNotReadIntoAnOwnWord() {
        val engine = personal()
        repeat(2) { engine.learn("psy", true, isEnglish) }
        assertNull(engine.ask("ps5", digitAt(2, 'y', 1e-12)).clearFix())
        assertEquals("psy", engine.ask("ps5", digitAt(2, 'y', 0.2)).clearFix()?.text)
    }

    @Test
    fun aDigitWordTheKeyboardsDictionariesHaveIsLeft() {
        val answer = personal().suggest("ya8acak", true, isEnglish, eightAt(2, FixRule.KEYBOARD), inDictionary = true)
        assertEquals(PersonalEngine.Source.NONE, answer.source)
        assertNull(answer.clearFix())
        // a word they do not have is fixed as before
        assertEquals("yapacak", personal().suggest("ya8acak", true, isEnglish, eightAt(2, FixRule.KEYBOARD)).clearFix()?.text)
    }

    @Test
    fun aPackWithoutNamesAnswersAsBeforeUnderTheRuleWithNames() {
        for (typed in listOf("yap", "yapacak", "yapacsk", "branchte", "ankaraya", "Ankara'ya", "x")) {
            val before = personal().suggest(typed, true, isEnglish, meant(FixRule.KEYBOARD))
            val now = personal().suggest(typed, true, isEnglish, meant(FixRule.KEYBOARD.withNames()))
            assertEquals(before.suggestions.map { it.text }, now.suggestions.map { it.text }, typed)
            assertEquals(before.clearFix()?.text, now.clearFix()?.text, typed)
        }
    }

    @Test
    fun aTableWithNameFormsIsWrittenAndReadAgain() {
        fun withNames(table: PersonalTable = PersonalTable()) =
            PersonalEngine(SuffixEngine(NamePack.pack(), EngineOptions(slots = 6)), table, slots = 6, clock = { now })
        fun PersonalEngine.bar(typed: String) = suggest(typed, true, { false }, meant(FixRule.KEYBOARD.withNames())).suggestions.map { it.text }
        val first = withNames()
        repeat(2) { first.learn("Ankara'da", true) { false } }
        first.leaveAlone("ankara'ya")
        val file = java.io.ByteArrayOutputStream()
        first.write(file)
        val text = file.toString(Charsets.UTF_8)
        assertTrue("w\tAnkara'da\t2\n" in text, text)
        assertTrue("k\tankara'ya\t1\n" in text, text)
        val again = withNames(PersonalTable.read(file.toByteArray().inputStream()))
        assertTrue(again.isLeftAlone("ankara'ya"))
        assertTrue(again.bar("ankara").let { it.indexOf("Ankara'da") < it.indexOf("Ankara'ya") })
        // A table as 0.10.1 wrote it, lines of letters only, reads as it did; and its engine reads the new lines without harm.
        val old = "#suffixchain-personal 1\nw\tankaraya\t3\ns\tbranch\t1\nc\tyaptı\t1\nk\tsimdi\t1\n"
        val reread = java.io.ByteArrayOutputStream().also { PersonalTable.read(old.byteInputStream()).write(it) }.toString(Charsets.UTF_8)
        assertEquals(old, reread)
        val withoutNames = personal(PersonalTable.read(file.toByteArray().inputStream()))
        assertEquals(emptyList(), withoutNames.topWords(5))
    }

    // Found by reading the code: the user's spelling and the learned stem's form are the same word.
    @Test
    fun aFormOfALearnedStemWrittenWithACapitalIsOfferedOnce() {
        val engine = personal()
        engine.type("Slack", "Slackte")
        assertEquals(listOf("Slackte", "slackten"), engine.texts("slackt"))
    }

    // Found by reading the code: the spelling that leads is the one written most, also after a word is taken back.
    @Test
    fun takingAWordBackGivesTheLeadBackToTheSpellingWrittenMoreOften() {
        val table = PersonalTable()
        val engine = personal(table)
        engine.type("Figma", "Figma", "figma", "figma")
        assertEquals(listOf("figma"), engine.texts("fig")) // written as often, and last
        engine.unlearn("figma")
        assertEquals(2, table.count("Figma"))
        assertEquals(1, table.count("figma"))
        assertEquals(listOf("Figma"), engine.texts("fig"))
        // the same as a keyboard that starts again with this table
        assertEquals(listOf("Figma"), personal(table).texts("fig"))
    }

    @Test
    fun takingAWordBackLeavesTheLeadWhereItIsStillWrittenMost() {
        val table = PersonalTable()
        val engine = personal(table)
        engine.type("Figma", "figma", "figma", "figma")
        engine.unlearn("figma")
        assertEquals(listOf("figma"), engine.texts("fig"))
    }

    // A word of the pack written with a capital (the name Deniz, a heading) does not hide the
    // pack's own word: both are offered, as before the duplicate of a learned stem's form was removed.
    @Test
    fun aPackWordWrittenWithACapitalDoesNotHideTheSmallOne() {
        val engine = personal()
        engine.type("Yapacak", "Yapacak")
        val bar = engine.texts("yapa")
        assertTrue("Yapacak" in bar, "$bar")
        assertTrue("yapacak" in bar, "$bar")
    }

    // ---- package 24: found by reading the code ----

    // A form that changes the stem's last letter (kitap, kitabım) is built on the typed word as much as
    // one that keeps it: it is one of the user's forms too, also when the pack ranks it far down.
    @Test
    fun aFormThatChangesTheStemsLastLetterIsOneOfTheUsersFormsToo() {
        val engine = PersonalEngine(SuffixEngine(kitapPack(), EngineOptions(slots = 6)), slots = 6, clock = { now })
        engine.type("kitabım", "kitabım", "kitabım", "kitapta")
        // both are the user's forms of "kitap"; the one written more often leads
        assertEquals(listOf("kitabım", "kitapta"), engine.texts("kitap").take(2))
        // one letter earlier nothing changes
        assertEquals(listOf("kitabım", "kitapta"), engine.texts("kita").take(2))
    }

    @Test
    fun theUsersFormsOfAStemAreOrderedByUseWhateverTheirLetters() {
        val engine = personal()
        engine.type("yapacaklar", "yapacaklar", "yapacağım", "yapacağım", "yapacağım")
        assertEquals(listOf("yapacağım", "yapacaklar"), engine.texts("yapacak"))
    }

    private fun kitapPack() = LanguagePack.of("tr", listOf(
        PackEntry("kitap", emptyList(), "kitap", 500),
        PackEntry("kitap", listOf("A3pl"), "kitaplar", 300),
        PackEntry("kitap", listOf("Loc"), "kitapta", 250),
        PackEntry("kitap", listOf("Abl"), "kitaptan", 220),
        PackEntry("kitap", listOf("Acc"), "kitabı", 200),
        PackEntry("kitap", listOf("Dat"), "kitaba", 100),
        PackEntry("kitap", listOf("Gen"), "kitabın", 80),
        PackEntry("kitap", listOf("P1sg"), "kitabım", 50),
    ))

    // The pack ranks "kitabım" last, so it leads only as the user's form: while one writing is left it leads,
    // with none left the bar is the pack's again, and a keyboard that starts again with the table finds it too.
    @Test
    fun aSoftenedFormIsTheUsersFormWhileAWritingOfItIsLeft() {
        val suffixes = SuffixEngine(kitapPack(), EngineOptions(slots = 6))
        val table = PersonalTable()
        val engine = PersonalEngine(suffixes, table, slots = 6, clock = { now })
        val packs = engine.texts("kitap")
        engine.type("kitabım", "kitabım")
        engine.unlearn("kitabım")
        assertEquals("kitabım", engine.texts("kitap")[0])
        engine.unlearn("kitabım")
        assertEquals(packs, engine.texts("kitap"))
        engine.type("kitabım", "kitabım")
        assertEquals("kitabım", engine.texts("kitap")[0])
        assertEquals(engine.texts("kitap"), PersonalEngine(suffixes, table, slots = 6, clock = { now }).texts("kitap"))
    }

    // The small spelling is the user's while the capital was written once: the typed small word is kept as typed,
    // not left open for a correction to a capital that is no longer offered.
    @Test
    fun aPackWordWrittenOnceWithACapitalIsStillKeptAsTypedSmall() {
        val engine = personal()
        engine.type("yapacak", "Yapacak")
        assertEquals("yapacak", engine.texts("yapa")[0])
        assertTrue(engine.keepsAsTyped("yapacak", true, { false }))
        engine.type("Yapacak") // twice with the capital: now the typed small word may be corrected to it
        assertFalse(engine.keepsAsTyped("yapacak", true, { false }))
    }

    // One writing with a capital is no spelling for a word of the pack: two are, as for everything else the user writes.
    @Test
    fun aPackWordWrittenOnceInCapitalsIsNotWrittenInCapitalsFromThenOn() {
        val engine = personal()
        engine.type("YAPACAK") // once, with caps lock
        assertEquals("yapacak", engine.fix("yaoacak", oToP).clearFix()?.text)
        assertEquals("yapacak", engine.texts("yapa")[0])
        engine.type("YAPACAK") // twice: the user's spelling
        assertEquals("YAPACAK", engine.texts("yapa")[0])
    }
}
