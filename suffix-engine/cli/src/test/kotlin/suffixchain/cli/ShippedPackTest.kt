package suffixchain.cli

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import suffixchain.engine.EngineOptions
import suffixchain.engine.PersonalEngine
import suffixchain.engine.SuffixEngine

/**
 * What the pack the app ships answers, where a rule of the keyboard is built on the answer.
 * The file is the one `replay.sh` passes.
 */
class ShippedPackTest {
    private val pack = File("../../app/src/main/assets/suffixchain/tr.pack")

    /**
     * Before a word the bar shows the user's most used words only where they belong to the
     * sentence's language, and "belongs to the pack's language" is asked of the pack. That holds
     * only while the pack does not take the two most written English words for words of its own.
     */
    @Test
    fun thePackDoesNotKnowTheFillWordsOfEnglish() {
        assertTrue(pack.isFile, "the shipped pack is at ${pack.absolutePath}")
        val engine = SuffixEngine(Eval.openPack(pack), EngineOptions(slots = Replay.SLOTS))
        val personal = PersonalEngine(engine, slots = Replay.SLOTS)
        assertFalse(personal.knows("the"))
        assertFalse(personal.knows("to"))
        assertTrue(personal.knows("bir"))
    }
}
