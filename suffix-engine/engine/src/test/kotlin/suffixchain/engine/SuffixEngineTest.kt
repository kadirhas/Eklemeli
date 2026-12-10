package suffixchain.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SuffixEngineTest {
    private val pack = TinyPack.pack()
    // Most tests pin these two settings so that they do not move with the defaults.
    private val twoStepsDistinct = EngineOptions(maxSteps = 2, preferDistinct = true)
    private val engine = SuffixEngine(pack, twoStepsDistinct)

    private fun texts(typed: String, options: EngineOptions = twoStepsDistinct): List<String> =
        SuffixEngine(pack, options).suggest(typed).map { it.text }

    @Test
    fun offersTheMostFrequentNextStepsOfAStem() {
        assertEquals(listOf("yaptı", "yapacak", "yapar"), texts("yap"))
    }

    @Test
    fun withoutPreferDistinctAFormAndItsExtensionCanShareTheBar() {
        assertEquals(listOf("yaptı", "yapacak", "yaptım"), texts("yap", EngineOptions(maxSteps = 2, preferDistinct = false)))
    }

    @Test
    fun continuesAPickedFormIncludingSoftenedSpellings() {
        assertEquals(listOf("yapacağım", "yapacaklar", "yapacaktı"), texts("yapacak"))
    }

    @Test
    fun followsTypingThroughASoftenedForm() {
        assertEquals(listOf("yapacağım"), texts("yapacağ"))
    }

    @Test
    fun offersASoftenedFormThatDoesNotExtendTheTypedLetters() {
        assertEquals(listOf("kitabı"), texts("kitap"))
    }

    @Test
    fun completesStemsAndBackfillsWithNestedForms() {
        assertEquals(listOf("yap", "yapı", "yaptı"), texts("ya"))
    }

    @Test
    fun maxStepsLimitsHowFarOneTapGoes() {
        val oneStep = texts("yap", EngineOptions(maxSteps = 1, preferDistinct = false))
        assertFalse("yaptım" in oneStep, oneStep.toString())
        assertEquals(listOf("yaptı", "yapacak", "yapar"), oneStep)
    }

    @Test
    fun reportsHowManyStepsEachSuggestionAdds() {
        val steps = SuffixEngine(pack, EngineOptions(maxSteps = 2, preferDistinct = false)).suggest("yap").associate { it.text to it.steps }
        assertEquals(mapOf("yaptı" to 1, "yapacak" to 1, "yaptım" to 2), steps)
    }

    @Test
    fun aFormSharedByTwoLemmasAppearsOnceWithSummedScore() {
        val suggestions = engine.suggest("yü")
        assertEquals(1, suggestions.count { it.text == "yüz" })
        assertEquals(130, suggestions.single { it.text == "yüz" }.score)
    }

    @Test
    fun slotsLimitsTheNumberOfSuggestions() {
        assertEquals(listOf("yaptı"), texts("yap", twoStepsDistinct.copy(slots = 1)))
    }

    @Test
    fun capitalLettersAreLoweredWithTheLanguagesOwnRules() {
        assertEquals(texts("kitap"), texts("KİTAP"))
        assertEquals(listOf("ışığı"), texts("IŞIK"))
    }

    @Test
    fun textThatIsNotOnlyLettersGivesNothing() {
        for (typed in listOf("ankara'", "yap2", "yap ", "", " ", "yap-")) {
            assertTrue(engine.suggest(typed).isEmpty(), "'$typed'")
        }
    }

    @Test
    fun unknownOrFinishedWordsGiveNothing() {
        assertTrue(engine.suggest("xyz").isEmpty())
        assertTrue(engine.suggest("yapacaktım").isEmpty())
    }

    @Test
    fun veryLongInputGivesNothingAndDoesNotThrow() {
        assertTrue(engine.suggest("a".repeat(500)).isEmpty())
    }

    @Test
    fun defaultsAreTheSettingsThatMeasuredBest() {
        // docs/wp1-results.md: three steps per tap and no distinct-branch rule saved the most.
        assertEquals(EngineOptions(slots = 3, maxSteps = 3, preferDistinct = false), EngineOptions())
    }

    @Test
    fun aStemThatChangesItsLastLetterStillCountsAsTyped() {
        // "git" becomes "gid" before a vowel. Having typed "gidiyo", the stem is behind the
        // user, so "gidiyor" is one step away, not two.
        val changing = LanguagePack.of(
            "tr",
            listOf(
                PackEntry("git", emptyList(), "git", 100),
                PackEntry("git", listOf("Prog1"), "gidiyor", 50),
                PackEntry("git", listOf("Prog1", "A1sg"), "gidiyorum", 30),
            ),
        )
        val oneStep = SuffixEngine(changing, EngineOptions(maxSteps = 1))
        assertEquals(listOf("gidiyor"), oneStep.suggest("gidiyo").map { it.text })
        assertEquals(listOf("gidiyor"), oneStep.suggest("gid").map { it.text })
        assertEquals(listOf(1), oneStep.suggest("gidiyo").map { it.steps })
    }

    @Test
    fun saysWhetherAWordOfThePackBeginsWithTheLetters() {
        assertTrue(engine.begins("yapac"))
        assertTrue(engine.begins("yapacak"))
        assertFalse(engine.begins("yao"))
        assertFalse(engine.begins("yapacakx"))
    }

    @Test
    fun lettersWithDigitsAmongThem() {
        assertEquals("ya8acak", engine.normalizedWithDigits("Ya8acak"))
        assertEquals("ı5", SuffixEngine(pack, twoStepsDistinct).normalizedWithDigits("I5"))
        assertEquals(null, engine.normalizedWithDigits("yapacak"))
        assertEquals(null, engine.normalizedWithDigits("123"))
        assertEquals(null, engine.normalizedWithDigits("ya-8"))
        assertEquals(null, engine.normalizedWithDigits(""))
        assertEquals(null, engine.normalized("ya8acak"))
    }

    @Test
    fun theLettersWithWhichAStartGoesOn() {
        val stems = StemPack.engine()
        assertEquals("at", stems.lettersAfter("yap"))
        assertEquals("dei", stems.lettersAfter("gönder"))
        assertEquals("l", stems.lettersAfter("yapacak"))
        assertEquals("", stems.lettersAfter("yapacaklar"))
        assertEquals("", stems.lettersAfter("x"))
        // the first letters of words; the placeholders of the suffix classes are no letters
        assertEquals("bgvy", stems.lettersAfter(""))
        // the letters that stand first or second in a word of this small pack
        assertEquals("abegivyö", stems.alphabet)
        assertTrue(stems.alphabet.none(StemRule::isMark))
    }

    @Test
    fun aNamesFormAndItsCount() {
        val engine = SuffixEngine(NamePack.pack(), EngineOptions(slots = 6))
        val ankara = NamePack.name("ankara")
        val can = NamePack.name("can")
        assertEquals("Ankara'ya", engine.nameForm(ankara, "ya", false)!!.written)
        assertEquals("Ankaralar", engine.nameForm(ankara, "lar", false)!!.written)
        assertNull(engine.nameForm(ankara, "m", false))
        assertEquals("Ankara'm", engine.nameForm(ankara, "m", true)!!.written)
        assertNull(engine.nameForm(ankara, "lar", true)) // behind a typed mark only what is spelled with it
        assertNull(engine.nameForm(ankara, "yaya", false))
        assertNull(engine.nameForm(ankara, "'ya", false)) // the letters behind the name never hold the mark
        assertNull(engine.nameForm(can, "ın", false))
        assertNull(engine.nameForm(can, "", false))
        assertEquals("Can'ın", engine.nameForm(can, "ın", true)!!.written)
        assertEquals(600, engine.nameForm(ankara, "", false)!!.count)
        assertEquals("Ankara", engine.nameForm(ankara, "", false)!!.written)
        // 400 of the 2,030 words of the name's class end in this chain.
        assertEquals(118, engine.nameForm(ankara, "ya", false)!!.count)
        val chains = listOf("ya", "da", "daki", "yı", "nın", "lar", "lı")
        val withAChain = chains.sumOf { engine.nameForm(ankara, it, false)!!.count } +
            listOf("m", "n").sumOf { engine.nameForm(ankara, it, true)!!.count }
        assertTrue(withAChain <= 600 + chains.size + 2, "$withAChain")
        // Both a chain read from joined letters and one read behind a typed mark: the first counts.
        val ahmet = NamePack.name("ahmet")
        assertEquals(engine.nameForm(ahmet, "in", false)!!.count, engine.nameForm(ahmet, "in", true)!!.count)
        assertTrue(engine.nameChainBegins(ankara, "d", false))
        assertTrue(engine.nameChainBegins(ankara, "la", false))
        assertTrue(engine.nameChainBegins(ankara, "", false))
        assertFalse(engine.nameChainBegins(ankara, "m", false))
        assertTrue(engine.nameChainBegins(ankara, "m", true))
        assertFalse(engine.nameChainBegins(ankara, "la", true))
        assertFalse(engine.nameChainBegins(can, "ı", false))
        assertTrue(engine.nameChainBegins(can, "ı", true))
        assertFalse(engine.nameChainBegins(NamePack.name("ng"), "a", false))
    }

    @Test
    fun aNamesNextSteps() {
        val engine = SuffixEngine(NamePack.pack(), EngineOptions(slots = 6))
        val ankara = NamePack.name("ankara")
        val joined = engine.nameSteps(ankara, "", false)
        assertEquals(listOf("Ankara'ya", "Ankara'da", "Ankara'nın", "Ankara'yı", "Ankara'daki", "Ankaralar"), joined.map { it.text })
        // "Ankara'da" and the "Ankara'daki" built on it: 360 of the 2,030 words of the class pass through it.
        assertEquals(106, joined.first { it.text == "Ankara'da" }.score)
        assertEquals(listOf("Ankara'da", "Ankara'daki"), engine.nameSteps(ankara, "d", false).map { it.text })
        assertEquals(listOf("Ankaralar", "Ankaralı"), engine.nameSteps(ankara, "l", false).map { it.text })
        assertEquals(emptyList(), engine.nameSteps(ankara, "l", true))
        // Behind a typed mark: what is spelled with it, "my" and "your" too. A complete chain with nothing longer has no next form.
        assertEquals(listOf("Ankara'ya", "Ankara'da", "Ankara'nın", "Ankara'yı", "Ankara'daki", "Ankara'm"), engine.nameSteps(ankara, "", true).map { it.text })
        assertEquals(emptyList(), engine.nameSteps(ankara, "m", true))
        assertEquals(emptyList(), engine.nameSteps(ankara, "m", false))
        assertEquals(emptyList(), engine.nameSteps(NamePack.name("can"), "", false))
        assertEquals(listOf("Can'ın", "Can'a", "Can'ı"), engine.nameSteps(NamePack.name("can"), "", true).map { it.text })
        assertEquals(emptyList(), engine.nameSteps(NamePack.name("ng"), "", true))
        assertEquals(emptyList(), engine.nameSteps(ankara, "'d", false))
    }
}
