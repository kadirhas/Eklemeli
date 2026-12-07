package suffixchain.cli

import suffixchain.engine.FixRule
import suffixchain.engine.PlainLetters
import suffixchain.engine.TapModel

/**
 * A keyboard of the terminal tools: the middles of its letter keys and of its digit keys, x in
 * key widths and y in rows from the top. The keyboard on a phone builds its own picture from
 * the keys it shows.
 *
 * @param rowInKeyWidths how far apart rows are, in key widths
 */
class Layout(
    val name: String,
    val centres: Map<Char, Pair<Double, Double>>,
    val digits: Map<Char, Pair<Double, Double>>,
    val rowInKeyWidths: Double,
) {
    /**
     * The key a finger presses for [letter]: its own, else the key of the plain letter that
     * [plainLetters] names for it ("o" for "ö"); null if this layout has neither.
     */
    fun keyFor(letter: Char, plainLetters: Map<Char, String>): Char? =
        if (letter in centres) letter else plainLetters.entries.firstOrNull { letter in it.value && it.key in centres }?.key

    /** [word] as it comes out when every letter is typed on its key; null if a letter has none. */
    fun typed(word: String, plainLetters: Map<Char, String>): String? {
        val out = StringBuilder(word.length)
        for (letter in word) out.append(keyFor(letter, plainLetters) ?: return null)
        return out.toString()
    }

    /** The letters of [plainLetters] this layout has no key for, under their plain letter if that has one. */
    fun lacking(plainLetters: Map<Char, String>): Map<Char, String> =
        PlainLetters.lacking(plainLetters.filterKeys { it in centres }, centres.keys)

    /** The rule a keyboard with these keys asks the engine under: [FixRule.PLAIN] if it lacks a letter of [plainLetters], else [FixRule.KEYBOARD]. */
    fun rule(plainLetters: Map<Char, String>): FixRule = if (lacking(plainLetters).isEmpty()) FixRule.KEYBOARD else FixRule.PLAIN

    /**
     * The picture of the keys, the digit row included: every key scatters [spreadAcross] key
     * widths, round on the glass. The letters of [plainLetters] this layout has no key for can
     * be restored by a reading whose rule does so.
     */
    fun tapModel(
        spreadAcross: Double = TapModel.SPREAD, plainLetters: Map<Char, String> = emptyMap(), partners: Map<Char, Char> = emptyMap(),
    ): TapModel = TapModel.fromKeyCentres(centres, spreadAcross, spreadAcross / rowInKeyWidths, digits, partners, lacking(plainLetters))

    companion object {
        /**
         * HeliBoard's Turkish Q layout as drawn on a screen 1080 pixels wide: twelve keys 90 pixels
         * wide in the first row, eleven over the same width in the second, the digits ten keys
         * over twelve one row above.
         */
        val TURKISH_Q = Layout(
            "Turkish Q",
            buildMap {
                "qwertyuıopğü".forEachIndexed { n, letter -> put(letter, (45.0 + 90 * n) / 90 to 0.0) }
                "asdfghjklşi".forEachIndexed { n, letter -> put(letter, (50.0 + 98 * n) / 90 to 1.0) }
                "zxcvbnmöç".forEachIndexed { n, letter -> put(letter, (180.0 + 90 * n) / 90 to 2.0) }
            },
            buildMap { "1234567890".forEachIndexed { n, digit -> put(digit, (54.0 + 108 * n) / 90 to -1.0) } },
            TurkishQ.ROW_IN_KEY_WIDTHS,
        )

        /**
         * HeliBoard's layout "qwerty" as drawn on the same screen: ten keys 108 pixels wide in the
         * first row, the second half a key further in, the third a whole key more; the digits
         * over the first row.
         */
        val US = Layout(
            "US",
            buildMap {
                "qwertyuiop".forEachIndexed { n, letter -> put(letter, 0.5 + n to 0.0) }
                "asdfghjkl".forEachIndexed { n, letter -> put(letter, 1.0 + n to 1.0) }
                "zxcvbnm".forEachIndexed { n, letter -> put(letter, 2.0 + n to 2.0) }
            },
            buildMap { "1234567890".forEachIndexed { n, digit -> put(digit, 0.5 + n to -1.0) } },
            165.0 / 108,
        )
    }
}
