package io.github.harshaggarwal18.stackup.data.repo

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.harshaggarwal18.stackup.data.catalog.CatalogSeeder
import io.github.harshaggarwal18.stackup.data.db.StackUpDatabase
import io.github.harshaggarwal18.stackup.data.db.dao.StartResult
import io.github.harshaggarwal18.stackup.data.db.entity.LoadConvention
import io.github.harshaggarwal18.stackup.data.db.entity.Muscle
import io.github.harshaggarwal18.stackup.data.db.entity.SessionStatus
import io.github.harshaggarwal18.stackup.data.db.entity.SetTarget
import io.github.harshaggarwal18.stackup.data.db.entity.SetType
import io.github.harshaggarwal18.stackup.data.db.entity.Tracking
import io.github.harshaggarwal18.stackup.domain.workout.SetMath
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** End-to-end data flow on the real bundled catalog: seed, routine, start, log, finish, history, routine update. */
@RunWith(AndroidJUnit4::class)
class WorkoutFlowTest {
    private lateinit var db: StackUpDatabase
    private val time = FakeTime()
    private lateinit var workouts: WorkoutRepository
    private lateinit var routines: RoutineRepository
    private lateinit var exercises: ExerciseRepository
    private val catalogJson = File("src/main/assets/catalog/exercises.json").readText()

    @Before fun open() = runTest {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), StackUpDatabase::class.java).allowMainThreadQueries().build()
        CatalogSeeder(db) { catalogJson }.seedIfNeeded(time.now)
        workouts = WorkoutRepository(db, time); routines = RoutineRepository(db, time); exercises = ExerciseRepository(db, time)
    }

    @After fun close() = db.close()

    @Test fun catalogSeedsOnceAndKeepsPersonalData() = runTest {
        assertThat(db.exerciseDao().countActive()).isEqualTo(304)
        exercises.toggleFavorite("BB03")
        exercises.setNote("BB03", "Arch, feet planted")
        val custom = exercises.createCustom(CustomExerciseInput("Landmine row", "custom", "barbell", Tracking.WEIGHT_REPS, LoadConvention.TOTAL, 1, listOf(Muscle.BACK_LATS), emptyList()))
        assertThat(CatalogSeeder(db) { catalogJson }.seedIfNeeded(time.now)).isFalse()
        // A newer catalog that drops BB03 archives it but keeps favourites, notes and the custom exercise.
        val v2 = catalogJson.replaceFirst("\"version\":1", "\"version\":2").replace(Regex("\\{\"id\":\"BB03\"[^}]*\\},"), "")
        assertThat(CatalogSeeder(db) { v2 }.seedIfNeeded(time.now)).isTrue()
        assertThat(db.exerciseDao().getById("BB03")!!.archived).isTrue()
        assertThat(db.exerciseDao().userState("BB03")!!.favorite).isTrue()
        assertThat(db.exerciseDao().userState("BB03")!!.note).isEqualTo("Arch, feet planted")
        assertThat(db.exerciseDao().getById(custom)!!.isCustom).isTrue()
    }

    @Test fun searchFindsAliasesAndIndianNames() = runTest {
        assertThat(exercises.searchIds("hindu push")).contains("IN01")
        assertThat(exercises.searchIds("rdl")).contains("BB09")
        assertThat(exercises.searchIds("surya")).contains("YS00")
        assertThat(exercises.searchIds("padahastasana")).contains("YS03")
        assertThat(exercises.searchIds("  ")).isNull()
    }

    @Test fun fullSessionFromRoutineToHistory() = runTest {
        val rid = routines.save(
            RoutineDraft(
                name = "Push day",
                exercises = listOf(
                    RoutineExerciseDraft(exerciseId = "BB03", name = "Bench", tracking = Tracking.WEIGHT_REPS, load = LoadConvention.TOTAL, imageKey = null,
                        sets = listOf(RoutineSetDraft(target = SetTarget(repsMin = 8, repsMax = 8, loadMg = 60_000_000)), RoutineSetDraft())),
                    RoutineExerciseDraft(exerciseId = "DB08", name = "Lateral", tracking = Tracking.WEIGHT_REPS, load = LoadConvention.PER_IMPLEMENT, imageKey = null),
                ),
            ),
        )
        val r = workouts.startRoutine(rid, "tap-1") as StartResult.Started
        // Double tap with the same token does not create a second workout.
        assertThat(workouts.startRoutine(rid, "tap-1")).isInstanceOf(StartResult.AlreadyStarted::class.java)
        assertThat(workouts.startEmpty("tap-2")).isInstanceOf(StartResult.OtherActive::class.java)

        val snap = workouts.observe(r.session.id).first()!!
        val bench = snap.exercises[0]
        assertThat(bench.nameSnapshot).isEqualTo("Barbell Bench Press")
        val benchSets = snap.sets[bench.id]!!
        assertThat(benchSets).hasSize(2)
        // Ticking an empty set with a goal uses the goal; a set with nothing to go on is refused.
        val hint = SetMath.hint(benchSets[0], 0, benchSets, emptyList(), Tracking.WEIGHT_REPS)
        val done = workouts.setCompleted(benchSets[0], true, hint, Tracking.WEIGHT_REPS)!!
        assertThat(done.loadMg).isEqualTo(60_000_000)
        assertThat(done.reps).isEqualTo(8)
        assertThat(workouts.setCompleted(benchSets[1], true, null, Tracking.WEIGHT_REPS)).isNull()

        val lateral = snap.exercises[1]
        val latSet = snap.sets[lateral.id]!![0].copy(loadMg = 10_000_000, reps = 12)
        workouts.setCompleted(latSet, true, null, Tracking.WEIGHT_REPS)

        val summary = workouts.finish(r.session.id)!!
        assertThat(summary.session.status).isEqualTo(SessionStatus.FINISHED)
        // Bench 60x8 = 480 kg-reps; lateral 10 per dumbbell x 12 x 2 hands = 240 kg-reps.
        assertThat(summary.volumeMgReps).isEqualTo((480L + 240L) * 1_000_000)
        assertThat(summary.sets).isEqualTo(2)
        // The untouched second bench set was dropped.
        assertThat(db.sessionDao().sets(bench.id)).hasSize(1)

        // Last time shows up for the next workout.
        assertThat(workouts.lastTime("BB03", "none").map { it.reps }).containsExactly(8)

        // Updating the routine is explicit and leaves history alone.
        assertThat(workouts.updateRoutineFromSession(r.session.id)).isTrue()
        val updated = routines.load(rid)!!
        assertThat(updated.exercises.first().sets).hasSize(1)
        routines.save(updated.copy(exercises = updated.exercises.drop(1)))
        assertThat(db.sessionDao().exercises(r.session.id)).hasSize(2)
    }

    @Test fun editingOrderSupersetsAndDeletion() = runTest {
        val s = (workouts.startEmpty("t") as StartResult.Started).session
        workouts.addExercises(s.id, listOf("BB01", "BB03", "BW07"))
        var ex = db.sessionDao().exercises(s.id)
        assertThat(ex.map { it.exerciseId }).containsExactly("BB01", "BB03", "BW07").inOrder()
        workouts.moveExercise(ex[2].id, -2)
        assertThat(db.sessionDao().exercises(s.id).map { it.exerciseId }).containsExactly("BW07", "BB01", "BB03").inOrder()
        ex = db.sessionDao().exercises(s.id)
        workouts.toggleSuperset(ex[0].id)
        ex = db.sessionDao().exercises(s.id)
        assertThat(ex[0].supersetKey).isNotNull()
        assertThat(ex[0].supersetKey).isEqualTo(ex[1].supersetKey)
        workouts.toggleSuperset(ex[0].id)
        assertThat(db.sessionDao().exercises(s.id).take(2).map { it.supersetKey }).containsExactly(null, null)
        val seId = ex[1].id
        workouts.addSet(seId); workouts.addSet(seId)
        val sets = db.sessionDao().sets(seId)
        assertThat(sets.map { it.position }).containsExactly(0, 1, 2).inOrder()
        workouts.deleteSet(sets[1].id)
        assertThat(db.sessionDao().sets(seId).map { it.position }).containsExactly(0, 1).inOrder()
        workouts.removeExercise(ex[0].id)
        assertThat(db.sessionDao().exercises(s.id).map { it.position }).containsExactly(0, 1).inOrder()
    }

    @Test fun repeatUsesPreviousResultsAsGoals() = runTest {
        val s = (workouts.startEmpty("a") as StartResult.Started).session
        workouts.addExercises(s.id, listOf("BB16"))
        val se = db.sessionDao().exercises(s.id)[0]
        val set = db.sessionDao().sets(se.id)[0].copy(loadMg = 30_000_000, reps = 10, setType = SetType.NORMAL)
        workouts.setCompleted(set, true, null, Tracking.WEIGHT_REPS)
        workouts.finish(s.id)
        val again = (workouts.repeat(s.id, "b") as StartResult.Started).session
        val newSe = db.sessionDao().exercises(again.id)[0]
        val target = db.sessionDao().sets(newSe.id)[0].target
        assertThat(target.loadMg).isEqualTo(30_000_000)
        assertThat(target.repsMin).isEqualTo(10)
        assertThat(db.sessionDao().sets(newSe.id)[0].completed).isFalse()
    }

    @Test fun deletingHistoryRemovesItFromLastTime() = runTest {
        val s = (workouts.startEmpty("x") as StartResult.Started).session
        workouts.addExercises(s.id, listOf("BB03"))
        val se = db.sessionDao().exercises(s.id)[0]
        workouts.setCompleted(db.sessionDao().sets(se.id)[0].copy(loadMg = 50_000_000, reps = 5), true, null, Tracking.WEIGHT_REPS)
        workouts.finish(s.id)
        assertThat(workouts.lastTime("BB03", "none")).hasSize(1)
        workouts.delete(s.id)
        assertThat(workouts.lastTime("BB03", "none")).isEmpty()
        assertThat(db.sessionDao().setsOfSession(s.id)).isEmpty()
    }
}
