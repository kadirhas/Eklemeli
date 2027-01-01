package suffixchain.cli

import suffixchain.engine.EngineOptions
import suffixchain.engine.FixRule
import suffixchain.engine.SuffixEngine
import java.io.File
import java.util.Locale
import kotlin.system.exitProcess

private const val NEXT_USAGE =
    "next <pack> --tables <folder> [--tables <folder> ...] --dicts <folder> [--half 0|1] [--skip <file name>:<sessions>] [--apart <file name>:<sessions>] [--proof] <file> [<file> ...]"

private const val PHRASES_USAGE = "phrases <pack> --tables <folder> --dicts <folder> [--share N] <phrases file> [<phrases file> ...]"

private const val USAGE = """usage:
  demo <pack> [--us] [word ...]  show the suggestion bar for each word; no words: interactive.
                                 A plain letter has no touch point; o/p is an o tapped near the border
                                 towards p; o! is an o tapped in the middle of its key (Turkish Q layout).
                                 --us: typed on a US layout, where the letters it lacks are restored
  eval <pack> <test.tsv>         type the held-back words with a simulated typist
  typos <pack> <test.tsv> [<freq.txt>]
                                 one wrong letter in each held-back word: what the bar and the space make of it;
                                 the words of the frequency list seen fewer than 3 times measure the risk
  taps <pack> <test.tsv> [<freq.txt>] [--us]
                                 a simulated finger types the held-back words: what the space makes of them
                                 with the place of each tap counted, next to the rule of package 6.
                                 --us: the finger types on a US layout, plain; how the words come out
  plain <pack> <test.tsv> <freq.txt> --dicts <folder>
                                 the held-back words typed on a US layout, in the plain letters of its keys: how
                                 often the space writes the word with its letters restored, another word, or leaves
                                 it; which words of the keyboard's English and Turkish dictionaries (in the folder)
                                 a restore would change; the time per answer
  names <pack> <test.tsv> <freq.txt> --dicts <folder> [--out <folder>]
                                 what the space makes of typed words once the engine reads the names of the pack:
                                 ordinary words that must stay, names typed in one piece with their suffix, with a
                                 finger and in plain letters; the builder's table names.tsv is read from beside the
                                 pack; --out: the folder the lists for reading are written into
  learn <pack> <a,b,c> step ...  the bar with a personal table, in a sentence of the pack's language;
                                 a,b,c are words of another language; a step "+word" is the user
                                 writing that word, any other step shows the bar for it
  recording <file>               sum up each session of a recording shared from the keyboard's recording mode
  ${ReplayArgs.USAGE}
                                 replay each recording through the engine: what the space would write for every
                                 recorded word under today's rule and under others. Prints counts, never typed text.
                                 --half: only the sessions with an even (0) or odd (1) number; --cases: one line
                                 per known miss, without its letters; --dicts: the folder of the keyboard's
                                 dictionaries, asked about strings the recording has no answer for; --names: also
                                 count what the space would write differently with the names of the pack read
  $NEXT_USAGE
                                 what the tables of word pairs would have put on the bar in recordings (design 7.21
                                 and 7.33): before a word, after one letter and after two. --tables: a folder with
                                 one <language>.next per language, every folder gets every row; --skip and --apart:
                                 sessions of a file (all, n or a-b, counted from 0) that are left out, or reported
                                 under a heading of their own; a session that a later file holds again is read
                                 once; --proof: the report ends with the share's rule and the lines of design 7.33
  $PHRASES_USAGE
                                 common phrases, one a line in a file named after its language (en.txt): what the
                                 tables put on the bar behind the words before each phrase's last word.
                                 --share: from which share (200 is every time) a guess counts as strong
  next-dump <table>              every pair of a table of word pairs, one a line: before<TAB>next<TAB>weight, sorted
                                 by the line's text, <s> for the start of a sentence; for comparing two tables
  $TWIN_WORDS_USAGE
                                 the words of the Swedish list that share their plain spelling (an a for every å
                                 and ä) with another, one a line as plain spelling, word, count (design 7.34)
  $TWINS_USAGE
                                 Swedish å and ä from a plain a (design 7.31): what the rule would write on public
                                 text (--as sv: typed with a plain a; --as other: Turkish or English text as it is)
                                 and on recordings; --tables: the folder with the Swedish table of word pairs
"""

/**
 * The rules the replay compares; today's first. Every other row is a change to the rule of the
 * keyboard that wrote the session, but for the two that name a whole rule.
 */
internal val replaySettings: List<Setting> = run {
    // one letter too many or missing
    fun FixRule.length() = copy(extraSupport = 0.05, extraNearSupport = 0.2, missingSupport = 0.02, lengthChangeFrom = 5)
    listOf(
        Setting("today", { it }, ofTheSession = true),
        Setting("digits", { it.copy(digits = true) }),
        Setting("mix-up 0.05", { it.copy(mixUpSupport = 0.05) }),
        Setting("mix-up 0.1", { it.copy(mixUpSupport = 0.1) }),
        Setting("mix-up 0.2", { it.copy(mixUpSupport = 0.2) }),
        Setting("length from 5", { it.length() }),
        Setting("length from 4", { it.length().copy(lengthChangeFrom = 4) }),
        Setting("length from 6", { it.length().copy(lengthChangeFrom = 6) }),
        Setting("length halved", { it.length().copy(extraSupport = 0.025, extraNearSupport = 0.1, missingSupport = 0.01) }),
        Setting("length doubled", { it.length().copy(extraSupport = 0.1, extraNearSupport = 0.4, missingSupport = 0.04) }),
        Setting("length halved from 4", { it.length().copy(extraSupport = 0.025, extraNearSupport = 0.1, missingSupport = 0.01, lengthChangeFrom = 4) }),
        Setting("length halved from 6", { it.length().copy(extraSupport = 0.025, extraNearSupport = 0.1, missingSupport = 0.01, lengthChangeFrom = 6) }),
        Setting("extra only, halved", { it.copy(extraSupport = 0.025, extraNearSupport = 0.1, lengthChangeFrom = 5) }),
        Setting("missing only, halved", { it.copy(missingSupport = 0.01, lengthChangeFrom = 5) }),
        // digits and a letter too many together, and the rule that came out
        Setting("digits + too many", { it.copy(digits = true, extraSupport = 0.025, extraNearSupport = 0.1, lengthChangeFrom = 5) }),
        Setting("missed", { FixRule.MISSED }),
        Setting("keyboard", { FixRule.KEYBOARD }),
        Setting("no floor", { it.copy(floor = 0.0) }),
        Setting("floor 0.1", { it.copy(floor = 0.1) }),
        Setting("floor 0.25", { it.copy(floor = 0.25) }),
        // the keys as the recording shows fingers to hit them: a wider scatter, a little right of and above the middle
        Setting("picture measured", { it }, spread = 0.29, shiftAcross = 0.04, shiftUp = 0.03),
        // the conditions that held known misses back, each loosened alone
        Setting("any sentence", { it.copy(otherSentences = true) }),
        Setting("spelling yields", { it.copy(spellingYields = true) }),
        Setting("from 2 letters", { it.copy(shortest = 2) }),
        // a digit hit for a letter in a word of another language (design 7.17), and the tap it needs
        Setting("digits, other languages", { it.withOtherLanguageDigits() }),
        Setting("digits, other languages, support 0.05", { it.withOtherLanguageDigits().copy(otherLanguageSupport = 0.05) }),
        Setting("digits, other languages, support 0.001", { it.withOtherLanguageDigits().copy(otherLanguageSupport = 0.001) }),
        // the same as a keyboard since 0.12.0 asks it: the pack's language first. On a session of 0.8.0 or later this
        // is the row above; on an older one, whose rule has no digits, it is that row and "digits" together
        Setting("digits of both kinds", { it.copy(digits = true).withOtherLanguageDigits() }),
        // a digit may also be read where it was touched on its own key (the bound of 0.12.0 taken away)
        Setting("digits, other languages, on the key too", { it.withOtherLanguageDigits().copy(otherLanguageDepth = Double.NEGATIVE_INFINITY) }),
        // two neighbouring letters in the wrong order (design 7.29), and how often the pack must have the turned word
        Setting("swapped letters", { it.withSwappedLetters() }),
        Setting("swapped letters, count 20", { it.withSwappedLetters().copy(swappedCount = 20) }),
        Setting("swapped letters, count 1000", { it.withSwappedLetters().copy(swappedCount = 1000) }),
        // also where the engine keeps the letters only as a word of another language's list with a chain behind it,
        // and how often the pack must have the turned word there
        Setting("swapped letters, over a reading by spelling", { it.withSwappedLetters().withSwapsOverSpelling() }),
        Setting("swapped letters, over a reading by spelling, count 100", { it.withSwappedLetters().withSwapsOverSpelling().copy(swappedSpellingCount = 100) }),
    ) +
        firstSuggestionRows() +
        ownCorrectionRows() +
        // a typo that is a word itself: the support its tap needs, and how many times more often the other word is written;
        // with a letter's partner, which is offered and never written
        listOf(0.3, 0.5, 0.8).flatMap { support ->
            listOf(3, 5, 10, 20).map { times ->
                Setting("word $support x$times", { it.copy(wordSupport = support, wordTimes = times.toDouble(), mixUpSupport = 0.1) })
            }
        }
}

/** The name of the row every row of the first suggestion is counted against. */
private const val AS_0_13_1 = "as 0.13.1"

/**
 * Letters that are no word, written as the keyboard's own first suggestion (design 7.20). Each
 * row is a whole rule, the rule of 0.13.1 with the new one, whatever the session's keyboard was,
 * and is counted against the row of 0.13.1 itself: what 0.12.0 fixes already is no gain of it.
 */
private fun firstSuggestionRows(): List<Setting> {
    val base = Replay.ruleOf("0.13.1")
    val rule = base.withFirstSuggestion()
    fun row(name: String, continuedToo: Boolean = false, change: (FixRule) -> FixRule = { it }) =
        Setting("first suggestion, $name", { change(rule) }, against = AS_0_13_1, continuedToo = continuedToo)
    return listOf(Setting(AS_0_13_1, { base })) +
        // the floor a word's count, lowered by what the touches leave open, has to reach
        listOf(0, 20, 40, 60, 80, 100, 120, 140).map { floor -> row("floor $floor") { it.copy(suggestionFloor = floor.toDouble()) } } +
        listOf(
            // how much of the touches' support weighs as one point of the count
            row("point 1.05") { it.copy(suggestionPoint = 1.05) },
            row("point 1.12") { it.copy(suggestionPoint = 1.12) },
            // the conditions, each loosened or tightened alone
            row("second 10 behind") { it.copy(suggestionAhead = 10.0) },
            row("from 2 characters") { it.copy(suggestionShortest = 2) },
            row("where the bar's language is the pack's") { it.copy(suggestionBarSentence = true) },
            row("in any sentence") { it.copy(suggestionAnySentence = true) },
            row("a continued word too", continuedToo = true),
            // no rule of the keyboard: counted for the sentence's language (package 16)
            row("also over words of another list") { it.copy(suggestionOverWords = true) },
        )
}

/** The name of the row every row of the keyboard's own correction is counted against. */
private const val AS_0_19_0 = "as 0.19.0"

/**
 * A correction of the keyboard's own that only respells the typed letters (design 7.26). Each row
 * is a whole rule, the rule of 0.19.0 with the new one, whatever the session's keyboard was, and
 * is counted against the row of 0.19.0 itself. The first row is the rule a keyboard asks under
 * since 0.20.0; the others were measured against it and no keyboard asks under them.
 */
private fun ownCorrectionRows(): List<Setting> {
    val base = Replay.ruleOf("0.19.0")
    val rule = base.withStockRule()
    fun row(name: String, change: (FixRule) -> FixRule = { it }) =
        Setting("respelling yields$name", { change(rule) }, against = AS_0_19_0, block = Setting.OWN_CORRECTION)
    return listOf(
        Setting(AS_0_19_0, { base }),
        row(""),
        // where neither the engine's fix nor the next suggestion is written, the typed letters stay
        row(", else typed") { it.copy(respellingDropped = true) },
        // only where the sentence's language does not spell the word so
        row(", by sentence") { it.copy(respellingBySentence = true) },
        row(", by sentence, else typed") { it.copy(respellingBySentence = true, respellingDropped = true) },
        // every correction of the keyboard's own yields to the engine's fix, not only a respelling
        Setting("every own correction yields", { base.copy(overStock = true) }, against = AS_0_19_0, block = Setting.OWN_CORRECTION),
    )
}

/** The language added beside the pack's for the measurement of plain typing. */
private const val PLAIN_OTHER_LANGUAGE = "en-US"

/** The languages added beside the pack's for the measurement of names. */
private val NAMES_OTHER_LANGUAGES = listOf("en-US", "sv")

/** Plain spellings that 0.8.0 left as typed on a US layout (design 7.14): the report says by name what becomes of each. */
private val PLAIN_TRACED = listOf("simdi", "bugun", "ogrendim", "yaptim", "soyledi", "soyleyeceklerini")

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
                        dictionary?.let { DictWords.readCounted(it.readBytes()) }
                    }
                }
                val otherWords = lists?.takeIf { it.isNotEmpty() }?.let { all -> DictWords.asker(all.map { it.keys }) }
                // A name is held back only by a word of another language in small letters, as it stands in the list
                // and counted common enough there, as the keyboard asks since 0.11.0.
                val otherSmallWords = lists?.takeIf { it.isNotEmpty() && replayArgs.names }?.let { DictWords.smallAsker(it) }
                // How common a word is there, for two readings of letters with a digit.
                val otherWordCounts = lists?.takeIf { it.isNotEmpty() }?.let { DictWords.counter(it) }
                // The language each word's sentence was read as, and that language's word list (design 7.26).
                val sentenceLists = replayArgs.dicts?.let { SentenceLists.of(sessions, engine, pack.language, it) }
                lateinit var replay: Replay
                val sentenceHas = sentenceLists?.let { lists -> { case: Case, word: String -> lists.has(replay.cases.cases, case, word) } }
                val sentenceCount = sentenceLists?.let { lists -> { case: Case, word: String -> lists.count(replay.cases.cases, case, word) } }
                replay = Replay(engine, sessions, Locale.forLanguageTag(pack.language), TurkishQ.partners, otherWords, otherSmallWords, otherWordCounts, sentenceHas, sentenceCount)
                sentenceLists?.tiedOf(replay.cases.cases)?.let { (lines, languages) ->
                    println("the sentence's language (design 7.26): ${replay.cases.cases.count { it.sort == Sort.WHOLE }} whole words, $lines tied to a word line, $languages of them with a language")
                }
                print(ReplayReport.of(replay, replaySettings, replayArgs.half, replayArgs.sheet, replayArgs.names))
            }
        }
        args.isNotEmpty() && args[0] == "next" -> nextReport(args.drop(1))
        args.isNotEmpty() && args[0] == "phrases" -> phraseReport(args.drop(1))
        args.isNotEmpty() && args[0] == "language" -> languageReport(args.drop(1))
        args.isNotEmpty() && args[0] == "twins" -> twinReport(args.drop(1))
        args.isNotEmpty() && args[0] == "held-back" -> heldBack(args.drop(1))
        args.isNotEmpty() && args[0] == "twin-words" -> twinWords(args.drop(1))
        args.size == 2 && args[0] == "next-dump" -> {
            val out = java.io.PrintStream(java.io.FileOutputStream(java.io.FileDescriptor.out).buffered(), false, "UTF-8")
            NextDump.lines(suffixchain.engine.NextWords.open(java.nio.ByteBuffer.wrap(File(args[1]).readBytes()))).forEach { out.print(it + "\n") }
            out.flush()
        }
        args.size in 4..5 && args[0] == "taps" && args.last() == "--us" -> {
            val engine = SuffixEngine(Eval.openPack(File(args[1])), EngineOptions(slots = Replay.SLOTS))
            val fingers = listOf(0.20, 0.25, 0.30).map { Finger(it, layout = Layout.US, plainLetters = engine.plainLetters) }
            print(TapEval(engine, Eval.readTestWords(File(args[2])), Layout.US, engine.plainLetters, FixRule.PLAIN)
                .plainReport(fingers, rareWords(args.getOrNull(3)?.takeIf { it != "--us" })))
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
        args.size == 6 && args[0] == "plain" && args[4] == "--dicts" -> {
            // As the keyboard opens the pack and asks it, with the pack's language first and English added.
            val pack = Eval.openPack(File(args[1]))
            val folder = File(args[5])
            fun words(tag: String) = DictWords.read(
                (ReplayArgs.dictionary(folder, tag) ?: throw IllegalArgumentException("no word list for the language $tag in $folder")).readBytes(),
            )
            val eval = PlainEval(
                SuffixEngine(pack, EngineOptions(slots = Replay.SLOTS)), Eval.readTestWords(File(args[2])),
                otherWords = words(PLAIN_OTHER_LANGUAGE).mapTo(HashSet()) { it.lowercase(Locale.ROOT) }, ownList = words(pack.language),
                locale = Locale.forLanguageTag(pack.language),
            )
            print(eval.report(listOf(3.0, 5.0, 10.0), rareWords(args[3]), PLAIN_TRACED))
        }
        (args.size == 6 || (args.size == 8 && args[6] == "--out")) && args[0] == "names" && args[4] == "--dicts" -> {
            val packFile = File(args[1])
            val pack = Eval.openPack(packFile)
            val folder = File(args[5])
            fun words(tag: String) = DictWords.readCounted(
                (ReplayArgs.dictionary(folder, tag) ?: throw IllegalArgumentException("no word list for the language $tag in $folder")).readBytes(),
            )
            val candidates = File(packFile.absoluteFile.parentFile, "names.tsv").takeIf { it.isFile }?.let(NameEval::readCandidates) ?: emptyList()
            val report = NameEval(
                pack, Eval.readTestWords(File(args[2])), NameEval.readFullList(File(args[3])),
                otherLists = NAMES_OTHER_LANGUAGES.map { it to words(it) }, ownList = words(pack.language).keys, candidates = candidates,
                locale = Locale.forLanguageTag(pack.language),
            ).report()
            print(report.text)
            args.getOrNull(7)?.let { out ->
                val into = File(out)
                require(into.isDirectory) { "$out is no folder" }
                for ((name, text) in report.files) File(into, name).writeText(text, Charsets.UTF_8)
            }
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

/**
 * Writes the words the rule for marked twins can ask the Swedish table about (design 7.34,
 * [TwinWords]), one a line as plain spelling, word and count, for `next-count --times-of` and
 * `next-pack --twin-words`.
 */
private fun twinWords(args: List<String>) {
    val options = HashMap<String, String>()
    var at = 0
    while (at < args.size) {
        val name = args[at].removePrefix("--")
        val value = args.getOrNull(at + 1)
        if (!args[at].startsWith("--") || value == null || name !in setOf("dict", "out")) throw IllegalArgumentException("usage: $TWIN_WORDS_USAGE")
        options[name] = value
        at += 2
    }
    val dict = options["dict"]?.let(::File)
    val out = options["out"]?.let(::File)
    if (dict == null || out == null) throw IllegalArgumentException("usage: $TWIN_WORDS_USAGE")
    val words = TwinWords.of(DictWords.readCounted(dict.readBytes()))
    out.bufferedWriter(Charsets.UTF_8).use { writer -> TwinWords.lines(words).forEach { writer.write(it + "\n") } }
    val groups = words.groupBy { it.plain }
    println(
        "${words.size} words share their plain spelling with another, under ${groups.size} plain spellings; " +
            "${groups.count { (plain, list) -> list.none { it.word == plain } }} of those are no word of the list themselves",
    )
}

private const val HELD_BACK_USAGE = "held-back --language <tag> --dict <main.dict> [--dict <main.dict> ...] [--pack <pack>] --pairs <tsv> --out <file>"

/**
 * Writes the words a table of word pairs must not offer (design 7.21), one a line, for
 * `next-pack --held-back`: the words the keyboard's dictionaries (`--dict`) hold back and, with
 * `--pack`, the forms among the next words of `--pairs` that the pack builds on such a word.
 */
private fun heldBack(args: List<String>) {
    val dicts = ArrayList<File>()
    val options = HashMap<String, String>()
    var at = 0
    while (at < args.size) {
        val name = args[at].removePrefix("--")
        val value = args.getOrNull(at + 1)
        if (!args[at].startsWith("--") || value == null || name !in setOf("language", "dict", "pack", "pairs", "out")) throw IllegalArgumentException("usage: $HELD_BACK_USAGE")
        if (name == "dict") dicts.add(File(value)) else options[name] = value
        at += 2
    }
    val language = options["language"]
    val pairs = options["pairs"]?.let(::File)
    val out = options["out"]?.let(::File)
    if (language == null || pairs == null || out == null || dicts.isEmpty()) throw IllegalArgumentException("usage: $HELD_BACK_USAGE")
    val bytes = dicts.map { it.readBytes() }
    val pack = options["pack"]?.let { Eval.openPack(File(it)) }
    val nextWords = pairs.useLines(Charsets.UTF_8) { lines -> lines.map { it.split('\t') }.filter { it.size == 3 }.mapTo(HashSet()) { it[1] } }
    val marked = bytes.flatMapTo(HashSet()) { DictWords.readHeldBack(it) }
    val held = HeldBack.of(language, marked, bytes.flatMapTo(HashSet()) { DictWords.read(it) }, pack?.let { it::stemsOf }, nextWords)
    out.bufferedWriter(Charsets.UTF_8).use { writer -> held.sorted().forEach { writer.write(it + "\n") } }
    println("$language: ${marked.size} words held back by ${dicts.size} ${if (dicts.size == 1) "dictionary" else "dictionaries"}, ${held.size} in the list, ${held.count { it in nextWords }} of them among the ${nextWords.size} next words")
}

/** The tables of one folder, one `<language>.next` per language, under the folder's name. */
private fun openTables(folder: File): Pair<String, suffixchain.engine.NextWordGuesses> {
    val files = folder.listFiles { file -> file.name.endsWith(".next") }?.sortedBy { it.name } ?: emptyList()
    if (files.isEmpty()) throw IllegalArgumentException("no table of word pairs in ${folder.path}")
    return folder.name to suffixchain.engine.NextWordGuesses(files.map { suffixchain.engine.NextWords.open(java.nio.ByteBuffer.wrap(it.readBytes())) })
}

/**
 * The report of design 7.21 and 7.33 on recordings: the bar that the tables of word pairs would
 * have built. `--tables`: a folder with one `<language>.next` per language; every folder gets
 * every row, and the first is the one the line of 7.21 is read on. `--dicts`: the keyboard's own
 * dictionaries. `--skip`, `--apart`: sessions of one file, named `<file name>:all`, `:n` or
 * `:a-b`, that are in no count, or in a count of their own. `--proof`: the proof of design 7.33.
 */
private fun nextReport(args: List<String>) {
    val plain = ArrayList<String>()
    val folders = ArrayList<File>()
    val skip = ArrayList<NextPlaces.Chosen>()
    val apart = ArrayList<NextPlaces.Chosen>()
    var dicts: File? = null
    var half: Int? = null
    var proof = false
    var at = 0
    fun value(option: String): String = args.getOrNull(++at) ?: throw IllegalArgumentException("$option needs a value\nusage: $NEXT_USAGE")
    while (at < args.size) {
        when (val arg = args[at]) {
            "--tables" -> folders.add(File(value(arg)))
            "--dicts" -> dicts = File(value(arg))
            "--half" -> half = value(arg).toIntOrNull()?.takeIf { it == 0 || it == 1 } ?: throw IllegalArgumentException("--half takes 0 or 1\nusage: $NEXT_USAGE")
            "--skip" -> skip.add(NextPlaces.Chosen.parse(value(arg)))
            "--apart" -> apart.add(NextPlaces.Chosen.parse(value(arg)))
            "--proof" -> proof = true
            else -> if (arg.startsWith("--")) throw IllegalArgumentException("unknown option $arg\nusage: $NEXT_USAGE") else plain.add(arg)
        }
        at++
    }
    if (plain.size < 2 || folders.isEmpty() || dicts == null) throw IllegalArgumentException("usage: $NEXT_USAGE")
    if (proof && half != null) throw IllegalArgumentException("--proof reads both halves itself: leave --half out\nusage: $NEXT_USAGE")
    val pack = Eval.openPack(File(plain[0]))
    val engine = SuffixEngine(pack)
    val packLanguage = Locale.forLanguageTag(pack.language).language
    val tables = folders.map(::openTables)
    val tags = LinkedHashSet<String>()
    tags.add(pack.language)
    val files = plain.drop(1).mapIndexed { index, name ->
        val sessions = try {
            File(name).useLines(Charsets.UTF_8) { RecordingFile.read(it) }
        } catch (e: RecordingFormatException) {
            throw IllegalArgumentException("recording ${index + 1} is not a recording of the keyboard: ${e.message}")
        }
        tags.addAll(ReplayArgs.otherLanguages(sessions, pack.language))
        File(name).name to sessions
    }
    for (chosen in skip + apart) {
        if (files.none { it.first == chosen.file }) throw IllegalArgumentException("--skip or --apart names ${chosen.file}, which is none of the recordings")
    }
    // a half is taken of each recording's own remaining sessions
    val read = NextPlaces.ofFiles(files, skip, apart, half)
    val lists = HashMap<String, Map<String, Int>>()
    for (tag in tags) {
        val dictionary = ReplayArgs.dictionary(dicts, tag)
        if (dictionary == null) println("no word list for the language $tag in the folder of dictionaries")
        dictionary?.let { lists[Locale.forLanguageTag(tag).language] = DictWords.readCounted(it.readBytes()) }
    }
    print(
        NextReport.of(
            read.all, tables, lists, engine::knows, packLanguage, apart = read.apart.takeIf { apart.isNotEmpty() }, skipped = read.skipped,
            halves = if (proof) read.halves else null,
        ),
    )
}

/**
 * The report of design 7.33 on common phrases. A file's name is its language (`en.txt`); the
 * languages of the other files are the keyboard's other languages. A word is a guess only if the
 * keyboard knows it, as in the report on recordings.
 */
private fun phraseReport(args: List<String>) {
    val plain = ArrayList<String>()
    var folder: File? = null
    var dicts: File? = null
    var share = suffixchain.engine.NextWordBar.STRONG_SHARE
    var at = 0
    fun value(option: String): String = args.getOrNull(++at) ?: throw IllegalArgumentException("$option needs a value\nusage: $PHRASES_USAGE")
    while (at < args.size) {
        when (val arg = args[at]) {
            "--tables" -> folder = File(value(arg))
            "--dicts" -> dicts = File(value(arg))
            "--share" -> share = value(arg).toIntOrNull()?.takeIf { it in 0..suffixchain.engine.NextWords.SHARE_FULL + 1 }
                ?: throw IllegalArgumentException("--share takes a number from 0 to ${suffixchain.engine.NextWords.SHARE_FULL + 1}\nusage: $PHRASES_USAGE")
            else -> if (arg.startsWith("--")) throw IllegalArgumentException("unknown option $arg\nusage: $PHRASES_USAGE") else plain.add(arg)
        }
        at++
    }
    if (plain.size < 2 || folder == null || dicts == null) throw IllegalArgumentException("usage: $PHRASES_USAGE")
    val pack = Eval.openPack(File(plain[0]))
    val engine = SuffixEngine(pack)
    val packLanguage = Locale.forLanguageTag(pack.language).language
    val guesses = openTables(folder).second
    val files = plain.drop(1).map { File(it) }
    val languages = files.map { it.name.substringBefore('.') }
    val lists = HashMap<String, Map<String, Int>>()
    for (language in languages) {
        // a language that has a list per country (English) is asked as the keyboard's first one of it
        val dictionary = ReplayArgs.dictionary(dicts, language) ?: ReplayArgs.dictionary(dicts, "$language-US")
            ?: dicts.listFiles { file -> file.name.startsWith("main_$language-") && file.name.endsWith(".dict") }?.minByOrNull { it.name }
            ?: throw IllegalArgumentException("no word list for the language $language in ${dicts.path}")
        lists[language] = DictWords.readCounted(dictionary.readBytes())
    }
    val known = { word: String, language: String -> NextReport.knows(word, language, lists, engine::knows, packLanguage) }
    val byLanguage = LinkedHashMap<String, List<PhraseReport.Line>>()
    files.forEachIndexed { index, file ->
        val phrases = file.readLines(Charsets.UTF_8).map { it.trim() }.filter { it.isNotEmpty() }
        byLanguage[languages[index]] = PhraseReport.lines(languages[index], languages.filter { it != languages[index] }, phrases, guesses, share, known)
    }
    println("tables: ${folder.path}")
    print(PhraseReport.text(byLanguage, share))
}

private const val LANGUAGE_USAGE = "language <pack> --dicts <folder> [--half 0|1] [--near N --limit N] <file> [<file> ...]"

/**
 * The report of design 7.22 on recordings: the reading of the sentence's language run over the
 * written words, with the pack and the keyboard's dictionaries, against the reading that was
 * recorded. `--half`: count only the even (0) or the odd (1) stays; the reading still runs over
 * all of them, because its numbers carry from one stay to the next. `--near` and `--limit`: the
 * rows for these two values only, in place of the table of values.
 */
private fun languageReport(args: List<String>) {
    val plain = ArrayList<String>()
    var dicts: File? = null
    var half: Int? = null
    var near: Int? = null
    var limit: Int? = null
    var at = 0
    fun value(option: String): String = args.getOrNull(++at) ?: throw IllegalArgumentException("$option needs a value\nusage: $LANGUAGE_USAGE")
    fun number(option: String): Int = value(option).toIntOrNull()?.takeIf { it >= 0 } ?: throw IllegalArgumentException("$option takes a whole number\nusage: $LANGUAGE_USAGE")
    while (at < args.size) {
        when (val arg = args[at]) {
            "--dicts" -> dicts = File(value(arg))
            "--half" -> half = value(arg).toIntOrNull()?.takeIf { it == 0 || it == 1 } ?: throw IllegalArgumentException("--half takes 0 or 1\nusage: $LANGUAGE_USAGE")
            "--near" -> near = number(arg)
            "--limit" -> limit = number(arg)
            else -> if (arg.startsWith("--")) throw IllegalArgumentException("unknown option $arg\nusage: $LANGUAGE_USAGE") else plain.add(arg)
        }
        at++
    }
    if (plain.size < 2 || dicts == null || (near == null) != (limit == null)) throw IllegalArgumentException("usage: $LANGUAGE_USAGE")
    val pack = Eval.openPack(File(plain[0]))
    val engine = SuffixEngine(pack)
    val personal = suffixchain.engine.PersonalEngine(engine)
    val packLanguage = Locale.forLanguageTag(pack.language).language
    val words = ArrayList<WrittenWord>()
    val tags = LinkedHashSet<String>()
    tags.add(pack.language)
    var stays = 0
    plain.drop(1).forEachIndexed { index, name ->
        val sessions = try {
            File(name).useLines(Charsets.UTF_8) { RecordingFile.read(it) }
        } catch (e: RecordingFormatException) {
            throw IllegalArgumentException("recording ${index + 1} is not a recording of the keyboard: ${e.message}")
        }
        tags.addAll(ReplayArgs.otherLanguages(sessions, pack.language))
        words += LanguageWords.of(sessions, stays)
        stays += sessions.size
    }
    val lists = LinkedHashMap<String, Map<String, Int>>()
    for (tag in tags) {
        val dictionary = ReplayArgs.dictionary(dicts, tag)
        if (dictionary == null) println("no word list for the language $tag in the folder of dictionaries")
        dictionary?.let { lists[Locale.forLanguageTag(tag).language] = DictWords.readCounted(it.readBytes()) }
    }
    val order = tags.map { Locale.forLanguageTag(it).language }.distinct()
    val top = engine.commonWords(1).firstOrNull()?.let(engine::wordCount) ?: 0L
    val ownList = lists[packLanguage] ?: emptyMap()
    // as the keyboard: the pack's language knows a word the pack does not count if the engine reads it or its own dictionary has it
    val packKnows = { word: String -> personal.knows(word) || LanguageReport.spellings(word, packLanguage).any { it in ownList } }
    val asked = HashMap<String, Map<String, Int>>()
    val counts = { word: String -> asked.getOrPut(word) { LanguageReport.counts(word, lists, packLanguage, engine::wordCount, top, packKnows) } }
    val truth = LanguageReport.hindsight(words, counts, order)

    val main = if (near != null && limit != null) LanguageSetting(near, limit) else LanguageSetting()
    // The fall at the start of a sentence both ways (design 7.22), and its neighbours: 2 is the design's first value.
    val falls = listOf(null, 2, 3, 4).map { LanguageSetting(main.near, main.limit, startFall = it) }.filter { it.name != main.name }
    val settings = listOf(main) + falls + LanguageSetting(main.near, main.limit, perApp = false) +
        if (near != null) emptyList() else listOf(20, 30, 40).flatMap { n -> listOf(3, 4, 6).map { l -> LanguageSetting(n, l) } }.filter { it.name != main.name }
    val rows = LanguageReport.rows(words, truth, counts, order, packLanguage, settings, half)
    val all = rows.first()
    println("the sentence's language (design 7.22); counts only")
    println(
        "stays $stays | word lines ${words.size} | languages ${order.joinToString(" ")}" + (half?.let { " | counted: the ${if (it == 0) "even" else "odd"} stays" } ?: ""),
    )
    println(
        "kept words ${all.kept} | with a recorded reading ${all.words} | read wrong today (the pack's language or not) ${all.wrongToday} (${LanguageReport.share(all.wrongToday, all.words)})",
    )
    println("hindsight: " + order.joinToString(" | ") { language -> "$language ${rows.first { it.group == language }.kept}" })
    val recorded = LanguageReport.recorded(words, truth, half)
    if (recorded.words > 0) {
        println(
            "kept words with the keyboard's own reading of all its languages (0.16.0 on) ${recorded.words} | " +
                "it is the hindsight language for ${recorded.agree} (${LanguageReport.share(recorded.agree, recorded.words)})",
        )
    }
    LanguageReport.print(rows, System.out)
    println()
    for ((form, small) in LanguageReport.small(words, truth, counts, order, main, half)) {
        println(
            "\"$form\" typed in an English sentence${if (form == "i") ", small" else ", with a capital too"}: ${small.typed} | while the rule stood on English ${small.onEnglishByRule} | " +
                "with a recorded reading ${small.withReading}, of them read as not the pack's language ${small.notPackToday}",
        )
    }
}
