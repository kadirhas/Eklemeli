package suffixchain.cli

import java.security.MessageDigest
import suffixchain.engine.NextWords
import suffixchain.engine.Sentences

/** The pairs of a table of word pairs as text (`cli next-dump`), so that two tables can be compared whatever their file format. */
object NextDump {
    /** The name of a sentence's start in a line. */
    const val START = "<s>"

    /** One line per pair, `before<TAB>next<TAB>weight`, sorted by the line's text. */
    fun lines(table: NextWords): List<String> =
        table.pairs().map { (before, next, weight) -> "${if (before == Sentences.START) START else before}\t$next\t$weight" }.toList().sorted()

    /** The SHA-256 of [lines], each ended by a line feed, in UTF-8: what `cli next-dump <table> | sha256sum` prints. */
    fun sha256(table: NextWords): String {
        val digest = MessageDigest.getInstance("SHA-256")
        for (line in lines(table)) digest.update((line + "\n").toByteArray(Charsets.UTF_8))
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
