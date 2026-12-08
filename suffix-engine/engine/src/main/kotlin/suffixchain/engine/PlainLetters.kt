package suffixchain.engine

/**
 * The letters of a language that a keyboard may have no key for, each under the plain letter
 * that is typed instead: "ö" under "o". A pair goes one way: the plain letter may stand for the
 * other, never the other for the plain letter. The engine knows no such letters by itself: a
 * pack names them.
 */
object PlainLetters {
    private const val BETWEEN_PAIRS = ' '
    private const val INSIDE_PAIR = ':'

    /** "c:ç g:ğ i:ı" for {c=ç, g=ğ, i=ı}; keys in order; "" for an empty map. */
    fun encode(pairs: Map<Char, String>): String {
        for ((plain, others) in pairs) {
            require(others.isNotEmpty() && (others + plain).none { it == BETWEEN_PAIRS || it == INSIDE_PAIR || it == '\n' }) {
                "the plain letter '$plain' has no letters or a reserved character: '$others'"
            }
        }
        return pairs.entries.sortedBy { it.key }.joinToString(BETWEEN_PAIRS.toString()) { "${it.key}$INSIDE_PAIR${it.value}" }
    }

    /** Reads what [encode] wrote. Fails with IllegalArgumentException on anything else. */
    fun decode(text: String): Map<Char, String> {
        if (text.isEmpty()) return emptyMap()
        val pairs = LinkedHashMap<Char, String>()
        for (pair in text.split(BETWEEN_PAIRS)) {
            require(pair.length >= 3 && pair[1] == INSIDE_PAIR && pair.indexOf(INSIDE_PAIR, 2) < 0 && pair[0] != INSIDE_PAIR) {
                "'$pair' is not a plain letter with the letters it stands for"
            }
            require(pairs.put(pair[0], pair.substring(2)) == null) { "the plain letter '${pair[0]}' is named twice" }
        }
        return pairs
    }

    /** [pairs] without every letter that is in [keys]; a plain letter with nothing left is dropped. */
    fun lacking(pairs: Map<Char, String>, keys: Set<Char>): Map<Char, String> =
        pairs.mapValues { (_, others) -> others.filter { it !in keys } }.filterValues { it.isNotEmpty() }

    /**
     * True if [written] is [typed] with letters restored and nothing else changed: the same
     * length, at least one letter differs, and every letter that differs is one that [pairs]
     * names under the letter typed there. Both in small letters, as the engine reads them.
     */
    fun isRestoreOf(typed: String, written: String, pairs: Map<Char, String>): Boolean {
        if (typed.length != written.length) return false
        var restored = false
        for (at in typed.indices) {
            if (typed[at] == written[at]) continue
            if (pairs[typed[at]]?.contains(written[at]) != true) return false
            restored = true
        }
        return restored
    }
}
