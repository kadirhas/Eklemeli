package suffixchain.engine

/**
 * How a stem that is not in the pack finds its suffixes. Suffixes are spelled by the sounds of
 * the stem they follow, so stems fall into classes, and the pack holds the suffix chains of
 * each class under a one-character placeholder stem (a "mark").
 *
 * The rule itself is data from the pack; nothing here knows a language:
 * - the last letter of the stem that appears in [harmony] gives the harmony group,
 * - the last letter of the stem gives the ending group ([otherEnding] if it is not listed),
 * - a noun-like stem uses the class of both groups, a stem made into a verb the class of its
 *   harmony group alone,
 * - a name of the pack ([Names]) has the class of both groups too, under marks of its own: one
 *   set for the chains read from joined letters, one for those read only behind a typed mark.
 *
 * @param alternate for each harmony group, the group to try as well when spelling and sound may
 *     disagree (a foreign word), or -1
 * @param verbLink for each harmony group, the letters that turn a stem into a verb; a verb
 *     class holds the chains that start with the first of these letters
 * @param verbExample for each harmony group, the verb chain to show first for a stem nobody
 *     has used as a verb yet, written as it follows the stem; "" for none
 */
class StemRule(
    private val harmony: Map<Char, Int>,
    private val alternate: List<Int>,
    private val ending: Map<Char, Int>,
    val otherEnding: Int,
    private val verbLink: List<String>,
    private val verbExample: List<String> = List(verbLink.size) { "" },
) {
    val harmonyCount: Int = alternate.size

    init {
        require(harmonyCount in 1..MAX_GROUPS) { "a stem rule needs 1 to $MAX_GROUPS harmony groups" }
        require(verbLink.size == harmonyCount && verbExample.size == harmonyCount) {
            "one verb link and one verb example per harmony group are needed"
        }
        require(harmony.values.all { it in 0 until harmonyCount }) { "a letter names an unknown harmony group" }
        require(alternate.all { it in -1 until harmonyCount }) { "an alternate names an unknown harmony group" }
        require(otherEnding in 0 until MAX_GROUPS && ending.values.all { it in 0 until MAX_GROUPS }) {
            "ending groups are numbered 0 to ${MAX_GROUPS - 1}"
        }
    }

    /** The harmony group of [stem], or -1 if none of its letters decides. */
    fun harmonyOf(stem: String): Int {
        for (i in stem.indices.reversed()) harmony[stem[i]]?.let { return it }
        return -1
    }

    fun endingOf(stem: String): Int = if (stem.isEmpty()) otherEnding else ending[stem[stem.length - 1]] ?: otherEnding

    fun alternateOf(harmonyGroup: Int): Int = alternate[harmonyGroup]

    fun verbLinkOf(harmonyGroup: Int): String = verbLink[harmonyGroup]

    fun verbExampleOf(harmonyGroup: Int): String = verbExample[harmonyGroup]

    fun nounMark(harmonyGroup: Int, endingGroup: Int): Char = (NOUN_BASE + harmonyGroup * MAX_GROUPS + endingGroup).toChar()

    fun verbMark(harmonyGroup: Int): Char = (VERB_BASE + harmonyGroup).toChar()

    /** The placeholder of the chains a name of this class carries. */
    fun nameMark(harmonyGroup: Int, endingGroup: Int): Char = (NAME_BASE + harmonyGroup * MAX_GROUPS + endingGroup).toChar()

    /** The placeholder of the chains a name of this class carries only behind a typed mark. */
    fun typedNameMark(harmonyGroup: Int, endingGroup: Int): Char = (TYPED_NAME_BASE + harmonyGroup * MAX_GROUPS + endingGroup).toChar()

    /** One line of text, read back by [decode]. */
    fun encode(): String {
        fun groups(map: Map<Char, Int>): String =
            map.entries.groupBy({ it.value }, { it.key }).toSortedMap().entries
                .joinToString(",") { (group, letters) -> letters.sorted().joinToString("") + ":" + group }
        return "harmony=${groups(harmony)};alternate=${alternate.joinToString(",")};" +
            "ending=${groups(ending)};other=$otherEnding;verb=${verbLink.joinToString(",")};show=${verbExample.joinToString(",")}"
    }

    override fun equals(other: Any?): Boolean = other is StemRule && other.encode() == encode()

    override fun hashCode(): Int = encode().hashCode()

    companion object {
        private const val MAX_GROUPS = 16
        private const val NOUN_BASE = 0xE000
        private const val VERB_BASE = 0xE100
        private const val NAME_BASE = 0xE200
        private const val TYPED_NAME_BASE = 0xE300

        /** True for the placeholder stems of class chains, of all four sets. No keyboard types these characters. */
        fun isMark(c: Char): Boolean = c.code in NOUN_BASE until TYPED_NAME_BASE + MAX_GROUPS * MAX_GROUPS

        /** True for the placeholders of the chains a name carries only behind a typed mark. */
        fun isTypedNameMark(c: Char): Boolean = c.code in TYPED_NAME_BASE until TYPED_NAME_BASE + MAX_GROUPS * MAX_GROUPS

        /** Fails with IllegalArgumentException if [text] was not written by [encode]. */
        fun decode(text: String): StemRule {
            val fields = text.split(';').associate { field ->
                val at = field.indexOf('=')
                require(at > 0) { "stem rule: '$field' is not name=value" }
                field.substring(0, at) to field.substring(at + 1)
            }
            fun field(name: String): String = requireNotNull(fields[name]) { "stem rule: '$name' is missing" }
            fun number(value: String): Int = requireNotNull(value.toIntOrNull()) { "stem rule: '$value' is not a number" }
            fun groups(value: String): Map<Char, Int> {
                val map = LinkedHashMap<Char, Int>()
                for (part in value.split(',').filter { it.isNotEmpty() }) {
                    val at = part.lastIndexOf(':')
                    require(at > 0) { "stem rule: '$part' is not letters:group" }
                    val group = number(part.substring(at + 1))
                    for (letter in part.substring(0, at)) map[letter] = group
                }
                return map
            }
            return StemRule(
                harmony = groups(field("harmony")),
                alternate = field("alternate").split(',').map(::number),
                ending = groups(field("ending")),
                otherEnding = number(field("other")),
                verbLink = field("verb").split(','),
                verbExample = field("show").split(','),
            )
        }
    }
}
