package suffixchain.engine

/**
 * How a guess for the next word shares the bar's places with what the bar shows today (design
 * 7.21). The keyboard and the bench both go by this, each with its own kind of entry: [T] is an
 * entry of the bar, and `word` gives its text.
 */
object NextWordBar {
    const val SLOTS = 3

    /** Before a word, the keyboard's own guesses keep this many places in front of the table's. */
    const val KEPT_STOCK = 2

    /**
     * While a word is typed: from this many typed letters the guess stands before today's first
     * entry, with fewer behind it. Chosen on the bench (docs/wp14-notes.md): from the first
     * letter on, which was right at least as often on either half of the recorded sessions.
     */
    const val GUESS_FIRST_FROM = 1

    fun guessFirst(typedLetters: Int): Boolean = typedLetters >= GUESS_FIRST_FROM

    /**
     * From this share ([NextWords.SHARE_FULL] is every time) a guess from the two words before
     * takes the first place before a word (design 7.33). Set on the bench by the rule of 7.33,
     * and never under 30%: 40%, the lowest share at which the moved guesses were right at least
     * three times as often as the entries that lost the place (`docs/wp37-notes.md`).
     */
    const val STRONG_SHARE = 80

    /**
     * True if the table's first guess takes the first place before a word: it comes from the two
     * words before ([fromTwo] of the answer's words do, at its front) and follows them in at
     * least [least] of [NextWords.SHARE_FULL] of the times they stood in a row ([share]).
     */
    fun strong(fromTwo: Int, share: Int, least: Int = STRONG_SHARE): Boolean = fromTwo > 0 && share >= least

    /**
     * The bar before a word: the first [KEPT_STOCK] of [stock], the keyboard's own guesses, then
     * the first of [table] that is not among them, then what is left of both. No word twice.
     * With [strong] the first of [table] stands first, and that bar follows behind it; unless it
     * is the keyboard's own first guess already: then nothing moves and the keyboard's entry
     * keeps the place.
     */
    fun <T> beforeWord(stock: List<T>, table: List<T>, word: (T) -> String, strong: Boolean = false): List<T> {
        val head = stock.take(KEPT_STOCK)
        val best = table.firstOrNull { guess -> head.none { same(word(it), word(guess)) } }
        val bar = head + listOfNotNull(best) + stock.drop(KEPT_STOCK) + table
        val moved = strong && table.isNotEmpty() && ownPlace(stock, word(table[0]), word) != 0
        return distinct(if (moved) table.take(1) + bar else bar, word)
    }

    /**
     * Where [guess] stands among the keyboard's own guesses that keep their places before a word,
     * the first [KEPT_STOCK] of [stock]: 0 for its first, 1 for its second, -1 if it is not one
     * of them.
     */
    fun <T> ownPlace(stock: List<T>, guess: String, word: (T) -> String): Int = stock.take(KEPT_STOCK).indexOfFirst { same(word(it), guess) }

    /** The guesses behind a tapped form, where one is shown: the table's first, then the keyboard's own. */
    fun <T> behindForm(table: List<T>, stock: List<T>, word: (T) -> String): List<T> = distinct(table.take(1) + stock, word)

    /**
     * The one guess while [typed] is being typed: a word of [learned], the keyboard's own guesses
     * for the word before, that starts with the typed letters and is longer, else the first of
     * [table], whose words were asked for with those letters.
     *
     * @param begins whether a word begins with the typed letters: capitals aside, with `ı` and
     *     `i` as two letters, unless the keyboard says otherwise (one without the Turkish letters
     *     types `i` for both)
     */
    fun <T> guess(
        typed: String, learned: List<T>, table: List<T>, word: (T) -> String, begins: (String, String) -> Boolean = Capitals::begins,
    ): T? = learned.firstOrNull { word(it).length > typed.length && begins(word(it), typed) } ?: table.firstOrNull()

    /**
     * The bar while a word is typed, with [guess] in it if a place is left.
     *
     * @param bar today's entries for longer words, best first, without the typed letters and
     *     without an offer
     * @param places how many of them the strip has room for
     * @param kept how many entries at the front keep their place: a correction or a fix
     * @param guessFirst true: the guess takes the first place that is not kept; false: the place
     *     behind today's entry there
     * @return [bar] itself where there is no guess, where its word is among the first [places],
     *     or where its place would lie behind them
     */
    fun <T> whileTyping(bar: List<T>, guess: T?, word: (T) -> String, places: Int, kept: Int, guessFirst: Boolean): List<T> {
        if (guess == null) return bar
        val shown = bar.indexOfFirst { same(word(it), word(guess)) }
        if (shown in 0 until places) return bar
        val at = if (guessFirst) minOf(kept, bar.size) else minOf(kept + 1, bar.size)
        if (at >= places) return bar
        val rest = if (shown < 0) bar else bar.filterIndexed { index, _ -> index != shown }
        return rest.subList(0, at) + guess + rest.subList(at, rest.size)
    }

    /** The same word but for capitals; `ı` and `i` are two letters ([Capitals]). */
    private fun same(a: String, b: String) = Capitals.same(a, b)

    private fun <T> distinct(entries: List<T>, word: (T) -> String): List<T> {
        val kept = ArrayList<T>(entries.size)
        for (entry in entries) if (kept.none { same(word(it), word(entry)) }) kept.add(entry)
        return kept
    }
}
