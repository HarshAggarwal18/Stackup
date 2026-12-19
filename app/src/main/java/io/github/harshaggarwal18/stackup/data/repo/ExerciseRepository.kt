package io.github.harshaggarwal18.stackup.data.repo

import io.github.harshaggarwal18.stackup.core.Ids
import io.github.harshaggarwal18.stackup.core.TimeSource
import io.github.harshaggarwal18.stackup.data.db.StackUpDatabase
import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseMuscleEntity
import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseSource
import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseUserEntity
import io.github.harshaggarwal18.stackup.data.db.entity.LoadConvention
import io.github.harshaggarwal18.stackup.data.db.entity.Muscle
import io.github.harshaggarwal18.stackup.data.db.entity.MuscleRole
import io.github.harshaggarwal18.stackup.data.db.entity.Tracking
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class LibraryItem(
    val exercise: ExerciseEntity,
    val primary: List<Muscle>,
    val secondary: List<Muscle>,
    val favorite: Boolean,
    val lastUsedAt: Long?,
    val useCount: Int,
) {
    val id get() = exercise.id
}

data class CustomExerciseInput(
    val name: String,
    val group: String,
    val equipment: String,
    val tracking: Tracking,
    val load: LoadConvention,
    val implements: Int,
    val primary: List<Muscle>,
    val secondary: List<Muscle>,
)

class ExerciseRepository(private val db: StackUpDatabase, private val time: TimeSource) {
    private val dao = db.exerciseDao()

    val library: Flow<List<LibraryItem>> = combine(dao.observeActive(), dao.observeActiveMuscles(), dao.observeUserStates()) { ex, mus, users ->
        val byEx = mus.groupBy { it.exerciseId }
        val user = users.associateBy { it.exerciseId }
        ex.map { e ->
            val m = byEx[e.id].orEmpty()
            val u = user[e.id]
            LibraryItem(
                e, m.filter { it.role == MuscleRole.PRIMARY }.map { it.muscle }, m.filter { it.role == MuscleRole.SECONDARY }.map { it.muscle },
                u?.favorite == true, u?.lastUsedAt, u?.useCount ?: 0,
            )
        }
    }

    fun observe(id: String) = dao.observeById(id)
    fun observeUser(id: String) = dao.observeUserState(id)
    suspend fun get(id: String) = dao.getById(id)
    suspend fun muscles(id: String) = dao.muscles(id)
    suspend fun aliases(id: String) = dao.aliases(id)

    /** Ids matching [query], or null when the query is blank (no filtering by text). */
    suspend fun searchIds(query: String): Set<String>? = SearchQuery.fts(query)?.let { dao.searchIds(it).toSet() }

    suspend fun toggleFavorite(id: String) {
        val s = dao.userState(id) ?: ExerciseUserEntity(id)
        dao.upsertUser(s.copy(favorite = !s.favorite))
    }

    suspend fun setNote(id: String, note: String?) {
        val s = dao.userState(id) ?: ExerciseUserEntity(id)
        dao.upsertUser(s.copy(note = note?.trim()?.takeIf { it.isNotEmpty() }))
    }

    suspend fun setRest(id: String, seconds: Int?) {
        val s = dao.userState(id) ?: ExerciseUserEntity(id)
        dao.upsertUser(s.copy(restS = seconds))
    }

    suspend fun createCustom(input: CustomExerciseInput): String {
        val name = input.name.trim()
        require(name.isNotEmpty() && name.length <= 80) { "Name must be 1-80 characters" }
        val now = time.nowMillis()
        val id = Ids.newId()
        val e = ExerciseEntity(
            id = id, name = name, groupKey = input.group, equipment = input.equipment, tracking = input.tracking,
            loadConvention = input.load, implements = input.implements.coerceIn(1, 2), countsForMuscleSets = input.primary.isNotEmpty(),
            source = ExerciseSource.USER, isCustom = true, createdAt = now, updatedAt = now,
        )
        val muscles = input.primary.distinct().map { ExerciseMuscleEntity(id, it, MuscleRole.PRIMARY) } +
            (input.secondary.distinct() - input.primary.toSet()).map { ExerciseMuscleEntity(id, it, MuscleRole.SECONDARY) }
        dao.writeFull(e, emptyList(), muscles)
        return id
    }

    companion object {
        /** Search ranking: name starts with the query, then a word in the name does, then anything else (aliases). */
        fun rank(items: List<LibraryItem>, query: String): List<LibraryItem> {
            val q = SearchQuery.fold(query.trim())
            if (q.isEmpty()) return items.sortedBy { it.exercise.name.lowercase() }
            return items.sortedWith(
                compareBy<LibraryItem>(
                    { SearchQuery.fold(it.exercise.name).let { n -> if (n.startsWith(q)) 0 else if (n.contains(" $q") || n.contains("($q")) 1 else 2 } },
                    { -it.useCount },
                    { it.exercise.name.lowercase() },
                ),
            )
        }
    }
}
