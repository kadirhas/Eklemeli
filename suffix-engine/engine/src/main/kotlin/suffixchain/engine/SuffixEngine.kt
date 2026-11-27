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

    fun suggest(typed: String): List<Suggestion> {
        val text = normalize(typed) ?: return emptyList()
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

    /** True if [form] is a complete written form in the pack, in any capitalisation. */
    fun knows(form: String): Boolean {
        val text = normalize(form) ?: return false
        return pack.findSurface(text) >= 0
    }

    /** Share of occurrences in which the word ended at exactly this form; 0.0 if unknown. */
    fun endShare(form: String): Double {
        val text = normalize(form) ?: return 0.0
        val surface = pack.findSurface(text)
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

    /** Ranks without looking at precomputed answers. The pack compiler uses this to make them. */
    internal fun rank(typed: String): List<Suggestion> = normalize(typed)?.let(::rankNormalized) ?: emptyList()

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
    }
}
