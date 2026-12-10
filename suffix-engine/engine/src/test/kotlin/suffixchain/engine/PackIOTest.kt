package suffixchain.engine

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PackIOTest {
    private val pack = TinyPack.pack()

    @Test
    fun roundTrip() {
        val bytes = ByteArrayOutputStream()
        PackWriter.write("tr", TinyPack.entries.asSequence(), bytes)
        val (language, entries) = PackReader.read(ByteArrayInputStream(bytes.toByteArray()))
        assertEquals("tr", language)
        assertEquals(TinyPack.entries, entries)
    }

    @Test
    fun loadBuildsTheSamePackAsOf() {
        val bytes = ByteArrayOutputStream()
        PackWriter.write("tr", TinyPack.entries.asSequence(), bytes)
        val loaded = LanguagePack.load(ByteArrayInputStream(bytes.toByteArray()))
        assertEquals("tr", loaded.language)
        assertEquals(2570, loaded.nodesWithSurface("yap").single().passCount)
    }

    @Test
    fun passCounts() {
        assertEquals(2570, pack.nodesWithSurface("yap").single().passCount)
        assertEquals(570, pack.nodesWithSurface("yapacak").single().passCount)
        assertEquals(750, pack.nodesWithSurface("yaptı").single().passCount)
    }

    @Test
    fun softenedChildKeepsParent() {
        assertEquals("kitap", pack.nodesWithSurface("kitabı").single().parent!!.surface)
    }

    @Test
    fun prefixLookup() {
        assertEquals(
            setOf("yapacak", "yapacaklar", "yapacaktı", "yapacaktım"),
            pack.nodesWithSurfacePrefix("yapacak").map { it.surface }.toSet(),
        )
    }

    @Test
    fun sameSurfaceTwoLemmas() {
        assertEquals(2, pack.nodesWithSurface("yüz").size)
    }

    @Test
    fun unknownSurfaceGivesNoNodes() {
        assertTrue(pack.nodesWithSurface("zzz").isEmpty())
        assertTrue(pack.nodesWithSurfacePrefix("zzz").isEmpty())
    }

    @Test
    fun sameKeyTwiceAddsCountsAndKeepsTheMoreFrequentSurface() {
        val merged = LanguagePack.of(
            "tr",
            listOf(
                PackEntry("gel", listOf("Fut", "A1sg"), "gelicem", 5),
                PackEntry("gel", listOf("Fut", "A1sg"), "geleceğim", 20),
            ),
        )
        val node = merged.nodesWithSurface("geleceğim").single()
        assertEquals(25, node.endCount)
        assertTrue(merged.nodesWithSurface("gelicem").isEmpty())
        assertEquals(2, node.depth)
        assertEquals(null, node.parent!!.surface)
    }

    @Test
    fun malformedLineNamesLineNumber() {
        val bytes = ByteArrayOutputStream()
        GZIPOutputStream(bytes).bufferedWriter(Charsets.UTF_8).use {
            it.write("#suffixchain-pack 1 tr\nyap\tyap\t10\nyap|Fut\tyapacak\n")
        }
        val error = assertFailsWith<IllegalArgumentException> {
            PackReader.read(ByteArrayInputStream(bytes.toByteArray()))
        }
        assertTrue("line 3" in error.message!!, error.message)
    }

    @Test
    fun missingHeaderIsRejected() {
        val bytes = ByteArrayOutputStream()
        GZIPOutputStream(bytes).bufferedWriter(Charsets.UTF_8).use { it.write("yap\tyap\t10\n") }
        val error = assertFailsWith<IllegalArgumentException> {
            PackReader.read(ByteArrayInputStream(bytes.toByteArray()))
        }
        assertTrue("line 1" in error.message!!, error.message)
    }

    @Test
    fun thePlainLettersLineSurvives() {
        val turkish = mapOf('c' to "ç", 'g' to "ğ", 'i' to "ı", 'o' to "ö", 's' to "ş", 'u' to "ü")
        val with = ByteArrayOutputStream()
        PackWriter.write("tr", TinyPack.entries.asSequence(), with, null, turkish)
        val read = PackReader.read(ByteArrayInputStream(with.toByteArray()))
        assertEquals(turkish, read.plainLetters)
        assertEquals(TinyPack.entries, read.entries)
        assertEquals(turkish, LanguagePack.load(ByteArrayInputStream(with.toByteArray())).plainLetters)

        val without = ByteArrayOutputStream()
        PackWriter.write("tr", TinyPack.entries.asSequence(), without)
        assertEquals(emptyMap(), PackReader.read(ByteArrayInputStream(without.toByteArray())).plainLetters)
        val text = java.util.zip.GZIPInputStream(ByteArrayInputStream(without.toByteArray())).bufferedReader(Charsets.UTF_8).readText()
        assertTrue("#plain-letters" !in text)
    }

    private val someNames = Names('\'', listOf(Name("ankara", "Ankara", 600, false), Name("can", "Can", 40, true)))

    @Test
    fun aPackWithNamesIsReadBack() {
        val bytes = ByteArrayOutputStream()
        PackWriter.write("tr", TinyPack.entries.asSequence(), bytes, names = someNames)
        val read = PackReader.read(ByteArrayInputStream(bytes.toByteArray()))
        assertEquals(someNames.encode(), read.names.encode())
        assertEquals(TinyPack.entries, read.entries)
        val loaded = LanguagePack.load(ByteArrayInputStream(bytes.toByteArray()))
        assertEquals('\'', loaded.names.mark)
        assertEquals("Ankara", loaded.names.find("ankara")?.spelling)
        assertTrue(loaded.names.find("can")!!.onlyTypedMark)
    }

    @Test
    fun aPackWithoutNamesHasNoNameLines() {
        val bytes = ByteArrayOutputStream()
        PackWriter.write("tr", TinyPack.entries.asSequence(), bytes, names = Names.NONE)
        val text = java.util.zip.GZIPInputStream(ByteArrayInputStream(bytes.toByteArray())).bufferedReader(Charsets.UTF_8).readText()
        assertTrue(text.lines().none { it.startsWith("#name") })
        assertEquals(0, PackReader.read(ByteArrayInputStream(bytes.toByteArray())).names.size)
    }
}
