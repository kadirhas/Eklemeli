package suffixchain.cli

import suffixchain.engine.PersonalEngine
import suffixchain.engine.StemPack
import kotlin.test.Test
import kotlin.test.assertTrue

class DemoTest {
    @Test
    fun theBarShowsTheCorrectionAndWhatTheSpaceWrites() {
        val line = Demo.bar(PersonalEngine(StemPack.engine(), slots = 3), "yaoacak")
        assertTrue(line.startsWith("[ yapacak ]"), line)
        assertTrue(line.endsWith("corrected; the space writes yapacak"), line)
    }
}
