package suffixchain.engine

/**
 * Swedish `å` and `ä` typed as a plain `a` on a keyboard without keys for them (design 7.31):
 * one function for the keyboard and for the bench on the PC. Where the plain letters are
 * themselves a word (`ar`, `pa`, `har`), the keyboard's own corrector leaves them; here the
 * word before decides between them and their marked twins (`är`, `år`), through the table of
 * word pairs of 7.21, and the list's count where the table says nothing.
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

    /** What chose: a pair of the table behind the word before, or the list's count alone. */
    enum class Step { PAIR, COUNT }

    /** Why the rule may write: the sentence is read as Swedish, or the word before is clearly Swedish. */
    enum class Place(val recorded: String) { READ("read"), BEFORE("before") }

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
     */
    class Facts(
        val lacking: String, val before: String?, val sentenceIsSwedish: Boolean,
        val count: (String) -> Int, val weight: (before: String, word: String) -> Int,
        val otherCount: (String) -> Int, val clearlySwedish: (String) -> Boolean,
    )

    /**
     * The rule's answer, every word in small letters.
     *
     * @param chosen the typed letters or one of their twins
     * @param writes the twin the space writes; null where [chosen] is the typed letters
     * @param offer where the typed letters were chosen: the twin to show beside them, never written
     * @param second where a twin is written: another marked twin that the table has behind the word before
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
            else -> return null
        }
        val capital = typed[0].isUpperCase()
        fun counted(word: String): Int {
            val asSmall = facts.count(word)
            return if (capital) maxOf(asSmall, facts.count(word.replaceFirstChar { it.titlecaseChar() })) else asSmall
        }
        val own = counted(small)
        val typedCount = if (own > 0) own else facts.otherCount(small)
        if (typedCount < 0) return null
        val twins = spellings(small, facts.lacking).mapNotNull { word -> counted(word).takeIf { it > 0 }?.let { Candidate(word, it) } }
        if (twins.isEmpty()) return null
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
