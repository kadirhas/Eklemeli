package suffixchain.engine

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import suffixchain.engine.LanguagePack.Node

/** Flattens a [LanguagePack] into the format read by [CompiledPack]. */
object PackCompiler {
    private const val MINIMUM_ANSWERS = 8
    private const val LONGEST_BUSY_PREFIX = 8

    /**
     * Writes the compiled pack to [out]. A prefix shared by more than [busyPrefixThreshold]
     * forms gets its answer computed here, once, for an engine running with [options], so
     * that the phone never has to rank thousands of forms for a one-letter prefix.
     */
    fun compile(pack: LanguagePack, options: EngineOptions, out: OutputStream, busyPrefixThreshold: Int = 1000) =
        compile(pack, options, out, busyPrefixThreshold, CompiledPack.FORMAT_VERSION)

    /** As above, in the layout of an older [formatVersion]: for the test that such a pack still opens. */
    internal fun compile(pack: LanguagePack, options: EngineOptions, out: OutputStream, busyPrefixThreshold: Int, formatVersion: Int) {
        require(formatVersion in CompiledPack.OLDEST_FORMAT_VERSION..CompiledPack.FORMAT_VERSION) { "no format version $formatVersion" }
        val flat = Flat(pack)
        // The answers are computed by a real engine running on the pack without answers.
        val answersPerPrefix = if (options.preferDistinct) options.slots else maxOf(options.slots, MINIMUM_ANSWERS)
        val plain = ByteArrayOutputStream()
        write(flat, options, answersPerPrefix, emptyList(), plain, formatVersion)
        val engine = SuffixEngine(CompiledPack.open(ByteBuffer.wrap(plain.toByteArray())), options.copy(slots = answersPerPrefix))
        val answers = busyPrefixes(flat.surfaces, busyPrefixThreshold).map { prefix ->
            Answered(prefix, engine.rankExact(prefix).map { Triple(flat.surfaceIds.getValue(it.text), it.score, it.steps) })
        }
        write(flat, options, answersPerPrefix, answers, out, formatVersion)
    }

    fun compileToBuffer(pack: LanguagePack, options: EngineOptions, busyPrefixThreshold: Int = 1000): ByteBuffer {
        val bytes = ByteArrayOutputStream()
        compile(pack, options, bytes, busyPrefixThreshold)
        return ByteBuffer.wrap(bytes.toByteArray())
    }

    private class Answered(val prefix: String, val answers: List<Triple<Int, Long, Int>>)

    /** The tree as parallel arrays in depth-first order. */
    private class Flat(pack: LanguagePack) {
        val language = pack.language
        val rule = pack.stemRule?.encode() ?: ""
        val plainLetters = PlainLetters.encode(pack.plainLetters)
        val names = pack.names.encode()
        val nodes = ArrayList<Node>()
        val parent = ArrayList<Int>()
        val subtreeEnd: IntArray
        val surfaces: List<String>
        val surfaceIds: Map<String, Int>
        val nodesOfSurface: List<List<Int>>

        init {
            // Depth-first without recursion: a chain of suffixes can be long.
            val stack = ArrayDeque<Pair<Node, Int>>()
            for (root in pack.roots.asReversed()) stack.addLast(root to -1)
            while (stack.isNotEmpty()) {
                val (node, parentIndex) = stack.removeLast()
                val index = nodes.size
                nodes.add(node)
                parent.add(parentIndex)
                for (child in node.sortedChildren().asReversed()) stack.addLast(child to index)
            }
            subtreeEnd = IntArray(nodes.size) { it + 1 }
            for (index in nodes.indices.reversed()) {
                val up = parent[index]
                if (up >= 0 && subtreeEnd[index] > subtreeEnd[up]) subtreeEnd[up] = subtreeEnd[index]
            }
            surfaces = nodes.mapNotNull { it.surface }.toSortedSet().toList()
            surfaceIds = HashMap<String, Int>(surfaces.size * 2).also { map -> surfaces.forEachIndexed { id, s -> map[s] = id } }
            val lists = List(surfaces.size) { ArrayList<Int>(1) }
            nodes.forEachIndexed { index, node -> node.surface?.let { lists[surfaceIds.getValue(it)].add(index) } }
            nodesOfSurface = lists
        }
    }

    private fun busyPrefixes(sortedSurfaces: List<String>, threshold: Int): List<String> {
        if (threshold == Int.MAX_VALUE) return emptyList()
        val busy = sortedSetOf<String>()
        for (length in 1..LONGEST_BUSY_PREFIX) {
            var current: String? = null
            var count = 0
            fun close() { if (current != null && count > threshold) busy.add(current!!) }
            for (surface in sortedSurfaces) {
                if (surface.length < length) continue
                val prefix = surface.substring(0, length)
                if (prefix == current) count++ else { close(); current = prefix; count = 1 }
            }
            close()
        }
        return busy.toList()
    }

    private fun write(
        flat: Flat,
        options: EngineOptions,
        answersPerPrefix: Int,
        answers: List<Answered>,
        out: OutputStream,
        formatVersion: Int,
    ) {
        val withPlainLetters = formatVersion >= CompiledPack.FIRST_VERSION_WITH_PLAIN_LETTERS
        val withNames = formatVersion >= CompiledPack.FIRST_VERSION_WITH_NAMES
        val body = ByteArrayOutputStream()
        val data = DataOutputStream(body)
        fun pad() { while (data.size() % 4 != 0) data.writeByte(0) }
        fun ints(values: Iterable<Int>) { for (value in values) data.writeInt(value); pad() }
        fun chars(text: String) { for (c in text) data.writeChar(c.code) }

        chars(flat.language); pad()
        chars(flat.rule); pad()
        if (withPlainLetters) { chars(flat.plainLetters); pad() }
        if (withNames) { chars(flat.names); pad() }
        ints(flat.parent)
        ints(flat.subtreeEnd.asIterable())
        ints(flat.nodes.map { count(it.endCount) })
        ints(flat.nodes.map { count(it.passCount) })
        ints(flat.nodes.map { node -> node.surface?.let { flat.surfaceIds.getValue(it) } ?: -1 })
        for (node in flat.nodes) {
            require(node.depth <= Byte.MAX_VALUE) { "a form has more than ${Byte.MAX_VALUE} suffixes" }
            data.writeByte(node.depth)
        }
        pad()
        ints(offsets(flat.surfaces.map { it.length }))
        for (surface in flat.surfaces) chars(surface)
        pad()
        ints(offsets(flat.nodesOfSurface.map { it.size }))
        ints(flat.nodesOfSurface.flatten())
        ints(offsets(answers.map { it.prefix.length }))
        for (answered in answers) chars(answered.prefix)
        pad()
        ints(answers.map { it.answers.size })
        for (answered in answers) {
            require(answered.answers.size <= answersPerPrefix)
            for (i in 0 until answersPerPrefix) {
                val (surface, score, steps) = answered.answers.getOrNull(i) ?: Triple(-1, 0L, 0)
                data.writeInt(surface); data.writeLong(score); data.writeInt(steps)
            }
        }
        data.flush()

        val total = CompiledPack.headerSize(formatVersion).toLong() + body.size()
        require(total <= Int.MAX_VALUE) { "the pack would be larger than 2 GB" }
        val header = DataOutputStream(out)
        header.writeInt(CompiledPack.MAGIC)
        header.writeInt(formatVersion)
        header.writeInt(total.toInt())
        header.writeInt(flat.nodes.size)
        header.writeInt(flat.surfaces.size)
        header.writeInt(flat.surfaces.sumOf { it.length })
        header.writeInt(flat.nodesOfSurface.sumOf { it.size })
        header.writeInt(answers.size)
        header.writeInt(answers.sumOf { it.prefix.length })
        header.writeInt(answersPerPrefix)
        header.writeInt(options.maxSteps)
        header.writeInt(if (options.preferDistinct) 1 else 0)
        header.writeInt(flat.language.length)
        header.writeInt(flat.rule.length)
        if (withPlainLetters) header.writeInt(flat.plainLetters.length)
        if (withNames) header.writeInt(flat.names.length)
        header.flush()
        body.writeTo(out)
        out.flush()
    }

    private fun count(value: Long): Int {
        require(value in 0..Int.MAX_VALUE) { "count $value does not fit the pack format" }
        return value.toInt()
    }

    /** Running totals: [3, 2, 4] becomes [0, 3, 5, 9]. */
    private fun offsets(sizes: List<Int>): List<Int> {
        val result = ArrayList<Int>(sizes.size + 1)
        var total = 0L
        result.add(0)
        for (size in sizes) {
            total += size
            require(total <= Int.MAX_VALUE) { "the pack has too many characters or nodes" }
            result.add(total.toInt())
        }
        return result
    }
}
