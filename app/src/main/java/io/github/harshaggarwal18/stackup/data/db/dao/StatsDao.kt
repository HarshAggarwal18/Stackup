package io.github.harshaggarwal18.stackup.data.db.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Query
import io.github.harshaggarwal18.stackup.data.db.entity.LoadConvention
import io.github.harshaggarwal18.stackup.data.db.entity.SessionEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionSetEntity
import io.github.harshaggarwal18.stackup.data.db.entity.Tracking
import kotlinx.coroutines.flow.Flow

data class HistorySetRow(
    @ColumnInfo(name = "h_session_id") val sessionId: String,
    @ColumnInfo(name = "h_local_date") val localDate: String,
    @ColumnInfo(name = "h_started_at") val startedAt: Long,
    @ColumnInfo(name = "h_tracking") val tracking: Tracking,
    @ColumnInfo(name = "h_load") val load: LoadConvention,
    @ColumnInfo(name = "h_implements") val implements: Int,
    @Embedded val set: SessionSetEntity,
)

data class LoggedExerciseRow(
    @ColumnInfo(name = "exercise_id") val exerciseId: String,
    @ColumnInfo(name = "last_at") val lastAt: Long,
    val sessions: Int,
)

/** Read-only queries for progress screens. Records are recomputed from these rows, never stored. */
@Dao
interface StatsDao {
    @Query(
        """SELECT s.id AS h_session_id, s.local_date AS h_local_date, s.started_at AS h_started_at,
           se.tracking_snapshot AS h_tracking, se.load_convention_snapshot AS h_load, se.implements_snapshot AS h_implements, st.*
           FROM session_set st JOIN session_exercise se ON se.id = st.session_exercise_id JOIN session s ON s.id = se.session_id
           WHERE se.exercise_id = :exerciseId AND s.status = 'FINISHED' AND st.completed = 1
           ORDER BY s.started_at, se.position, st.position""",
    )
    suspend fun history(exerciseId: String): List<HistorySetRow>

    @Query("SELECT * FROM session WHERE status = 'FINISHED' AND local_date BETWEEN :from AND :to ORDER BY started_at")
    suspend fun finishedBetween(from: String, to: String): List<SessionEntity>

    @Query("SELECT * FROM session_exercise WHERE session_id IN (:ids) ORDER BY position")
    suspend fun exercisesOf(ids: List<String>): List<SessionExerciseEntity>

    @Query("SELECT * FROM session_set WHERE session_exercise_id IN (:ids) AND completed = 1 ORDER BY position")
    suspend fun completedSetsFor(ids: List<String>): List<SessionSetEntity>

    @Query(
        """SELECT se.exercise_id AS exercise_id, MAX(s.started_at) AS last_at, COUNT(DISTINCT s.id) AS sessions
           FROM session_exercise se JOIN session s ON s.id = se.session_id
           WHERE s.status = 'FINISHED' AND se.exercise_id IS NOT NULL
             AND EXISTS (SELECT 1 FROM session_set st WHERE st.session_exercise_id = se.id AND st.completed = 1)
           GROUP BY se.exercise_id ORDER BY last_at DESC""",
    )
    fun observeLoggedExercises(): Flow<List<LoggedExerciseRow>>

    @Query("SELECT local_date FROM session WHERE status = 'FINISHED' AND local_date BETWEEN :from AND :to")
    fun observeWorkoutDays(from: String, to: String): Flow<List<String>>
}
