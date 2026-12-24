// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import helium314.keyboard.latin.common.Constants.Separators
import helium314.keyboard.latin.common.Constants.Subtype.ExtraValue
import helium314.keyboard.latin.common.LocaleUtils
import helium314.keyboard.latin.dictionary.getDictionaryLocales
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.SettingsSubtype
import helium314.keyboard.latin.settings.SettingsSubtype.Companion.toSettingsSubtype
import helium314.keyboard.latin.utils.ScriptUtils.script
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.prefs
import java.util.Locale

/**
 * The languages asked for at first start (draft of design 7.24). A fresh install takes the
 * phone's languages, one keyboard each, and adds no language to another: a phone in English
 * starts without Turkish, a phone in Turkish without English. Here the ticks of one page become
 * one keyboard with the Turkish letters and the other languages added to it, which is what
 * "multilingual typing" in the settings does for someone who finds it.
 */
object FirstLanguages {
    /** Set once the page was answered, so that it shows once. */
    const val PREF_ASKED = "eklemeli_first_languages_asked"

    private val turkish: Locale = Locale.forLanguageTag("tr")

    /**
     * What the page lists: the languages with a word list and a keyboard of their own in the app.
     * Turkish first, then the languages of the [phone] in its order, then the others by their tag.
     */
    fun offered(context: Context, phone: List<Locale>): List<Locale> {
        val available = getDictionaryLocales(context).filter { SubtypeSettings.getResourceSubtypesForLocale(it).isNotEmpty() }
        val first = listOf(turkish).filter { it in available } + phone.mapNotNull { match(it, available) }
        return (first + available.sortedBy { it.toLanguageTag() }).distinct()
    }

    /** Ticked when the page opens: Turkish and the languages of the [phone], as far as [offered] has them. */
    fun tickedAtStart(offered: List<Locale>, phone: List<Locale>): List<Locale> =
        (listOf(turkish).filter { it in offered } + phone.mapNotNull { match(it, offered) }).distinct()

    /**
     * The keyboards for the [ticked] languages, in their order: the first language with Latin
     * letters (Turkish, where it is ticked, is first on the page) has the keyboard and the other
     * Latin ones are added to it; a language with other letters gets a keyboard of its own.
     */
    fun keyboards(ticked: List<Locale>): List<SettingsSubtype> {
        val ordered = ticked.sortedBy { if (it == turkish) 0 else 1 }
        val main = ordered.firstOrNull { it.script() == turkish.script() }
        return ordered.mapNotNull { locale ->
            if (main != null && locale != main && locale.script() == main.script()) return@mapNotNull null
            val keyboard = SubtypeSettings.getResourceSubtypesForLocale(locale).firstOrNull()?.toSettingsSubtype() ?: return@mapNotNull null
            val added = if (locale == main) ordered.filter { it != main && it.script() == main.script() } else emptyList()
            if (added.isEmpty()) keyboard
            else keyboard.with(ExtraValue.SECONDARY_LOCALES, added.joinToString(Separators.KV) { it.toLanguageTag() })
        }
    }

    /** Makes the keyboards of [ticked] the enabled ones, the first of them selected. Nothing is saved for no tick. */
    fun save(context: Context, ticked: List<Locale>) {
        val keyboards = keyboards(ticked)
        if (keyboards.isEmpty()) return
        val prefs = context.prefs()
        val additional = SubtypeSettings.createSettingsSubtypes(prefs.getString(Settings.PREF_ADDITIONAL_SUBTYPES, Defaults.PREF_ADDITIONAL_SUBTYPES)!!) +
            keyboards.filterNot { it.isSameAsDefault() }
        prefs.edit {
            putString(Settings.PREF_ADDITIONAL_SUBTYPES, SubtypeSettings.createPrefSubtypes(additional))
            putString(Settings.PREF_ENABLED_SUBTYPES, SubtypeSettings.createPrefSubtypes(keyboards))
            putString(Settings.PREF_SELECTED_SUBTYPE, keyboards[0].toPref())
            putBoolean(PREF_ASKED, true)
        }
        SubtypeSettings.reloadEnabledSubtypes(context)
    }

    /**
     * True where the page was never answered and nobody chose languages in the settings either.
     * An update of an installed keyboard marks the page as answered ([helium314.keyboard.latin.checkVersionUpgrade]):
     * a keyboard that runs on the phone's languages keeps them.
     */
    fun isOwed(prefs: SharedPreferences): Boolean =
        !prefs.getBoolean(PREF_ASKED, false) && prefs.getString(Settings.PREF_ENABLED_SUBTYPES, Defaults.PREF_ENABLED_SUBTYPES).isNullOrEmpty()

    /**
     * The language of [among] for a language of the phone. Of two that match equally (the two
     * English lists for a phone in en-SE) the first by its tag, so that every phone gets the same.
     */
    private fun match(locale: Locale, among: Collection<Locale>): Locale? =
        if (locale in among) locale else LocaleUtils.getBestMatch(locale, among.sortedBy { it.toLanguageTag() }) { it }
}
