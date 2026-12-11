package suffixchain.engine

/**
 * A name of the pack: a word that is written with a capital and, in a language that has such a
 * mark, set apart from its suffixes by it ("Ankara'ya").
 *
 * @param letters the name in small letters by the pack's language ("istanbul")
 * @param spelling the name as it is written ("İstanbul")
 * @param count how often the name is written
 * @param onlyTypedMark a name that is also an ordinary word: read only behind a typed mark
 * @param noMark a name that is another name with a suffix that builds a word ("Türkçe"): what
 *     follows it is written without the mark, unless the mark is typed. Never with [onlyTypedMark]
 */
class Name(val letters: String, val spelling: String, val count: Long, val onlyTypedMark: Boolean, val noMark: Boolean = false) {
    init {
        require(!(onlyTypedMark && noMark)) { "the name '$letters' is read only behind a typed mark and takes none" }
    }
}

/**
 * The names a pack carries, and the mark that stands between a name and its suffixes. The
 * engine knows no names and no mark by itself: a pack names them.
 *
 * @param mark the character between a name and its suffixes; null if the language has none
 */
class Names(val mark: Char?, names: List<Name>) {
    /** Sorted by their letters. */
    private val all: Array<Name> = names.sortedBy { it.letters }.toTypedArray()

    /** The names that are read without a typed mark, sorted by their letters. */
    private val plain: Array<Name> = all.filter { !it.onlyTypedMark }.toTypedArray()

    init {
        for (i in 1 until all.size) require(all[i - 1].letters != all[i].letters) { "the name '${all[i].letters}' is listed twice" }
    }

    val size: Int get() = all.size

    /** The name with exactly these [letters], whatever its kind; null if there is none. */
    fun find(letters: String): Name? {
        val at = lowerBound(all, letters)
        return if (at < all.size && all[at].letters == letters) all[at] else null
    }

    /** True if a name that is not [Name.onlyTypedMark] is [start] or begins with it. */
    fun begins(start: String): Boolean {
        val at = lowerBound(plain, start)
        return at < plain.size && plain[at].letters.startsWith(start)
    }

    /** True if a name of either kind is [start] or begins with it. */
    fun beginsAny(start: String): Boolean {
        val at = lowerBound(all, start)
        return at < all.size && all[at].letters.startsWith(start)
    }

    /** The names that are not [Name.onlyTypedMark] and begin with [start], most frequent first. */
    fun startingWith(start: String, limit: Int): List<Name> {
        val found = ArrayList<Name>()
        var at = lowerBound(plain, start)
        while (at < plain.size && plain[at].letters.startsWith(start)) found.add(plain[at++])
        found.sortWith(compareByDescending<Name> { it.count }.thenBy { it.letters })
        return if (found.size > limit) found.subList(0, maxOf(limit, 0)) else found
    }

    /** First line the mark, then one name a line: letters TAB spelling TAB count TAB 0|1|2 ([decodeName]). "" for [NONE]. */
    fun encode(): String {
        if (mark == null && all.isEmpty()) return ""
        require(mark != FIELD && mark != LINE) { "the mark of the names is a reserved character" }
        val text = StringBuilder()
        if (mark != null) text.append(mark)
        for (name in all) {
            require(name.letters.isNotEmpty() && name.spelling.isNotEmpty() && (name.letters + name.spelling).none { it == FIELD || it == LINE }) {
                "the name '${name.letters}' is empty or has a reserved character"
            }
            require(name.count >= 0) { "the name '${name.letters}' has a negative count" }
            text.append(LINE).append(name.letters).append(FIELD).append(name.spelling).append(FIELD).append(name.count)
                .append(FIELD).append(if (name.onlyTypedMark) '1' else if (name.noMark) '2' else '0')
        }
        return text.toString()
    }

    companion object {
        private const val FIELD = '\t'
        private const val LINE = '\n'

        /**
         * A name that is a word of another enabled language in small letters is offered and not
         * written when that language's list counts the word at least this common, on the lists'
         * scale of 0 to 255. A rarer word does not hold its name back: the owner's decision of
         * 2026-12-11, with the counts in docs/wp12-notes.md.
         */
        const val SMALL_WORD_HOLDS_FROM = 100

        /** No names and no mark: what a pack without names has. */
        val NONE = Names(null, emptyList())

        /** Reads what [encode] wrote. Fails with IllegalArgumentException on anything else. */
        fun decode(text: String): Names {
            if (text.isEmpty()) return NONE
            val lines = text.split(LINE)
            require(lines[0].length <= 1) { "names: '${lines[0]}' is not one character" }
            val names = ArrayList<Name>(lines.size - 1)
            for (i in 1 until lines.size) names.add(decodeName(lines[i]))
            return Names(lines[0].firstOrNull(), names)
        }

        /** One name as [encode] writes it: letters TAB spelling TAB count TAB kind; 1 is [Name.onlyTypedMark], 2 is [Name.noMark]. */
        fun decodeName(line: String): Name {
            val fields = line.split(FIELD)
            require(fields.size == 4 && fields[0].isNotEmpty() && fields[1].isNotEmpty()) { "names: '$line' is not letters, spelling, count and kind" }
            val count = fields[2].toLongOrNull()
            require(count != null && count >= 0) { "names: '${fields[2]}' is not a count" }
            require(fields[3] == "0" || fields[3] == "1" || fields[3] == "2") { "names: '${fields[3]}' is not a kind" }
            return Name(fields[0], fields[1], count, fields[3] == "1", fields[3] == "2")
        }

        /** Index of the first name whose letters are not smaller than [letters]. */
        private fun lowerBound(names: Array<Name>, letters: String): Int {
            var low = 0
            var high = names.size
            while (low < high) {
                val middle = (low + high) ushr 1
                if (names[middle].letters < letters) low = middle + 1 else high = middle
            }
            return low
        }
    }
}
