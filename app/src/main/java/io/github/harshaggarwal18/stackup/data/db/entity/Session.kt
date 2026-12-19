package io.github.harshaggarwal18.stackup.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One workout. History is a snapshot: names and settings are copied in, so later edits to
 * routines or exercises never change what was logged.
 */
@Entity(
    tableName = "session",
    foreignKeys = [ForeignKey(RoutineEntity::class, ["id"], ["routine_id"], onDelete = ForeignKey.SET_NULL)],
    indices = [
        Index(value = ["client_token"], unique = true),
        Index("local_date"),
        Index("status"),
        Index("routine_id"),
        Index("started_at"),
    ],
)
data class SessionEntity(
    @PrimaryKey val id: String,
    /** Idempotency key from the Start button: a retry or double tap returns the same session. */
    @ColumnInfo(name = "client_token") val clientToken: String,
    @ColumnInfo(name = "routine_id") val routineId: String? = null,
    val name: String,
    val status: SessionStatus,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "ended_at") val endedAt: Long? = null,
    @ColumnInfo(name = "zone_id") val zoneId: String,
    /** Calendar day in [zoneId] when the workout started (yyyy-MM-dd). Buckets never shift when travelling. */
    @ColumnInfo(name = "local_date") val localDate: String,
    /** The session note (separate from exercise and routine notes). */
    val note: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

/**
 * At most one row (slot = 1), so a second active workout cannot exist, even with a double-tap race:
 * the insert fails on the primary key.
 */
@Entity(
    tableName = "active_workout",
    foreignKeys = [ForeignKey(SessionEntity::class, ["id"], ["session_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["session_id"], unique = true)],
)
data class ActiveWorkoutEntity(
    @PrimaryKey val slot: Int = 1,
    @ColumnInfo(name = "session_id") val sessionId: String,
)

@Entity(
    tableName = "session_exercise",
    foreignKeys = [
        ForeignKey(SessionEntity::class, ["id"], ["session_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ExerciseEntity::class, ["id"], ["exercise_id"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("session_id", "position"), Index("exercise_id")],
)
data class SessionExerciseEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "session_id") val sessionId: String,
    /** Null only if a custom exercise was deleted later; the snapshot fields keep history readable. */
    @ColumnInfo(name = "exercise_id") val exerciseId: String?,
    @ColumnInfo(name = "name_snapshot") val nameSnapshot: String,
    @ColumnInfo(name = "tracking_snapshot") val trackingSnapshot: Tracking,
    @ColumnInfo(name = "load_convention_snapshot") val loadConventionSnapshot: LoadConvention,
    @ColumnInfo(name = "implements_snapshot") val implementsSnapshot: Int = 1,
    /** Primary and secondary muscles at the time, as "CHEST:P,TRICEPS:S". */
    @ColumnInfo(name = "muscles_snapshot") val musclesSnapshot: String = "",
    @ColumnInfo(name = "counts_for_muscle_sets_snapshot") val countsForMuscleSetsSnapshot: Boolean = true,
    val position: Int,
    @ColumnInfo(name = "superset_key") val supersetKey: String? = null,
    @ColumnInfo(name = "rest_s") val restS: Int? = null,
    /** A note for this exercise in this session only. */
    val note: String? = null,
)

@Entity(
    tableName = "session_set",
    foreignKeys = [ForeignKey(SessionExerciseEntity::class, ["id"], ["session_exercise_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("session_exercise_id", "position"), Index("completed_at")],
)
data class SessionSetEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "session_exercise_id") val sessionExerciseId: String,
    val position: Int,
    @ColumnInfo(name = "set_type") val setType: SetType = SetType.NORMAL,
    /** Only completed sets count anywhere in analytics. */
    val completed: Boolean = false,
    @ColumnInfo(name = "completed_at") val completedAt: Long? = null,
    @ColumnInfo(name = "load_mg") val loadMg: Long? = null,
    @ColumnInfo(name = "assist_mg") val assistMg: Long? = null,
    val reps: Int? = null,
    @ColumnInfo(name = "duration_ms") val durationMs: Long? = null,
    @ColumnInfo(name = "distance_mm") val distanceMm: Long? = null,
    @ColumnInfo(name = "rpe_x10") val rpeX10: Int? = null,
    val rir: Int? = null,
    /** The unit and value as typed, so the same unit shows them back exactly. */
    @ColumnInfo(name = "entered_unit") val enteredUnit: EnteredUnit? = null,
    @ColumnInfo(name = "entered_x100") val enteredX100: Long? = null,
    @Embedded val target: SetTarget = SetTarget(),
)
