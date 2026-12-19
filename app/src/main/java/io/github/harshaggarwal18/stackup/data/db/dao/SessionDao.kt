package io.github.harshaggarwal18.stackup.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import io.github.harshaggarwal18.stackup.data.db.entity.ActiveWorkoutEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionSetEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionStatus
import kotlinx.coroutines.flow.Flow

data class SessionSummaryRow(
    @androidx.room.Embedded val session: SessionEntity,
    @androidx.room.ColumnInfo(name = "exercise_count") val exerciseCount: Int,
    @androidx.room.ColumnInfo(name = "set_count") val setCount: Int,
)

data class SessionExerciseName(
    @androidx.room.ColumnInfo(name = "session_id") val sessionId: String,
    @androidx.room.ColumnInfo(name = "name_snapshot") val name: String,
)

sealed interface StartResult {
    val session: SessionEntity
    /** A new session was created. */
    data class Started(override val session: SessionEntity) : StartResult
    /** The same Start was retried (same client token): nothing new was created. */
    data class AlreadyStarted(override val session: SessionEntity) : StartResult
    /** A different workout is still active; it must be finished or discarded first. */
    data class OtherActive(override val session: SessionEntity) : StartResult
}

@Dao
abstract class SessionDao {
    @Insert(onConflict = OnConflictStrategy.ABORT) protected abstract suspend fun insertSession(session: SessionEntity)
    @Insert(onConflict = OnConflictStrategy.ABORT) protected abstract suspend fun insertActive(active: ActiveWorkoutEntity)
    @Query("DELETE FROM active_workout") protected abstract suspend fun clearActive()
    @Query("SELECT * FROM session WHERE client_token = :token") abstract suspend fun byClientToken(token: String): SessionEntity?
    @Query("SELECT * FROM session WHERE id = :id") abstract suspend fun byId(id: String): SessionEntity?
    @Query("SELECT * FROM session WHERE id = :id") abstract fun observeById(id: String): Flow<SessionEntity?>
    @Query("SELECT s.* FROM active_workout a JOIN session s ON s.id = a.session_id")
    abstract suspend fun active(): SessionEntity?
    @Query("SELECT s.* FROM active_workout a JOIN session s ON s.id = a.session_id")
    abstract fun observeActive(): Flow<SessionEntity?>
    @Update abstract suspend fun updateSession(session: SessionEntity)

    @Upsert abstract suspend fun upsertExercise(exercise: SessionExerciseEntity)
    @Upsert abstract suspend fun upsertExercises(exercises: List<SessionExerciseEntity>)
    @Query("DELETE FROM session_exercise WHERE id = :id") abstract suspend fun deleteExercise(id: String)
    @Query("SELECT * FROM session_exercise WHERE session_id = :sessionId ORDER BY position")
    abstract suspend fun exercises(sessionId: String): List<SessionExerciseEntity>
    @Query("SELECT * FROM session_exercise WHERE session_id = :sessionId ORDER BY position")
    abstract fun observeExercises(sessionId: String): Flow<List<SessionExerciseEntity>>

    @Upsert abstract suspend fun upsertSet(set: SessionSetEntity)
    @Upsert abstract suspend fun upsertSets(sets: List<SessionSetEntity>)
    @Query("DELETE FROM session_set WHERE id = :id") abstract suspend fun deleteSet(id: String)
    @Query(
        """SELECT ss.* FROM session_set ss JOIN session_exercise se ON se.id = ss.session_exercise_id
           WHERE se.session_id = :sessionId ORDER BY se.position, ss.position""",
    )
    abstract fun observeSets(sessionId: String): Flow<List<SessionSetEntity>>
    @Query("SELECT * FROM session_set WHERE session_exercise_id = :sessionExerciseId ORDER BY position")
    abstract suspend fun sets(sessionExerciseId: String): List<SessionSetEntity>

    /**
     * Sets from the most recent finished workout that included [exerciseId], excluding [excludeSessionId].
     * This is what the "last time" column shows.
     */
    @Query(
        """
        SELECT ss.* FROM session_set ss
        JOIN session_exercise se ON se.id = ss.session_exercise_id
        WHERE se.id = (
            SELECT se2.id FROM session_exercise se2 JOIN session s ON s.id = se2.session_id
            WHERE se2.exercise_id = :exerciseId AND s.status = 'FINISHED' AND s.id != :excludeSessionId
            ORDER BY s.started_at DESC, se2.position ASC LIMIT 1
        )
        ORDER BY ss.position
        """,
    )
    abstract suspend fun lastFinishedSets(exerciseId: String, excludeSessionId: String): List<SessionSetEntity>


    @Query("SELECT * FROM session_set WHERE id = :id") abstract suspend fun setById(id: String): SessionSetEntity?
    @Query("SELECT * FROM session_exercise WHERE id = :id") abstract suspend fun exerciseById(id: String): SessionExerciseEntity?
    @Query("UPDATE session_exercise SET position = :position WHERE id = :id") abstract suspend fun setExercisePosition(id: String, position: Int)
    @Query("UPDATE session_set SET position = :position WHERE id = :id") abstract suspend fun setSetPosition(id: String, position: Int)
    @Query("DELETE FROM session WHERE id = :id") abstract suspend fun deleteSession(id: String)
    @Query("SELECT * FROM session_set WHERE session_exercise_id IN (SELECT id FROM session_exercise WHERE session_id = :sessionId) ORDER BY position")
    abstract suspend fun setsOfSession(sessionId: String): List<SessionSetEntity>

    @Query(
        """
        SELECT s.*,
          (SELECT COUNT(*) FROM session_exercise se WHERE se.session_id = s.id) AS exercise_count,
          (SELECT COUNT(*) FROM session_set st JOIN session_exercise se ON se.id = st.session_exercise_id
             WHERE se.session_id = s.id AND st.completed = 1) AS set_count
        FROM session s WHERE s.status = 'FINISHED' ORDER BY s.started_at DESC LIMIT :limit
        """,
    )
    abstract fun observeFinishedSummaries(limit: Int): Flow<List<SessionSummaryRow>>

    @Query("SELECT session_id, name_snapshot FROM session_exercise WHERE session_id IN (:ids) ORDER BY session_id, position")
    abstract suspend fun exerciseNames(ids: List<String>): List<SessionExerciseName>

    /** Finished appearances of an exercise, newest first, for the exercise history screen. */
    @Query(
        """
        SELECT se.* FROM session_exercise se JOIN session s ON s.id = se.session_id
        WHERE se.exercise_id = :exerciseId AND s.status = 'FINISHED' ORDER BY s.started_at DESC LIMIT :limit
        """,
    )
    abstract fun observeExerciseHistory(exerciseId: String, limit: Int): Flow<List<SessionExerciseEntity>>
    @Query("SELECT * FROM session WHERE id IN (:ids)") abstract suspend fun sessionsByIds(ids: List<String>): List<SessionEntity>
    @Query("SELECT * FROM session_set WHERE session_exercise_id IN (:ids) ORDER BY position") abstract suspend fun setsFor(ids: List<String>): List<SessionSetEntity>

    @Query("SELECT * FROM session WHERE status = 'FINISHED' ORDER BY started_at DESC LIMIT :limit OFFSET :offset")
    abstract suspend fun finishedPage(limit: Int, offset: Int): List<SessionEntity>

    @Query("SELECT * FROM session WHERE status = 'FINISHED' AND local_date BETWEEN :from AND :to ORDER BY started_at")
    abstract fun observeFinishedBetween(from: String, to: String): Flow<List<SessionEntity>>

    @Query(
        """DELETE FROM session_set WHERE completed = 0 AND load_mg IS NULL AND assist_mg IS NULL AND reps IS NULL
           AND duration_ms IS NULL AND distance_mm IS NULL
           AND session_exercise_id IN (SELECT id FROM session_exercise WHERE session_id = :sessionId)""",
    )
    protected abstract suspend fun deleteUntouchedSets(sessionId: String)

    /** Start a workout exactly once per [SessionEntity.clientToken], and never while another is active. */
    @Transaction
    open suspend fun start(session: SessionEntity, exercises: List<SessionExerciseEntity>, sets: List<SessionSetEntity>): StartResult {
        byClientToken(session.clientToken)?.let { return StartResult.AlreadyStarted(it) }
        active()?.let { return StartResult.OtherActive(it) }
        insertSession(session)
        insertActive(ActiveWorkoutEntity(sessionId = session.id))
        upsertExercises(exercises)
        upsertSets(sets)
        return StartResult.Started(session)
    }

    /** Finish in one step: drop sets nobody touched, mark finished, release the active slot. */
    @Transaction
    open suspend fun finish(sessionId: String, endedAt: Long): SessionEntity? {
        val s = byId(sessionId) ?: return null
        if (s.status != SessionStatus.ACTIVE) return s
        deleteUntouchedSets(sessionId)
        val done = s.copy(status = SessionStatus.FINISHED, endedAt = endedAt, updatedAt = endedAt)
        updateSession(done)
        clearActive()
        return done
    }

    @Transaction
    open suspend fun discard(sessionId: String, now: Long): Boolean {
        val s = byId(sessionId) ?: return false
        if (s.status != SessionStatus.ACTIVE) return false
        updateSession(s.copy(status = SessionStatus.DISCARDED, endedAt = now, updatedAt = now))
        clearActive()
        return true
    }
}
