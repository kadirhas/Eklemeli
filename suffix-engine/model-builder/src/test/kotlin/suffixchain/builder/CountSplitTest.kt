package suffixchain.builder

import java.util.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CountSplitTest {
    @Test
    fun trainAndTestAlwaysAddUpToTheCount() {
        val rng = Random(1)
        val counts = Random(2)
        repeat(1000) {
            val count = if (it % 10 == 0) counts.nextInt(5_000_000).toLong() else counts.nextInt(50).toLong()
            val (train, test) = CountSplit.split(count, 0.1, rng)
            assertEquals(count, train + test)
            assertTrue(train >= 0 && test >= 0, "count=$count train=$train test=$test")
        }
    }

    @Test
    fun theSameSeedGivesTheSameSplit() {
        fun run() = Random(42).let { rng -> (1L..200L).map { CountSplit.split(it * 37, 0.1, rng) } }
        assertEquals(run(), run())
    }

    @Test
    fun shareZeroPutsNothingInTest() {
        assertEquals(1234L to 0L, CountSplit.split(1234, 0.0, Random(3)))
    }

    @Test
    fun theTestShareIsRoughlyHonoured() {
        val rng = Random(7)
        val small = (1..20_000).sumOf { CountSplit.split(10, 0.1, rng).second }
        assertTrue(small in 19_000..21_000, "small counts: $small of 200000")
        val large = CountSplit.split(10_000_000, 0.1, rng).second
        assertTrue(large in 990_000..1_010_000, "large count: $large")
    }
}
