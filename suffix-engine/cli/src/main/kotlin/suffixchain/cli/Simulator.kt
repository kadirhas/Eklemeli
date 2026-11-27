package suffixchain.cli

/** What it cost to enter one word: letter keys pressed and suggestions tapped. */
data class TypingCost(val keys: Int, val taps: Int, val endedWithTap: Boolean) {
    /**
     * Total actions including the space after the word. A keyboard that adds the space itself
     * after a tapped suggestion ([tapAddsSpace]) saves that last action.
     */
    fun actions(tapAddsSpace: Boolean): Int = keys + taps + if (tapAddsSpace && endedWithTap) 0 else 1
}

/**
 * A typist who uses the suggestion bar whenever it helps. [suggest] returns the bar for the
 * text typed so far.
 *
 * With [prefixTaps] a tapped slot leaves the word open, so a slot that is only the start of
 * the word is worth tapping. Without it every tap ends the word, as on an ordinary keyboard,
 * and only a slot that is the whole word is tapped.
 */
class Simulator(
    private val prefixTaps: Boolean = true,
    /**
     * False models a keyboard that adds the space itself after a tapped word: a letter typed
     * after a tap then starts the next word, so the typist taps only when taps alone reach
     * the word.
     */
    private val lettersAfterTap: Boolean = true,
    private val suggest: (String) -> List<String>,
) {
    fun type(word: String): TypingCost = if (lettersAfterTap) typeFreely(word) else typeThenTap(word)

    private fun typeThenTap(word: String): TypingCost {
        for (keys in 1..word.length) {
            val taps = tapsToReach(word.substring(0, keys), word)
            if (taps != null) return TypingCost(keys, taps, endedWithTap = taps > 0)
        }
        return TypingCost(word.length, 0, endedWithTap = false)
    }

    /** Fewest taps that turn [form] into [word] without typing a letter, or null. */
    private fun tapsToReach(form: String, word: String): Int? {
        if (form == word) return 0
        var best: Int? = null
        for (slot in suggest(form)) {
            val next = when {
                slot == word -> 0
                slot.length > form.length && word.startsWith(slot) -> tapsToReach(slot, word)
                // A softened form: the slot is not the start of the word but leads to it.
                slot != form && word in suggest(slot) -> 1
                else -> null
            } ?: continue
            if (best == null || next + 1 < best) best = next + 1
        }
        return best
    }

    private fun typeFreely(word: String): TypingCost {
        var typed = ""
        var keys = 0
        var taps = 0
        var endedWithTap = false
        while (typed != word) {
            val slots = if (typed.isEmpty()) emptyList() else suggest(typed)
            val direct = if (prefixTaps) {
                slots.filter { it.length > typed.length && word.startsWith(it) }.maxByOrNull { it.length }
            } else {
                slots.firstOrNull { it == word }
            }
            when {
                direct != null -> {
                    typed = direct
                    taps++
                    endedWithTap = true
                }
                // A slot may lead to the word without being its start: after "yapacak"
                // the bar offers "yapacağım". That is two taps.
                prefixTaps && slots.any { it != typed && word in suggest(it) } -> {
                    typed = word
                    taps += 2
                    endedWithTap = true
                }
                else -> {
                    typed = word.substring(0, typed.length + 1)
                    keys++
                    endedWithTap = false
                }
            }
        }
        return TypingCost(keys, taps, endedWithTap)
    }
}
