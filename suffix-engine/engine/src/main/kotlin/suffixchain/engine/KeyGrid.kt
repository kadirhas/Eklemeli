package suffixchain.engine

import java.util.Locale
import kotlin.math.abs

/** A key as it is drawn: the code it writes and the centre of its rectangle, in pixels. */
class DrawnKey(val code: Int, val centreX: Int, val centreY: Int)

/**
 * The letter keys of a keyboard as fingers hit them, and a word's touch points read against
 * them. Whoever draws the keys builds it from their rectangles; the keyboard and the replay
 * bench read a word's touch points through the same code.
 *
 * Its units: across, the usual gap between neighbouring letter keys of a row; down, the usual
 * gap between letter rows. Both come from the letter keys alone.
 */
class KeyGrid private constructor(
    private val centres: Map<Char, Pair<Double, Double>>,
    private val digits: Map<Char, Pair<Double, Double>>,
    /** The usual gap between neighbouring letter keys of a row, in pixels. */
    val across: Double,
    /** The usual gap between letter rows, in pixels. */
    val down: Double,
    private val locale: Locale,
    private val model: TapModel,
    /**
     * Of the letters a keyboard may lack ([Companion.of], `plainLetters`), those without a key
     * here, under their plain letter; empty on a keyboard that has a key for each of them.
     */
    val lacking: Map<Char, String> = emptyMap(),
) {
    private val around: LetterSwaps = LetterSwaps.fromKeyCentres(centres)

    /** The letters this keyboard has a key for, in small letters. */
    val letters: Set<Char> get() = centres.keys

    /**
     * What the letters of [typed] may have been meant as, from where each was touched.
     *
     * @param xs one touch point per typed letter, in pixels; negative for a letter without one;
     *     null: no letter has one
     * @param ys as [xs]
     * @param keptLetters the first this many letters came from a tapped form and are never replaced
     */
    fun reading(xs: IntArray?, ys: IntArray?, keptLetters: Int, typed: String, rule: FixRule = FixRule.TAPS): Meant =
        model.reading(taps(xs, ys, typed), rule, keptLetters)

    /**
     * For every letter of [typed] how far it was touched from the middle of its own key, across
     * and down in the grid's units, "-" without a touch point. It names no letter.
     */
    fun offsets(xs: IntArray?, ys: IntArray?, typed: String): String {
        val small = typed.lowercase(locale)
        val taps = taps(xs, ys, typed)
        return small.indices.joinToString(" ") { index ->
            val tap = taps.getOrNull(index) ?: return@joinToString "-"
            val centre = centreOf(small[index])!!
            String.format(Locale.ROOT, "%.2f,%.2f", tap.x - centre.first, tap.y - centre.second)
        }
    }

    /** True if the keys of [a] and [b] are near enough for one to be guessed for the other. */
    fun areNeighbours(a: Char, b: Char): Boolean = b in around.of(a)

    /**
     * The letter keys one row below [digit]'s key whose middles are less than
     * [TapModel.DIGIT_REACH] key gaps to the side, nearest first; empty for a grid without digits.
     */
    fun lettersUnder(digit: Char): List<Char> = model.lettersUnder(digit)

    /** The drawn middle of the key of [letter], a small letter or, in a grid with digits, a digit. */
    private fun centreOf(letter: Char): Pair<Double, Double>? = centres[letter] ?: digits[letter]

    /** The touch point of every letter of [typed] in the grid's units; null where there is none to go by. */
    private fun taps(xs: IntArray?, ys: IntArray?, typed: String): List<Tap?> {
        if (xs == null || ys == null) return emptyList()
        val small = typed.lowercase(locale)
        // The points are counted by typed letter. If the small letters are not one per typed
        // letter, nothing says which point belongs to which.
        if (small.length != typed.length || typed.codePointCount(0, typed.length) != typed.length) return emptyList()
        return List(small.length) { index -> tapOf(small[index], xs, ys, index) }
    }

    private fun tapOf(letter: Char, xs: IntArray, ys: IntArray, index: Int): Tap? {
        if (index >= xs.size || index >= ys.size) return null
        val x = xs[index]
        val y = ys[index]
        if (x < 0 || y < 0) return null
        val centre = centreOf(letter) ?: return null
        val tap = Tap(x / across, y / down)
        // A point that far from its own key was not made on this keyboard as it is now (it was
        // turned or resized since): it says nothing about the keys around the letter.
        if (abs(tap.x - centre.first) > OWN_KEY_REACH || abs(tap.y - centre.second) > OWN_KEY_REACH) return null
        return tap
    }

    companion object {
        /** How far from the middle of its own key a touch point may lie, in key gaps across and row gaps down; a key ends at 0.5. */
        const val OWN_KEY_REACH = 0.75

        /**
         * The grid of the letter keys among [keys]; capital keys count as their small letters in
         * [locale]. Keys that write no letter are left out.
         *
         * @param spread the scatter of a finger around the middle of a key, in key gaps; round on
         *     the glass, so the scatter down is the same distance in pixels
         * @param shiftAcross how far the middle of every key's scatter lies to the right of the
         *     key's drawn middle, in key gaps
         * @param shiftUp how far it lies above the drawn middle, in row gaps
         * @param withDigits the digit keys join the picture: a typed digit is read from where its
         *     key was touched and may have been meant as a letter under it ([lettersUnder]); a
         *     digit is never guessed for a letter. The units still come from the letter keys alone
         * @param partners the letters that are mixed up with each other, each with its partner, both
         *     ways (in small letters); offered by a reading whose rule has a [FixRule.mixUpSupport]
         * @param plainLetters the letters of the language that a keyboard may lack, under the plain
         *     letter typed instead (a pack names them, see [PlainLetters]). Those without a key
         *     here, whose plain letter has one, are named by a reading whose rule restores
         *     ([Meant.restoresOf]); a letter reached only by long press has no key
         */
        fun of(
            keys: List<DrawnKey>,
            locale: Locale,
            spread: Double = TapModel.SPREAD,
            shiftAcross: Double = 0.0,
            shiftUp: Double = 0.0,
            withDigits: Boolean = false,
            partners: Map<Char, Char> = emptyMap(),
            plainLetters: Map<Char, String> = emptyMap(),
        ): KeyGrid {
            val letters = keys.mapNotNull { key ->
                if (key.code <= 0 || !Character.isLetter(key.code)) return@mapNotNull null
                val small = String(Character.toChars(key.code)).lowercase(locale)
                if (small.length == 1) small[0] to key else null
            }
            if (letters.isEmpty()) return KeyGrid(emptyMap(), emptyMap(), 1.0, 1.0, locale, TapModel(emptyMap()))
            val rows = letters.map { it.second }.groupBy { it.centreY }.toSortedMap()
            val across = median(rows.values.flatMap { row -> row.map { it.centreX }.sorted().zipWithNext { a, b -> b - a } })
            val down = median(rows.keys.toList().zipWithNext { a, b -> b - a })
            val centres = letters.associate { (letter, key) -> letter to (key.centreX / across to key.centreY / down) }
            val digits = if (!withDigits) {
                emptyMap()
            } else {
                keys.filter { it.code in '0'.code..'9'.code }.associate { it.code.toChar() to (it.centreX / across to it.centreY / down) }
            }
            // Round on the glass: a finger scatters as far down as across, and rows are further apart than keys.
            val spreadDown = spread * across / down
            fun pictures(at: Map<Char, Pair<Double, Double>>) =
                at.mapValues { (_, middle) -> KeyPicture(middle.first + shiftAcross, middle.second - shiftUp, spread, spreadDown) }
            val restores = PlainLetters.lacking(plainLetters.filterKeys { it in centres }, centres.keys)
            val model = TapModel(pictures(centres), digits = pictures(digits), partners = partners, restores = restores)
            return KeyGrid(centres, digits, across, down, locale, model, restores)
        }

        /** The middle value of [gaps], or 1 if there are none, so that a single key or row still works. */
        private fun median(gaps: List<Int>): Double {
            val positive = gaps.filter { it > 0 }.sorted()
            return if (positive.isEmpty()) 1.0 else positive[positive.size / 2].toDouble()
        }
    }
}
