package io.github.harshaggarwal18.stackup.data.repo

import androidx.room.withTransaction
import io.github.harshaggarwal18.stackup.core.Ids
import io.github.harshaggarwal18.stackup.core.TimeSource
import io.github.harshaggarwal18.stackup.data.db.StackUpDatabase
import io.github.harshaggarwal18.stackup.data.db.entity.LoadConvention
import io.github.harshaggarwal18.stackup.data.db.entity.RoutineEntity
import io.github.harshaggarwal18.stackup.data.db.entity.RoutineExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.RoutineSetEntity
import io.github.harshaggarwal18.stackup.data.db.entity.RoutineTint
import io.github.harshaggarwal18.stackup.data.db.entity.SetTarget
import io.github.harshaggarwal18.stackup.data.db.entity.SetType
import io.github.harshaggarwal18.stackup.data.db.entity.Tracking
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class RoutineSummary(val routine: RoutineEntity, val exerciseNames: List<String>)

data class RoutineSetDraft(val id: String = Ids.newId(), val setType: SetType = SetType.NORMAL, val target: SetTarget = SetTarget())

data class RoutineExerciseDraft(
    val id: String = Ids.newId(),
    val exerciseId: String,
    val name: String,
    val tracking: Tracking,
    val load: LoadConvention,
    val imageKey: String?,
    val restS: Int? = null,
    val note: String? = null,
    val supersetKey: String? = null,
    val sets: List<RoutineSetDraft> = List(3) { RoutineSetDraft() },
)

data class RoutineDraft(
    val id: String? = null,
    val name: String = "",
    val note: String? = null,
    val tint: RoutineTint = RoutineTint.TEAL,
    val exercises: List<RoutineExerciseDraft> = emptyList(),
)

class RoutineRepository(private val db: StackUpDatabase, private val time: TimeSource) {
    private val dao = db.routineDao()
    private val exercises = db.exerciseDao()

    val routines: Flow<List<RoutineSummary>> = combine(dao.observeAll(), dao.observeExerciseNames()) { rs, names ->
        val byRoutine = names.groupBy({ it.routineId }, { it.name })
        rs.map { RoutineSummary(it, byRoutine[it.id].orEmpty()) }
    }

    suspend fun load(id: String): RoutineDraft? {
        val r = dao.byId(id) ?: return null
        val rows = dao.exercises(id)
        val sets = dao.sets(id).groupBy { it.routineExerciseId }
        val ex = exercises.byIds(rows.map { it.exerciseId }).associateBy { it.id }
        return RoutineDraft(
            id = r.id, name = r.name, note = r.note, tint = r.tint,
            exercises = rows.mapNotNull { re ->
                val e = ex[re.exerciseId] ?: return@mapNotNull null
                RoutineExerciseDraft(
                    re.id, e.id, e.name, e.tracking, e.loadConvention, e.imageKey, re.restS, re.note, re.supersetKey,
                    sets[re.id].orEmpty().sortedBy { it.position }.map { RoutineSetDraft(it.id, it.setType, it.target) },
                )
            },
        )
    }

    /** Saves the whole routine in one transaction. Returns its id. */
    suspend fun save(draft: RoutineDraft): String {
        val name = draft.name.trim()
        require(name.isNotEmpty() && name.length <= 60) { "Give the routine a name (up to 60 characters)" }
        val now = time.nowMillis()
        val existing = draft.id?.let { dao.byId(it) }
        val id = existing?.id ?: Ids.newId()
        val routine = RoutineEntity(
            id = id, name = name, note = draft.note?.trim()?.takeIf { it.isNotEmpty() }, tint = draft.tint,
            position = existing?.position ?: dao.nextPosition(), createdAt = existing?.createdAt ?: now, updatedAt = now,
        )
        val rows = draft.exercises.mapIndexed { i, e ->
            RoutineExerciseEntity(e.id, id, e.exerciseId, i, e.supersetKey, e.restS, e.note?.trim()?.takeIf { it.isNotEmpty() })
        }
        val sets = draft.exercises.flatMap { e -> e.sets.mapIndexed { i, s -> RoutineSetEntity(s.id, e.id, i, s.setType, s.target) } }
        dao.replaceContent(routine, rows, sets)
        return id
    }

    suspend fun duplicate(id: String): String? {
        val d = load(id) ?: return null
        return save(
            d.copy(
                id = null, name = (d.name + " copy").take(60),
                exercises = d.exercises.map { e -> e.copy(id = Ids.newId(), sets = e.sets.map { it.copy(id = Ids.newId()) }) },
            ),
        )
    }

    suspend fun delete(id: String) = dao.delete(id)

    suspend fun reorder(ids: List<String>) = db.withTransaction { dao.reorder(ids) }
}
