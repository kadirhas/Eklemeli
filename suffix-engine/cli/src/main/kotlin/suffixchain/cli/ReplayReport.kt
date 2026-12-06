package suffixchain.cli

import java.util.Locale

/**
 * The report of the replay bench (design 7.13). It holds counts, categories and single
 * letters, and no word of the recording.
 */
object ReplayReport {
    /** What was read: sessions, keys, words; the cases by sort; what was left out. */
    fun read(replay: Replay): String = buildString {
        val sessions = replay.sessions
        val list = replay.cases
        fun lines(kind: String) = sessions.sumOf { session -> session.lines.count { it.kind == kind } }
        append("What was read\n")
        append("  ${sessions.size} sessions, ${lines("key")} keys, ${lines("word")} words ended by a separator, ${lines("pick")} taps on the bar\n")
        append("  cases, of ${list.cases.size}:\n")
        append("    whole words: ${list.cases.count { it.sort == Sort.WHOLE }}\n")
        append("    rebuilt words: ${list.cases.count { it.sort == Sort.REBUILT }} (a run of backspace inside the word; the engine alone, as support)\n")
        append("    taps on a longer form: ${list.cases.count { it.sort == Sort.CONTINUATION_TAP }} (for the cost side: a fix shown there disturbs the bar)\n")
        append("  left out:\n")
        append("    not typed key by key: ${list.notFromKeys}\n")
        for ((why, count) in list.leftOut.entries.sortedByDescending { it.value }) append("      $why: $count\n")
        append("  among the whole words:\n")
        append("    changed afterwards into something unclear: ${list.unclear} (reworded; on neither side)\n")
        append("  digits before a first letter: ${list.digitsFirst} (the keyboard never makes them part of a word)\n")
        append("  strings the file answers both ways for \"a word of another language\": ${replay.answeredBothWays}\n")
    }

    /** The bench against the phone under today's rule. */
    fun proof(proof: Proof): String = buildString {
        append("The proof: every engine line answered again under today's rule\n")
        append("  of ${proof.lines} engine lines, ${proof.decidable} can be decided (the file answers everything the engine asks)\n")
        append("  of those ${proof.decidable}: ${proof.agree} agree with the phone (${share(proof.agree, proof.decidable)})\n")
        append("  lines where the file or the bench names a fix: ${proof.withFix}, of which ${proof.withFixAgree} agree (${share(proof.withFixAgree, proof.withFix)})\n")
        if (proof.causes.isNotEmpty()) {
            append("  the ${proof.withFix - proof.withFixAgree} that disagree:\n")
            for ((cause, count) in proof.causes.entries.sortedByDescending { it.value }) append("    $cause: $count\n")
        }
    }

    internal fun share(part: Int, whole: Int): String = if (whole == 0) "-" else String.format(Locale.ROOT, "%.1f%%", 100.0 * part / whole)
}
