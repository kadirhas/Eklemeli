package suffixchain.engine

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Typing on a keyboard that has no keys for some letters of the pack's language: the plain
 * letters are read as those letters. Every word here is made up.
 */
class PlainTypingTest {
    private val turkish = mapOf('c' to "ç", 'g' to "ğ", 'i' to "ı", 'o' to "ö", 's' to "ş", 'u' to "ü")
    private val english = setOf("cop", "gun", "sure", "branch", "kin")
    private val isEnglish: (String) -> Boolean = { it in english }

    private fun engineOf(entries: List<PackEntry>, rule: StemRule? = null) =
        PersonalEngine(SuffixEngine(LanguagePack.of("tr", entries, rule), EngineOptions(slots = 6)), slots = 6, clock = { 0L })

    private fun words(words: Array<out Pair<String, Long>>) = words.map { PackEntry(it.first, emptyList(), it.first, it.second) }

    private fun packOf(vararg words: Pair<String, Long>) = engineOf(words(words))

    /** The pack with a stem rule and class chains, and [words] beside it. */
    private fun stemPackWith(vararg words: Pair<String, Long>) = engineOf(StemPack.entries + words(words), StemPack.rule)

    /** What a keyboard with a key for every letter tells the engine: guesses from taps, nothing to restore. */
    private fun meant(rule: FixRule, vararg at: Pair<Int, List<LetterGuess>>) = object : Meant {
        private val byIndex = mapOf(*at)
        override fun at(index: Int, typed: Char) = byIndex[index] ?: emptyList()
        override val rule = rule
    }

    /** A US keyboard: no tap speaks for another key, and the six Turkish letters have none. */
    private fun us(rule: FixRule = FixRule.PLAIN, keptLetters: Int = 0, vararg at: Pair<Int, List<LetterGuess>>) = object : Meant {
        private val byIndex = mapOf(*at)
        override fun at(index: Int, typed: Char) = byIndex[index] ?: emptyList()
        override val rule = rule
        override val keptLetters = keptLetters
        override fun restoresOf(typed: Char) = if (rule.restores) turkish[typed] ?: "" else ""
    }

    private fun guess(letter: Char, support: Double) = listOf(LetterGuess(letter, support))

    private fun PersonalEngine.ask(typed: String, meant: Meant) = suggest(typed, true, isEnglish, meant)

    @Test
    fun plainLettersBeginTheRestoredWord() {
        val engine = packOf("öğrendim" to 900, "öğrenci" to 700, "öğretmen" to 500)
        val answer = engine.ask("ogr", us())
        assertEquals(PersonalEngine.Source.RESTORED, answer.source)
        assertEquals(listOf("öğrendim", "öğrenci", "öğretmen"), answer.suggestions.map { it.text })
        assertNull(answer.clearFix()) // "öğr" is no word
        assertEquals(listOf("öğrendim", "öğrenci", "öğretmen"), engine.ask("o", us()).suggestions.map { it.text })
    }

    @Test
    fun theSpaceWritesTheRestoredWord() {
        val engine = packOf("yapacaklarından" to 170, "yapacak" to 9000)
        val answer = engine.ask("yapacaklarindan", us())
        assertTrue(answer.restored)
        assertEquals("yapacaklarından", answer.clearFix()?.text)
        assertEquals(setOf(Change.RESTORED), answer.fixes[0].changes)
        assertEquals(0, answer.fixes[0].changed)
        assertEquals(170, answer.fixes[0].count)
        assertTrue(answer.fixes[0].held)
    }

    @Test
    fun ofTwoReadingsTheFarMoreCommonIsWritten() {
        val engine = packOf("isi" to 10, "işi" to 900, "ısı" to 20, "oldu" to 370, "öldü" to 60, "on" to 50, "ön" to 100)
        val isi = engine.ask("isi", us())
        assertEquals("işi", isi.clearFix()?.text)
        assertEquals(listOf("işi", "ısı"), isi.fixes.map { it.text })
        assertEquals(10, isi.typedCount)
        val oldu = engine.ask("oldu", us())
        assertNull(oldu.clearFix())
        assertEquals("öldü", oldu.fixes[0].text)
        assertEquals(PersonalEngine.Source.PACK, oldu.source)
        assertTrue("öldü" in oldu.suggestions.map { it.text })
        assertNull(engine.ask("on", us()).clearFix()) // 100 is not 3 times 50
        assertEquals("ön", engine.ask("on", us(FixRule.PLAIN.copy(restoreMargin = 2.0))).clearFix()?.text)
        assertNull(packOf("işi" to 900, "ısı" to 400).ask("isi", us()).clearFix())
    }

    @Test
    fun theBarHoldsTheContinuationsOfAllReadings() {
        val engine = packOf("oldu" to 370, "olur" to 200, "öldü" to 60, "ölüm" to 300)
        assertEquals(listOf("oldu", "ölüm", "olur", "öldü"), engine.ask("ol", us()).suggestions.map { it.text })
    }

    @Test
    fun aReadingKeepsTheOrderOfItsOwnSuggestions() {
        // One reading: the bar is the one a keyboard with the letters shows for them, led by
        // the restored word itself where the letters are one.
        val engine = stemPackWith()
        val withLetters = engine.ask("gönder", meant(FixRule.KEYBOARD)).suggestions.map { it.text }
        assertTrue(withLetters.size >= 3)
        assertEquals((listOf("gönder") + withLetters).take(6), engine.ask("gonder", us()).suggestions.map { it.text })
        assertEquals(engine.ask("gö", meant(FixRule.KEYBOARD)).suggestions.map { it.text }, engine.ask("go", us()).suggestions.map { it.text })
    }

    @Test
    fun aWordOfAnotherLanguageIsRestoredOnlyInASentenceOfThePack() {
        val engine = packOf("gün" to 5000)
        val start = engine.suggest("gun", true, isEnglish, us(), packSentence = false)
        assertTrue(start.offerOnly)
        assertNull(start.clearFix())
        assertEquals("gün", start.fixes[0].text)
        assertEquals("gün", start.suggestions[0].text)
        assertEquals("gün", engine.suggest("gun", true, isEnglish, us(), packSentence = true).clearFix()?.text)
    }

    @Test
    fun whichLanguageTheKeyboardTakesTheSentenceForDoesNotHoldARestoreBack() {
        // Only a word of another language outside a sentence of the pack's language stays.
        val engine = packOf("gün" to 5000, "öğrendim" to 900)
        assertEquals("öğrendim", engine.suggest("ogrendim", false, isEnglish, us()).clearFix()?.text)
        assertNull(engine.suggest("gun", false, isEnglish, us()).clearFix())
        assertEquals(listOf("öğrendim"), engine.suggest("ogr", false, isEnglish, us()).suggestions.map { it.text })
    }

    @Test
    fun aGuessBySpellingAloneComesAfterTheFormsOfAReading() { // "cop" is English and could carry "-u"
        // The steps guessed for "cop" are scored by how often a step is taken at all, the forms of
        // "çöp" by how often each is written: the two numbers do not compare, and a word nobody
        // wrote must not take a place from one the pack counts.
        val engine = stemPackWith("çöp" to 50, "çöpü" to 40, "çöpe" to 30, "çöpler" to 10)
        val guessed = engine.suggest("cop", true, isEnglish, meant(FixRule.KEYBOARD)).suggestions.map { it.text }
        assertTrue(guessed.isNotEmpty() && guessed.all { it.startsWith("cop") }, guessed.toString()) // as today
        val bar = engine.suggest("cop", true, isEnglish, us(), packSentence = true).suggestions.map { it.text }
        assertEquals(listOf("çöp", "çöpü", "çöpe", "çöpler"), bar.take(4))
        assertTrue(bar.drop(4).all { it in guessed }, bar.toString())
        assertTrue(bar.size > 4, bar.toString()) // the guessed steps still fill what is left
    }

    @Test
    fun aReadingBySpellingAloneYields() { // "cop" is English and could carry "-u"
        val engine = stemPackWith("çöpü" to 4000)
        assertTrue(engine.keepsAsTyped("copu", true, isEnglish)) // as today: read as "cop" with a suffix
        assertNull(engine.suggest("copu", true, isEnglish, meant(FixRule.KEYBOARD)).clearFix())
        assertEquals("çöpü", engine.suggest("copu", true, isEnglish, us(), packSentence = true).clearFix()?.text)
    }

    @Test
    fun whatWasLearnedFromPlainTypingDoesNotHoldARestoreBack() {
        val engine = stemPackWith("çöpü" to 4000)
        repeat(3) { engine.learn("copu", true, isEnglish) } // an own word, and "cop" a taught stem
        assertEquals("çöpü", engine.suggest("copu", true, isEnglish, us(), packSentence = true).clearFix()?.text)
        assertFalse("copu" in engine.suggest("cop", true, isEnglish, us()).suggestions.map { it.text })
        assertTrue("copu" in engine.suggest("cop", true, isEnglish).suggestions.map { it.text }) // without restores as before
    }

    @Test
    fun anOwnWordThatIsNotRestoredIsStillOffered() {
        val engine = packOf("gün" to 5000, "öğrendim" to 900)
        repeat(2) { engine.learn("gunther", true, isEnglish) } // no reading with restored letters is a word
        assertEquals("gunther", engine.ask("gun", us()).suggestions[0].text)
    }

    @Test
    fun aRestoreTakenBackIsLeftAlone() {
        val engine = packOf("işi" to 900, "isi" to 10)
        engine.leaveAlone("isi")
        val answer = engine.ask("isi", us())
        assertFalse(answer.restored)
        assertTrue(answer.fixes.isEmpty())
        assertNull(answer.clearFix())
    }

    @Test
    fun aWordOfTheKeyboardsOwnListIsRestoredToo() {
        val engine = packOf("şimdi" to 480000)
        assertEquals("şimdi", engine.suggest("simdi", true, isEnglish, us(), inDictionary = true).clearFix()?.text)
    }

    @Test
    fun lettersOfATappedFormAreNotRestored() {
        val engine = packOf("olduğu" to 800, "öldüğü" to 900, "öğrendiğimiz" to 50)
        assertEquals("olduğu", engine.ask("oldugu", us(keptLetters = 4)).clearFix()?.text)
        assertEquals("öğrendiğimiz", engine.ask("öğrendigimiz", us(keptLetters = 7)).clearFix()?.text)
        assertNull(engine.ask("oldugu", us()).clearFix()) // nothing tapped: 900 is not 3 times 800
    }

    @Test
    fun aLetterTypedByLongPressStays() {
        assertEquals("öğrendim", packOf("öğrendim" to 900, "ogrendim" to 1).ask("ögrendim", us()).clearFix()?.text)
    }

    @Test
    fun capitalsAreReadByThePacksRules() {
        val engine = packOf("ışık" to 60)
        for (typed in listOf("İsik", "Isik", "ISIK", "isik")) assertEquals("ışık", engine.ask(typed, us()).clearFix()?.text, typed)
    }

    @Test
    fun withNothingToRestoreEveryAnswerIsTodays() {
        val engine = PersonalEngine(StemPack.engine(), slots = 6, clock = { 0L })
        val taps = arrayOf(2 to guess('p', 0.5), 6 to guess('ı', 0.4))
        fun same(typed: String, today: PersonalEngine.Answer, now: PersonalEngine.Answer) {
            assertEquals(today.source, now.source, typed)
            assertEquals(today.suggestions, now.suggestions, typed)
            assertEquals(today.fixes.map { listOf(it.text, it.count, it.support, it.changes, it.changed, it.held) },
                now.fixes.map { listOf(it.text, it.count, it.support, it.changes, it.changed, it.held) }, typed)
            assertEquals(today.clearFix()?.text, now.clearFix()?.text, typed)
            assertEquals(listOf(today.unknownTail, today.startIsKnown, today.typedIsWord, today.typedCount),
                listOf(now.unknownTail, now.startIsKnown, now.typedIsWord, now.typedCount), typed)
            assertFalse(now.restored, typed)
            assertFalse(now.offerOnly, typed)
        }
        for (typed in listOf("yap", "yapacak", "gönder", "zzz", "yaoacak", "branchi", "kin", "yapacai", "ya", "y")) {
            // a rule that restores, on a keyboard that lacks nothing
            same(typed, engine.ask(typed, meant(FixRule.KEYBOARD, *taps)), engine.ask(typed, meant(FixRule.PLAIN, *taps)))
            // a keyboard that lacks letters, under a rule that does not restore
            same(typed, engine.ask(typed, meant(FixRule.KEYBOARD, *taps)), engine.ask(typed, us(FixRule.KEYBOARD, 0, *taps)))
        }
        // and letters that cannot be restored to anything known get the answer of today
        for (typed in listOf("yap", "yapacak", "zzz", "yaoacak", "kin")) {
            same(typed, engine.ask(typed, meant(FixRule.KEYBOARD, *taps)), engine.ask(typed, us(FixRule.PLAIN, 0, *taps)))
        }
    }

    @Test
    fun aLongWordOfRestorableLettersStaysFast() {
        val typed = "ogusucigo".repeat(5).take(40)
        // Words that share their start with the typed letters, restored here and there.
        val random = Random(7)
        val made = (0 until 200).map {
            val start = typed.take(2 + random.nextInt(39))
            start.map { letter -> turkish[letter]?.takeIf { random.nextBoolean() }?.get(0) ?: letter }.joinToString("")
        }.distinct()
        val engine = engineOf(StemPack.entries + made.map { PackEntry(it, emptyList(), it, 5) } +
            PackEntry("öğüşüçığö".repeat(5).take(40), emptyList(), "öğüşüçığö".repeat(5).take(40), 500), StemPack.rule)
        assertEquals("öğüşüçığö".repeat(5).take(40), engine.ask(typed, us()).clearFix()?.text)
        repeat(50) { engine.ask(typed, us()) }
        val times = (0 until 50).map {
            val start = System.nanoTime()
            engine.ask(typed, us())
            System.nanoTime() - start
        }.sorted()
        assertTrue(times[25] < 20_000_000, "median ${times[25] / 1e6} ms")
    }

    // ---- plain letters with a wrong key --------------------------------------------------------

    private val oneWrong = FixRule.PLAIN.copy(twoWrongFrom = Int.MAX_VALUE, threeWrongFrom = Int.MAX_VALUE)

    @Test
    fun plainLettersAndAWrongKeyAreReadTogether() {
        val engine = packOf("öğrendim" to 13000)
        val typed = us(FixRule.PLAIN, 0, 3 to guess('e', 0.5)) // "w" touched near "e"
        val answer = engine.ask("ogrwndim", typed)
        assertEquals(PersonalEngine.Source.CORRECTED, answer.source)
        assertFalse(answer.restored)
        assertEquals("öğrendim", answer.clearFix()?.text)
        assertEquals(setOf(Change.RESTORED, Change.NEIGHBOUR), answer.fixes[0].changes)
        assertEquals(1, answer.fixes[0].changed)
        assertEquals(0.5, answer.fixes[0].support, 1e-9)
        // a keyboard with the letters gets no such fix from the same taps
        assertNull(engine.ask("ogrwndim", meant(FixRule.KEYBOARD, 3 to guess('e', 0.5))).clearFix())
    }

    @Test
    fun aWrongKeyBesideThePlainKeyOfALetterTheKeyboardLacksIsReadAsThatLetter() {
        val engine = packOf("yaptım" to 9000)
        val typed = us(FixRule.PLAIN, 0, 4 to guess('i', 0.5)) // "u" touched near "i", the key for "ı" too
        val answer = engine.ask("yaptum", typed)
        assertEquals(PersonalEngine.Source.CORRECTED, answer.source)
        assertEquals("yaptım", answer.clearFix()?.text)
        assertEquals(setOf(Change.RESTORED, Change.NEIGHBOUR), answer.fixes[0].changes)
        assertEquals(1, answer.fixes[0].changed)
        assertEquals(0.5, answer.fixes[0].support, 1e-9)
        // a keyboard with the letters reads the same tap as "i" and nothing else
        assertNull(engine.ask("yaptum", meant(FixRule.KEYBOARD, 4 to guess('i', 0.5))).clearFix())
        // and inside a tapped form no letter is restored, beside a wrong key or not
        assertNull(engine.ask("yaptum", us(FixRule.PLAIN, 6, 4 to guess('i', 0.5))).clearFix())
    }

    @Test
    fun restoredLettersDoNotUseUpTheWrongLettersAWordMayHave() {
        val engine = packOf("görüşürüz" to 5000)
        assertEquals(1, oneWrong.mostWrong(9))
        val answer = engine.ask("gorusutuz", us(oneWrong, 0, 6 to guess('r', 0.5))) // four restored letters and one wrong
        assertEquals("görüşürüz", answer.clearFix()?.text)
        assertEquals(1, answer.fixes[0].changed)
    }

    @Test
    fun withoutSupportFromTheTapAWrongKeyIsNotFixedBesideRestores() {
        val answer = packOf("görüşürüz" to 10).ask("gorusutuz", us(oneWrong, 0, 6 to guess('r', 1e-6)))
        assertEquals("görüşürüz", answer.fixes[0].text) // offered
        assertNull(answer.clearFix()) // the floor of 0.5
    }

    @Test
    fun besideAWrongKeyTheLettersOfATappedFormStayToo() {
        val engine = packOf("öldüğünü" to 900, "olduğunu" to 800)
        val wrong = 7 to guess('ü', 0.5)
        assertEquals("öldüğünü", engine.ask("oldugunı", us(oneWrong, 0, wrong)).clearFix()?.text)
        assertTrue(engine.ask("oldugunı", us(oneWrong, 4, wrong)).fixes.isEmpty())
    }

    @Test
    fun aWordWhoseRestoreWasTakenBackGetsNoRestoreBesideAWrongKeyEither() {
        val engine = packOf("öğrendim" to 13000)
        engine.leaveAlone("ogrwndim")
        assertTrue(engine.ask("ogrwndim", us(FixRule.PLAIN, 0, 3 to guess('e', 0.5))).fixes.isEmpty())
    }

    @Test
    fun aWordThatWouldBeRestoredIsNotKeptAsTyped() {
        val engine = stemPackWith("çöpü" to 4000)
        assertTrue(engine.keepsAsTyped("copu", true, isEnglish)) // as today
        assertFalse(engine.keepsAsTyped("copu", true, isEnglish, us(), packSentence = true))
        repeat(2) { engine.learn("copu", true, isEnglish) }
        assertTrue(engine.keepsAsTyped("copu", true, isEnglish)) // as today
        assertFalse(engine.keepsAsTyped("copu", true, isEnglish, us(), packSentence = true))
        engine.leaveAlone("copu")
        assertTrue(engine.keepsAsTyped("copu", true, isEnglish, us(), packSentence = true))
        assertTrue(engine.keepsAsTyped("branchten", true, isEnglish, us())) // nothing to restore: as today
        assertFalse(engine.keepsAsTyped("zzz", true, isEnglish, us()))
    }

    @Test
    fun aWordThatIsOnlyOfferedARestoreIsKeptAsToday() {
        val engine = stemPackWith("gün" to 5000, "öldü" to 60, "oldu" to 370)
        // a word of another language at the start of a sentence, and a word the pack counts more often
        for (word in listOf("gun", "oldu")) {
            assertEquals(engine.keepsAsTyped(word, true, isEnglish), engine.keepsAsTyped(word, true, isEnglish, us()), word)
        }
        // a rule that does not restore: as today
        engine.leaveAlone("gun")
        assertEquals(engine.keepsAsTyped("gun", true, isEnglish), engine.keepsAsTyped("gun", true, isEnglish, us(FixRule.KEYBOARD)))
    }

    @Test
    fun aDigitOrAQuoteBesideRestorableLetters() {
        val engine = packOf("gün" to 5000, "öğrendim" to 900)
        for (typed in listOf("gun2", "ogrendim'", "2gun", "o", "")) {
            assertEquals(engine.ask(typed, meant(FixRule.KEYBOARD)).clearFix()?.text, engine.ask(typed, us()).clearFix()?.text, typed)
        }
    }

    @Test
    fun aDigitTouchedForALetterIsFixedBesideRestoredLetters() {
        val engine = packOf("sarhoştu" to 4000)
        fun five(support: Double) = 6 to listOf(LetterGuess('t', support, Change.DIGIT))
        // the "5" touched at its lower edge, over the "t"
        val answer = engine.ask("sarhos5u", us(FixRule.PLAIN, 0, five(0.5)))
        assertEquals("sarhoştu", answer.clearFix()?.text)
        assertEquals(setOf(Change.RESTORED, Change.DIGIT), answer.fixes[0].changes)
        assertEquals(1, answer.fixes[0].changed)
        // a keyboard with the letters has no word for these letters, whatever the tap says
        assertNull(engine.ask("sarhos5u", meant(FixRule.KEYBOARD, five(0.5))).clearFix())
        // and a "5" that no tap speaks against stays a digit
        assertNull(engine.ask("sarhos5u", us()).clearFix())
    }

    @Test
    fun aWordLeftAloneThatHasNothingToRestoreIsKeptAsToday() {
        val engine = packOf("yalan" to 5000, "işi" to 900)
        engine.leaveAlone("yalam")
        engine.leaveAlone("isi")
        val today = engine.keepsAsTyped("yalam", true, isEnglish)
        assertFalse(today)
        // a keyboard that has every letter, asked under the rule that restores: nothing is handed over
        assertEquals(today, engine.keepsAsTyped("yalam", true, isEnglish, meant(FixRule.PLAIN)))
        // a plain keyboard, and a word with no letter it could restore
        assertEquals(today, engine.keepsAsTyped("yalam", true, isEnglish, us()))
        // letters of a tapped form are not restored either
        assertEquals(engine.keepsAsTyped("isi", true, isEnglish), engine.keepsAsTyped("isi", true, isEnglish, us(FixRule.PLAIN, 3)))
        // a word whose restore was taken back is kept
        assertTrue(engine.keepsAsTyped("isi", true, isEnglish, us()))
    }

    @Test
    fun aCommonWordIsRestoredAlthoughItIsAWordOfAnotherLanguage() {
        val answer = packOf("gün" to 10_000).suggest("gun", true, isEnglish, us(), packSentence = false)
        assertFalse(answer.offerOnly)
        assertEquals("gün", answer.clearFix()?.text)
    }

    @Test
    fun aRarerWordOfAnotherLanguageStaysOutsideASentenceOfThePack() {
        val engine = packOf("gün" to 9_999)
        assertNull(engine.suggest("gun", true, isEnglish, us(), packSentence = false).clearFix())
        assertEquals("gün", engine.suggest("gun", true, isEnglish, us(), packSentence = true).clearFix()?.text)
    }

    @Test
    fun withoutTheNumberAWordOfAnotherLanguageAlwaysStays() {
        val rule = FixRule.PLAIN.copy(restoreOtherFrom = Long.MAX_VALUE)
        val answer = packOf("gün" to 1_000_000).suggest("gun", true, isEnglish, us(rule), packSentence = false)
        assertTrue(answer.offerOnly)
        assertNull(answer.clearFix())
    }

    @Test
    fun onlyThePacksCountMakesAWordCommon() {
        // One of the user's own words, written often, is no word of the pack: the other language's word stays.
        val engine = packOf("gel" to 100)
        repeat(3) { engine.learn("gün", true, isEnglish) }
        assertTrue(engine.suggest("gun", true, isEnglish, us(), packSentence = false).offerOnly)
    }

    private val birVir get() = packOf("vır" to 50, "bir" to 100_000)

    @Test
    fun aRestoredWordStandsAgainstAWrongKey() {
        val answer = birVir.suggest("vir", true, isEnglish, us(FixRule.PLAIN, 0, 0 to guess('b', 0.5)))
        assertTrue(answer.restored)
        assertEquals("bir", answer.clearFix()?.text)
        assertFalse(answer.fixes[0].isRestore)
        assertEquals(setOf(Change.NEIGHBOUR), answer.fixes[0].changes)
        assertTrue(answer.fixes.any { it.text == "vır" && it.isRestore })
    }

    @Test
    fun aCleanTapKeepsTheRestore() {
        assertEquals("vır", birVir.suggest("vir", true, isEnglish, us()).clearFix()?.text)
        // Below what the search looks at (0.2): as if the tap were clean.
        val faint = birVir.suggest("vir", true, isEnglish, us(FixRule.PLAIN, 0, 0 to guess('b', 0.19)))
        assertEquals("vır", faint.clearFix()?.text)
        assertEquals(1, faint.fixes.size)
    }

    @Test
    fun neitherIsWrittenWhenNeitherLeads() {
        // 200 × 0.5 = 100 against 50: ahead, not three times.
        val answer = packOf("vır" to 50, "bir" to 200).suggest("vir", true, isEnglish, us(FixRule.PLAIN, 0, 0 to guess('b', 0.5)))
        assertNull(answer.clearFix())
    }

    @Test
    fun aRestoreThatLeadsTheWrongKeyIsWritten() {
        val answer = packOf("kış" to 30_000, "kuş" to 1_000).suggest("kis", true, isEnglish, us(FixRule.PLAIN, 0, 1 to guess('u', 0.5)))
        assertEquals("kış", answer.clearFix()?.text)
        assertTrue(answer.fixes[0].isRestore)
        assertEquals(listOf("kış", "kuş"), answer.fixes.map { it.text })
    }

    @Test
    fun aWrongKeyThatLeadsNeedsWhatAStartNeeds() {
        // Ahead by score, but the tap says less than a fix for the start of a word needs (0.3).
        val answer = birVir.suggest("vir", true, isEnglish, us(FixRule.PLAIN, 0, 0 to guess('b', 0.25)))
        assertEquals("bir", answer.fixes[0].text)
        assertNull(answer.clearFix())
    }

    @Test
    fun aTypoThatBeginsAWordOnceRestoredIsFixed() {
        val engine = packOf("gün" to 5_000, "gübre" to 300)
        val answer = engine.suggest("gub", true, isEnglish, us(FixRule.PLAIN, 0, 2 to guess('n', 0.5)))
        assertEquals("gün", answer.clearFix()?.text)
        assertEquals(setOf(Change.NEIGHBOUR, Change.RESTORED), answer.fixes[0].changes)
        assertNull(engine.suggest("gub", true, isEnglish, us()).clearFix())
    }

    @Test
    fun theKeyBesideAPlainKeyIsReadAsTheLetterItStandsFor() {
        val engine = packOf("değil" to 9_000, "defile" to 40)
        val answer = engine.suggest("defil", true, isEnglish, us(FixRule.PLAIN, 0, 2 to guess('g', 0.5)))
        assertTrue(answer.startIsKnown)
        assertEquals("değil", answer.clearFix()?.text)
        // On a keyboard that lacks nothing the same tap finds no word, as today.
        assertNull(engine.suggest("defil", true, isEnglish, us(FixRule.KEYBOARD, 0, 2 to guess('g', 0.5))).clearFix())
    }

    @Test
    fun aWrongKeyIsNotLookedForInATappedForm() {
        val answer = birVir.suggest("vir", true, isEnglish, us(FixRule.PLAIN, 1, 0 to guess('b', 0.5)))
        assertEquals(listOf("vır"), answer.fixes.map { it.text })
    }

    @Test
    fun aWrongKeyIsLookedForOnlyWhereATypoFixIsToday() {
        val tap = us(FixRule.PLAIN, 0, 0 to guess('b', 0.5))
        // The sentence is not taken to be in the pack's language.
        assertEquals("vır", birVir.suggest("vir", false, isEnglish, tap).clearFix()?.text)
        // The keyboard's own list has the typed letters.
        assertEquals("vır", birVir.suggest("vir", true, isEnglish, tap, inDictionary = true).clearFix()?.text)
        // The user wrote the typed letters twice.
        val own = birVir.also { engine -> repeat(2) { engine.learn("vir", true, isEnglish) } }
        assertEquals("vır", own.suggest("vir", true, isEnglish, tap).clearFix()?.text)
        // A word of another language outside a sentence of the pack's language.
        val english = packOf("gün" to 20_000, "gül" to 900_000).suggest("gun", true, isEnglish, us(FixRule.PLAIN, 0, 2 to guess('l', 0.9)))
        assertEquals("gün", english.clearFix()?.text)
        assertEquals(listOf("gün"), english.fixes.map { it.text })
    }

    @Test
    fun aWordOfThePackWithAReadingIsNotLookedAtForAWrongKey() {
        val answer = packOf("kil" to 500, "kıl" to 100, "kul" to 900_000).suggest("kil", true, isEnglish, us(FixRule.PLAIN, 0, 1 to guess('u', 0.9)))
        assertEquals(listOf("kıl"), answer.fixes.map { it.text })
        assertNull(answer.clearFix())
    }

    @Test
    fun aWordIsGivenUpOnlyForARestore() {
        // "cop" is English and could carry "-u": "copu" is kept from the keyboard's own correction, as
        // on a keyboard with every key. A fix for a wrong key beside plain letters does not change that.
        val engine = stemPackWith("çöpük" to 5, "copy" to 9_000)
        val tap = us(FixRule.PLAIN, 0, 3 to guess('y', 0.5))
        val answer = engine.suggest("copu", true, isEnglish, tap)
        assertTrue(answer.restored)
        assertEquals("copy", answer.clearFix()?.text)
        assertTrue(engine.keepsAsTyped("copu", true, isEnglish, tap))
    }

    @Test
    fun aWordTheUserWroteWithItsLettersIsRestoredFromThenOn() {
        // Whoever writes a name with its letters twice has said how it is spelled; what plain
        // typing taught before says nothing against it.
        val engine = packOf("gel" to 100)
        repeat(5) { engine.learn("gokhan", true, isEnglish) }
        repeat(2) { engine.learn("gökhan", true, isEnglish) }
        assertEquals("gökhan", engine.suggest("gokhan", true, isEnglish, us()).clearFix()?.text)
    }

    @Test
    fun thePlainRuleWithoutNamesIsUnchanged() {
        val more = words(arrayOf("öğrendim" to 900L, "öğrenci" to 700L, "yapacaklarından" to 170L, "isi" to 10L, "işi" to 900L, "ısı" to 20L))
        fun engine(pack: LanguagePack) = PersonalEngine(SuffixEngine(pack, EngineOptions(slots = 6)), slots = 6, clock = { 0L })
        val with = engine(NamePack.pack(moreWords = more))
        val without = engine(NamePack.packWithoutNames(moreWords = more))
        fun told(answer: PersonalEngine.Answer) =
            listOf(answer.fixes.map { Triple(it.text, it.count, it.changes) }, answer.suggestions, answer.source, answer.clearFix()?.text, answer.restored)
        for (typed in listOf("ogr", "yapacaklarindan", "isi", "ankaraya", "istanbula", "ankara'yi", "ank")) {
            assertEquals(told(without.ask(typed, us())), told(with.ask(typed, us())), typed)
        }
        assertEquals("yapacaklarından", with.ask("yapacaklarindan", us()).clearFix()?.text)
        assertEquals("işi", with.ask("isi", us()).clearFix()?.text)
        // And with the names switched on, a word that only has restores is answered the same.
        assertEquals(told(with.ask("yapacaklarindan", us())), told(with.ask("yapacaklarindan", us(FixRule.PLAIN_NAMES))))
    }
}
