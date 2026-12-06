package suffixchain.cli

import suffixchain.engine.StemPack
import kotlin.test.Test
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
        assertTrue(Replay.UNEXPLAINED !in text, text)
    }
}
