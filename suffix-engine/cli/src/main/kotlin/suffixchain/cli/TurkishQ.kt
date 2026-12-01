package suffixchain.cli

import suffixchain.engine.LetterSwaps
import suffixchain.engine.TapModel

/**
 * The letter keys of HeliBoard's Turkish Q layout, as drawn on a screen 1080 pixels wide
 * (keys 90 pixels wide), for the terminal tools. The keyboard builds its own table from the
 * keys it shows.
 */
object TurkishQ {
    /** Key centres: x in key widths, y in rows from the top. */
    val centres: Map<Char, Pair<Double, Double>> = buildMap {
        "qwertyuıopğü".forEachIndexed { n, letter -> put(letter, (45.0 + 90 * n) / 90 to 0.0) }
        "asdfghjklşi".forEachIndexed { n, letter -> put(letter, (50.0 + 98 * n) / 90 to 1.0) }
        "zxcvbnmöç".forEachIndexed { n, letter -> put(letter, (180.0 + 90 * n) / 90 to 2.0) }
    }

    val swaps: LetterSwaps = LetterSwaps.fromKeyCentres(centres)

    /** How far apart rows are, in key widths: 165 pixels where a key is 90 wide. */
    const val ROW_IN_KEY_WIDTHS = 165.0 / 90

    /** The picture of the keys: every key scatters [spreadAcross] key widths, round on the glass. */
    fun tapModel(spreadAcross: Double = TapModel.SPREAD): TapModel =
        TapModel.fromKeyCentres(centres, spreadAcross, spreadAcross / ROW_IN_KEY_WIDTHS)
}
