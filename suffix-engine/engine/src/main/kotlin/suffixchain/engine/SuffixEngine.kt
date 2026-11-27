package suffixchain.engine

import java.util.Collections
import java.util.IdentityHashMap
import java.util.Locale
import suffixchain.engine.LanguagePack.Node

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
 */
class SuffixEngine(
    private val pack: LanguagePack,
    private val options: EngineOptions = EngineOptions(),
) {
    private val locale: Locale = Locale.forLanguageTag(pack.language)

    fun suggest(typed: String): List<Suggestion> {
        if (typed.isEmpty() || typed.length > MAX_TYPED_LENGTH) return emptyList()
        val text = typed.lowercase(locale)
        if (!text.all(Char::isLetter)) return emptyList()

        val candidates = HashMap<String, Candidate>()

        // Forms that extend the typed letters.
        pack.forEachSurfaceWithPrefix(text) { nodes ->
            if (nodes[0].surface!!.length > text.length) {
                for (node in nodes) consider(node, text, candidates)
            }
        }
        // Forms built on exactly the typed word. These need not extend its letters:
        // "kitap" continues as "kitabı".
        for (exact in pack.nodesWithSurface(text)) {
            considerDescendants(exact, options.maxSteps, text, candidates)
        }

        val ranked = candidates.values.sortedWith(
            compareByDescending<Candidate> { it.score }.thenBy { it.surface },
        )
        return pick(ranked).map { Suggestion(it.surface, it.score, it.steps) }
    }

    private fun consider(node: Node, text: String, candidates: HashMap<String, Candidate>) {
        val surface = node.surface ?: return
        if (surface == text) return
        val steps = stepsFromTyped(node, text)
        if (steps > options.maxSteps) return
        val candidate = candidates.getOrPut(surface) { Candidate(surface) }
        if (candidate.nodes.any { it === node }) return
        candidate.nodes.add(node)
        candidate.score += node.passCount
        candidate.steps = minOf(candidate.steps, steps)
    }

    private fun considerDescendants(node: Node, depthLeft: Int, text: String, candidates: HashMap<String, Candidate>) {
        if (depthLeft == 0) return
        for (child in node.children) {
            consider(child, text, candidates)
            considerDescendants(child, depthLeft - 1, text, candidates)
        }
    }

    /**
     * Steps are counted from the longest form the user has already completed: the deepest
     * ancestor whose written form is no longer than the typed text. The letters need not
     * match, because a stem can change when a suffix follows ("git" is typed as "gid" in
     * "gidiyor"). With no such ancestor the stem itself is still being typed, and finishing
     * it counts as the first step.
     */
    private fun stepsFromTyped(node: Node, text: String): Int {
        var ancestor = node.parent
        while (ancestor != null) {
            val surface = ancestor.surface
            if (surface != null && surface.length <= text.length) return node.depth - ancestor.depth
            ancestor = ancestor.parent
        }
        return node.depth + 1
    }

    private fun pick(ranked: List<Candidate>): List<Candidate> {
        if (!options.preferDistinct) return ranked.take(options.slots)
        val picked = ArrayList<Candidate>(options.slots)
        val taken: MutableSet<Node> = Collections.newSetFromMap(IdentityHashMap())
        val nested = ArrayList<Candidate>()
        for (candidate in ranked) {
            if (picked.size == options.slots) return picked
            if (candidate.nodes.all { hasAncestorIn(it, taken) }) {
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

    private fun hasAncestorIn(node: Node, taken: Set<Node>): Boolean {
        var ancestor = node.parent
        while (ancestor != null) {
            if (ancestor in taken) return true
            ancestor = ancestor.parent
        }
        return false
    }

    private class Candidate(val surface: String) {
        val nodes = ArrayList<Node>(1)
        var score = 0L
        var steps = Int.MAX_VALUE
    }

    private companion object {
        /** No real word is longer; this keeps pathological input cheap. */
        const val MAX_TYPED_LENGTH = 64
    }
}
