package io.github.harshaggarwal18.stackup.data.db

import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseSource
import io.github.harshaggarwal18.stackup.data.db.entity.LoadConvention
import io.github.harshaggarwal18.stackup.data.db.entity.SessionEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionSetEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionStatus
import io.github.harshaggarwal18.stackup.data.db.entity.Tracking

object Fixtures {
    fun exercise(id: String, name: String, tracking: Tracking = Tracking.WEIGHT_REPS, source: ExerciseSource = ExerciseSource.STACKUP) =
        ExerciseEntity(
            id = id, name = name, groupKey = "barbell", equipment = "Barbell", tracking = tracking,
            loadConvention = LoadConvention.TOTAL, source = source, createdAt = 0, updatedAt = 0,
        )

    fun session(id: String, token: String = "tok-$id", startedAt: Long = 1_000L, date: String = "2026-12-19") =
        SessionEntity(
            id = id, clientToken = token, name = "Push Day A", status = SessionStatus.ACTIVE,
            startedAt = startedAt, zoneId = "Asia/Kolkata", localDate = date, createdAt = startedAt, updatedAt = startedAt,
        )

    fun sessionExercise(id: String, sessionId: String, exerciseId: String?, position: Int = 0, name: String = "Bench Press") =
        SessionExerciseEntity(
            id = id, sessionId = sessionId, exerciseId = exerciseId, nameSnapshot = name,
            trackingSnapshot = Tracking.WEIGHT_REPS, loadConventionSnapshot = LoadConvention.TOTAL, position = position,
        )

    fun set(id: String, seId: String, position: Int, kg: Long? = null, reps: Int? = null, done: Boolean = false) =
        SessionSetEntity(
            id = id, sessionExerciseId = seId, position = position, completed = done,
            completedAt = if (done) 2_000L + position else null, loadMg = kg?.times(1_000_000L), reps = reps,
        )
}
