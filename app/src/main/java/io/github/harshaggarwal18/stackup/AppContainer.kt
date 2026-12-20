package io.github.harshaggarwal18.stackup

import android.content.Context
import io.github.harshaggarwal18.stackup.core.SystemTimeSource
import io.github.harshaggarwal18.stackup.core.TimeSource
import io.github.harshaggarwal18.stackup.data.catalog.CatalogSeeder
import io.github.harshaggarwal18.stackup.data.db.StackUpDatabase
import io.github.harshaggarwal18.stackup.data.prefs.SettingsStore
import io.github.harshaggarwal18.stackup.data.repo.ExerciseRepository
import io.github.harshaggarwal18.stackup.data.repo.RoutineRepository
import io.github.harshaggarwal18.stackup.data.repo.WorkoutRepository
import io.github.harshaggarwal18.stackup.data.timer.RestTimerController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Hand-written dependency graph. One instance per process, created in [StackUpApp]. */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val time: TimeSource = SystemTimeSource
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val database: StackUpDatabase by lazy { StackUpDatabase.build(appContext) }
    val settings: SettingsStore by lazy { SettingsStore(appContext) }
    val exercises by lazy { ExerciseRepository(database, time) }
    val routines by lazy { RoutineRepository(database, time) }
    val workouts by lazy { WorkoutRepository(database, time) }
    val restTimer by lazy { RestTimerController(appContext, database.metaDao(), time) }
    val stats by lazy { io.github.harshaggarwal18.stackup.data.repo.StatsRepository(database, time) }
    val body by lazy { io.github.harshaggarwal18.stackup.data.repo.BodyRepository(appContext, database, time) }
    val steps by lazy {
        io.github.harshaggarwal18.stackup.data.health.StepsRepository(io.github.harshaggarwal18.stackup.data.health.HealthConnectSteps(appContext), database, time)
    }
    val plans by lazy { io.github.harshaggarwal18.stackup.data.plan.PlanRepository(appContext, database, exercises, routines) }
    val starters by lazy { io.github.harshaggarwal18.stackup.data.start.StarterRepository(database, routines, plans) }
    val backups by lazy {
        io.github.harshaggarwal18.stackup.data.backup.BackupManager(database, body.photoDir, java.io.File(appContext.cacheDir, "restore"))
    }
    val csv by lazy { io.github.harshaggarwal18.stackup.data.backup.CsvExporter(database) }
    val drive by lazy { io.github.harshaggarwal18.stackup.data.backup.DriveBackup(appContext) }

    private val _driveStatus = MutableStateFlow<String?>(null)
    /** Result of the last automatic Drive backup, shown on the backup screen. */
    val driveStatus: StateFlow<String?> = _driveStatus

    /** Uploads a backup (without photos) after a finished workout, only if the person turned it on and Drive is already connected. */
    fun driveBackupAfterWorkout() {
        scope.launch {
            val on = runCatching { settings.settings.first().driveAutoBackup }.getOrDefault(false)
            if (!on) return@launch
            _driveStatus.value = uploadToDrive(includePhotos = false)
        }
    }

    /** Returns a short status line. */
    suspend fun uploadToDrive(includePhotos: Boolean, token: String? = null): String {
        val t = token ?: when (val a = drive.authorize()) {
            is io.github.harshaggarwal18.stackup.data.backup.DriveBackup.Auth.Token -> a.token
            is io.github.harshaggarwal18.stackup.data.backup.DriveBackup.Auth.NeedsUser -> return "Automatic Drive backup skipped: open Backup and connect Google Drive again."
            is io.github.harshaggarwal18.stackup.data.backup.DriveBackup.Auth.Failed -> return a.reason
        }
        val file = java.io.File(appContext.cacheDir, "drive-upload.zip")
        return try {
            val now = time.nowMillis()
            file.outputStream().use { backups.write(it, includePhotos, BuildConfig.VERSION_NAME, now) }
            val stamp = java.time.Instant.ofEpochMilli(now).atZone(time.zone()).toLocalDateTime().toString().replace(':', '-').take(19)
            drive.upload(t, file, "${io.github.harshaggarwal18.stackup.data.backup.DriveBackup.PREFIX}$stamp.zip")
            settings.markDriveBackup(now)
            "Backed up to Google Drive."
        } catch (e: Exception) {
            "Drive backup failed: ${e.message}"
        } finally { file.delete() }
    }

    private val _catalogReady = MutableStateFlow(false)
    /** False only during the first launch (or after an app update) while the exercise list is written. */
    val catalogReady: StateFlow<Boolean> = _catalogReady

    fun seedCatalog() {
        scope.launch {
            runCatching { CatalogSeeder(appContext, database).seedIfNeeded(time.nowMillis()) }
            runCatching { body.cleanOrphanPhotos() }
            java.io.File(appContext.cacheDir, "restore").deleteRecursively()
            // Last, so "ready" also means start-up housekeeping is done (a quick directory listing).
            _catalogReady.value = true
        }
    }
}
