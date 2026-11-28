package suffixchain.engine

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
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
}
