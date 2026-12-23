// SPDX-License-Identifier: GPL-3.0-only
package io.github.kadirhas.eklemeli.recording

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.ToolbarMode
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.settings.dialogs.ConfirmationDialog
import helium314.keyboard.settings.preferences.Preference
import helium314.keyboard.settings.preferences.SwitchPreference
import java.io.File
import java.time.LocalDate
import java.util.Locale

/**
 * Hands the shared copy of the recording to the app the owner picks in the share sheet
 * (design 7.12). Named in the manifest of the builds that carry the recorder
 * (`app/src/recorder/AndroidManifest.xml`); it can read the folder `cache/recording` and nothing else.
 */
class RecordingFileProvider : FileProvider()

/** The provider's authority is the app's id followed by this. */
private const val AUTHORITY_END = ".recording"

/** Where the copy for sharing is put: in the cache, so Android may remove it whenever it needs room. */
private fun shareFolder(context: Context) = File(context.cacheDir, "recording")

/**
 * A copy of the recording named `eklemeli-recording-<date>.txt`; an older copy is removed.
 * Null if the copy could not be made, for example with no room left on the phone.
 */
fun shareCopy(context: Context, date: LocalDate = LocalDate.now()): File? =
    Recording.file(context).copyTo(shareFolder(context), date)

/**
 * The share sheet for [copy], a file made by [shareCopy]: a plain text file and nothing else.
 * No address, subject or text is filled in, and no app is chosen.
 */
fun shareIntent(context: Context, copy: File): Intent {
    val uri = FileProvider.getUriForFile(context, context.packageName + AUTHORITY_END, copy)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(null, uri) // the permission to read reaches the chosen app through this
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return Intent.createChooser(send, null).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}

/**
 * The switch "Recording mode". Returns false, and changes nothing, when the mode is to be
 * enabled while there is no bar (toolbar mode "hidden"): without the bar there is no red dot,
 * and nothing is recorded without the dot.
 */
fun switchMode(context: Context, enabled: Boolean): Boolean {
    if (enabled && !hasBar(context)) return false
    Recording.setMode(context, enabled)
    return true
}

private fun hasBar(context: Context) =
    context.prefs().getString(Settings.PREF_TOOLBAR_MODE, Defaults.PREF_TOOLBAR_MODE) != ToolbarMode.HIDDEN.name

/**
 * Removes the recording from the phone: the file, and the copy that Share left in the cache.
 * A running recording ends first: its lines would have no beginning.
 */
fun deleteRecording(context: Context) {
    Recording.stop(StopReason.KEY)
    Recording.file(context).delete()
    shareFolder(context).listFiles()?.forEach { it.delete() }
}

/**
 * The names of the apps on the list (design 7.23) as the phone shows them, the package name
 * where the phone knows none; sorted. The app in which recording starts by itself is not on
 * the list and is not named. On a newer Android the keyboard is not told the names of other
 * apps, so the package names are what usually shows.
 */
fun listedApps(context: Context): List<String> {
    val packages = context.packageManager
    return Recording.memory(context).apps.map { app ->
        try {
            packages.getApplicationLabel(packages.getApplicationInfo(app, 0)).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            app
        }
    }.sortedWith(String.CASE_INSENSITIVE_ORDER)
}

/** Empties the list of apps and redraws the arrow's place. The owner's stop where recording starts by itself, and the recording, stay. */
fun forgetApps(context: Context) = Recording.forgetApps(context)

/** The size as shown on the debug page: whole KB, rounded up, below 1 MB. */
fun sizeText(bytes: Long): String =
    if (bytes < 1024 * 1024) "${(bytes + 1023) / 1024} KB"
    else String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0))

/**
 * The lines of the recording mode on the debug page: the switch, and while the mode is
 * enabled the size of the recording, Share, Delete and "Forget the apps".
 */
@Composable
fun RecordingRows() {
    val context = LocalContext.current
    val prefs = context.prefs()
    var enabled by remember { mutableStateOf(prefs.getBoolean(Recording.PREF_MODE, Defaults.PREF_RECORDING_MODE)) }
    var changes by remember { mutableIntStateOf(0) } // counts deletes, so the size is read again
    var askDelete by remember { mutableStateOf(false) }
    var askForget by remember { mutableStateOf(false) }
    // coming back to this page (from the share sheet, or after recording some more): read the size again
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val onResume = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) changes++ }
        lifecycle.addObserver(onResume)
        onDispose { lifecycle.removeObserver(onResume) }
    }

    SwitchPreference(
        name = stringResource(R.string.recording_mode),
        key = Recording.PREF_MODE,
        default = Defaults.PREF_RECORDING_MODE,
        description = stringResource(if (hasBar(context)) R.string.recording_mode_summary else R.string.recording_needs_bar),
        allowCheckedChange = { wanted -> switchMode(context, wanted).also { changed -> if (changed) enabled = wanted } },
    )
    if (enabled) {
        val size = remember(changes) { Recording.file(context).run { awaitWritten(); size } }
        Preference(
            name = stringResource(R.string.recording_size),
            onClick = { changes++ },
            description = if (size == 0L) stringResource(R.string.recording_empty) else sizeText(size),
        )
        Preference(
            name = stringResource(R.string.recording_share),
            onClick = {
                if (Recording.file(context).run { awaitWritten(); size } > 0) {
                    val copy = shareCopy(context)
                    if (copy == null) Toast.makeText(context, R.string.recording_share_failed, Toast.LENGTH_LONG).show()
                    else {
                        val share = shareIntent(context, copy)
                        context.getActivity()?.startActivity(share) ?: context.startActivity(share.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                } else changes++
            },
            description = stringResource(if (size == 0L) R.string.recording_empty else R.string.recording_share_summary),
        )
        Preference(
            name = stringResource(R.string.recording_delete),
            onClick = { if (Recording.file(context).size > 0) askDelete = true else changes++ },
            description = if (size == 0L) stringResource(R.string.recording_empty) else null,
        )
        if (askDelete) {
            ConfirmationDialog(
                onDismissRequest = { askDelete = false },
                onConfirmed = {
                    deleteRecording(context)
                    changes++
                },
                content = { Text(stringResource(R.string.recording_delete_confirm)) },
                confirmButtonText = stringResource(R.string.recording_delete),
            )
        }
        // the apps in which the ring reminds (design 7.23)
        val apps = remember(changes) { listedApps(context) }
        Preference(
            name = stringResource(R.string.recording_forget),
            onClick = { if (listedApps(context).isNotEmpty()) askForget = true else changes++ },
            description = if (apps.isEmpty()) stringResource(R.string.recording_forget_none) else apps.joinToString(", "),
        )
        if (askForget) {
            ConfirmationDialog(
                onDismissRequest = { askForget = false },
                onConfirmed = {
                    forgetApps(context)
                    changes++
                },
                content = { Text(stringResource(R.string.recording_forget_confirm)) },
                confirmButtonText = stringResource(R.string.recording_forget),
            )
        }
    }
}
