package suffixchain.engine

/**
 * The order list of design 7.34: for plain letters that are no word of the Swedish list and have
 * two or more spellings with `å` or `ä` in it, those spellings, the most frequent in text first.
 * The rule for marked twins reads it where the letters are a word of no enabled language and no
 * pair of the table speaks ([MarkedTwins.Facts.order]): the list's own counts are wrong about
 * text there (`åter` 146 over `äter` 132, which text has seven times as often).
 *
 * The file is UTF-8, one line per plain spelling, sorted: the plain letters, a tab, and the
 * spellings with a tab between them. The builder tool writes it from the text the pairs were
 * counted on (`next-pack --order-out`); it ships beside the Swedish table.
 */
class TwinOrder private constructor(private val byPlain: Map<String, List<String>>) {
    /** How many plain spellings the list has. */
    val size: Int get() = byPlain.size

    /** The marked spellings of [plain], in small letters, the most frequent first; empty where the list lacks them. */
    fun of(plain: String): List<String> = byPlain[plain] ?: emptyList()

    companion object {
        /** A list without a line: every question is answered with nothing. */
        val NONE = TwinOrder(emptyMap())

        /**
         * @throws IllegalArgumentException for a line that is no line of the list: fewer than two
         *     spellings, a spelling twice, one that is not the plain letters with a marked letter
         *     for one or more `a`, or plain letters that stand twice
         */
        fun read(lines: Sequence<String>): TwinOrder {
            val byPlain = HashMap<String, List<String>>()
            for (line in lines) {
                if (line.isEmpty()) continue
                val fields = line.split('\t')
                val plain = fields[0]
                val spellings = fields.drop(1)
                require(spellings.size >= 2 && spellings.toSet().size == spellings.size) { "the order list's line \"$line\" does not name two spellings or more" }
                require(plain.none { it in MarkedTwins.MARKED } && spellings.all { it != plain && plainOf(it) == plain }) {
                    "the order list's line \"$line\" names a spelling that is not its plain letters with a mark"
                }
                require(byPlain.put(plain, spellings) == null) { "the order list has \"$plain\" twice" }
            }
            return TwinOrder(byPlain)
        }

        /** The lines of a file for [read]: one per plain spelling of [order], sorted. */
        fun lines(order: Map<String, List<String>>): List<String> = order.toSortedMap().map { (plain, spellings) -> plain + "\t" + spellings.joinToString("\t") }

        /** [word] with every marked letter as the `a` that is typed for it. */
        fun plainOf(word: String): String = if (word.none { it in MarkedTwins.MARKED }) word else
            String(CharArray(word.length) { if (word[it] in MarkedTwins.MARKED) MarkedTwins.PLAIN else word[it] })
    }
}
