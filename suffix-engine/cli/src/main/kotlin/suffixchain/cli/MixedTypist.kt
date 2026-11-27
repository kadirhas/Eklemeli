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
    /**
     * True: after an automatic space the bar still offers continuations of the word, and
     * tapping one removes the space. False: the bar has moved on to the next word, so the
     * typist must delete the space before tapping, as on an ordinary keyboard.
     */
    private val tapsAfterAutoSpace: Boolean = true,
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
        val spaceInTheWay = afterTap && autoSpace(typed)
        val letter = if (spaceInTheWay) Cost(2, 1) else Cost(1, 0)
        var best = letter + cost(word.substring(0, typed.length + 1), false, word, memo)
        val tap = if (spaceInTheWay && !tapsAfterAutoSpace) Cost(2, 1) else Cost(1, 0)

        if (typed.isNotEmpty()) {
            for (slot in suggest(typed)) {
                val viaSlot = when {
                    slot.length > typed.length && word.startsWith(slot) -> tap + cost(slot, true, word, memo)
                    // A softened form: the slot is not the start of the word but offers it.
                    slot != typed && word in suggest(slot) -> {
                        val secondTap = if (autoSpace(slot) && !tapsAfterAutoSpace) Cost(2, 1) else Cost(1, 0)
                        tap + secondTap + cost(word, true, word, memo)
                    }
                    else -> continue
                }
                if (viaSlot < best) best = viaSlot
            }
        }
        memo[typed to afterTap] = best
        return best
    }
}
