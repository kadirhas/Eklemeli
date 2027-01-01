package suffixchain.cli

import suffixchain.engine.EngineOptions
import suffixchain.engine.FixRule
import suffixchain.engine.LanguagePack
import suffixchain.engine.PackEntry
import suffixchain.engine.SuffixEngine
import suffixchain.engine.StemPack
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The made-up recording replayed through the engine, with a small pack. */
class ReplayTest {
    private val replay = Replay(StemPack.engine(), MadeUpReplay.sessions(), MadeUpReplay.tr, TurkishQ.partners)
    private val list = replay.cases

    private fun case(typed: String) = list.cases.first { it.sort == Sort.WHOLE && it.typed == typed }

    private val stockCase = case("yaptu")
    private val caseAskingAboutAStem = case("branchte")
    private val afterTappedForm = case("yapacaklar")
    private val withPopup = case("yaptı")

    @Test
    fun todaysRuleWritesWhatThePhoneWrote() {
        val outcome = replay.outcome(case("yaoacak"), FixRule.TAPS)
        assertEquals("yapacak", outcome.writes)
        assertEquals("yapacak", outcome.engineFix)
        assertNull(outcome.gap)
        assertNull(outcome.heldBy)
        assertTrue(outcome.nanos > 0)
    }

    @Test
    fun aWordTypedRightStaysUnderEveryRule() {
        for (rule in listOf(FixRule.TAPS, FixRule.ONE_LETTER, FixRule(margin = 1.0))) {
            assertEquals("yapacak", replay.outcome(case("yapacak"), rule).writes)
            assertEquals("gönderdim", replay.outcome(case("gönderdim"), rule).writes)
        }
    }

    @Test
    fun aWordTheEngineCannotFixIsLeft() {
        val o = replay.outcome(case("yapı5or"), FixRule.TAPS)
        assertEquals("yapı5or", o.writes)
        assertEquals(HeldBy.NO_CANDIDATE, o.heldBy)
        assertNull(o.gap)
    }

    @Test
    fun whatHeldTheMeantWordBack() {
        assertEquals(HeldBy.IN_DICTIONARY, replay.outcome(case("geldin"), FixRule.TAPS).heldBy)
        assertEquals(HeldBy.NO_CANDIDATE, replay.outcome(case("yaptıım"), FixRule.TAPS).heldBy)
        // "gömderdim" for "gönderdim": the m was touched in its middle, and the fix stays under the floor
        val rebuilt = list.cases.single { it.sort == Sort.REBUILT }
        assertEquals(HeldBy.FLOOR, replay.outcome(rebuilt, FixRule.TAPS).heldBy)
        assertEquals("gömderdim", replay.outcome(rebuilt, FixRule.TAPS).writes)
        // without a floor the same fix is written
        assertEquals("gönderdim", replay.outcome(rebuilt, FixRule.TAPS.let { FixRule(it.margin, 0.0, it.twoWrongFrom, it.threeWrongFrom) }).writes)
    }

    @Test
    fun heliBoardsOwnCorrectionIsTakenFromTheFile() {
        // without the keyboard's own correction a rule without a floor would write the engine's "yaptı"
        assertEquals("yaptı", assertNotNull(replay.outcome(stockCase, FixRule(margin = 1.0)).engineFix))
        assertEquals(stockCase.phoneWrote, replay.outcome(stockCase, FixRule(margin = 1.0)).writes)
        assertEquals("yaptın", replay.outcome(stockCase, FixRule.TAPS).writes)
    }

    @Test
    fun aStringTheFileNeverAnsweredIsAGap() = assertEquals(Gap.OTHER_LANGUAGE, replay.outcome(caseAskingAboutAStem, FixRule.TAPS).gap)

    private fun withList(vararg words: String) =
        Replay(StemPack.engine(), MadeUpReplay.sessions(), MadeUpReplay.tr, TurkishQ.partners, DictWords.asker(listOf(words.toSet())))

    @Test
    fun aWordListAnswersWhatTheFileNeverDid() {
        val withList = withList("branch")
        val outcome = withList.outcome(withList.cases.cases.first { it.typed == "branchte" }, FixRule.TAPS)
        assertNull(outcome.gap)
        assertTrue(outcome.byWordList)
        assertFalse(withList.outcome(withList.cases.cases.first { it.typed == "yapacak" }, FixRule.TAPS).byWordList)
        assertFalse(replay.outcome(caseAskingAboutAStem, FixRule.TAPS).byWordList)
    }

    @Test
    fun aWordListIsCheckedAgainstTheFilesOwnAnswers() {
        assertNull(replay.listAgrees)
        assertEquals(46, replay.answeredStrings)
        assertEquals(46, withList("branch").listAgrees)
        // the file says that "yapacak" is no word of another language
        assertEquals(45, withList("branch", "yapacak").listAgrees)
    }

    @Test
    fun theProofCountsTheLinesThatNeededAWordList() {
        val without = replay.proof()
        val with = withList("branch").proof()
        assertEquals(0, without.byWordList)
        assertTrue(with.byWordList > 0)
        assertEquals(without.decidable + with.byWordList, with.decidable)
        assertEquals(with.decidable, with.agree)
    }

    @Test
    fun keptLettersAndPopupLettersInACase() {
        assertEquals(afterTappedForm.typed, replay.outcome(afterTappedForm, FixRule.TAPS).writes)
        assertEquals("yaptı", replay.outcome(withPopup, FixRule.TAPS).writes)
    }

    @Test
    fun lettersOfATappedFormAreNotReplaced() {
        // "yaoacak" tapped as a form, then "lar" typed: the o belongs to the form and stays
        fun case(kept: Int): Case {
            val letters = "yaoacak".map { TypedLetter(it, -1, -1) } + afterTappedForm.letters.drop(7)
            return Case(Sort.REBUILT, 1, letters, kept, afterTappedForm.keys, null, null, null, "yapacaklar", Kind.NEIGHBOUR, tableAt = 0)
        }
        assertEquals("yaoacaklar", replay.outcome(case(7), FixRule.TAPS).writes)
        assertEquals("yapacaklar", replay.outcome(case(0), FixRule.TAPS).writes)
    }

    @Test
    fun theProofAgreesOnTheMadeUpRecording() {
        val p = replay.proof()
        assertEquals(p.withFix, p.withFixAgree)
        assertTrue(p.withFix >= 4, "lines with a fix: ${p.withFix}")
        assertEquals(p.decidable, p.agree)
        assertEquals(list.asked.size, p.lines)
        assertTrue(p.decidable < p.lines) // the word typed too fast asks about starts the file never answered
        assertTrue(p.causes.isEmpty(), p.causes.toString())
    }

    @Test
    fun aDisagreementIsCountedAndNamed() {
        // the same recording against an engine that lacks nothing but answers otherwise: a rule is not the phone's
        val lines = MadeUpReplay.lines.map { it.replace(""""fix":"yapacak"""", """"fix":"yapacaklar"""") }
        val other = Replay(StemPack.engine(), RecordingFile.read(lines.asSequence()), MadeUpReplay.tr, TurkishQ.partners).proof()
        assertTrue(other.withFixAgree < other.withFix)
        assertEquals(other.withFix - other.withFixAgree, other.causes.values.sum())
        assertTrue("unexplained" in other.causes, other.causes.toString())
    }

    @Test
    fun aCaseThePhoneAnsweredOtherwiseIsNotReproduced() {
        val lines = MadeUpReplay.lines.map { it.replace(""""fix":"yapacak"""", """"fix":"yapacaklar"""") }
        val other = Replay(StemPack.engine(), RecordingFile.read(lines.asSequence()), MadeUpReplay.tr, TurkishQ.partners)
        val case = other.cases.cases.first { it.sort == Sort.WHOLE && it.typed == "yaoacak" }
        assertEquals(Gap.NOT_REPRODUCED, other.outcome(case, FixRule.TAPS).gap)
        assertEquals(Gap.NOT_REPRODUCED, other.outcome(case, FixRule.ONE_LETTER).gap)
    }

    @Test
    fun aLearnedWordFollowsTheTableLines() {
        // the fix for "yaoacak" was taken back twice, each time the word was learned: the third time it stays
        val typedAgain = list.cases.filter { it.sort == Sort.WHOLE && it.typed == "yaoacak" }
        assertEquals(4, typedAgain.size)
        assertEquals(listOf("yapacak", "yapacak", "yapacak", "yaoacak"), typedAgain.map { replay.outcome(it, FixRule.TAPS).writes })
        assertNull(replay.outcome(typedAgain.last(), FixRule.TAPS).engineFix)
        // asked out of order, each case still gets the table as it was before it
        assertEquals("yapacak", replay.outcome(typedAgain.first(), FixRule.TAPS).writes)
    }

    @Test
    fun aWiderScatterMakesACentreTapSpeakForItsNeighbour() {
        val rebuilt = list.cases.single { it.sort == Sort.REBUILT }
        assertEquals("gömderdim", replay.outcome(rebuilt, FixRule.TAPS).writes)
        assertEquals("gönderdim", replay.outcome(rebuilt, FixRule.TAPS, spread = 0.6).writes)
    }

    // ---- a digit of the number row --------------------------------------------------------------

    /** The small pack with the word the digit case was meant as. */
    private val withTheWord = Replay(
        SuffixEngine(LanguagePack.of("tr", StemPack.entries + PackEntry("yapıyor", emptyList(), "yapıyor", 250), StemPack.rule), EngineOptions(slots = 6)),
        MadeUpReplay.sessions(), MadeUpReplay.tr, TurkishQ.partners,
    )

    @Test
    fun aDigitTouchedAtItsLowerEdgeIsFixedWithTheSwitch() {
        val case = withTheWord.cases.cases.first { it.typed == "yapı5or" }
        val today = withTheWord.outcome(case, FixRule.TAPS)
        assertEquals("yapı5or", today.writes)
        assertNull(today.engineFix)
        val outcome = withTheWord.outcome(case, FixRule.TAPS.copy(digits = true))
        assertEquals("yapıyor", outcome.engineFix)
        assertEquals("yapıyor", outcome.writes)
        assertNull(outcome.heldBy)
        assertNull(outcome.gap)
    }

    @Test
    fun theProofIsTheSameWithDigitKeysInThePicture() {
        val proof = withTheWord.proof()
        assertEquals(proof.decidable, proof.agree)
    }

    // ---- a letter typed for its partner ---------------------------------------------------------

    @Test
    fun aLetterMixUpIsFixedWithItsNumber() {
        // "yapti" typed for "yaptı", every key touched in its middle
        val letters = "yapti".map { letter -> afterTappedForm.keys.first { it.code == letter.code }.let { TypedLetter(letter, it.centreX, it.centreY) } }
        val case = Case(Sort.WHOLE, 0, letters, 0, afterTappedForm.keys, null, null, "yapti", "yaptı", Kind.MIX_UP)
        assertEquals("yapti", replay.outcome(case, FixRule.TAPS).writes)
        assertEquals(HeldBy.NO_CANDIDATE, replay.outcome(case, FixRule.TAPS).heldBy)
        assertEquals("yaptı", replay.outcome(case, FixRule.TAPS.copy(mixUpSupport = 0.1)).writes)
    }

    // ---- a letter too many ----------------------------------------------------------------------

    @Test
    fun aDoubledLetterIsDroppedWithItsNumbers() {
        val rule = FixRule.TAPS.copy(extraSupport = 0.05, extraNearSupport = 0.2, missingSupport = 0.02, lengthChangeFrom = 5)
        assertEquals("yaptıım", replay.outcome(case("yaptıım"), FixRule.TAPS).writes)
        val outcome = replay.outcome(case("yaptıım"), rule)
        assertEquals("yaptım", outcome.writes)
        assertNull(outcome.heldBy)
        // a word typed right stays
        assertEquals("gönderdim", replay.outcome(case("gönderdim"), rule).writes)
    }

    // ---- a typo that is a word itself -----------------------------------------------------------

    /** The small pack with a word and the much commoner word one key away from it. */
    private val withBothWords = Replay(
        SuffixEngine(
            LanguagePack.of(
                "tr", StemPack.entries + PackEntry("geldim", emptyList(), "geldim", 2000) + PackEntry("geldin", emptyList(), "geldin", 100), StemPack.rule,
            ),
            EngineOptions(slots = 6),
        ),
        MadeUpReplay.sessions(), MadeUpReplay.tr, TurkishQ.partners,
    )

    /** The word [typed] of the made-up recording, which ends in "n", its last key touched [share] of the way to the key of "m". */
    private fun towardsM(from: Replay, typed: String, share: Double): Case {
        val recorded = from.cases.cases.first { it.sort == Sort.WHOLE && it.typed == typed }
        val n = recorded.keys.first { it.code == 'n'.code }
        val m = recorded.keys.first { it.code == 'm'.code }
        val last = TypedLetter('n', (n.centreX + share * (m.centreX - n.centreX)).roundToInt(), n.centreY)
        return Case(
            recorded.sort, recorded.session, recorded.letters.dropLast(1) + last, 0, recorded.keys, recorded.facts, recorded.bar,
            recorded.phoneWrote, recorded.meant, recorded.kind, recorded.barSentence, recorded.packSentence, recorded.tableAt,
        )
    }

    private val wordRule = FixRule.TAPS.copy(wordSupport = 0.3, wordTimes = 5.0)

    @Test
    fun aWordTouchedAtTheBorderOfAMuchCommonerWordIsOfferedWithItsNumbers() {
        val case = towardsM(withBothWords, "geldin", 0.48)
        // today the keyboard hands no touch points over for a word its dictionaries have
        val today = withBothWords.outcome(case, FixRule.TAPS)
        assertEquals("geldin", today.writes)
        assertNull(today.engineFix)
        assertEquals(emptyList(), today.wordFixes)
        val outcome = withBothWords.outcome(case, wordRule)
        // the engine names the word; the space leaves the typed one, and the bar offers the other
        assertEquals("geldim", outcome.engineFix)
        assertEquals("geldin", outcome.writes)
        assertEquals(listOf("geldim"), outcome.wordFixes)
        assertEquals(HeldBy.OFFERED_ONLY, outcome.heldBy)
    }

    @Test
    fun aFixForAWordTheTapDoesNotSpeakForStronglyIsOfferedAndNotWritten() {
        val offered = withBothWords.outcome(towardsM(withBothWords, "geldin", 0.48), wordRule.copy(wordSupport = 0.8))
        assertEquals("geldin", offered.writes)
        assertNull(offered.engineFix)
        assertEquals(listOf("geldim"), offered.wordFixes)
        assertEquals(HeldBy.WORD_SUPPORT, offered.heldBy)
    }

    @Test
    fun aWordTouchedInItsMiddleOrNotMuchRarerIsOfferedNothing() {
        assertEquals(emptyList(), withBothWords.outcome(towardsM(withBothWords, "geldin", 0.0), wordRule).wordFixes)
        val notOftenEnough = withBothWords.outcome(towardsM(withBothWords, "geldin", 0.48), wordRule.copy(wordTimes = 30.0))
        assertEquals(emptyList(), notOftenEnough.wordFixes)
        assertEquals("geldin", notOftenEnough.writes)
    }

    @Test
    fun aDictionaryWordThePackLacksStaysUnderAWordRule() {
        // the pack has "yaptım" and not "yaptın", which the keyboard's dictionaries have
        val case = towardsM(replay, "yaptın", 0.48)
        val outcome = replay.outcome(case, wordRule)
        assertEquals("yaptın", outcome.writes)
        assertNull(outcome.engineFix)
        assertEquals(HeldBy.IN_DICTIONARY, outcome.heldBy)
    }

    // ---- the conditions that held known misses back ------------------------------------------------

    @Test
    fun aMissHeldByTheBarsLanguageIsFixedWithItsSwitch() {
        val recorded = list.cases.first { it.sort == Sort.WHOLE && it.typed == "yaoacak" }
        assertEquals("yapacak", replay.outcome(recorded, FixRule.TAPS).writes)
        // the same touches under a bar of another language
        val case = Case(
            recorded.sort, recorded.session, recorded.letters, 0, recorded.keys, null, null, "yaoacak", "yapacak", Kind.NEIGHBOUR,
            barSentence = false, tableAt = recorded.tableAt,
        )
        assertEquals("yaoacak", replay.outcome(case, FixRule.TAPS).writes)
        assertEquals(HeldBy.BAR_LANGUAGE, replay.outcome(case, FixRule.TAPS).heldBy)
        val outcome = replay.outcome(case, FixRule.TAPS.copy(otherSentences = true))
        assertEquals("yapacak", outcome.writes)
        assertNull(outcome.heldBy)
    }

    @Test
    fun twoLettersAreHeldByTheirLengthUntilTheSwitch() {
        // "vr" for "ve", the r touched nearly at the border of the e
        val keys = afterTappedForm.keys
        fun key(letter: Char) = keys.first { it.code == letter.code }
        val r = TypedLetter('r', (key('r').centreX + 0.48 * (key('e').centreX - key('r').centreX)).roundToInt(), key('r').centreY)
        val case = Case(Sort.WHOLE, 0, listOf(TypedLetter('v', key('v').centreX, key('v').centreY), r), 0, keys, null, null, "vr", "ve", Kind.NEIGHBOUR)
        assertEquals("vr", replay.outcome(case, FixRule.TAPS).writes)
        assertEquals(HeldBy.TOO_SHORT, replay.outcome(case, FixRule.TAPS).heldBy)
        assertEquals("ve", replay.outcome(case, FixRule.TAPS.copy(shortest = 2)).writes)
    }

    // ---- found by the review of the branch ----------------------------------------------------------

    @Test
    fun theProofComparesWhatTheSpaceWritesWithWhatThePhoneWrote() {
        val proof = replay.proof()
        // every whole word that ended at a separator; the two words the bench cannot decide are left out
        val ended = list.cases.count { it.sort == Sort.WHOLE && it.wroteIsRecorded }
        assertTrue(ended >= 15, "$ended")
        assertTrue(proof.words in 1..ended)
        assertEquals(proof.words, proof.wordsAgree)
        // a case made from a tap on the bar has no written word of its own
        assertTrue(list.cases.any { it.sort == Sort.WHOLE && !it.wroteIsRecorded })
        // a word the phone wrote otherwise is counted
        val word = list.cases.first { it.sort == Sort.WHOLE && it.typed == "gönderdim" }
        val other = Case(word.sort, word.session, word.letters, word.keptLetters, word.keys, word.facts, word.bar, "gönderdi", word.meant, word.kind, word.barSentence, word.packSentence, word.tableAt)
        assertFalse(replay.writesWhatThePhoneWrote(other))
        assertTrue(replay.writesWhatThePhoneWrote(word))
    }

    // ---- a digit hit for a letter in a word of another language (7.17) ---------------------------

    @Test
    fun aDigitInAWordOfAnotherLanguageIsWrittenUnderItsRow() {
        val typed = MadeUpReplay.replayWithDigits(listOf("toge4her"), low = setOf("toge4her"), list = mapOf("together" to 150))
        val case = typed.cases.cases.single { it.sort == Sort.WHOLE }
        assertEquals("toge4her", case.typed)
        val session = typed.recordedRule(case.session)
        assertFalse(session.otherLanguageDigits)
        val before = typed.outcome(case, session)
        assertEquals("toge4her", before.writes)
        assertNull(before.engineFix)
        val now = typed.outcome(case, session.withOtherLanguageDigits())
        assertEquals("together", now.engineFix)
        assertEquals("together", now.writes)
        assertNull(now.gap)
        assertTrue(now.byWordList)
    }

    @Test
    fun aDigitTouchedInItsMiddleStaysUnderTheRow() {
        val typed = MadeUpReplay.replayWithDigits(listOf("toge4her"), low = emptySet(), list = mapOf("together" to 150))
        val case = typed.cases.cases.single { it.sort == Sort.WHOLE }
        assertEquals("toge4her", typed.outcome(case, typed.recordedRule(case.session).withOtherLanguageDigits()).writes)
    }

    @Test
    fun twoReadingsAreDecidedByTheListsCount() {
        // the 4 lies over r and t, a little nearer to t; touched straight under its middle the tap does not decide
        fun writes(cat: Int, car: Int): String {
            val typed = MadeUpReplay.replayWithDigits(listOf("ca4"), low = setOf("ca4"), list = mapOf("cat" to cat, "car" to car))
            val case = typed.cases.cases.single { it.sort == Sort.WHOLE }
            return typed.outcome(case, typed.recordedRule(case.session).withOtherLanguageDigits()).writes
        }
        assertEquals("car", writes(cat = 110, car = 160))
        assertEquals("cat", writes(cat = 160, car = 110))
        assertEquals("ca4", writes(cat = 150, car = 160))
    }

    @Test
    fun aCountNobodyCanGiveIsAGap() {
        val lines = MadeUpReplay.linesWithDigits(listOf("ca4"), low = setOf("ca4"))
        val typed = Replay(MadeUpReplay.engine08(), RecordingFile.read(lines.asSequence()), MadeUpReplay.tr, TurkishQ.partners, DictWords.asker(listOf(setOf("cat", "car"))))
        val case = typed.cases.cases.single { it.sort == Sort.WHOLE }
        assertEquals(Gap.OTHER_LANGUAGE, typed.outcome(case, typed.recordedRule(case.session).withOtherLanguageDigits()).gap)
    }

    // ---- a recording of 0.8.0 ----------------------------------------------------------------------

    private val new = MadeUpReplay.replay08()

    private fun case08(typed: String, from: Replay = new) = from.cases.cases.first { it.sort == Sort.WHOLE && it.typed == typed }

    @Test
    fun aSessionIsAnsweredUnderTheRuleOfItsVersion() {
        assertEquals(listOf(FixRule.TAPS, FixRule.TAPS), replay.sessions.indices.map { replay.recordedRule(it) })
        assertEquals(FixRule.KEYBOARD, new.recordedRule(0))
        val proof = new.proof()
        assertEquals(5, proof.lines)
        assertEquals(proof.lines, proof.decidable)
        assertEquals(proof.decidable, proof.agree)
        // the digit fix, the offer and the fix for a start
        assertEquals(3, proof.withFix)
        assertEquals(3, proof.withFixAgree)
        assertEquals(5, proof.words)
        assertEquals(5, proof.wordsAgree)
        // the digit fix is written, the digit that was meant stays, and the offered word is left at the space
        assertTrue(new.writesWhatThePhoneWrote(case08("yapı5or")))
        assertEquals("yapıyor", new.outcome(case08("yapı5or"), new.recordedRule(0)).writes)
        assertEquals("a4", new.outcome(case08("a4"), new.recordedRule(0)).writes)
        val offered = new.outcome(case08("kalım"), new.recordedRule(0))
        assertEquals("kalım", offered.writes)
        assertEquals("kalın", offered.engineFix)
        assertNull(offered.gap)
    }

    @Test
    fun aSessionOfTheNewVersionIsNotThePhonesUnderTheOlderRule() {
        // under the rule of 0.7 the bench finds neither the digit fix nor the offer the phone had
        val older = MadeUpReplay.replay08(MadeUpReplay.lines08.map { it.replace("0.8.0-recording", "0.7.1-recording") })
        assertEquals(FixRule.TAPS, older.recordedRule(0))
        val proof = older.proof()
        assertTrue(proof.withFixAgree < proof.withFix)
        assertFalse(older.writesWhatThePhoneWrote(case08("yapı5or", older)))
    }

    @Test
    fun anOfferTheBenchDoesNotFindIsADisagreement() {
        for (change in listOf(""""offer":"kalın"""" to """"offer":"kalıp"""", """"offer":"kalın"""" to """"offer":null""")) {
            val other = MadeUpReplay.replay08(MadeUpReplay.lines08.map { it.replace(change.first, change.second) })
            val proof = other.proof()
            assertEquals(proof.withFix - 1, proof.withFixAgree, change.second)
            assertEquals(Gap.NOT_REPRODUCED, other.outcome(case08("kalım", other), FixRule.KEYBOARD).gap)
        }
        // an offer is never written: a line that says the space may write it is not the bench's
        val written = MadeUpReplay.replay08(
            MadeUpReplay.lines08.map { if (""""typed":"kalım"""" in it && """"e":"engine"""" in it) it.replace(""""mayWrite":false""", """"mayWrite":true""") else it },
        )
        assertEquals(written.proof().withFix - 1, written.proof().withFixAgree)
    }

    @Test
    fun theLanguageOfAContinuationIsReadFromTheFile() {
        val outcome = new.outcome(case08("feldi"), FixRule.KEYBOARD)
        assertNull(outcome.gap)
        assertEquals("geldi", outcome.writes)
        // as 0.7 wrote the line, the file does not say in which language the suggestion goes on
        val flags = ""","continuedPack":true,"continuedOther":false"""
        assertEquals(1, MadeUpReplay.lines08.count { flags in it })
        val without = MadeUpReplay.replay08(MadeUpReplay.lines08.map { it.replace(flags, "") })
        assertEquals(Gap.CONTINUATION_LANGUAGE, without.outcome(case08("feldi", without), FixRule.KEYBOARD).gap)
        // a suggestion of another language holds the fix back
        val other = MadeUpReplay.replay08(MadeUpReplay.lines08.map { it.replace(flags, ""","continuedPack":false,"continuedOther":true""") })
        assertEquals("feldi", other.outcome(case08("feldi", other), FixRule.KEYBOARD).writes)
    }

    @Test
    fun anAskedAnswerIsTheRecordingsOwn() {
        // word lists that know no word: asked, they would say that "branch" is no word of another language
        val withLists = MadeUpReplay.replay08(otherWords = DictWords.asker(listOf(emptySet())))
        val outcome = withLists.outcome(case08("branchte", withLists), FixRule.KEYBOARD)
        assertNull(outcome.gap)
        assertFalse(outcome.byWordList)
        assertEquals(0, withLists.proof().byWordList)
        // the typed letters of the five engine lines and the strings asked besides them
        assertEquals(11, new.answeredStrings)
        assertEquals(10, withLists.listAgrees)
        // without what the engine asked, the stem of that word is a question nobody answers
        val unasked = MadeUpReplay.replay08(MadeUpReplay.lines08.map { it.replace(Regex(""""asked":\[[^\]]*]"""), """"asked":[]""") })
        assertEquals(Gap.OTHER_LANGUAGE, unasked.outcome(case08("branchte", unasked), FixRule.KEYBOARD).gap)
    }

    // ---- a recording of 0.9.0, typed on a keyboard that lacks letters ------------------------------

    private val plain = MadeUpReplay.replay09()

    private fun plainCases(replay: Replay, typed: String) = replay.cases.cases.filter { it.sort == Sort.WHOLE && it.typed == typed }

    private fun writes(replay: Replay, typed: String) =
        plainCases(replay, typed).map { replay.outcome(it, replay.recordedRule(it.session)).writes }

    @Test
    fun everyLineOfARecordingOf09IsAnsweredAsThePhoneDid() {
        val proof = plain.proof()
        assertEquals(7, proof.lines)
        assertEquals(proof.lines, proof.decidable)
        assertEquals(proof.lines, proof.agree, proof.causes.toString())
        assertEquals(6, proof.withFix) // every line but the last, which has neither a fix nor an offer
        assertEquals(proof.withFix, proof.withFixAgree)
        assertEquals(proof.words, proof.wordsAgree)
        assertTrue(proof.words >= 7, proof.words.toString())
    }

    @Test
    fun aCaseOfAKeyboardThatLacksLettersIsAnsweredUnderThePlainRule() {
        assertEquals(listOf("yapacağım"), writes(plain, "yapacagim"))
        assertEquals(listOf("oldu"), writes(plain, "oldu")) // two readings, neither three times the other
        assertEquals(listOf("gün"), writes(plain, "gub")) // a wrong key beside a plain letter
        assertEquals(listOf("super"), writes(plain, "super")) // a word of English, and "süper" is not common enough
        assertEquals(listOf("gün"), writes(plain, "gun")) // also one, but written 10,000 times or more
        // whatever rule is asked for: no other rule is made for such a keyboard
        assertEquals("yapacağım", plain.outcome(plainCases(plain, "yapacagim").single(), FixRule.TAPS).writes)
        assertNull(plain.outcome(plainCases(plain, "yapacagim").single(), plain.recordedRule(0)).gap)
    }

    @Test
    fun aRestoreTakenBackIsNotMadeAgainInTheBench() {
        // the first is restored and taken back, the letters the owner put back are kept, and so is the word typed again
        assertEquals(listOf("yaptım", "yaptim"), writes(plain, "yaptim").let { listOf(it.first(), it.last()) })
        val first = plainCases(plain, "yaptim").first()
        assertEquals("yaptim", first.meant)
        // without the line that marks the word, the bench would restore it again
        val unmarked = MadeUpReplay.replay09(MadeUpReplay.lines09.filter { "\"leaveAlone\"" !in it })
        assertEquals("yaptım", writes(unmarked, "yaptim").last())
    }

    @Test
    fun withoutWhatTheKeyboardLacksNothingIsRestored() {
        val pairs = """"lacks":"c:ç g:ğ i:ı o:ö s:ş u:ü""""
        assertEquals(1, MadeUpReplay.lines09.count { pairs in it })
        for (change in listOf(""""lacks":""""", """"lacksNothing":""""")) { // a keyboard with every letter, and a line of 0.8.0
            val full = MadeUpReplay.replay09(MadeUpReplay.lines09.map { it.replace(pairs, change) })
            assertEquals(listOf("yapacagim"), writes(full, "yapacagim"), change)
            assertEquals(listOf("gun"), writes(full, "gun"), change)
        }
        // only some of the letters: "ğ" has a key, so "yapacagim" has no reading
        val withG = MadeUpReplay.replay09(MadeUpReplay.lines09.map { it.replace(pairs, """"lacks":"i:ı u:ü"""") })
        assertEquals(listOf("yapacagim"), writes(withG, "yapacagim"))
        assertEquals("yaptım", writes(withG, "yaptim").first())
    }

    @Test
    fun onAKeyboardOfAnotherLanguageAWordOfThatLanguageStays() {
        val english = MadeUpReplay.replay09(MadeUpReplay.lines09.map { it.replace(""""ownLanguage":true""", """"ownLanguage":false""") })
        assertEquals(listOf("gun"), writes(english, "gun"))
        assertEquals(listOf("yapacağım"), writes(english, "yapacagim"))
    }

    @Test
    fun aRestoreIsAKindOfItsOwn() {
        val restored = plainCases(plain, "yaptim").first()
        val grid = MadeUpReplay.grid(plain.cases)
        assertEquals(Kind.RESTORE, ReplayCases.kindOf("yaptim", "yaptım", grid, TurkishQ.partners, MadeUpReplay.tr, MadeUpReplay.TURKISH_PAIRS))
        // the same letters on a keyboard with every letter are two keys mixed up, as before
        assertEquals(Kind.MIX_UP, ReplayCases.kindOf("yaptim", "yaptım", grid, TurkishQ.partners, MadeUpReplay.tr))
        // a wrong key beside a restored letter is a wrong key
        assertEquals(Kind.NEIGHBOUR, ReplayCases.kindOf("gub", "gün", grid, TurkishQ.partners, MadeUpReplay.tr, MadeUpReplay.TURKISH_PAIRS))
        assertEquals(MadeUpReplay.TURKISH_PAIRS, restored.lacks)
        assertTrue(restored.ownLanguage)
        assertEquals(Kind.NEIGHBOUR, plainCases(plain, "gub").single().kind)
    }

    // ---- a recording of 0.11.0, with names --------------------------------------------------------

    private val named = MadeUpReplay.replay11()

    @Test
    fun everyLineOfARecordingOf011IsAnsweredAsThePhoneDid() {
        val proof = named.proof()
        assertEquals(8, proof.lines)
        assertEquals(proof.lines, proof.decidable)
        assertEquals(proof.lines, proof.agree, proof.causes.toString())
        assertEquals(6, proof.withFix) // every line but the name that is held back and the name that was taken back
        assertEquals(proof.withFix, proof.withFixAgree)
        assertEquals(proof.words, proof.wordsAgree)
        assertEquals(8, proof.words) // every word but the one that came back when its fix was taken back
    }

    @Test
    fun aNameTheSpaceWroteIsWrittenByTheBench() {
        assertEquals(listOf("Ankara'ya"), writes(named, "ankaraya"))
        assertEquals(listOf("Ankara"), writes(named, "ankara"))
        assertEquals(listOf("Ahmetler"), writes(named, "ahmetler"))
        assertEquals(listOf("Ankara'ya"), writes(named, "ankara'ya"))
        assertEquals(listOf("yapacak"), writes(named, "yaoacak"))
        // The rule of the session is the keyboard's with names; under the rule of 0.10 the same keys write no name.
        assertTrue(named.recordedRule(0).names)
        val before = MadeUpReplay.replay11(MadeUpReplay.lines11As("0.10.1-recording"))
        assertEquals(listOf("ankaraya"), writes(before, "ankaraya"))
    }

    @Test
    fun aNameHeldBackByASmallWordStaysBecauseTheFileSaysSo() {
        assertEquals(listOf("billi"), writes(named, "billi"))
        // The file's answer comes before a word list ...
        assertEquals(listOf("billi"), writes(MadeUpReplay.replay11(otherSmallWords = { false }), "billi"))
        // ... and a file that does not answer leaves it to the list, and without a list to what was asked about the word.
        val silent = MadeUpReplay.lines11.map { it.replace(""",{"w":"bill","small":true}""", "") }
        assertEquals(listOf("Bill'i"), writes(MadeUpReplay.replay11(silent) { false }, "billi"))
        assertEquals(listOf("billi"), writes(MadeUpReplay.replay11(silent) { it == "bill" }, "billi"))
        assertEquals(listOf("billi"), writes(MadeUpReplay.replay11(silent), "billi")) // "bill" is a word of another language there
    }

    @Test
    fun aNameTakenBackIsLeftAloneFromThenOn() {
        val (first, again) = plainCases(named, "istanbulda")
        assertEquals("İstanbul'da", named.outcome(first, named.recordedRule(0)).writes)
        assertEquals("istanbulda", first.meant)
        assertEquals("istanbulda", named.outcome(again, named.recordedRule(0)).writes)
        // without the line that marks the word, the bench would write the name again: the last line then disagrees
        val unmarked = MadeUpReplay.replay11(MadeUpReplay.lines11.filter { "\"leaveAlone\"" !in it })
        assertEquals(7, unmarked.proof().agree)
    }

    @Test
    fun aLineThatSaysANameDisagreesWithABenchThatWritesNone() {
        // the file says the fix of the wrong key was a name: the bench names the same fix, and no name
        val at = MadeUpReplay.lines11.indexOfFirst { """"typed":"yaoacak","fix":"yapacak"""" in it }
        val lines = MadeUpReplay.lines11.toMutableList().also { it[at] = it[at].replace(""""name":false""", """"name":true""") }
        val proof = MadeUpReplay.replay11(lines).proof()
        assertEquals(7, proof.agree)
        assertEquals(5, proof.withFixAgree)
    }

    // ---- a recording of 0.12.0: a digit hit for a letter of a word of another language (design 7.17) ----

    private val digits12 = MadeUpReplay.replay12()

    @Test
    fun aSessionOfVersion012IsAnsweredWithDigitsOfOtherLanguages() {
        assertTrue(digits12.recordedRule(0).otherLanguageDigits)
        val proof = digits12.proof()
        assertEquals(proof.lines, proof.decidable)
        assertEquals(proof.lines, proof.agree, proof.causes.toString())
        assertEquals(proof.withFix, proof.withFixAgree)
        assertEquals(proof.words, proof.wordsAgree)
        // the slip in the English word is written both times, the word of the pack and the wrong key as well
        assertEquals(listOf("together", "together", "toge4her"), writes(digits12, "toge4her"))
        assertEquals(listOf("geliyor"), writes(digits12, "geli5or"))
        assertEquals(listOf("yapacak"), writes(digits12, "yaoacak"))
        assertEquals(listOf("mp3"), writes(digits12, "mp3"))
        // signed by 0.11.2 the same keys write no English word: the session's rule lacks the switch
        val before = MadeUpReplay.replay12(MadeUpReplay.lines12As("0.11.2-recording"))
        assertFalse(before.recordedRule(0).otherLanguageDigits)
        assertEquals(listOf("toge4her", "toge4her", "toge4her"), writes(before, "toge4her"))
        assertEquals(listOf("geliyor"), writes(before, "geli5or"))
    }

    @Test
    fun twoReadingsAreDecidedByTheFilesCountBeforeAList() {
        // the file says both words count 150: nothing is written, whatever a list says
        assertEquals(listOf("ca4"), writes(digits12, "ca4"))
        assertEquals(listOf("ca4"), writes(MadeUpReplay.replay12 { if (it == "cat") 200 else 10 }, "ca4"))
        // a file that does not say leaves it to the list
        val silent = MadeUpReplay.lines12.map { it.replace(""",{"w":"car","count":150},{"w":"cat","count":150}""", "") }
        assertEquals(listOf("cat"), writes(MadeUpReplay.replay12(silent) { if (it == "cat") 200 else 10 }, "ca4"))
        assertEquals(listOf("ca4"), writes(MadeUpReplay.replay12(silent) { 100 }, "ca4"))
    }

    // ---- a recording of 0.14.0: letters that are no word, and the first suggestion (design 7.20) ----

    private val suggestions14 = MadeUpReplay.replay14()

    @Test
    fun aSessionOfVersion014IsAnsweredWithTheFirstSuggestion() {
        assertTrue(suggestions14.recordedRule(0).firstSuggestion)
        val proof = suggestions14.proof()
        assertEquals(proof.lines, proof.decidable)
        assertEquals(proof.lines, proof.agree, proof.causes.toString())
        assertEquals(proof.words, proof.wordsAgree)
        // touched towards the keys of the word it is written, touched in the middle of its keys it stays
        assertEquals(listOf("what", "wjst"), writes(suggestions14, "wjst"))
        // written, and after it was taken back left alone
        assertEquals(listOf("together", "toge4jer"), writes(suggestions14, "toge4jer"))
        assertEquals(listOf("today"), writes(suggestions14, "today"))
        assertTrue(suggestions14.cases.cases.filter { it.sort == Sort.WHOLE }.all { suggestions14.outcome(it, suggestions14.recordedRule(it.session)).gap == null })
        // signed by 0.13.1 the same keys write no word: the session's rule lacks the switch
        val before = MadeUpReplay.replay14(MadeUpReplay.lines14As("0.13.1-recording"))
        assertFalse(before.recordedRule(0).firstSuggestion)
        assertEquals(listOf("wjst", "wjst"), writes(before, "wjst"))
        assertEquals(listOf("toge4jer", "toge4jer"), writes(before, "toge4jer"))
    }

    @Test
    fun theCandidateAndItsCountAreTheEngineLinesBeforeTheBars() {
        // The bar line of the word the rule wrote calls that word a fix; the first word of the keyboard's own on it is another one.
        val looked = Regex(""""suggestion":\{"w":"what","support":([0-9.E-]+),"count":190,"writes":true}""")
        assertEquals(1, MadeUpReplay.lines14.count { looked.containsMatchIn(it) })
        // a line that names another word: that word is asked, and these touches do not read as it
        val other = MadeUpReplay.lines14.map { looked.replace(it) { m -> """"suggestion":{"w":"wash","support":${m.groupValues[1]},"count":190,"writes":true}""" } }
        assertEquals(listOf("wjst", "wjst"), writes(MadeUpReplay.replay14(other), "wjst"))
        // the count is the line's, whatever a list says: a list that counts no word changes nothing
        assertEquals(listOf("what", "wjst"), writes(MadeUpReplay.replay14 { 0 }, "wjst"))
        // a line without the field, as an older keyboard wrote it, leaves the bar's first word of the keyboard's own: "wash" on the
        // first bar, which these touches do not read as, and "what" on the second, touched in the middle of its keys
        val silent = MadeUpReplay.lines14.map { it.replace(Regex(""","suggestion":(null|\{[^}]*})"""), "") }
        assertEquals(listOf("wjst", "wjst"), writes(MadeUpReplay.replay14(silent) { 190 }, "wjst"))
    }

    @Test
    fun aLineThatSaysOtherwiseThanTheBenchIsAGap() {
        // the phone looked at the word and did not write it, the bench would: the case is not reproduced
        val looked = Regex("""("suggestion":\{"w":"what","support":[0-9.E-]+,"count":190,"writes":)true}""")
        val denied = MadeUpReplay.replay14(MadeUpReplay.lines14.map { looked.replace(it) { m -> m.groupValues[1] + "false}" } })
        val case = plainCases(denied, "wjst").first()
        assertEquals(Gap.NOT_REPRODUCED, denied.outcome(case, denied.recordedRule(case.session)).gap)
        // as recorded there is no gap
        val recorded = plainCases(suggestions14, "wjst").first()
        assertNull(suggestions14.outcome(recorded, suggestions14.recordedRule(recorded.session)).gap)
    }

    @Test
    fun ruleOfKnowsVersion012() {
        val newest = FixRule.KEYBOARD.withNames().withOtherLanguageDigits()
        assertEquals(newest, Replay.ruleOf("0.12.0"))
        assertEquals(newest, Replay.ruleOf("0.12.0-recording"))
        assertEquals(newest, Replay.ruleOf("0.13.1"))
        // a later version, and one that cannot be read, is the newest rule: since 0.14.0 with the first suggestion,
        // since 0.20.0 with the rule for the keyboard's own correction, since 0.21.0 with the rule for short words
        // since 0.21.2 with the rule for swapped letters, and since 0.21.3 with that rule over a reading by spelling
        // and since 0.23.0 with the Swedish twins of a plain a, since 0.25.0 also of letters that are no word
        val all = newest.withFirstSuggestion().withStockRule().withShortWords().withSwappedLetters().withSwapsOverSpelling().withMarkedTwins().withTwinsOfNoWord()
        assertEquals(all, Replay.ruleOf("1.0.0"))
        assertEquals(all, Replay.ruleOf("a version that cannot be read"))
        assertEquals(newest.withFirstSuggestion().withStockRule().withShortWords().withSwappedLetters().withSwapsOverSpelling(), Replay.ruleOf("0.22.0-recording"))
        assertEquals(newest.withFirstSuggestion().withStockRule().withShortWords().withSwappedLetters(), Replay.ruleOf("0.21.2-recording"))
        assertEquals(newest.withFirstSuggestion().withStockRule().withShortWords(), Replay.ruleOf("0.21.1-recording"))
        assertEquals(newest.withFirstSuggestion().withStockRule(), Replay.ruleOf("0.20.0-recording"))
        assertEquals(FixRule.KEYBOARD.withNames(), Replay.ruleOf("0.11.1"))
        assertEquals(FixRule.KEYBOARD.withNames(), Replay.ruleOf("0.11.2-recording"))
    }

    @Test
    fun theRuleOfAVersion() {
        assertEquals(FixRule.KEYBOARD.withNames(), Replay.ruleOf("0.11.0-recording"))
        assertEquals(FixRule.KEYBOARD, Replay.ruleOf("0.10.1"))
        assertEquals(FixRule.KEYBOARD, Replay.ruleOf("0.8.0-recording"))
        assertEquals(FixRule.TAPS, Replay.ruleOf("0.7.1"))
    }

    // ---- letters that are no word, and the keyboard's own first suggestion (design 7.20) ----------

    private val borders = mapOf(1 to 'h', 2 to 'a')
    private val whatFirst = listOf("what" to "heliboard", "wash" to "heliboard")
    private val listCounts = mapOf("what" to 190, "wash" to 120, "today" to 180, "into" to 170, "together" to 150)
    private val rule0131 = Replay.ruleOf("0.13.1")
    private val rule014 = rule0131.withFirstSuggestion()

    private fun suggested(vararg words: MadeUpReplay.TypedWord): Replay = MadeUpReplay.replayTyped(words.toList(), listCounts)

    private fun Replay.only(): Case = cases.cases.single { it.sort == Sort.WHOLE }

    @Test
    fun theFirstSuggestionIsWrittenWhereNothingElseWrites() {
        val replay = suggested(MadeUpReplay.TypedWord("wjst", borders, whatFirst))
        val case = replay.only()
        val before = replay.outcome(case, rule0131)
        assertEquals("wjst", before.writes)
        assertFalse(before.bySuggestion)
        assertNull(before.gap)
        val now = replay.outcome(case, rule014)
        assertEquals("what", now.writes)
        assertTrue(now.bySuggestion)
        assertNull(now.gap)
        assertNull(now.engineFix)
    }

    @Test
    fun lettersTouchedInTheMiddleOfTheirKeysStayOnTheBench() {
        val replay = suggested(MadeUpReplay.TypedWord("wjst", bar = whatFirst))
        val now = replay.outcome(replay.only(), rule014)
        assertEquals("wjst", now.writes)
        assertFalse(now.bySuggestion)
        assertNull(now.gap)
    }

    @Test
    fun whereTheKeyboardsOwnCorrectionIsWrittenTheRuleIsNotAsked() {
        val replay = suggested(MadeUpReplay.TypedWord("wjst", borders, listOf("wash" to "heliboard", "what" to "heliboard"), stock = true))
        val case = replay.only()
        for (rule in listOf(rule0131, rule014)) {
            val outcome = replay.outcome(case, rule)
            assertEquals("wash", outcome.writes)
            assertFalse(outcome.bySuggestion)
        }
    }

    @Test
    fun aWordTheKeyboardsOwnCorrectionWroteIn014IsReproduced() {
        // the line of 0.14.0 says that the rule was not asked: the keyboard's own correction wrote the bar's first word
        val word = MadeUpReplay.TypedWord("wjst", borders, whatFirst, stock = true, notAsked = true)
        val replay = MadeUpReplay.replayTyped(listOf(word), listCounts, "0.14.0-recording")
        val case = replay.only()
        val outcome = replay.outcome(case, replay.recordedRule(case.session))
        assertEquals("what", outcome.writes)
        assertFalse(outcome.bySuggestion)
        assertNull(outcome.gap)
    }

    @Test
    fun whereAKeyboardOf014DidNotAskTheRuleItsOwnRuleIsNotAskedOnTheBench() {
        // nothing in the line says why the phone did not ask (the first suggestion may be a word of the pack's language)
        val word = MadeUpReplay.TypedWord("wjst", borders, whatFirst, notAsked = true)
        val replay = MadeUpReplay.replayTyped(listOf(word), listCounts, "0.14.0-recording")
        val case = replay.only()
        val own = replay.outcome(case, replay.recordedRule(case.session))
        assertEquals("wjst", own.writes)
        assertFalse(own.bySuggestion)
        assertNull(own.gap)
        // a row with another rule still asks the bar's first word
        assertEquals("what", replay.outcome(case, replay.recordedRule(case.session).copy(suggestionFloor = 20.0)).writes)
        // control: the same word in a line that names what the phone looked at is asked under its own rule
        val older = MadeUpReplay.replayTyped(listOf(MadeUpReplay.TypedWord("wjst", borders, whatFirst)), listCounts)
        assertEquals("what", older.outcome(older.only(), rule014).writes)
    }

    @Test
    fun whereTheEngineHasAFixTheRuleIsNotAsked() {
        // "s" lies beside "d": the engine fixes the letters into a word of the made-up pack
        val replay = suggested(MadeUpReplay.TypedWord("gelsi", mapOf(3 to 'd'), listOf("geldi" to "fix", "gelin" to "heliboard"), fix = "geldi", barSentence = true))
        val case = replay.only()
        for (rule in listOf(rule0131, rule014)) {
            val outcome = replay.outcome(case, rule)
            assertEquals("geldi", outcome.writes)
            assertEquals("geldi", outcome.engineFix)
            assertFalse(outcome.bySuggestion)
            assertNull(outcome.gap)
        }
    }

    @Test
    fun aBarWithoutAWordOfTheKeyboardIsUndecidable() {
        val replay = suggested(MadeUpReplay.TypedWord("wjst", borders, listOf("wjstle" to "continuation")))
        val case = replay.only()
        assertNull(replay.outcome(case, rule0131).gap)
        val now = replay.outcome(case, rule014)
        assertEquals(Gap.NO_CANDIDATE, now.gap)
        assertEquals("wjst", now.writes)
    }

    @Test
    fun whereTheRuleCouldNotActAMissingCandidateIsNoGap() {
        // a word of a list, and letters shorter than the rule looks at
        val replay = suggested(
            MadeUpReplay.TypedWord("wash", bar = listOf("washle" to "continuation"), listed = true),
            MadeUpReplay.TypedWord("wj", bar = listOf("wjle" to "continuation")),
        )
        for (case in replay.cases.cases) assertNull(replay.outcome(case, rule014).gap, case.typed)
    }

    @Test
    fun inASentenceOfThePackTheRuleWritesNothing() {
        val words = suggested(MadeUpReplay.TypedWord("wjst", borders, whatFirst, packSentence = true))
        assertEquals("wjst", words.outcome(words.only(), rule014).writes)
        val bar = suggested(MadeUpReplay.TypedWord("wjst", borders, whatFirst, barSentence = true))
        assertEquals("wjst", bar.outcome(bar.only(), rule014).writes)
        assertNull(bar.outcome(bar.only(), rule014).gap)
        assertEquals("what", bar.outcome(bar.only(), rule014.copy(suggestionBarSentence = true)).writes)
        assertEquals("what", words.outcome(words.only(), rule014.copy(suggestionAnySentence = true)).writes)
    }

    @Test
    fun aSuggestionThatContinuesTheLettersHoldsTheRuleBack() {
        val replay = suggested(MadeUpReplay.TypedWord("wjst", borders, listOf("what" to "heliboard", "wjstern" to "heliboard")))
        val case = replay.only()
        assertEquals("wjst", replay.outcome(case, rule014).writes)
        assertEquals("what", replay.outcome(case, rule014, continuedToo = true).writes)
    }

    @Test
    fun aWordTheListsHaveStaysButOnTheRowForIt() {
        // the typed letters are a word of a list; "what" is counted 90 points higher and the touch speaks for it
        fun typed(count: Int) = MadeUpReplay.replayTyped(
            listOf(MadeUpReplay.TypedWord("wjat", mapOf(1 to 'h'), listOf("what" to "heliboard"), listed = true)), mapOf("wjat" to count, "what" to 190),
        )
        val far = typed(100)
        assertEquals("wjat", far.outcome(far.only(), rule014).writes)
        val over = far.outcome(far.only(), rule014.copy(suggestionOverWords = true))
        assertEquals("what", over.writes)
        assertTrue(over.bySuggestion)
        // 20 points are not enough
        val near = typed(170)
        assertEquals("wjat", near.outcome(near.only(), rule014.copy(suggestionOverWords = true)).writes)
    }

    @Test
    fun aStringTakenBackBeforeIsLeftAloneOnTheBench() {
        val word = MadeUpReplay.TypedWord("wjst", borders, whatFirst)
        val lines = MadeUpReplay.linesTyped(listOf(word, word))
        // between the two words the table is told to leave the letters alone, as after a fix taken back
        val second = lines.indexOfLast { it.contains("\"e\":\"key\"") && it.contains("\"out\":\"w\"") }
        val told = lines.subList(0, second) + """{"e":"table","t":9000,"what":"leaveAlone","w":"wjst"}""" + lines.subList(second, lines.size)
        val replay = Replay(
            MadeUpReplay.engine08(), RecordingFile.read(told.asSequence()), MadeUpReplay.tr, TurkishQ.partners,
            DictWords.asker(listOf(listCounts.keys)), null, DictWords.counter(listOf(listCounts)),
        )
        val (first, again) = replay.cases.cases.filter { it.sort == Sort.WHOLE }
        assertEquals("what", replay.outcome(first, rule014).writes)
        assertEquals("wjst", replay.outcome(again, rule014).writes)
    }

    @Test
    fun aDigitAndASecondMistakeAreReadOnTheBench() {
        val replay = suggested(MadeUpReplay.TypedWord("toge4jer", mapOf(4 to 't', 5 to 'h'), listOf("together" to "heliboard")))
        val case = replay.only()
        assertEquals("toge4jer", replay.outcome(case, rule0131).writes)
        val now = replay.outcome(case, rule014)
        assertEquals("together", now.writes)
        assertTrue(now.bySuggestion)
    }

    @Test
    fun aRuleWithoutTheFirstSuggestionAsksNothingNew() {
        // A word of the pack whose engine line is missing: the engine asks no list about it, and the rule has to ask one
        // whether it is a word of another language. A row without the rule must not, or its answer would rest on a list it never used.
        val lines = MadeUpReplay.linesTyped(listOf(MadeUpReplay.TypedWord("ve"))).filter { "\"e\":\"engine\"" !in it }
        val replay = Replay(
            MadeUpReplay.engine08(), RecordingFile.read(lines.asSequence()), MadeUpReplay.tr, TurkishQ.partners,
            DictWords.asker(listOf(listCounts.keys)), null, DictWords.counter(listOf(listCounts)),
        )
        val case = replay.only()
        assertNull(case.facts)
        assertTrue(replay.outcome(case, rule014).byWordList)
        assertFalse(replay.outcome(case, rule0131).byWordList)
    }

    @Test
    fun aSessionOf014IsAnsweredUnderTheNewRule() {
        assertTrue(Replay.ruleOf("0.14.0-recording").firstSuggestion)
        assertTrue(Replay.ruleOf("0.15.2").firstSuggestion)
        assertTrue(Replay.ruleOf("1.0.0").firstSuggestion)
        assertFalse(Replay.ruleOf("0.13.1").firstSuggestion)
        assertFalse(Replay.ruleOf("0.13.1-recording").firstSuggestion)
        assertEquals(Replay.ruleOf("0.13.1").withFirstSuggestion(), Replay.ruleOf("0.14.0"))
    }

    // ---- the keyboard's own correction (design 7.26) ---------------------------------------------

    private val rule020 = rule014.withStockRule()

    private fun respelled(typed: String, written: String, has: Boolean?, vararg behind: String): Replay = MadeUpReplay.replayTyped(
        listOf(MadeUpReplay.TypedWord(typed, borders.filterKeys { it < typed.length }, (listOf(written) + behind).map { it to "heliboard" }, stock = true)),
        listCounts, sentenceHas = { _, _ -> has },
    )

    @Test
    fun behindACorrectionThatOnlyRespellsTheLettersTheRuleOfTheFirstSuggestionLooksAtTheNextWord() {
        val replay = respelled("wjst", "WJST", has = null, "what", "wash")
        val case = replay.only()
        assertEquals("WJST", replay.outcome(case, rule014).writes)
        val now = replay.outcome(case, rule020)
        assertEquals("what", now.writes)
        assertTrue(now.bySuggestion)
        assertNull(now.gap)
    }

    @Test
    fun aMarkOnALetterIsARespellingToo() {
        val replay = respelled("wjst", "wjşt", has = null, "what", "wash")
        assertEquals("wjşt", replay.outcome(replay.only(), rule014).writes)
        assertEquals("what", replay.outcome(replay.only(), rule020).writes)
    }

    @Test
    fun aRespellingStaysWhereNothingElseIsWritten() {
        // two letters: the rule of the first suggestion is not asked, and the engine has no fix
        val short = respelled("wj", "WJ", has = false)
        assertEquals("WJ", short.outcome(short.only(), rule020).writes)
        // touched in the middle of the keys: the next suggestion is not written
        val middle = MadeUpReplay.replayTyped(
            listOf(MadeUpReplay.TypedWord("wjst", bar = listOf("WJST" to "heliboard", "what" to "heliboard"), stock = true)), listCounts,
        )
        val now = middle.outcome(middle.only(), rule020)
        assertEquals("WJST", now.writes)
        assertFalse(now.bySuggestion)
        assertNull(now.gap)
    }

    @Test
    fun aCorrectionThatChangesALetterDoesNotYieldToTheNextSuggestion() {
        val replay = respelled("wjst", "wash", has = false, "what")
        assertEquals("wash", replay.outcome(replay.only(), rule020).writes)
    }

    @Test
    fun aRespellingYieldsToTheEnginesFix() {
        // the engine reads "geldi" for these letters; the keyboard's own correction only wrote capitals
        val word = MadeUpReplay.TypedWord(
            "gwldi", mapOf(1 to 'e'), listOf("GWLDI" to "heliboard"), stock = true, fix = "geldi", packSentence = true, barSentence = true,
        )
        val replay = MadeUpReplay.replayTyped(listOf(word), listCounts)
        val case = replay.only()
        assertEquals("geldi", assertNotNull(replay.outcome(case, rule014).engineFix))
        assertEquals("GWLDI", replay.outcome(case, rule014).writes)
        assertEquals("geldi", replay.outcome(case, rule020).writes)
    }

    @Test
    fun aRowOfTheBenchLeavesTheTypedLettersWhereNothingElseIsWritten() {
        val replay = respelled("wj", "WJ", has = null)
        assertEquals("wj", replay.outcome(replay.only(), rule020.copy(respellingDropped = true)).writes)
    }

    @Test
    fun aRowOfTheBenchKeepsARespellingTheSentencesLanguageHas() {
        val row = rule020.copy(respellingBySentence = true)
        val has = respelled("wjst", "WJST", has = true, "what", "wash")
        assertEquals("WJST", has.outcome(has.only(), row).writes)
        assertNull(has.outcome(has.only(), row).gap)
        val lacks = respelled("wjst", "WJST", has = false, "what", "wash")
        assertEquals("what", lacks.outcome(lacks.only(), row).writes)
        // where nobody knows the sentence's language the respelling stays, and the case is a gap
        val unknown = respelled("wjst", "WJST", has = null, "what", "wash")
        assertEquals("WJST", unknown.outcome(unknown.only(), row).writes)
        assertEquals(Gap.SENTENCE_LANGUAGE, unknown.outcome(unknown.only(), row).gap)
    }

    @Test
    fun aRowOfTheBenchLetsEveryCorrectionOfTheKeyboardsOwnYieldToTheEnginesFix() {
        // the made-up recording: the engine reads "yaptı", the keyboard's own correction wrote another word
        val loose = FixRule(margin = 1.0)
        assertEquals(stockCase.phoneWrote, replay.outcome(stockCase, loose).writes)
        assertEquals(stockCase.phoneWrote, replay.outcome(stockCase, loose.copy(respellingYields = true)).writes)
        assertEquals("yaptı", replay.outcome(stockCase, loose.copy(overStock = true)).writes)
        // where the engine has no fix the correction stays
        assertEquals("yaptın", replay.outcome(stockCase, FixRule.TAPS.copy(overStock = true)).writes)
    }

    @Test
    fun behindARespellingAKeyHitInItsMiddleKeepsTheRespelling() {
        // `when` is counted 150: a key hit in its middle costs about 104 points, and behind a respelling the score must reach 60
        val counts = listCounts + ("when" to 150)
        fun typedAs(touches: Map<Int, Char>, respelled: Boolean = true) = MadeUpReplay.replayTyped(listOf(
            if (respelled) MadeUpReplay.TypedWord("wjen", touches, listOf("WJEN" to "heliboard", "when" to "heliboard"), stock = true)
            else MadeUpReplay.TypedWord("wjen", touches, listOf("when" to "heliboard")),
        ), counts)
        // letters that are no entry of any list: read for the common word, as since 0.14.0
        val noEntry = typedAs(emptyMap(), respelled = false)
        assertEquals("when", noEntry.outcome(noEntry.only(), rule020).writes)
        val middle = typedAs(emptyMap())
        assertEquals("WJEN", middle.outcome(middle.only(), rule020).writes)
        val leaning = typedAs(mapOf(1 to 'h'))
        assertEquals("when", leaning.outcome(leaning.only(), rule020).writes)
    }

    @Test
    fun aLineOf020WhoseRespellingYieldedToTheEnginesFixIsReproduced() {
        // the line says that the keyboard had a correction of its own and that the engine's fix was written all the same
        val word = MadeUpReplay.TypedWord(
            "gwldi", mapOf(1 to 'e'), listOf("geldi" to "engine", "GWLDI" to "heliboard"), stock = true, fix = "geldi",
            packSentence = true, barSentence = true, respelled = "GWLDI",
        )
        val replay = MadeUpReplay.replayTyped(listOf(word), listCounts, "0.20.0-recording")
        val case = replay.only()
        assertEquals("geldi", case.phoneWrote)
        val outcome = replay.outcome(case, replay.recordedRule(case.session))
        assertEquals("geldi", outcome.writes)
        assertNull(outcome.gap)
        // the rule of a keyboard before 0.20.0 writes what that keyboard would have written: the line names it
        assertEquals("GWLDI", replay.outcome(case, Replay.ruleOf("0.19.0")).writes)
    }

    @Test
    fun aLineOf020WhoseRespellingYieldedToTheNextSuggestionIsReproduced() {
        // the bar leads with the word that was written; the line names the respelling and the word the rule looked at
        val word = MadeUpReplay.TypedWord(
            "wjst", borders, listOf("what" to "engine", "WJST" to "heliboard", "wash" to "heliboard"), stock = true,
            respelled = "WJST", suggestion = "what",
        )
        val replay = MadeUpReplay.replayTyped(listOf(word), listCounts, "0.20.0-recording")
        val case = replay.only()
        assertEquals("what", case.phoneWrote)
        val outcome = replay.outcome(case, replay.recordedRule(case.session))
        assertEquals("what", outcome.writes)
        assertTrue(outcome.bySuggestion)
        assertNull(outcome.gap)
        assertEquals("WJST", replay.outcome(case, Replay.ruleOf("0.19.0")).writes)
    }

    @Test
    fun whereAKeyboardOf020DidNotAskBehindARespellingTheBenchDoesNotAskEither() {
        // nothing in the line says why the phone did not ask (the next suggestion may be a word of the pack's language)
        val word = MadeUpReplay.TypedWord(
            "wjst", borders, listOf("WJST" to "heliboard", "what" to "heliboard"), stock = true, respelled = "WJST", notAsked = true,
        )
        val replay = MadeUpReplay.replayTyped(listOf(word), listCounts, "0.20.0-recording")
        val case = replay.only()
        val outcome = replay.outcome(case, replay.recordedRule(case.session))
        assertEquals("WJST", outcome.writes)
        assertNull(outcome.gap)
        // a row of the bench that is not the phone's own rule asks the bar
        assertEquals("what", replay.outcome(case, rule020.copy(suggestionFloor = -1.0)).writes)
    }

    @Test
    fun aKeyboardFrom020AsksUnderTheRuleForItsOwnCorrection() {
        assertFalse(Replay.ruleOf("0.19.0").respellingYields)
        assertTrue(Replay.ruleOf("0.20.0").respellingYields)
        assertEquals(Replay.ruleOf("0.19.0").withStockRule(), Replay.ruleOf("0.20.0"))
        assertEquals(Replay.ruleOf("0.20.0"), Replay.ruleOf("0.20.0-recording"))
        val rule = Replay.ruleOf("0.20.0")
        assertFalse(rule.overStock || rule.respellingDropped || rule.respellingBySentence)
    }

    // ---- a short word with one key beside the meant one (design 7.27) ----------------------------

    private val rule021 = rule020.withShortWords()

    /** The lists of the language the made-up sentence is read as: "in" is common there, "ib" no word. */
    private val sentenceWords = mapOf("in" to 240, "the" to 255, "is" to 230)

    private fun short(
        word: MadeUpReplay.TypedWord, words: Map<String, Int>? = sentenceWords, version: String = "0.13.1-recording",
    ): Replay = MadeUpReplay.replayTyped(listOf(word), listCounts, version, sentenceCount = words?.let { list -> { _: Case, asked: String -> list[asked] ?: -1 } })

    @Test
    fun aShortWordIsReadAsTheCommonWordAKeyAway() {
        val replay = short(MadeUpReplay.TypedWord("ib", mapOf(1 to 'n'), emptyList()))
        val case = replay.only()
        val outcome = replay.outcome(case, rule021)
        assertEquals("in", outcome.writes)
        assertTrue(outcome.byShortWord)
        assertNull(outcome.gap)
        // the rule of a keyboard before 0.21.0 leaves the letters
        assertEquals("ib", replay.outcome(case, rule020).writes)
        assertFalse(replay.outcome(case, rule020).byShortWord)
    }

    @Test
    fun aShortWordStaysWhereTheTouchOrTheListDoesNotSpeakForAnother() {
        // every key touched in its middle
        val middle = short(MadeUpReplay.TypedWord("ib", emptyMap(), emptyList()))
        assertEquals("ib", middle.outcome(middle.only(), rule021).writes)
        // the letters are a word of the sentence's language
        val word = short(MadeUpReplay.TypedWord("ib", mapOf(1 to 'n'), emptyList()), sentenceWords + ("ib" to 4))
        assertEquals("ib", word.outcome(word.only(), rule021).writes)
        // the word a key away is rare
        val rare = short(MadeUpReplay.TypedWord("ib", mapOf(1 to 'n'), emptyList()), mapOf("in" to 90))
        assertEquals("ib", rare.outcome(rare.only(), rule021).writes)
    }

    @Test
    fun aShortWordYieldsToTheKeyboardsOwnCorrectionToAnotherWord() {
        val replay = short(MadeUpReplay.TypedWord("ib", mapOf(1 to 'n'), listOf("ibn" to "heliboard"), stock = true))
        assertEquals("ibn", replay.outcome(replay.only(), rule021).writes)
    }

    @Test
    fun aShortWordIsReadBehindARespelling() {
        // the keyboard's own correction only writes the letters in capitals (design 7.26)
        val replay = short(MadeUpReplay.TypedWord("ib", mapOf(1 to 'n'), listOf("IB" to "heliboard"), stock = true))
        assertEquals("in", replay.outcome(replay.only(), rule021).writes)
        assertEquals("IB", replay.outcome(replay.only(), rule020).writes)
    }

    @Test
    fun whereNobodySaysTheSentencesLanguageAShortWordIsAGap() {
        val replay = short(MadeUpReplay.TypedWord("ib", mapOf(1 to 'n'), emptyList()), words = null)
        val outcome = replay.outcome(replay.only(), rule021)
        assertEquals("ib", outcome.writes)
        assertEquals(Gap.SENTENCE_LANGUAGE, outcome.gap)
        // a rule that does not ask has no gap
        assertNull(replay.outcome(replay.only(), rule020).gap)
        // and neither have letters the rule is not asked for: four of them
        val long = short(MadeUpReplay.TypedWord("ibnm", mapOf(1 to 'n'), emptyList()), words = null)
        assertTrue(long.outcome(long.only(), rule021).gap != Gap.SENTENCE_LANGUAGE)
    }

    @Test
    fun aKeyboardFrom021AsksTheShortWordRule() {
        assertTrue(Replay.ruleOf("0.21.0").shortWord)
        assertTrue(Replay.ruleOf("0.21.0-recording").shortWord)
        assertFalse(Replay.ruleOf("0.20.0").shortWord)
    }

    // ---- Swedish å and ä from a plain a (design 7.31) ---------------------------------------------

    private val rule023 = Replay.ruleOf("0.23.0-recording")

    private fun twins(word: MadeUpReplay.TypedWord, version: String = "0.23.0-recording"): Replay =
        MadeUpReplay.replayTyped(listOf(word), listCounts, version)

    @Test
    fun aTwinThePhoneWroteIsWrittenUnderTheRuleOfItsVersion() {
        val replay = twins(MadeUpReplay.TypedWord("ar", bar = listOf("är" to "fix"), listed = true, twin = "är", twinBy = "read"))
        val case = replay.only()
        assertEquals("är", case.facts?.twin)
        assertEquals("read", case.facts?.twinBy)
        val outcome = replay.outcome(case, replay.recordedRule(case.session))
        assertEquals("är", outcome.writes)
        assertTrue(outcome.byTwin)
        assertFalse(outcome.bySuggestion || outcome.byShortWord || outcome.bySwappedLetters)
        // the rule of 0.22.0 leaves the letters: the phone's word is then one the bench does not write
        val before = replay.outcome(case, Replay.ruleOf("0.22.0"))
        assertEquals("ar", before.writes)
        assertFalse(before.byTwin)
    }

    @Test
    fun aTwinIsWrittenOverTheKeyboardsOwnCorrection() {
        // the bar leads with the twin; the keyboard's own correction stood behind it
        val replay = twins(MadeUpReplay.TypedWord("ar", bar = listOf("är" to "fix", "at" to "heliboard"), stock = true, listed = true, twin = "är", twinBy = "before"))
        val case = replay.only()
        assertEquals("är", replay.outcome(case, rule023).writes)
        assertTrue(replay.outcome(case, rule023).byTwin)
    }

    @Test
    fun aTwinThatWasOnlyOfferedWritesNothing() {
        val replay = twins(MadeUpReplay.TypedWord("har", bar = listOf("här" to "fix"), listed = true, twin = "här"))
        val case = replay.only()
        assertEquals("här", case.facts?.twin)
        assertNull(case.facts?.twinBy)
        val outcome = replay.outcome(case, rule023)
        assertEquals("har", outcome.writes)
        assertFalse(outcome.byTwin)
    }

    @Test
    fun aLineWithoutATwinReadsAsBefore() {
        val replay = twins(MadeUpReplay.TypedWord("gledi", barSentence = true))
        val case = replay.only()
        assertNull(case.facts?.twin)
        assertNull(case.facts?.twinBy)
        val outcome = replay.outcome(case, rule023)
        assertEquals("geldi", outcome.writes)
        assertTrue(outcome.bySwappedLetters)
        assertFalse(outcome.byTwin)
    }

    @Test
    fun theRuleWithTwinsStartsWithVersion023() {
        assertTrue(Replay.ruleOf("0.23.0").markedTwins)
        assertTrue(Replay.ruleOf("0.23.0-recording").markedTwins)
        assertTrue(Replay.ruleOf("1.0.0").markedTwins)
        assertFalse(Replay.ruleOf("0.22.0").markedTwins)
        assertFalse(Replay.ruleOf("0.22.0-recording").markedTwins)
        assertEquals(Replay.ruleOf("0.21.3").withMarkedTwins(), Replay.ruleOf("0.23.0"))
        assertEquals(Replay.ruleOf("0.21.3"), Replay.ruleOf("0.22.0"))
    }

    @Test
    fun aTwinFieldThatIsNoWordIsRefused() {
        fun read(twin: String) = RecordingFile.read(
            MadeUpReplay.linesTyped(listOf(MadeUpReplay.TypedWord("ar", twin = "är", twinBy = "read")), "0.23.0-recording")
                .map { it.replace(""""twin":{"w":"är","by":"read"}""", """"twin":$twin""") }.asSequence(),
        )
        assertEquals(1, read("""{"w":"är","by":"before"}""").size)
        assertEquals(1, read("""{"w":"är"}""").size)
        assertFailsWith<RecordingFormatException> { read(""""är"""") }
        assertFailsWith<RecordingFormatException> { read("""{"by":"read"}""") }
        assertFailsWith<RecordingFormatException> { read("""{"w":"är","by":"count"}""") }
        // since 0.25.0: chosen in the place of the keyboard's own correction (design 7.34)
        assertEquals(1, read("""{"w":"är","by":"corrector"}""").size)
        assertFailsWith<RecordingFormatException> { read("""{"w":"är","by":"other"}""") }
    }

    // ---- letters that are a word nowhere (design 7.34) --------------------------------------------

    private fun chosenTwin(version: String) = twins(
        // the keyboard's own correction was the other spelling: the engine's line names it, the bar leads with what was written
        MadeUpReplay.TypedWord("ater", bar = listOf("äter" to "fix", "åter" to "heliboard"), stock = true, respelled = "åter", twin = "äter", twinBy = "corrector"),
        version,
    )

    @Test
    fun aTwinChosenInTheCorrectorsPlaceIsWrittenUnderTheRuleOf025() {
        val replay = chosenTwin("0.25.0-recording")
        val case = replay.only()
        assertEquals("äter", case.facts?.twin)
        assertEquals("corrector", case.facts?.twinBy)
        val outcome = replay.outcome(case, replay.recordedRule(case.session))
        assertEquals("äter", outcome.writes)
        assertTrue(outcome.byTwin)
        // under the rule of 0.24.0 the keyboard's own correction is written, as that keyboard wrote it
        for (older in listOf("0.24.0", "0.23.0-recording")) {
            val before = replay.outcome(case, Replay.ruleOf(older))
            assertEquals("åter", before.writes, older)
            assertFalse(before.byTwin, older)
        }
    }

    @Test
    fun theRuleForLettersThatAreNoWordStartsWithVersion025() {
        for (version in listOf("0.25.0", "0.25.0-recording", "0.26.1", "1.0.0")) assertTrue(Replay.ruleOf(version).twinsOfNoWord, version)
        for (version in listOf("0.24.0", "0.24.0-recording", "0.23.1", "0.22.0")) assertFalse(Replay.ruleOf(version).twinsOfNoWord, version)
        assertEquals(Replay.ruleOf("0.24.0").withTwinsOfNoWord(), Replay.ruleOf("0.25.0"))
        assertEquals(Replay.ruleOf("0.23.0"), Replay.ruleOf("0.24.0"))
    }

    @Test
    fun aWordWrittenAsATwinCountsAsACorrection() {
        val lines = MadeUpReplay.linesTyped(listOf(MadeUpReplay.TypedWord("ar", bar = listOf("är" to "fix"), twin = "är", twinBy = "read")), "0.23.0-recording")
        assertEquals(1, RecordingReader.read(lines.asSequence()).single().fixesWritten)
    }

    // ---- two neighbouring letters in the wrong order (design 7.29) --------------------------------

    private val rule0212 = rule021.withSwappedLetters()

    private fun swapped(word: MadeUpReplay.TypedWord): Replay = MadeUpReplay.replayTyped(listOf(word), listCounts)

    @Test
    fun swappedLettersAreReadAsTheCommonWordOfThePack() {
        val replay = swapped(MadeUpReplay.TypedWord("gledi", barSentence = true))
        val case = replay.only()
        val outcome = replay.outcome(case, rule0212)
        assertEquals("geldi", outcome.writes)
        assertTrue(outcome.bySwappedLetters)
        // the rule of a keyboard before 0.21.2 leaves the letters
        assertEquals("gledi", replay.outcome(case, rule021).writes)
        assertFalse(replay.outcome(case, rule021).bySwappedLetters)
    }

    @Test
    fun swappedLettersStayWhereTheKeyboardWouldNotAsk() {
        // the bar does not go by the pack's language
        val other = swapped(MadeUpReplay.TypedWord("gledi"))
        assertEquals("gledi", other.outcome(other.only(), rule0212).writes)
        // the letters are a word of a list
        val listed = swapped(MadeUpReplay.TypedWord("gledi", barSentence = true, listed = true))
        assertEquals("gledi", listed.outcome(listed.only(), rule0212).writes)
        // a suggestion continues them: the word may be unfinished
        val continued = swapped(MadeUpReplay.TypedWord("gledi", bar = listOf("glediler" to "heliboard"), barSentence = true))
        assertEquals("gledi", continued.outcome(continued.only(), rule0212).writes)
        // the pack has the turned word too rarely ("feldispat", 20 times)
        val rare = swapped(MadeUpReplay.TypedWord("feldisapt", barSentence = true))
        assertEquals("feldisapt", rare.outcome(rare.only(), rule0212).writes)
    }

    @Test
    fun swappedLettersYieldToTheKeyboardsOwnCorrection() {
        val replay = swapped(MadeUpReplay.TypedWord("gledi", bar = listOf("geldik" to "heliboard"), stock = true, barSentence = true))
        assertEquals("geldik", replay.outcome(replay.only(), rule0212).writes)
    }

    @Test
    fun swappedLettersAreReadOverAReadingBySpellingAlone() {
        // "sat" is a word of another language's list here, and "sata" reads as that word with a chain: kept as typed
        val replay = MadeUpReplay.replayTyped(listOf(MadeUpReplay.TypedWord("sata", barSentence = true)), listCounts + ("sat" to 100))
        val case = replay.only()
        assertEquals("sata", replay.outcome(case, rule0212).writes)
        val outcome = replay.outcome(case, rule0212.withSwapsOverSpelling())
        assertEquals("saat", outcome.writes)
        assertTrue(outcome.bySwappedLetters)
        // against such a reading the turned word must be very common ("saat" is counted 4,000 times)
        assertEquals("sata", replay.outcome(case, rule0212.withSwapsOverSpelling().copy(swappedSpellingCount = 5000)).writes)
        // without the list nothing reads the letters, and the rule of 0.21.2 writes the word already
        val unread = swapped(MadeUpReplay.TypedWord("sata", barSentence = true))
        assertEquals("saat", unread.outcome(unread.only(), rule0212).writes)
    }

    @Test
    fun aKeyboardFrom0213ReadsSwappedLettersOverAReadingBySpelling() {
        assertTrue(Replay.ruleOf("0.21.3").swappedOverSpelling)
        assertTrue(Replay.ruleOf("0.21.3-recording").swappedOverSpelling)
        assertTrue(Replay.ruleOf("0.22.0").swappedOverSpelling)
        assertFalse(Replay.ruleOf("0.21.2").swappedOverSpelling)
        assertFalse(Replay.ruleOf("0.21.2-recording").swappedOverSpelling)
        assertTrue(Replay.ruleOf("0.21.2").swappedLetters)
    }

    @Test
    fun aKeyboardFrom0212AsksTheSwapRule() {
        assertTrue(Replay.ruleOf("0.21.2").swappedLetters)
        assertTrue(Replay.ruleOf("0.21.2-recording").swappedLetters)
        assertTrue(Replay.ruleOf("0.22.0").swappedLetters)
        assertTrue(Replay.ruleOf("0.21.10").swappedLetters)
        assertFalse(Replay.ruleOf("0.21.1").swappedLetters)
        assertFalse(Replay.ruleOf("0.21.0-recording").swappedLetters)
        assertTrue(Replay.ruleOf("0.21.1").shortWord)
    }
}
