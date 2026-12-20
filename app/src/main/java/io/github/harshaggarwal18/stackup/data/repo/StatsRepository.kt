package io.github.harshaggarwal18.stackup.data.repo

import androidx.room.withTransaction
import io.github.harshaggarwal18.stackup.core.TimeSource
import io.github.harshaggarwal18.stackup.data.db.StackUpDatabase
import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionSetEntity
import io.github.harshaggarwal18.stackup.domain.analytics.Analytics
import io.github.harshaggarwal18.stackup.domain.analytics.ExerciseStats
import io.github.harshaggarwal18.stackup.domain.analytics.HistorySet
import io.github.harshaggarwal18.stackup.domain.analytics.PrEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.LocalDate

data class LoggedExercise(val exercise: ExerciseEntity, val lastAt: Long, val sessions: Int)

data class ExercisePr(val exerciseId: String, val name: String, val event: PrEvent)

/** Best e1RM (or top load) in the period against the period before it, for exercises logged in both. */
data class ProgressLine(val exerciseId: String, val name: String, val nowMg: Long, val beforeMg: Long?)

data class PeriodSummary(
    val from: LocalDate,
    val to: LocalDate,
    val sessions: List<SessionEntity>,
    val totalMs: Long,
    val volumeMgReps: Long,
    val workingSets: Int,
    val muscles: Analytics.MuscleSets,
    val prs: List<ExercisePr>,
    val progress: List<ProgressLine>,
) {
    val days: Set<String> get() = sessions.map { it.localDate }.toSet()
}

class StatsRepository(private val db: StackUpDatabase, private val time: TimeSource) {
    private val dao = db.statsDao()

    /** Emits whenever a workout, exercise or set changes, so screens recompute. */
    fun changes(): Flow<Set<String>> = db.invalidationTracker.createFlow("session", "session_exercise", "session_set")

    val loggedExercises: Flow<List<LoggedExercise>> = combine(dao.observeLoggedExercises(), db.exerciseDao().observeActive()) { rows, all ->
        val byId = all.associateBy { it.id }
        rows.mapNotNull { r -> byId[r.exerciseId]?.let { LoggedExercise(it, r.lastAt, r.sessions) } }
    }

    fun workoutDays(from: LocalDate, to: LocalDate): Flow<Set<String>> = dao.observeWorkoutDays(from.toString(), to.toString()).map { it.toSet() }

    suspend fun history(exerciseId: String): List<HistorySet> = withContext(Dispatchers.IO) {
        dao.history(exerciseId).map { HistorySet(it.sessionId, it.localDate, it.startedAt, it.tracking, it.load, it.implements, it.set) }
    }

    suspend fun exerciseStats(exercise: ExerciseEntity): ExerciseStats = Analytics.exerciseStats(history(exercise.id), exercise.tracking)

    /** PRs set in one workout (for the finish screen). */
    suspend fun prsIn(sessionId: String): List<ExercisePr> = withContext(Dispatchers.IO) {
        val exercises = db.sessionDao().exercises(sessionId).filter { it.exerciseId != null }
        exercises.distinctBy { it.exerciseId }.flatMap { se ->
            val stats = Analytics.exerciseStats(history(se.exerciseId!!), se.trackingSnapshot)
            stats.prs.filter { it.sessionId == sessionId }.map { ExercisePr(se.exerciseId, se.nameSnapshot, it) }
        }
    }

    /**
     * The Stats grid: weighted lifts trained in the last [weeks] weeks, most-trained first, at most [limit].
     * Only load-and-reps exercises, since e1RM needs both.
     */
    suspend fun overload(weeks: Int = 8, limit: Int = 6): List<io.github.harshaggarwal18.stackup.domain.analytics.OverloadRow> = withContext(Dispatchers.IO) {
        val window = io.github.harshaggarwal18.stackup.domain.analytics.Overload.weeks(today(), weeks)
        val since = window.first().atStartOfDay(time.zone()).toInstant().toEpochMilli()
        loggedExercises.first()
            .filter { it.exercise.tracking == io.github.harshaggarwal18.stackup.data.db.entity.Tracking.WEIGHT_REPS && it.lastAt >= since }
            .sortedByDescending { it.sessions }
            .take(limit * 2)
            .mapNotNull { e ->
                val best = io.github.harshaggarwal18.stackup.domain.analytics.Overload.weeklyBest(history(e.exercise.id))
                io.github.harshaggarwal18.stackup.domain.analytics.Overload.row(e.exercise.id, e.exercise.name, best, window)
            }
            .take(limit)
    }

    suspend fun summary(from: LocalDate, to: LocalDate): PeriodSummary = withContext(Dispatchers.IO) {
        val days = to.toEpochDay() - from.toEpochDay() + 1
        val prevFrom = from.minusDays(days)
        val prevTo = from.minusDays(1)
        val (sessions, exercises, sets) = db.withTransaction { load(from, to) }
        val (prevSessions, prevExercises, prevSets) = db.withTransaction { load(prevFrom, prevTo) }
        val setsBy = sets.groupBy { it.sessionExerciseId }
        val totalMs = sessions.sumOf { s -> s.endedAt?.let { (it - s.startedAt).coerceIn(0, 86_400_000) } ?: 0 }
        val volume = exercises.sumOf { se -> setsBy[se.id].orEmpty().sumOf { Analytics.volumeMgReps(se.trackingSnapshot, se.loadConventionSnapshot, se.implementsSnapshot, it) } }
        val working = sets.count(Analytics::isWorking)
        val muscles = Analytics.muscleSets(exercises, setsBy)
        val prs = ArrayList<ExercisePr>()
        val names = HashMap<String, String>()
        exercises.filter { it.exerciseId != null }.forEach { names[it.exerciseId!!] = it.nameSnapshot }
        val ids = names.keys
        val catalog = db.exerciseDao().byIds(ids.toList()).associateBy { it.id }
        val progress = ArrayList<ProgressLine>()
        val prevBy = prevSets.groupBy { it.sessionExerciseId }
        for (id in ids) {
            val ex = catalog[id] ?: continue
            val stats = Analytics.exerciseStats(history(id), ex.tracking)
            stats.prs.filter { it.localDate >= from.toString() && it.localDate <= to.toString() }
                .forEach { prs += ExercisePr(id, ex.name, it) }
            val now = bestStrength(exercises.filter { it.exerciseId == id }, setsBy)
            if (now != null) progress += ProgressLine(id, ex.name, now, bestStrength(prevExercises.filter { it.exerciseId == id }, prevBy))
        }
        PeriodSummary(from, to, sessions, totalMs, volume, working, muscles, prs, progress.sortedByDescending { it.nowMg }.take(8))
    }

    private fun bestStrength(se: List<SessionExerciseEntity>, setsBy: Map<String, List<SessionSetEntity>>): Long? =
        se.flatMap { e -> setsBy[e.id].orEmpty().filter(Analytics::isWorking).mapNotNull { Analytics.e1rmMg(it.loadMg, it.reps) } }.maxOrNull()

    private suspend fun load(from: LocalDate, to: LocalDate): Triple<List<SessionEntity>, List<SessionExerciseEntity>, List<SessionSetEntity>> {
        val sessions = dao.finishedBetween(from.toString(), to.toString())
        val exercises = sessions.map { it.id }.chunked(500).flatMap { dao.exercisesOf(it) }
        val sets = exercises.map { it.id }.chunked(500).flatMap { dao.completedSetsFor(it) }
        return Triple(sessions, exercises, sets)
    }

    fun today(): LocalDate = java.time.Instant.ofEpochMilli(time.nowMillis()).atZone(time.zone()).toLocalDate()
}
