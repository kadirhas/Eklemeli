package suffixchain.cli

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The arguments of the `replay` command, and the word lists it takes for a recording. */
class ReplayArgsTest {
    @Test
    fun readsOptionsBeforeAndBetweenTheFiles() {
        val args = ReplayArgs.parse(listOf("tr.pack", "--half", "1", "a.txt", "--cases", "--dicts", "lists", "b.txt"))
        assertEquals(File("tr.pack"), args.pack)
        assertEquals(listOf(File("a.txt"), File("b.txt")), args.files)
        assertEquals(1, args.half)
        assertTrue(args.sheet)
        assertEquals(File("lists"), args.dicts)
    }

    @Test
    fun withoutOptionsEverySessionCountsAndNoListIsRead() {
        val args = ReplayArgs.parse(listOf("tr.pack", "a.txt"))
        assertNull(args.half)
        assertNull(args.dicts)
        assertTrue(!args.sheet)
    }

    @Test
    fun refusesWhatItDoesNotKnow() {
        for (wrong in listOf(listOf("tr.pack"), listOf("tr.pack", "--half", "2", "a.txt"), listOf("tr.pack", "--half"), listOf("tr.pack", "--loud", "a.txt"))) {
            assertFailsWith<IllegalArgumentException>(wrong.toString()) { ReplayArgs.parse(wrong) }
        }
    }

    @Test
    fun theOtherLanguagesOfARecording() = assertEquals(listOf("en", "sv"), ReplayArgs.otherLanguages(MadeUpReplay.sessions(), "tr"))

    @Test
    fun theListOfALanguageByItsTagOrItsLanguageAlone() {
        val folder = Files.createTempDirectory("lists").toFile()
        try {
            File(folder, "main_en-US.dict").writeText("")
            File(folder, "main_sv.dict").writeText("")
            assertEquals("main_en-US.dict", ReplayArgs.dictionary(folder, "en-US")?.name)
            assertEquals("main_sv.dict", ReplayArgs.dictionary(folder, "sv-SE")?.name)
            assertNull(ReplayArgs.dictionary(folder, "de"))
        } finally {
            folder.deleteRecursively()
        }
    }

    @Test
    fun namesIsAnOption() {
        assertEquals(true, ReplayArgs.parse(listOf("tr.pack", "--names", "a.txt")).names)
        assertEquals(true, ReplayArgs.parse(listOf("tr.pack", "a.txt", "--names")).names)
        assertEquals(false, ReplayArgs.parse(listOf("tr.pack", "a.txt")).names)
        assertEquals(true, "[--names]" in ReplayArgs.USAGE)
    }
}
