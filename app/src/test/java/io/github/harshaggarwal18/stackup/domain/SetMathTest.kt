package io.github.harshaggarwal18.stackup.domain

import com.google.common.truth.Truth.assertThat
import io.github.harshaggarwal18.stackup.data.db.entity.LoadConvention
import io.github.harshaggarwal18.stackup.data.db.entity.SessionExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionSetEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SetTarget
import io.github.harshaggarwal18.stackup.data.db.entity.SetType
import io.github.harshaggarwal18.stackup.data.db.entity.Tracking
import io.github.harshaggarwal18.stackup.domain.workout.SetMath
import org.junit.Test

class SetMathTest {
    private fun se(t: Tracking, l: LoadConvention, impl: Int = 1) = SessionExerciseEntity("e", "s", "x", "X", t, l, impl, position = 0)
    private fun set(kg: Long?, reps: Int?, done: Boolean = true, type: SetType = SetType.NORMAL, assistKg: Long? = null) =
        SessionSetEntity("i", "e", 0, type, done, null, kg?.times(1_000_000), assistKg?.times(1_000_000), reps)

    @Test fun volumeRules() {
        val w = se(Tracking.WEIGHT_REPS, LoadConvention.TOTAL)
        assertThat(SetMath.volumeMgReps(w, set(100, 5))).isEqualTo(500L * 1_000_000)
        assertThat(SetMath.volumeMgReps(w, set(100, 5, type = SetType.WARMUP))).isEqualTo(0)
        assertThat(SetMath.volumeMgReps(w, set(100, 5, done = false))).isEqualTo(0)
        assertThat(SetMath.volumeMgReps(w, set(100, 5, type = SetType.DROP))).isEqualTo(500L * 1_000_000)
        assertThat(SetMath.volumeMgReps(se(Tracking.WEIGHT_REPS, LoadConvention.PER_IMPLEMENT, 2), set(20, 10))).isEqualTo(400L * 1_000_000)
        assertThat(SetMath.volumeMgReps(se(Tracking.WEIGHT_REPS, LoadConvention.PER_IMPLEMENT, 1), set(20, 10))).isEqualTo(200L * 1_000_000)
        assertThat(SetMath.volumeMgReps(se(Tracking.ASSISTED_REPS, LoadConvention.ASSISTED), set(null, 8, assistKg = 30))).isEqualTo(0)
        assertThat(SetMath.volumeMgReps(se(Tracking.BODYWEIGHT_REPS, LoadConvention.BODYWEIGHT_PLUS), set(null, 12))).isEqualTo(0)
        assertThat(SetMath.volumeMgReps(se(Tracking.BODYWEIGHT_REPS, LoadConvention.BODYWEIGHT_PLUS), set(10, 6))).isEqualTo(60L * 1_000_000)
        assertThat(SetMath.volumeMgReps(se(Tracking.DURATION, LoadConvention.BODYWEIGHT_PLUS), set(10, 6))).isEqualTo(0)
    }

    @Test fun hintPrefersGoalThenLastTimeThenSetAbove() {
        val goal = set(null, null, done = false).copy(target = SetTarget(repsMin = 8, repsMax = 10, loadMg = 70_000_000))
        val last = listOf(set(65, 9))
        assertThat(SetMath.hint(goal, 0, listOf(goal), last, Tracking.WEIGHT_REPS)!!.reps).isEqualTo(10)
        val plain = set(null, null, done = false)
        assertThat(SetMath.hint(plain, 0, listOf(plain), last, Tracking.WEIGHT_REPS)!!.loadMg).isEqualTo(65_000_000)
        val above = set(60, 8)
        assertThat(SetMath.hint(plain, 1, listOf(above, plain), emptyList(), Tracking.WEIGHT_REPS)!!.reps).isEqualTo(8)
        assertThat(SetMath.hint(plain, 0, listOf(plain), emptyList(), Tracking.WEIGHT_REPS)).isNull()
        val assistGoal = plain.copy(target = SetTarget(repsMin = 6, loadMg = 20_000_000))
        assertThat(SetMath.hint(assistGoal, 0, listOf(assistGoal), emptyList(), Tracking.ASSISTED_REPS)!!.assistMg).isEqualTo(20_000_000)
    }

    @Test fun fillOnlyEmptyFields() {
        val typed = set(80, null, done = false)
        val filled = SetMath.fillFrom(typed, set(70, 6))
        assertThat(filled.loadMg).isEqualTo(80_000_000)
        assertThat(filled.reps).isEqualTo(6)
    }

    @Test fun musclesRoundTrip() {
        val s = SetMath.encodeMuscles(listOf(io.github.harshaggarwal18.stackup.data.db.entity.Muscle.CHEST), listOf(io.github.harshaggarwal18.stackup.data.db.entity.Muscle.TRICEPS))
        assertThat(s).isEqualTo("CHEST:P,TRICEPS:S")
        assertThat(SetMath.decodeMuscles(s)).hasSize(2)
        assertThat(SetMath.decodeMuscles("BOGUS:P,")).isEmpty()
    }
}
