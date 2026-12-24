// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.SubtypeSettings
import java.util.Locale

/**
 * The two pages a keyboard shows once, right after it was switched on and chosen (design 7.25): which languages, and what the bar does, with a box to try it in. [done] is called when
 * the second page is left.
 */
@Composable
fun FirstStartPages(done: () -> Unit) {
    val context = LocalContext.current
    var page by rememberSaveable { mutableIntStateOf(0) }
    Surface {
        if (page == 0) {
            LanguagesPage { ticked ->
                FirstLanguages.save(context, ticked)
                page = 1
            }
        } else {
            HowItWorksPage(done)
        }
    }
}

/** The second page alone, opened from the settings ("How it works"). [onClickBack]: its button and the way back. */
@Composable
fun HowItWorksScreen(onClickBack: () -> Unit) {
    Surface { HowItWorksPage(onClickBack) }
}

@Composable
private fun LanguagesPage(chosen: (List<Locale>) -> Unit) {
    val context = LocalContext.current
    val phone = remember { SubtypeSettings.getSystemLocales() }
    val offered = remember { FirstLanguages.offered(context, phone) }
    var ticked by rememberSaveable { mutableStateOf(FirstLanguages.tickedAtStart(offered, phone).map { it.toLanguageTag() }) }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
        Text(stringResource(R.string.first_languages_title), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.first_languages_hint), style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(8.dp))
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            items(offered, key = { it.toLanguageTag() }) { locale ->
                val tag = locale.toLanguageTag()
                val toggle = { ticked = if (tag in ticked) ticked - tag else ticked + tag }
                Row(Modifier.fillMaxWidth().clickable { toggle() }, verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = tag in ticked, onCheckedChange = { toggle() })
                    Text(ownName(locale), style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        Button(
            // in the page's order, so that the keyboard does not depend on the order of the taps
            onClick = { chosen(offered.filter { it.toLanguageTag() in ticked }) },
            enabled = ticked.isNotEmpty(),
            modifier = Modifier.align(Alignment.End).padding(top = 8.dp),
        ) { Text(stringResource(R.string.first_continue)) }
    }
}

@Composable
private fun HowItWorksPage(done: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Text(stringResource(R.string.first_how_title), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))
        for (line in listOf(R.string.first_how_1, R.string.first_how_2, R.string.first_how_3)) {
            Text(stringResource(line), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 10.dp))
        }
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text(stringResource(R.string.first_try_here)) },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
        )
        Button(onClick = done, modifier = Modifier.align(Alignment.End).padding(top = 12.dp)) {
            Text(stringResource(R.string.first_done))
        }
    }
}

/** A language in its own words, as someone looking for theirs reads it: "Türkçe", "Svenska". */
private fun ownName(locale: Locale): String =
    locale.getDisplayName(locale).replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
