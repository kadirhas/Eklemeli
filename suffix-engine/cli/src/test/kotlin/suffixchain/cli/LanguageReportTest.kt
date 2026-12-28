package suffixchain.cli

import suffixchain.engine.PackScale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LanguageReportTest {
    /** Lines of a made-up recording, with every field the reader asks for. */
    private class Rec {
        val lines = ArrayList<String>()
        private var t = 0
        private fun add(kind: String, rest: String) { lines.add("""{"e":"$kind","t":${t++},$rest}""") }
        fun session(app: String) = add(
            "session",
            """"at":"2026-08-01T10:00:00","version":"0.15.0-recording","versionCode":26,"app":"$app","languages":["tr","en-US","sv"],"settings":{"autoCorrection":true}""",
        )
        fun field() = add("field", """"kind":"text","inputType":1,"before":"","after":""""")
        fun cursor() = add("cursor", """"from":3,"to":0,"selEnd":0,"before":"","after":""""")
        fun engine(pack: Boolean) = add(
            "engine",
            """"typed":"x","fix":null,"forStart":false,"fixes":[],"source":"PACK","inPackDicts":true,"inOtherLanguage":false,"packSentence":false,""" +
                """"barSentence":$pack,"mayWrite":false,"stockCorrection":false,"continued":false""",
        )
        /** A word typed and written; [pack]: what its engine line says of the bar's language, null for a word without one. */
        fun word(written: String, sep: String = " ", pack: Boolean? = null, typed: String = written, lang: String? = null) {
            if (pack != null) engine(pack)
            // since 0.16.0 a keyboard with several languages writes what it read the sentence as, and its numbers
            val reading = if (lang == null) "" else ""","lang":"$lang","numbers":"tr 1, en_US 1, sv 1""""
            add("word", """"typed":"$typed","written":"$written","by":"typed","sep":"$sep"$reading""")
        }
        fun backspace(deleted: String) = add("backspace", """"deleted":"$deleted","what":"letter","repeat":false""")
        fun sessions() = RecordingFile.read(lines.asSequence())
    }

    private fun words(build: Rec.() -> Unit, firstStay: Int = 0) = LanguageWords.of(Rec().apply(build).sessions(), firstStay)

    // ---- the words of a recording

    @Test
    fun everyWordLineIsGivenWithItsStayAndItsApp() {
        val all = words({
            session("one"); field(); word("geldim"); word("var")
            session("two"); field(); word("the")
        }, firstStay = 7)
        assertEquals(listOf("geldim", "var", "the"), all.map { it.written })
        assertEquals(listOf(7, 7, 8), all.map { it.stay })
        assertEquals(listOf("one", "one", "two"), all.map { it.app })
        assertTrue(all.all { it.kept })
    }

    @Test
    fun everyWordKnowsTheWordBeforeIt() {
        val all = words({
            session("one"); field(); word("jag"); word("ar", sep = ". "); word("det"); word("har", sep = ", "); word("du")
            cursor(); word("the")
        })
        assertEquals(listOf(suffixchain.engine.Sentences.START, "jag", suffixchain.engine.Sentences.START, "det", "har", null), all.map { it.before })
    }

    @Test
    fun aSentenceStartsInANewBoxBehindAMovedCursorAndBehindAMarkThatEndsOne() {
        val all = words({
            session("one"); field(); word("geldim"); word("var", sep = ". "); word("ben"); word("de", sep = ", "); word("var")
            cursor(); word("the"); word("meeting")
            field(); word("is")
        })
        assertEquals(listOf(true, false, true, false, false, true, false, true), all.map { it.startsSentence })
    }

    @Test
    fun aWordTakenBackAndAWordThatIsNotLettersAreNotKept() {
        val all = words({
            session("one"); field(); word("the"); backspace("the "); word("is"); word("5te"); word("meeting")
        })
        assertEquals(listOf("the", "is", "5te", "meeting"), all.map { it.written })
        assertEquals(listOf(false, true, false, true), all.map { it.kept })
    }

    @Test
    fun theRecordedReadingIsThatOfTheWordsOwnEngineLine() {
        val all = words({
            session("one"); field(); word("geldim", pack = true); word("the", pack = false); word("var"); word("i", pack = false, typed = "i")
        })
        assertEquals(listOf(true, false, null, false), all.map { it.readAsPack })
        assertEquals("i", all.last().typed)
    }

    // ---- how common a word is

    private val en = mapOf("the" to 222, "meeting" to 120, "is" to 200, "Monday" to 150, "I" to 196)
    private val sv = mapOf("jag" to 146, "har" to 194, "ben" to 134)
    private val lists = mapOf("tr" to mapOf("geldim" to 100), "en" to en, "sv" to sv)
    private val pack = mapOf("geldim" to 9_000L, "ben" to 225_700L, "var" to 160_000L, "bir" to 1_000_000L)
    private fun counts(word: String, knows: (String) -> Boolean = { false }) =
        LanguageReport.counts(word, lists, "tr", { pack[it.lowercase(java.util.Locale.forLanguageTag("tr"))] ?: 0L }, 1_000_000L, knows)

    @Test
    fun aFileWithTheRecordedLanguageIsReadAndOneWithoutToo() {
        val all = words({
            session("one"); field()
            word("geldim", lang = "tr"); word("the", lang = "en-US"); word("jag"); word("xx1", lang = "sv")
            session("two"); field(); word("har", lang = "sv")
        })
        // the language of a tag, as the bench names the languages
        assertEquals(listOf("tr", "en", null, "sv", "sv"), all.map { it.recordedLanguage })
        val truth = listOf("tr", "tr", "sv", null, "sv")
        // kept words that have both: three, and two of them agree
        val both = LanguageReport.recorded(all, truth, half = null)
        assertEquals(listOf(3, 2), listOf(both.words, both.agree))
        assertEquals(listOf(2, 1), LanguageReport.recorded(all, truth, half = 0).let { listOf(it.words, it.agree) })
        assertEquals(listOf(1, 1), LanguageReport.recorded(all, truth, half = 1).let { listOf(it.words, it.agree) })

        val before = words({ session("one"); field(); word("geldim"); word("var") })
        assertEquals(listOf(null, null), before.map { it.recordedLanguage })
        assertEquals(0, LanguageReport.recorded(before, listOf("tr", "tr"), half = null).words)
    }

    @Test
    fun theHighestOfThreeSpellingsCounts() {
        assertEquals(mapOf("sv" to 134, "tr" to 200), counts("Ben"))   // small for Swedish; the pack is asked as written
        assertEquals(mapOf("en" to 150), counts("monday"))             // with a first capital
        assertEquals(mapOf("en" to 222), counts("THE"))
        assertEquals(mapOf("en" to 196), counts("I"))
        assertEquals(emptyMap(), counts("zzxq"))
    }

    @Test
    fun thePacksCountGoesThroughTheScale() {
        assertEquals(222, counts("bir")["tr"])
        assertEquals(PackScale.KNOWN, counts("swishledim") { true }["tr"])
        assertNull(counts("swishledim")["tr"])
        assertNull(counts("the")["tr"])   // the Turkish list is not asked for a count
    }

    // ---- hindsight

    private val table = mapOf(
        "geldim" to mapOf("tr" to 150), "ben" to mapOf("tr" to 200, "sv" to 134), "var" to mapOf("tr" to 195),
        "the" to mapOf("en" to 222), "meeting" to mapOf("en" to 120), "is" to mapOf("en" to 200),
        "jag" to mapOf("sv" to 146, "en" to 62), "har" to mapOf("sv" to 194),
    )
    private val count = { word: String -> table[word] ?: emptyMap() }
    private val order = listOf("tr", "en", "sv")

    private fun kept(stay: Int, app: String, word: String, readAsPack: Boolean? = null, kept: Boolean = true, typed: String = word) =
        WrittenWord(stay, app, word, false, kept, readAsPack, typed)

    @Test
    fun hindsightLooksTwoWordsEachWayInsideAStay() {
        val one = listOf("geldim", "ben", "meeting", "var", "geldim").map { kept(0, "one", it) }
        assertEquals(listOf("tr", "tr", "tr", "tr", "tr"), LanguageReport.hindsight(one, count, order))
        // the window does not cross into the next stay: with the Turkish words the lone word would be Turkish
        val two = listOf(kept(0, "one", "meeting")) + listOf("ben", "var", "geldim").map { kept(1, "one", it) }
        assertEquals(listOf("en", "tr", "tr", "tr"), LanguageReport.hindsight(two, count, order))
    }

    @Test
    fun hindsightSkipsWordsThatAreNotKept() {
        val all = listOf(kept(0, "one", "the"), kept(0, "one", "geldim", kept = false), kept(0, "one", "ben", kept = false), kept(0, "one", "is"))
        assertEquals(listOf("en", null, null, "en"), LanguageReport.hindsight(all, count, order))
    }

    @Test
    fun aHindsightTieTakesTheWordBefore() {
        val all = listOf("the", "zzz", "qqq", "xxx").map { kept(0, "one", it) } + kept(1, "one", "zzz")
        assertEquals(listOf("en", "en", "en", "en", "tr"), LanguageReport.hindsight(all, count, order))   // a stay's first word: the keyboard's first language
    }

    // ---- the rows

    private val main = LanguageSetting()
    private fun rows(words: List<WrittenWord>, truth: List<String?>, settings: List<LanguageSetting> = listOf(main), half: Int? = null) =
        LanguageReport.rows(words, truth, count, order, "tr", settings, half)
    private fun List<LanguageReport.Row>.of(group: String = "all", setting: LanguageSetting = main) = single { it.group == group && it.setting == setting.name }

    @Test
    fun wordsTakenBackAreCountedByTheReadingAndNotInTheRows() {
        val with = listOf(kept(0, "one", "the", kept = false), kept(0, "one", "is", readAsPack = false))
        val row = rows(with, listOf(null, "en")).of()
        assertEquals(1, row.kept); assertEquals(1, row.words)
        assertEquals(0, row.wrongNew); assertEquals(1, row.rightOfThree)   // the word taken back had turned the reading to English
        val without = rows(listOf(kept(0, "one", "is", readAsPack = false)), listOf("en")).of()
        assertEquals(1, without.wrongNew); assertEquals(0, without.rightOfThree)
    }

    @Test
    fun aRowCountsTodayFromTheRecordedReadingAndNewFromTheRule() {
        val all = listOf("the", "is", "meeting").map { kept(0, "one", it, readAsPack = true) } + kept(0, "one", "the")
        val row = rows(all, listOf("en", "en", "en", "en")).of()
        assertEquals(4, row.kept); assertEquals(3, row.words)   // one word has no recorded reading
        assertEquals(3, row.wrongToday)
        assertEquals(1, row.wrongNew)                            // the first word is typed under the keyboard's first language
        assertEquals(3, row.rightOfThree)
    }

    // three stays: English in "one", Turkish in "two", English in "one" again
    private val stays = listOf("the", "is", "meeting").map { kept(0, "one", it, readAsPack = false) } +
        listOf("geldim", "var").map { kept(1, "two", it, readAsPack = true) } + kept(2, "one", "is", readAsPack = false)
    private val staysTruth = listOf("en", "en", "en", "tr", "tr", "en")

    @Test
    fun eachAppStartsWithWhatItWasLeftWith() {
        val row = rows(stays, staysTruth).of()
        assertEquals(0, row.wrongToday)
        assertEquals(2, row.wrongNew)   // the very first word, and the first in "two" (a new app goes by the tie of the app just left)
        assertEquals(4, row.rightOfThree)
    }

    @Test
    fun withoutTheMemoryPerAppTheSecondStayStartsWhereTheFirstEnded() {
        val one = LanguageSetting(perApp = false)
        val row = rows(stays, staysTruth, listOf(main, one)).of(setting = one)
        assertEquals(4, row.wrongNew)   // the first word, both Turkish words (English stood at 4), and the last word
        assertEquals(2, row.rightOfThree)
    }

    @Test
    fun theHalvesCountEvenAndOddStaysOverOneRun() {
        val all = rows(stays, staysTruth).of()
        val even = rows(stays, staysTruth, half = 0).of()
        val odd = rows(stays, staysTruth, half = 1).of()
        assertEquals(4, even.words); assertEquals(2, odd.words)
        assertEquals(1, even.wrongNew)
        assertEquals(1, odd.wrongNew)   // read alone, the odd stay would start in Turkish and have none wrong
        assertEquals(all.wrongNew, even.wrongNew + odd.wrongNew)
        assertEquals(all.rightOfThree, even.rightOfThree + odd.rightOfThree)
    }

    @Test
    fun theGroupsAreTheLanguagesAndThePlaceInAStay() {
        val long = listOf("the", "is", "meeting", "the", "is", "meeting").map { kept(0, "one", it, readAsPack = false) } + kept(1, "one", "geldim", readAsPack = false)
        val all = rows(long, listOf("en", "en", "en", "en", "en", "en", "tr"))
        assertEquals(6, all.of("en").words); assertEquals(1, all.of("tr").words); assertEquals(0, all.of("sv").words)
        assertEquals(5, all.of(LanguageReport.FIRST_FOUR).words); assertEquals(2, all.of(LanguageReport.LATER).words)
        assertEquals(1, all.of("tr").wrongToday)                     // a Turkish word read as another language
        assertEquals(1, all.of("tr").wrongNew)                       // "one" was left in English
        assertEquals(1, all.of(LanguageReport.FIRST_FOUR).wrongToday)
    }

    @Test
    fun aSettingsValuesReachTheReading() {
        // jag is in the English list 84 points lower: with 90 points it gains for English too, and English, first in the order of the two, has the tie
        val near = LanguageSetting(near = 90)
        val both = listOf(kept(0, "one", "jag"), kept(0, "one", "har", readAsPack = false))
        val all = rows(both, listOf("sv", "sv"), listOf(main, near))
        assertEquals(1, all.of().rightOfThree); assertEquals(0, all.of(setting = near).rightOfThree)
        assertTrue(main.name != near.name)
    }

    @Test
    fun theSmallIIsCountedWhereTheSentenceIsEnglish() {
        val all = listOf(
            kept(0, "one", "the", readAsPack = true), kept(0, "one", "I", readAsPack = true, typed = "i"), kept(0, "one", "is", readAsPack = false),
            kept(0, "one", "i", readAsPack = false, kept = false, typed = "i"), kept(0, "one", "I'm", typed = "im"),
            kept(0, "one", "I'm", typed = "İm"), kept(0, "one", "I'm", typed = "Im"), kept(0, "one", "I", typed = "I"),
            kept(1, "two", "geldim"), kept(1, "two", "i", readAsPack = true, typed = "i"),
        )
        val small = LanguageReport.small(all, listOf("en", "en", "en", null, "en", "en", "en", "en", "tr", "tr"), count, order, main, null)
        val i = small.getValue("i")
        assertEquals(2, i.typed)             // not the one in the Turkish stay nor the one typed with a capital; the one taken back is
        assertEquals(2, i.onEnglishByRule)
        assertEquals(2, i.withReading); assertEquals(1, i.notPackToday)
        val im = small.getValue("im")
        assertEquals(3, im.typed); assertEquals(3, im.onEnglishByRule); assertEquals(0, im.withReading)   // with a capital too, of either layout
    }

    @Test
    fun theReportPrintsCountsAndTheGate() {
        val text = java.io.ByteArrayOutputStream().also { LanguageReport.print(rows(stays, staysTruth), java.io.PrintStream(it, true, "UTF-8")) }.toString("UTF-8")
        assertTrue("wrong today" in text && main.name in text, text)
        for (word in listOf("geldim", "meeting")) assertTrue(word !in text)
    }
}
