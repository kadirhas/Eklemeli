package suffixchain.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The reader of a recording (design 7.12). The made-up recording is the same file the
 * keyboard's own test writes its lines against, so the phone and the PC agree on the format.
 */
class RecordingReaderTest {
    private val madeUp: List<String> =
        javaClass.getResource("/made-up-recording.txt")!!.readText(Charsets.UTF_8).lines().filter { it.isNotEmpty() }

    private fun read(lines: List<String>) = RecordingReader.read(lines.asSequence())

    private fun numbers(session: SessionSummary) = listOf(
        session.keys, session.words, session.fixesWritten, session.fixesTakenBack, session.slotsTapped, session.autoSpacesDeleted,
    )

    @Test
    fun `the made-up recording`() {
        assertEquals(22, madeUp.size) // with the line for a space next to a mark (0.10.0)
        val session = read(madeUp).single()
        assertEquals("2026-01-05T20:15:00", session.at)
        assertEquals("com.example.chat", session.app)
        assertEquals(0.2, session.minutes, 1e-9)
        assertEquals(3, session.keys)
        assertEquals(2, session.words)
        assertEquals(1, session.fixesWritten)
        assertEquals(1, session.fixesTakenBack)
        assertEquals(1, session.slotsTapped)
        assertEquals(1, session.autoSpacesDeleted)
        assertEquals(34, session.slowestBarMs)
        assertEquals("time", session.ended)
    }

    @Test
    fun `a session without an end line is accepted`() {
        val session = read(madeUp.dropLast(1)).single()
        assertNull(session.ended)
        assertEquals(0.15, session.minutes, 1e-9)
        assertEquals(listOf(3, 2, 1, 1, 1, 1), numbers(session))
        assertEquals(34, session.slowestBarMs)
    }

    @Test
    fun `two sessions in one file are two summaries`() {
        val sessions = read(madeUp + madeUp)
        assertEquals(2, sessions.size)
        assertEquals(numbers(sessions[0]), numbers(sessions[1]))
        assertEquals(listOf("time", "time"), sessions.map { it.ended })
    }

    @Test
    fun `an unknown kind is refused with its line number`() {
        val lines = madeUp.toMutableList().also { it[3] = """{"e":"nope","t":1}""" }
        assertEquals(4, assertFailsWith<RecordingFormatException> { read(lines) }.lineNumber)
    }

    @Test
    fun `a line with a missing field is refused`() {
        val index = madeUp.indexOfFirst { it.startsWith("""{"e":"word"""") }
        val lines = madeUp.toMutableList().also { it[index] = it[index].replace(""","by":"engine"""", "") }
        assertTrue("\"by\"" !in lines[index])
        val refused = assertFailsWith<RecordingFormatException> { read(lines) }
        assertEquals(index + 1, refused.lineNumber)
        assertTrue("by" in refused.message!!, refused.message)
    }

    @Test
    fun `a keyboard that comes back is a short line with the number of its first line`() {
        val index = madeUp.indexOfFirst { it.startsWith("""{"e":"key"""") }
        val again = """{"e":"keyboard","t":899,"id":"letters","width":1080,"height":760,"n":1}"""
        val lines = madeUp.toMutableList().also { it.add(index, again) }
        assertEquals(read(madeUp).map(::numbers), read(lines).map(::numbers))
    }

    @Test
    fun `a short keyboard line whose number was not written in full in its session is refused`() {
        val index = madeUp.indexOfFirst { it.startsWith("""{"e":"key"""") }
        val unknown = """{"e":"keyboard","t":899,"id":"letters","width":1080,"height":760,"n":2}"""
        val refused = assertFailsWith<RecordingFormatException> { read(madeUp.toMutableList().also { it.add(index, unknown) }) }
        assertEquals(index + 1, refused.lineNumber)

        // the number belongs to the session: a second session has to write the keyboard in full again
        val known = """{"e":"keyboard","t":0,"id":"letters","width":1080,"height":760,"n":1}"""
        val second = listOf(madeUp.first(), known)
        assertEquals(madeUp.size + 2, assertFailsWith<RecordingFormatException> { read(madeUp + second) }.lineNumber)

        val neither = """{"e":"keyboard","t":899,"id":"letters","width":1080,"height":760}"""
        assertEquals(index + 1, assertFailsWith<RecordingFormatException> { read(madeUp.toMutableList().also { it.add(index, neither) }) }.lineNumber)
    }

    @Test
    fun `a recording of version 0_7_0 is still read`() {
        // 0.7.0 wrote every keyboard in full without a number, and bar lines without the count of all words
        val old = madeUp.map { it.replace(""""n":1,""", "").replace(Regex(""""of":\d+,"""), "") }
        assertTrue(old.none { "\"n\"" in it || "\"of\"" in it })
        assertEquals(read(madeUp).map(::numbers), read(old).map(::numbers))
    }

    @Test
    fun `a line without its time is refused`() {
        val lines = madeUp.toMutableList().also { it[4] = it[4].replace(""","t":1100""", "") }
        assertEquals(5, assertFailsWith<RecordingFormatException> { read(lines) }.lineNumber)
    }

    @Test
    fun `a line that is not a JSON object is refused`() {
        for (broken in listOf("not json", "[1,2]", """{"e":"key","t":5""", "")) {
            val lines = madeUp.toMutableList().also { it[6] = broken }
            assertEquals(7, assertFailsWith<RecordingFormatException>(broken) { read(lines) }.lineNumber, broken)
        }
    }

    @Test
    fun `a file that does not begin with a session is refused`() {
        assertEquals(1, assertFailsWith<RecordingFormatException> { read(madeUp.drop(1)) }.lineNumber)
    }

    @Test
    fun `an empty file gives no sessions`() {
        assertTrue(read(emptyList()).isEmpty())
    }

    @Test
    fun `a key without a touch point and an engine line without a fix are accepted`() {
        // both are in the made-up recording: x and y are absent, fix is null but there
        assertTrue(madeUp.any { "\"popup\":true" in it && "\"x\"" !in it })
        assertTrue(madeUp.any { "\"fix\":null" in it })
        read(madeUp)
        val index = madeUp.indexOfFirst { "\"fix\":null" in it }
        val lines = madeUp.toMutableList().also { it[index] = it[index].replace(""""fix":null,""", "") }
        assertEquals(index + 1, assertFailsWith<RecordingFormatException> { read(lines) }.lineNumber)
    }

    @Test
    fun `the printed summary names every number`() {
        val out = StringBuilder()
        RecordingReader.print(read(madeUp), out)
        val text = out.toString()
        for (part in listOf(
            "2026-01-05T20:15:00", "com.example.chat", "0.2 minutes", "keys: 3", "words written: 2", "fixes written by the engine: 1",
            "fixes taken back: 1", "slots tapped: 1", "automatic spaces deleted: 1", "slowest bar: 34 ms", "ended: time",
        )) assertTrue(part in text, "$part missing in:\n$text")

        val open = StringBuilder()
        RecordingReader.print(read(madeUp.dropLast(1)), open)
        assertTrue("ended: no end line" in open.toString(), open.toString())
        val none = StringBuilder()
        RecordingReader.print(emptyList(), none)
        assertTrue("no sessions" in none.toString(), none.toString())
    }

    @Test
    fun `a word the rule of the first suggestion wrote is a fix written`() {
        // two words written by the rule, one of them taken back: a fix taken back was a fix written
        val session = read(MadeUpReplay.lines14).single()
        assertEquals(6, session.words)
        assertEquals(2, session.fixesWritten)
        assertEquals(1, session.fixesTakenBack)
    }

    @Test
    fun `a recording of 0_8_0 is summed up like an older one`() {
        val session = read(MadeUpReplay.lines08).single()
        assertEquals(5, session.words)
        assertEquals(2, session.fixesWritten)
        assertEquals("time", session.ended)
    }

    @Test
    fun `a session ended by idle says so`() { // since 0.17.0 (design 7.23)
        val session = read(MadeUpReplay.lines17).single()
        assertEquals("idle", session.ended)
        assertEquals(1, session.words)
        val out = StringBuilder()
        RecordingReader.print(read(MadeUpReplay.lines17), out)
        assertTrue("ended: idle" in out.toString(), out.toString())
    }
}
