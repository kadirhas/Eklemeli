package suffixchain.cli

import suffixchain.engine.LetterSwaps
import suffixchain.engine.TapModel

/**
 * The letter keys of HeliBoard's Turkish Q layout, as drawn on a screen 1080 pixels wide
 * (keys 90 pixels wide), for the terminal tools: the numbers of [Layout.TURKISH_Q], with what
 * only this layout has. The keyboard builds its own table from the keys it shows.
 */
object TurkishQ {
    /** Key centres: x in key widths, y in rows from the top. */
    val centres: Map<Char, Pair<Double, Double>> get() = Layout.TURKISH_Q.centres

    /** The digit keys of the number row, one row above the first letter row: ten keys over twelve. */
    val digits: Map<Char, Pair<Double, Double>> get() = Layout.TURKISH_Q.digits

    val swaps: LetterSwaps = LetterSwaps.fromKeyCentres(centres)

    /**
     * The Turkish letters that are mixed up with each other: each letter with its partner, both
     * ways. The two keys are not neighbours; the other one was hit on purpose.
     */
    val partners: Map<Char, Char> =
        listOf('ı' to 'i', 'o' to 'ö', 'u' to 'ü', 'c' to 'ç', 's' to 'ş', 'g' to 'ğ').flatMap { (a, b) -> listOf(a to b, b to a) }.toMap()

    /** How far apart rows are, in key widths: 165 pixels where a key is 90 wide. */
    const val ROW_IN_KEY_WIDTHS = 165.0 / 90

    /** The picture of the keys, the digit row and the letters that are mixed up included: every key scatters [spreadAcross] key widths, round on the glass. */
    fun tapModel(spreadAcross: Double = TapModel.SPREAD): TapModel = Layout.TURKISH_Q.tapModel(spreadAcross, partners = partners)
}
