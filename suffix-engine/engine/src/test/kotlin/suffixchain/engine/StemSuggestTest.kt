package suffixchain.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StemSuggestTest {
    private val engine = StemPack.engine()

    private fun texts(suggestions: List<Suggestion>) = suggestions.map { it.text }

    @Test
    fun aStemFromOutsideThePackTakesTheChainsOfItsClass() {
        val front = engine.stemSteps("branch", "", StemPack.E)
        assertEquals(listOf("branche", "branchler", "branchi", "branchte", "branchten", "branchleri"), texts(front.nouns))
        assertEquals(listOf("branchle", "branchledi", "branchledim"), texts(front.verbs))
        val back = engine.stemSteps("branch", "", StemPack.A)
        assertEquals(listOf("brancha", "branchı", "branchlar", "branchta"), texts(back.nouns))
    }

    @Test
    fun typedLettersAfterTheStemNarrowTheSteps() {
        val steps = engine.stemSteps("branch", "t", StemPack.E)
        assertEquals(listOf("branchte", "branchten"), texts(steps.nouns))
        assertTrue(steps.verbs.isEmpty())
        val verbs = engine.stemSteps("push", "l", StemPack.U)
        assertEquals(listOf("pushlar"), texts(verbs.nouns))
        assertEquals(listOf("pushla", "pushladı", "pushladım", "pushluyor", "pushlamak"), texts(verbs.verbs))
    }

    @Test
    fun aCompleteChainContinuesWithWhatIsBuiltOnIt() {
        assertEquals(listOf("branchleri"), texts(engine.stemSteps("branch", "ler", StemPack.E).nouns))
        assertTrue(engine.stemSteps("branch", "zz", StemPack.E).isEmpty())
    }

    @Test
    fun theHarmonyGroupsThatFitATypedChain() {
        assertEquals(listOf(StemPack.E, StemPack.UE), engine.harmoniesOfChain("branch", "e"))
        assertEquals(listOf(StemPack.E), engine.harmoniesOfChain("branch", "ten"))
        assertEquals(listOf(StemPack.A, StemPack.U), engine.harmoniesOfChain("push", "ladım"))
        assertEquals(emptyList(), engine.harmoniesOfChain("branch", "xyz"))
        // No noun classes for stems ending in a vowel in this small pack.
        assertEquals(emptyList(), engine.harmoniesOfChain("data", ""))
    }

    @Test
    fun endShareAndFormsOfAStemChain() {
        assertEquals(250.0 / 350, engine.stemEndShare("branch", "ler", StemPack.E))
        assertEquals(1.0, engine.stemEndShare("push", "ladım", StemPack.U))
        assertEquals(0.0, engine.stemEndShare("push", "xyz", StemPack.U))
        assertEquals(listOf("branchleri", "branchler", "branch"), engine.stemFormsThrough("branch", "leri", StemPack.E))
        assertEquals(listOf("pushladım", "pushladı", "pushla"), engine.stemFormsThrough("push", "ladım", StemPack.U))
        assertEquals(emptyList(), engine.stemFormsThrough("push", "xyz", StemPack.U))
    }

    @Test
    fun formsThroughAWordOfThePack() {
        assertEquals(listOf("göndereyim", "göndere", "gönder"), engine.formsThrough("göndereyim"))
        assertEquals(listOf("gönder"), engine.formsThrough("gönder"))
        assertEquals(emptyList(), engine.formsThrough("gönde"))
    }

    @Test
    fun classChainsAreInvisibleToOrdinaryQuestions() {
        val mark = StemPack.rule.nounMark(StemPack.E, StemPack.VOICELESS)
        assertTrue(engine.suggest("$mark").isEmpty())
        assertTrue(!engine.knows("${mark}e"))
        assertEquals(0.0, engine.endShare("${mark}e"))
        assertEquals(null, engine.normalized("${mark}e"))
        assertEquals("ışık", engine.normalized("IŞIK"))
    }

    @Test
    fun theMostCommonWordsLeaveOutClassChains() {
        assertEquals(listOf("yap", "ben", "bir", "ve", "gönder"), engine.commonWords(5))
    }

    @Test
    fun precomputedAnswersAlsoServeClassPrefixes() {
        val compiled = CompiledPack.open(PackCompiler.compileToBuffer(StemPack.pack(), EngineOptions(), busyPrefixThreshold = 2))
        val precomputed = SuffixEngine(compiled, EngineOptions())
        val plain = SuffixEngine(StemPack.pack(), EngineOptions())
        assertTrue(compiled.prefixCount > 0)
        assertEquals(texts(plain.stemSteps("branch", "", StemPack.E).nouns), texts(precomputed.stemSteps("branch", "", StemPack.E).nouns))
        assertEquals(listOf("branche", "branchler", "branchi"), texts(precomputed.stemSteps("branch", "", StemPack.E).nouns))
    }

    @Test
    fun aPackWithoutARuleAnswersNothingAboutStems() {
        val plain = SuffixEngine(TinyPack.pack())
        assertTrue(plain.stemSteps("branch", "", 0).isEmpty())
        assertEquals(emptyList(), plain.harmoniesOfChain("branch", "e"))
        assertEquals(0.0, plain.stemEndShare("branch", "e", 0))
    }
}
