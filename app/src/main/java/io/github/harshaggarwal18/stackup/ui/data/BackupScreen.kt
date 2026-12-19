package io.github.harshaggarwal18.stackup.ui.data

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.harshaggarwal18.stackup.BuildConfig
import io.github.harshaggarwal18.stackup.data.backup.BackupContent
import io.github.harshaggarwal18.stackup.data.backup.BackupException
import io.github.harshaggarwal18.stackup.data.backup.BackupManager
import io.github.harshaggarwal18.stackup.data.backup.DriveBackup
import io.github.harshaggarwal18.stackup.data.prefs.Settings
import io.github.harshaggarwal18.stackup.ui.common.Fmt
import io.github.harshaggarwal18.stackup.ui.common.SectionLabel
import io.github.harshaggarwal18.stackup.ui.common.TopBar
import io.github.harshaggarwal18.stackup.ui.common.appContainer
import io.github.harshaggarwal18.stackup.ui.components.ButtonKind
import io.github.harshaggarwal18.stackup.ui.components.Muted
import io.github.harshaggarwal18.stackup.ui.components.StackButton
import io.github.harshaggarwal18.stackup.ui.components.StackCard
import io.github.harshaggarwal18.stackup.ui.components.SwitchRow
import io.github.harshaggarwal18.stackup.ui.theme.StackUpTheme
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@Composable
fun BackupScreen(settings: Settings, onChange: ((Settings) -> Settings) -> Unit, onBack: () -> Unit) {
    val container = appContainer()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val c = StackUpTheme.colors
    var includePhotos by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<BackupContent?>(null) }
    var driveFiles by remember { mutableStateOf<List<DriveBackup.RemoteFile>?>(null) }
    var afterAuth by remember { mutableStateOf<((String) -> Unit)?>(null) }
    val lastDrive by container.settings.lastDriveBackup.collectAsStateWithLifecycle(0L)
    val autoStatus by container.driveStatus.collectAsStateWithLifecycle()
    val today = LocalDate.now().toString()

    fun run(label: String, block: suspend () -> String?) {
        busy = true; status = label
        scope.launch {
            status = try { block() } catch (e: BackupException) { e.message } catch (e: Exception) { "Something went wrong: ${e.message}" }
            busy = false
        }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        run("Saving backup…") {
            context.contentResolver.openOutputStream(uri, "wt")!!.use { container.backups.write(it, includePhotos, BuildConfig.VERSION_NAME, System.currentTimeMillis()) }
            if (includePhotos) "Backup saved, with photos. Keep this file private." else "Backup saved."
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        run("Checking the file…") {
            pending = context.contentResolver.openInputStream(uri)!!.use { container.backups.read(it) }
            null
        }
    }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
        uri ?: return@rememberLauncherForActivityResult
        run("Exporting…") { context.contentResolver.openOutputStream(uri, "wt")!!.use { container.csv.write(it) }; "CSV files saved." }
    }
    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        when (val a = container.drive.resultFrom(r.data)) {
            is DriveBackup.Auth.Token -> afterAuth?.invoke(a.token)
            is DriveBackup.Auth.Failed -> status = a.reason
            is DriveBackup.Auth.NeedsUser -> status = "Google sign-in was not finished."
        }
        afterAuth = null
    }
    fun withDrive(then: (String) -> Unit) {
        busy = true; status = "Connecting to Google…"
        scope.launch {
            when (val a = container.drive.authorize()) {
                is DriveBackup.Auth.Token -> { busy = false; then(a.token) }
                is DriveBackup.Auth.NeedsUser -> { busy = false; afterAuth = then; consent.launch(IntentSenderRequest.Builder(a.intent).build()) }
                is DriveBackup.Auth.Failed -> { busy = false; status = a.reason }
            }
        }
    }

    Column(Modifier.fillMaxSize().background(c.bg)) {
        TopBar("Backup & export", onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            status?.let { StackCard(Modifier.fillMaxWidth(), color = c.goldL) { Text(it, Modifier.padding(14.dp), style = StackUpTheme.type.bodyStrong, color = c.onBright) } }
            SectionLabel("Backup file")
            StackCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    Muted("Everything (workouts, routines, notes, custom exercises, body entries, steps) in one file you keep: on your phone, a USB stick or any cloud you choose.", Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
                    SwitchRow("Include progress photos", includePhotos, { includePhotos = it }, "The file then contains your private photos. Only share or upload it somewhere you trust.")
                    StackButton("Save backup file", { save.launch("stackup-backup-$today.zip") }, Modifier.fillMaxWidth().padding(14.dp), kind = ButtonKind.Primary, enabled = !busy)
                    StackButton("Restore from a file", { open.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }, Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 14.dp), enabled = !busy)
                }
            }
            SectionLabel("Spreadsheet export")
            StackCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Muted("A zip of CSV files (every set, body entries, steps) for Excel, Google Sheets or another app. Weights in kg, distances in metres. To move to a new phone, use a backup file instead.")
                    StackButton("Export CSV", { csv.launch("stackup-csv-$today.zip") }, Modifier.fillMaxWidth(), enabled = !busy)
                }
            }
            SectionLabel("Google Drive (optional)")
            StackCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(vertical = 6.dp)) {
                    Muted("Signs in with your Google account and keeps the newest 5 backups in a hidden StackUp folder in your own Drive. StackUp can see only its own backups there. Free, no StackUp account or server. Photos are not included.", Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
                    if (lastDrive > 0) Muted("Last Drive backup: " + Fmt.day(Instant.ofEpochMilli(lastDrive).atZone(ZoneId.systemDefault()).toLocalDate().toString()) + " " + Fmt.clock(lastDrive, ZoneId.systemDefault().id), Modifier.padding(horizontal = 14.dp))
                    autoStatus?.let { Muted(it, Modifier.padding(horizontal = 14.dp)) }
                    StackButton("Back up to Drive now", {
                        withDrive { token -> run("Uploading to Google Drive…") { container.uploadToDrive(includePhotos = false, token = token) } }
                    }, Modifier.fillMaxWidth().padding(14.dp), kind = ButtonKind.Primary, enabled = !busy)
                    StackButton("Restore from Drive", {
                        withDrive { token -> run("Looking for backups…") { driveFiles = container.drive.list(token).filter { it.name.startsWith(DriveBackup.PREFIX) }; afterAuth = null; if (driveFiles.isNullOrEmpty()) "No StackUp backups in this Google account yet." else null } }
                    }, Modifier.fillMaxWidth().padding(horizontal = 14.dp), enabled = !busy)
                    SwitchRow("Back up after each workout", settings.driveAutoBackup, { v -> onChange { it.copy(driveAutoBackup = v) } }, "Uses the internet only for this upload, when a workout is finished.")
                }
            }
        }
    }

    driveFiles?.takeIf { it.isNotEmpty() }?.let { files ->
        AlertDialog(
            onDismissRequest = { driveFiles = null },
            containerColor = c.surface,
            title = { Text("Pick a Drive backup", style = StackUpTheme.type.h2, color = c.ink) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    files.forEach { f ->
                        StackButton(f.name.removePrefix(DriveBackup.PREFIX).removeSuffix(".zip").replace('T', ' '), {
                            driveFiles = null
                            withDrive { token ->
                                run("Downloading…") {
                                    val tmp = File(context.cacheDir, "drive-download.zip")
                                    try {
                                        container.drive.download(token, f.id, tmp)
                                        pending = tmp.inputStream().use { container.backups.read(it) }
                                    } finally { tmp.delete() }
                                    null
                                }
                            }
                        }, Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = { StackButton("Cancel", { driveFiles = null }, kind = ButtonKind.Quiet) },
        )
    }

    pending?.let { content -> RestoreDialog(content, onDismiss = { pending = null }) { mode ->
        pending = null
        run("Restoring…") {
            val r = container.backups.restore(content, mode)
            "Restored ${r.inserted["session"] ?: 0} workouts, ${r.inserted["routine"] ?: 0} routines and ${r.inserted["measurement"] ?: 0} body entries." +
                if (r.skipped > 0) " ${r.skipped} items were already here or could not be linked and were skipped." else ""
        }
    } }
}

@Composable
private fun RestoreDialog(content: BackupContent, onDismiss: () -> Unit, onRestore: (BackupManager.Mode) -> Unit) {
    val c = StackUpTheme.colors
    var confirmReplace by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        title = { Text(if (confirmReplace) "Replace everything?" else "Restore this backup?", style = StackUpTheme.type.h2, color = c.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (confirmReplace) {
                    Text("All workouts, routines, body entries and photos on this phone are deleted and replaced by the backup. This cannot be undone.", style = StackUpTheme.type.body, color = c.ink)
                } else {
                    val made = if (content.createdAt > 0) Fmt.day(Instant.ofEpochMilli(content.createdAt).atZone(ZoneId.systemDefault()).toLocalDate().toString()) else "unknown date"
                    Text("Made on $made by StackUp ${content.appVersion}.", style = StackUpTheme.type.body, color = c.ink)
                    Muted("${content.count("session")} workouts · ${content.count("routine")} routines · ${content.count("measurement")} body entries · ${content.count("exercise")} custom exercises · ${content.photos.size} photos")
                    Muted("Add: keeps what is on this phone and adds anything new from the backup.\nReplace: makes this phone exactly like the backup.")
                }
            }
        },
        confirmButton = {
            if (confirmReplace) StackButton("Replace", { onRestore(BackupManager.Mode.REPLACE) }, kind = ButtonKind.Coral)
            else StackButton("Add", { onRestore(BackupManager.Mode.MERGE) }, kind = ButtonKind.Primary)
        },
        dismissButton = {
            if (confirmReplace) StackButton("Back", { confirmReplace = false }, kind = ButtonKind.Quiet)
            else StackButton("Replace…", { confirmReplace = true }, kind = ButtonKind.Quiet)
        },
    )
}
