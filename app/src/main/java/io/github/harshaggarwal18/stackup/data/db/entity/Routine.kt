package io.github.harshaggarwal18.stackup.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** A reusable template. Sessions copy from it and never point back at its rows. */
@Entity(tableName = "routine", indices = [Index("position")])
data class RoutineEntity(
    @PrimaryKey val id: String,
    val name: String,
    /** The routine note (separate from exercise notes and session notes). */
    val note: String? = null,
    val tint: RoutineTint = RoutineTint.TEAL,
    val position: Int,
    val archived: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "routine_exercise",
    foreignKeys = [
        ForeignKey(RoutineEntity::class, ["id"], ["routine_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ExerciseEntity::class, ["id"], ["exercise_id"], onDelete = ForeignKey.RESTRICT),
    ],
    indices = [Index("routine_id", "position"), Index("exercise_id")],
)
data class RoutineExerciseEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "routine_id") val routineId: String,
    @ColumnInfo(name = "exercise_id") val exerciseId: String,
    val position: Int,
    @ColumnInfo(name = "superset_key") val supersetKey: String? = null,
    @ColumnInfo(name = "rest_s") val restS: Int? = null,
    val note: String? = null,
)

/** A planned set. Targets are ranges and are shown as targets, never as logged results. */
@Entity(
    tableName = "routine_set",
    foreignKeys = [ForeignKey(RoutineExerciseEntity::class, ["id"], ["routine_exercise_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("routine_exercise_id", "position")],
)
data class RoutineSetEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "routine_exercise_id") val routineExerciseId: String,
    val position: Int,
    @ColumnInfo(name = "set_type") val setType: SetType = SetType.NORMAL,
    @Embedded val target: SetTarget = SetTarget(),
)
