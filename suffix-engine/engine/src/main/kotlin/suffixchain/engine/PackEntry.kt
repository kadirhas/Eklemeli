package suffixchain.engine

/**
 * One attested word form.
 *
 * [lemma] plus [suffixIds] is the form's key: the dictionary word and the ids of the suffixes
 * that have a written form, in order. [surface] is how the whole form is written and [count]
 * is how often it was seen.
 */
data class PackEntry(
    val lemma: String,
    val suffixIds: List<String>,
    val surface: String,
    val count: Long,
)
