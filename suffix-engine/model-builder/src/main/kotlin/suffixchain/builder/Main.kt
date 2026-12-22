package suffixchain.builder

import suffixchain.engine.EngineOptions
import suffixchain.engine.LanguagePack
import suffixchain.engine.Names
import suffixchain.engine.PackCompiler
import suffixchain.engine.PackWriter
import java.io.File
import java.util.Locale
import java.util.Random
import kotlin.system.exitProcess

private const val USAGE = """usage: build-pack --freq <file> --out <pack.gz> [--compiled-out <pack>] [--min-count N]
                  [--test-out <tsv> --test-share 0.1 --seed 42]
                  [--name-min-count N] [--struck-names <file>] [--marked-names <file>] [--names-out <tsv>]

  --freq        word list, one "word count" per line
  --out         language pack to write, as readable text
  --compiled-out  the same pack in the compact form the keyboard loads
  --min-count   skip words seen fewer times than this (default 3)
  --class-min-lemmas  keep a class chain only if this many lemmas showed it (default 3)
  --test-out    hold back a share of every word's occurrences and write them here
  --name-min-count  a name is listed if it is written at least this often (default 50)
  --struck-names    names left out whatever their count: one name's letters a line, # starts a comment
  --marked-names    names that look built from another name and are not: the mark follows them; same form
  --names-out   every word read as a name and written min-count times or more, most frequent first:
                letters, spelling, count, plain|double, and 1 (listed), 0 or "struck"
"""

fun main(args: Array<String>) {
    // The tables of word pairs have commands of their own (design 7.21).
    when (args.firstOrNull()) {
        "next-count" -> return NextWordsTool.countCommand(args.drop(1))
        "next-pack" -> return NextWordsTool.packCommand(args.drop(1))
    }
    val options = parseOptions(args) ?: run { System.err.print(USAGE); exitProcess(2) }
    val freq = File(options["freq"] ?: run { System.err.print(USAGE); exitProcess(2) })
    val out = File(options["out"] ?: run { System.err.print(USAGE); exitProcess(2) })
    val minCount = (options["min-count"] ?: "3").toLong()
    val testOut = options["test-out"]?.let(::File)
    val testShare = if (testOut == null) 0.0 else (options["test-share"] ?: "0.1").toDouble()
    val rng = Random((options["seed"] ?: "42").toLong())

    System.err.println("Loading Zemberek ...")
    val segmenter = CachingSegmenter(ZemberekSegmenter())
    val locale = Locale.forLanguageTag(segmenter.language)

    var allTokens = 0L
    var rareTokens = 0L
    var unknownTokens = 0L
    var testTokens = 0L
    val train = ArrayList<Pair<String, Long>>()
    // For the names: every word in small letters, its count summed over the lines that differ only by capitals.
    val sums = HashMap<String, Long>()
    val testWriter = testOut?.bufferedWriter(Charsets.UTF_8)
    freq.useLines(Charsets.UTF_8) { lines ->
        for (line in lines) {
            val space = line.lastIndexOf(' ')
            val count = if (space > 0) line.substring(space + 1).trim().toLongOrNull() else null
            if (count == null) continue
            allTokens += count
            if (segmenter.nameMark != null) {
                val letters = line.substring(0, space).lowercase(locale)
                if (letters.isNotEmpty() && letters.all(Char::isLetter)) sums.merge(letters, count, Long::plus)
            }
            if (count < minCount) { rareTokens += count; continue }
            val word = line.substring(0, space).lowercase(locale)
            if (word.isEmpty() || !word.all(Char::isLetter) || segmenter.segment(word) == null) {
                unknownTokens += count
                continue
            }
            val (trainCount, testCount) = CountSplit.split(count, testShare, rng)
            if (trainCount > 0) train.add(word to trainCount)
            if (testCount > 0) {
                testWriter!!.write("$word\t$testCount\n")
                testTokens += testCount
            }
        }
    }
    testWriter?.close()

    val words = PackBuilder.build(train.asSequence(), segmenter, minCount = 1)
    val stemClasses = segmenter.stemClasses
    val classChains = stemClasses?.let { ClassChains.build(words, it, minLemmas = (options["class-min-lemmas"] ?: "3").toInt()) } ?: emptyList()
    // The names, and the chains they carry: the noun chains again, under marks of their own.
    val nameMark = segmenter.nameMark
    val nameMinCount = (options["name-min-count"] ?: "50").toLong()
    val struck = options["struck-names"]?.let { file -> File(file).useLines(Charsets.UTF_8) { NameList.readStruck(it) } } ?: emptySet()
    val candidates = if (nameMark == null) emptyList() else NameList.candidates(sums.filterValues { it >= minCount }, segmenter)
    val withMark = options["marked-names"]?.let { file -> File(file).useLines(Charsets.UTF_8) { NameList.readStruck(it) } } ?: emptySet()
    val nameList = NameList.listed(candidates, nameMinCount, struck, withMark)
    val names = if (nameMark == null) Names.NONE else Names(nameMark, nameList)
    val nameChains = if (nameMark == null || stemClasses == null) {
        emptyList()
    } else {
        ClassChains.buildForNames(words, stemClasses, nameMark, segmenter::chainKind, minLemmas = (options["class-min-lemmas"] ?: "3").toInt())
    }
    options["names-out"]?.let { file ->
        File(file).bufferedWriter(Charsets.UTF_8).use { writer -> NameList.table(candidates, nameMinCount, struck).forEach { writer.write(it); writer.write("\n") } }
    }
    val entries = words + classChains + nameChains
    out.outputStream().use { PackWriter.write(segmenter.language, entries.asSequence(), it, stemClasses?.rule, segmenter.plainLetters, names) }
    val compiledOut = options["compiled-out"]?.let(::File)
    if (compiledOut != null) {
        compiledOut.outputStream().buffered().use {
            PackCompiler.compile(LanguagePack.of(segmenter.language, entries, stemClasses?.rule, segmenter.plainLetters, names), EngineOptions(), it)
        }
    }

    fun share(part: Long) = "%.1f%%".format(Locale.ROOT, 100.0 * part / allTokens)
    println("tokens in list:            $allTokens")
    println("  below min-count $minCount:       $rareTokens (${share(rareTokens)})")
    println("  not analysed as Turkish: $unknownTokens (${share(unknownTokens)})")
    println("  held back for testing:   $testTokens (${share(testTokens)})")
    println("pack entries:              ${words.size}")
    println("lemmas:                    ${words.map { it.lemma }.toSet().size}")
    println("class chains:              ${classChains.size} in ${classChains.map { it.lemma }.toSet().size} classes")
    if (nameMark != null) {
        println("names:                     ${nameList.count { !it.onlyTypedMark }} plain (written $nameMinCount times or more), ${nameList.count { it.onlyTypedMark }} double, ${candidates.count { it.letters in struck }} struck")
        println("name chains:               ${nameChains.size} in ${nameChains.map { it.lemma }.toSet().size} sets")
    }
    println("pack size:                 ${out.length() / 1024} KiB")
    if (compiledOut != null) println("compiled pack size:        ${compiledOut.length() / 1024} KiB")
}

internal fun parseOptions(args: Array<String>): Map<String, String>? {
    if (args.size % 2 != 0) return null
    val options = HashMap<String, String>()
    for (i in args.indices step 2) {
        if (!args[i].startsWith("--")) return null
        options[args[i].removePrefix("--")] = args[i + 1]
    }
    return options
}

/** The word list is segmented once to decide what is Turkish and once to build the pack. */
private class CachingSegmenter(private val delegate: Segmenter) : Segmenter {
    override val language = delegate.language
    override val stemClasses get() = delegate.stemClasses
    override val plainLetters get() = delegate.plainLetters
    override val nameMark get() = delegate.nameMark
    override fun nameOf(word: String) = delegate.nameOf(word)
    override fun chainKind(suffixIds: List<String>) = delegate.chainKind(suffixIds)
    private val cache = HashMap<String, Segmentation?>()
    override fun segment(word: String): Segmentation? =
        if (word in cache) cache[word] else delegate.segment(word).also { cache[word] = it }
}
