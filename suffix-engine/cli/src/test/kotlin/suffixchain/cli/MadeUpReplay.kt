package suffixchain.cli

import suffixchain.engine.KeyGrid
import java.util.Locale

/** The made-up recording of the replay bench (`made-up-replay.txt`): every word in it is invented. */
object MadeUpReplay {
    val tr: Locale = Locale.forLanguageTag("tr")

    val lines: List<String> =
        javaClass.getResource("/made-up-replay.txt")!!.readText(Charsets.UTF_8).lines().filter { it.isNotEmpty() }

    fun sessions(): List<RecSession> = RecordingFile.read(lines.asSequence())

    fun cases(): CaseList = ReplayCases.of(sessions(), TurkishQ.partners, tr)

    /** The grid of the made-up keyboard, digits included. */
    fun grid(list: CaseList = cases()): KeyGrid = KeyGrid.of(list.cases.first().keys, tr, withDigits = true)
}
