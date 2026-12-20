package io.github.harshaggarwal18.stackup.data.repo

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.harshaggarwal18.stackup.data.catalog.CatalogSeeder
import io.github.harshaggarwal18.stackup.data.db.StackUpDatabase
import io.github.harshaggarwal18.stackup.data.db.dao.StartResult
import io.github.harshaggarwal18.stackup.data.db.entity.Tracking
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.Instant
import kotlin.system.measureTimeMillis

/**
 * Two years of training (208 workouts, 4 exercises x 4 sets each, 3,328 sets): records, summaries and search
 * must stay quick. The limits are generous for the test machine; the timings are printed for the progress log.
 */
@RunWith(AndroidJUnit4::class)
class LongHistoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val time = FakeTime(now = 1_700_000_000_000L)
    private val db = Room.inMemoryDatabaseBuilder(context, StackUpDatabase::class.java).build()

    @After fun close() = db.close()

    @Test(timeout = 300_000) fun twoYearsStayFast() = runTest(timeout = kotlin.time.Duration.parse("5m")) {
        CatalogSeeder(db) { File("src/main/assets/catalog/exercises.json").readText() }.seedIfNeeded(time.now)
        val workouts = WorkoutRepository(db, time)
        val dao = db.sessionDao()
        val ids = listOf("BB03", "BB01", "BB09", "CB04")
        val build = measureTimeMillis {
            repeat(208) { n ->
                time.advance(if (n % 2 == 0) 3 * 86_400_000L else 4 * 86_400_000L)
                val s = (workouts.startEmpty("w$n") as StartResult.Started).session
                workouts.addExercises(s.id, ids)
                dao.exercises(s.id).forEachIndexed { e, se ->
                    while (dao.sets(se.id).size < 4) workouts.addSet(se.id)
                    dao.sets(se.id).forEachIndexed { i, set ->
                        val kg = 40 + e * 10 + n / 8
                        workouts.setCompleted(set.copy(loadMg = kg * 1_000_000L, reps = 8 - i % 3), true, null, Tracking.WEIGHT_REPS)
                    }
                }
                time.advance(3_600_000)
                workouts.finish(s.id)
            }
        }
        val stats = StatsRepository(db, time)
        val exercises = ExerciseRepository(db, time)
        val bench = db.exerciseDao().getById("BB03")!!
        val today = Instant.ofEpochMilli(time.now).atZone(time.zone()).toLocalDate()
        var records = 0
        val tStats = measureTimeMillis { records = stats.exerciseStats(bench).prs.size }
        var sessions = 0
        val tYear = measureTimeMillis { sessions = stats.summary(today.minusDays(364), today).sessions.size }
        val tMonth = measureTimeMillis { stats.summary(today.withDayOfMonth(1), today) }
        var hits = 0
        val tSearch = measureTimeMillis { repeat(20) { hits = exercises.searchIds("ben")?.size ?: 0 } }
        val tLogged = measureTimeMillis { stats.loggedExercises.first() }
        println("LONG HISTORY: build ${build}ms, exercise records ${tStats}ms ($records PRs), year summary ${tYear}ms ($sessions workouts), " +
            "month summary ${tMonth}ms, 20 searches ${tSearch}ms, logged list ${tLogged}ms")
        assertThat(sessions).isAtLeast(100)
        assertThat(hits).isGreaterThan(0)
        assertThat(tStats).isLessThan(1500)
        assertThat(tYear).isLessThan(3000)
        assertThat(tMonth).isLessThan(1500)
        assertThat(tSearch / 20).isLessThan(100)
        assertThat(tLogged).isLessThan(1500)
    }
}
