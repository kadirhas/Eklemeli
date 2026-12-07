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
}
