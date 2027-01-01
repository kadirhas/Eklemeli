package suffixchain.engine

/**
 * Swedish `å` and `ä` typed as a plain `a` on a keyboard without keys for them (design 7.31):
 * one function for the keyboard and for the bench on the PC. Where the plain letters are
 * themselves a word (`ar`, `pa`, `har`), the keyboard's own corrector leaves them; here the
 * word before decides between them and their marked twins (`är`, `år`), through the table of
 * word pairs of 7.21, and the list's count where the table says nothing.
 *
 * Since design 7.34 also where the plain letters are a word nowhere and have two or more marked
 * twins (`ater`: `åter`, `äter`). The keyboard's own corrector writes one of them there, the one
 * its list counts higher, and the same one again after it was taken back. Where it is about to,
 * the rule chooses among the twins: by the word before, then by the order list ([TwinOrder]: the
 * spelling that text has more often), then by the list's count, then the corrector's own word.
 * It chooses only which marked spelling is written where one is written anyway: the sentence's
 * language is not asked, and the typed letters are no candidate.
 *
 * The conditions of the space itself stay with [SpaceRule.mayWrite], asked for [FixFor.TWIN].
 * Nothing is remembered: both twins are words their writer needs.
 */
object MarkedTwins {
    /** The language whose list and table are asked. */
    const val LANGUAGE = "sv"

    /** The plain letter that is typed, and the letters it may stand for. */
    const val PLAIN = 'a'
    const val MARKED = "\u00e5\u00e4"

    /** The fewest typed letters the rule is asked for: a lone `a` is never read as `å`. */
    const val SHORTEST = 2

    /** The most letters `a` in a word: with four there are 80 spellings to ask the list about, with five 242. */
    const val MOST_PLAIN = 4

    /**
     * What chose: a pair of the table behind the word before, or the list's count alone; among the
     * twins of letters that are a word nowhere, [ORDER] where no pair did: the order list, then
     * the list's count, then the corrector's own word.
     */
    enum class Step { PAIR, COUNT, ORDER }

    /**
     * Why the rule may write: the sentence is read as Swedish, or the word before is clearly
     * Swedish; or, for letters that are a word nowhere, the keyboard's own corrector was about to
     * write one of their twins (design 7.34).
     */
    enum class Place(val recorded: String) { READ("read"), BEFORE("before"), CORRECTOR("corrector") }

    /**
     * Of [MARKED] the letters a keyboard with the letter keys [keys], in small letters, has no
     * key for. Empty for a keyboard without an `a` key: a page of signs or digits.
     */
    fun lacking(keys: Set<Char>): String = if (PLAIN !in keys) "" else MARKED.filter { it !in keys }

    /**
     * What the keyboard knows.
     *
     * @param lacking the letters of [MARKED] the keyboard on screen has no key for; a letter it has a key for is never read from an `a`
     * @param before the word before as [Sentences.wordBefore] gives it: [Sentences.START] at the start of a sentence, null where none can be told
     * @param sentenceIsSwedish the sentence is read as Swedish (design 7.22)
     * @param count how the Swedish main list counts a word spelled exactly so, 1 to 255; 0 or below for a word it does not suggest or lacks
     * @param weight the stored weight of a pair of the Swedish table: how often the second word follows the first; 0 where the table lacks the pair
     * @param otherCount for the typed letters in small letters: the highest count another enabled language has for them, on the scale of 7.22; below 0 if none has them
     * @param clearlySwedish Swedish is the only enabled language in which the word is common (the 30 points of 7.22); asked for the word before only
     * @param corrector the keyboard's own correction for the typed letters, as it would be written, where the space is
     *     about to write it and no other rule writes in its place; null where it has none or the caller does not know
     * @param order for plain letters in small letters that are no word of the Swedish list: their marked spellings, the
     *     most frequent in text first ([TwinOrder.of]); empty where the order list lacks them
     */
    class Facts(
        val lacking: String, val before: String?, val sentenceIsSwedish: Boolean,
        val count: (String) -> Int, val weight: (before: String, word: String) -> Int,
        val otherCount: (String) -> Int, val clearlySwedish: (String) -> Boolean,
        val corrector: String? = null, val order: (plain: String) -> List<String> = { emptyList() },
    )

    /**
     * The rule's answer, every word in small letters.
     *
     * @param chosen the typed letters or one of their twins
     * @param writes the twin the space writes; null where [chosen] is the typed letters
     * @param offer where the typed letters were chosen: the twin to show beside them, never written
     * @param second where a twin is written: another marked twin that the table has behind the word before;
     *     at [Place.CORRECTOR] the next twin by the rule's own order, with or without a pair
     */
    class Answer(val chosen: String, val step: Step, val place: Place, val writes: String?, val offer: String?, val second: String?)

    /**
     * What the space makes of [typed], or null where the rule is not asked or may not write.
     *
     * Asked for two letters or more, letters only, with one to [MOST_PLAIN] letters `a` and no
     * capital behind the first, which are a word: of the Swedish list, or of another enabled
     * language, with whose count they then stand. A twin is the typed letters with one or more
     * `a` read as a letter of [Facts.lacking], where the Swedish list counts that spelling above
     * 0, in small letters or, for letters typed with a first capital, with that capital.
     *
     * The place is decided before any list is asked: a sentence read as Swedish; else a word
     * before that is clearly Swedish, and there only a pair of the table writes or offers.
     * Where the table has a candidate behind the word before, the highest weight has it, then
     * the higher count, then the typed letters; without a pair the highest count, then the
     * typed letters. There is no margin (design 7.31, "A margin does not pay").
     *
     * Letters that are a word of no enabled language are asked about only with
     * [Facts.corrector], under [FixRule.twinsOfNoWord] (design 7.34): they have two or more
     * twins and the corrector's word is one of them, capitals aside. The answer is then one of
     * the twins, at [Place.CORRECTOR], whatever the sentence's language: the highest weight behind
     * the word before; where the highest weights are equal, no twin has a pair or no word before
     * can be told, the twin that stands first in [Facts.order], a twin the order lacks behind
     * those it has; then the higher count; then the corrector's own word.
     */
    fun ask(typed: String, rule: FixRule, facts: Facts): Answer? {
        if (!rule.markedTwins || facts.lacking.isEmpty() || typed.length < SHORTEST) return null
        if (!typed.all { it.isLetter() } || (1 until typed.length).any { typed[it].isUpperCase() }) return null
        // Letter by letter and by no language's rules: the capital of the Turkish layout's `i` key is an `i` here.
        val small = String(CharArray(typed.length) { typed[it].lowercaseChar() })
        val plain = small.count { it == PLAIN }
        if (plain == 0 || plain > MOST_PLAIN) return null
        val before = facts.before
        val place = when {
            facts.sentenceIsSwedish -> Place.READ
            before != null && before != Sentences.START && facts.clearlySwedish(before) -> Place.BEFORE
            else -> null
        }
        val corrector = facts.corrector?.takeIf { rule.twinsOfNoWord }
        // Outside the places of 7.31 and without a correction of the keyboard's own no list is asked: nearly every key ends here.
        if (place == null && corrector == null) return null
        val capital = typed[0].isUpperCase()
        fun counted(word: String): Int {
            val asSmall = facts.count(word)
            return if (capital) maxOf(asSmall, facts.count(word.replaceFirstChar { it.titlecaseChar() })) else asSmall
        }
        val own = counted(small)
        val typedCount = if (own > 0) own else facts.otherCount(small)
        val twins = if (typedCount < 0 && corrector == null) emptyList() else
            spellings(small, facts.lacking).mapNotNull { word -> counted(word).takeIf { it > 0 }?.let { Candidate(word, it) } }
        if (typedCount < 0) return if (corrector == null) null else amongTwins(small, twins, corrector, facts)
        if (place == null || twins.isEmpty()) return null
        val typedCandidate = Candidate(small, typedCount)
        if (before != null) for (candidate in twins + typedCandidate) candidate.weight = facts.weight(before, candidate.word)
        // The typed letters stand last, so that a twin has to be ahead to be chosen.
        val byPair = (twins + typedCandidate).any { it.weight > 0 }
        if (!byPair && place == Place.BEFORE) return null
        val best = twins.maxWith(compareBy<Candidate> { it.weight }.thenBy { it.count })
        val twinAhead = best.weight > typedCandidate.weight || (best.weight == typedCandidate.weight && best.count > typedCandidate.count)
        val step = if (byPair) Step.PAIR else Step.COUNT
        if (twinAhead) {
            val second = twins.filter { it !== best && it.weight > 0 }.maxWithOrNull(compareBy<Candidate> { it.weight }.thenBy { it.count })
            return Answer(best.word, step, place, writes = best.word, offer = null, second = second?.word)
        }
        val offered = best.weight > 0 || (place == Place.READ && best.count >= typedCount - rule.twinOfferWithin)
        return Answer(small, step, place, writes = null, offer = best.word.takeIf { offered }, second = null)
    }

    /**
     * Letters that are a word nowhere (design 7.34): which of their [twins] is written where the
     * keyboard's own corrector was about to write [corrector]; null where that is none of them or
     * there is no choice to make.
     */
    private fun amongTwins(small: String, twins: List<Candidate>, corrector: String, facts: Facts): Answer? {
        if (twins.size < 2) return null
        val own = String(CharArray(corrector.length) { corrector[it].lowercaseChar() })
        if (twins.none { it.word == own }) return null
        val before = facts.before
        if (before != null) for (twin in twins) twin.weight = facts.weight(before, twin.word)
        val order = facts.order(small)
        fun place(word: String): Int = order.indexOf(word).let { if (it < 0) Int.MAX_VALUE else it }
        val sorted = twins.sortedWith(
            compareByDescending<Candidate> { it.weight }.thenBy { place(it.word) }.thenByDescending { it.count }.thenBy { if (it.word == own) 0 else 1 },
        )
        val best = sorted[0]
        val step = if (best.weight > sorted[1].weight) Step.PAIR else Step.ORDER
        return Answer(best.word, step, Place.CORRECTOR, writes = best.word, offer = null, second = sorted[1].word)
    }

    private class Candidate(val word: String, val count: Int) {
        var weight = 0
    }

    /** [small] with one or more of its `a` read as a letter of [lacking]: every such spelling, never [small] itself. */
    private fun spellings(small: String, lacking: String): List<String> {
        val places = small.indices.filter { small[it] == PLAIN }
        val choices = lacking.length + 1
        var total = 1
        repeat(places.size) { total *= choices }
        val found = ArrayList<String>(total - 1)
        for (number in 1 until total) {
            val letters = small.toCharArray()
            var rest = number
            for (place in places) {
                val choice = rest % choices
                rest /= choices
                if (choice > 0) letters[place] = lacking[choice - 1]
            }
            found.add(String(letters))
        }
        return found
    }
}
