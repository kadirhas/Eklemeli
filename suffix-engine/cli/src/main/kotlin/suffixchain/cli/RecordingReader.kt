package suffixchain.cli

import java.util.Locale

/** What one session of a recording adds up to. [ended]: why it ended, or null if the file has no end line for it. */
class SessionSummary(
    val at: String, val app: String, val minutes: Double, val keys: Int, val words: Int,
    val fixesWritten: Int, val fixesTakenBack: Int, val slotsTapped: Int, val autoSpacesDeleted: Int,
    val slowestBarMs: Long, val ended: String?,
)

/**
 * Reads a recording of the keyboard's recording mode (design 7.12) and sums up each session.
 * This is the proof that a recording can be read on the PC; the analysis itself is the work
 * of package 8.
 *
 * The lines themselves are read and checked by [RecordingFile]. Both sides, the keyboard app
 * and this reader, are tested against the same made-up recording (`cli/src/test/resources`).
 */
object RecordingReader {
    /** What a `word` line says of a word that one of the keyboard's own rules wrote; `twin` since 0.23.0 (design 7.31). */
    private val WRITTEN_BY_A_RULE = setOf("engine", "suggestion", "short", "swapped", "twin")

    /** One summary per session. A session runs from a `session` line to the line before the next one. */
    fun read(lines: Sequence<String>): List<SessionSummary> = RecordingFile.read(lines).map(::summary)

    private fun summary(session: RecSession): SessionSummary {
        val first = session.lines.first()
        var keys = 0
        var words = 0
        var fixesWritten = 0
        var fixesTakenBack = 0
        var slotsTapped = 0
        var autoSpacesDeleted = 0
        var slowestBarMs = 0L
        var ended: String? = null
        for (line in session.lines) {
            when (line.kind) {
                "key" -> keys++
                "word" -> {
                    words++
                    // since 0.14.0 a word can also be written by the rule of the first suggestion (design 7.20), and by the rules after it
                    if (line.text("by") in WRITTEN_BY_A_RULE) fixesWritten++
                }
                "undo" -> when (line.text("what")) {
                    "fix" -> fixesTakenBack++
                    "autospace" -> autoSpacesDeleted++
                }
                "pick" -> slotsTapped++
                "bar" -> slowestBarMs = maxOf(slowestBarMs, line.number("ms"))
                "end" -> ended = line.text("why")
            }
        }
        return SessionSummary(
            first.text("at"), first.text("app"), session.lines.last().t / 60_000.0, keys, words, fixesWritten, fixesTakenBack,
            slotsTapped, autoSpacesDeleted, slowestBarMs, ended,
        )
    }

    /** One block per session, one number per line with its name in words. */
    fun print(sessions: List<SessionSummary>, out: Appendable) {
        if (sessions.isEmpty()) {
            out.append("no sessions in this recording\n")
            return
        }
        sessions.forEachIndexed { index, session ->
            if (index > 0) out.append('\n')
            out.append("session ${index + 1} of ${sessions.size}: ${session.at}, in ${session.app}\n")
            out.append("  length: ${String.format(Locale.ROOT, "%.1f", session.minutes)} minutes\n")
            out.append("  keys: ${session.keys}\n")
            out.append("  words written: ${session.words}\n")
            out.append("  fixes written by the engine: ${session.fixesWritten}\n")
            out.append("  fixes taken back: ${session.fixesTakenBack}\n")
            out.append("  slots tapped: ${session.slotsTapped}\n")
            out.append("  automatic spaces deleted: ${session.autoSpacesDeleted}\n")
            out.append("  slowest bar: ${session.slowestBarMs} ms after its key\n")
            out.append("  ended: ${session.ended ?: "no end line (the keyboard was restarted, or the file was shared while recording)"}\n")
        }
    }
}
