package suffixchain.cli

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The cases the replay bench reads out of the made-up recording, and what was meant in each. */
class ReplayCasesTest {
    private val tr = MadeUpReplay.tr
    private val partners = TurkishQ.partners
    private val list = MadeUpReplay.cases()
    private val grid = MadeUpReplay.grid(list)

    /** The first whole word with these typed letters. */
    private fun case(typed: String) = list.cases.first { it.sort == Sort.WHOLE && it.typed == typed }

    private val takenBack = list.cases.first { it.sort == Sort.WHOLE && it.typed == "yaoacak" && it.meant == "yaoacak" }
    private val afterTappedForm = case("yapacaklar")
    private val withPopup = case("yaptı")

    @Test
    fun aKeptWordWasMeant() {
        assertEquals("yapacak", case("yapacak").meant)
        assertNull(case("yapacak").kind)
        assertEquals("yapacak", case("yaoacak").meant) // the engine's fix was kept
        assertEquals(Kind.NEIGHBOUR, case("yaoacak").kind)
        assertEquals("yapacak", case("yaoacak").phoneWrote)
    }

    @Test
    fun aFixTakenBackMeantTheTypedLetters() {
        assertEquals("yaoacak", takenBack.meant)
        assertEquals("yapacak", takenBack.phoneWrote)
        assertNull(takenBack.kind)
    }

    @Test
    fun aWordRetypedByHandMeantWhatStoodThereInTheEnd() {
        assertEquals("yapıyor", case("yapı5or").meant)
        assertEquals(Kind.DIGIT, case("yapı5or").kind)
        assertEquals("yapı5or", case("yapı5or").phoneWrote)
    }

    @Test
    fun theKinds() {
        assertEquals(Kind.NEIGHBOUR, case("geldin").kind)
        assertEquals("geldim", case("geldin").meant)
        assertEquals(Kind.EXTRA, case("yaptıım").kind)
        assertEquals(Kind.NEIGHBOUR, case("yaptın").kind)
    }

    @Test
    fun theKindOfADifference() {
        fun kind(typed: String, meant: String) = ReplayCases.kindOf(typed, meant, grid, partners, tr)
        assertEquals(Kind.NEIGHBOUR, kind("yaoacak", "yapacak"))
        assertEquals(Kind.NEIGHBOUR, kind("uaoacsk", "yapacak")) // three places
        assertNull(kind("uaoscsk", "yapacak")) // four
        assertNull(kind("yazacak", "yapacak")) // z and p are far apart
        assertEquals(Kind.DIGIT, kind("yapı5or", "yapıyor"))
        assertEquals(Kind.DIGIT, kind("ya8acak", "yapacak")) // 8 lies over o and p
        assertEquals(Kind.DIGIT, kind("ya8scak", "yapacak")) // a digit and a neighbouring key
        assertNull(kind("ya5acak", "yapacak")) // 5 does not lie over p
        assertEquals(Kind.MIX_UP, kind("yapti", "yaptı"))
        assertEquals(Kind.MIX_UP, kind("gonderdım", "gönderdim"))
        assertEquals(Kind.NEIGHBOUR, kind("gomderdim", "gönderdim")) // a partner and a neighbouring key
        assertEquals(Kind.EXTRA, kind("yaptıım", "yaptım"))
        assertEquals(Kind.MISSING, kind("yapcak", "yapacak"))
        assertEquals(Kind.EXTRA_AND_NEIGHBOUR, kind("yaoacakk", "yapacak"))
        assertEquals(Kind.MISSING_AND_NEIGHBOUR, kind("yaocak", "yapacak"))
        assertNull(kind("yapk", "yapacak"))
        assertNull(kind("yapacak", "yapacak"))
        assertNull(kind("ben", "bir"))
    }

    @Test
    fun aRewordedWordIsUnclear() {
        assertEquals(1, list.unclear)
        assertNull(case("ben").meant)
        assertNull(case("ben").kind)
    }

    @Test
    fun aBackspaceRunIsRebuiltAsIfTypedOn() {
        val c = list.cases.single { it.sort == Sort.REBUILT }
        assertEquals("gömderdim", c.typed)
        assertEquals("gönderdim", c.meant)
        assertEquals(Kind.NEIGHBOUR, c.kind)
        assertNull(c.facts)
        assertNull(c.bar)
        assertNull(c.phoneWrote)
        assertTrue(c.letters.all { it.x >= 0 && it.y >= 0 })
        assertEquals("gönderdim", case("gönderdim").meant) // the finished word is a case of its own
    }

    @Test
    fun aTapOnAContinuationIsItsOwnSort() {
        val tap = list.cases.single { it.sort == Sort.CONTINUATION_TAP }
        assertEquals("yap", tap.typed)
        assertEquals("yapacak", tap.meant)
        assertEquals(listOf("yap", "yapacak", "yaptı"), assertNotNull(tap.bar).words)
    }

    @Test
    fun aTapThatCorrectsIsAWholeWord() {
        val c = case("yaptın")
        assertEquals("yaptım", c.meant)
        assertEquals("yaptın", c.phoneWrote) // the space would have left the typed letters
        assertEquals(1, list.cases.count { it.typed == "yaptın" }) // its word line is not a second case
    }

    @Test
    fun aCapitalIsNotAMistake() {
        assertNull(case("İyi").kind)
        assertEquals("Iyi", case("İyi").meant)
        assertNull(ReplayCases.kindOf("Iyi", "ıyi", grid, partners, tr))
        assertNull(ReplayCases.kindOf("İyi", "iyi", grid, partners, tr))
        assertNull(ReplayCases.kindOf("İn", "In", grid, partners, tr))
        assertEquals(Kind.MIX_UP, ReplayCases.kindOf("Iyi", "ıyı", grid, partners, tr)) // the last letter is another letter
    }

    @Test
    fun keptLettersAndTouchPoints() {
        assertEquals(7, afterTappedForm.keptLetters)
        assertTrue(afterTappedForm.letters.take(7).all { it.x < 0 })
        assertTrue(afterTappedForm.letters.drop(7).all { it.x >= 0 })
        assertTrue(withPopup.letters.any { it.x < 0 })
        assertEquals(0, withPopup.keptLetters)
    }

    @Test
    fun aDigitBeforeTheFirstLetterIsCountedNotACase() {
        assertEquals(1, list.digitsFirst)
        assertEquals("de", case("de").meant)
        assertTrue(list.cases.none { it.typed.startsWith("2") })
    }

    @Test
    fun aWordThatCameBackAfterAnUndoIsNotFromKeys() {
        // twice the typed letters of a fix taken back, and twice a word changed by hand after its space
        assertEquals(4, list.notFromKeys)
        assertEquals(mapOf(ReplayCases.AFTER_UNDO to 2, ReplayCases.AFTER_BACKSPACE to 2), list.leftOut)
    }

    @Test
    fun aCaseHasTheFactsOfItsLastLines() {
        val fixed = case("yaoacak")
        assertEquals("yapacak", assertNotNull(fixed.facts).fix)
        assertTrue(fixed.facts!!.mayWrite)
        assertEquals(listOf("yaoacak", "yapacak"), assertNotNull(fixed.bar).words)
        assertEquals(1, fixed.bar!!.willWrite)
        val stock = case("yaptu")
        assertTrue(assertNotNull(stock.bar).stock)
        assertEquals("yaptın", stock.phoneWrote)
        assertEquals(0, case("yapacak").session)
        assertEquals(1, stock.session)
    }

    @Test
    fun theKeyboardOfACaseIsTheOneOnScreen() {
        // the capital came from another keyboard; the word ended on the letters, named by their number only
        assertTrue(case("İyi").keys.any { it.code == 'i'.code })
        assertTrue(case("İyi").keys.none { it.code == 'İ'.code })
        assertTrue(case("yapacak").keys.any { it.code == '5'.code })
    }

    @Test
    fun everyEngineLineIsKeptWithItsLetters() {
        assertEquals(MadeUpReplay.lines.count { "\"e\":\"engine\"" in it }, list.asked.size)
        val fixLine = list.asked.first { it.facts.typed == "yaoacak" }
        assertEquals("yaoacak", assertNotNull(fixLine.letters).map { it.char }.joinToString(""))
        // a word that came back after a space was deleted is not from keys
        assertNull(list.asked.first { it.facts.typed == "geldim" }.letters)
    }

    // ---- found by the review of the branch ----------------------------------------------------------

    /** The made-up recording, but after the word "geldin" only its space is deleted and then [after] follow. */
    private fun afterOnlyTheSpaceOfGeldin(vararg after: String): Case {
        val lines = MadeUpReplay.lines
        val word = lines.indexOfFirst { "\"e\":\"word\"" in it && "\"typed\":\"geldin\"" in it }
        val until = lines.indexOfFirst { "\"e\":\"word\"" in it && "\"typed\":\"geldim\"" in it }
        assertTrue(word in 1 until until)
        val changed = lines.subList(0, word + 2) + lines[word + 2] + after + lines.subList(until + 1, lines.size)
        assertTrue("\"deleted\":\" \"" in lines[word + 2], lines[word + 2])
        return ReplayCases.of(RecordingFile.read(changed.asSequence()), partners, tr).cases.first { it.sort == Sort.WHOLE && it.typed == "geldin" }
    }

    /**
     * The made-up recording, but the word "geldin" is ended by a comma that gets its space from the
     * keyboard (0.10.0, design 7.15); the space and the comma are deleted, and then [after] follow.
     */
    private fun afterTheCommaAndItsSpaceOfGeldin(after: List<String>, keepTheRest: Boolean = false): Case {
        val lines = MadeUpReplay.lines
        val word = lines.indexOfFirst { "\"e\":\"word\"" in it && "\"typed\":\"geldin\"" in it }
        val until = lines.indexOfFirst { "\"e\":\"word\"" in it && "\"typed\":\"geldim\"" in it }
        assertTrue("\"sep\":\" \"" in lines[word] && "\"deleted\":\" \"" in lines[word + 2], lines[word])
        val changed = lines.subList(0, word) + lines[word].replace("\"sep\":\" \"", "\"sep\":\",\"") + lines[word + 1] +
            """{"e":"space","t":4650,"what":"written"}""" + lines[word + 2] +
            """{"e":"backspace","t":4700,"deleted":",","what":"letter","repeat":false}""" + after +
            lines.subList(if (keepTheRest) word + 3 else until + 1, lines.size)
        return ReplayCases.of(RecordingFile.read(changed.asSequence()), partners, tr).cases.first { it.sort == Sort.WHOLE && it.typed == "geldin" }
    }

    @Test
    fun aWordEndedByAMarkWithItsSpaceIsReadAsOneEndedByASpace() {
        val pick = """{"e":"pick","t":4720,"slot":1,"w":"geldim","kind":"heliboard","open":false,"autoSpace":false}"""
        // only the mark and its space went: the word is open again, and a tap says what was meant
        assertEquals("geldim", afterTheCommaAndItsSpaceOfGeldin(listOf(pick)).meant)
        assertEquals("geldin", afterTheCommaAndItsSpaceOfGeldin(emptyList()).meant)
        // a letter went too: changed by hand, as the made-up recording has it with a space
        assertEquals(case("geldin").meant, afterTheCommaAndItsSpaceOfGeldin(emptyList(), keepTheRest = true).meant)
        assertEquals("geldim", case("geldin").meant)
    }

    @Test
    fun aTapAfterOnlyTheSpaceWasDeletedSaysWhatWasMeant() {
        val pick = """{"e":"pick","t":4720,"slot":1,"w":"geldim","kind":"heliboard","open":false,"autoSpace":false}"""
        val case = afterOnlyTheSpaceOfGeldin(pick)
        assertEquals("geldim", case.meant)
        assertEquals(Kind.NEIGHBOUR, case.kind)
        // a tap on a longer form goes on with the word, and a deleted space alone changes nothing: meant as typed
        assertEquals("geldin", afterOnlyTheSpaceOfGeldin(pick.replace("geldim", "geldinle")).meant)
        assertEquals("geldin", afterOnlyTheSpaceOfGeldin().meant)
    }

    // ---- a recording of 0.11.0, with names ----------------------------------------------------------

    private val names = MadeUpReplay.engine11().names

    private fun namesCases(lines: List<String> = MadeUpReplay.lines11) = ReplayCases.of(RecordingFile.read(lines.asSequence()), partners, tr, names)

    private fun CaseList.whole(typed: String) = cases.filter { it.sort == Sort.WHOLE && it.typed == typed }

    @Test
    fun aTypedMarkBelongsToItsWordSince011() {
        val now = namesCases()
        val word = now.whole("ankara'ya").single()
        assertEquals("Ankara'ya", word.phoneWrote)
        assertEquals("Ankara'ya", word.meant)
        assertNull(word.kind) // the capital alone
        assertEquals(true, word.facts?.name)
        assertEquals(9, word.letters.size)
        // the mark came from a popup: it has no touch point, and the word keeps the keyboard of its letters
        assertEquals(-1, word.letters[6].x)
        assertEquals(now.whole("ankaraya").single().keys, word.keys)
        assertEquals(1, now.notFromKeys) // only the word that came back when its fix was taken back
        // The same keys in a session of an older keyboard: the word ends at the mark, as it always did there.
        val before = namesCases(MadeUpReplay.lines11As("0.10.1-recording"))
        assertTrue(before.whole("ankara'ya").isEmpty())
        assertEquals(2, before.notFromKeys)
        assertEquals(1, before.leftOut[ReplayCases.LETTERS_DIFFER])
        // ... and without the names of a pack nothing changes for a new session either
        val noNames = ReplayCases.of(RecordingFile.read(MadeUpReplay.lines11.asSequence()), partners, tr)
        assertTrue(noNames.whole("ankara'ya").isEmpty())
    }

    @Test
    fun aMarkThatFollowsNoLetterEndsTheWord() {
        // "ankara" + "''" + "ya": the second mark follows a mark
        val at = MadeUpReplay.lines11.indexOfFirst { """"out":"'"""" in it }
        val twice = MadeUpReplay.lines11.toMutableList().also { it.add(at, it[at]) }
        assertTrue(namesCases(twice).whole("ankara'ya").isEmpty())
    }

    @Test
    fun aNameWrittenWithItsMarkIsAKindOfItsOwn() {
        val now = namesCases()
        assertEquals(Kind.NAME, now.whole("ankaraya").single().kind)
        assertNull(now.whole("ankara").single().kind) // a capital is no difference
        assertNull(now.whole("ahmetler").single().kind)
        assertEquals("istanbulda", now.whole("istanbulda").first().meant) // taken back
        assertNull(now.whole("istanbulda").first().kind)
        assertEquals(Kind.NEIGHBOUR, now.whole("yaoacak").single().kind)
        val grid = MadeUpReplay.grid(now)
        assertEquals(Kind.NAME, ReplayCases.kindOf("istanbulda", "İstanbul'da", grid, partners, tr, names = names))
        // a word with the mark that is no name of the pack, and a name with a wrong letter, are what they were
        assertEquals(Kind.MISSING, ReplayCases.kindOf("masaya", "masa'ya", grid, partners, tr, names = names))
        assertEquals(Kind.MISSING, ReplayCases.kindOf("ankaraya", "Ankara'ya", grid, partners, tr))
        assertNull(ReplayCases.kindOf("ankaroya", "Ankara'ya", grid, partners, tr, names = names))
        // In a session of an older keyboard the kind is the one it had.
        assertEquals(Kind.MISSING, namesCases(MadeUpReplay.lines11As("0.10.1-recording")).whole("ankaraya").single().kind)
    }

    @Test
    fun theFactsOfALineOf011AreRead() {
        val asked = namesCases().asked
        fun facts(typed: String) = asked.first { it.facts.typed == typed }.facts
        assertEquals(true, facts("ankaraya").name)
        assertEquals(false, facts("billi").name)
        assertEquals(mapOf("bill" to true), facts("billi").askedSmall)
        assertEquals(mapOf("billi" to false, "bill" to true, "bil" to false), facts("billi").asked)
        assertEquals(mapOf("ankara" to false), facts("ankaraya").askedSmall)
        // an older recording has neither
        for (line in ReplayCases.of(RecordingFile.read(MadeUpReplay.lines09.asSequence()), partners, tr).asked) {
            assertNull(line.facts.name)
            assertTrue(line.facts.askedSmall.isEmpty())
        }
    }

    // ---- a recording of 0.8.0 ----------------------------------------------------------------------

    @Test
    fun theNewFieldsOfAnEngineLineAreRead() {
        val asked = ReplayCases.of(RecordingFile.read(MadeUpReplay.lines08.asSequence()), partners, tr).asked
        fun facts(typed: String) = asked.first { it.facts.typed == typed }.facts
        assertEquals("kalın", facts("kalım").offer)
        assertEquals(false, facts("kalım").continuedPack)
        assertEquals(false, facts("kalım").continuedOther)
        assertNull(facts("feldi").offer)
        assertEquals(true, facts("feldi").continuedPack)
        assertEquals(false, facts("feldi").continuedOther)
        assertEquals(mapOf("branchte" to false, "brancht" to false, "branch" to true), facts("branchte").asked)
        // a recording of 0.7 has none of them
        for (line in list.asked) {
            assertNull(line.facts.offer)
            assertNull(line.facts.continuedPack)
            assertNull(line.facts.continuedOther)
            assertTrue(line.facts.asked.isEmpty())
        }
    }

    // ---- the kinds of a bar's words (design 7.20) -------------------------------------------------

    @Test
    fun aBarLineKeepsTheKindOfEachWord() {
        val word = MadeUpReplay.TypedWord("wjst", bar = listOf("wjstle" to "continuation", "Wjst" to "heliboard", "what" to "heliboard", "wash" to "heliboard"))
        val lines = MadeUpReplay.linesTyped(listOf(word))
        fun barOf(lines: List<String>) = ReplayCases.of(RecordingFile.read(lines.asSequence()), TurkishQ.partners, MadeUpReplay.tr).cases.single().bar!!
        val bar = barOf(lines)
        assertEquals(listOf("typed", "continuation", "heliboard", "heliboard", "heliboard"), bar.kinds)
        // the typed letters with another capital are not a word of the keyboard's for them
        assertEquals("what", bar.firstOfTheKeyboard("wjst"))
        assertEquals("wash", bar.secondOfTheKeyboard("wjst"))
        // a line older than the field
        val old = barOf(lines.map { it.replace(Regex(""","kind":"(typed|continuation|heliboard)"(?=,"own")"""), "") })
        assertEquals(emptyList(), old.kinds)
        assertNull(old.firstOfTheKeyboard("wjst"))
        assertNull(old.secondOfTheKeyboard("wjst"))
        // a line with no word of the keyboard's own
        val none = barOf(MadeUpReplay.linesTyped(listOf(MadeUpReplay.TypedWord("wjst", bar = listOf("wjstle" to "continuation")))))
        assertNull(none.firstOfTheKeyboard("wjst"))
    }

    // ---- since 0.17.0: text that was not typed is dots in the file (design 7.23) ----

    @Test
    fun aDeletedLetterOfTheOpenWordIsFollowedBesideDots() {
        fun read(lines: List<String>) = ReplayCases.of(RecordingFile.read(lines.asSequence()), partners, tr).cases
        fun told(cases: List<Case>) = cases.map { c -> listOf(c.sort, c.typed, c.meant, c.kind, c.letters.map { it.x to it.y }) }
        val beside = read(MadeUpReplay.lines17)
        // the word typed with a wrong letter, which was deleted and typed again, is read as what stood there in the end
        assertEquals("geldi", beside.last { it.sort == Sort.WHOLE }.typed)
        assertEquals("geldi", beside.last { it.sort == Sort.WHOLE }.meant)
        // and exactly as in a session whose box held nothing, so without the lines of dots
        val alone = MadeUpReplay.lines17(dotted = false)
        assertTrue(alone.none { '•' in it })
        assertEquals(told(read(alone)), told(beside))
    }
}
