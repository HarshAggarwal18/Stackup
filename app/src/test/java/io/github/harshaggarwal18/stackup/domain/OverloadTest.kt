package io.github.harshaggarwal18.stackup.domain

import com.google.common.truth.Truth.assertThat
import io.github.harshaggarwal18.stackup.data.db.entity.LoadConvention
import io.github.harshaggarwal18.stackup.data.db.entity.SessionSetEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SetType
import io.github.harshaggarwal18.stackup.data.db.entity.Tracking
import io.github.harshaggarwal18.stackup.domain.analytics.HistorySet
import io.github.harshaggarwal18.stackup.domain.analytics.Overload
import io.github.harshaggarwal18.stackup.domain.analytics.Verdict
import io.github.harshaggarwal18.stackup.domain.analytics.WeekCell
import org.junit.Test
import java.time.LocalDate

class OverloadTest {
    private val kg = 1_000_000L
    private var n = 0
    private val today = LocalDate.of(2026, 12, 18) // a Friday
    private val weeks = Overload.weeks(today)

    private fun h(date: LocalDate, load: Long, reps: Int, type: SetType = SetType.NORMAL, done: Boolean = true) =
        HistorySet("w$date", date.toString(), 0L, Tracking.WEIGHT_REPS, LoadConvention.TOTAL, 1,
            SessionSetEntity("s${n++}", "se", n, type, done, if (done) 1L else null, load, null, reps, null, null))

    private fun row(vararg sets: HistorySet) = Overload.row("x", "Bench", Overload.weeklyBest(sets.toList()), weeks)

    @Test fun windowEndsWithThisWeekAndStartsOnMondays() {
        assertThat(weeks).hasSize(8)
        assertThat(weeks.last()).isEqualTo(LocalDate.of(2026, 12, 14))
        assertThat(weeks.first()).isEqualTo(LocalDate.of(2026, 10, 26))
        assertThat(weeks.all { it.dayOfWeek == java.time.DayOfWeek.MONDAY }).isTrue()
    }

    @Test fun weeklyBestIgnoresWarmupsUnfinishedAndHighRepSets() {
        val d = LocalDate.of(2026, 12, 15)
        val best = Overload.weeklyBest(listOf(h(d, 200 * kg, 1, SetType.WARMUP), h(d, 150 * kg, 1, done = false), h(d, 100 * kg, 20), h(d, 100 * kg, 5)))
        assertThat(best).containsExactly(LocalDate.of(2026, 12, 14), 116_666_667L)
    }

    @Test fun eachWeekComparesWithThePreviousTrainedWeekEvenBeforeTheWindow() {
        val r = row(
            h(LocalDate.of(2026, 10, 1), 100 * kg, 5), // before the window
            h(LocalDate.of(2026, 10, 27), 102_500_000L, 5), // week 1: up on October
            h(LocalDate.of(2026, 11, 10), 102_500_000L, 5), // week 3: same
            h(LocalDate.of(2026, 11, 24), 95 * kg, 5), // week 5: down
        )!!
        assertThat(r.cells).containsExactly(WeekCell.UP, WeekCell.NONE, WeekCell.SAME, WeekCell.NONE, WeekCell.DOWN, WeekCell.NONE, WeekCell.NONE, WeekCell.NONE).inOrder()
        // Verdict compares the latest week with the last week before the window: 95 x 5 vs 100 x 5.
        assertThat(r.verdict).isInstanceOf(Verdict.Down::class.java)
        assertThat((r.verdict as Verdict.Down).deltaMg).isEqualTo(Analytics_e1rm(100 * kg, 5) - Analytics_e1rm(95 * kg, 5))
    }

    @Test fun smallChangesCountAsTheSame() {
        assertThat(Overload.compare(100_500_000L, 100 * kg)).isEqualTo(WeekCell.SAME)
        assertThat(Overload.compare(101 * kg, 100 * kg)).isEqualTo(WeekCell.UP)
        assertThat(Overload.compare(99 * kg, 100 * kg)).isEqualTo(WeekCell.DOWN)
    }

    @Test fun upVerdictCarriesTheChange() {
        val r = row(h(LocalDate.of(2026, 10, 27), 100 * kg, 5), h(LocalDate.of(2026, 12, 15), 110 * kg, 5))!!
        assertThat(r.verdict).isEqualTo(Verdict.Up(Analytics_e1rm(110 * kg, 5) - Analytics_e1rm(100 * kg, 5)))
        assertThat(r.isUp).isTrue()
    }

    @Test fun recordWhenTheEndsAreLevelButAnAllTimeBestFellInside() {
        val r = row(h(LocalDate.of(2026, 10, 27), 100 * kg, 5), h(LocalDate.of(2026, 11, 17), 110 * kg, 5), h(LocalDate.of(2026, 12, 15), 100 * kg, 5))!!
        assertThat(r.verdict).isEqualTo(Verdict.Record)
    }

    @Test fun steadyAndNewAndUntrained() {
        assertThat(row(h(LocalDate.of(2026, 10, 27), 100 * kg, 5), h(LocalDate.of(2026, 12, 15), 100 * kg, 5))!!.verdict).isEqualTo(Verdict.Steady)
        val first = row(h(LocalDate.of(2026, 12, 15), 100 * kg, 5))!!
        assertThat(first.verdict).isEqualTo(Verdict.New)
        assertThat(first.cells.last()).isEqualTo(WeekCell.SAME)
        assertThat(row(h(LocalDate.of(2026, 9, 1), 100 * kg, 5))).isNull()
    }

    private fun Analytics_e1rm(load: Long, reps: Int) = io.github.harshaggarwal18.stackup.domain.analytics.Analytics.e1rmMg(load, reps)!!
}

class SetChangeTest {
    private val kg = 1_000_000L
    private fun s(load: Long? = null, reps: Int? = null, assist: Long? = null, dur: Long? = null, done: Boolean = true) =
        SessionSetEntity("x", "se", 1, SetType.NORMAL, done, if (done) 1L else null, load, assist, reps, dur, null)

    @Test fun loadComesBeforeReps() {
        val c = io.github.harshaggarwal18.stackup.domain.workout.SetChange.of(s(62_500_000L, 7), s(60 * kg, 8))
        assertThat(c).isEqualTo(io.github.harshaggarwal18.stackup.domain.workout.SetChange.Load(2_500_000L))
        assertThat(c!!.better).isTrue()
    }

    @Test fun repsWhenLoadIsTheSameAndSameWhenNothingChanged() {
        val c = io.github.harshaggarwal18.stackup.domain.workout.SetChange.of(s(60 * kg, 7), s(60 * kg, 8))
        assertThat(c).isEqualTo(io.github.harshaggarwal18.stackup.domain.workout.SetChange.Reps(-1))
        assertThat(c!!.better).isFalse()
        assertThat(io.github.harshaggarwal18.stackup.domain.workout.SetChange.of(s(60 * kg, 8), s(60 * kg, 8))).isEqualTo(io.github.harshaggarwal18.stackup.domain.workout.SetChange.Same)
    }

    @Test fun lessAssistanceIsBetterAndUnfinishedOrNoHistoryShowsNothing() {
        assertThat(io.github.harshaggarwal18.stackup.domain.workout.SetChange.of(s(assist = 20 * kg, reps = 8), s(assist = 25 * kg, reps = 8))!!.better).isTrue()
        assertThat(io.github.harshaggarwal18.stackup.domain.workout.SetChange.of(s(60 * kg, 8, done = false), s(60 * kg, 8))).isNull()
        assertThat(io.github.harshaggarwal18.stackup.domain.workout.SetChange.of(s(60 * kg, 8), null)).isNull()
    }
}

class ComparisonDirectionTest {
    private fun cmp(load: Long? = null, reps: Int? = null, vol: Long? = null, time: Long? = null, dist: Long? = null) =
        io.github.harshaggarwal18.stackup.domain.analytics.Analytics.Comparison(load, reps, vol, time, dist)

    @org.junit.Test fun weightDecidesBeforeReps() {
        org.junit.Assert.assertEquals(1, cmp(load = 2_500_000, reps = -2).direction)
        org.junit.Assert.assertEquals(-1, cmp(load = -2_500_000, reps = 3).direction)
    }

    @org.junit.Test fun sameWeightFallsBackToReps() {
        org.junit.Assert.assertEquals(1, cmp(load = 0, reps = 1).direction)
        org.junit.Assert.assertEquals(-1, cmp(load = 0, reps = -1).direction)
    }

    @org.junit.Test fun volumeAloneDoesNotDecide() {
        // More sets at the same weight and reps is not "more than last time" per lift; volume is shown separately.
        org.junit.Assert.assertEquals(0, cmp(load = 0, reps = 0, vol = 5_000_000).direction)
    }

    @org.junit.Test fun timeAndDistance() {
        org.junit.Assert.assertEquals(1, cmp(time = 15_000).direction)
        org.junit.Assert.assertEquals(-1, cmp(dist = -100_000).direction)
        org.junit.Assert.assertEquals(0, cmp().direction)
    }
}
