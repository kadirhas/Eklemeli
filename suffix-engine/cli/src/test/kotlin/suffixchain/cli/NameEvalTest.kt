package suffixchain.cli

import suffixchain.engine.CompiledPack
import suffixchain.engine.EngineOptions
import suffixchain.engine.FixRule
import suffixchain.engine.NamePack
import suffixchain.engine.PackCompiler
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Every word and name here is made up, a common word, or the name of a city; none comes from a recording. */
class NameEvalTest {
    private val pack = CompiledPack.open(PackCompiler.compileToBuffer(NamePack.pack(), EngineOptions(slots = 6)))

    private fun eval(
        testWords: List<Pair<String, Long>> = listOf("masaya" to 5L, "ankaraya" to 4L, "ben" to 3L, "masa" to 8L),
        fullList: List<Pair<String, Long>> = listOf(
            "masa" to 50L, "ankaraya" to 7L, "ankara" to 9L, "ahmetler" to 3L, "istanbulda" to 2L, "zzz" to 1L, "kalem" to 4L,
        ),
        otherLists: List<Pair<String, Map<String, Int>>> = listOf(
            "en-US" to mapOf("bill" to 131, "London" to 150, "table" to 140), "sv" to mapOf("ban" to 120, "Anna" to 100),
        ),
    ) = NameEval(
        pack, testWords, fullList,
        otherLists = otherLists,
        ownList = setOf("masa", "ankaraya", "Ankara", "ahmetler"),
        candidates = listOf(
            NameEval.Candidate("ankara", "Ankara", 600, plain = true, struck = false),
            NameEval.Candidate("hayriye", "Hayriye", 60, plain = true, struck = false),
            NameEval.Candidate("ana", "Ana", 40, plain = true, struck = false),
            NameEval.Candidate("abc", "Abc", 25, plain = true, struck = false),
            NameEval.Candidate("naber", "Naber", 900, plain = true, struck = true),
            NameEval.Candidate("can", "Can", 700, plain = false, struck = false),
        ),
    )

    /** The lines of the report's section [number], heading included. */
    private fun section(report: String, number: Int): List<String> {
        val lines = report.lines()
        val from = lines.indexOfFirst { it.startsWith("## $number. ") }
        assertTrue(from >= 0, "no section $number in\n$report")
        val length = lines.drop(from + 1).indexOfFirst { it.startsWith("## ") }
        return if (length < 0) lines.drop(from) else lines.subList(from, from + 1 + length)
    }

    @Test
    fun anOrdinaryWordThatReadsAsANameFormIsCounted() {
        val text = section(eval().report().text, 2).joinToString("\n")
        // 4 of 20 occurrences: the pack lacks the joined form and holds the name.
        assertTrue("| held-back text | 20 | 0 | 4 | 20.00% |" in text, text)
        assertTrue("ankaraya → Ankara'ya (4)" in text, text)
        // Of the words of the full list seen fewer than three times: one of two is changed.
        assertTrue("| full list, seen fewer than 3 times | 3 | 0 | 2 | 66.67% |" in text, text)
        assertTrue("istanbulda → İstanbul'da (2)" in text, text)
    }

    @Test
    fun theBarSavingIsTheSameWithAndWithoutNames() {
        val eval = eval(testWords = listOf("masaya" to 5L, "masa" to 8L, "ben" to 3L, "canın" to 2L))
        assertEquals(eval.barSaving(FixRule.KEYBOARD), eval.barSaving(FixRule.NAMES))
        val text = section(eval.report().text, 2).joinToString("\n")
        assertTrue("the same with names as without" in text, text)
    }

    @Test
    fun aJoinedNameFormOfTheListIsSortedIntoItsKind() {
        val report = eval().report()
        val text = section(report.text, 3).joinToString("\n")
        assertTrue("| a name with a chain that takes the mark | 1 | 7 |" in text, text)
        assertTrue("| a name alone | 1 | 9 |" in text, text)
        assertTrue("| a name with a chain without the mark | 1 | 3 |" in text, text)
        // "kalem" is no word of the pack and no name: it stays.
        assertTrue("4 words of the full list" in text, text)
        assertEquals(listOf("ankara\tAnkara\t9", "ankaraya\tAnkara'ya\t7", "ahmetler\tAhmetler\t3"), report.files.getValue("names-joined.txt").trim().lines())
    }

    @Test
    fun everyChainThatTakesTheMarkIsTypedJoined() {
        val text = section(eval().report().text, 3).joinToString("\n")
        // "bana" is a word of the pack, so "Ban'a" typed joined is left; "hayriye" reads as two names.
        assertTrue("bana → left" in text, text)
        assertTrue("| written right |" in text && "| written otherwise |" in text && "| left |" in text, text)
    }

    @Test
    fun aSmallWordOfEnglishIsCountedInSection6() {
        val report = eval().report()
        val text = section(report.text, 6).joinToString("\n")
        assertTrue("en-US: 1 of the 9 plain names" in text, text)
        assertTrue("Bill (500)" in text, text)
        assertTrue("sv: 1 of the 9 plain names" in text, text)
        assertTrue("Ban (70)" in text, text)
        // The keyboard's own list: two entries in small letters are no word of the pack and the rule changes both.
        assertTrue("2 entries" in text, text)
        assertEquals(listOf("ankaraya\tAnkara'ya\t600", "ahmetler\tAhmetler\t1300").sorted(), report.files.getValue("names-in-tr-list.txt").trim().lines().sorted())
    }

    @Test
    fun theListIsCountedAtThreeLeastCounts() {
        val report = eval().report()
        val text = section(report.text, 1).joinToString("\n")
        assertTrue("| 20 | 4 |" in text, text)
        assertTrue("| 50 | 2 |" in text, text)
        assertTrue("| 200 | 1 |" in text, text)
        assertEquals("İstanbul\t1900", report.files.getValue("names-top.txt").lines().first())
        assertEquals(listOf("Can\t700"), report.files.getValue("names-double.txt").trim().lines())
    }

    @Test
    fun theReportNamesEverySection() {
        val text = eval().report().text
        val headings = text.lines().filter { it.startsWith("## ") }
        assertEquals(
            listOf(
                "## 1. The list", "## 2. Ordinary text", "## 3. Names typed joined", "## 4. With a finger", "## 5. Plain letters",
                "## 6. The keyboard's lists", "## 7. Time per answer", "## 8. How common the small word is",
                "## 9. Everyday words of English",
            ),
            headings,
        )
        assertEquals(
            setOf(
                "names-top.txt", "names-double.txt", "names-joined.txt", "names-in-tr-list.txt", "names-freed.txt", "names-everyday.txt",
                "names-everyday-capital.txt",
            ),
            eval().report().files.keys,
        )
    }

    @Test
    fun aNameThatTakesNoMarkIsNotTypedWithOne() {
        val withBuilt = NamePack.pack(NamePack.names + suffixchain.engine.Name("türkçe", "Türkçe", 300, false, noMark = true))
        val eval = NameEval(
            CompiledPack.open(PackCompiler.compileToBuffer(withBuilt, EngineOptions(slots = 6))), emptyList(), listOf("türkçeye" to 5L),
            otherLists = emptyList(), ownList = emptySet(), candidates = emptyList(),
        )
        val report = eval.report()
        assertTrue("Türkçe'" !in report.text, report.text)
        assertEquals(listOf("türkçeye\tTürkçeye\t5"), report.files.getValue("names-joined.txt").trim().lines())
    }

    @Test
    fun theSwitchesAreMeasuredBesideTheNamesAlone() {
        val text = eval().report().text
        val two = section(text, 2).joinToString("\n")
        assertTrue("| held-back text | 20 | 0 | 4 | 20.00% | 4 |" in two, two)
        assertTrue("nearly by construction" in two, two)
        val three = section(text, 3).joinToString("\n")
        assertTrue("With both switches the rule writes 3 words (19 occurrences) as a name" in three, three)
        val six = section(text, 6).joinToString("\n")
        assertTrue("with both switches 2 entries" in six, six)
        val seven = section(text, 7)
        assertEquals(3, seven.count { it.startsWith("- with names and both switches: median") }, seven.joinToString("\n"))
        assertEquals(3, seven.count { it.startsWith("- plain letters") }, seven.joinToString("\n"))
    }

    @Test
    fun theReportSaysWhatARareSmallWordLetsThrough() {
        // "bill" is a common word of English, "ahmet" stands for a rare one, "ban" is common in the Swedish list.
        val report = eval(otherLists = listOf("en-US" to mapOf("bill" to 131, "ahmet" to 60), "sv" to mapOf("ban" to 120))).report()
        val eight = section(report.text, 8).joinToString("\n")
        assertTrue("3 of the 9 plain names are such words" in eight, eight)
        // Use by the names' counts: Ahmet 1300 of the held-back 1870, and of 4640 in all.
        assertTrue("| 60 | 0 | 0.0% | 0.0% |" in eight, eight)
        assertTrue("| 80 | 1 | 69.5% | 28.0% |" in eight, eight)
        assertTrue("| 100 | 1 | 69.5% | 28.0% |" in eight, eight)
        assertTrue("| 120 | 1 | 69.5% | 28.0% |" in eight, eight)
        assertTrue("Bill (500; en-US 131)" in eight && "Ban (70; sv 120)" in eight, eight)
        assertEquals(listOf("Ahmet\t1300\ten-US 60"), report.files.getValue("names-freed.txt").trim().lines())
        // The forms of the rare word's name are written under the keyboard's number, and held back where any small word holds.
        val three = section(report.text, 3)
        val right = three.first { it.startsWith("| written right |") }.split('|').map { it.trim().removeSuffix("%").toDoubleOrNull() }.filterNotNull()
        assertEquals(2, right.size, three.joinToString("\n"))
        assertTrue(right[0] > right[1], three.joinToString("\n"))
        assertTrue(three.none { "ahmetin → left" in it }, three.joinToString("\n"))
        // With a number that the rare word reaches, both columns are the same.
        val held = NameEval(
            pack, emptyList(), emptyList(), otherLists = listOf("en-US" to mapOf("bill" to 131, "ahmet" to 60)), ownList = emptySet(),
            candidates = emptyList(), smallFrom = 60,
        ).report().text
        val heldRight = section(held, 3).first { it.startsWith("| written right |") }.split('|').map { it.trim() }.filter { it.endsWith("%") }
        assertEquals(heldRight[0], heldRight[1], held)
    }

    @Test
    fun theReportListsTheNamesThatAreEverydayWordsOfEnglish() {
        // "ahmet" stands for an everyday word: common in the English list, and there in small letters only. "bill" is
        // common too, but the list has "Bill": a name. "hayri" is rare, "ban" is common in the Swedish list only,
        // and "naber" is such a word that is struck already.
        val english = mapOf("bill" to 131, "Bill" to 90, "ahmet" to 140, "hayri" to 60, "naber" to 120)
        val report = eval(otherLists = listOf("en-US" to english, "sv" to mapOf("ban" to 120))).report()
        val nine = section(report.text, 9).joinToString("\n")
        // Use by the names' counts: Ahmet 1300 of 4640.
        assertTrue("1 of the 9 plain names of the pack is such a word (28.0% of all name use)" in nine, nine)
        assertTrue("Ahmet (1300)" in nine, nine)
        assertTrue("Struck for it already: 1." in nine, nine)
        assertEquals(listOf("ahmet\tAhmet\t1300"), report.files.getValue("names-everyday.txt").trim().lines())
        // "bill" is a common word that the list has with a capital too: a word and a name at once, listed apart
        // with the list's two numbers. "ankara" is there with a capital only, "naber" is struck already.
        assertTrue("1 more is a common word there that the list has with a capital too (10.8% of all name use)" in nine, nine)
        assertTrue("Bill (500; 131 against 90)" in nine, nine)
        assertEquals(listOf("bill\tBill\t500\t131\t90"), report.files.getValue("names-everyday-capital.txt").trim().lines())
        val struckToo = eval(otherLists = listOf("en-US" to (english + mapOf("Naber" to 80)))).report()
        assertTrue("Struck among them already: 1." in section(struckToo.text, 9).joinToString("\n"), struckToo.text)
        // Without the English list there is nothing to say.
        val none = eval(otherLists = listOf("sv" to mapOf("ban" to 120))).report()
        assertTrue("no list of English" in section(none.text, 9).joinToString("\n"))
        assertEquals("", none.files.getValue("names-everyday.txt"))
        assertEquals("", none.files.getValue("names-everyday-capital.txt"))
    }
}
