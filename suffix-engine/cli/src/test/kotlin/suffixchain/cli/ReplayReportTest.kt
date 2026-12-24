package suffixchain.cli

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import suffixchain.engine.EngineOptions
import suffixchain.engine.FixRule
import suffixchain.engine.LanguagePack
import suffixchain.engine.PackEntry
import suffixchain.engine.StemPack
import suffixchain.engine.SuffixEngine
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The report of the replay bench on the made-up recording. */
class ReplayReportTest {
    private val replay = Replay(StemPack.engine(), MadeUpReplay.sessions(), MadeUpReplay.tr, TurkishQ.partners)

    private fun assertHas(text: String, vararg parts: String) = parts.forEach { assertTrue(it in text, "\"$it\" missing in:\n$text") }

    @Test
    fun whatWasReadNamesItsNumbers() = assertHas(
        ReplayReport.read(replay),
        "2 sessions", "23 words ended by a separator", "whole words: 19", "rebuilt words: 1", "taps on a longer form: 1",
        "not typed key by key: 4", "changed afterwards into something unclear: 1", "digits before a first letter: 1",
    )

    @Test
    fun theProofGivesBothShares() {
        val text = ReplayReport.proof(replay.proof())
        assertHas(text, "of ${replay.cases.asked.size} engine lines", "lines where the file or the bench names a fix: 4, of which 4 agree (100.0%)")
        assertHas(text, "whole words that ended at a separator", "the bench writes what the phone wrote for ${replay.proof().wordsAgree} (100.0%)")
        assertTrue(Replay.UNEXPLAINED !in text, text)
    }

    // ---- the whole report --------------------------------------------------------------------------

    private val today = Setting("today", { FixRule.TAPS })
    private val sameAgain = Setting("same again", { FixRule.TAPS })
    private val noFloor = FixRule.TAPS.let { Setting("no floor", { _ -> FixRule(it.margin, 0.0, it.twoWrongFrom, it.threeWrongFrom, it.startSupport, it.tail, it.ownSupport) }) }
    private val settings = listOf(today, sameAgain, noFloor)
    private val report by lazy { ReplayReport.of(replay, settings) }

    /** With a word list the rebuilt word can be decided: it asks about strings that never were typed letters. */
    private val withList = Replay(StemPack.engine(), MadeUpReplay.sessions(), MadeUpReplay.tr, TurkishQ.partners, DictWords.asker(listOf(setOf("branch"))))
    private val reportWithList by lazy { ReplayReport.of(withList, settings) }
    private val reportWithSheet by lazy { ReplayReport.of(withList, settings, sheet = true) }

    /** The rows of the table under the first line that starts with [title], each as its cells. */
    private fun rows(text: String, title: String): List<List<String>> {
        val lines = text.lines().map { it.trim() }
        val start = lines.indexOfFirst { it.startsWith(title) }
        assertTrue(start >= 0, "no \"$title\" in:\n$text")
        return lines.drop(start + 1).dropWhile { !it.startsWith("|") }.takeWhile { it.startsWith("|") }
            .map { line -> line.trim('|').split('|').map { it.trim() } }
            .filter { cells -> cells.any { cell -> cell.any { it != '-' } } } // the line under the head
    }

    private fun cell(text: String, title: String, row: String, column: String): String {
        val table = rows(text, title)
        val at = table.first().indexOf(column)
        assertTrue(at >= 0, "no column \"$column\" under \"$title\": ${table.first()}")
        return table.firstOrNull { it[0] == row }?.get(at) ?: error("no row \"$row\" under \"$title\" in:\n$text")
    }

    /** Every string of the made-up recording that is typed text and long enough not to be part of an English word of the report by chance. */
    private val wordsOfTheMadeUpRecording: Set<String> by lazy {
        val found = HashSet<String>()
        fun walk(value: JsonElement) {
            when (value) {
                is JsonPrimitive -> if (value.isString) found.add(value.content)
                is JsonArray -> value.forEach(::walk)
                is JsonObject -> value["w"]?.let(::walk) // a word of the bar; its other fields are categories
            }
        }
        for (line in MadeUpReplay.lines) {
            val json = Json.parseToJsonElement(line) as JsonObject
            if ((json["e"] as JsonPrimitive).content in setOf("session", "keyboard")) continue
            for (field in listOf("typed", "written", "w", "words", "fix", "fixes", "before", "after")) json[field]?.let(::walk)
        }
        found.filter { it.length >= 4 }.toSet()
    }

    @Test
    fun everyBlockNamesItsDenominator() {
        assertTrue("yapacak" in wordsOfTheMadeUpRecording && "yapı5or" in wordsOfTheMadeUpRecording)
        assertHas(
            report, "of 2 sessions", "known misses", "What was read", "The proof", "Known misses, whole words: ",
            "Known misses, rebuilt words: ", "Rules, in all", "Rules, NEIGHBOUR", "Time per answer, of 21 answers",
        )
        assertTrue("one per line" !in report, report)
    }

    @Test
    fun theReportHoldsNoWordOfTheRecording() {
        assertHas(reportWithSheet, "Known misses, one per line")
        assertEquals(emptyList(), wordsOfTheMadeUpRecording.filter { it in reportWithSheet })
    }

    @Test
    fun aSettingThatFixesNothingIsOff() {
        assertTrue("| today " in report && "off" in report)
        assertEquals("off", cell(report, "Rules, in all", "same again", "verdict"))
        assertEquals("0+0", cell(report, "Rules, in all", "same again", "newly right"))
        assertEquals("-", cell(report, "Rules, in all", "today", "verdict"))
    }

    @Test
    fun aHalfCountsOnlyItsSessions() {
        val half = ReplayReport.of(replay, settings, half = 1)
        assertHas(half, "of 1 sessions")
        assertTrue("of 2 sessions" !in half, half)
        val other = ReplayReport.of(replay, settings, half = 0)
        fun answers(text: String) = Regex("Time per answer, of (\\d+) answers").find(text)!!.groupValues[1].toInt()
        assertEquals(21, answers(half) + answers(other))
    }

    @Test
    fun knownMissesByKindAndWhatHeldThem() {
        // the digit in "yapı5or", and "gömderdim" rebuilt
        assertEquals("1", cell(report, "Known misses, whole words", "DIGIT", "known misses"))
        assertEquals("1", cell(report, "Known misses, whole words", "DIGIT", "NO_CANDIDATE"))
        // "geldin" and "yaptın" are words
        assertEquals("2", cell(report, "Known misses, whole words", "NEIGHBOUR", "IN_DICTIONARY"))
        assertEquals("4", cell(report, "Known misses, whole words", "in all", "known misses"))
        assertHas(report, "Known misses, rebuilt words: 0 of the 1 rebuilt words (1 of them cannot be decided)")
        assertEquals("1", cell(reportWithList, "Known misses, rebuilt words", "NEIGHBOUR", "FLOOR"))
    }

    @Test
    fun aRuleIsCountedNextToTodays() {
        // "yaoacak" is fixed under every rule; without a floor the engine also names "gönderdim" for the rebuilt word
        assertTrue(cell(report, "Rules, in all", "today", "right").toInt() >= 1)
        assertEquals(cell(report, "Rules, in all", "today", "right"), cell(report, "Rules, in all", "no floor", "right"))
        assertEquals("0", cell(reportWithList, "Rules, in all", "today", "rebuilt: meant"))
        assertEquals("1", cell(reportWithList, "Rules, in all", "no floor", "rebuilt: meant"))
        assertEquals("0+1", cell(reportWithList, "Rules, in all", "no floor", "newly right"))
        assertEquals("0+1", cell(reportWithList, "Rules, NEIGHBOUR", "no floor", "newly right"))
        assertEquals("0+0", cell(reportWithList, "Rules, DIGIT", "no floor", "newly right"))
        // one more fix is far from five
        assertEquals("off", cell(reportWithList, "Rules, in all", "no floor", "verdict"))
        assertEquals("0", cell(reportWithList, "Rules, in all", "today", "undecidable"))
        assertHas(reportWithList, "the answer for 2 of these 21 cases rests on a word list", "give the file's answer for 46 of those 46 strings (100.0%)")
    }

    @Test
    fun whatCannotBeDecidedIsLeftOutAndCounted() {
        // "branchte" and the rebuilt word ask about strings the file never answered
        assertEquals("2 (OTHER_LANGUAGE 2)", cell(report, "Rules, in all", "today", "undecidable"))
        assertEquals("1 (OTHER_LANGUAGE 1)", cell(report, "Rules, NEIGHBOUR", "no floor", "undecidable"))
        assertEquals("0", cell(report, "Rules, in all", "no floor", "rebuilt: meant"))
        // a word typed right is of no kind
        assertTrue("Rules, other" !in report, report)
        // the fix the owner took back twice, and the one of the keyboard's own corrector that stayed
        assertEquals("2", cell(report, "Rules, in all", "today", "changed"))
    }

    @Test
    fun theVerdictFollowsTheLine() {
        assertEquals("on", ReplayReport.verdict(fixed = 5, broken = 1))
        assertEquals("on", ReplayReport.verdict(fixed = 6, broken = 2))
        assertEquals("near the line", ReplayReport.verdict(fixed = 4, broken = 0))
        assertEquals("near the line", ReplayReport.verdict(fixed = 5, broken = 2))
        assertEquals("off", ReplayReport.verdict(fixed = 3, broken = 0))
        assertEquals("off", ReplayReport.verdict(fixed = 6, broken = 4))
        assertEquals("off", ReplayReport.verdict(fixed = 0, broken = 0))
    }

    @Test
    fun theSheetHasOneLinePerKnownMiss() {
        val sheet = rows(reportWithSheet, "Known misses, one per line")
        val whole = Regex("Known misses, whole words: (\\d+)").find(reportWithSheet)!!.groupValues[1].toInt()
        val rebuilt = Regex("Known misses, rebuilt words: (\\d+)").find(reportWithSheet)!!.groupValues[1].toInt()
        assertEquals(4 to 1, whole to rebuilt)
        assertEquals(whole + rebuilt, sheet.size - 1)
        assertEquals(listOf("sort", "kind", "length", "change at", "tap offset", "typed is written", "meant is written", "held by today", "today", "same again", "no floor"), sheet.first())
        // "yapı5or": seven letters, the fifth is the digit
        val digit = sheet.single { it[1] == "DIGIT" }
        assertEquals(listOf("WHOLE", "DIGIT", "7", "5"), digit.take(4))
        // the digit was touched low on its own key
        assertTrue(Regex("-?0\\.\\d\\d,0\\.[3-5]\\d").matches(digit[4]), digit[4])
        assertEquals(listOf("NO_CANDIDATE", "left", "left", "left"), digit.drop(7))
        val rebuiltLine = sheet.single { it[0] == "REBUILT" }
        assertEquals(listOf("FLOOR", "nothing", "nothing", "meant"), rebuiltLine.drop(7))
    }

    // ---- a typo that is a word itself --------------------------------------------------------------

    /** The small pack with a word of the made-up recording and the much commoner word one key away from it. */
    private val withBothWords = Replay(
        SuffixEngine(
            LanguagePack.of(
                "tr", StemPack.entries + PackEntry("geldim", emptyList(), "geldim", 2000) + PackEntry("geldin", emptyList(), "geldin", 100), StemPack.rule,
            ),
            EngineOptions(slots = 6),
        ),
        MadeUpReplay.sessions(), MadeUpReplay.tr, TurkishQ.partners,
    )

    /** Every key of the made-up recording is touched in its middle; for a finger that aims left of the middle such a touch speaks for the key to the right. */
    private fun aimingLeft(name: String, rule: FixRule) = Setting(name, { rule }, shiftAcross = -0.45)

    private val wordSettings = listOf(
        aimingLeft("today", FixRule.TAPS),
        aimingLeft("a word", FixRule.TAPS.copy(wordSupport = 0.25, wordTimes = 5.0)),
        aimingLeft("a word, strong tap", FixRule.TAPS.copy(wordSupport = 0.8, wordTimes = 5.0)),
    )
    private val wordReport by lazy { ReplayReport.of(withBothWords, wordSettings) }

    @Test
    fun aTypoThatIsAWordIsCountedAsRightOrAsOffered() {
        // "geldin" for "geldim"
        // a word as typed is never changed by the space: the meant word is offered on the bar
        assertEquals("0+0", cell(wordReport, "Rules, NEIGHBOUR", "a word", "newly right"))
        assertEquals("1", cell(wordReport, "Rules, NEIGHBOUR", "a word", "offered"))
        assertEquals("0+0", cell(wordReport, "Rules, NEIGHBOUR", "a word, strong tap", "newly right"))
        assertEquals("1", cell(wordReport, "Rules, NEIGHBOUR", "a word, strong tap", "offered"))
        assertEquals("0", cell(wordReport, "Rules, NEIGHBOUR", "today", "offered"))
        assertEquals("1", cell(wordReport, "Rules, in all", "a word, strong tap", "offered"))
        // no word typed right is offered another word
        assertEquals("0", cell(wordReport, "Rules, in all", "a word", "kept, offered a fix"))
        assertHas(wordReport, "offered: ")
    }

    // ---- digits by where they sit -------------------------------------------------------------------

    @Test
    fun digitsAreReportedByWhereTheySit() {
        // "yapı5or": the digit sits between letters
        assertEquals("1", cell(report, "Rules, DIGIT, between letters", "today", "left"))
        assertEquals(cell(report, "Rules, DIGIT", "today", "left"), cell(report, "Rules, DIGIT, between letters", "today", "left"))
        assertTrue("Rules, DIGIT, after the last letter" !in report, report)
        assertHas(report, "DIGIT, between letters")
    }

    // ---- a recording of 0.9.0, typed on a keyboard that lacks letters ------------------------------

    @Test
    fun restoresHaveARowOfTheirOwn() {
        val plain = MadeUpReplay.replay09()
        val text = ReplayReport.of(plain, listOf(Setting("of the session", { FixRule.KEYBOARD }, ofTheSession = true)))
        // "gun" and "yapacagim" were meant as the restored words; "gub" has a wrong key beside its plain letter
        assertHas(text, "Rules, RESTORE", "Rules, NEIGHBOUR")
        assertHas(ReplayReport.proof(plain.proof()), "of 7 engine lines", "(100.0%)")
        // a recording of a keyboard with every letter has no such row
        assertTrue(report.lines().none { "RESTORE" in it }, report)
    }

    // ---- a recording of 0.11.0, which reads names itself ---------------------------------------

    @Test
    fun namesHaveARowOfTheirOwnAndNoBlockOfWhatWouldChange() {
        val named = MadeUpReplay.replay11()
        val settings = listOf(Setting("of the session", { FixRule.KEYBOARD }, ofTheSession = true))
        val text = ReplayReport.of(named, settings, names = true)
        assertHas(text, "Rules, NAME", "Rules, NEIGHBOUR", "of 8 engine lines", "(100.0%)")
        // the session read names itself: nothing "would" be written differently
        assertTrue("With names" !in text, text)
        // a recording without a name written has no such row
        assertTrue(report.lines().none { "NAME" in it }, report)
        assertTrue(ReplayReport.of(MadeUpReplay.replay09(), settings).lines().none { "NAME" in it })
        // The same keys from an older keyboard are counted in the block, as before.
        val before = MadeUpReplay.replay11(MadeUpReplay.lines11As("0.10.1-recording"))
        val old = ReplayReport.of(before, settings, names = true)
        assertHas(old, "With names\n", "A typed mark ends a word for the reader")
        assertTrue(old.lines().none { "Rules, NAME" in it }, old)
        for (word in listOf("ankara", "Ankara", "istanbul", "ahmet")) assertTrue(word !in text && word !in old, "the report holds \"$word\"")
    }

    @Test
    fun aSessionThatReadNamesIsLeftOutOfWhatWouldChange() {
        val lines = MadeUpReplay.lines11As("0.10.1-recording") + MadeUpReplay.lines11
        val both = MadeUpReplay.replay11(lines)
        val alone = MadeUpReplay.replay11(MadeUpReplay.lines11As("0.10.1-recording"))
        val counted = both.withNames(both.cases.cases)
        val before = alone.withNames(alone.cases.cases)
        assertEquals(listOf(before.words, before.differently, before.capitalAlone, before.capitalAndMark), listOf(counted.words, counted.differently, counted.capitalAlone, counted.capitalAndMark))
        assertTrue(before.differently > 0)
        val text = ReplayReport.of(both, listOf(Setting("of the session", { FixRule.KEYBOARD }, ofTheSession = true)), names = true)
        assertHas(text, "With names\n", "sessions that read names themselves, left out here: 1 of 2")
    }

    // ---- a row is a change to the rule of the session's keyboard --------------------------------

    @Test
    fun aRowStartsFromTheRuleOfItsSession() {
        // The session of 0.11.0 wrote names. A row that changes nothing asks under that session's
        // rule, so it writes what today's row writes: no name is counted as broken.
        val named = MadeUpReplay.replay11()
        val text = ReplayReport.of(named, listOf(Setting("today", { it }, ofTheSession = true), Setting("same", { it })))
        assertEquals("0+0", cell(text, "Rules, in all", "same", "newly right"))
        assertEquals("0", cell(text, "Rules, in all", "same", "newly broken"))
        assertEquals("0", cell(text, "Rules, in all", "same", "bars disturbed"))
        for (column in listOf("right", "wrong", "left")) {
            assertEquals(cell(text, "Rules, in all", "today", column), cell(text, "Rules, in all", "same", column), column)
        }
    }

    // ---- words with a digit that the owner kept ------------------------------------------------

    // A session from before 0.8.0 has a rule without digits: the row for the other languages alone never asks the
    // pack there, and the keyboard of 0.12.0 asks it first. The row of both kinds is that keyboard's order.
    @Test
    fun theRowOfBothDigitKindsAsksAsTheKeyboardDoesOnAnySession() {
        val both = replaySettings.single { it.name == "digits of both kinds" }
        val otherAlone = replaySettings.single { it.name == "digits, other languages" }
        for (ofTheSession in listOf(FixRule.TAPS, FixRule.KEYBOARD, FixRule.KEYBOARD.withNames())) {
            assertEquals(ofTheSession.copy(digits = true, otherLanguageDigits = true), both.change(ofTheSession))
            assertEquals(ofTheSession.copy(otherLanguageDigits = true), otherAlone.change(ofTheSession))
        }
    }

    private val otherDigits = listOf(Setting("today", { it }, ofTheSession = true), Setting("digits, other languages", { it.withOtherLanguageDigits() }))

    @Test
    fun theReportCountsKeptDigitWordsThatARowChanges() {
        // "ab3" is a word of the list as it stands; "ca4", kept by its typist, reads as a word with its digit touched low
        val kept = MadeUpReplay.replayWithDigits(listOf("ab3", "ca4", "dolap"), low = setOf("ab3", "ca4"), list = mapOf("ab3" to 90, "abe" to 90, "cat" to 150))
        val text = ReplayReport.of(kept, otherDigits)
        assertHas(text, "Words with a digit the owner kept: 2, changed under \"digits, other languages\": 1")
        // touched in the middle of its key the digit stays, and so does the word
        val middle = MadeUpReplay.replayWithDigits(listOf("ab3", "ca4"), low = emptySet(), list = mapOf("ab3" to 90, "abe" to 90, "cat" to 150))
        assertHas(ReplayReport.of(middle, otherDigits), "Words with a digit the owner kept: 2, changed under \"digits, other languages\": 0")
        // a report without such a row has no such line, and no word of the recording is in the line
        assertTrue("Words with a digit" !in report, report)
        for (word in listOf("ab3", "ca4", "cat")) assertTrue(word !in text, "the report holds \"$word\"")
    }

    // ---- with names ------------------------------------------------------------------------------

    /** A session of 0.8.0 on the made-up keyboard in which [words] are typed, each tap in the middle of its key, and left as typed. */
    private fun typedRecording(vararg words: String): List<String> {
        val head = MadeUpReplay.lines08.take(3)
        val keys = kotlinx.serialization.json.Json.parseToJsonElement(head[1]).jsonObject.getValue("keys").jsonArray.map { it.jsonObject }
        fun number(key: kotlinx.serialization.json.JsonObject, name: String) = key.getValue(name).jsonPrimitive.content.toInt()
        val lines = ArrayList(head)
        var t = 100
        fun add(line: String) {
            lines.add(line.replace("TIME", (t++ * 40).toString()))
        }
        for (word in words) {
            for (letter in word) {
                val key = keys.first { it.getValue("l").jsonPrimitive.content == letter.toString() }
                val x = number(key, "x") + number(key, "w") / 2
                val y = number(key, "y") + number(key, "h") / 2
                add("""{"e":"key","t":TIME,"c":${letter.code},"out":"$letter","x":$x,"y":$y,"repeat":false,"popup":false}""")
            }
            add(
                """{"e":"engine","t":TIME,"typed":"$word","fix":null,"forStart":false,"fixes":[],"source":"NONE","inPackDicts":false,"inOtherLanguage":false,""" +
                    """"packSentence":true,"barSentence":true,"mayWrite":false,"stockCorrection":false,"continued":false,"offer":null,"changes":[],""" +
                    """"continuedPack":false,"continuedOther":false,"asked":[{"w":"$word","other":false}]}""",
            )
            add("""{"e":"bar","t":TIME,"words":[{"w":"$word","kind":"typed","own":false}],"of":1,"willWrite":-1,"stock":false,"ms":30}""")
            add("""{"e":"key","t":TIME,"c":32,"out":" ","x":495,"y":742,"repeat":false,"popup":false}""")
            add("""{"e":"word","t":TIME,"typed":"$word","written":"$word","by":"typed","sep":" "}""")
        }
        return lines
    }

    private fun namesReplay(vararg words: String) = Replay(
        suffixchain.engine.SuffixEngine(suffixchain.engine.NamePack.pack(), suffixchain.engine.EngineOptions(slots = 6)),
        RecordingFile.read(typedRecording(*words).asSequence()), MadeUpReplay.tr, TurkishQ.partners, { false }, { false },
    )

    @Test
    fun theNamesSectionCountsACapitalAndAMark() {
        val replay = namesReplay("ankaraya", "ankara", "masa")
        val counted = replay.withNames(replay.cases.cases)
        assertEquals(listOf(3, 2, 1, 1, 0), listOf(counted.words, counted.differently, counted.capitalAlone, counted.capitalAndMark, counted.otherwise))
        val switched = replay.withNames(replay.cases.cases) { it.copy(names = true, namesInTypos = true, typoBeforeName = true) }
        assertEquals(listOf(3, 2, 1, 1, 0), listOf(switched.words, switched.differently, switched.capitalAlone, switched.capitalAndMark, switched.otherwise))
        val text = ReplayReport.of(replay, listOf(Setting("today", { FixRule.TAPS }, ofTheSession = true)), names = true)
        assertHas(
            text, "With names\n", "3 words that ended at a separator", "2 would be written differently", "1 a capital alone", "1 a capital and the mark",
            "With names, also in the typo search, and a clear typo fix before a name\n", "A typed mark ends a word for the reader",
        )
        assertTrue("typed words held the mark" !in text, text)
        for (word in listOf("ankara", "Ankara", "masa")) assertTrue(word !in text, "the report holds \"$word\"")
    }

    @Test
    fun aWordOfAnotherLanguageIsNotWrittenAsAName() {
        val names = suffixchain.engine.SuffixEngine(suffixchain.engine.NamePack.pack(), suffixchain.engine.EngineOptions(slots = 6))
        val sessions = RecordingFile.read(typedRecording("billin", "ahmetin").asSequence())
        // "bill" is a word of English in small letters: the name is offered and the word stays.
        val replay = Replay(names, sessions, MadeUpReplay.tr, TurkishQ.partners, { false }, { it == "bill" })
        val counted = replay.withNames(replay.cases.cases)
        assertEquals(listOf(2, 1, 0, 1), listOf(counted.words, counted.differently, counted.capitalAlone, counted.capitalAndMark))
    }

    @Test
    fun withoutTheOptionTheReportIsUnchanged() {
        val settings = listOf(Setting("today", { FixRule.TAPS }, ofTheSession = true))
        fun untilTheTimes(text: String) = text.substringBefore("Time per answer")
        val plain = ReplayReport.of(replay, settings)
        assertTrue("With names" !in plain, plain)
        val with = ReplayReport.of(replay, settings, names = true)
        assertEquals(untilTheTimes(plain), untilTheTimes(with))
        assertTrue("With names" in with, with)
        // On a pack without names the rule with names writes what the rule of the session writes.
        assertHas(with, "0 would be written differently")
    }

    // ---- the first suggestion, counted against the rule of 0.13.1 (design 7.20) -------------------

    private val base = Replay.ruleOf("0.13.1")
    private val against = listOf(
        Setting("today", { it }, ofTheSession = true),
        Setting("as 0.13.1", { base }),
        Setting("first", { base.withFirstSuggestion() }, against = "as 0.13.1"),
        Setting("first, against today's", { base.withFirstSuggestion() }),
    )
    private val suggestionCounts = mapOf("what" to 190, "wash" to 120, "together" to 150, "into" to 170)
    private val whatFirst = listOf("what" to "heliboard", "wash" to "heliboard")

    @Test
    fun aRowIsCountedAgainstTheRowItNames() {
        // A session of 0.11: its keyboard left the digit slip, 0.12 fixes it. The other word is fixed by the new rule alone.
        val replay = MadeUpReplay.replayTyped(
            listOf(
                MadeUpReplay.TypedWord("toge4her", mapOf(4 to 't'), listOf("together" to "heliboard"), thenTapped = "together"),
                MadeUpReplay.TypedWord("wjst", mapOf(1 to 'h', 2 to 'a'), whatFirst, thenTapped = "what"),
            ),
            suggestionCounts, version = "0.11.0-recording",
        )
        val text = ReplayReport.of(replay, against)
        assertEquals("1+0", cell(text, "Rules, in all", "as 0.13.1", "newly right"))
        assertEquals("2+0", cell(text, "Rules, in all", "first, against today's", "newly right"))
        assertEquals("1+0", cell(text, "First suggestion, in all", "first", "newly right"))
        assertEquals("2", cell(text, "First suggestion, in all", "first", "right"))
        assertEquals("1", cell(text, "First suggestion, in all", "as 0.13.1", "right"))
        assertEquals("-", cell(text, "First suggestion, in all", "as 0.13.1", "newly right"))
        assertEquals("1+0", cell(text, "First suggestion, letters only", "first", "newly right"))
        assertEquals("0+0", cell(text, "First suggestion, with a digit", "first", "newly right"))
        assertEquals("1", cell(text, "First suggestion, with a digit", "first", "right"))
        // a row counted against another row stands in its own block only
        assertTrue(rows(text, "Rules, in all").none { it[0] == "first" }, text)
        assertHas(text, "The first suggestion, against \"as 0.13.1\", of 1 sessions")
        for (word in listOf("toge4her", "together", "wjst")) assertTrue(word !in text, "the report holds \"$word\"")
    }

    @Test
    fun theKeyboardsOwnCorrectionHasABlockOfItsOwn() {
        // the keyboard's own correction only wrote capitals; the owner took the space back and tapped the word that was meant
        val word = MadeUpReplay.TypedWord(
            "wjst", mapOf(1 to 'h', 2 to 'a'), listOf("WJST" to "heliboard", "what" to "heliboard", "wash" to "heliboard"), stock = true, thenTapped = "what",
        )
        val replay = MadeUpReplay.replayTyped(listOf(word), suggestionCounts)
        val before = Replay.ruleOf("0.19.0")
        val text = ReplayReport.of(
            replay,
            listOf(
                Setting("today", { it }, ofTheSession = true),
                Setting("as 0.19.0", { before }),
                Setting("respelling yields", { before.withStockRule() }, against = "as 0.19.0", block = Setting.OWN_CORRECTION),
            ),
        )
        assertHas(text, "The keyboard's own correction, against \"as 0.19.0\", of 1 sessions")
        assertEquals("1+0", cell(text, "Keyboard's own correction, in all", "respelling yields", "newly right"))
        assertEquals("0", cell(text, "Keyboard's own correction, in all", "as 0.19.0", "right"))
        assertTrue("The first suggestion, against" !in text, text)
        assertTrue("WJST" !in text && "wjst" !in text, "the report holds a word")
    }

    @Test
    fun theReportSaysFirstHowManyWordsAreUndecidableForTheRule() {
        val replay = MadeUpReplay.replayTyped(
            listOf(
                MadeUpReplay.TypedWord("wjst", mapOf(1 to 'h', 2 to 'a'), whatFirst),
                MadeUpReplay.TypedWord("qwzx", bar = listOf("qwzxle" to "continuation")),
                MadeUpReplay.TypedWord("wash", bar = listOf("washle" to "continuation"), listed = true), // a word: the rule could not act
            ),
            suggestionCounts,
        )
        val text = ReplayReport.of(replay, against)
        assertHas(text, "undecidable for want of a candidate: 1 of the 2 words the rule could act on")
        assertTrue(
            text.indexOf("undecidable for want of a candidate") < text.indexOf("First suggestion, in all"),
            "the undecidable share comes before any other number of the block",
        )
        assertEquals("1 (NO_CANDIDATE 1)", cell(text, "First suggestion, in all", "first", "undecidable"))
    }

    @Test
    fun theReportCountsTheKeptStringsARowChanges() {
        // every word was left as typed and kept: the first two are changed by the rule, the others are not
        val replay = MadeUpReplay.replayTyped(
            listOf(
                MadeUpReplay.TypedWord("wjst", mapOf(1 to 'h', 2 to 'a'), whatFirst),
                MadeUpReplay.TypedWord("toge4jer", mapOf(4 to 't', 5 to 'h'), listOf("together" to "heliboard")),
                MadeUpReplay.TypedWord("wjst", bar = whatFirst),
                MadeUpReplay.TypedWord("ab4c", bar = whatFirst),
                MadeUpReplay.TypedWord("wash", bar = whatFirst, listed = true),
            ),
            suggestionCounts,
        )
        val text = ReplayReport.of(replay, against)
        assertHas(
            text,
            "Strings that are no word and were kept: 4 (letters only 2, with a digit 2); changed under \"first\": 2 (letters only 1, with a digit 1)" +
                "; changed under \"as 0.13.1\" already: 0 (letters only 0, with a digit 0)",
        )
        assertEquals("2", cell(text, "First suggestion, in all", "first", "newly broken"))
        assertEquals("off", cell(text, "First suggestion, in all", "first", "verdict"))
    }

    @Test
    fun aKeptStringTheBaseChangesAlreadyIsNotTheRowsChange() {
        // A session of 0.11 whose keyboard left a digit slip that the owner kept: 0.12's rule changes it, the base does so too.
        val replay = MadeUpReplay.replayTyped(
            listOf(
                MadeUpReplay.TypedWord("toge4her", mapOf(4 to 't'), listOf("together" to "heliboard")),
                MadeUpReplay.TypedWord("wjst", mapOf(1 to 'h', 2 to 'a'), whatFirst),
            ),
            suggestionCounts, version = "0.11.0-recording",
        )
        val text = ReplayReport.of(replay, against)
        assertHas(
            text,
            "Strings that are no word and were kept: 2 (letters only 1, with a digit 1); changed under \"first\": 1 (letters only 1, with a digit 0)" +
                "; changed under \"as 0.13.1\" already: 1 (letters only 0, with a digit 1)",
        )
        assertEquals("1", cell(text, "First suggestion, in all", "first", "newly broken"))
    }

    @Test
    fun aHalfCountsOnlyItsSessionsInTheBlockOfTheFirstSuggestion() {
        val replay = MadeUpReplay.replayTyped(listOf(MadeUpReplay.TypedWord("wjst", mapOf(1 to 'h', 2 to 'a'), whatFirst, thenTapped = "what")), suggestionCounts)
        assertEquals("1+0", cell(ReplayReport.of(replay, against, half = 0), "First suggestion, in all", "first", "newly right"))
        assertEquals("0+0", cell(ReplayReport.of(replay, against, half = 1), "First suggestion, in all", "first", "newly right"))
    }

    @Test
    fun withoutSuchARowTheReportHasNoSuchBlock() = assertTrue("The first suggestion" !in report, report)

    @Test
    fun theRowsOfTheKeyboardsOwnCorrectionAreWholeRulesOn0190() {
        val before = Replay.ruleOf("0.19.0")
        val rows = replaySettings.filter { it.against == "as 0.19.0" }
        assertEquals(5, rows.size)
        assertTrue(rows.all { it.block == Setting.OWN_CORRECTION })
        for (ofTheSession in listOf(FixRule.TAPS, FixRule.KEYBOARD, Replay.ruleOf("0.14.0"))) {
            assertEquals(before, replaySettings.single { it.name == "as 0.19.0" }.change(ofTheSession))
            // the first row is the rule the keyboard gets
            assertEquals(Replay.ruleOf("0.20.0"), replaySettings.single { it.name == "respelling yields" }.change(ofTheSession))
        }
        assertTrue(replaySettings.single { it.name == "respelling yields, else typed" }.change(before).respellingDropped)
        assertTrue(replaySettings.single { it.name == "respelling yields, by sentence" }.change(before).respellingBySentence)
        val everyOne = replaySettings.single { it.name == "every own correction yields" }.change(before)
        assertTrue(everyOne.overStock && !everyOne.respellingYields)
        // every row keeps what it is counted against apart
        assertEquals(replaySettings.filter { it.against != null }.size, 16 + rows.size)
    }

    @Test
    fun theRowsOfTheFirstSuggestionAreWholeRulesOn0131() {
        val rows = replaySettings.filter { it.against == "as 0.13.1" }
        assertEquals(16, rows.size)
        assertTrue(rows.all { it.block == Setting.FIRST_SUGGESTION })
        val asBefore = replaySettings.single { it.name == "as 0.13.1" }
        for (ofTheSession in listOf(FixRule.TAPS, FixRule.KEYBOARD, Replay.ruleOf("0.14.0"))) {
            assertEquals(base, asBefore.change(ofTheSession))
            for (row in rows) assertTrue(row.change(ofTheSession).firstSuggestion, row.name)
            // the row at the rule's own floor is the rule the keyboard gets
            assertEquals(base.withFirstSuggestion(), replaySettings.single { it.name == "first suggestion, floor 0" }.change(ofTheSession))
        }
        for (floor in listOf(0, 20, 40, 60, 80, 100, 120, 140)) {
            assertEquals(floor.toDouble(), replaySettings.single { it.name == "first suggestion, floor $floor" }.change(base).suggestionFloor)
        }
        // every other row changes one thing of the rule and keeps its floor
        assertEquals(0.0, replaySettings.single { it.name == "first suggestion, point 1.05" }.change(base).suggestionFloor)
        assertEquals(10.0, replaySettings.single { it.name == "first suggestion, second 10 behind" }.change(base).suggestionAhead)
        assertEquals(2, replaySettings.single { it.name == "first suggestion, from 2 characters" }.change(base).suggestionShortest)
        assertTrue(replaySettings.single { it.name == "first suggestion, where the bar's language is the pack's" }.change(base).suggestionBarSentence)
        assertTrue(replaySettings.single { it.name == "first suggestion, in any sentence" }.change(base).suggestionAnySentence)
        assertTrue(replaySettings.single { it.name == "first suggestion, a continued word too" }.continuedToo)
        assertTrue(replaySettings.single { it.name == "first suggestion, also over words of another list" }.change(base).suggestionOverWords)
    }
}
