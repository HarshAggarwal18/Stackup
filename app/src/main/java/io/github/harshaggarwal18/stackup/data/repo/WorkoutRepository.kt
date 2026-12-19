package io.github.harshaggarwal18.stackup.data.repo

import androidx.room.withTransaction
import io.github.harshaggarwal18.stackup.core.Ids
import io.github.harshaggarwal18.stackup.core.LocalDates
import io.github.harshaggarwal18.stackup.core.TimeSource
import io.github.harshaggarwal18.stackup.data.db.StackUpDatabase
import io.github.harshaggarwal18.stackup.data.db.dao.StartResult
import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.MuscleRole
import io.github.harshaggarwal18.stackup.data.db.entity.RoutineTint
import io.github.harshaggarwal18.stackup.data.db.entity.SessionEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionSetEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionStatus
import io.github.harshaggarwal18.stackup.data.db.entity.SetTarget
import io.github.harshaggarwal18.stackup.domain.workout.SetMath
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.ExperimentalCoroutinesApi

data class WorkoutSnapshot(
    val session: SessionEntity,
    val exercises: List<SessionExerciseEntity>,
    val sets: Map<String, List<SessionSetEntity>>,
)

data class FinishSummary(val session: SessionEntity, val exercises: Int, val sets: Int, val volumeMgReps: Long, val canUpdateRoutine: Boolean)

class WorkoutRepository(private val db: StackUpDatabase, private val time: TimeSource) {
    private val dao = db.sessionDao()
    private val exerciseDao = db.exerciseDao()
    private val routineDao = db.routineDao()

    val active: Flow<SessionEntity?> = dao.observeActive()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observe(sessionId: String): Flow<WorkoutSnapshot?> = dao.observeById(sessionId).flatMapLatest { s ->
        if (s == null) flowOf(null)
        else combine(dao.observeExercises(sessionId), dao.observeSets(sessionId)) { ex, sets ->
            WorkoutSnapshot(s, ex, sets.groupBy { it.sessionExerciseId })
        }
    }

    private fun newSession(token: String, name: String, routineId: String?): SessionEntity {
        val now = time.nowMillis()
        val zone = time.zone()
        return SessionEntity(
            id = Ids.newId(now), clientToken = token, routineId = routineId, name = name, status = SessionStatus.ACTIVE,
            startedAt = now, zoneId = zone.id, localDate = LocalDates.of(now, zone), createdAt = now, updatedAt = now,
        )
    }

    private suspend fun snapshot(sessionId: String, e: ExerciseEntity, position: Int, restS: Int?, note: String? = null, superset: String? = null): SessionExerciseEntity {
        val m = exerciseDao.muscles(e.id)
        val user = exerciseDao.userState(e.id)
        return SessionExerciseEntity(
            id = Ids.newId(), sessionId = sessionId, exerciseId = e.id, nameSnapshot = e.name, trackingSnapshot = e.tracking,
            loadConventionSnapshot = e.loadConvention, implementsSnapshot = e.implements,
            musclesSnapshot = SetMath.encodeMuscles(m.filter { it.role == MuscleRole.PRIMARY }.map { it.muscle }, m.filter { it.role == MuscleRole.SECONDARY }.map { it.muscle }),
            countsForMuscleSetsSnapshot = e.countsForMuscleSets, position = position, supersetKey = superset,
            restS = user?.restS ?: restS ?: e.defaultRestS, note = note,
        )
    }

    suspend fun startEmpty(token: String): StartResult = dao.start(newSession(token, "Workout", null), emptyList(), emptyList())

    suspend fun startRoutine(routineId: String, token: String): StartResult? {
        dao.byClientToken(token)?.let { return StartResult.AlreadyStarted(it) }
        val r = routineDao.byId(routineId) ?: return null
        val s = newSession(token, r.name, r.id)
        val rows = routineDao.exercises(routineId)
        val targets = routineDao.sets(routineId).groupBy { it.routineExerciseId }
        val ex = exerciseDao.byIds(rows.map { it.exerciseId }).associateBy { it.id }
        val exercises = ArrayList<SessionExerciseEntity>()
        val sets = ArrayList<SessionSetEntity>()
        rows.forEach { re ->
            val e = ex[re.exerciseId] ?: return@forEach
            val se = snapshot(s.id, e, exercises.size, re.restS, re.note, re.supersetKey)
            exercises += se
            val t = targets[re.id].orEmpty().sortedBy { it.position }
            (if (t.isEmpty()) listOf(null) else t).forEachIndexed { i, rs ->
                sets += SessionSetEntity(Ids.newId(), se.id, i, setType = rs?.setType ?: io.github.harshaggarwal18.stackup.data.db.entity.SetType.NORMAL, target = rs?.target ?: SetTarget())
            }
        }
        return dao.start(s, exercises, sets)
    }

    /** Starts a new workout with the same exercises and set count as [sessionId]; its results become today's targets. */
    suspend fun repeat(sessionId: String, token: String): StartResult? {
        dao.byClientToken(token)?.let { return StartResult.AlreadyStarted(it) }
        val old = dao.byId(sessionId) ?: return null
        val s = newSession(token, old.name, old.routineId)
        val oldEx = dao.exercises(sessionId)
        val oldSets = dao.setsOfSession(sessionId).groupBy { it.sessionExerciseId }
        val exercises = ArrayList<SessionExerciseEntity>()
        val sets = ArrayList<SessionSetEntity>()
        oldEx.forEach { o ->
            val e = o.exerciseId?.let { exerciseDao.getById(it) } ?: return@forEach
            val se = snapshot(s.id, e, exercises.size, o.restS, null, o.supersetKey)
            exercises += se
            val prior = oldSets[o.id].orEmpty().filter { it.completed }.ifEmpty { oldSets[o.id].orEmpty() }
            (prior.ifEmpty { listOf(null) }).forEachIndexed { i, p ->
                sets += SessionSetEntity(Ids.newId(), se.id, i, setType = p?.setType ?: io.github.harshaggarwal18.stackup.data.db.entity.SetType.NORMAL, target = p?.asTarget() ?: SetTarget())
            }
        }
        return dao.start(s, exercises, sets)
    }

    suspend fun addExercises(sessionId: String, exerciseIds: List<String>) = db.withTransaction {
        var pos = dao.exercises(sessionId).size
        val byId = exerciseDao.byIds(exerciseIds).associateBy { it.id }
        exerciseIds.mapNotNull { byId[it] }.forEach { e ->
            val se = snapshot(sessionId, e, pos++, null)
            dao.upsertExercise(se)
            dao.upsertSet(SessionSetEntity(Ids.newId(), se.id, 0))
        }
        touch(sessionId)
    }

    suspend fun addSet(sessionExerciseId: String): String {
        val existing = dao.sets(sessionExerciseId)
        val last = existing.lastOrNull()
        val id = Ids.newId()
        dao.upsertSet(SessionSetEntity(id, sessionExerciseId, existing.size, setType = if (last?.setType == io.github.harshaggarwal18.stackup.data.db.entity.SetType.WARMUP) io.github.harshaggarwal18.stackup.data.db.entity.SetType.NORMAL else last?.setType ?: io.github.harshaggarwal18.stackup.data.db.entity.SetType.NORMAL))
        return id
    }

    suspend fun duplicateSet(setId: String) = db.withTransaction {
        val s = dao.setById(setId) ?: return@withTransaction
        val all = dao.sets(s.sessionExerciseId)
        all.filter { it.position > s.position }.forEach { dao.setSetPosition(it.id, it.position + 1) }
        dao.upsertSet(s.copy(id = Ids.newId(), position = s.position + 1, completed = false, completedAt = null))
    }

    suspend fun updateSet(set: SessionSetEntity) = dao.upsertSet(set)

    /** Ticks or unticks a set. Empty fields are filled from [hint] when ticking. Returns the saved set, or null if it lacks required values. */
    suspend fun setCompleted(set: SessionSetEntity, done: Boolean, hint: SessionSetEntity?, tracking: io.github.harshaggarwal18.stackup.data.db.entity.Tracking): SessionSetEntity? {
        val saved = if (done) {
            val filled = SetMath.fillFrom(set, hint)
            if (SetMath.required(tracking).any { !SetMath.has(filled, it) }) return null
            filled.copy(completed = true, completedAt = time.nowMillis())
        } else set.copy(completed = false, completedAt = null)
        dao.upsertSet(saved)
        return saved
    }

    suspend fun deleteSet(setId: String) = db.withTransaction {
        val s = dao.setById(setId) ?: return@withTransaction
        dao.deleteSet(setId)
        dao.sets(s.sessionExerciseId).forEachIndexed { i, x -> if (x.position != i) dao.setSetPosition(x.id, i) }
    }

    suspend fun removeExercise(sessionExerciseId: String) = db.withTransaction {
        val se = dao.exerciseById(sessionExerciseId) ?: return@withTransaction
        dao.deleteExercise(sessionExerciseId)
        renumber(se.sessionId)
    }

    suspend fun moveExercise(sessionExerciseId: String, delta: Int) = db.withTransaction {
        val se = dao.exerciseById(sessionExerciseId) ?: return@withTransaction
        val list = dao.exercises(se.sessionId).toMutableList()
        val i = list.indexOfFirst { it.id == sessionExerciseId }
        val j = (i + delta).coerceIn(0, list.lastIndex)
        if (i == j) return@withTransaction
        list.add(j, list.removeAt(i))
        list.forEachIndexed { k, x -> if (x.position != k) dao.setExercisePosition(x.id, k) }
    }

    /** Links this exercise with the next one as a superset, or unlinks it. */
    suspend fun toggleSuperset(sessionExerciseId: String) = db.withTransaction {
        val se = dao.exerciseById(sessionExerciseId) ?: return@withTransaction
        val list = dao.exercises(se.sessionId)
        val i = list.indexOfFirst { it.id == sessionExerciseId }
        val next = list.getOrNull(i + 1) ?: return@withTransaction
        if (se.supersetKey != null && se.supersetKey == next.supersetKey) {
            dao.upsertExercise(next.copy(supersetKey = null))
            if (list.getOrNull(i - 1)?.supersetKey != se.supersetKey) dao.upsertExercise(se.copy(supersetKey = null))
        } else {
            val key = se.supersetKey ?: next.supersetKey ?: Ids.newId()
            dao.upsertExercise(se.copy(supersetKey = key))
            dao.upsertExercise(next.copy(supersetKey = key))
        }
    }

    suspend fun setExerciseNote(sessionExerciseId: String, note: String?) {
        val se = dao.exerciseById(sessionExerciseId) ?: return
        dao.upsertExercise(se.copy(note = note?.trim()?.takeIf { it.isNotEmpty() }))
    }

    suspend fun setExerciseRest(sessionExerciseId: String, seconds: Int) {
        val se = dao.exerciseById(sessionExerciseId) ?: return
        dao.upsertExercise(se.copy(restS = seconds))
    }

    suspend fun updateSession(sessionId: String, name: String? = null, note: String? = null) {
        val s = dao.byId(sessionId) ?: return
        dao.updateSession(s.copy(name = name?.trim()?.takeIf { it.isNotEmpty() }?.take(60) ?: s.name, note = note?.trim()?.takeIf { it.isNotEmpty() } ?: if (note != null) null else s.note, updatedAt = time.nowMillis()))
    }

    suspend fun finish(sessionId: String): FinishSummary? {
        val done = dao.finish(sessionId, time.nowMillis()) ?: return null
        val ex = dao.exercises(sessionId)
        val sets = dao.setsOfSession(sessionId)
        val byEx = ex.associateBy { it.id }
        val usedIds = ex.mapNotNull { it.exerciseId }
        exerciseDao.markUsed(usedIds, done.endedAt ?: done.startedAt)
        val volume = sets.sumOf { s -> byEx[s.sessionExerciseId]?.let { SetMath.volumeMgReps(it, s) } ?: 0L }
        return FinishSummary(done, ex.size, sets.count { it.completed }, volume, done.routineId != null && routineDao.byId(done.routineId) != null)
    }

    suspend fun discard(sessionId: String) = dao.discard(sessionId, time.nowMillis())

    suspend fun delete(sessionId: String) = dao.deleteSession(sessionId)

    suspend fun lastTime(exerciseId: String, excludeSessionId: String) = dao.lastFinishedSets(exerciseId, excludeSessionId)

    /** Deliberate "update routine": replaces the routine's exercises and targets with what was done in [sessionId]. */
    suspend fun updateRoutineFromSession(sessionId: String): Boolean {
        val s = dao.byId(sessionId) ?: return false
        val r = s.routineId?.let { routineDao.byId(it) } ?: return false
        saveRoutine(sessionId, r.copy(updatedAt = time.nowMillis()))
        return true
    }

    suspend fun saveAsRoutine(sessionId: String, name: String): String {
        val now = time.nowMillis()
        val r = io.github.harshaggarwal18.stackup.data.db.entity.RoutineEntity(
            id = Ids.newId(), name = name.trim().ifEmpty { "My routine" }.take(60), tint = RoutineTint.TEAL,
            position = routineDao.nextPosition(), createdAt = now, updatedAt = now,
        )
        saveRoutine(sessionId, r)
        return r.id
    }

    private suspend fun saveRoutine(sessionId: String, r: io.github.harshaggarwal18.stackup.data.db.entity.RoutineEntity) {
        val ex = dao.exercises(sessionId).filter { it.exerciseId != null && exerciseDao.getById(it.exerciseId) != null }
        val sets = dao.setsOfSession(sessionId).groupBy { it.sessionExerciseId }
        val rows = ex.mapIndexed { i, se ->
            io.github.harshaggarwal18.stackup.data.db.entity.RoutineExerciseEntity(Ids.newId(), r.id, se.exerciseId!!, i, se.supersetKey, se.restS, null)
        }
        val rsets = ex.zip(rows).flatMap { (se, row) ->
            val done = sets[se.id].orEmpty().filter { it.completed }.ifEmpty { sets[se.id].orEmpty() }
            done.mapIndexed { i, x -> io.github.harshaggarwal18.stackup.data.db.entity.RoutineSetEntity(Ids.newId(), row.id, i, x.setType, x.asTarget()) }
        }
        routineDao.replaceContent(r, rows, rsets)
    }

    private suspend fun renumber(sessionId: String) =
        dao.exercises(sessionId).forEachIndexed { i, x -> if (x.position != i) dao.setExercisePosition(x.id, i) }

    private suspend fun touch(sessionId: String) {
        dao.byId(sessionId)?.let { dao.updateSession(it.copy(updatedAt = time.nowMillis())) }
    }
}

/** A logged set as a target for next time: exact reps and load, nothing invented. */
fun SessionSetEntity.asTarget() = SetTarget(
    repsMin = reps, repsMax = reps, loadMg = loadMg ?: assistMg, loadUnit = enteredUnit, loadX100 = enteredX100,
    durationMs = durationMs, distanceMm = distanceMm, rpeX10 = rpeX10, rir = rir,
)
