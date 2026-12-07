package suffixchain.builder

import suffixchain.engine.EngineOptions
import suffixchain.engine.LanguagePack
import suffixchain.engine.PackCompiler
import suffixchain.engine.PackWriter
import java.io.File
import java.util.Locale
import java.util.Random
import kotlin.system.exitProcess

private const val USAGE = """usage: build-pack --freq <file> --out <pack.gz> [--compiled-out <pack>] [--min-count N]
                  [--test-out <tsv> --test-share 0.1 --seed 42]

  --freq        word list, one "word count" per line
  --out         language pack to write, as readable text
  --compiled-out  the same pack in the compact form the keyboard loads
  --min-count   skip words seen fewer times than this (default 3)
  --class-min-lemmas  keep a class chain only if this many lemmas showed it (default 3)
  --test-out    hold back a share of every word's occurrences and write them here
"""

fun main(args: Array<String>) {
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
    val testWriter = testOut?.bufferedWriter(Charsets.UTF_8)
    freq.useLines(Charsets.UTF_8) { lines ->
        for (line in lines) {
            val space = line.lastIndexOf(' ')
            val count = if (space > 0) line.substring(space + 1).trim().toLongOrNull() else null
            if (count == null) continue
            allTokens += count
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
    val entries = words + classChains
    out.outputStream().use { PackWriter.write(segmenter.language, entries.asSequence(), it, stemClasses?.rule, segmenter.plainLetters) }
    val compiledOut = options["compiled-out"]?.let(::File)
    if (compiledOut != null) {
        compiledOut.outputStream().buffered().use {
            PackCompiler.compile(LanguagePack.of(segmenter.language, entries, stemClasses?.rule, segmenter.plainLetters), EngineOptions(), it)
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
    println("pack size:                 ${out.length() / 1024} KiB")
    if (compiledOut != null) println("compiled pack size:        ${compiledOut.length() / 1024} KiB")
}

private fun parseOptions(args: Array<String>): Map<String, String>? {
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
    private val cache = HashMap<String, Segmentation?>()
    override fun segment(word: String): Segmentation? =
        if (word in cache) cache[word] else delegate.segment(word).also { cache[word] = it }
}
