package suffixchain.engine

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * A language pack flattened into one block of bytes, read in place. Nothing is copied to
 * the heap, so the block can be a memory-mapped file.
 *
 * Nodes are numbered in depth-first order: the forms built on node `n` are exactly the
 * nodes `n + 1` until `subtreeEnd(n)`. Written forms ("surfaces") are numbered in sorted
 * order, so forms sharing a prefix are neighbours.
 *
 * Layout (integers big-endian, sections padded to 4 bytes):
 *   header   magic, version, total size, the counts below, compiled-for options, language,
 *            stem rule as text (see StemRule; empty if the pack has none), and from version 4
 *            on the plain letters as text (see PlainLetters; empty if the pack names none), and
 *            from version 5 on the names as text (see Names; empty if the pack has none)
 *   nodes    parent, subtreeEnd, endCount, passCount, surface id (-1: none): int[N] each;
 *            depth: byte[N]
 *   surfaces offsets into the character block: int[S+1]; characters: char[C];
 *            offsets into the node list: int[S+1]; node list: int[M]
 *   answers  for busy prefixes, precomputed: offsets into their characters: int[P+1];
 *            characters: char[PC]; number of answers: int[P];
 *            answers: P x K x (surface id: int, score: long, steps: int)
 */
class CompiledPack private constructor(private val buffer: ByteBuffer) {
    val language: String

    /** How stems that are not in the pack find their class chains; null if the pack has none. */
    val stemRule: StemRule?

    /** The letters a keyboard may lack, under the plain letter typed instead; empty if the pack names none. */
    val plainLetters: Map<Char, String>

    /** The names the pack carries, read once when it opens; [Names.NONE] if it has none. */
    val names: Names
    internal val nodeCount: Int = buffer.getInt(12)
    internal val surfaceCount: Int = buffer.getInt(16)
    private val charCount: Int = buffer.getInt(20)
    private val surfaceNodeCount: Int = buffer.getInt(24)
    internal val prefixCount: Int = buffer.getInt(28)
    private val prefixCharCount: Int = buffer.getInt(32)
    internal val answersPerPrefix: Int = buffer.getInt(36)
    internal val compiledMaxSteps: Int = buffer.getInt(40)
    internal val compiledPreferDistinct: Boolean = buffer.getInt(44) != 0

    private val parentAt: Int
    private val subtreeEndAt: Int
    private val endCountAt: Int
    private val passCountAt: Int
    private val nodeSurfaceAt: Int
    private val depthAt: Int
    private val surfaceOffsetAt: Int
    private val charsAt: Int
    private val surfaceNodeOffsetAt: Int
    private val surfaceNodesAt: Int
    private val prefixOffsetAt: Int
    private val prefixCharsAt: Int
    private val prefixAnswerCountAt: Int
    private val prefixAnswersAt: Int

    init {
        val languageLength = buffer.getInt(48)
        val ruleLength = buffer.getInt(52)
        val version = buffer.getInt(4)
        val plainLength = if (version >= FIRST_VERSION_WITH_PLAIN_LETTERS) buffer.getInt(56) else 0
        val namesLength = if (version >= FIRST_VERSION_WITH_NAMES) buffer.getInt(60) else 0
        require(minOf(nodeCount, surfaceCount, charCount, surfaceNodeCount, prefixCount, prefixCharCount, answersPerPrefix, minOf(languageLength, ruleLength, plainLength, namesLength)) >= 0) {
            "the pack header holds a negative count"
        }
        var at = headerSize(version).toLong()
        fun section(bytes: Long): Int {
            val start = at
            at = padded(at + bytes)
            require(at <= buffer.capacity()) { "the pack is shorter than its header says" }
            return start.toInt()
        }
        val languageAt = section(2L * languageLength)
        val ruleAt = section(2L * ruleLength)
        val plainAt = if (version >= FIRST_VERSION_WITH_PLAIN_LETTERS) section(2L * plainLength) else 0
        val namesAt = if (version >= FIRST_VERSION_WITH_NAMES) section(2L * namesLength) else 0
        parentAt = section(4L * nodeCount)
        subtreeEndAt = section(4L * nodeCount)
        endCountAt = section(4L * nodeCount)
        passCountAt = section(4L * nodeCount)
        nodeSurfaceAt = section(4L * nodeCount)
        depthAt = section(nodeCount.toLong())
        surfaceOffsetAt = section(4L * (surfaceCount + 1))
        charsAt = section(2L * charCount)
        surfaceNodeOffsetAt = section(4L * (surfaceCount + 1))
        surfaceNodesAt = section(4L * surfaceNodeCount)
        prefixOffsetAt = section(4L * (prefixCount + 1))
        prefixCharsAt = section(2L * prefixCharCount)
        prefixAnswerCountAt = section(4L * prefixCount)
        prefixAnswersAt = section(ANSWER_SIZE.toLong() * prefixCount * answersPerPrefix)
        require(at == buffer.capacity().toLong()) { "the pack is ${buffer.capacity()} bytes but its sections need $at" }
        language = String(CharArray(languageLength) { buffer.getChar(languageAt + 2 * it) })
        stemRule = if (ruleLength == 0) null else StemRule.decode(String(CharArray(ruleLength) { buffer.getChar(ruleAt + 2 * it) }))
        plainLetters = PlainLetters.decode(String(CharArray(plainLength) { buffer.getChar(plainAt + 2 * it) }))
        names = Names.decode(String(CharArray(namesLength) { buffer.getChar(namesAt + 2 * it) }))
    }

    /** Number of distinct written forms. */
    val formCount: Int get() = surfaceCount

    fun containsForm(form: String): Boolean = findSurface(form) >= 0

    /** Calls [action] with every form that starts with [prefix] and how often words ended there. */
    fun forEachFormWithPrefix(prefix: String, action: (form: String, endCount: Long) -> Unit) {
        var surface = lowerBound(prefix)
        while (surface < surfaceCount && surfaceStartsWith(surface, prefix)) {
            var endCount = 0L
            for (i in firstNodeSlot(surface) until firstNodeSlot(surface + 1)) endCount += endCount(nodeInSlot(i))
            action(surface(surface), endCount)
            surface++
        }
    }

    /**
     * How the words that [form] is built on are written without their suffixes, one for every
     * reading of the form. None for a form that is a bare word in every reading, and none for a
     * reading whose bare word the pack never saw alone.
     */
    fun stemsOf(form: String): List<String> {
        val surface = findSurface(form)
        if (surface < 0) return emptyList()
        val stems = LinkedHashSet<String>()
        for (slot in firstNodeSlot(surface) until firstNodeSlot(surface + 1)) {
            val node = nodeInSlot(slot)
            var top = node
            while (parent(top) >= 0) top = parent(top)
            val at = surfaceOf(top)
            if (top != node && at >= 0) stems.add(surface(at))
        }
        return stems.toList()
    }

    // ---- nodes -----------------------------------------------------------------------------

    internal fun parent(node: Int): Int = buffer.getInt(parentAt + 4 * node)
    internal fun subtreeEnd(node: Int): Int = buffer.getInt(subtreeEndAt + 4 * node)
    internal fun endCount(node: Int): Int = buffer.getInt(endCountAt + 4 * node)
    internal fun passCount(node: Int): Int = buffer.getInt(passCountAt + 4 * node)
    internal fun surfaceOf(node: Int): Int = buffer.getInt(nodeSurfaceAt + 4 * node)
    internal fun depth(node: Int): Int = buffer.get(depthAt + node).toInt()

    // ---- surfaces --------------------------------------------------------------------------

    private fun surfaceStart(surface: Int): Int = buffer.getInt(surfaceOffsetAt + 4 * surface)
    internal fun surfaceLength(surface: Int): Int = surfaceStart(surface + 1) - surfaceStart(surface)
    internal fun firstNodeSlot(surface: Int): Int = buffer.getInt(surfaceNodeOffsetAt + 4 * surface)
    internal fun nodeInSlot(slot: Int): Int = buffer.getInt(surfaceNodesAt + 4 * slot)

    internal fun surfaceFirstChar(surface: Int): Char = buffer.getChar(charsAt + 2 * surfaceStart(surface))

    internal fun surfaceChar(surface: Int, index: Int): Char = buffer.getChar(charsAt + 2 * (surfaceStart(surface) + index))

    internal fun surface(surface: Int): String {
        val start = surfaceStart(surface)
        return String(CharArray(surfaceLength(surface)) { buffer.getChar(charsAt + 2 * (start + it)) })
    }

    internal fun surfaceStartsWith(surface: Int, text: String): Boolean {
        if (surfaceLength(surface) < text.length) return false
        val start = charsAt + 2 * surfaceStart(surface)
        for (i in text.indices) if (buffer.getChar(start + 2 * i) != text[i]) return false
        return true
    }

    /** Index of the first surface that is not smaller than [text] in dictionary order. */
    internal fun lowerBound(text: String): Int {
        var low = 0
        var high = surfaceCount
        while (low < high) {
            val middle = (low + high) ushr 1
            if (compare(charsAt, surfaceStart(middle), surfaceLength(middle), text) < 0) low = middle + 1 else high = middle
        }
        return low
    }

    internal fun findSurface(text: String): Int {
        val index = lowerBound(text)
        return if (index < surfaceCount && surfaceLength(index) == text.length && surfaceStartsWith(index, text)) index else -1
    }

    // ---- precomputed answers ---------------------------------------------------------------

    /** Index of [text] among the prefixes with precomputed answers, or -1. */
    internal fun findPrefix(text: String): Int {
        var low = 0
        var high = prefixCount
        while (low < high) {
            val middle = (low + high) ushr 1
            val start = buffer.getInt(prefixOffsetAt + 4 * middle)
            val length = buffer.getInt(prefixOffsetAt + 4 * (middle + 1)) - start
            val order = compare(prefixCharsAt, start, length, text)
            if (order == 0) return middle
            if (order < 0) low = middle + 1 else high = middle
        }
        return -1
    }

    internal fun answerCount(prefix: Int): Int = buffer.getInt(prefixAnswerCountAt + 4 * prefix)
    private fun answerAt(prefix: Int, i: Int): Int = prefixAnswersAt + ANSWER_SIZE * (prefix * answersPerPrefix + i)
    internal fun answerSurface(prefix: Int, i: Int): Int = buffer.getInt(answerAt(prefix, i))
    internal fun answerScore(prefix: Int, i: Int): Long = buffer.getLong(answerAt(prefix, i) + 4)
    internal fun answerSteps(prefix: Int, i: Int): Int = buffer.getInt(answerAt(prefix, i) + 12)

    /** Compares the stored characters with [text] the way String.compareTo does. */
    private fun compare(blockAt: Int, start: Int, length: Int, text: String): Int {
        val shared = minOf(length, text.length)
        val base = blockAt + 2 * start
        for (i in 0 until shared) {
            val difference = buffer.getChar(base + 2 * i) - text[i]
            if (difference != 0) return difference
        }
        return length - text.length
    }

    companion object {
        const val FORMAT_VERSION = 5

        /** The oldest version this engine still reads: a pack built before plain letters were named. */
        const val OLDEST_FORMAT_VERSION = 3
        internal const val FIRST_VERSION_WITH_PLAIN_LETTERS = 4
        internal const val FIRST_VERSION_WITH_NAMES = 5
        internal const val MAGIC = 0x5343504B // "SCPK"

        /** The header of version 3 is 56 bytes; version 4 added the length of the plain letters, version 5 that of the names. */
        internal fun headerSize(version: Int): Int =
            if (version >= FIRST_VERSION_WITH_NAMES) 64 else if (version >= FIRST_VERSION_WITH_PLAIN_LETTERS) 60 else 56
        internal const val ANSWER_SIZE = 16

        internal fun padded(size: Long): Long = (size + 3) and 3L.inv()

        /**
         * Reads a pack in place. [buffer] may be a heap buffer or a memory-mapped file; its
         * content from position 0 to its limit is the pack. Fails with IllegalArgumentException
         * if this is not a complete pack of the supported version.
         */
        fun open(buffer: ByteBuffer): CompiledPack {
            val view = buffer.duplicate().order(ByteOrder.BIG_ENDIAN)
            view.position(0)
            val block = view.slice().order(ByteOrder.BIG_ENDIAN)
            require(block.capacity() >= headerSize(OLDEST_FORMAT_VERSION)) { "not a suffix-chain pack: only ${block.capacity()} bytes" }
            require(block.getInt(0) == MAGIC) { "not a suffix-chain pack: wrong signature" }
            val version = block.getInt(4)
            require(version in OLDEST_FORMAT_VERSION..FORMAT_VERSION) {
                "pack format version $version is not supported; this engine reads versions $OLDEST_FORMAT_VERSION to $FORMAT_VERSION"
            }
            require(block.capacity() >= headerSize(version)) { "not a suffix-chain pack: only ${block.capacity()} bytes" }
            require(block.getInt(8) == block.capacity()) {
                "the pack says it is ${block.getInt(8)} bytes long but ${block.capacity()} bytes were given"
            }
            return CompiledPack(block)
        }
    }
}
