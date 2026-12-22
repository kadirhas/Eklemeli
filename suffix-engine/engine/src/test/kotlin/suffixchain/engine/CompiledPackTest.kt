package suffixchain.engine

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CompiledPackTest {
    private val tree = TinyPack.pack()

    private fun compiled(options: EngineOptions = EngineOptions(), busyPrefixThreshold: Int = 1000): ByteArray {
        val bytes = ByteArrayOutputStream()
        PackCompiler.compile(tree, options, bytes, busyPrefixThreshold)
        return bytes.toByteArray()
    }

    private fun allPrefixes(): Set<String> =
        TinyPack.entries.flatMap { entry -> (1..entry.surface.length).map { entry.surface.substring(0, it) } }.toSet()

    @Test
    fun theWordAFormIsBuiltOnIsTold() {
        val pack = CompiledPack.open(ByteBuffer.wrap(compiled()))
        assertEquals(listOf("kitap"), pack.stemsOf("kitabı"))
        assertEquals(emptyList(), pack.stemsOf("kitap")) // a bare word
        assertEquals(emptyList(), pack.stemsOf("kitab")) // no form
    }

    @Test
    fun keepsLanguageAndFormCount() {
        val pack = CompiledPack.open(ByteBuffer.wrap(compiled()))
        assertEquals("tr", pack.language)
        assertEquals(TinyPack.entries.map { it.surface }.toSet().size, pack.formCount)
        assertTrue(pack.containsForm("kitabı"))
        assertTrue(!pack.containsForm("kitab"))
    }

    @Test
    fun endShareIsTheShareOfOccurrencesThatEndAtTheForm() {
        val engine = SuffixEngine(CompiledPack.open(ByteBuffer.wrap(compiled())))
        assertEquals(300.0 / 570, engine.endShare("yapacak"))
        assertEquals(1.0, engine.endShare("yapacaktım"))
        assertEquals(0.0, engine.endShare("zzz"))
        assertEquals(120.0 / 130, engine.endShare("yüz"))
        assertEquals(engine.endShare("kitap"), engine.endShare("KİTAP"))
        assertEquals(0.0, engine.endShare("yap2"))
    }

    @Test
    fun precomputedAnswersEqualFreshOnes() {
        for (options in listOf(EngineOptions(), EngineOptions(maxSteps = 2, preferDistinct = true), EngineOptions(slots = 5))) {
            val fresh = SuffixEngine(CompiledPack.open(ByteBuffer.wrap(compiled(options, Int.MAX_VALUE))), options)
            val tabled = SuffixEngine(CompiledPack.open(ByteBuffer.wrap(compiled(options, 0))), options)
            for (prefix in allPrefixes()) {
                assertEquals(fresh.suggest(prefix), tabled.suggest(prefix), "prefix '$prefix' with $options")
            }
        }
    }

    @Test
    fun answersCompiledForOtherOptionsAreIgnored() {
        val compiledForDefaults = CompiledPack.open(ByteBuffer.wrap(compiled(EngineOptions(), 0)))
        val other = EngineOptions(maxSteps = 1)
        val fresh = SuffixEngine(CompiledPack.open(ByteBuffer.wrap(compiled(other, Int.MAX_VALUE))), other)
        val engine = SuffixEngine(compiledForDefaults, other)
        for (prefix in allPrefixes()) assertEquals(fresh.suggest(prefix), engine.suggest(prefix), prefix)
    }

    @Test
    fun formsWithPrefixReportTheirEndCounts() {
        val pack = CompiledPack.open(ByteBuffer.wrap(compiled()))
        val seen = HashMap<String, Long>()
        pack.forEachFormWithPrefix("yü") { form, endCount -> seen[form] = endCount }
        assertEquals(mapOf("yüz" to 120L, "yüzdü" to 10L), seen)
    }

    @Test
    fun aDamagedPackIsRejected() {
        val good = compiled()
        assertFailsWith<IllegalArgumentException> { CompiledPack.open(ByteBuffer.wrap(good.copyOf(good.size - 7))) }
        assertFailsWith<IllegalArgumentException> { CompiledPack.open(ByteBuffer.wrap(good.copyOf(10))) }
        assertFailsWith<IllegalArgumentException> { CompiledPack.open(ByteBuffer.wrap(ByteArray(0))) }
        val wrongMagic = good.copyOf().also { it[0] = 'X'.code.toByte() }
        assertFailsWith<IllegalArgumentException> { CompiledPack.open(ByteBuffer.wrap(wrongMagic)) }
        val wrongVersion = good.copyOf().also { it[7] = 99 }
        val error = assertFailsWith<IllegalArgumentException> { CompiledPack.open(ByteBuffer.wrap(wrongVersion)) }
        assertTrue("version" in error.message!!, error.message)
    }

    @Test
    fun anEmptyPackGivesNoSuggestions() {
        val bytes = ByteArrayOutputStream()
        PackCompiler.compile(LanguagePack.of("tr", emptyList()), EngineOptions(), bytes)
        val engine = SuffixEngine(CompiledPack.open(ByteBuffer.wrap(bytes.toByteArray())))
        assertTrue(engine.suggest("yap").isEmpty())
        assertEquals(0.0, engine.endShare("yap"))
    }

    @Test
    fun knowsExactlyTheFormsInThePack() {
        val engine = SuffixEngine(CompiledPack.open(ByteBuffer.wrap(compiled())))
        assertTrue(engine.knows("yapacak"))
        assertTrue(engine.knows("YAPACAK"))
        assertTrue(engine.knows("Kitabı"))
        assertTrue(!engine.knows("yapaca")) // only the start of a form
        assertTrue(!engine.knows("yap2"))
        assertTrue(!engine.knows(""))
    }

    private val turkish = mapOf('c' to "ç", 'g' to "ğ", 'i' to "ı", 'o' to "ö", 's' to "ş", 'u' to "ü")

    @Test
    fun plainLettersSurviveCompiling() {
        val withLetters = LanguagePack.of("tr", TinyPack.entries, null, turkish)
        val pack = CompiledPack.open(PackCompiler.compileToBuffer(withLetters, EngineOptions()))
        assertEquals(turkish, pack.plainLetters)
        assertEquals(turkish, SuffixEngine(pack).plainLetters)
        assertEquals(emptyMap(), CompiledPack.open(ByteBuffer.wrap(compiled())).plainLetters)
    }

    @Test
    fun aPackOfTheOlderFormatOpensWithoutPlainLetters() {
        val withLetters = LanguagePack.of("tr", TinyPack.entries, null, turkish)
        val bytes = ByteArrayOutputStream()
        PackCompiler.compile(withLetters, EngineOptions(), bytes, 0, formatVersion = 3)
        val old = CompiledPack.open(ByteBuffer.wrap(bytes.toByteArray()))
        assertEquals(emptyMap(), old.plainLetters)
        assertEquals("tr", old.language)
        val new = CompiledPack.open(PackCompiler.compileToBuffer(withLetters, EngineOptions(), 0))
        for (prefix in allPrefixes()) {
            assertEquals(SuffixEngine(new).suggest(prefix), SuffixEngine(old).suggest(prefix), "prefix '$prefix'")
        }
        assertTrue(SuffixEngine(old).suggest("yap").isNotEmpty())
    }

    private val someNames = Names('\'', listOf(Name("ankara", "Ankara", 600, false), Name("can", "Can", 40, true)))

    @Test
    fun namesSurviveCompiling() {
        val withNames = LanguagePack.of("tr", TinyPack.entries, null, turkish, someNames)
        val pack = CompiledPack.open(PackCompiler.compileToBuffer(withNames, EngineOptions()))
        assertEquals(someNames.encode(), pack.names.encode())
        assertEquals("Ankara", SuffixEngine(pack).names.find("ankara")?.spelling)
        assertEquals(turkish, pack.plainLetters)
        assertEquals(0, CompiledPack.open(ByteBuffer.wrap(compiled())).names.size)
    }

    @Test
    fun aPackOfFormat4OpensWithoutNames() {
        val withNames = LanguagePack.of("tr", TinyPack.entries, null, turkish, someNames)
        val bytes = ByteArrayOutputStream()
        PackCompiler.compile(withNames, EngineOptions(), bytes, 0, formatVersion = 4)
        val old = CompiledPack.open(ByteBuffer.wrap(bytes.toByteArray()))
        assertEquals(0, old.names.size)
        assertEquals(turkish, old.plainLetters)
        val new = CompiledPack.open(PackCompiler.compileToBuffer(withNames, EngineOptions(), 0))
        assertEquals(2, new.names.size)
        assertEquals(SuffixEngine(new).suggest("yap"), SuffixEngine(old).suggest("yap"))
        assertTrue(SuffixEngine(old).suggest("yap").isNotEmpty())
        for (prefix in allPrefixes()) {
            assertEquals(SuffixEngine(new).suggest(prefix), SuffixEngine(old).suggest(prefix), "prefix '$prefix'")
        }
    }

    @Test
    fun anUnknownFormatIsRefused() {
        val unknown = compiled().also { it[7] = 6 }
        val error = assertFailsWith<IllegalArgumentException> { CompiledPack.open(ByteBuffer.wrap(unknown)) }
        assertTrue("3" in error.message!! && "5" in error.message!!, error.message)
    }
}
