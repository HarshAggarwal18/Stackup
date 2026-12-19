package io.github.harshaggarwal18.stackup.data.db.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.FtsOptions
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** Catalog row. Seeded rows are updated by app updates; user state lives in [ExerciseUserEntity]. */
@Entity(
    tableName = "exercise",
    indices = [Index("group_key"), Index("archived")],
)
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val name: String,
    @ColumnInfo(name = "group_key") val groupKey: String,
    val equipment: String?,
    val tracking: Tracking,
    @ColumnInfo(name = "load_convention") val loadConvention: LoadConvention,
    /** 2 when a load is per dumbbell and both hands work (volume = load x reps x 2). */
    val implements: Int = 1,
    @ColumnInfo(name = "counts_for_muscle_sets") val countsForMuscleSets: Boolean = true,
    val caution: String? = null,
    @ColumnInfo(name = "image_key") val imageKey: String? = null,
    @ColumnInfo(name = "image_b_key") val imageBKey: String? = null,
    val instructions: String? = null,
    val source: ExerciseSource,
    val license: String? = null,
    val author: String? = null,
    @ColumnInfo(name = "source_url") val sourceUrl: String? = null,
    @ColumnInfo(name = "default_rest_s") val defaultRestS: Int? = null,
    @ColumnInfo(name = "is_custom") val isCustom: Boolean = false,
    val archived: Boolean = false,
    @ColumnInfo(name = "seed_version") val seedVersion: Int = 0,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long,
)

@Entity(
    tableName = "exercise_alias",
    primaryKeys = ["exercise_id", "alias"],
    foreignKeys = [ForeignKey(ExerciseEntity::class, ["id"], ["exercise_id"], onDelete = ForeignKey.CASCADE)],
)
data class ExerciseAliasEntity(
    @ColumnInfo(name = "exercise_id") val exerciseId: String,
    val alias: String,
    val lang: String = "en",
)

@Entity(
    tableName = "exercise_muscle",
    primaryKeys = ["exercise_id", "muscle"],
    foreignKeys = [ForeignKey(ExerciseEntity::class, ["id"], ["exercise_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("muscle")],
)
data class ExerciseMuscleEntity(
    @ColumnInfo(name = "exercise_id") val exerciseId: String,
    val muscle: Muscle,
    val role: MuscleRole,
)

/** Full-text index over name, aliases, equipment and group. Kept in step by ExerciseDao. */
@Fts4(tokenizer = FtsOptions.TOKENIZER_UNICODE61, tokenizerArgs = ["remove_diacritics=2"], notIndexed = ["exercise_id"])
@Entity(tableName = "exercise_fts")
data class ExerciseFtsEntity(
    @ColumnInfo(name = "exercise_id") val exerciseId: String,
    val text: String,
)

/** Per-person state for an exercise. Never touched by catalog seeding. */
@Entity(
    tableName = "exercise_user",
    foreignKeys = [ForeignKey(ExerciseEntity::class, ["id"], ["exercise_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("favorite"), Index("last_used_at")],
)
data class ExerciseUserEntity(
    @PrimaryKey @ColumnInfo(name = "exercise_id") val exerciseId: String,
    val favorite: Boolean = false,
    /** The exercise note that follows this exercise into every session. */
    val note: String? = null,
    @ColumnInfo(name = "rest_s") val restS: Int? = null,
    @ColumnInfo(name = "last_used_at") val lastUsedAt: Long? = null,
    @ColumnInfo(name = "use_count") val useCount: Int = 0,
)
