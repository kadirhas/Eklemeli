package suffixchain.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A recording as sessions of lines, read from the made-up recording of the replay bench. */
class RecordingFileTest {
    private val madeUp = MadeUpReplay.lines
    private val sessions = RecordingFile.read(madeUp.asSequence())

    private fun read(lines: List<String>) = RecordingFile.read(lines.asSequence())

    @Test
    fun anOlderRecordingAndASessionWithoutAnEndAreRead() {
        assertEquals(2, sessions.size)
        assertTrue(sessions[0].autoCorrection)
        // the first session is written as 0.7.0 did: no number on its keyboard, no count on its bars
        assertTrue(sessions[0].lines.filter { it.kind == "keyboard" }.none { it.has("n") })
        assertTrue(sessions[0].lines.filter { it.kind == "bar" }.none { it.has("of") })
        assertEquals("end", sessions[0].lines.last().kind)
        assertTrue(sessions[1].lines.none { it.kind == "end" })
        assertTrue(sessions[1].lines.any { it.kind == "keyboard" && !it.has("keys") })
    }

    @Test
    fun aBrokenLineIsRefusedWithItsNumber() = assertEquals(3, assertFailsWith<RecordingFormatException> { read(madeUp.take(2) + "{") }.lineNumber)

    @Test
    fun aLineGivesItsFields() {
        val key = sessions[0].lines.first { it.kind == "key" }
        assertEquals("y", key.text("out"))
        assertEquals(495, key.number("x"))
        assertFalse(key.flag("popup"))
        assertEquals(120, key.t)
        assertEquals(null, sessions[0].lines.first { it.kind == "engine" }.textOrNull("fix"))
    }

    @Test
    fun theSettingOfTheSessionIsRead() {
        val off = madeUp.toMutableList().also { it[0] = it[0].replace(""""autoCorrection":true""", """"autoCorrection":false""") }
        assertFalse(read(off)[0].autoCorrection)
    }

    @Test
    fun aSessionSaysItsVersion() {
        assertEquals(listOf("0.7.0-recording", "0.7.1-recording"), sessions.map { it.version })
        assertEquals(listOf("0.8.0-recording"), read(MadeUpReplay.lines08).map { it.version })
    }
}
