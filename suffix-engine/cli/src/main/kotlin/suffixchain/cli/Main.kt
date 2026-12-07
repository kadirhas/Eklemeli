package suffixchain.cli

import suffixchain.engine.EngineOptions
import suffixchain.engine.FixRule
import suffixchain.engine.SuffixEngine
import java.io.File
import java.util.Locale
import kotlin.system.exitProcess

private const val USAGE = """usage:
  demo <pack> [--us] [word ...]  show the suggestion bar for each word; no words: interactive.
                                 A plain letter has no touch point; o/p is an o tapped near the border
                                 towards p; o! is an o tapped in the middle of its key (Turkish Q layout).
                                 --us: typed on a US layout, where the letters it lacks are restored
  eval <pack> <test.tsv>         type the held-back words with a simulated typist
  typos <pack> <test.tsv> [<freq.txt>]
                                 one wrong letter in each held-back word: what the bar and the space make of it;
                                 the words of the frequency list seen fewer than 3 times measure the risk
  taps <pack> <test.tsv> [<freq.txt>]
                                 a simulated finger types the held-back words: what the space makes of them
                                 with the place of each tap counted, next to the rule of package 6
  learn <pack> <a,b,c> step ...  the bar with a personal table, in a sentence of the pack's language;
                                 a,b,c are words of another language; a step "+word" is the user
                                 writing that word, any other step shows the bar for it
  recording <file>               sum up each session of a recording shared from the keyboard's recording mode
  ${ReplayArgs.USAGE}
                                 replay each recording through the engine: what the space would write for every
                                 recorded word under today's rule and under others. Prints counts, never typed text.
                                 --half: only the sessions with an even (0) or odd (1) number; --cases: one line
                                 per known miss, without its letters; --dicts: the folder of the keyboard's
                                 dictionaries, asked about strings the recording has no answer for
"""

/** The rules the replay compares; today's first. */
private val replaySettings: List<Setting> = FixRule.TAPS.let { base ->
    // one letter too many or missing
    val length = base.copy(extraSupport = 0.05, extraNearSupport = 0.2, missingSupport = 0.02, lengthChangeFrom = 5)
    listOf(
        Setting("today", base, ofTheSession = true),
        Setting("digits", base.copy(digits = true)),
        Setting("mix-up 0.05", base.copy(mixUpSupport = 0.05)),
        Setting("mix-up 0.1", base.copy(mixUpSupport = 0.1)),
        Setting("mix-up 0.2", base.copy(mixUpSupport = 0.2)),
        Setting("length from 5", length),
        Setting("length from 4", length.copy(lengthChangeFrom = 4)),
        Setting("length from 6", length.copy(lengthChangeFrom = 6)),
        Setting("length halved", length.copy(extraSupport = 0.025, extraNearSupport = 0.1, missingSupport = 0.01)),
        Setting("length doubled", length.copy(extraSupport = 0.1, extraNearSupport = 0.4, missingSupport = 0.04)),
        Setting("length halved from 4", length.copy(extraSupport = 0.025, extraNearSupport = 0.1, missingSupport = 0.01, lengthChangeFrom = 4)),
        Setting("length halved from 6", length.copy(extraSupport = 0.025, extraNearSupport = 0.1, missingSupport = 0.01, lengthChangeFrom = 6)),
        Setting("extra only, halved", base.copy(extraSupport = 0.025, extraNearSupport = 0.1, lengthChangeFrom = 5)),
        Setting("missing only, halved", base.copy(missingSupport = 0.01, lengthChangeFrom = 5)),
        // digits and a letter too many together, and the rule that came out
        Setting("digits + too many", base.copy(digits = true, extraSupport = 0.025, extraNearSupport = 0.1, lengthChangeFrom = 5)),
        Setting("missed", FixRule.MISSED),
        Setting("keyboard", FixRule.KEYBOARD),
        Setting("no floor", base.copy(floor = 0.0)),
        Setting("floor 0.1", base.copy(floor = 0.1)),
        Setting("floor 0.25", base.copy(floor = 0.25)),
        // the keys as the recording shows fingers to hit them: a wider scatter, a little right of and above the middle
        Setting("picture measured", base, spread = 0.29, shiftAcross = 0.04, shiftUp = 0.03),
        // the conditions that held known misses back, each loosened alone
        Setting("any sentence", base.copy(otherSentences = true)),
        Setting("spelling yields", base.copy(spellingYields = true)),
        Setting("from 2 letters", base.copy(shortest = 2)),
    ) +
        // a typo that is a word itself: the support its tap needs, and how many times more often the other word is written;
        // with a letter's partner, which is offered and never written
        listOf(0.3, 0.5, 0.8).flatMap { support ->
            listOf(3, 5, 10, 20).map { times ->
                Setting("word $support x$times", base.copy(wordSupport = support, wordTimes = times.toDouble(), mixUpSupport = 0.1))
            }
        }
}

fun main(args: Array<String>) {
    try {
        run(args)
    } catch (e: IllegalArgumentException) {
        System.err.println(e.message)
        exitProcess(2)
    }
}

/** The words of a frequency list seen fewer than 3 times: the pack keeps words seen at least 3 times, so it does not know these. */
private fun rareWords(list: String?): List<Pair<String, Long>> = list?.let {
    File(it).useLines(Charsets.UTF_8) { lines ->
        lines.map { line -> line.split(' ') }.filter { parts -> parts.size == 2 && (parts[1].toLongOrNull() ?: 3) < 3 }
            .map { parts -> parts[0] to parts[1].toLong() }.toList()
    }
} ?: emptyList()

private fun run(args: Array<String>) {
    when {
        args.size >= 2 && args[0] == "demo" -> {
            val engine = SuffixEngine(Eval.openPack(File(args[1])))
            val layout = if ("--us" in args.drop(2)) Layout.US else Layout.TURKISH_Q
            val words = args.drop(2).filter { it != "--us" }
            if (words.isEmpty()) Demo.interactive(engine, layout) else Demo.printBars(engine, words, layout)
        }
        args.size == 3 && args[0] == "eval" -> Eval.main(File(args[1]), File(args[2]))
        args.size == 2 && args[0] == "recording" -> try {
            val sessions = File(args[1]).useLines(Charsets.UTF_8) { RecordingReader.read(it) }
            RecordingReader.print(sessions, System.out)
        } catch (e: RecordingFormatException) {
            throw IllegalArgumentException("${args[1]} is not a recording of the keyboard: ${e.message}")
        }
        args.isNotEmpty() && args[0] == "replay" -> {
            val replayArgs = ReplayArgs.parse(args.drop(1))
            // As the keyboard opens it: six suggestions an answer.
            val pack = Eval.openPack(replayArgs.pack)
            val engine = SuffixEngine(pack, EngineOptions(slots = Replay.SLOTS))
            replayArgs.files.forEachIndexed { index, file ->
                val sessions = try {
                    file.useLines(Charsets.UTF_8) { RecordingFile.read(it) }
                } catch (e: RecordingFormatException) {
                    throw IllegalArgumentException("recording ${index + 1} is not a recording of the keyboard: ${e.message}")
                }
                if (replayArgs.files.size > 1) println("==== recording ${index + 1} of ${replayArgs.files.size} ====")
                // The word lists of the languages the recording was typed with, as the keyboard has them.
                val lists = replayArgs.dicts?.let { folder ->
                    ReplayArgs.otherLanguages(sessions, pack.language).mapNotNull { tag ->
                        val dictionary = ReplayArgs.dictionary(folder, tag)
                        if (dictionary == null) println("no word list for the language $tag in the folder of dictionaries")
                        dictionary?.let { DictWords.read(it.readBytes()) }
                    }
                }
                val otherWords = lists?.takeIf { it.isNotEmpty() }?.let(DictWords::asker)
                val replay = Replay(engine, sessions, Locale.forLanguageTag(pack.language), TurkishQ.partners, otherWords)
                print(ReplayReport.of(replay, replaySettings, replayArgs.half, replayArgs.sheet))
            }
        }
        args.size in 3..4 && args[0] == "taps" -> {
            // The engine's rule first, then rules that differ from it in one thing.
            val base = FixRule.TAPS
            fun rule(
                margin: Double = base.margin, floor: Double = base.floor, two: Int = base.twoWrongFrom,
                three: Int = base.threeWrongFrom, start: Double = base.startSupport,
            ) = FixRule(margin, floor, two, three, start, base.tail, base.ownSupport)
            val never = Int.MAX_VALUE
            // Next to today's: the rule that came out of the replay bench (it differs only for digits,
            // which this finger never types), and a letter too many, which fails here.
            val rules = listOf(base, FixRule.MISSED, base.copy(extraSupport = 0.025, extraNearSupport = 0.1, lengthChangeFrom = 5)) +
                listOf(0.0, 0.1, 0.25, 0.5, 1.0, 2.0, 3.0, 5.0, 10.0, 30.0).map { rule(floor = it) } +
                listOf(rule(two = never, three = never)) + // one wrong letter only
                listOf(6, 5, 4, 3).map { rule(two = it) } +
                listOf(never, 9, 8, 7, 6).map { rule(three = it) } +
                listOf(Double.POSITIVE_INFINITY, 0.3, 0.5, 0.7).map { rule(start = it) } +
                listOf(1.5, 3.0, 10.0).map { rule(margin = it) }
            val fingers = listOf(Finger(0.20), Finger(0.25), Finger(0.30), Finger(0.25, mapOf('p' to (-0.4 to 0.0))))
            print(TapEval(SuffixEngine(Eval.openPack(File(args[1]))), Eval.readTestWords(File(args[2])))
                .report(fingers, rules, rareWords(args.getOrNull(3))))
        }
        args.size in 3..4 && args[0] == "typos" -> {
            val rare = rareWords(args.getOrNull(3))
            print(TypoEval(SuffixEngine(Eval.openPack(File(args[1]))), TurkishQ.swaps, Eval.readTestWords(File(args[2])))
                .report(
                    // The engine's setting (margin 3, tail 0), its neighbours, and two ways to protect rare
                    // correct forms that were measured and not taken.
                    listOf(
                        TypoEval.Setting(1.5, 0), TypoEval.Setting(3.0, 0), TypoEval.Setting(10.0, 0),
                        TypoEval.Setting(3.0, 1), TypoEval.Setting(3.0, 0, leaveWordPlusLetter = true),
                    ),
                    rare,
                ))
        }
        args.size >= 4 && args[0] == "learn" ->
            Demo.printLearning(SuffixEngine(Eval.openPack(File(args[1]))), args[2].split(',').toSet(), args.drop(3))
        else -> {
            System.err.print(USAGE)
            exitProcess(2)
        }
    }
}
