package suffixchain.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A name of the pack typed in one piece with its suffix: the engine answers with the name's
 * capital and the mark before the suffix. Every word here is a well-known place, a common
 * first name or made up.
 */
class NameTypingTest {
    private val english = setOf("the", "version")
    private val isEnglish: (String) -> Boolean = { it in english }

    private fun engineOf(pack: LanguagePack) = PersonalEngine(SuffixEngine(pack, EngineOptions(slots = 6)), slots = 6, clock = { 0L })

    private fun engine(names: List<Name> = NamePack.names, moreWords: List<PackEntry> = emptyList()) = engineOf(NamePack.pack(names, moreWords))

    /** A keyboard with a key for every letter, on which no tap speaks for another key. */
    private fun meant(rule: FixRule = FixRule.NAMES, vararg at: Pair<Int, List<LetterGuess>>) = object : Meant {
        private val byIndex = mapOf(*at)
        override fun at(index: Int, typed: Char) = byIndex[index] ?: emptyList()
        override val rule = rule
    }

    private fun PersonalEngine.ask(
        typed: String, rule: FixRule = FixRule.NAMES, isOtherWord: (String) -> Boolean = isEnglish, packSentence: Boolean = false,
        isOtherSmallWord: (String) -> Boolean = isOtherWord,
    ) = suggest(typed, true, isOtherWord, meant(rule), packSentence, false, isOtherSmallWord)

    private fun PersonalEngine.Answer.nameFixes() = fixes.filter { it.isName }.map { it.text }

    private fun PersonalEngine.written(typed: String, rule: FixRule = FixRule.NAMES): String? = ask(typed, rule).clearFix()?.text

    @Test
    fun aNameWithItsSuffixGetsItsCapitalAndTheMark() {
        val engine = engine()
        val answer = engine.ask("ankaraya")
        assertEquals("Ankara'ya", answer.clearFix()?.text)
        assertTrue(answer.fixes[0].isName)
        assertEquals(setOf(Change.NAME), answer.fixes[0].changes)
        assertEquals(0, answer.fixes[0].changed)
        assertFalse(answer.fixes[0].held)
        assertFalse(answer.fixes[0].isRestore)
        assertEquals(PersonalEngine.Source.NAME, answer.source)
        assertEquals("İstanbul'a", engine.written("istanbula"))
        assertEquals("Ahmet'in", engine.written("ahmetin"))
        assertEquals("Ankara'daki", engine.written("ankaradaki"))
    }

    @Test
    fun aNameAloneGetsItsCapital() {
        val engine = engine()
        assertEquals("Ankara", engine.written("ankara"))
        val typedRight = engine.ask("Ankara")
        assertEquals(emptyList(), typedRight.fixes.map { it.text })
        assertNull(typedRight.clearFix())
        assertEquals(PersonalEngine.Source.NAME, typedRight.source)
    }

    @Test
    fun thePluralAndWordBuildingSuffixesTakeNoMark() {
        val engine = engine()
        assertEquals("Ahmetler", engine.written("ahmetler"))
        assertEquals("Ankaralı", engine.written("ankaralı"))
    }

    @Test
    fun anOrdinaryWordIsLeft() {
        val engine = engine()
        for (word in listOf("bana", "masa", "canın", "can")) {
            val answer = engine.ask(word)
            assertEquals(emptyList(), answer.nameFixes(), word)
            assertNull(answer.clearFix(), word)
        }
        // "ban" is a name, and "bana" would read as it with a suffix: without the ordinary word it does.
        assertEquals("Ban'a", engineOf(LanguagePack.of("tr", NamePack.nameChains, NamePack.rule, NamePack.turkish, Names('\'', NamePack.names))).written("bana"))
    }

    @Test
    fun myAndYourAreNotReadFromJoinedLetters() {
        val answer = engine().ask("ankaram")
        assertEquals(emptyList(), answer.nameFixes())
        assertNull(answer.clearFix())
    }

    @Test
    fun aWordOfAnotherLanguageIsLeft() {
        val engine = engine()
        for (packSentence in listOf(false, true)) {
            val answer = engine.ask("ankaraya", isOtherWord = { it == "ankaraya" }, packSentence = packSentence)
            assertEquals(emptyList(), answer.nameFixes())
            assertNull(answer.clearFix())
        }
    }

    @Test
    fun aNameThatIsASmallWordElsewhereIsOnlyOffered() {
        val engine = engine()
        val answer = engine.ask("billin", isOtherSmallWord = { it == "bill" })
        assertEquals(listOf("Bill'in"), answer.nameFixes())
        assertTrue(answer.offerOnly)
        assertNull(answer.clearFix())
        assertEquals("Bill'in", engine.written("billin"))
    }

    @Test
    fun twoNamesNeedTheMargin() {
        val both = engine().ask("hayriye")
        assertEquals(setOf("Hayriye", "Hayri'ye"), both.nameFixes().toSet())
        assertNull(both.clearFix())
        val rare = NamePack.names.map { if (it.letters == "hayriye") Name("hayriye", "Hayriye", 2, false) else it }
        assertEquals("Hayri'ye", engine(rare).written("hayriye"))
        // Without a margin the more frequent is written.
        assertEquals("Hayriye", engine().ask("hayriye").clearFix(FixRule.NAMES.copy(nameMargin = 1.0))?.text)
    }

    @Test
    fun aWordLeftAloneIsLeft() {
        val engine = engine()
        engine.leaveAlone("ankaraya")
        val answer = engine.ask("ankaraya")
        assertEquals(emptyList(), answer.nameFixes())
        assertNull(answer.clearFix())
        assertEquals("Ankara'da", engine.written("ankarada"))
    }

    @Test
    fun whatTheUserWroteBeforeDoesNotHoldItBack() {
        val engine = engine()
        // "Ankara" is a word of the other language, with a capital: the joined form teaches it as a stem.
        val isOther: (String) -> Boolean = { it == "ankara" }
        engine.learn("ankaraya", true, isOther)
        engine.learn("ankaraya", true, isOther)
        assertTrue(engine.knows("ankaraya")) // a form of the taught stem
        val answer = engine.ask("ankaraya", isOtherWord = isOther, isOtherSmallWord = { false })
        assertEquals("Ankara'ya", answer.clearFix()?.text)
        assertEquals(listOf("Ankara'ya"), answer.nameFixes())
    }

    @Test
    fun capitalsInATypedName() {
        val engine = engine()
        assertEquals("İstanbul'a", engine.written("İstanbula"))
        assertEquals("Ankara'ya", engine.written("Ankaraya"))
        assertEquals(listOf("ANKARA'YA"), engine.ask("ANKARAYA").nameFixes())
        assertEquals(listOf("İSTANBUL'A"), engine.ask("İSTANBULA").nameFixes())
        assertEquals(listOf("AnkarA'ya"), engine.ask("ankarAya").nameFixes())
        assertEquals(listOf("Ankara'yA"), engine.ask("ankarayA").nameFixes())
    }

    @Test
    fun aNameWithoutAHarmonyGroupStandsAlone() {
        val engine = engine()
        assertEquals("Ng", engine.written("ng"))
        val answer = engine.ask("nga")
        assertEquals(emptyList(), answer.nameFixes())
        assertNull(answer.clearFix())
    }

    private fun PersonalEngine.Answer.told() = Triple(fixes.map { Triple(it.text, it.count, it.changes) }, suggestions, source)

    @Test
    fun withoutTheSwitchNothingHappens() {
        val with = engine()
        val without = engineOf(NamePack.packWithoutNames())
        for (word in listOf("ankaraya", "ankara", "bana", "ank")) {
            assertEquals(without.ask(word, FixRule.KEYBOARD).told(), with.ask(word, FixRule.KEYBOARD).told(), word)
            assertNull(with.ask(word, FixRule.KEYBOARD).clearFix(), word)
        }
        assertEquals(without.suggest("ankaraya", true, isEnglish).told(), with.suggest("ankaraya", true, isEnglish).told())
    }

    @Test
    fun aPackWithoutNamesAnswersAsBefore() {
        val engine = engineOf(NamePack.packWithoutNames())
        for (word in listOf("ankaraya", "ankara", "bana", "ank")) {
            assertEquals(engine.ask(word, FixRule.KEYBOARD).told(), engine.ask(word, FixRule.NAMES).told(), word)
        }
    }

    @Test
    fun longLettersAfterANameStayFast() {
        val engine = engine()
        val long = "ankara" + "yadakilerdenmisinizacabanedenk" // 30 letters behind the name
        assertEquals(36, long.length)
        val repeated = "ana".repeat(10)
        for (word in listOf(long, repeated)) {
            repeat(200) { engine.ask(word) }
            // The best of five: a pause of the machine is not the engine's time.
            val best = (1..5).minOf {
                val start = System.nanoTime()
                engine.ask(word)
                System.nanoTime() - start
            }
            assertTrue(best < 20_000_000, "$word took ${best / 1000} µs")
            assertEquals(emptyList(), engine.ask(word).nameFixes())
        }
    }
}
