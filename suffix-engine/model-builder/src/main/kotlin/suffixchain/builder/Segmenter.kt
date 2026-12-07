package suffixchain.builder

/** One suffix of a word: its grammatical id and how it is written in this word. */
data class Piece(val id: String, val surface: String)

/**
 * A word split into its dictionary form and suffixes. [pieces] holds only suffixes that have
 * a written form; suffixes that leave no trace in the spelling are left out.
 */
data class Segmentation(val lemma: String, val pos: String, val pieces: List<Piece>)

/**
 * The only language-specific part of building a pack. A new language needs a new
 * implementation of this interface and nothing else.
 */
interface Segmenter {
    /** Language tag of the words this segmenter understands, for example "tr". */
    val language: String

    /** How stems outside the pack find their suffixes; null if the pack should not offer that. */
    val stemClasses: StemClasses? get() = null

    /**
     * The letters of the language that a keyboard may have no key for, each under the plain
     * letter that is typed instead ("ö" under "o"); empty if the language has none.
     */
    val plainLetters: Map<Char, String> get() = emptyMap()

    /** Returns null when the word is unknown or should not be in the pack. */
    fun segment(word: String): Segmentation?
}
