package io.github.harshaggarwal18.stackup.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseAliasEntity
import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseFtsEntity
import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseMuscleEntity
import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseUserEntity
import kotlinx.coroutines.flow.Flow

@Dao
abstract class ExerciseDao {
    @Upsert abstract suspend fun upsertExercise(exercise: ExerciseEntity)
    @Query("SELECT * FROM exercise WHERE id = :id") abstract suspend fun getById(id: String): ExerciseEntity?
    @Query("SELECT * FROM exercise WHERE id = :id") abstract fun observeById(id: String): Flow<ExerciseEntity?>
    @Query("SELECT COUNT(*) FROM exercise WHERE archived = 0") abstract suspend fun countActive(): Int
    @Query("SELECT id FROM exercise WHERE source != 'USER'") abstract suspend fun seededIds(): List<String>
    @Query("UPDATE exercise SET archived = 1, updated_at = :now WHERE id IN (:ids)")
    abstract suspend fun archive(ids: List<String>, now: Long)

    @Query("DELETE FROM exercise_alias WHERE exercise_id = :id") abstract suspend fun deleteAliases(id: String)
    @Insert(onConflict = OnConflictStrategy.IGNORE) abstract suspend fun insertAliases(aliases: List<ExerciseAliasEntity>)
    @Query("SELECT alias FROM exercise_alias WHERE exercise_id = :id ORDER BY alias") abstract suspend fun aliases(id: String): List<String>

    @Query("DELETE FROM exercise_muscle WHERE exercise_id = :id") abstract suspend fun deleteMuscles(id: String)
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun insertMuscles(muscles: List<ExerciseMuscleEntity>)
    @Query("SELECT * FROM exercise_muscle WHERE exercise_id = :id") abstract suspend fun muscles(id: String): List<ExerciseMuscleEntity>

    @Query("DELETE FROM exercise_fts WHERE exercise_id = :id") abstract suspend fun deleteFts(id: String)
    @Insert abstract suspend fun insertFts(row: ExerciseFtsEntity)

    @Upsert abstract suspend fun upsertUser(state: ExerciseUserEntity)
    @Query("SELECT * FROM exercise WHERE archived = 0") abstract fun observeActive(): Flow<List<ExerciseEntity>>
    @Query("SELECT m.* FROM exercise_muscle m JOIN exercise e ON e.id = m.exercise_id WHERE e.archived = 0")
    abstract fun observeActiveMuscles(): Flow<List<ExerciseMuscleEntity>>
    @Query("SELECT * FROM exercise_user") abstract fun observeUserStates(): Flow<List<ExerciseUserEntity>>
    @Query("SELECT * FROM exercise_user WHERE exercise_id = :id") abstract fun observeUserState(id: String): Flow<ExerciseUserEntity?>
    @Query("SELECT exercise_id FROM exercise_fts WHERE exercise_fts MATCH :match") abstract suspend fun searchIds(match: String): List<String>
    @Query("SELECT * FROM exercise_alias") abstract suspend fun allAliases(): List<ExerciseAliasEntity>
    @Query("SELECT * FROM exercise WHERE archived = 0") abstract suspend fun allActive(): List<ExerciseEntity>
    @Query("SELECT * FROM exercise WHERE id IN (:ids)") abstract suspend fun byIds(ids: List<String>): List<ExerciseEntity>
    @Query("SELECT * FROM exercise_muscle WHERE exercise_id IN (:ids)") abstract suspend fun musclesFor(ids: List<String>): List<ExerciseMuscleEntity>

    /** Records use without touching favourite, note or rest. */
    @Transaction
    open suspend fun markUsed(ids: Collection<String>, at: Long) {
        for (id in ids) {
            val s = userState(id) ?: ExerciseUserEntity(exerciseId = id)
            upsertUser(s.copy(lastUsedAt = at, useCount = s.useCount + 1))
        }
    }

    @Query("SELECT * FROM exercise_user WHERE exercise_id = :id") abstract suspend fun userState(id: String): ExerciseUserEntity?

    /**
     * Full-text match; [match] is already an FTS expression (see SearchQuery). Ranked later in code,
     * so a generous limit is used here and paging happens on the ranked list.
     */
    @Query(
        """
        SELECT e.* FROM exercise_fts f JOIN exercise e ON e.id = f.exercise_id
        WHERE exercise_fts MATCH :match AND e.archived = 0
        LIMIT :limit
        """,
    )
    abstract suspend fun searchFts(match: String, limit: Int): List<ExerciseEntity>

    /**
     * Writes one exercise with its aliases, muscles and search row in a single transaction.
     * Used by catalog seeding and by custom-exercise editing, so the search index never goes stale.
     */
    @Transaction
    open suspend fun writeFull(exercise: ExerciseEntity, aliases: List<String>, muscles: List<ExerciseMuscleEntity>) {
        upsertExercise(exercise)
        deleteAliases(exercise.id)
        insertAliases(aliases.map { ExerciseAliasEntity(exercise.id, it) })
        deleteMuscles(exercise.id)
        insertMuscles(muscles)
        deleteFts(exercise.id)
        insertFts(ExerciseFtsEntity(exercise.id, searchText(exercise, aliases)))
    }

    companion object {
        fun searchText(e: ExerciseEntity, aliases: List<String>): String =
            buildList {
                add(e.name)
                addAll(aliases)
                e.equipment?.let(::add)
                add(e.groupKey.replace('_', ' '))
            }.joinToString(" ")
    }
}
