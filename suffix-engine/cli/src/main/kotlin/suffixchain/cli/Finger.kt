package suffixchain.cli

import suffixchain.engine.Tap
import java.util.Locale
import java.util.Random

/**
 * Types words as a finger would, on the Turkish Q layout unless another is given: every tap is
 * drawn around the middle of its key, and the key under the tap is the letter that comes out.
 * The same for every run.
 *
 * @param spreadAcross how wide the taps scatter, in key widths; the scatter is round on the glass
 * @param shift for single keys, how far off their middle this finger aims, in key widths and rows
 * @param plainLetters the letters a layout may lack, under the plain letter whose key the finger
 *     then aims at ("o" for "ö"); a letter with a key of its own is typed on that
 */
class Finger(
    val spreadAcross: Double,
    private val shift: Map<Char, Pair<Double, Double>> = emptyMap(),
    private val seed: Long = 20261201L,
    val layout: Layout = Layout.TURKISH_Q,
    val plainLetters: Map<Char, String> = emptyMap(),
) {
    /** What came out: the [letters], where each was tapped, and how many taps fell on another key than the one aimed at. */
    class Typed(val letters: String, val taps: List<Tap>, val wrong: Int)

    private val spreadDown = spreadAcross / layout.rowInKeyWidths
    private val model = layout.tapModel()

    val shiftedLetters: Set<Char> get() = shift.keys

    val name: String = "scatter ${f(spreadAcross)} of a key width" +
        shift.entries.joinToString("") { (letter, by) -> ", $letter hit ${f(by.first)} key widths off" }

    /** Null if a letter of [word] has no key. [attempt] gives another draw of the same word. */
    fun type(word: String, attempt: Int = 0): Typed? {
        val random = Random((word.hashCode() * 31L + seed) xor (attempt * -0x61c8864680b583ebL))
        val letters = StringBuilder(word.length)
        val taps = ArrayList<Tap>(word.length)
        var wrong = 0
        for (letter in word) {
            val key = layout.keyFor(letter, plainLetters) ?: return null
            val middle = layout.centres.getValue(key)
            val off = shift[key]
            val tap = Tap(
                middle.first + (off?.first ?: 0.0) + random.nextGaussian() * spreadAcross,
                middle.second + (off?.second ?: 0.0) + random.nextGaussian() * spreadDown,
            )
            val hit = model.keyAt(tap) ?: return null
            if (hit != key) wrong++
            letters.append(hit)
            taps.add(tap)
        }
        return Typed(letters.toString(), taps, wrong)
    }

    /** The first of [attempts] draws of [word], beginning with draw [from], in which every tap hits its key; null if none does. */
    fun typeCleanly(word: String, attempts: Int = 20, from: Int = 0): Typed? {
        for (attempt in from until from + attempts) {
            val typed = type(word, attempt) ?: return null
            if (typed.wrong == 0) return typed
        }
        return null
    }

    private fun f(value: Double) = "%.2f".format(Locale.ROOT, value)
}
