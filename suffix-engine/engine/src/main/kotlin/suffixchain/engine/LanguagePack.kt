package suffixchain.engine

import java.io.InputStream

/**
 * The word forms of one language as a tree: a lemma at depth 0, and below it one node per
 * suffix added. The pack knows nothing about grammar; it only holds what was counted.
 */
class LanguagePack private constructor(
    val language: String,
    /** Distinct written forms, sorted, so that forms sharing a prefix are neighbours. */
    private val surfaces: Array<String>,
    /** `nodesBySurface[i]` holds the nodes written as `surfaces[i]`. */
    private val nodesBySurface: Array<List<Node>>,
    /** The lemma nodes, ordered by lemma, so that walking the tree always gives the same order. */
    internal val roots: List<Node>,
    /** How stems that are not in the pack find their class chains; null if the pack has none. */
    val stemRule: StemRule?,
    /** The letters a keyboard may lack, under the plain letter typed instead; see [PlainLetters]. */
    val plainLetters: Map<Char, String>,
    /** The names the pack carries; see [Names]. Their suffix chains are forms of the tree, under marks of their own. */
    val names: Names,
) {
    class Node internal constructor(val parent: Node?, val depth: Int) {
        /** How this form is written when the word ends here; null if it was never seen as a word. */
        var surface: String? = null
            internal set

        /** How often the word ended exactly here. */
        var endCount: Long = 0
            internal set

        /** [endCount] plus the end counts of every longer form built on this one. */
        var passCount: Long = 0
            internal set

        internal var childMap: HashMap<String, Node>? = null
        internal var surfaceCount: Long = -1

        val children: Collection<Node>
            get() = childMap?.values ?: emptyList()

        /** Children ordered by suffix id. */
        internal fun sortedChildren(): List<Node> =
            childMap?.entries?.sortedBy { it.key }?.map { it.value } ?: emptyList()

        internal fun child(id: String): Node {
            val map = childMap ?: HashMap<String, Node>(2).also { childMap = it }
            return map.getOrPut(id) { Node(this, depth + 1) }
        }
    }

    val formCount: Int
        get() = nodesBySurface.sumOf { it.size }

    fun nodesWithSurface(surface: String): List<Node> {
        val index = surfaces.binarySearch(surface)
        return if (index >= 0) nodesBySurface[index] else emptyList()
    }

    /** Nodes whose written form starts with [prefix], the form equal to [prefix] included. */
    fun nodesWithSurfacePrefix(prefix: String): List<Node> {
        val result = ArrayList<Node>()
        forEachSurfaceWithPrefix(prefix) { result.addAll(it) }
        return result
    }

    internal inline fun forEachSurfaceWithPrefix(prefix: String, action: (List<Node>) -> Unit) {
        val found = surfaces.binarySearch(prefix)
        var index = if (found >= 0) found else -found - 1
        while (index < surfaces.size && surfaces[index].startsWith(prefix)) {
            action(nodesBySurface[index])
            index++
        }
    }

    companion object {
        fun load(input: InputStream): LanguagePack {
            val text = PackReader.read(input)
            return of(text.language, text.entries, text.stemRule, text.plainLetters, text.names)
        }

        fun of(
            language: String,
            entries: List<PackEntry>,
            stemRule: StemRule? = null,
            plainLetters: Map<Char, String> = emptyMap(),
            names: Names = Names.NONE,
        ): LanguagePack {
            val lemmas = HashMap<String, Node>()
            val allNodes = ArrayList<Node>()
            fun register(node: Node, isNew: Boolean) {
                if (isNew) allNodes.add(node)
            }
            for (entry in entries) {
                var node = lemmas[entry.lemma] ?: Node(null, 0).also { lemmas[entry.lemma] = it; register(it, true) }
                for (id in entry.suffixIds) {
                    val known = node.childMap?.get(id)
                    node = known ?: node.child(id).also { register(it, true) }
                }
                node.endCount += entry.count
                // The same key can arrive with two spellings; the more frequent one is kept.
                if (entry.count > node.surfaceCount) {
                    node.surface = entry.surface
                    node.surfaceCount = entry.count
                }
            }

            // Children before parents, so each node's total is complete before it is passed up.
            allNodes.sortByDescending { it.depth }
            for (node in allNodes) node.passCount += node.endCount
            for (node in allNodes) node.parent?.let { it.passCount += node.passCount }

            val bySurface = HashMap<String, ArrayList<Node>>()
            for (node in allNodes) {
                val surface = node.surface ?: continue
                bySurface.getOrPut(surface) { ArrayList(1) }.add(node)
            }
            val surfaces = bySurface.keys.toTypedArray().also { it.sort() }
            val nodesBySurface = Array<List<Node>>(surfaces.size) { bySurface.getValue(surfaces[it]) }
            val roots = lemmas.entries.sortedBy { it.key }.map { it.value }
            return LanguagePack(language, surfaces, nodesBySurface, roots, stemRule, plainLetters, names)
        }
    }
}
