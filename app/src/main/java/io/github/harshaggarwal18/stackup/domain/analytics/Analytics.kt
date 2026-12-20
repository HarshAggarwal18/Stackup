package io.github.harshaggarwal18.stackup.domain.analytics

import io.github.harshaggarwal18.stackup.data.db.entity.LoadConvention
import io.github.harshaggarwal18.stackup.data.db.entity.Muscle
import io.github.harshaggarwal18.stackup.data.db.entity.MuscleRole
import io.github.harshaggarwal18.stackup.data.db.entity.SessionExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionSetEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SetType
import io.github.harshaggarwal18.stackup.data.db.entity.Tracking
import io.github.harshaggarwal18.stackup.domain.workout.SetMath
import kotlin.math.roundToLong

/** One completed set of one exercise with the session facts the maths needs. Oldest first. */
data class HistorySet(
    val sessionId: String,
    val localDate: String,
    val startedAt: Long,
    val tracking: Tracking,
    val load: LoadConvention,
    val implements: Int,
    val set: SessionSetEntity,
)

/** What a record measures. "Lower is better" only for pace and assistance. */
enum class RecordKind(val title: String, val lowerIsBetter: Boolean = false, val perSession: Boolean = false) {
    HEAVIEST("Heaviest weight"),
    E1RM("Best estimated 1-rep max"),
    MOST_REPS("Most reps in a set"),
    SET_VOLUME("Best set volume"),
    SESSION_VOLUME("Best workout volume", perSession = true),
    ADDED_LOAD("Most added weight"),
    LEAST_ASSIST("Least assistance", lowerIsBetter = true),
    LONGEST_TIME("Longest time"),
    LONGEST_DISTANCE("Longest distance"),
    FASTEST_PACE("Fastest pace", lowerIsBetter = true),
    SESSION_DISTANCE("Most distance in a workout", perSession = true),
    SESSION_REPS("Most reps in a workout", perSession = true),
}

data class Record(val kind: RecordKind, val value: Long, val sessionId: String, val setId: String?, val localDate: String)

/** A set (or workout) that beat every earlier completed eligible one. [previous] is the record it beat. */
data class PrEvent(val kind: RecordKind, val value: Long, val previous: Long, val sessionId: String, val setId: String?, val localDate: String)

/** One workout's numbers for one exercise, for charts. Null means "does not apply or not logged". */
data class SessionPoint(
    val sessionId: String,
    val localDate: String,
    val startedAt: Long,
    val workingSets: Int,
    val topLoadMg: Long?,
    val bestE1rmMg: Long?,
    val volumeMgReps: Long,
    val totalReps: Int,
    val bestReps: Int?,
    val longestMs: Long?,
    val distanceMm: Long,
    val longestDistanceMm: Long?,
    val durationMs: Long,
    val bestPaceMsPerKm: Long?,
)

data class ExerciseStats(val records: List<Record>, val prs: List<PrEvent>, val sessions: List<SessionPoint>) {
    val prSetIds: Set<String> get() = prs.mapNotNull { it.setId }.toSet()
    companion object { val EMPTY = ExerciseStats(emptyList(), emptyList(), emptyList()) }
}

/**
 * All analytics rules in one place (docs/ANALYTICS.md):
 * - Only completed sets count. Warm-ups are left out of volume, records and muscle sets; drop and failure sets count.
 * - Weighted volume = load x reps (x2 for a per-dumbbell load with two dumbbells). Assistance is never volume.
 * - e1RM (Epley) = load x (1 + reps/30) for 2-12 reps; a single uses the load itself; more than 12 reps gives no estimate.
 * - A record is a PR only when it beats an earlier workout's best. The first workout sets the baseline.
 */
object Analytics {
    const val E1RM_MAX_REPS = 12

    fun e1rmMg(loadMg: Long?, reps: Int?): Long? {
        if (loadMg == null || reps == null || loadMg <= 0 || reps <= 0 || reps > E1RM_MAX_REPS) return null
        if (reps == 1) return loadMg
        return (loadMg * (1.0 + reps / 30.0)).roundToLong()
    }

    fun isWorking(set: SessionSetEntity) = set.completed && set.setType != SetType.WARMUP

    /** ms per km, only when both distance and time are real. */
    fun paceMsPerKm(distanceMm: Long?, durationMs: Long?): Long? {
        if (distanceMm == null || durationMs == null || distanceMm <= 0 || durationMs <= 0) return null
        return (durationMs.toDouble() * 1_000_000.0 / distanceMm).roundToLong()
    }

    /** km/h x 100, only when both distance and time are real. */
    fun speedKmhX100(distanceMm: Long?, durationMs: Long?): Long? {
        if (distanceMm == null || durationMs == null || distanceMm <= 0 || durationMs <= 0) return null
        return (distanceMm / 1_000_000.0 / (durationMs / 3_600_000.0) * 100).roundToLong()
    }

    fun volumeMgReps(tracking: Tracking, load: LoadConvention, implements: Int, set: SessionSetEntity): Long {
        if (!isWorking(set)) return 0
        val l = set.loadMg ?: return 0
        val r = set.reps ?: return 0
        val counts = tracking == Tracking.WEIGHT_REPS || (tracking == Tracking.BODYWEIGHT_REPS && load == LoadConvention.BODYWEIGHT_PLUS)
        if (!counts || l <= 0 || r <= 0) return 0
        val n = if (load == LoadConvention.PER_IMPLEMENT) implements.coerceAtLeast(1) else 1
        return l * r * n
    }

    /** The record kinds that make sense for a tracking type. */
    fun kindsFor(tracking: Tracking): List<RecordKind> = when (tracking) {
        Tracking.WEIGHT_REPS -> listOf(RecordKind.HEAVIEST, RecordKind.E1RM, RecordKind.MOST_REPS, RecordKind.SET_VOLUME, RecordKind.SESSION_VOLUME)
        Tracking.BODYWEIGHT_REPS -> listOf(RecordKind.MOST_REPS, RecordKind.ADDED_LOAD, RecordKind.SESSION_REPS)
        Tracking.ASSISTED_REPS -> listOf(RecordKind.MOST_REPS, RecordKind.LEAST_ASSIST)
        Tracking.DURATION -> listOf(RecordKind.LONGEST_TIME, RecordKind.ADDED_LOAD)
        Tracking.DISTANCE_DURATION -> listOf(RecordKind.LONGEST_DISTANCE, RecordKind.LONGEST_TIME, RecordKind.FASTEST_PACE, RecordKind.SESSION_DISTANCE)
        Tracking.DISTANCE -> listOf(RecordKind.LONGEST_DISTANCE)
        Tracking.REPS_ONLY -> listOf(RecordKind.MOST_REPS, RecordKind.SESSION_REPS)
    }

    private fun setValue(kind: RecordKind, h: HistorySet): Long? {
        val s = h.set
        return when (kind) {
            RecordKind.HEAVIEST -> s.loadMg?.takeIf { it > 0 && (s.reps ?: 0) > 0 }
            RecordKind.E1RM -> e1rmMg(s.loadMg, s.reps)
            RecordKind.MOST_REPS -> s.reps?.takeIf { it > 0 }?.toLong()
            RecordKind.SET_VOLUME -> volumeMgReps(h.tracking, h.load, h.implements, s).takeIf { it > 0 }
            RecordKind.ADDED_LOAD -> s.loadMg?.takeIf { it > 0 }
            RecordKind.LEAST_ASSIST -> s.assistMg?.takeIf { it > 0 && (s.reps ?: 0) > 0 }
            RecordKind.LONGEST_TIME -> s.durationMs?.takeIf { it > 0 }
            RecordKind.LONGEST_DISTANCE -> s.distanceMm?.takeIf { it > 0 }
            RecordKind.FASTEST_PACE -> paceMsPerKm(s.distanceMm, s.durationMs)
            else -> null
        }
    }

    private fun sessionValue(kind: RecordKind, sets: List<HistorySet>): Long? = when (kind) {
        RecordKind.SESSION_VOLUME -> sets.sumOf { volumeMgReps(it.tracking, it.load, it.implements, it.set) }.takeIf { it > 0 }
        RecordKind.SESSION_DISTANCE -> sets.sumOf { it.set.distanceMm ?: 0 }.takeIf { it > 0 }
        RecordKind.SESSION_REPS -> sets.sumOf { (it.set.reps ?: 0).toLong() }.takeIf { it > 0 }
        else -> null
    }

    private fun better(kind: RecordKind, a: Long, b: Long) = if (kind.lowerIsBetter) a < b else a > b

    /**
     * Records and PRs from the full history, oldest first. Recomputed from scratch each time, so editing or deleting
     * an old workout always gives the right answer. The tracking type is the one the exercise has now.
     */
    fun exerciseStats(history: List<HistorySet>, tracking: Tracking): ExerciseStats {
        val working = history.filter { isWorking(it.set) && it.tracking == tracking }
        if (working.isEmpty()) return ExerciseStats.EMPTY
        val kinds = kindsFor(tracking)
        val best = HashMap<RecordKind, Record>()
        val prs = ArrayList<PrEvent>()
        val points = ArrayList<SessionPoint>()
        val bySession = LinkedHashMap<String, MutableList<HistorySet>>()
        working.sortedWith(compareBy({ it.startedAt }, { it.sessionId })).forEach { bySession.getOrPut(it.sessionId) { ArrayList() }.add(it) }
        for ((sessionId, sets) in bySession) {
            val first = sets.first()
            for (kind in kinds) {
                var top: Record? = null
                if (kind.perSession) {
                    sessionValue(kind, sets)?.let { top = Record(kind, it, sessionId, null, first.localDate) }
                } else {
                    for (h in sets) {
                        val v = setValue(kind, h) ?: continue
                        if (top == null || better(kind, v, top.value)) top = Record(kind, v, sessionId, h.set.id, first.localDate)
                    }
                }
                val t = top ?: continue
                val prev = best[kind]
                if (prev == null) best[kind] = t
                else if (better(kind, t.value, prev.value)) {
                    prs += PrEvent(kind, t.value, prev.value, sessionId, t.setId, t.localDate)
                    best[kind] = t
                }
            }
            points += point(sessionId, sets)
        }
        return ExerciseStats(kinds.mapNotNull { best[it] }, prs, points)
    }

    private fun point(sessionId: String, sets: List<HistorySet>): SessionPoint {
        val f = sets.first()
        val reps = sets.mapNotNull { it.set.reps?.takeIf { r -> r > 0 } }
        val dist = sets.sumOf { it.set.distanceMm ?: 0 }
        val dur = sets.sumOf { it.set.durationMs ?: 0 }
        return SessionPoint(
            sessionId = sessionId, localDate = f.localDate, startedAt = f.startedAt, workingSets = sets.size,
            topLoadMg = sets.mapNotNull { h -> h.set.loadMg?.takeIf { it > 0 && (h.set.reps ?: 0) > 0 } }.maxOrNull(),
            bestE1rmMg = sets.mapNotNull { e1rmMg(it.set.loadMg, it.set.reps) }.maxOrNull(),
            volumeMgReps = sets.sumOf { volumeMgReps(it.tracking, it.load, it.implements, it.set) },
            totalReps = reps.sum(), bestReps = reps.maxOrNull(),
            longestMs = sets.mapNotNull { it.set.durationMs?.takeIf { d -> d > 0 } }.maxOrNull(),
            distanceMm = dist, longestDistanceMm = sets.mapNotNull { it.set.distanceMm?.takeIf { d -> d > 0 } }.maxOrNull(), durationMs = dur,
            bestPaceMsPerKm = sets.mapNotNull { paceMsPerKm(it.set.distanceMm, it.set.durationMs) }.minOrNull(),
        )
    }

    /** Today against last time, working sets only. Positive numbers mean more. No advice, just the difference. */
    data class Comparison(
        val topLoadMg: Long?, val repsDiff: Int?, val volumeDiffMgReps: Long?, val durationDiffMs: Long?, val distanceDiffMm: Long?,
    ) {
        val isEmpty get() = listOf(topLoadMg, repsDiff, volumeDiffMgReps, durationDiffMs, distanceDiffMm).all { it == null }

        /** +1 more than last time, -1 less, 0 the same: decided by the first change in top weight, then reps, time, distance. */
        val direction: Int get() = listOf(topLoadMg, repsDiff?.toLong(), durationDiffMs, distanceDiffMm)
            .firstOrNull { it != null && it != 0L }?.let { java.lang.Long.signum(it) } ?: 0
    }

    fun compare(se: SessionExerciseEntity, today: List<SessionSetEntity>, last: List<SessionSetEntity>): Comparison? {
        val t = today.filter(::isWorking)
        val l = last.filter(::isWorking)
        if (t.isEmpty() || l.isEmpty()) return null
        fun topLoad(x: List<SessionSetEntity>) = x.mapNotNull { it.loadMg?.takeIf { v -> v > 0 } }.maxOrNull()
        fun reps(x: List<SessionSetEntity>) = x.sumOf { it.reps ?: 0 }
        fun vol(x: List<SessionSetEntity>) = x.sumOf { SetMath.volumeMgReps(se, it) }
        val tr = se.trackingSnapshot
        val load = if (tr == Tracking.WEIGHT_REPS || tr == Tracking.BODYWEIGHT_REPS) {
            val a = topLoad(t); val b = topLoad(l); if (a != null && b != null) a - b else null
        } else null
        val repsDiff = if (tr in setOf(Tracking.WEIGHT_REPS, Tracking.BODYWEIGHT_REPS, Tracking.ASSISTED_REPS, Tracking.REPS_ONLY)) reps(t) - reps(l) else null
        val volDiff = if (tr == Tracking.WEIGHT_REPS || se.loadConventionSnapshot == LoadConvention.BODYWEIGHT_PLUS) {
            val a = vol(t); val b = vol(l); if (a > 0 && b > 0) a - b else null
        } else null
        val durDiff = if (tr == Tracking.DURATION || tr == Tracking.DISTANCE_DURATION) t.sumOf { it.durationMs ?: 0 } - l.sumOf { it.durationMs ?: 0 } else null
        val distDiff = if (tr == Tracking.DISTANCE_DURATION || tr == Tracking.DISTANCE) t.sumOf { it.distanceMm ?: 0 } - l.sumOf { it.distanceMm ?: 0 } else null
        return Comparison(load, repsDiff, volDiff, durDiff, distDiff).takeUnless { it.isEmpty }
    }

    /** Training sets per muscle: each completed working set adds 1 to each primary muscle. Secondary muscles are counted apart. */
    data class MuscleSets(val primary: Map<Muscle, Int>, val secondary: Map<Muscle, Int>) {
        val totalSets get() = primary.values.sum()
    }

    fun muscleSets(exercises: List<SessionExerciseEntity>, setsByExercise: Map<String, List<SessionSetEntity>>): MuscleSets {
        val p = HashMap<Muscle, Int>(); val s = HashMap<Muscle, Int>()
        for (se in exercises) {
            if (!se.countsForMuscleSetsSnapshot) continue
            val n = setsByExercise[se.id].orEmpty().count(::isWorking)
            if (n == 0) continue
            for ((m, role) in SetMath.decodeMuscles(se.musclesSnapshot)) {
                val map = if (role == MuscleRole.PRIMARY) p else s
                map[m] = (map[m] ?: 0) + n
            }
        }
        return MuscleSets(p, s)
    }
}
