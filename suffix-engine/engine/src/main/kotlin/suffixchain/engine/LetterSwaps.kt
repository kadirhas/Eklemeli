package suffixchain.engine

import kotlin.math.sqrt

/**
 * For each letter, the letters it may have been meant as: on a keyboard, the keys around it.
 * The engine knows no keyboard layout; whoever knows the keys builds this table.
 *
 * @param alternatives for each letter, its alternatives, nearest first
 */
class LetterSwaps(alternatives: Map<Char, String>) {
    private val alternatives: Map<Char, String> = alternatives.mapValues { (letter, others) -> others.filter { it != letter } }

    /** The letters [letter] may have been meant as, never itself, nearest first; empty if none. */
    fun of(letter: Char): String = alternatives[letter] ?: ""

    companion object {
        /** How far apart two key centres may be to count as neighbours, in key widths across and rows down. */
        const val NEIGHBOUR_REACH = 1.35

        /**
         * Neighbours from key positions: [centres] gives each letter's key centre, x in key
         * widths and y in rows. Keys at most [reach] apart are neighbours; equally far keys are
         * ordered by letter.
         */
        fun fromKeyCentres(centres: Map<Char, Pair<Double, Double>>, reach: Double = NEIGHBOUR_REACH): LetterSwaps =
            LetterSwaps(
                centres.mapValues { (letter, at) ->
                    centres.entries
                        .filter { it.key != letter }
                        .map { it.key to distance(at, it.value) }
                        .filter { it.second <= reach }
                        .sortedWith(compareBy<Pair<Char, Double>> { it.second }.thenBy { it.first })
                        .map { it.first }
                        .joinToString("")
                },
            )

        private fun distance(a: Pair<Double, Double>, b: Pair<Double, Double>): Double {
            val dx = a.first - b.first
            val dy = a.second - b.second
            return sqrt(dx * dx + dy * dy)
        }
    }
}
