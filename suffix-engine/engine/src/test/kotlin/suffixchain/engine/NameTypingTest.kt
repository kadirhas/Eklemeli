package suffixchain.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A name of the pack typed in one piece with its suffix: the engine answers with the name's
 * capital and the mark before the suffix. Every word here is a well-known place, a common
 * first name or made up.
 */
class NameTypingTest {
    private val english = setOf("the", "version")
    private val isEnglish: (String) -> Boolean = { it in english }

    private fun engineOf(pack: LanguagePack) = PersonalEngine(SuffixEngine(pack, EngineOptions(slots = 6)), slots = 6, clock = { 0L })

    private fun engine(names: List<Name> = NamePack.names, moreWords: List<PackEntry> = emptyList()) = engineOf(NamePack.pack(names, moreWords))

    /** A keyboard with a key for every letter, on which no tap speaks for another key. */
    private fun meant(rule: FixRule = FixRule.NAMES, vararg at: Pair<Int, List<LetterGuess>>) = object : Meant {
        private val byIndex = mapOf(*at)
        override fun at(index: Int, typed: Char) = byIndex[index] ?: emptyList()
        override val rule = rule
    }

    private fun PersonalEngine.ask(
        typed: String, rule: FixRule = FixRule.NAMES, isOtherWord: (String) -> Boolean = isEnglish, packSentence: Boolean = false,
        isOtherSmallWord: (String) -> Boolean = isOtherWord,
    ) = suggest(typed, true, isOtherWord, meant(rule), packSentence, false, isOtherSmallWord)

    private fun PersonalEngine.Answer.nameFixes() = fixes.filter { it.isName }.map { it.text }

    private fun PersonalEngine.written(typed: String, rule: FixRule = FixRule.NAMES): String? = ask(typed, rule).clearFix()?.text

    @Test
    fun aNameWithItsSuffixGetsItsCapitalAndTheMark() {
        val engine = engine()
        val answer = engine.ask("ankaraya")
        assertEquals("Ankara'ya", answer.clearFix()?.text)
        assertTrue(answer.fixes[0].isName)
        assertEquals(setOf(Change.NAME), answer.fixes[0].changes)
        assertEquals(0, answer.fixes[0].changed)
        assertFalse(answer.fixes[0].held)
        assertFalse(answer.fixes[0].isRestore)
        assertEquals(PersonalEngine.Source.NAME, answer.source)
        assertEquals("İstanbul'a", engine.written("istanbula"))
        assertEquals("Ahmet'in", engine.written("ahmetin"))
        assertEquals("Ankara'daki", engine.written("ankaradaki"))
    }

    @Test
    fun aNameAloneGetsItsCapital() {
        val engine = engine()
        assertEquals("Ankara", engine.written("ankara"))
        val typedRight = engine.ask("Ankara")
        assertEquals(emptyList(), typedRight.fixes.map { it.text })
        assertNull(typedRight.clearFix())
        assertEquals(PersonalEngine.Source.NAME, typedRight.source)
    }

    @Test
    fun thePluralAndWordBuildingSuffixesTakeNoMark() {
        val engine = engine()
        assertEquals("Ahmetler", engine.written("ahmetler"))
        assertEquals("Ankaralı", engine.written("ankaralı"))
    }

    @Test
    fun anOrdinaryWordIsLeft() {
        val engine = engine()
        for (word in listOf("bana", "masa", "canın", "can")) {
            val answer = engine.ask(word)
            assertEquals(emptyList(), answer.nameFixes(), word)
            assertNull(answer.clearFix(), word)
        }
        // "ban" is a name, and "bana" would read as it with a suffix: without the ordinary word it does.
        assertEquals("Ban'a", engineOf(LanguagePack.of("tr", NamePack.nameChains, NamePack.rule, NamePack.turkish, Names('\'', NamePack.names))).written("bana"))
    }

    @Test
    fun myAndYourAreNotReadFromJoinedLetters() {
        val answer = engine().ask("ankaram")
        assertEquals(emptyList(), answer.nameFixes())
        assertNull(answer.clearFix())
    }

    @Test
    fun aWordOfAnotherLanguageIsLeft() {
        val engine = engine()
        for (packSentence in listOf(false, true)) {
            val answer = engine.ask("ankaraya", isOtherWord = { it == "ankaraya" }, packSentence = packSentence)
            assertEquals(emptyList(), answer.nameFixes())
            assertNull(answer.clearFix())
        }
    }

    @Test
    fun aNameThatIsASmallWordElsewhereIsOnlyOffered() {
        val engine = engine()
        val answer = engine.ask("billin", isOtherSmallWord = { it == "bill" })
        assertEquals(listOf("Bill'in"), answer.nameFixes())
        assertTrue(answer.offerOnly)
        assertNull(answer.clearFix())
        assertEquals("Bill'in", engine.written("billin"))
    }

    @Test
    fun twoNamesNeedTheMargin() {
        val both = engine().ask("hayriye")
        assertEquals(setOf("Hayriye", "Hayri'ye"), both.nameFixes().toSet())
        assertNull(both.clearFix())
        val rare = NamePack.names.map { if (it.letters == "hayriye") Name("hayriye", "Hayriye", 2, false) else it }
        assertEquals("Hayri'ye", engine(rare).written("hayriye"))
        // Without a margin the more frequent is written.
        assertEquals("Hayriye", engine().ask("hayriye").clearFix(FixRule.NAMES.copy(nameMargin = 1.0))?.text)
    }

    @Test
    fun aWordLeftAloneIsLeft() {
        val engine = engine()
        engine.leaveAlone("ankaraya")
        val answer = engine.ask("ankaraya")
        assertEquals(emptyList(), answer.nameFixes())
        assertNull(answer.clearFix())
        assertEquals("Ankara'da", engine.written("ankarada"))
    }

    @Test
    fun whatTheUserWroteBeforeDoesNotHoldItBack() {
        val engine = engine()
        // "Ankara" is a word of the other language, with a capital: the joined form teaches it as a stem.
        val isOther: (String) -> Boolean = { it == "ankara" }
        engine.learn("ankaraya", true, isOther)
        engine.learn("ankaraya", true, isOther)
        assertTrue(engine.knows("ankaraya")) // a form of the taught stem
        val answer = engine.ask("ankaraya", isOtherWord = isOther, isOtherSmallWord = { false })
        assertEquals("Ankara'ya", answer.clearFix()?.text)
        assertEquals(listOf("Ankara'ya"), answer.nameFixes())
    }

    @Test
    fun capitalsInATypedName() {
        val engine = engine()
        assertEquals("İstanbul'a", engine.written("İstanbula"))
        assertEquals("Ankara'ya", engine.written("Ankaraya"))
        assertEquals(listOf("ANKARA'YA"), engine.ask("ANKARAYA").nameFixes())
        assertEquals(listOf("İSTANBUL'A"), engine.ask("İSTANBULA").nameFixes())
        assertEquals(listOf("AnkarA'ya"), engine.ask("ankarAya").nameFixes())
        assertEquals(listOf("Ankara'yA"), engine.ask("ankarayA").nameFixes())
    }

    @Test
    fun aNameWithoutAHarmonyGroupStandsAlone() {
        val engine = engine()
        assertEquals("Ng", engine.written("ng"))
        val answer = engine.ask("nga")
        assertEquals(emptyList(), answer.nameFixes())
        assertNull(answer.clearFix())
    }

    private fun PersonalEngine.Answer.told() = Triple(fixes.map { Triple(it.text, it.count, it.changes) }, suggestions, source)

    @Test
    fun withoutTheSwitchNothingHappens() {
        val with = engine()
        val without = engineOf(NamePack.packWithoutNames())
        for (word in listOf("ankaraya", "ankara", "bana", "ank")) {
            assertEquals(without.ask(word, FixRule.KEYBOARD).told(), with.ask(word, FixRule.KEYBOARD).told(), word)
            assertNull(with.ask(word, FixRule.KEYBOARD).clearFix(), word)
        }
        assertEquals(without.suggest("ankaraya", true, isEnglish).told(), with.suggest("ankaraya", true, isEnglish).told())
    }

    @Test
    fun aPackWithoutNamesAnswersAsBefore() {
        val engine = engineOf(NamePack.packWithoutNames())
        for (word in listOf("ankaraya", "ankara", "bana", "ank")) {
            assertEquals(engine.ask(word, FixRule.KEYBOARD).told(), engine.ask(word, FixRule.NAMES).told(), word)
        }
    }

    @Test
    fun longLettersAfterANameStayFast() {
        val engine = engine()
        val long = "ankara" + "yadakilerdenmisinizacabanedenk" // 30 letters behind the name
        assertEquals(36, long.length)
        val repeated = "ana".repeat(10)
        for (word in listOf(long, repeated)) {
            repeat(200) { engine.ask(word) }
            // The best of five: a pause of the machine is not the engine's time.
            val best = (1..5).minOf {
                val start = System.nanoTime()
                engine.ask(word)
                System.nanoTime() - start
            }
            assertTrue(best < 20_000_000, "$word took ${best / 1000} µs")
            assertEquals(emptyList(), engine.ask(word).nameFixes())
        }
    }

    // ---- a typed mark, and the bar ------------------------------------------------------------

    private fun PersonalEngine.bar(typed: String, rule: FixRule = FixRule.NAMES) = ask(typed, rule).suggestions.map { it.text }

    @Test
    fun aTypedMarkAfterANameInSmallLetters() {
        val engine = engine()
        val small = engine.ask("ankara'ya")
        assertEquals("Ankara'ya", small.clearFix()?.text)
        assertEquals(listOf("Ankara'ya"), small.nameFixes())
        assertEquals(PersonalEngine.Source.NAME, small.source)
        val right = engine.ask("Ankara'ya")
        assertEquals(emptyList(), right.fixes.map { it.text })
        assertNull(right.clearFix())
        assertEquals(PersonalEngine.Source.NAME, right.source)
        val notAChain = engine.ask("ankara'yi")
        assertEquals(emptyList(), notAChain.fixes.map { it.text })
        assertNull(notAChain.clearFix())
        // Capitals the user typed beyond the name's are kept.
        assertEquals(listOf("Ankara'YA"), engine.ask("ankara'YA").nameFixes())
        assertEquals(emptyList(), engine.ask("ANKARA'YA").nameFixes())
    }

    @Test
    fun aDoubleWordIsANameBehindATypedMark() {
        val engine = engine()
        assertEquals("Can'ın", engine.written("can'ın"))
        assertEquals("Ankara'm", engine.written("ankara'm"))
        // Also a chain read from joined letters and one read only behind a typed mark.
        assertEquals("Ahmet'in", engine.written("ahmet'in"))
        assertEquals("Ahmet'im", engine.written("ahmet'im"))
        // A name that is a word of another language in small letters: the typed mark says it is the name.
        assertEquals("Bill'in", engine.ask("bill'in", isOtherSmallWord = { it == "bill" }).clearFix()?.text)
        // The plural takes no mark: behind a typed one it is no chain.
        assertEquals(emptyList(), engine.ask("ahmet'ler").fixes.map { it.text })
    }

    @Test
    fun theBarAfterAName() {
        val engine = engine()
        val afterName = engine.bar("ankara")
        assertTrue("Ankara'ya" in afterName.take(3) && "Ankara'da" in afterName.take(3), afterName.toString())
        assertEquals("Ankara", afterName[0]) // what the space will write is shown first
        val afterMark = engine.bar("ankara'")
        assertTrue("Ankara'ya" in afterMark.take(3) && "Ankara'da" in afterMark.take(3), afterMark.toString())
        assertTrue(afterMark.all { '\'' in it }, afterMark.toString())
        assertTrue("Ankara'm" in afterMark, afterMark.toString())
        val afterLetter = engine.bar("ankara'd")
        assertEquals(listOf("Ankara'da", "Ankara'daki"), afterLetter)
        assertEquals(listOf("Ankara'da", "Ankara'daki"), engine.bar("ankarad"))
        assertEquals(PersonalEngine.Source.NAME, engine.ask("ankarad").source)
        // Behind a complete chain the chain goes on.
        assertEquals(listOf("Ankara'daki"), engine.bar("Ankara'da"))
        assertEquals(listOf("Ankara'da", "Ankara'daki"), engine.bar("ankarada").take(2))
        // Joined letters never get "my" and "your"; a double word gets nothing.
        assertTrue(afterName.none { it == "Ankara'm" || it == "Ankara'n" }, afterName.toString())
        assertEquals(emptyList(), engine.bar("can").filter { '\'' in it || it[0].isUpperCase() })
        assertTrue("Can'ın" in engine.bar("can'"))
        // The steps count the suffixes behind the name.
        val steps = engine.ask("ankara'").suggestions.associate { it.text to it.steps }
        assertEquals(1, steps["Ankara'ya"])
        assertEquals(2, steps["Ankara'daki"])
        assertEquals(1, steps["Ankara'm"])
        // Two names: both are offered.
        val both = engine.bar("hayriye")
        assertTrue("Hayriye" in both && "Hayri'ye" in both, both.toString())
    }

    @Test
    fun theBarBeforeTheNameIsComplete() {
        val engine = engine()
        assertEquals(listOf("Ankara"), engine.bar("ankar"))
        assertEquals(PersonalEngine.Source.NAME, engine.ask("ankar").source)
        assertNull(engine.ask("ankar").clearFix())
        val withAWord = engine(moreWords = listOf(NamePack.word("ankastre", 40)))
        assertEquals(listOf("ankastre"), withAWord.bar("anka"))
        assertEquals(listOf("Ankara"), withAWord.bar("ankar"))
        // "can" is a double word: the bar offers no name for its start.
        assertTrue(engine.bar("ca").none { it == "Can" })
        // Most frequent first.
        assertEquals(listOf("Ahmet", "Ankara", "Ana"), engine.bar("a"))
        assertEquals(emptyList(), engine.bar("a", FixRule.KEYBOARD))
    }

    @Test
    fun anUnknownWordWithTheMarkIsAnsweredAsToday() {
        val answer = engine().ask("tolgahan'a")
        assertEquals(emptyList(), answer.suggestions)
        assertEquals(emptyList(), answer.fixes.map { it.text })
        assertEquals(PersonalEngine.Source.NONE, answer.source)
    }

    @Test
    fun theMarkInOddPlaces() {
        val engine = engine()
        for (word in listOf("'ankara", "ankara''ya", "an'kara'ya", "ankara’ya", "'", "''", "ankara'5", "ankara'y a", "ankara-ya")) {
            assertEquals(engine.ask(word, FixRule.KEYBOARD).told(), engine.ask(word).told(), word)
            assertEquals(PersonalEngine.Source.NONE, engine.ask(word).source, word)
        }
        assertTrue("Ankara'ya" in engine.bar("ankara'"))
        assertEquals(emptyList(), engine.ask("ankara'").fixes.map { it.text })
    }

    @Test
    fun noFixDropsATypedMark() {
        val engine = engine()
        val words = listOf(
            "ankara'ya", "Ankara'ya", "ankara'yi", "ankara'YA", "can'ın", "ankara'm", "ahmet'in", "bill'in", "ahmet'ler", "ankara'",
            "ankara'd", "tolgahan'a", "'ankara", "ankara''ya", "an'kara'ya", "can'", "hayri'ye", "ng'", "ng'a",
        )
        for (word in words) {
            for (fix in engine.ask(word).fixes) assertTrue('\'' in fix.text, "$word -> ${fix.text}")
        }
    }

    // ---- plain letters, and a wrong key -------------------------------------------------------

    private val withGokhan = NamePack.names + Name("gökhan", "Gökhan", 200, false)

    /** A keyboard without keys for the six Turkish letters, or with [lacks] false one that has them all; no tap speaks for another key. */
    private fun us(rule: FixRule = FixRule.PLAIN_NAMES, lacks: Boolean = true, keptLetters: Int = 0) = object : Meant {
        override fun at(index: Int, typed: Char) = emptyList<LetterGuess>()
        override val rule = rule
        override val keptLetters = keptLetters
        override fun restoresOf(typed: Char) = if (lacks && rule.restores) NamePack.turkish[typed] ?: "" else ""
    }

    private fun PersonalEngine.askPlain(typed: String, meant: Meant = us()) = suggest(typed, true, isEnglish, meant)

    @Test
    fun aRestoreWrittenWhereANameIsOnlyOfferedIsARestore() {
        val engine = engine(NamePack.names + Name("dan", "Dan", 300, false))
        // "dan" is a common word of English: its name is offered and not written.
        val isDan: (String) -> Boolean = { it == "dan" }
        repeat(2) { engine.learn("danın", true, isDan) }
        val answer = engine.suggest("danin", true, isDan, us(FixRule.PLAIN.withNames()), true, false, isDan)
        val fix = answer.clearFix()
        assertEquals("danın", fix?.text)
        assertEquals("Dan'ın", answer.fixes[0].text) // the name stands first among the fixes
        assertTrue(answer.isRestore(fix?.text))
        assertFalse(answer.isRestore(null))
    }

    @Test
    fun aWordOfTheUsersWithLettersRestoredDoesNotHoldTheNameBack() {
        val engine = engine(withGokhan)
        repeat(2) { engine.learn("gökhanın", true, noOther) }
        // As on a keyboard with the Turkish keys, where "gökhanın" written before is no word of the pack.
        assertEquals("Gökhan'ın", engine.ask("gökhanın", FixRule.KEYBOARD.withNames(), noOther).clearFix()?.text)
        assertEquals("Gökhan'ın", engine.askPlain("gokhanin", us(FixRule.PLAIN.withNames())).clearFix()?.text)
    }

    @Test
    fun aNameIsRestoredAndMarked() {
        val engine = engine(withGokhan)
        val istanbul = engine.askPlain("istanbula")
        assertEquals("İstanbul'a", istanbul.clearFix()?.text)
        assertEquals(setOf(Change.NAME), istanbul.fixes[0].changes) // no letter of it was restored
        val gokhan = engine.askPlain("gokhanin")
        assertEquals("Gökhan'ın", gokhan.clearFix()?.text)
        assertEquals(setOf(Change.NAME, Change.RESTORED), gokhan.fixes[0].changes)
        assertTrue(gokhan.fixes[0].isName)
        assertFalse(gokhan.fixes[0].isRestore)
        assertEquals("Gökhan", engine.askPlain("gokhan").clearFix()?.text)
        assertEquals("Gökhan'ın", engine.askPlain("Gokhanin").clearFix()?.text)
        // The bar follows the restored name.
        assertTrue("Gökhan'ın" in engine.askPlain("gokhan").suggestions.map { it.text })
        assertEquals(listOf("Gökhan"), engine.askPlain("gokh").suggestions.map { it.text })
    }

    @Test
    fun lettersBehindATypedMarkAreRestored() {
        val engine = engine(withGokhan)
        assertEquals("Ankara'yı", engine.askPlain("ankara'yi").clearFix()?.text)
        assertEquals("Gökhan'ın", engine.askPlain("gokhan'in").clearFix()?.text)
        assertEquals(setOf(Change.NAME, Change.RESTORED), engine.askPlain("gokhan'in").fixes[0].changes)
        assertEquals("Ankara'ya", engine.askPlain("ankara'ya").clearFix()?.text)
        assertEquals(emptyList(), engine.askPlain("Ankara'ya").fixes.map { it.text })
        assertTrue("Gökhan'ın" in engine.askPlain("gokhan'").suggestions.map { it.text })
        assertTrue("Gökhan'ın" in engine.askPlain("gokhan'i").suggestions.map { it.text })
    }

    @Test
    fun aRestoredWordOfThePackComesFirst() {
        val engine = engine(NamePack.names + Name("isik", "Isik", 500, false), listOf(NamePack.word("ışık", 900)))
        val answer = engine.askPlain("isik")
        assertEquals("ışık", answer.clearFix()?.text)
        assertEquals(emptyList(), answer.nameFixes())
        // Without the ordinary word the name is written.
        assertEquals("Isik", engine(NamePack.names + Name("isik", "Isik", 500, false)).askPlain("isik").clearFix()?.text)
    }

    @Test
    fun onAFullKeyboardTheRestoresPlayNoPart() {
        val engine = engine(withGokhan)
        val full = us(lacks = false)
        assertEquals("İstanbul'a", engine.askPlain("istanbula", full).clearFix()?.text)
        val gokhan = engine.askPlain("gokhanin", full)
        assertEquals(emptyList(), gokhan.fixes.map { it.text })
        assertNull(gokhan.clearFix())
    }

    @Test
    fun aRestoredNameTakenBackIsLeftAlone() {
        val engine = engine(withGokhan)
        engine.leaveAlone("gokhanin")
        assertEquals(emptyList(), engine.askPlain("gokhanin").fixes.map { it.text })
        assertEquals("Gökhan'a", engine.askPlain("gokhana").clearFix()?.text)
    }

    @Test
    fun theLettersOfATappedFormAreNotRestoredInAName() {
        val engine = engine(withGokhan)
        assertEquals(emptyList(), engine.askPlain("gokhanin", us(keptLetters = 6)).nameFixes())
    }

    @Test
    fun namesStayOutOfTheTypoSearchWithoutTheSwitch() {
        val engine = engine()
        // The fifth letter was touched at the edge of its key, towards "a".
        val tap = 5 to listOf(LetterGuess('a', 0.9))
        val without = engine.suggest("ankarsya", true, isEnglish, meant(FixRule.NAMES, tap))
        assertEquals(emptyList(), without.fixes.map { it.text })
        assertNull(without.clearFix())
        val with = engine.suggest("ankarsya", true, isEnglish, meant(FixRule.NAMES.copy(namesInTypos = true), tap))
        assertEquals("Ankara'ya", with.fixes[0].text)
        assertTrue(Change.NEIGHBOUR in with.fixes[0].changes && Change.NAME in with.fixes[0].changes, with.fixes[0].changes.toString())
        assertTrue(with.fixes[0].held)
        assertEquals(1, with.fixes[0].changed)
        assertEquals("Ankara'ya", with.clearFix()?.text)
        // It follows the rules of the typo search: without support from the tap it is not written.
        val weak = engine.suggest("ankarsya", true, isEnglish, meant(FixRule.NAMES.copy(namesInTypos = true, floor = 200.0), tap))
        assertEquals("Ankara'ya", weak.fixes[0].text)
        assertNull(weak.clearFix())
        // An ordinary word with one wrong key is found as before.
        val ordinary = engine.suggest("mada", true, isEnglish, meant(FixRule.NAMES.copy(namesInTypos = true), 2 to listOf(LetterGuess('s', 0.9))))
        assertEquals("masa", ordinary.clearFix()?.text)
        assertFalse(ordinary.fixes[0].isName)
    }

    @Test
    fun aNameWithAWrongKeyOnAPlainKeyboard() {
        val engine = engine(withGokhan)
        val rule = FixRule.PLAIN_NAMES.copy(namesInTypos = true)
        val tapped = object : Meant {
            override fun at(index: Int, typed: Char) = if (index == 5) listOf(LetterGuess('n', 0.9)) else emptyList()
            override val rule = rule
            override fun restoresOf(typed: Char) = NamePack.turkish[typed] ?: ""
        }
        val answer = engine.suggest("gokhamin", true, isEnglish, tapped)
        assertEquals("Gökhan'ın", answer.fixes[0].text)
        assertEquals(setOf(Change.NEIGHBOUR, Change.RESTORED, Change.NAME), answer.fixes[0].changes)
        val off = object : Meant by tapped {
            override val rule = FixRule.PLAIN_NAMES
        }
        assertEquals(emptyList(), engine.suggest("gokhamin", true, isEnglish, off).fixes.map { it.text })
    }

    @Test
    fun aClearTypoFixComesBeforeANameBehindItsSwitch() {
        val engine = engine(NamePack.names + Name("tani", "Tani", 60, false), listOf(NamePack.word("yani", 90000)))
        // The first letter was touched at the edge of its key, towards "y".
        val tap = 0 to listOf(LetterGuess('y', 0.4))
        val asDesigned = engine.suggest("tani", true, isEnglish, meant(FixRule.NAMES, tap))
        assertEquals(listOf("Tani", "yani"), asDesigned.fixes.map { it.text })
        assertEquals("Tani", asDesigned.clearFix()?.text)
        val typoFirst = engine.suggest("tani", true, isEnglish, meant(FixRule.NAMES.copy(typoBeforeName = true), tap))
        assertEquals(listOf("Tani", "yani"), typoFirst.fixes.map { it.text })
        assertEquals("yani", typoFirst.clearFix()?.text)
        // Without a tap that speaks for another key there is no typo fix, and the name is written.
        assertEquals("Tani", engine.suggest("tani", true, isEnglish, meant(FixRule.NAMES.copy(typoBeforeName = true))).clearFix()?.text)
        assertEquals("Ankara'ya", engine.suggest("ankaraya", true, isEnglish, meant(FixRule.NAMES.copy(typoBeforeName = true))).clearFix()?.text)
    }

    // ---- found by the review ------------------------------------------------------------------

    @Test
    fun aNameBuiltWithASuffixTakesNoMark() {
        // "Türkçe" is "Türk" with a suffix that builds a word: what follows it is written without the mark.
        val engine = engine(NamePack.names + Name("türkçe", "Türkçe", 300, false, noMark = true))
        assertEquals("Türkçeye", engine.written("türkçeye"))
        assertEquals("Türkçe", engine.written("türkçe"))
        val bar = engine.ask("türkçe").suggestions.map { it.text }
        assertTrue("Türkçeye" in bar && "Türkçe'ye" !in bar, bar.toString())
        // A mark the user typed is kept.
        assertEquals("Türkçe'ye", engine.written("türkçe'ye"))
        assertEquals("Ankara'ya", engine.written("ankaraya"))
    }

    @Test
    fun aWordOfAnotherLanguageStillGetsTheNamesBar() {
        val engine = engine()
        // The English list has the city with its capital: the space leaves the word, the bar offers the forms.
        val answer = engine.ask("ankara", isOtherWord = { it == "ankara" }, isOtherSmallWord = { false })
        assertNull(answer.clearFix())
        val bar = answer.suggestions.map { it.text }
        assertTrue("Ankara'ya" in bar && "Ankara" in bar, bar.toString())
        val form = engine.ask("ankaraya", isOtherWord = { it == "ankaraya" }, isOtherSmallWord = { false })
        assertNull(form.clearFix())
        assertTrue("Ankara'ya" in form.suggestions.map { it.text }, form.suggestions.toString())
    }

    @Test
    fun theNameComesBeforeAGuessAtAnotherWord() {
        val engine = engine(moreWords = listOf(NamePack.word("anlar", 9000), NamePack.word("ahret", 9000)))
        // The third letter was touched between "l" and "m": the typo search guesses two words, neither clearly, and the letters begin a name.
        val two = engine(moreWords = listOf(NamePack.word("anlar", 9000), NamePack.word("anmar", 9000)))
        val start = two.suggest("ankar", true, isEnglish, meant(FixRule.NAMES, 2 to listOf(LetterGuess('l', 0.4), LetterGuess('m', 0.4))))
        assertNull(start.clearFix())
        assertEquals(listOf("Ankara", "anlar", "anmar"), start.suggestions.map { it.text }.take(3))
        // Touched well towards "l": the space is going to write the guess, and the bar shows it first.
        val clear = engine.suggest("ankar", true, isEnglish, meant(FixRule.NAMES, 2 to listOf(LetterGuess('l', 0.5))))
        assertEquals("anlar", clear.clearFix()?.text)
        assertEquals(listOf("anlar", "Ankara"), clear.suggestions.map { it.text }.take(2))
        // Without names the guess stands alone, as before.
        assertEquals(listOf("anlar"), engine.suggest("ankar", true, isEnglish, meant(FixRule.KEYBOARD, 2 to listOf(LetterGuess('l', 0.5)))).suggestions.map { it.text })
        // The letters are a name: its forms come before the guess.
        val whole = engine.suggest("ahmet", true, isEnglish, meant(FixRule.NAMES, 2 to listOf(LetterGuess('r', 0.5)))).suggestions.map { it.text }
        assertTrue("ahret" in whole, whole.toString())
        assertTrue(whole.indexOf("Ahmet'in") in 0 until whole.indexOf("ahret"), whole.toString())
        assertEquals("Ahmet", whole[0])
    }

    @Test
    fun theTypoSearchHoldsANameBackAsTheReadingDoes() {
        val engine = engine()
        val rule = FixRule.NAMES.copy(namesInTypos = true)
        // The last letter was touched towards "i".
        val tap = 4 to listOf(LetterGuess('i', 0.9))
        fun ask(isOtherWord: (String) -> Boolean = isEnglish, isOtherSmallWord: (String) -> Boolean = { false }) =
            engine.suggest("billu", true, isOtherWord, meant(rule, tap), false, false, isOtherSmallWord)
        assertEquals("Bill'i", ask().fixes[0].text)
        // The name is a word of English in small letters, the letters with the key changed are one, or the user took them back.
        assertEquals(emptyList(), ask(isOtherSmallWord = { it == "bill" }).nameFixes())
        assertEquals(emptyList(), ask(isOtherWord = { it == "billi" }).nameFixes())
        engine.leaveAlone("billi")
        assertEquals(emptyList(), ask().nameFixes())
    }

    @Test
    fun aNameTypedAsItIsWrittenIsNoTypo() {
        val engine = engine(moreWords = listOf(NamePack.word("ahret", 90000)))
        // The third letter was touched on the edge towards "r", and the user typed the capital.
        fun ask(typed: String, rule: FixRule) = engine.suggest(typed, true, isEnglish, meant(rule, 2 to listOf(LetterGuess('r', 0.9))), false, false, isOtherSmallWord = { false })
        assertEquals("ahret", ask("Ahmet", FixRule.KEYBOARD).clearFix()?.text?.lowercase())
        assertEquals("Ahmet", ask("ahmet", FixRule.NAMES).clearFix()?.text)
        assertNull(ask("Ahmet", FixRule.NAMES).clearFix())
        assertTrue("Ahmet'in" in ask("Ahmet", FixRule.NAMES).suggestions.map { it.text })
        // Behind its switch the clear typo fix comes first, for the name in small letters as for the name as written.
        val typoFirst = FixRule.NAMES.copy(typoBeforeName = true)
        assertEquals("ahret", ask("ahmet", typoFirst).clearFix()?.text)
        assertEquals("ahret", ask("Ahmet", typoFirst).clearFix()?.text?.lowercase())
    }

    @Test
    fun theKeyboardsRuleHasBothSwitches() {
        val rule = FixRule.KEYBOARD.withNames()
        assertTrue(rule.names && rule.namesInTypos && rule.typoBeforeName)
        assertEquals(FixRule.KEYBOARD, rule.copy(names = false, namesInTypos = false, typoBeforeName = false))
        assertEquals(3.0, FixRule.PLAIN.withNames().restoreMargin)
    }

    // ---- a name's form in the table of the user's words ------------------------------------------

    private val noOther: (String) -> Boolean = { false }

    @Test
    fun lettersTakenBackAreLeftAloneWithEitherI() {
        // A word of another language taken back in mid-sentence comes again at a sentence start with the keyboard's
        // capital I, which the pack's language reads as its dotless letter; and the other way round.
        val small = engine()
        small.leaveAlone("ip")
        assertTrue(small.isLeftAlone("ip"))
        assertTrue(small.isLeftAlone("Ip"))
        assertFalse(small.isLeftAlone("up"))
        assertFalse(small.isLeftAlone("ipi"))
        assertFalse(small.isLeftAlone("it")) // the same length and an i: the other letters still count
        val capital = engine()
        capital.leaveAlone("Ip")
        assertTrue(capital.isLeftAlone("Ip"))
        assertTrue(capital.isLeftAlone("ip"))
        assertFalse(capital.isLeftAlone("op"))
    }

    @Test
    fun removingAWordEndsItsMarkUnderEitherI() {
        val engine = engine()
        engine.leaveAlone("ip")
        engine.forget("Ip") // removed from the bar at a sentence start
        assertFalse(engine.isLeftAlone("ip"))
        assertFalse(engine.isLeftAlone("Ip"))
        // the other way round, and letters with a digit among them
        engine.leaveAlone("Ip")
        engine.forget("ip")
        assertFalse(engine.isLeftAlone("Ip"))
        engine.leaveAlone("ip4")
        assertTrue(engine.isLeftAlone("Ip4"))
        engine.forget("Ip4")
        assertFalse(engine.isLeftAlone("ip4"))
    }

    @Test
    fun aNameTakenBackIsLeftAlone() {
        val engine = engine()
        assertEquals("Ankara'ya", engine.written("ankaraya"))
        engine.leaveAlone("ankaraya")
        assertNull(engine.written("ankaraya"))
        assertTrue(engine.keepsAsTyped("ankaraya", true, noOther, meant(FixRule.KEYBOARD.withNames())))
        // Under a rule without names the mark says what it said before: nothing about this word.
        assertFalse(engine.keepsAsTyped("ankaraya", true, noOther, meant(FixRule.KEYBOARD)))
        engine.forget("ankaraya")
        assertEquals("Ankara'ya", engine.written("ankaraya"))
        assertFalse(engine.keepsAsTyped("ankaraya", true, noOther, meant(FixRule.KEYBOARD.withNames())))
    }

    // Design 7.29: the keyboard's own corrector learned another form of the name and wrote it over this one.
    @Test
    fun aNameTypedWithItsMarkIsKeptAsTyped() {
        val engine = engine()
        val names = meant(FixRule.KEYBOARD.withNames())
        assertTrue(engine.keepsAsTyped("Ankara'ya", true, noOther, names))
        assertTrue(engine.keepsAsTyped("ankara'ya", true, noOther, names)) // the capital is the engine's own fix
        assertFalse(engine.keepsAsTyped("Ankara'yx", true, noOther, names)) // no chain of the name: left to the corrector
        assertFalse(engine.keepsAsTyped("Zonkara'ya", true, noOther, names)) // no name of the pack
        assertFalse(engine.keepsAsTyped("Ankara'ya", true, noOther, meant(FixRule.KEYBOARD))) // a rule without names says nothing
    }

    @Test
    fun aCapitalTakenBackBehindATypedMarkIsLeftAlone() {
        val engine = engine()
        assertEquals("Ankara'ya", engine.written("ankara'ya"))
        engine.leaveAlone("ankara'ya")
        assertTrue(engine.isLeftAlone("Ankara'ya"))
        assertNull(engine.written("ankara'ya"))
        assertTrue(engine.keepsAsTyped("ankara'ya", true, noOther, meant(FixRule.KEYBOARD.withNames())))
        assertEquals("Ankara'ya", engine.written("ankaraya")) // the joined letters are another word to the table
        engine.forget("ankara'ya")
        assertEquals("Ankara'ya", engine.written("ankara'ya"))
    }

    @Test
    fun theUsersFormsOfANameComeFirst() {
        val engine = engine()
        val before = engine.bar("ankara")
        assertTrue(before.indexOf("Ankara'ya") < before.indexOf("Ankara'da"))
        repeat(2) { engine.learn("Ankara'da", true, noOther) }
        val after = engine.bar("ankara")
        assertTrue(after.indexOf("Ankara'da") < after.indexOf("Ankara'ya"))
        assertEquals("Ankara", after.first()) // the name the space is going to write keeps its place
        assertEquals("Ankara'da", engine.bar("ankara'").first())
        engine.forget("Ankara'da")
        assertEquals(before, engine.bar("ankara"))
    }

    @Test
    fun aWordWithTheMarkThatIsNoNameFormIsNotLearned() {
        val engine = engine()
        val changes = engine.changes
        engine.learn("merge'i", true, noOther)
        engine.learn("Ankara'lar", true, noOther)
        engine.leaveAlone("merge'i")
        assertEquals(changes, engine.changes)
    }

    @Test
    fun aLearnedFormIsTakenBackWithinTheMinute() {
        val engine = engine()
        engine.learn("Ankara'da", true, noOther)
        engine.learn("Ankara'da", true, noOther)
        engine.unlearn("Ankara'da")
        val bar = engine.bar("ankara")
        assertTrue(bar.indexOf("Ankara'ya") < bar.indexOf("Ankara'da"))
    }

    @Test
    fun aNamesFormTeachesNoStemAndIsNoTopWord() {
        val engine = engine()
        repeat(3) { engine.learn("Ankara'da", true, { it == "ankara" }) }
        assertEquals(emptyList(), engine.topWords(5))
        // "ankara" was not taught as a stem: its plural is still no word the engine knows.
        assertFalse(engine.knows("ankaralar"))
    }

    @Test
    fun aJoinedSpellingLearnedBeforeIsNotOffered() {
        val engine = engine()
        repeat(3) { engine.learn("ankaraya", true, noOther) } // what every phone learned before names were read
        assertEquals("Ankara'ya", engine.written("ankaraya"))
        assertFalse("ankaraya" in engine.bar("ankar"))
        assertTrue("Ankara'ya" in engine.bar("ankara"))
        // Under a rule without names the user's word is offered as before.
        assertTrue("ankaraya" in engine.bar("ankar", FixRule.KEYBOARD))
    }

    @Test
    fun aStepOfATaughtStemThatTheRuleWritesAsANameIsNotOffered() {
        // A phone used before names were read, with English added: its list has "Ankara", so "ankara" was taught as a stem.
        val knowsAnkara: (String) -> Boolean = { it == "ankara" }
        val engine = engine()
        repeat(2) { engine.learn("ankaraya", true, knowsAnkara) }
        // Without names the bar goes on with the stem's step; a short bar, so that nothing is pushed out of it.
        assertEquals(listOf("ankaraya"), engine.ask("ankaray", FixRule.KEYBOARD, isOtherWord = knowsAnkara).suggestions.map { it.text })
        val bar = engine.ask("ankaray", isOtherWord = knowsAnkara, isOtherSmallWord = noOther).suggestions.map { it.text }
        assertTrue("Ankara'ya" in bar, bar.toString())
        assertTrue(bar.none { it.startsWith("ankara") }, bar.toString())
        assertEquals("Ankara'ya", engine.ask("ankaraya", isOtherWord = knowsAnkara, isOtherSmallWord = noOther).clearFix()?.text)
    }

    @Test
    fun textWithTheMarkThatIsAWordOfAnotherLanguageHasNoName() {
        val english: (String) -> Boolean = { it == "can't" || it == "can" || it == "he'd" || it == "he" }
        val engine = engine()
        assertNull(engine.ask("can't", isOtherWord = english).clearFix())
        assertTrue(engine.ask("can't", isOtherWord = english).suggestions.none { it.text.startsWith("Can'") })
        assertEquals("Can'ın", engine.ask("can'ın", isOtherWord = english).clearFix()?.text)
        // "he'd" begins a form of a name "He" ("He'de"); as a word of English it is left to English.
        val withHe = engine(NamePack.names + Name("he", "He", 50, false))
        assertTrue(withHe.ask("he'd", isOtherWord = noOther).suggestions.any { it.text.startsWith("He'") })
        assertTrue(withHe.ask("he'd", isOtherWord = english).suggestions.none { it.text.startsWith("He'") })
        assertEquals("He'de", withHe.ask("he'de", isOtherWord = english).clearFix()?.text)
        assertNull(withHe.ask("he'de", isOtherWord = { it == "he'de" }).clearFix())
    }

    @Test
    fun whatTheRuleWritesIsANameForm() {
        val engine = engine()
        for (word in listOf("Ankara", "Ankara'ya", "Ahmetler", "Can'ın", "İstanbul'a", "ANKARA'YA")) assertTrue(engine.isNameForm(word), word)
        for (word in listOf("ankara", "ankara'ya", "Ankaraya", "Ankara'lar", "Can", "masa", "merge'i", "Ankara'", "Ankara'ya'")) assertFalse(engine.isNameForm(word), word)
        assertFalse(engineOf(NamePack.packWithoutNames()).isNameForm("Ankara"))
    }

    @Test
    fun aNamesFormEndsTheWordAsOftenAsItsChainDoes() {
        val engine = engine()
        assertEquals(1.0, engine.endShare("Ankara'ya"), 0.001)          // nothing is built on it
        assertEquals(300.0 / 360.0, engine.endShare("Ankara'da"), 0.001) // "Ankara'daki" goes on
        assertTrue(engine.endShare("Ankara") in 0.4..0.6)                // the name alone against all its chains
        assertEquals(0.0, engine.endShare("Ankara'd"), 0.001)
        assertEquals(0.0, engine.endShare("ankara"), 0.001)             // not as the rule writes it: no name's form
        assertEquals(0.0, engineOf(NamePack.packWithoutNames()).endShare("Ankara'ya"), 0.001)
    }

    @Test
    fun aNamesFormEndsTheWordMoreOrLessOftenForItsUser() {
        val engine = engine()
        val general = engine.endShare("Ankara'da")
        engine.spaceWasWrong("Ankara'da")
        assertTrue(engine.endShare("Ankara'da") < general)
        val other = engine()
        repeat(3) { other.learn("Ankara'da", true, noOther) }
        assertTrue(other.endShare("Ankara'da") > general)
    }

    @Test
    fun aFormWithTheMarkContinuesItsName() {
        val engine = engine()
        val names = meant(FixRule.KEYBOARD.withNames())
        assertTrue(engine.continues("Ankara", "Ankara'ya", true, noOther, names))
        assertTrue(engine.continues("Ankara'da", "Ankara'daki", true, noOther, names))
        assertFalse(engine.continues("Ankara", "Ahmet'in", true, noOther, names))
        assertFalse(engine.continues("Ankara", "Ankara'ya", true, noOther)) // without the rule, as before
    }
}
