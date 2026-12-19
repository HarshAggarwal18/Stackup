package io.github.harshaggarwal18.stackup.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import io.github.harshaggarwal18.stackup.data.db.entity.RoutineEntity
import io.github.harshaggarwal18.stackup.data.db.entity.RoutineExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.RoutineSetEntity
import kotlinx.coroutines.flow.Flow

@Dao
abstract class RoutineDao {
    @Upsert abstract suspend fun upsertRoutine(routine: RoutineEntity)
    @Upsert abstract suspend fun upsertExercises(rows: List<RoutineExerciseEntity>)
    @Upsert abstract suspend fun upsertSets(rows: List<RoutineSetEntity>)
    @Query("SELECT * FROM routine WHERE archived = 0 ORDER BY position") abstract fun observeAll(): Flow<List<RoutineEntity>>
    @Query("SELECT * FROM routine WHERE id = :id") abstract suspend fun byId(id: String): RoutineEntity?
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
