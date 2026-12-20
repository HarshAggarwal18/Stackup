package io.github.harshaggarwal18.stackup.domain.workout

import io.github.harshaggarwal18.stackup.data.db.entity.LoadConvention
import io.github.harshaggarwal18.stackup.data.db.entity.Muscle
import io.github.harshaggarwal18.stackup.data.db.entity.MuscleRole
import io.github.harshaggarwal18.stackup.data.db.entity.SessionExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionSetEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SetType
import io.github.harshaggarwal18.stackup.data.db.entity.Tracking

/** Which inputs a set row shows. */
enum class Field { LOAD, ASSIST, REPS, DURATION, DISTANCE }

object SetMath {
    fun fields(tracking: Tracking, load: LoadConvention): List<Field> = when (tracking) {
        Tracking.WEIGHT_REPS -> listOf(Field.LOAD, Field.REPS)
        Tracking.BODYWEIGHT_REPS -> if (load == LoadConvention.NONE) listOf(Field.REPS) else listOf(Field.LOAD, Field.REPS)
        Tracking.ASSISTED_REPS -> listOf(Field.ASSIST, Field.REPS)
        Tracking.DURATION -> if (load == LoadConvention.NONE) listOf(Field.DURATION) else listOf(Field.LOAD, Field.DURATION)
        Tracking.DISTANCE_DURATION -> listOf(Field.DISTANCE, Field.DURATION)
        Tracking.DISTANCE -> listOf(Field.DISTANCE)
        Tracking.REPS_ONLY -> listOf(Field.REPS)
    }

    /** Fields that must hold a value before a set can count as done. Added load is optional for bodyweight work. */
    fun required(tracking: Tracking): List<Field> = when (tracking) {
        Tracking.WEIGHT_REPS -> listOf(Field.LOAD, Field.REPS)
        Tracking.BODYWEIGHT_REPS, Tracking.REPS_ONLY -> listOf(Field.REPS)
        Tracking.ASSISTED_REPS -> listOf(Field.ASSIST, Field.REPS)
        Tracking.DURATION -> listOf(Field.DURATION)
        Tracking.DISTANCE_DURATION -> listOf(Field.DISTANCE, Field.DURATION)
        Tracking.DISTANCE -> listOf(Field.DISTANCE)
    }

    fun has(set: SessionSetEntity, f: Field): Boolean = when (f) {
        Field.LOAD -> set.loadMg != null
        Field.ASSIST -> set.assistMg != null
        Field.REPS -> set.reps != null
        Field.DURATION -> set.durationMs != null
        Field.DISTANCE -> set.distanceMm != null
    }

    /**
     * The values a row shows greyed out and uses when ticked with empty fields: the planned target first,
     * then the same set last time, then the set above it today. Null when there is nothing to suggest.
     */
    fun hint(set: SessionSetEntity, index: Int, today: List<SessionSetEntity>, lastTime: List<SessionSetEntity>, tracking: Tracking): SessionSetEntity? {
        val t = set.target
        if (t.loadMg != null || t.repsMin != null || t.durationMs != null || t.distanceMm != null) {
            val assisted = tracking == Tracking.ASSISTED_REPS
            return set.copy(
                loadMg = if (assisted) null else t.loadMg, assistMg = if (assisted) t.loadMg else null,
                reps = t.repsMax ?: t.repsMin, durationMs = t.durationMs, distanceMm = t.distanceMm,
                enteredUnit = t.loadUnit, enteredX100 = t.loadX100,
            )
        }
        lastTime.getOrNull(index)?.let { return it }
        return today.getOrNull(index - 1)
    }

    /** Fills only the empty fields of [set] from [hint]. */
    fun fillFrom(set: SessionSetEntity, hint: SessionSetEntity?): SessionSetEntity {
        if (hint == null) return set
        val takeLoad = set.loadMg == null && hint.loadMg != null
        return set.copy(
            loadMg = set.loadMg ?: hint.loadMg,
            enteredUnit = if (takeLoad) hint.enteredUnit else set.enteredUnit,
            enteredX100 = if (takeLoad) hint.enteredX100 else set.enteredX100,
            assistMg = set.assistMg ?: hint.assistMg,
            reps = set.reps ?: hint.reps,
            durationMs = set.durationMs ?: hint.durationMs,
            distanceMm = set.distanceMm ?: hint.distanceMm,
        )
    }

    /**
     * Weighted volume of one set in milligram-reps: load x reps (x2 when both hands hold a dumbbell).
     * Warm-ups, unfinished sets, assisted work and bodyweight reps without added load are excluded.
     * Bodyweight sets with added load count only the added load. See docs/ANALYTICS.md.
     */
    fun volumeMgReps(se: SessionExerciseEntity, set: SessionSetEntity): Long {
        if (!set.completed || set.setType == SetType.WARMUP) return 0
        val load = set.loadMg ?: return 0
        val reps = set.reps ?: return 0
        val countsLoad = when (se.trackingSnapshot) {
            Tracking.WEIGHT_REPS -> true
            Tracking.BODYWEIGHT_REPS -> se.loadConventionSnapshot == LoadConvention.BODYWEIGHT_PLUS
            else -> false
        }
        if (!countsLoad) return 0
        val implements = if (se.loadConventionSnapshot == LoadConvention.PER_IMPLEMENT) se.implementsSnapshot.coerceAtLeast(1) else 1
        return load * reps * implements
    }

    /** A completed working set (not a warm-up). The unit for muscle set counts and PRs. */
    fun isWorkingSet(set: SessionSetEntity) = set.completed && set.setType != SetType.WARMUP

    fun encodeMuscles(primary: List<Muscle>, secondary: List<Muscle>): String =
        (primary.map { "${it.name}:P" } + secondary.map { "${it.name}:S" }).joinToString(",")

    fun decodeMuscles(s: String): List<Pair<Muscle, MuscleRole>> = s.split(',').mapNotNull { part ->
        val (m, r) = part.split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
        val muscle = Muscle.entries.firstOrNull { it.name == m } ?: return@mapNotNull null
        muscle to if (r == "P") MuscleRole.PRIMARY else MuscleRole.SECONDARY
    }
}

/** Today's finished set against the same set last time: the first thing that changed, load before reps. */
sealed interface SetChange {
    data class Load(val deltaMg: Long) : SetChange
    /** Less assistance is better, so a negative delta reads as progress. */
    data class Assist(val deltaMg: Long) : SetChange
    data class Reps(val delta: Int) : SetChange
    data class Time(val deltaMs: Long) : SetChange
    data class Distance(val deltaMm: Long) : SetChange
    data object Same : SetChange

    val better: Boolean? get() = when (this) {
        is Load -> deltaMg > 0
        is Assist -> deltaMg < 0
        is Reps -> delta > 0
        is Time -> deltaMs > 0
        is Distance -> deltaMm > 0
        Same -> null
    }

    companion object {
        fun of(today: io.github.harshaggarwal18.stackup.data.db.entity.SessionSetEntity, last: io.github.harshaggarwal18.stackup.data.db.entity.SessionSetEntity?): SetChange? {
            if (last == null || !today.completed) return null
            fun d(a: Long?, b: Long?) = if (a != null && b != null && a != b) a - b else null
            d(today.loadMg, last.loadMg)?.let { return Load(it) }
            d(today.assistMg, last.assistMg)?.let { return Assist(it) }
            d(today.reps?.toLong(), last.reps?.toLong())?.let { return Reps(it.toInt()) }
            d(today.durationMs, last.durationMs)?.let { return Time(it) }
            d(today.distanceMm, last.distanceMm)?.let { return Distance(it) }
            return Same
        }
    }
}
