package suffixchain.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SuffixEngineTest {
    private val pack = TinyPack.pack()
    private val engine = SuffixEngine(pack)

    private fun texts(typed: String, options: EngineOptions = EngineOptions()): List<String> =
        SuffixEngine(pack, options).suggest(typed).map { it.text }

    @Test
    fun offersTheMostFrequentNextStepsOfAStem() {
        assertEquals(listOf("yaptı", "yapacak", "yapar"), texts("yap"))
    }

    @Test
    fun withoutPreferDistinctAFormAndItsExtensionCanShareTheBar() {
        assertEquals(listOf("yaptı", "yapacak", "yaptım"), texts("yap", EngineOptions(preferDistinct = false)))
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
        val steps = SuffixEngine(pack, EngineOptions(preferDistinct = false)).suggest("yap").associate { it.text to it.steps }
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
        assertEquals(listOf("yaptı"), texts("yap", EngineOptions(slots = 1)))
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
}
