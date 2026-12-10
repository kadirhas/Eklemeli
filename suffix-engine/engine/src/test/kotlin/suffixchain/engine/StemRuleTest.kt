package suffixchain.engine

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StemRuleTest {
    private val rule = StemPack.rule

    @Test
    fun theLastLetterThatDecidesGivesTheHarmonyGroup() {
        assertEquals(StemPack.A, rule.harmonyOf("branch"))
        assertEquals(StemPack.U, rule.harmonyOf("push"))
        assertEquals(StemPack.E, rule.harmonyOf("server"))
        assertEquals(StemPack.UE, rule.harmonyOf("gül"))
        assertEquals(-1, rule.harmonyOf("sync"))
        assertEquals(-1, rule.harmonyOf(""))
    }

    @Test
    fun theLastLetterGivesTheEndingGroup() {
        assertEquals(StemPack.VOICELESS, rule.endingOf("branch"))
        assertEquals(StemPack.VOWEL, rule.endingOf("araba"))
        assertEquals(StemPack.OTHER, rule.endingOf("server"))
        assertEquals(StemPack.OTHER, rule.endingOf("pazartesiw"))
    }

    @Test
    fun marksAreOnePerClassAndNeverLetters() {
        val marks = (0 until rule.harmonyCount).flatMap { h -> (0..2).map { e -> rule.nounMark(h, e) } + rule.verbMark(h) }
        assertEquals(marks.size, marks.toSet().size)
        assertTrue(marks.all { StemRule.isMark(it) && !it.isLetter() })
        assertTrue("abcçığöşüz".none { StemRule.isMark(it) })
    }

    @Test
    fun theFourSetsOfMarksAreApart() {
        assertEquals(4, rule.harmonyCount)
        val marks = (0 until rule.harmonyCount).flatMap { h ->
            (0..2).flatMap { e -> listOf(rule.nounMark(h, e), rule.nameMark(h, e), rule.typedNameMark(h, e)) } + rule.verbMark(h)
        }
        assertEquals(marks.size, marks.toSet().size)
        assertTrue(marks.all { StemRule.isMark(it) && !it.isLetter() })
        assertEquals(0xE200 + 1 * 16 + 2, rule.nameMark(1, 2).code)
        assertEquals(0xE300 + 3 * 16 + 0, rule.typedNameMark(3, 0).code)
        assertTrue("abcçığöşüz'’".none { StemRule.isMark(it) })
    }

    @Test
    fun aRuleSurvivesBeingWrittenAsText() {
        val decoded = StemRule.decode(rule.encode())
        assertEquals(rule, decoded)
        assertEquals(StemPack.E, decoded.alternateOf(StemPack.A))
        assertEquals("le", decoded.verbLinkOf(StemPack.UE))
        assertEquals("ladım", decoded.verbExampleOf(StemPack.U))
        assertEquals(StemPack.VOICELESS, decoded.endingOf("iş"))
    }

    @Test
    fun brokenRuleTextIsRefused() {
        assertFailsWith<IllegalArgumentException> { StemRule.decode("harmony=a:0") }
        assertFailsWith<IllegalArgumentException> { StemRule.decode("nonsense") }
        assertFailsWith<IllegalArgumentException> { StemRule.decode(rule.encode().replace("alternate=1", "alternate=9")) }
    }

    @Test
    fun theTextPackKeepsTheRule() {
        val bytes = ByteArrayOutputStream()
        PackWriter.write("tr", StemPack.entries.asSequence(), bytes, rule)
        val text = PackReader.read(ByteArrayInputStream(bytes.toByteArray()))
        assertEquals(rule, text.stemRule)
        assertEquals(StemPack.entries, text.entries)
        assertEquals(rule, LanguagePack.load(ByteArrayInputStream(bytes.toByteArray())).stemRule)
    }

    @Test
    fun aTextPackWithoutARuleHasNone() {
        val bytes = ByteArrayOutputStream()
        PackWriter.write("tr", TinyPack.entries.asSequence(), bytes)
        assertNull(PackReader.read(ByteArrayInputStream(bytes.toByteArray())).stemRule)
    }

    @Test
    fun theCompiledPackKeepsTheRule() {
        val withRule = CompiledPack.open(PackCompiler.compileToBuffer(StemPack.pack(), EngineOptions()))
        assertEquals(rule, withRule.stemRule)
        val without = CompiledPack.open(PackCompiler.compileToBuffer(TinyPack.pack(), EngineOptions()))
        assertNull(without.stemRule)
    }

    @Test
    fun aPackOfTheFormatBeforeClassChainsIsRefused() {
        val bytes = ByteArrayOutputStream()
        PackCompiler.compile(TinyPack.pack(), EngineOptions(), bytes)
        val old = bytes.toByteArray().also { it[7] = 2 }
        val error = assertFailsWith<IllegalArgumentException> { CompiledPack.open(ByteBuffer.wrap(old)) }
        assertTrue("version 2" in error.message!!, error.message)
    }
}
