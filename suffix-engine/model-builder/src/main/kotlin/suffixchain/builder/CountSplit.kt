package suffixchain.builder

import java.util.Random
import kotlin.math.roundToLong
import kotlin.math.sqrt

object CountSplit {
    private const val EXACT_LIMIT = 10_000L

    /**
     * Splits [count] occurrences of a word into (train, test), as if each occurrence had been
     * put in the test set with probability [testShare]. Large counts use the normal
     * approximation instead of one draw per occurrence.
     */
    fun split(count: Long, testShare: Double, rng: Random): Pair<Long, Long> {
        require(count >= 0) { "count must not be negative: $count" }
        require(testShare in 0.0..1.0) { "testShare must be between 0 and 1: $testShare" }
        val test = when {
            testShare == 0.0 || count == 0L -> 0L
            testShare == 1.0 -> count
            count <= EXACT_LIMIT -> (0 until count).count { rng.nextDouble() < testShare }.toLong()
            else -> {
                val mean = count * testShare
                val deviation = sqrt(count * testShare * (1 - testShare))
                (mean + deviation * rng.nextGaussian()).roundToLong().coerceIn(0, count)
            }
        }
        return (count - test) to test
    }
}
