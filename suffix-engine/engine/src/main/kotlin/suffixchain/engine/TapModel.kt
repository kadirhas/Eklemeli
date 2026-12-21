package suffixchain.engine

import kotlin.math.abs
import kotlin.math.exp

/** Where a letter was touched: x in key widths, y in rows, as the key middles are given. */
class Tap(val x: Double, val y: Double)

/**
 * A key as fingers hit it: the middle of their scatter, and how wide the scatter is across and
 * down. The same units as [Tap].
 */
class KeyPicture(val x: Double, val y: Double, val spreadAcross: Double, val spreadDown: Double)

/**
 * Says what a tap on a spot was probably meant as, from a picture of every letter key. A finger
 * aiming at a key scatters around the middle of its picture; the nearer a tap lies to another
 * key's middle, measured in that key's scatter, the better it speaks for that key.
 *
 * @param reach how far apart two key middles may be for one to be guessed for the other
 * @param digits the digit keys of the number row. A digit can be typed, and then may have been
 *     meant as a letter under it; a digit is never guessed for another key
 * @param partners the letters that are mixed up with each other, each with its partner, both
 *     ways; a reading offers the partner when its rule has a [FixRule.mixUpSupport]
 * @param restores the letters this keyboard has no key for, under the plain letter typed
 *     instead; a reading names them when its rule restores ([FixRule.restores])
 */
class TapModel(
    keys: Map<Char, KeyPicture>, reach: Double = LetterSwaps.NEIGHBOUR_REACH, digits: Map<Char, KeyPicture> = emptyMap(),
    partners: Map<Char, Char> = emptyMap(), restores: Map<Char, String> = emptyMap(),
) {
    private val keys: Map<Char, KeyPicture> = HashMap(keys)
    private val digits: Map<Char, KeyPicture> = HashMap(digits)
    private val partners: Map<Char, Char> = HashMap(partners)
    private val restores: Map<Char, String> = HashMap(restores)

    /** For each digit the letter keys one row below it whose middles are less than [DIGIT_REACH] to the side, nearest first. */
    private val under: Map<Char, List<Char>> = digits.mapValues { (_, digit) ->
        val rowBelow = keys.values.map { it.y }.filter { it > digit.y }.minOrNull()
        keys.entries
            .filter { it.value.y == rowBelow && abs(it.value.x - digit.x) < DIGIT_REACH }
            .sortedWith(compareBy<Map.Entry<Char, KeyPicture>> { abs(it.value.x - digit.x) }.thenBy { it.key })
            .map { it.key }
    }
    private val around: Map<Char, String> = LetterSwaps.fromKeyCentres(keys.mapValues { it.value.x to it.value.y }, reach).let { table ->
        keys.keys.associateWith(table::of)
    }

    /**
     * The keys around [typed]'s key, each with how well [tap] speaks for it against [typed]:
     * best first, equally good ones by letter. Without a tap each gets [NO_TAP]. Empty if
     * [typed] has no key, and for a digit without a tap: nothing says it was not meant.
     */
    fun guesses(typed: Char, tap: Tap?): List<LetterGuess> {
        val digit = digits[typed]
        val own = digit ?: keys[typed] ?: return emptyList()
        val others: Iterable<Char> = if (digit != null) under.getValue(typed) else around[typed]?.asIterable() ?: return emptyList()
        val change = if (digit != null) Change.DIGIT else Change.NEIGHBOUR
        if (tap == null) return if (digit != null) emptyList() else others.map { LetterGuess(it, NO_TAP, change) }
        val ownDensity = density(own, tap)
        return others
            .map { LetterGuess(it, if (ownDensity > 0.0) minOf(1.0, density(keys.getValue(it), tap) / ownDensity) else 1.0, change) }
            .sortedWith(compareByDescending<LetterGuess> { it.support }.thenBy { it.letter })
    }

    /** The letters [digit] may have been hit for, nearest first; empty for anything but a digit key of this picture. */
    fun lettersUnder(digit: Char): List<Char> = under[digit] ?: emptyList()

    /**
     * What the letters of a word may have been meant as, from where each was touched.
     *
     * @param taps by position in the word; null, or no entry, for a letter without a touch point
     * @param keptLetters the first this many letters are never replaced: they came from a
     *     tapped suggestion, not from keys
     */
    fun reading(taps: List<Tap?>, rule: FixRule = FixRule.TAPS, keptLetters: Int = 0): Meant = object : Meant {
        override fun at(index: Int, typed: Char): List<LetterGuess> =
            if (index < keptLetters || index < 0) emptyList() else withPartner(guesses(typed, taps.getOrNull(index)), typed, rule.mixUpSupport)

        override val rule: FixRule = rule

        override val keptLetters: Int = keptLetters

        override fun restoresOf(typed: Char): String = if (rule.restores) restores[typed] ?: "" else ""

        override fun digitDepth(index: Int, typed: Char): Double? {
            val key = digits[typed] ?: return null
            val tap = taps.getOrNull(index) ?: return null
            return tap.y - key.y
        }

        override fun hasTouch(index: Int): Boolean = taps.getOrNull(index) != null
    }

    /**
     * [guesses] for [typed] and, with a [support] above 0, the letter [typed] is mixed up with,
     * unless the tap already speaks for that letter at least as well as a neighbouring key.
     */
    private fun withPartner(guesses: List<LetterGuess>, typed: Char, support: Double): List<LetterGuess> {
        if (support <= 0.0) return guesses
        val partner = partners[typed] ?: return guesses
        if (guesses.any { it.letter == partner && it.support >= support }) return guesses
        return (guesses.filter { it.letter != partner } + LetterGuess(partner, minOf(1.0, support), Change.MIX_UP))
            .sortedWith(compareByDescending<LetterGuess> { it.support }.thenBy { it.letter })
    }

    /** The letter whose key middle is nearest to [tap], x counted in key widths and y in rows; null without keys. */
    fun keyAt(tap: Tap): Char? = keys.entries.minWithOrNull(
        compareBy<Map.Entry<Char, KeyPicture>> { (_, key) -> (tap.x - key.x) * (tap.x - key.x) + (tap.y - key.y) * (tap.y - key.y) }.thenBy { it.key },
    )?.key

    /** How densely taps aimed at [key] fall on the spot of [tap]. */
    private fun density(key: KeyPicture, tap: Tap): Double {
        val dx = (tap.x - key.x) / key.spreadAcross
        val dy = (tap.y - key.y) / key.spreadDown
        return exp(-(dx * dx + dy * dy) / 2) / (key.spreadAcross * key.spreadDown)
    }

    companion object {
        /** The scatter of a finger around the middle of a key, in key widths: the same for every key until a user's own taps say otherwise. */
        const val SPREAD = 0.25

        /** The support for each key around a letter that has no touch point. */
        const val NO_TAP = 0.05

        /** How far to the side of a digit key's middle the middle of a letter key under it may lie, in key widths; a key ends at 0.5. */
        const val DIGIT_REACH = 0.75

        /** Every key drawn at its [centres] (x in key widths, y in rows) with the same scatter; [digits] likewise. */
        fun fromKeyCentres(
            centres: Map<Char, Pair<Double, Double>>, spreadAcross: Double = SPREAD, spreadDown: Double = SPREAD,
            digits: Map<Char, Pair<Double, Double>> = emptyMap(), partners: Map<Char, Char> = emptyMap(),
            restores: Map<Char, String> = emptyMap(),
        ): TapModel {
            fun pictures(at: Map<Char, Pair<Double, Double>>) = at.mapValues { (_, middle) -> KeyPicture(middle.first, middle.second, spreadAcross, spreadDown) }
            return TapModel(pictures(centres), digits = pictures(digits), partners = partners, restores = restores)
        }
    }
}
