package suffixchain.cli

import kotlinx.serialization.json.JsonPrimitive
import suffixchain.engine.MarkedTwins
import suffixchain.engine.NextWords
import suffixchain.engine.PersonalEngine
import suffixchain.engine.Sentences
import suffixchain.engine.SuffixEngine
import suffixchain.engine.TwinOrder
import java.io.File
import java.nio.ByteBuffer
import java.util.Locale
import java.util.zip.GZIPInputStream

internal const val TWINS_USAGE =
    "twins <pack> --dicts <folder> --tables <folder> (--text <file> --as sv|other [--skip-words N] [--lines N] [--languages a,b,c] | " +
        "[--case <plain letters>] <recording> [<recording> ...])"

/** The limits of the proof of design 7.34 (those of 7.31 with its first line tightened), per 1,000 words of text where nothing else is said. */
internal object TwinProof {
    const val WRONG = 9.5
    const val CHANGED = 4.0
    const val TODAY_FROM = 95.0
    const val TODAY_TO = 115.0
    const val NO_WORD_TODAY_FROM = 1.0
    const val NO_WORD_TODAY_TO = 1.5
    const val NO_WORD_WRONG = 0.3

    /** The cases of the letters named with `--case`: how many there must be, and for how many the rule's twin must be what stood there in the end. */
    const val NAMED_CASES = 5
    const val NAMED_ENDED = 4
    const val OTHER_CHANGED = 0.05
    const val OTHER_ON_BAR = 1.0
    const val OFFERS = 100.0
    const val RECORDED_CHANGED = 2
}

/**
 * The report of design 7.31 and 7.34. With `--text`: public text, one sentence or several a line, plain
 * or gzipped; `--as sv` types every word with a plain `a` and takes the sentence as read as
 * Swedish, `--as other` types the text as it is and takes it as not read as Swedish.
 * `--skip-words`: the words at the start that the table of word pairs was counted on, passed
 * over line by line as the tool that counted them read them; `--lines`: stop after so many
 * lines. Without `--text`: recordings, oldest first. `--languages`: the keyboard's languages for
 * a text (the pack's, English and Swedish by default); recordings name their own. `--case`,
 * with recordings: plain letters whose cases of 7.34 get a line of their own; the letters come
 * from the command line, the report prints counts.
 *
 * The order list of 7.34 is read from `sv.order` beside the Swedish table; a folder without it
 * is asked with an empty list, and the head line says so.
 */
internal fun twinReport(args: List<String>) {
    val plain = ArrayList<String>()
    var dicts: File? = null
    var tables: File? = null
    var text: File? = null
    var mode: String? = null
    var skipWords = 0L
    var lines = Long.MAX_VALUE
    var languages: List<String>? = null
    var case: String? = null
    var at = 0
    fun value(option: String): String = args.getOrNull(++at) ?: throw IllegalArgumentException("$option needs a value\nusage: $TWINS_USAGE")
    fun number(option: String): Long = value(option).toLongOrNull()?.takeIf { it >= 0 } ?: throw IllegalArgumentException("$option takes a whole number\nusage: $TWINS_USAGE")
    while (at < args.size) {
        when (val arg = args[at]) {
            "--dicts" -> dicts = File(value(arg))
            "--tables" -> tables = File(value(arg))
            "--text" -> text = File(value(arg))
            "--as" -> mode = value(arg).takeIf { it == "sv" || it == "other" } ?: throw IllegalArgumentException("--as takes sv or other\nusage: $TWINS_USAGE")
            "--skip-words" -> skipWords = number(arg)
            "--lines" -> lines = number(arg)
            "--languages" -> languages = value(arg).split(',').filter { it.isNotEmpty() }
            "--case" -> case = value(arg).lowercase(TwinBench.SWEDISH)
            else -> if (arg.startsWith("--")) throw IllegalArgumentException("unknown option $arg\nusage: $TWINS_USAGE") else plain.add(arg)
        }
        at++
    }
    if (plain.isEmpty() || dicts == null || tables == null || (text == null) != (mode == null) || (text == null && plain.size < 2) || (text != null && case != null)) {
        throw IllegalArgumentException("usage: $TWINS_USAGE")
    }
    val pack = Eval.openPack(File(plain[0]))
    val engine = SuffixEngine(pack)
    val personal = PersonalEngine(engine)
    val packLanguage = Locale.forLanguageTag(pack.language).language
    val tableFile = File(tables, "${MarkedTwins.LANGUAGE}.next")
    if (!tableFile.isFile) throw IllegalArgumentException("no Swedish table of word pairs in ${tables.path}")
    val table = NextWords.open(ByteBuffer.wrap(tableFile.readBytes()))
    val orderFile = File(tables, "${MarkedTwins.LANGUAGE}.order")
    val twinOrder = if (orderFile.isFile) orderFile.useLines(Charsets.UTF_8) { TwinOrder.read(it) } else null

    val words = ArrayList<WrittenWord>()
    val tags = LinkedHashSet<String>()
    tags.add(pack.language)
    var stays = 0
    var keyboards = 0
    var keyboardsWithMarked = 0
    if (text == null) {
        plain.drop(1).forEachIndexed { index, name ->
            val sessions = try {
                File(name).useLines(Charsets.UTF_8) { RecordingFile.read(it) }
            } catch (e: RecordingFormatException) {
                throw IllegalArgumentException("recording ${index + 1} is not a recording of the keyboard: ${e.message}")
            }
            tags.addAll(ReplayArgs.otherLanguages(sessions, pack.language))
            words += LanguageWords.of(sessions, stays, withTaps = true)
            stays += sessions.size
            for (line in sessions.flatMap { it.lines }) {
                if (line.kind != "keyboard" || !line.has("keys")) continue
                keyboards++
                val codes = line.list("keys").mapNotNull { (it["c"] as? JsonPrimitive)?.content?.toIntOrNull() }
                if (codes.any { code -> code > 0 && Character.toChars(code).let { it.size == 1 && it[0].lowercaseChar() in MarkedTwins.MARKED } }) keyboardsWithMarked++
            }
        }
    } else {
        tags.addAll(languages ?: listOf("en-US"))
    }
    tags.add(MarkedTwins.LANGUAGE)
    val lists = LinkedHashMap<String, Map<String, Int>>()
    for (tag in tags) {
        val dictionary = ReplayArgs.dictionary(dicts, tag)
        if (dictionary == null) println("no word list for the language $tag in the folder of dictionaries")
        dictionary?.let { lists[Locale.forLanguageTag(tag).language] = DictWords.readCounted(it.readBytes()) }
    }
    val swedish = lists[MarkedTwins.LANGUAGE] ?: throw IllegalArgumentException("no Swedish word list in ${dicts.path}")
    val order = tags.map { Locale.forLanguageTag(it).language }.distinct()
    val top = engine.commonWords(1).firstOrNull()?.let(engine::wordCount) ?: 0L
    val ownList = lists[packLanguage] ?: emptyMap()
    val packKnows = { word: String -> personal.knows(word) || LanguageReport.spellings(word, packLanguage).any { it in ownList } }
    val asked = HashMap<String, Map<String, Int>>()
    val counts = { word: String ->
        if (asked.size > 2_000_000) asked.clear()
        asked.getOrPut(word) { LanguageReport.counts(word, lists, packLanguage, engine::wordCount, top, packKnows) }
    }
    val bench = TwinBench(swedish, table, counts, order.filter { it != MarkedTwins.LANGUAGE }, order = twinOrder ?: TwinOrder.NONE)
    println(
        "Swedish å and ä from a plain a (design 7.31 and 7.34); languages ${order.joinToString(" ")}; the Swedish list ${swedish.size} words, " +
            "the table ${table.pairCount} pairs and ${table.keptCount} kept pairs, " +
            (if (twinOrder != null) "the order list ${twinOrder.size} plain spellings" else "no order list beside the table: asked with an empty one"),
    )

    if (text == null) {
        val lines = words.filterNot { it.tapped }
        val truth = LanguageReport.hindsight(lines, counts, order)
        val rows = TwinReport.recordings(words, truth, bench, case)
        println(
            "recordings: stays $stays | word lines ${lines.size}, words finished by a tap ${words.size - lines.size} | keyboards drawn $keyboards, " +
                "with a key for å or ä $keyboardsWithMarked (every keyboard is taken to lack both)",
        )
        println(
            "proof 4: kept words of sentences that hindsight takes as Turkish or English ${rows.keptOther} | the rule would write another word for ${rows.changedOther} " +
                "(at most ${TwinProof.RECORDED_CHANGED}): ${TwinReport.met(rows.changedOther <= TwinProof.RECORDED_CHANGED)}",
        )
        println(
            "Swedish sentences by hindsight: kept words ${rows.swedishWords} | the rule of 7.31 would write a twin for ${rows.written} | of them the twin is what stood there " +
                "in the end, typed or tapped ${rows.endedWithTwin} | a kept word stood there as another word ${rows.keptPlainChanged}",
        )
        fun counted(cases: TwinReport.Cases) =
            "${cases.found} | the rule writes another twin for ${cases.changed} | of them that twin is what stood there in the end ${cases.ended}, " +
                "a kept word would be changed ${cases.kept}, the cursor was put into the word later ${cases.cursor}, taken back and ended as something else ${cases.other}"
        println(
            "proof 4, the cases (the phone's corrector wrote a twin of letters that are a word nowhere and have two or more): ${counted(rows.cases)} | " +
                "not more kept words changed than words made what stood there in the end: ${TwinReport.met(rows.cases.kept <= rows.cases.ended)}",
        )
        rows.named?.let { named ->
            val holds = named.found >= TwinProof.NAMED_CASES && named.firstInOrder == named.found && named.ended >= TwinProof.NAMED_ENDED
            println(
                "proof 4, the cases of the letters named with --case: ${counted(named)} | the rule writes the spelling that is first in the order list for " +
                    "${named.firstInOrder} (at least ${TwinProof.NAMED_CASES} cases, that spelling for every one, at least ${TwinProof.NAMED_ENDED} what stood there in the end): " +
                    TwinReport.met(holds),
            )
        }
        return
    }

    val stream = text.inputStream().buffered(1 shl 16).let { if (text.name.endsWith(".gz")) GZIPInputStream(it, 1 shl 16) else it }
    stream.bufferedReader(Charsets.UTF_8).useLines { all ->
        var skipped = 0L
        var read = 0L
        val sentences = sequence {
            for (line in all) {
                val found = Sentences.of(line)
                // as the tool that counted the table: it stopped after the line with which the words were read
                if (skipped < skipWords) {
                    skipped += found.sumOf { it.size }
                    continue
                }
                if (read >= lines) break
                read++
                yieldAll(found)
            }
        }
        if (mode == "sv") printSwedish(TwinReport.swedish(sentences, bench), text.name, skipped) else printOther(TwinReport.other(sentences, bench), text.name)
    }
}

private fun printSwedish(rows: TwinReport.SwedishRows, name: String, skipped: Long) {
    fun per(count: Long) = TwinReport.perThousand(count, rows.words)
    fun share(count: Long) = 1000.0 * count / rows.words.coerceAtLeast(1)
    println("$name typed with a plain a, the sentence read as Swedish: ${rows.words} words behind the first $skipped; per 1,000 words of text")
    println("words with a choice to make ${per(rows.choices)} | of them plain letters that are a word nowhere, left to the keyboard's corrector ${per(rows.toCorrector)}")
    println("today (a marked word whose plain spelling is a list word stays plain): ${per(rows.today)}")
    println(
        "the rule: marked word left plain ${per(rows.missed)} | right plain word changed ${per(rows.changed)} | wrong one of several marked ${per(rows.wrongTwin)} | " +
            "together ${per(rows.wrong)} | a plain word the list lacks changed ${per(rows.unlistedChanged)}",
    )
    println("the reading taken as not Swedish (behind a clearly Swedish word alone): written right ${per(rows.narrowRight)} | written wrong ${per(rows.narrowWrong)}")
    println(
        "the bar: an offer (a twin shown, not written) at a complete word ${per(rows.offersAtWord)} per 1,000 words | at a key " +
            "${TwinReport.perThousand(rows.offersAtKey, rows.keys)} per 1,000 keys (${rows.keys} keys)",
    )
    println(
        "proof 1: wrong ${per(rows.wrong)} (at most ${TwinProof.WRONG}): ${TwinReport.met(share(rows.wrong) <= TwinProof.WRONG)} | right plain words changed ${per(rows.changed)} " +
            "(at most ${TwinProof.CHANGED}): ${TwinReport.met(share(rows.changed) <= TwinProof.CHANGED)} | today ${per(rows.today)} (${TwinProof.TODAY_FROM} to ${TwinProof.TODAY_TO}): " +
            TwinReport.met(share(rows.today) in TwinProof.TODAY_FROM..TwinProof.TODAY_TO),
    )
    println(
        "proof 2: letters that are a word nowhere with two or more twins, the corrector modelled as the higher count: how often ${per(rows.noWord)} | " +
            "wrong under the model of today ${per(rows.noWordToday)} (${TwinProof.NO_WORD_TODAY_FROM} to ${TwinProof.NO_WORD_TODAY_TO}): " +
            "${TwinReport.met(share(rows.noWordToday) in TwinProof.NO_WORD_TODAY_FROM..TwinProof.NO_WORD_TODAY_TO)} | wrong under the rule ${per(rows.noWordWrong)} " +
            "(at most ${TwinProof.NO_WORD_WRONG}): ${TwinReport.met(share(rows.noWordWrong) <= TwinProof.NO_WORD_WRONG)}",
    )
    println("proof 5, Swedish text: an offer at a complete word ${per(rows.offersAtWord)} (at most ${TwinProof.OFFERS}): ${TwinReport.met(share(rows.offersAtWord) <= TwinProof.OFFERS)}")
    println("the 50 most common plain spellings with a choice: per 1,000 words of text how often | wrong today | wrong under the rule")
    for ((spelling, counted) in rows.spellings.entries.sortedByDescending { it.value[0] }.take(50)) {
        println("  $spelling | ${per(counted[0])} | ${per(counted[1])} | ${per(counted[2])}")
    }
    fun fine(count: Long) = String.format(Locale.ROOT, "%.4f", share(count))
    println("letters that are a word nowhere, the 25 with the most wrong words under the rule: per 1,000 words of text how often | wrong under the model of today | wrong under the rule")
    for ((spelling, counted) in rows.noWordSpellings.entries.sortedWith(compareByDescending<Map.Entry<String, LongArray>> { it.value[2] }.thenBy { it.key }).take(25)) {
        println("  $spelling | ${fine(counted[0])} | ${fine(counted[1])} | ${fine(counted[2])}")
    }
    println(
        "decided right by a pair the table kept beside its 100 a word: ${per(rows.keptDecided.values.sum())} per 1,000 words; the 25 most frequent, as: " +
            "the word before, the typed letters -> what is written | how often",
    )
    for ((example, count) in rows.keptDecided.entries.sortedWith(compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key }).take(25)) {
        // the start of a sentence is the empty word before
        println("  ${if (example.startsWith(" ")) "(a sentence's start)$example" else example} | $count")
    }
}

private fun printOther(rows: TwinReport.OtherRows, name: String) {
    fun share(count: Long) = 1000.0 * count / rows.words.coerceAtLeast(1)
    println("$name typed as written, the sentence not read as Swedish: ${rows.words} words; per 1,000 words of text")
    println(
        "proof 3: words the space would write as a twin ${String.format(Locale.ROOT, "%.4f", share(rows.changed))} (${rows.changed} words; at most ${TwinProof.OTHER_CHANGED}): " +
            TwinReport.met(share(rows.changed) <= TwinProof.OTHER_CHANGED),
    )
    println(
        "proof 5: words with a twin on the bar at one of their keys, written or offered ${String.format(Locale.ROOT, "%.4f", share(rows.wordsWithTwinOnBar))} " +
            "(${rows.wordsWithTwinOnBar} words; at most ${TwinProof.OTHER_ON_BAR}): ${TwinReport.met(share(rows.wordsWithTwinOnBar) <= TwinProof.OTHER_ON_BAR)}",
    )
    println("the most changed, as: the word before, the typed word -> what would be written | how often")
    for ((example, count) in rows.examples.entries.sortedByDescending { it.value }.take(15)) println("  $example | $count")
}
