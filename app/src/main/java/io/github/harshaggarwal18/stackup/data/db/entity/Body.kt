package io.github.harshaggarwal18.stackup.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "custom_measurement_type", indices = [Index(value = ["name"], unique = true)])
data class CustomMeasurementTypeEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "unit_kind") val unitKind: CustomUnitKind,
    val archived: Boolean = false,
)

/** Body weight (mg) and body measurements (micrometres). Body weight lives here, never twice. */
@Entity(
    tableName = "measurement",
    foreignKeys = [ForeignKey(CustomMeasurementTypeEntity::class, ["id"], ["custom_type_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("kind", "local_date"), Index("custom_type_id")],
)
data class MeasurementEntity(
    @PrimaryKey val id: String,
    val kind: MeasurementKind,
    @ColumnInfo(name = "custom_type_id") val customTypeId: String? = null,
    /** mg for body weight, micrometres for lengths, value x100 for plain numbers. */
    @ColumnInfo(name = "value_canonical") val valueCanonical: Long,
    @ColumnInfo(name = "entered_unit") val enteredUnit: EnteredUnit? = null,
    @ColumnInfo(name = "entered_x100") val enteredX100: Long? = null,
    @ColumnInfo(name = "measured_at") val measuredAt: Long,
    @ColumnInfo(name = "zone_id") val zoneId: String,
    @ColumnInfo(name = "local_date") val localDate: String,
    val note: String? = null,
)

/** Metadata for a private photo stored in the app's own files (filesDir/photos). */
@Entity(tableName = "progress_photo", indices = [Index("local_date")])
data class ProgressPhotoEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "file_name") val fileName: String,
    @ColumnInfo(name = "taken_at") val takenAt: Long,
    @ColumnInfo(name = "zone_id") val zoneId: String,
    @ColumnInfo(name = "local_date") val localDate: String,
    val note: String? = null,
    val pose: PhotoPose? = null,
    val width: Int,
    val height: Int,
    val bytes: Long,
    val sha256: String,
)

/** Cached daily step totals read from Health Connect, for showing while offline. */
@Entity(tableName = "step_day")
data class StepDayEntity(
    @PrimaryKey @ColumnInfo(name = "local_date") val localDate: String,
    val steps: Long,
    @ColumnInfo(name = "fetched_at") val fetchedAt: Long,
    /** False for today (still counting). */
    val complete: Boolean,
)

/**
 * The single rest timer. Enough is stored to rebuild the countdown after the app is killed:
 * the monotonic start (same boot) or the wall-clock start (after a reboot).
 */
@Entity(tableName = "rest_timer")
data class RestTimerEntity(
    @PrimaryKey val id: Int = 1,
    @ColumnInfo(name = "session_id") val sessionId: String? = null,
    @ColumnInfo(name = "session_set_id") val sessionSetId: String? = null,
    val state: TimerState = TimerState.IDLE,
    @ColumnInfo(name = "duration_ms") val durationMs: Long = 0,
    @ColumnInfo(name = "started_wall_ms") val startedWallMs: Long = 0,
    @ColumnInfo(name = "started_elapsed_ms") val startedElapsedMs: Long = 0,
    @ColumnInfo(name = "boot_count") val bootCount: Int = 0,
    @ColumnInfo(name = "paused_remaining_ms") val pausedRemainingMs: Long? = null,
)

@Entity(tableName = "app_meta")
data class AppMetaEntity(
    @PrimaryKey val key: String,
    val value: String,
)
