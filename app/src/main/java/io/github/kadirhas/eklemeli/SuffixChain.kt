// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import android.content.Context
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.suggestions.SuggestedWordInfo
import helium314.keyboard.latin.utils.Log
import suffixchain.engine.CompiledPack
import suffixchain.engine.EngineOptions
import suffixchain.engine.Suggestion
import suffixchain.engine.SuffixEngine
import java.io.FileInputStream
import java.nio.channels.FileChannel
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Eklemeli's suffix engine as the keyboard sees it: one language pack, loaded once in the
 * background. Until it is loaded, and whenever it cannot be loaded, every question is
 * answered with "nothing", and the keyboard behaves like HeliBoard.
 */
object SuffixChain {
    /** After a tapped form the space is added automatically if the word ends there this often. */
    const val AUTO_SPACE_END_SHARE = 0.5

    /** Marks a suggestion as coming from the suffix engine. It is never asked for suggestions itself. */
    @JvmField
    val SOURCE: Dictionary = Dictionary.PhonyDictionary("suffix_chain")

    private const val TAG = "SuffixChain"
    private const val ASSET_DIRECTORY = "suffixchain"
    private const val PACK_SUFFIX = ".pack"

    /** More than the bar shows, so that duplicates of HeliBoard's own suggestions can be dropped. */
    private const val CANDIDATES = 6

    private class Loaded(val engine: SuffixEngine, val locale: Locale)

    @Volatile
    private var loaded: Loaded? = null
    private val started = AtomicBoolean(false)

    /** Loads the pack on a background thread. Safe to call any number of times. */
    @JvmStatic
    fun start(context: Context) {
        if (!started.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        Thread({ loadFrom(appContext, ASSET_DIRECTORY) }, "SuffixChainLoader").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
        }.start()
    }

    /** Never throws: a missing or damaged pack only means there are no suffix suggestions. */
    internal fun loadFrom(context: Context, assetDirectory: String) {
        try {
            val name = context.assets.list(assetDirectory)?.firstOrNull { it.endsWith(PACK_SUFFIX) }
            if (name == null) {
                Log.w(TAG, "no language pack in assets/$assetDirectory")
                return
            }
            val startMillis = System.currentTimeMillis()
            // The pack is stored uncompressed in the APK, so it can be mapped without copying.
            val pack = context.assets.openFd("$assetDirectory/$name").use { descriptor ->
                FileInputStream(descriptor.fileDescriptor).channel.use { channel ->
                    CompiledPack.open(channel.map(FileChannel.MapMode.READ_ONLY, descriptor.startOffset, descriptor.length))
                }
            }
            loaded = Loaded(SuffixEngine(pack, EngineOptions(slots = CANDIDATES)), Locale.forLanguageTag(pack.language))
            Log.i(TAG, "loaded $name: ${pack.formCount} forms for '${pack.language}' in ${System.currentTimeMillis() - startMillis} ms")
        } catch (e: Exception) {
            Log.w(TAG, "language pack not loaded, continuing without suffix suggestions", e)
        }
    }

    /** The language of the loaded pack, or null while there is none. */
    @JvmStatic
    val locale: Locale? get() = loaded?.locale

    /** True when the pack is loaded, the setting is on, and the pack's language is being typed. */
    @JvmStatic
    fun isActiveFor(locales: Collection<Locale>, enabledBySetting: Boolean): Boolean {
        val language = loaded?.locale?.language ?: return false
        return enabledBySetting && locales.any { it.language == language }
    }

    /**
     * True when a tap on [info] follows the chain rule (stay open, or end the word with a space).
     * That holds for the engine's own continuations, and for any other suggested word the pack
     * knows, such as HeliBoard's spelling corrections and next-word guesses, unless it comes
     * from another language's dictionary.
     */
    @JvmStatic
    fun handles(info: SuggestedWordInfo, mainLocale: Locale, secondaryLocales: Collection<Locale>, enabledBySetting: Boolean): Boolean {
        if (info.sourceDict === SOURCE) return true
        val current = loaded ?: return false
        if (!isActiveFor(secondaryLocales + mainLocale, enabledBySetting)) return false
        if (info.isKindOf(SuggestedWordInfo.KIND_APP_DEFINED)) return false
        val sourceLanguage = info.sourceDict.mLocale?.language
        if (sourceLanguage != null && sourceLanguage != current.locale.language) return false
        return current.engine.knows(info.word)
    }

    @JvmStatic
    fun suggest(typed: String): List<Suggestion> = loaded?.engine?.suggest(typed) ?: emptyList()

    /** True if [word] is a complete word of the pack's language, in any capitalisation. */
    @JvmStatic
    fun knows(word: String): Boolean = loaded?.engine?.knows(word) ?: false

    /** True when the word usually ends at [form], so the keyboard should add the space itself. */
    @JvmStatic
    fun endsWordAfter(form: String): Boolean {
        val engine = loaded?.engine ?: return false
        return engine.endShare(form) >= AUTO_SPACE_END_SHARE
    }

    /** For tests: use [engine] instead of the pack from the assets, or none at all. */
    @JvmStatic
    fun setEngineForTest(engine: SuffixEngine?, language: String = "tr") {
        started.set(true)
        loaded = engine?.let { Loaded(it, Locale.forLanguageTag(language)) }
    }
}
