package io.github.harshaggarwal18.stackup.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import io.github.harshaggarwal18.stackup.data.db.entity.RoutineEntity
import io.github.harshaggarwal18.stackup.data.db.entity.RoutineExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.RoutineSetEntity
import kotlinx.coroutines.flow.Flow

data class RoutineExerciseName(
    @androidx.room.ColumnInfo(name = "routine_id") val routineId: String,
    val name: String,
)

@Dao
abstract class RoutineDao {
    @Upsert abstract suspend fun upsertRoutine(routine: RoutineEntity)
    @Upsert abstract suspend fun upsertExercises(rows: List<RoutineExerciseEntity>)
    @Upsert abstract suspend fun upsertSets(rows: List<RoutineSetEntity>)
    @Query("SELECT * FROM routine WHERE archived = 0 ORDER BY position") abstract fun observeAll(): Flow<List<RoutineEntity>>
    @Query("SELECT * FROM routine WHERE id = :id") abstract suspend fun byId(id: String): RoutineEntity?
    @Query(
        """SELECT re.routine_id AS routine_id, e.name AS name FROM routine_exercise re
           JOIN exercise e ON e.id = re.exercise_id ORDER BY re.routine_id, re.position""",
    )
    abstract fun observeExerciseNames(): Flow<List<RoutineExerciseName>>
    @Query("UPDATE routine SET position = :position WHERE id = :id") abstract suspend fun setPosition(id: String, position: Int)
    @Query("UPDATE routine SET archived = 1, updated_at = :now WHERE id = :id") abstract suspend fun archive(id: String, now: Long)

    @Transaction
    open suspend fun reorder(ids: List<String>) { ids.forEachIndexed { i, id -> setPosition(id, i) } }

    @Query("SELECT * FROM routine_exercise WHERE routine_id = :routineId ORDER BY position")
    abstract suspend fun exercises(routineId: String): List<RoutineExerciseEntity>
    @Query(
        """SELECT rs.* FROM routine_set rs JOIN routine_exercise re ON re.id = rs.routine_exercise_id
           WHERE re.routine_id = :routineId ORDER BY re.position, rs.position""",
    )
    abstract suspend fun sets(routineId: String): List<RoutineSetEntity>
    @Query("DELETE FROM routine_exercise WHERE routine_id = :routineId") protected abstract suspend fun clearExercises(routineId: String)
    @Query("DELETE FROM routine WHERE id = :id") abstract suspend fun delete(id: String)
    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM routine") abstract suspend fun nextPosition(): Int

    /** Replace a routine's whole content atomically (editor save, "update routine from workout"). */
    @Transaction
    open suspend fun replaceContent(routine: RoutineEntity, exercises: List<RoutineExerciseEntity>, sets: List<RoutineSetEntity>) {
        upsertRoutine(routine)
        clearExercises(routine.id)
        upsertExercises(exercises)
        upsertSets(sets)
    }
}
