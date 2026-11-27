package suffixchain.cli

/**
 * A typist for the mixed model: a tap keeps the word open, and after some taps the keyboard
 * adds the space by itself ([autoSpace] says after which forms). If the word was not finished
 * the typist deletes that space before typing the next letter. Unlike [Simulator] this typist
 * always finds the cheapest way to enter the word.
 */
class MixedTypist(
    private val suggest: (String) -> List<String>,
    private val autoSpace: (String) -> Boolean,
) {
    /** [actions] includes the space after the word; [deletedSpaces] counts wrong automatic spaces. */
    data class Cost(val actions: Int, val deletedSpaces: Int) : Comparable<Cost> {
        operator fun plus(other: Cost) = Cost(actions + other.actions, deletedSpaces + other.deletedSpaces)
        override fun compareTo(other: Cost) = compareValuesBy(this, other, { it.actions }, { it.deletedSpaces })
    }

    fun type(word: String): Cost = cost("", false, word, HashMap())

    private fun cost(typed: String, afterTap: Boolean, word: String, memo: HashMap<Pair<String, Boolean>, Cost>): Cost {
        if (typed == word) return if (afterTap && autoSpace(typed)) Cost(0, 0) else Cost(1, 0)
        memo[typed to afterTap]?.let { return it }

        // Type the next letter; after an automatic space that space has to go first.
        val letter = if (afterTap && autoSpace(typed)) Cost(2, 1) else Cost(1, 0)
        var best = letter + cost(word.substring(0, typed.length + 1), false, word, memo)

        if (typed.isNotEmpty()) {
            for (slot in suggest(typed)) {
                val viaSlot = when {
                    slot.length > typed.length && word.startsWith(slot) -> Cost(1, 0) + cost(slot, true, word, memo)
                    // A softened form: the slot is not the start of the word but offers it.
                    slot != typed && word in suggest(slot) -> Cost(2, 0) + cost(word, true, word, memo)
                    else -> continue
                }
                if (viaSlot < best) best = viaSlot
            }
        }
        memo[typed to afterTap] = best
        return best
    }
}
