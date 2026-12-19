package io.github.harshaggarwal18.stackup.ui.workout

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.harshaggarwal18.stackup.AppContainer
import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.RestTimerEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionSetEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionStatus
import io.github.harshaggarwal18.stackup.data.db.entity.SetType
import io.github.harshaggarwal18.stackup.data.repo.FinishSummary
import io.github.harshaggarwal18.stackup.domain.workout.SetMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SetRowUi(val set: SessionSetEntity, val number: Int, val hint: SessionSetEntity?, val last: SessionSetEntity?)

data class ExerciseCardUi(
    val se: SessionExerciseEntity,
    val exercise: ExerciseEntity?,
    val persistentNote: String?,
    val rows: List<SetRowUi>,
    /** Today's working sets against last time's, once both exist. */
    val comparison: io.github.harshaggarwal18.stackup.domain.analytics.Analytics.Comparison? = null,
)

data class WorkoutUi(
    val loaded: Boolean = false,
    val session: SessionEntity? = null,
    val cards: List<ExerciseCardUi> = emptyList(),
    val timer: RestTimerEntity = RestTimerEntity(),
) {
    val editing get() = session?.status == SessionStatus.FINISHED
    val doneSets get() = cards.sumOf { c -> c.rows.count { it.set.completed } }
}

sealed interface WorkoutEvent {
    data class Message(val text: String) : WorkoutEvent
    data class Finished(val summary: FinishSummary) : WorkoutEvent
    data object Discarded : WorkoutEvent
    data object AskNotifications : WorkoutEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutViewModel(private val c: AppContainer, val sessionId: String) : ViewModel() {
    private val repo = c.workouts
    private val dao = c.database.sessionDao()
    /** Every write goes through one lane so edits land in the order they were made. */
    private val writer = Dispatchers.IO.limitedParallelism(1)
    private val lastTime = MutableStateFlow<Map<String, List<SessionSetEntity>>>(emptyMap())
    private val catalog = MutableStateFlow<Map<String, ExerciseEntity>>(emptyMap())
    val events = MutableSharedFlow<WorkoutEvent>(extraBufferCapacity = 8)
    private var askedNotifications = false

    val ui = combine(repo.observe(sessionId), lastTime, catalog, c.database.exerciseDao().observeUserStates(), c.restTimer.state) { snap, last, cat, users, timer ->
        if (snap == null) return@combine WorkoutUi(loaded = true)
        val notes = users.associateBy { it.exerciseId }
        val missing = snap.exercises.mapNotNull { it.exerciseId }.filter { it !in last }
        if (missing.isNotEmpty()) loadMeta(missing)
        WorkoutUi(
            loaded = true, session = snap.session, timer = timer,
            cards = snap.exercises.map { se ->
                val sets = snap.sets[se.id].orEmpty()
                val prev = se.exerciseId?.let { last[it] }.orEmpty()
                var n = 0
                ExerciseCardUi(
                    se, se.exerciseId?.let { cat[it] }, se.exerciseId?.let { notes[it]?.note },
                    sets.mapIndexed { i, s ->
                        if (s.setType != SetType.WARMUP) n++
                        SetRowUi(s, n, SetMath.hint(s, i, sets, prev, se.trackingSnapshot), prev.getOrNull(i))
                    },
                    io.github.harshaggarwal18.stackup.domain.analytics.Analytics.compare(se, sets, prev),
                )
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WorkoutUi())

    private val loading = HashSet<String>()
    private fun loadMeta(ids: List<String>) {
        val fresh = ids.filter { loading.add(it) }
        if (fresh.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val ex = c.database.exerciseDao().byIds(fresh).associateBy { it.id }
            val prev = fresh.associateWith { repo.lastTime(it, sessionId) }
            catalog.update { it + ex }
            lastTime.update { it + prev }
        }
    }

    private fun write(block: suspend () -> Unit) = viewModelScope.launch(writer) { block() }

    fun editSet(id: String, change: (SessionSetEntity) -> SessionSetEntity) = write {
        dao.setById(id)?.let { old -> change(old).takeIf { it != old }?.let { repo.updateSet(it) } }
    }

    fun toggleDone(row: SetRowUi, card: ExerciseCardUi, defaultRestS: Int, alertsOn: Boolean) = write {
        val fresh = dao.setById(row.set.id) ?: return@write
        val done = !fresh.completed
        val saved = repo.setCompleted(fresh, done, row.hint, card.se.trackingSnapshot)
        if (saved == null) { events.emit(WorkoutEvent.Message("Enter ${missingLabel(card)} first")); return@write }
        val session = ui.value.session
        if (done && session?.status == SessionStatus.ACTIVE) {
            val rest = card.se.restS ?: defaultRestS
            if (rest > 0) {
                c.restTimer.start(sessionId, saved.id, rest)
                if (alertsOn && !askedNotifications && !c.restTimer.canNotify()) { askedNotifications = true; events.emit(WorkoutEvent.AskNotifications) }
            }
        }
    }

    private fun missingLabel(card: ExerciseCardUi) = when (SetMath.required(card.se.trackingSnapshot).last()) {
        io.github.harshaggarwal18.stackup.domain.workout.Field.REPS -> "reps"
        io.github.harshaggarwal18.stackup.domain.workout.Field.DURATION -> "a time"
        io.github.harshaggarwal18.stackup.domain.workout.Field.DISTANCE -> "a distance"
        else -> "the weight"
    }

    fun useLast(row: SetRowUi) = row.last?.let { last -> editSet(row.set.id) { SetMath.fillFrom(it.copy(loadMg = null, assistMg = null, reps = null, durationMs = null, distanceMm = null, enteredUnit = null, enteredX100 = null), last) } }
    fun addSet(seId: String) = write { repo.addSet(seId) }
    fun duplicateSet(id: String) = write { repo.duplicateSet(id) }
    fun deleteSet(id: String) = write { repo.deleteSet(id) }
    fun setType(id: String, t: SetType) = editSet(id) { it.copy(setType = t) }
    fun setEffort(id: String, rpeX10: Int?, rir: Int?) = editSet(id) { it.copy(rpeX10 = rpeX10, rir = rir) }
    fun addExercises(ids: List<String>) = write { repo.addExercises(sessionId, ids) }
    fun removeExercise(seId: String) = write { repo.removeExercise(seId) }
    fun move(seId: String, delta: Int) = write { repo.moveExercise(seId, delta) }
    fun superset(seId: String) = write { repo.toggleSuperset(seId) }
    fun exerciseNote(seId: String, note: String) = write { repo.setExerciseNote(seId, note) }
    fun exerciseRest(seId: String, seconds: Int) = write { repo.setExerciseRest(seId, seconds) }
    fun rename(name: String) = write { repo.updateSession(sessionId, name = name) }
    fun sessionNote(note: String) = write { repo.updateSession(sessionId, note = note) }

    fun pauseTimer() = write { c.restTimer.pause() }
    fun resumeTimer() = write { c.restTimer.resume() }
    fun skipTimer() = write { c.restTimer.skip() }
    fun adjustTimer(s: Int) = write { c.restTimer.adjust(s) }
    fun timerDone() = write { c.restTimer.markDone() }

    fun finish() = write {
        c.restTimer.skip()
        repo.finish(sessionId)?.let { events.emit(WorkoutEvent.Finished(it)) }
    }

    fun discard() = write {
        c.restTimer.skip()
        repo.discard(sessionId)
        events.emit(WorkoutEvent.Discarded)
    }
}
