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
    fun aSpaceNextToAMarkIsALineOfItsOwn() { // since 0.10.0 (design 7.15)
        val withSpace = madeUp + """{"e":"space","t":999000,"what":"written"}"""
        assertEquals("written", read(withSpace).last().lines.last().text("what"))
        val broken = madeUp + """{"e":"space","t":999000}"""
        assertEquals(broken.size, assertFailsWith<RecordingFormatException> { read(broken) }.lineNumber)
    }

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

    @Test
    fun aRecordingOf09SaysWhatItsKeyboardLacksAndWhichFixIsARestore() {
        val session = read(MadeUpReplay.lines09).single()
        assertEquals("0.9.0-recording", session.version)
        val keyboard = session.lines.single { it.kind == "keyboard" }
        assertEquals("c:ç g:ğ i:ı o:ö s:ş u:ü", keyboard.text("lacks"))
        assertTrue(keyboard.flag("ownLanguage"))
        val engine = session.lines.filter { it.kind == "engine" }
        assertTrue(engine.all { it.has("restore") })
        assertEquals(listOf("gun", "yaptim", "yapacagim"), engine.filter { it.flag("restore") }.map { it.text("typed") })
        // an older recording has neither field, and is read as before
        assertTrue(read(MadeUpReplay.lines08).single().lines.none { it.has("lacks") || it.has("restore") })
    }

    @Test
    fun aRecordingOf011SaysWhichFixIsANameAndWhatWasAskedAboutASmallWord() {
        val session = read(MadeUpReplay.lines11).single()
        assertEquals("0.11.0-recording", session.version)
        val engine = session.lines.filter { it.kind == "engine" }
        assertTrue(engine.all { it.has("name") })
        assertEquals(listOf("ankaraya", "ankara", "ahmetler", "ankara'ya", "istanbulda"), engine.filter { it.flag("name") }.map { it.text("typed") })
        val small = engine.flatMap { it.list("asked") }.filter { "small" in it }.map { it.getValue("w").toString() to it.getValue("small").toString() }
        assertEquals(listOf("\"ankara\"" to "false", "\"ahmet\"" to "false", "\"bill\"" to "true", "\"istanbul\"" to "false"), small)
        // an older recording has neither, and is read as before
        for (older in listOf(MadeUpReplay.lines09, MadeUpReplay.lines08, madeUp)) {
            val lines = read(older).flatMap { it.lines }.filter { it.kind == "engine" }
            assertTrue(lines.none { it.has("name") })
            assertTrue(lines.none { line -> line.has("asked") && line.list("asked").any { "small" in it } })
        }
    }

    @Test
    fun aQuestionThatIsNeitherKindIsRefusedWithItsLine() {
        val at = MadeUpReplay.lines11.indexOfFirst { """{"w":"bill","small":true}""" in it }
        for (broken in listOf("""{"w":"bill"}""", """{"small":true}""", """{"w":"bill","small":true,"other":true}""")) {
            val lines = MadeUpReplay.lines11.map { it.replace("""{"w":"bill","small":true}""", broken) }
            assertEquals(at + 1, assertFailsWith<RecordingFormatException> { read(lines) }.lineNumber, broken)
        }
    }

    @Test
    fun anAskedCountIsRead() {
        val session = read(MadeUpReplay.lines12).single()
        assertEquals("0.12.0-recording", session.version)
        val counts = session.lines.filter { it.kind == "engine" }.flatMap { it.list("asked") }.filter { "count" in it }
            .map { it.getValue("w").toString() to it.getValue("count").toString() }
        assertEquals(setOf("\"cat\"" to "150", "\"car\"" to "150"), counts.toSet())
        // an older recording asks no such thing, and is read as before
        for (older in listOf(MadeUpReplay.lines11, MadeUpReplay.lines09, MadeUpReplay.lines08)) {
            assertTrue(read(older).flatMap { it.lines }.none { line -> line.kind == "engine" && line.has("asked") && line.list("asked").any { "count" in it } })
        }
    }

    @Test
    fun anAskedEntryWithTwoAnswersIsRefused() {
        val entry = """{"w":"cat","count":150}"""
        val at = MadeUpReplay.lines12.indexOfFirst { entry in it }
        for (broken in listOf("""{"w":"cat","count":150,"other":true}""", """{"w":"cat","count":150,"small":true}""", """{"count":150}""", """{"w":"cat","count":"many"}""")) {
            val lines = MadeUpReplay.lines12.map { it.replace(entry, broken) }
            assertEquals(at + 1, assertFailsWith<RecordingFormatException> { read(lines) }.lineNumber, broken)
        }
    }

    @Test
    fun theSuggestionTheRuleLookedAtIsRead() {
        // since 0.14.0 an engine line names the first suggestion the rule for letters that are no word looked at
        val session = read(MadeUpReplay.lines14).single()
        assertEquals("0.14.0-recording", session.version)
        val engine = session.lines.filter { it.kind == "engine" }
        assertTrue(engine.all { it.has("suggestion") })
        val looked = engine.filter { it.text("typed") == "wjst" }.map { it.json.getValue("suggestion").toString() }
        assertEquals(2, looked.size)
        assertTrue(looked[0].startsWith("""{"w":"what","support":0.14""") && looked[0].endsWith(""","count":190,"writes":true}"""), looked[0])
        assertTrue(looked[1].startsWith("""{"w":"what","support":""") && looked[1].endsWith(""","count":190,"writes":false}"""), looked[1])
        assertEquals("null", engine.first { it.text("typed") == "today" }.json.getValue("suggestion").toString())
        // an older file has no such field, and is read as before
        for (older in listOf(MadeUpReplay.lines12, MadeUpReplay.lines11, MadeUpReplay.lines09, MadeUpReplay.lines08)) {
            assertTrue(read(older).flatMap { it.lines }.none { it.kind == "engine" && it.has("suggestion") })
        }
    }

    @Test
    fun aSuggestionWithoutItsWordOrItsNumbersIsRefused() {
        val entry = Regex(""""suggestion":\{"w":"together","support":[0-9.E-]+,"count":150,"writes":true}""")
        val at = MadeUpReplay.lines14.indexOfFirst { entry.containsMatchIn(it) }
        assertTrue(at > 0)
        for (broken in listOf(
            """"suggestion":"together"""", """"suggestion":{"support":0.25,"count":150,"writes":true}""",
            """"suggestion":{"w":"together","support":"strong","count":150,"writes":true}""",
            """"suggestion":{"w":"together","support":0.25,"count":"many","writes":true}""",
            """"suggestion":{"w":"together","support":0.25,"count":150}""", """"suggestion":{"w":"together","support":0.25,"count":150,"writes":"yes"}""",
        )) {
            val lines = MadeUpReplay.lines14.map { entry.replace(it, Regex.escapeReplacement(broken)) }
            assertEquals(at + 1, assertFailsWith<RecordingFormatException> { read(lines) }.lineNumber, broken)
        }
    }

    @Test
    fun aBarLineWithoutShownIsStillRead() {
        // since 0.12.0 a bar line says which of its words the strip shows, and the session where the typed word stands
        val session = read(MadeUpReplay.lines12).single()
        assertTrue(session.lines.filter { it.kind == "bar" }.all { it.has("shown") })
        assertTrue("typedWordShown" in session.lines.first().json.getValue("settings").toString())
        // an older file has neither
        val older = read(MadeUpReplay.lines11).single()
        assertTrue(older.lines.filter { it.kind == "bar" }.none { it.has("shown") })
        assertEquals(MadeUpReplay.lines11.size, older.lines.size)
    }

    @Test
    fun lettersAKeyboardCannotLackAreRefusedWithTheirLine() {
        val broken = MadeUpReplay.lines09.map { it.replace(""""lacks":"c:ç g:ğ i:ı o:ö s:ş u:ü"""", """"lacks":"c"""") }
        assertEquals(2, assertFailsWith<RecordingFormatException> { read(broken) }.lineNumber)
    }

    @Test
    fun aRecordingOf017IsRead() { // since 0.17.0 (design 7.23): how the session started, the box's imeOptions, dots, and the end by idling
        val session = read(MadeUpReplay.lines17).single()
        assertEquals("0.17.0-recording", session.version)
        assertEquals("auto", session.lines.first { it.kind == "session" }.text("start"))
        assertTrue(session.lines.first { it.kind == "field" }.has("imeOptions"))
        assertEquals("end", session.lines.last().kind)
        assertEquals("idle", session.lines.last().text("why"))
        // text that was not typed is dots, and such lines are read like any other
        assertTrue(session.lines.first { it.kind == "cursor" }.text("before").all { it == '•' })
        assertEquals("•", session.lines.first { it.kind == "backspace" }.text("deleted"))
    }

    @Test
    fun aRecordingWithoutStartIsStillRead() { // every recording before 0.17.0
        val older = read(MadeUpReplay.lines08).single()
        assertFalse(older.lines.first { it.kind == "session" }.has("start"))
        assertFalse(older.lines.first { it.kind == "field" }.has("imeOptions"))
    }
}
