package io.github.harshaggarwal18.stackup.domain

import com.google.common.truth.Truth.assertThat
import io.github.harshaggarwal18.stackup.data.db.entity.LoadConvention
import io.github.harshaggarwal18.stackup.data.db.entity.Muscle
import io.github.harshaggarwal18.stackup.data.db.entity.SessionExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionSetEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SetType
import io.github.harshaggarwal18.stackup.data.db.entity.Tracking
import io.github.harshaggarwal18.stackup.domain.analytics.Analytics
import io.github.harshaggarwal18.stackup.domain.analytics.HistorySet
import io.github.harshaggarwal18.stackup.domain.analytics.RecordKind
import org.junit.Test

class AnalyticsTest {
    private val kg = 1_000_000L
    private var n = 0
    private fun set(load: Long? = null, reps: Int? = null, type: SetType = SetType.NORMAL, done: Boolean = true, assist: Long? = null, dur: Long? = null, dist: Long? = null) =
        SessionSetEntity("s${n++}", "se", n, type, done, if (done) 1L else null, load, assist, reps, dur, dist)
    private fun h(session: Int, s: SessionSetEntity, t: Tracking = Tracking.WEIGHT_REPS, lc: LoadConvention = LoadConvention.TOTAL, impl: Int = 1) =
        HistorySet("w$session", "2026-01-%02d".format(session), session * 1000L, t, lc, impl, s)

    @Test fun e1rmUsesEpleyAndOnlyEligibleReps() {
        assertThat(Analytics.e1rmMg(100 * kg, 1)).isEqualTo(100 * kg)
        assertThat(Analytics.e1rmMg(100 * kg, 5)).isEqualTo(116_666_667L)
        assertThat(Analytics.e1rmMg(100 * kg, 12)).isEqualTo(140 * kg)
        assertThat(Analytics.e1rmMg(100 * kg, 13)).isNull()
        assertThat(Analytics.e1rmMg(0, 5)).isNull()
        assertThat(Analytics.e1rmMg(null, 5)).isNull()
    }

    @Test fun volumeRules() {
        val s = set(20 * kg, 10)
        assertThat(Analytics.volumeMgReps(Tracking.WEIGHT_REPS, LoadConvention.TOTAL, 1, s)).isEqualTo(200 * kg)
        assertThat(Analytics.volumeMgReps(Tracking.WEIGHT_REPS, LoadConvention.PER_IMPLEMENT, 2, s)).isEqualTo(400 * kg)
        assertThat(Analytics.volumeMgReps(Tracking.WEIGHT_REPS, LoadConvention.TOTAL, 1, set(20 * kg, 10, SetType.WARMUP))).isEqualTo(0)
        assertThat(Analytics.volumeMgReps(Tracking.WEIGHT_REPS, LoadConvention.TOTAL, 1, set(20 * kg, 10, done = false))).isEqualTo(0)
        assertThat(Analytics.volumeMgReps(Tracking.ASSISTED_REPS, LoadConvention.ASSISTED, 1, set(20 * kg, 10))).isEqualTo(0)
        assertThat(Analytics.volumeMgReps(Tracking.BODYWEIGHT_REPS, LoadConvention.BODYWEIGHT_PLUS, 1, set(10 * kg, 8))).isEqualTo(80 * kg)
        assertThat(Analytics.volumeMgReps(Tracking.WEIGHT_REPS, LoadConvention.TOTAL, 1, set(20 * kg, 10, SetType.DROP))).isEqualTo(200 * kg)
    }

    @Test fun firstWorkoutIsBaselineAndWarmupsNeverMakeRecords() {
        val history = listOf(
            h(1, set(60 * kg, 5)),
            h(2, set(100 * kg, 1, SetType.WARMUP)), h(2, set(60 * kg, 5)),
            h(3, set(65 * kg, 5)), h(3, set(70 * kg, 2)),
        )
        val stats = Analytics.exerciseStats(history, Tracking.WEIGHT_REPS)
        // Workout 1 sets the baseline, workout 2 ties it (the 100 kg warm-up is ignored), workout 3 beats it.
        assertThat(stats.prs.map { it.sessionId }.toSet()).containsExactly("w3")
        val heaviest = stats.records.first { it.kind == RecordKind.HEAVIEST }
        assertThat(heaviest.value).isEqualTo(70 * kg)
        assertThat(stats.prs.first { it.kind == RecordKind.HEAVIEST }.previous).isEqualTo(60 * kg)
        assertThat(stats.sessions).hasSize(3)
    }

    @Test fun recordsAreRecomputedWhenHistoryChanges() {
        val all = listOf(h(1, set(60 * kg, 5)), h(2, set(80 * kg, 5)), h(3, set(70 * kg, 5)))
        assertThat(Analytics.exerciseStats(all, Tracking.WEIGHT_REPS).prs.filter { it.kind == RecordKind.HEAVIEST }.map { it.sessionId }).containsExactly("w2")
        // Delete workout 2: workout 3 now beats workout 1 and becomes the record.
        val after = Analytics.exerciseStats(all.filter { it.sessionId != "w2" }, Tracking.WEIGHT_REPS)
        assertThat(after.prs.filter { it.kind == RecordKind.HEAVIEST }.map { it.sessionId }).containsExactly("w3")
        assertThat(after.records.first { it.kind == RecordKind.HEAVIEST }.value).isEqualTo(70 * kg)
    }

    @Test fun assistedLowerIsBetterAndCardioPace() {
        val assisted = listOf(h(1, set(assist = 30 * kg, reps = 8), Tracking.ASSISTED_REPS, LoadConvention.ASSISTED), h(2, set(assist = 20 * kg, reps = 8), Tracking.ASSISTED_REPS, LoadConvention.ASSISTED))
        val a = Analytics.exerciseStats(assisted, Tracking.ASSISTED_REPS)
        assertThat(a.records.first { it.kind == RecordKind.LEAST_ASSIST }.value).isEqualTo(20 * kg)
        assertThat(a.prs.map { it.kind }).contains(RecordKind.LEAST_ASSIST)
        // 5 km in 25:00 = 5:00 per km = 12 km/h.
        assertThat(Analytics.paceMsPerKm(5_000_000, 1_500_000)).isEqualTo(300_000)
        assertThat(Analytics.speedKmhX100(5_000_000, 1_500_000)).isEqualTo(1200)
        assertThat(Analytics.paceMsPerKm(0, 1_500_000)).isNull()
        assertThat(Analytics.paceMsPerKm(5_000_000, 0)).isNull()
        val runs = listOf(h(1, set(dur = 1_500_000, dist = 5_000_000), Tracking.DISTANCE_DURATION, LoadConvention.NONE), h(2, set(dur = 1_440_000, dist = 5_000_000), Tracking.DISTANCE_DURATION, LoadConvention.NONE))
        val r = Analytics.exerciseStats(runs, Tracking.DISTANCE_DURATION)
        assertThat(r.records.first { it.kind == RecordKind.FASTEST_PACE }.value).isEqualTo(288_000)
        assertThat(r.records.none { it.kind == RecordKind.E1RM }).isTrue()
    }

    @Test fun muscleSetsCountPrimaryOnceAndSecondaryApart() {
        val bench = SessionExerciseEntity("a", "w", "BB03", "Bench", Tracking.WEIGHT_REPS, LoadConvention.TOTAL, 1, "CHEST:P,TRICEPS:S,SHOULDERS:S", true, 0)
        val run = SessionExerciseEntity("b", "w", "CA01", "Run", Tracking.DISTANCE_DURATION, LoadConvention.NONE, 1, "QUADRICEPS:P", false, 1)
        val sets = mapOf(
            "a" to listOf(set(60 * kg, 5), set(60 * kg, 5), set(40 * kg, 5, SetType.WARMUP), set(60 * kg, 5, done = false)),
            "b" to listOf(set(dur = 1000, dist = 1000)),
        )
        val m = Analytics.muscleSets(listOf(bench, run), sets)
        assertThat(m.primary).containsExactly(Muscle.CHEST, 2)
        assertThat(m.secondary).containsExactly(Muscle.TRICEPS, 2, Muscle.SHOULDERS, 2)
        assertThat(m.totalSets).isEqualTo(2)
    }
}
