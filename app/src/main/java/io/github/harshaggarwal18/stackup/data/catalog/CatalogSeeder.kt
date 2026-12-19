package io.github.harshaggarwal18.stackup.data.catalog

import android.content.Context
import androidx.room.withTransaction
import io.github.harshaggarwal18.stackup.data.db.StackUpDatabase
import io.github.harshaggarwal18.stackup.data.db.entity.AppMetaEntity
import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseMuscleEntity
import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseSource
import io.github.harshaggarwal18.stackup.data.db.entity.LoadConvention
import io.github.harshaggarwal18.stackup.data.db.entity.Muscle
import io.github.harshaggarwal18.stackup.data.db.entity.MuscleRole
import io.github.harshaggarwal18.stackup.data.db.entity.Tracking
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class CatalogFile(val version: Int, val exercises: List<CatalogExercise>)

@Serializable
data class CatalogExercise(
    val id: String,
    val name: String,
    val group: String,
    val equipment: String,
    val tracking: Tracking,
    val load: LoadConvention,
    val implements: Int = 1,
    val counts: Boolean = true,
    val primary: List<Muscle> = emptyList(),
    val secondary: List<Muscle> = emptyList(),
    val rest: Int? = null,
    val aliases: List<String> = emptyList(),
    val caution: String? = null,
    val image: String? = null,
    val imageB: String? = null,
)

/**
 * Brings the bundled catalog into the database. Runs once per catalog version.
 * Only rows whose source is not USER are written; favourites, notes and custom exercises are never touched.
 * Seeded rows that left the catalog are archived, never deleted, so history and routines keep working.
 */
class CatalogSeeder(private val db: StackUpDatabase, private val read: () -> String) {
    constructor(context: Context, db: StackUpDatabase) :
        this(db, { context.assets.open(ASSET).bufferedReader().use { it.readText() } })

    suspend fun seedIfNeeded(now: Long): Boolean {
        val meta = db.metaDao()
        val file = json.decodeFromString(CatalogFile.serializer(), read())
        val current = meta.get(KEY)?.toIntOrNull() ?: 0
        if (current >= file.version) return false
        val dao = db.exerciseDao()
        db.withTransaction {
            for (e in file.exercises) {
                val existing = dao.getById(e.id)
                check(existing == null || existing.source != ExerciseSource.USER) { "catalog id ${e.id} clashes with a custom exercise" }
                val entity = ExerciseEntity(
                    id = e.id, name = e.name, groupKey = e.group, equipment = e.equipment, tracking = e.tracking,
                    loadConvention = e.load, implements = e.implements, countsForMuscleSets = e.counts, caution = e.caution,
                    imageKey = e.image, imageBKey = e.imageB, source = ExerciseSource.STACKUP, license = "Apache-2.0",
                    defaultRestS = e.rest, seedVersion = file.version, createdAt = existing?.createdAt ?: now, updatedAt = now,
                )
                val muscles = e.primary.map { ExerciseMuscleEntity(e.id, it, MuscleRole.PRIMARY) } +
                    e.secondary.map { ExerciseMuscleEntity(e.id, it, MuscleRole.SECONDARY) }
                dao.writeFull(entity, e.aliases, muscles)
            }
            val gone = dao.seededIds().toSet() - file.exercises.map { it.id }.toSet()
            if (gone.isNotEmpty()) dao.archive(gone.toList(), now)
            meta.put(AppMetaEntity(KEY, file.version.toString()))
        }
        return true
    }

    companion object {
        const val ASSET = "catalog/exercises.json"
        const val KEY = "catalog_version"
        private val json = Json { ignoreUnknownKeys = true }
    }
}
