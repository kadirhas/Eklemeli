package suffixchain.engine

import java.util.Locale

/** One slot of the suggestion bar: the whole word as it would read after the tap. */
data class Suggestion(
    val text: String,
    /** How often text was seen passing through this form. */
    val score: Long,
    /** How many suffixes (or, before the stem is complete, stem plus suffixes) the tap adds. */
    val steps: Int,
)

data class EngineOptions(
    val slots: Int = 3,
    /** The longest step one tap may take. */
    val maxSteps: Int = 3,
    /** Fill the bar with forms that do not extend each other before repeating a branch. */
    val preferDistinct: Boolean = false,
)

/**
 * Answers one question: given the letters typed so far, which longer forms of this word are
 * most likely? It has no grammar of its own; everything comes from the counts in the pack.
 * An engine can be used from several threads at once.
 */
class SuffixEngine(
    private val pack: CompiledPack,
    private val options: EngineOptions = EngineOptions(),
) {
    /** Compiles [tree] in memory first. Meant for tests and tools; an app opens a compiled file. */
    constructor(tree: LanguagePack, options: EngineOptions = EngineOptions()) :
        this(CompiledPack.open(PackCompiler.compileToBuffer(tree, options)), options)

    private val locale: Locale = Locale.forLanguageTag(pack.language)

    /** The pack's precomputed answers were ranked for one set of options; use them only then. */
    private val canUsePrecomputed: Boolean =
        pack.compiledMaxSteps == options.maxSteps && pack.compiledPreferDistinct == options.preferDistinct &&
            if (options.preferDistinct) options.slots == pack.answersPerPrefix else options.slots <= pack.answersPerPrefix

    fun suggest(typed: String): List<Suggestion> = normalize(typed)?.let(::suggestNormalized) ?: emptyList()

    private fun suggestNormalized(text: String): List<Suggestion> {
        if (canUsePrecomputed) {
            val prefix = pack.findPrefix(text)
            if (prefix >= 0) {
                return List(minOf(options.slots, pack.answerCount(prefix))) { i ->
                    Suggestion(pack.surface(pack.answerSurface(prefix, i)), pack.answerScore(prefix, i), pack.answerSteps(prefix, i))
                }
            }
        }
        return rankNormalized(text)
    }

    /**
     * [word] as the pack writes its forms: in small letters by the pack's language. Null if it
     * is empty, too long, or has anything but letters. The questions about stems below take
     * their words in this form.
     */
    fun normalized(word: String): String? = normalize(word)

    /** True if [form] is a complete written form in the pack, in any capitalisation. */
    fun knows(form: String): Boolean {
        val text = normalize(form) ?: return false
        return pack.findSurface(text) >= 0
    }

    /** Share of occurrences in which the word ended at exactly this form; 0.0 if unknown. */
    fun endShare(form: String): Double {
        val text = normalize(form) ?: return 0.0
        return endShareOfSurface(pack.findSurface(text))
    }

    /** How often the text the pack was built from had exactly this word, in any capitalisation; 0 if unknown. */
    fun wordCount(form: String): Long {
        val surface = normalize(form)?.let(pack::findSurface) ?: return 0L
        if (surface < 0) return 0L
        var count = 0L
        for (slot in pack.firstNodeSlot(surface) until pack.firstNodeSlot(surface + 1)) count += pack.endCount(pack.nodeInSlot(slot))
        return count
    }

    /** True if a word of the pack begins with [start], or is it; [start] as [normalized] gives it. */
    fun begins(start: String): Boolean {
        val at = pack.lowerBound(start)
        return at < pack.surfaceCount && pack.surfaceStartsWith(at, start)
    }

    /**
     * The letters with which words of the pack go on after [start], in the order of their codes;
     * [start] as [normalized] gives it, or empty for the first letters. The placeholders of the
     * suffix classes are left out.
     */
    fun lettersAfter(start: String): String {
        val letters = StringBuilder()
        var at = pack.lowerBound(start)
        while (at < pack.surfaceCount && pack.surfaceStartsWith(at, start)) {
            if (pack.surfaceLength(at) == start.length) {
                at++
                continue
            }
            val next = pack.surfaceChar(at, start.length)
            if (!StemRule.isMark(next)) letters.append(next)
            if (next == Char.MAX_VALUE) break
            // on to the first word that goes on with a later letter
            at = pack.lowerBound(start + (next + 1))
        }
        return letters.toString()
    }

    /** The letters the pack's words are written with: those that stand first or second in a word. */
    val alphabet: String by lazy {
        val first = lettersAfter("")
        (first.toList() + first.flatMap { lettersAfter(it.toString()).toList() }).distinct().sorted().joinToString("")
    }

    /** The length of the longest start of [typed] with which a word of the pack begins; 0 if none. */
    fun knownStart(typed: String): Int {
        val text = normalize(typed) ?: return 0
        for (length in text.length downTo 1) {
            val start = text.substring(0, length)
            val at = pack.lowerBound(start)
            if (at < pack.surfaceCount && pack.surfaceStartsWith(at, start)) return length
        }
        return 0
    }

    private fun endShareOfSurface(surface: Int): Double {
        if (surface < 0) return 0.0
        var end = 0L
        var pass = 0L
        for (slot in pack.firstNodeSlot(surface) until pack.firstNodeSlot(surface + 1)) {
            val node = pack.nodeInSlot(slot)
            end += pack.endCount(node)
            pass += pack.passCount(node)
        }
        return if (pass == 0L) 0.0 else end.toDouble() / pass
    }

    // ---- stems that are not in the pack -----------------------------------------------------

    /** How stems outside the pack find their suffixes; null if this pack cannot continue them. */
    val stemRule: StemRule? get() = pack.stemRule

    /** The letters a keyboard may lack, under the plain letter typed instead; empty if the pack names none. */
    val plainLetters: Map<Char, String> get() = pack.plainLetters

    /** The names the pack carries; [Names.NONE] if it has none. */
    val names: Names get() = pack.names

    /**
     * A name with a suffix chain behind it, as it is written.
     *
     * @param written the name's spelling and the chain as the pack spells it, the mark included
     * @param count how often the form is written, as far as the pack can tell: the name's count
     *     for the name alone, else the name's count times the share of the chain among everything
     *     that follows a name of its class
     */
    class NameForm(val written: String, val count: Long)

    /**
     * [name] followed by the letters [rest], which never hold the mark: the form if [rest] is a
     * complete chain of the name's class, else null. Without [typedMark]: only a name that is not
     * [Name.onlyTypedMark], with a chain under the name mark, with or without the mark in its
     * spelling. With [typedMark]: any name, only chains spelled with the mark, the typed-name
     * marks included. [rest] empty is the name alone. A name that takes no mark ([Name.noMark])
     * is written without it where none was typed.
     *
     * The class is the name's harmony group by its letters and the ending group of its last
     * letter; a name none of whose letters decides a harmony group has no chains.
     */
    fun nameForm(name: Name, rest: String, typedMark: Boolean): NameForm? {
        if (!typedMark && name.onlyTypedMark) return null
        if (rest.isEmpty()) return NameForm(name.spelling, name.count)
        val surface = nameChain(name, rest, typedMark)
        if (surface < 0) return null
        val total = nameClassTotal(name)
        val count = if (total <= 0L) 1L else maxOf(1L, Math.round(name.count.toDouble() * endCountOf(surface) / total))
        return NameForm(name.spelling + chainAsWritten(name, pack.surface(surface).substring(1), typedMark), count)
    }

    /**
     * Share of the uses of [name] in which the word ended at exactly the form [nameForm] reads
     * from [rest], among those that pass through it: read from the chains of the name's class, as
     * [stemEndShare] reads a learned stem's. For the name alone, the share of all words of its
     * class that carry no chain. 0.0 if [rest] is no complete chain.
     */
    fun nameEndShare(name: Name, rest: String, typedMark: Boolean): Double {
        if (!typedMark && name.onlyTypedMark) return 0.0
        if (rest.isNotEmpty()) return endShareOfSurface(nameChain(name, rest, typedMark))
        val marks = nameMarks(name) ?: return 0.0
        return endShareOfSurface(pack.findSurface(marks.first.toString()))
    }

    /** True if a chain that [nameForm] would accept begins with [rest]. */
    fun nameChainBegins(name: Name, rest: String, typedMark: Boolean): Boolean {
        if (!typedMark && name.onlyTypedMark) return false
        if (rest.isEmpty()) return true
        val marks = nameMarks(name) ?: return false
        val mark = names.mark
        if (mark != null && mark in rest) return false
        if (mark != null && begins("${marks.first}$mark$rest")) return true
        return if (typedMark) mark != null && begins("${marks.second}$mark$rest") else begins("${marks.first}$rest")
    }

    /** [chain], what follows [name] as the pack spells it: without the mark for a name that takes none, unless the mark was typed. */
    private fun chainAsWritten(name: Name, chain: String, typedMark: Boolean): String {
        val mark = names.mark
        return if (name.noMark && !typedMark && mark != null && chain.startsWith(mark)) chain.substring(1) else chain
    }

    /**
     * The next forms of [name] after the letters [rest], as written, most likely first; the rules
     * of [nameForm]. A form's score is the name's count times the share of the words of its
     * class that pass through the form.
     */
    fun nameSteps(name: Name, rest: String, typedMark: Boolean): List<Suggestion> {
        if (!typedMark && name.onlyTypedMark) return emptyList()
        val marks = nameMarks(name) ?: return emptyList()
        val mark = names.mark
        if (mark != null && mark in rest) return emptyList()
        // The chains are looked up as they are spelled: behind the mark, and without it or under the typed-name mark.
        val starts = ArrayList<String>(2)
        if (typedMark) {
            if (mark == null) return emptyList()
            starts.add("${marks.first}$mark$rest")
            starts.add("${marks.second}$mark$rest")
        } else {
            if (mark != null && rest.isNotEmpty()) starts.add("${marks.first}$mark$rest")
            starts.add("${marks.first}$rest")
        }
        val total = nameClassTotal(name)
        if (total <= 0L) return emptyList()
        val steps = ArrayList<Suggestion>()
        for (start in starts) {
            for (step in suggestNormalized(start)) {
                val score = maxOf(1L, Math.round(name.count.toDouble() * step.score / total))
                steps.add(Suggestion(name.spelling + chainAsWritten(name, step.text.substring(1), typedMark), score, step.steps))
            }
        }
        steps.sortWith(compareByDescending<Suggestion> { it.score }.thenBy { it.text })
        return steps.distinctBy { it.text }.take(options.slots)
    }

    /** The placeholders of [name]'s class: for the chains read from joined letters, and for those read only behind a typed mark. */
    private fun nameMarks(name: Name): Pair<Char, Char>? {
        val rule = stemRule ?: return null
        val harmony = rule.harmonyOf(name.letters)
        if (harmony < 0) return null
        val ending = rule.endingOf(name.letters)
        return rule.nameMark(harmony, ending) to rule.typedNameMark(harmony, ending)
    }

    /**
     * The surface of the chain [rest] behind [name], as [nameForm] reads it, or -1. Where the
     * same letters are a chain behind the mark and one without it, the more frequent counts;
     * behind a typed mark, a chain that is also read from joined letters counts as that one.
     */
    private fun nameChain(name: Name, rest: String, typedMark: Boolean): Int {
        val marks = nameMarks(name) ?: return -1
        val mark = names.mark
        if (mark != null && mark in rest) return -1
        val marked = if (mark == null) -1 else pack.findSurface("${marks.first}$mark$rest")
        if (typedMark) return if (marked >= 0 || mark == null) marked else pack.findSurface("${marks.second}$mark$rest")
        val bare = pack.findSurface("${marks.first}$rest")
        if (marked < 0 || bare < 0) return maxOf(marked, bare)
        return if (endCountOf(bare) > endCountOf(marked)) bare else marked
    }

    private fun endCountOf(surface: Int): Long {
        var count = 0L
        for (slot in pack.firstNodeSlot(surface) until pack.firstNodeSlot(surface + 1)) count += pack.endCount(pack.nodeInSlot(slot))
        return count
    }

    /** For each class of names: how often a word ended in any chain of its two marks, the name alone included. */
    private val nameClassTotals = java.util.concurrent.ConcurrentHashMap<Char, Long>()

    private fun nameClassTotal(name: Name): Long {
        val marks = nameMarks(name) ?: return 0L
        return nameClassTotals.getOrPut(marks.first) {
            var total = 0L
            for (mark in listOf(marks.first, marks.second)) {
                val start = mark.toString()
                var surface = pack.lowerBound(start)
                while (surface < pack.surfaceCount && pack.surfaceStartsWith(surface, start)) total += endCountOf(surface++)
            }
            total
        }
    }

    /** [letter] as a capital by the pack's language, or [letter] itself if its capital is not one character. */
    fun capital(letter: Char): Char = letter.toString().uppercase(locale).singleOrNull() ?: letter

    /** Longer forms of a stem from outside the pack, as whole words, best first. */
    class StemSteps(val nouns: List<Suggestion>, val verbs: List<Suggestion>) {
        fun isEmpty(): Boolean = nouns.isEmpty() && verbs.isEmpty()
    }

    /**
     * The next steps for [stem] followed by the letters [rest], if the stem takes its suffixes
     * like the native stems of harmony group [harmony]: used as it is, the way a noun is, and
     * made into a verb.
     */
    fun stemSteps(stem: String, rest: String, harmony: Int): StemSteps {
        val rule = stemRule ?: return StemSteps(emptyList(), emptyList())
        fun inClass(mark: Char) = suggestNormalized(mark + rest).map { it.copy(text = stem + it.text.substring(1)) }
        return StemSteps(inClass(rule.nounMark(harmony, rule.endingOf(stem))), inClass(rule.verbMark(harmony)))
    }

    /**
     * True if a suffix chain of [stem]'s class in harmony group [harmony] begins with [rest], or
     * is it: used as it is, the way a noun is, or made into a verb.
     */
    fun stemChainBegins(stem: String, rest: String, harmony: Int): Boolean {
        val rule = stemRule ?: return false
        return begins(rule.nounMark(harmony, rule.endingOf(stem)) + rest) || begins(rule.verbMark(harmony) + rest)
    }

    /**
     * The verb form to show first for [stem] in harmony group [harmony] ("pushladım"), as the
     * pack's rule names it, or null if the class does not have it.
     */
    fun stemVerbExample(stem: String, harmony: Int): Suggestion? {
        val rule = stemRule ?: return null
        val example = rule.verbExampleOf(harmony)
        val surface = if (example.isEmpty()) -1 else pack.findSurface(rule.verbMark(harmony) + example)
        if (surface < 0) return null
        var score = 0L
        var steps = 1
        for (slot in pack.firstNodeSlot(surface) until pack.firstNodeSlot(surface + 1)) {
            val node = pack.nodeInSlot(slot)
            score += pack.passCount(node)
            steps = maxOf(steps, pack.depth(node) + 1)
        }
        return Suggestion(stem + example, score, steps)
    }

    /** The harmony groups in which [rest] is a complete suffix chain after [stem]. */
    fun harmoniesOfChain(stem: String, rest: String): List<Int> {
        val rule = stemRule ?: return emptyList()
        return (0 until rule.harmonyCount).filter { chainSurface(rule, stem, rest, it) >= 0 }
    }

    /** As [endShare], for [stem] with the suffix chain [rest] in harmony group [harmony]. */
    fun stemEndShare(stem: String, rest: String, harmony: Int): Double {
        val rule = stemRule ?: return 0.0
        return endShareOfSurface(chainSurface(rule, stem, rest, harmony))
    }

    /** [word] and every shorter form it is built on, as the pack writes them; empty if unknown. */
    fun formsThrough(word: String): List<String> = formsThroughSurface(pack.findSurface(word)) { it }

    /** As [formsThrough], for [stem] with the suffix chain [rest] in harmony group [harmony]. */
    fun stemFormsThrough(stem: String, rest: String, harmony: Int): List<String> {
        val rule = stemRule ?: return emptyList()
        return formsThroughSurface(chainSurface(rule, stem, rest, harmony)) { stem + it.substring(1) }
    }

    /** The pack's most frequent complete words, most frequent first. */
    fun commonWords(count: Int): List<String> = mostCommon.take(count)

    private val mostCommon: List<String> by lazy {
        // One pass over all forms, keeping the best few in a small sorted list.
        val best = ArrayList<Pair<Long, Int>>(COMMON_WORDS + 1)
        for (surface in 0 until pack.surfaceCount) {
            if (StemRule.isMark(pack.surfaceFirstChar(surface))) continue
            var ends = 0L
            for (slot in pack.firstNodeSlot(surface) until pack.firstNodeSlot(surface + 1)) ends += pack.endCount(pack.nodeInSlot(slot))
            if (best.size == COMMON_WORDS && ends <= best[best.size - 1].first) continue
            var at = best.size
            while (at > 0 && best[at - 1].first < ends) at--
            best.add(at, ends to surface)
            if (best.size > COMMON_WORDS) best.removeAt(best.size - 1)
        }
        best.map { pack.surface(it.second) }
    }

    /** The surface of [rest] in the stem's noun class, else in its verb class, else -1. */
    private fun chainSurface(rule: StemRule, stem: String, rest: String, harmony: Int): Int {
        val asNoun = pack.findSurface(rule.nounMark(harmony, rule.endingOf(stem)) + rest)
        return if (asNoun >= 0 || rest.isEmpty()) asNoun else pack.findSurface(rule.verbMark(harmony) + rest)
    }

    private inline fun formsThroughSurface(surface: Int, written: (String) -> String): List<String> {
        if (surface < 0) return emptyList()
        val forms = LinkedHashSet<String>()
        for (slot in pack.firstNodeSlot(surface) until pack.firstNodeSlot(surface + 1)) {
            var node = pack.nodeInSlot(slot)
            while (node >= 0) {
                val at = pack.surfaceOf(node)
                if (at >= 0) forms.add(written(pack.surface(at)))
                node = pack.parent(node)
            }
        }
        return forms.toList()
    }

    /**
     * Ranks [text] as it is written in the pack, without looking at precomputed answers. The
     * pack compiler uses this to make them.
     */
    internal fun rankExact(text: String): List<Suggestion> = rankNormalized(text)

    /**
     * [word] in small letters if it is letters and digits with at least one of each: what is
     * left on the screen when a digit of the number row was hit for a letter. Else null.
     */
    fun normalizedWithDigits(word: String): String? {
        if (word.isEmpty() || word.length > MAX_TYPED_LENGTH) return null
        val text = word.lowercase(locale)
        return if (text.all(Char::isLetterOrDigit) && text.any(Char::isDigit) && text.any(Char::isLetter)) text else null
    }

    private fun normalize(typed: String): String? {
        if (typed.isEmpty() || typed.length > MAX_TYPED_LENGTH) return null
        val text = typed.lowercase(locale)
        return if (text.all(Char::isLetter)) text else null
    }

    private fun rankNormalized(text: String): List<Suggestion> {
        val candidates = HashMap<Int, Candidate>()

        // Forms that extend the typed letters.
        var surface = pack.lowerBound(text)
        while (surface < pack.surfaceCount && pack.surfaceStartsWith(surface, text)) {
            if (pack.surfaceLength(surface) > text.length) {
                for (slot in pack.firstNodeSlot(surface) until pack.firstNodeSlot(surface + 1)) {
                    consider(pack.nodeInSlot(slot), -1, text.length, candidates)
                }
            }
            surface++
        }
        // Forms built on exactly the typed word. These need not extend its letters:
        // "kitap" continues as "kitabı".
        val exact = pack.findSurface(text)
        if (exact >= 0) {
            for (slot in pack.firstNodeSlot(exact) until pack.firstNodeSlot(exact + 1)) {
                val node = pack.nodeInSlot(slot)
                val deepest = pack.depth(node) + options.maxSteps
                for (below in node + 1 until pack.subtreeEnd(node)) {
                    if (pack.depth(below) <= deepest) consider(below, exact, text.length, candidates)
                }
            }
        }

        // Equal scores are ordered by text; surface ids are already in text order.
        val ranked = candidates.values.sortedWith(compareByDescending<Candidate> { it.score }.thenBy { it.surface })
        return pick(ranked).map { Suggestion(pack.surface(it.surface), it.score, it.steps) }
    }

    private fun consider(node: Int, typedSurface: Int, typedLength: Int, candidates: HashMap<Int, Candidate>) {
        val surface = pack.surfaceOf(node)
        if (surface < 0 || surface == typedSurface) return
        val steps = stepsFromTyped(node, typedLength)
        if (steps > options.maxSteps) return
        val candidate = candidates.getOrPut(surface) { Candidate(surface) }
        if (node in candidate.nodes) return
        candidate.nodes.add(node)
        candidate.score += pack.passCount(node)
        candidate.steps = minOf(candidate.steps, steps)
    }

    /**
     * Steps are counted from the longest form the user has already completed: the deepest
     * ancestor whose written form is no longer than the typed text. The letters need not
     * match, because a stem can change when a suffix follows ("git" is typed as "gid" in
     * "gidiyor"). With no such ancestor the stem itself is still being typed, and finishing
     * it counts as the first step.
     */
    private fun stepsFromTyped(node: Int, typedLength: Int): Int {
        var ancestor = pack.parent(node)
        while (ancestor >= 0) {
            val surface = pack.surfaceOf(ancestor)
            if (surface >= 0 && pack.surfaceLength(surface) <= typedLength) return pack.depth(node) - pack.depth(ancestor)
            ancestor = pack.parent(ancestor)
        }
        // The chains a name carries only behind a typed mark have no form for the name alone:
        // the name is complete all the same, and every suffix is one step.
        val surface = pack.surfaceOf(node)
        if (surface >= 0 && StemRule.isTypedNameMark(pack.surfaceFirstChar(surface))) return pack.depth(node)
        return pack.depth(node) + 1
    }

    private fun pick(ranked: List<Candidate>): List<Candidate> {
        if (!options.preferDistinct) return ranked.take(options.slots)
        val picked = ArrayList<Candidate>(options.slots)
        val taken = ArrayList<Int>()
        val nested = ArrayList<Candidate>()
        for (candidate in ranked) {
            if (picked.size == options.slots) return picked
            if (candidate.nodes.all { node -> taken.any { it < node && node < pack.subtreeEnd(it) } }) {
                if (nested.size < options.slots) nested.add(candidate)
            } else {
                picked.add(candidate)
                taken.addAll(candidate.nodes)
            }
        }
        for (candidate in nested) {
            if (picked.size == options.slots) break
            picked.add(candidate)
        }
        return picked
    }

    private class Candidate(val surface: Int) {
        val nodes = ArrayList<Int>(1)
        var score = 0L
        var steps = Int.MAX_VALUE
    }

    private companion object {
        /** No real word is longer; this keeps pathological input cheap. */
        const val MAX_TYPED_LENGTH = 64

        /** How many of the most frequent words are kept ready. */
        const val COMMON_WORDS = 32
    }
}
