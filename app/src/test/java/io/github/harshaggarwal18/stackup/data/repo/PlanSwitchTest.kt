package io.github.harshaggarwal18.stackup.data.repo

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.harshaggarwal18.stackup.core.MassUnit
import io.github.harshaggarwal18.stackup.data.catalog.CatalogSeeder
import io.github.harshaggarwal18.stackup.data.db.StackUpDatabase
import io.github.harshaggarwal18.stackup.data.db.dao.StartResult
import io.github.harshaggarwal18.stackup.data.plan.Match
import io.github.harshaggarwal18.stackup.data.plan.PlanRepository
import io.github.harshaggarwal18.stackup.domain.plan.ParsedPlan
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Bringing in a new plan when one is already followed: Replace, Keep both, keeping your place, and paused plans. */
@RunWith(AndroidJUnit4::class)
class PlanSwitchTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val time = FakeTime()
    private lateinit var db: StackUpDatabase
    private lateinit var routines: RoutineRepository
    private lateinit var workouts: WorkoutRepository
    private lateinit var plans: PlanRepository

    @Before fun open() = runTest {
        db = Room.inMemoryDatabaseBuilder(context, StackUpDatabase::class.java).allowMainThreadQueries().build()
        CatalogSeeder(db) { File("src/main/assets/catalog/exercises.json").readText() }.seedIfNeeded(time.now)
        routines = RoutineRepository(db, time); workouts = WorkoutRepository(db, time)
        plans = PlanRepository(context, db, ExerciseRepository(db, time), routines)
    }

    @After fun close() = db.close()

    private suspend fun parse(name: String, vararg days: String): ParsedPlan {
        val rows = days.mapIndexed { i, d -> "$name,${i + 1},$d" }
        return plans.parseText((listOf("plan,day,day_name,order,exercise,sets,reps,weight,unit") + rows).joinToString("\n"), MassUnit.KG).also { assertThat(it.ok).isTrue() }
    }
    private suspend fun all(p: ParsedPlan) = plans.match(p).mapValues { Match.Existing(it.value!!) as Match }
    private val planA = arrayOf("Push,1,Barbell Bench Press,3,8,,", "Pull,1,Pull-Up,3,8,BW,", "Legs,1,Barbell Back Squat,3,5,60,kg")
    private suspend fun names() = db.routineDao().observeAll().first().map { it.name }

    @Test fun replaceUpdatesSameNamesRemovesTheRestAndKeepsWorkouts() = runTest {
        val a = parse("Plan A", *planA)
        plans.import(a, all(a), MassUnit.KG)
        val before = plans.state.first()!!.items.associate { it.title to it.routineId!! }
        // A goal set by hand on Push, and a finished workout from Pull.
        val push = routines.load(before.getValue("Push"))!!
        routines.save(push.copy(exercises = push.exercises.map { e -> e.copy(sets = e.sets.map { it.copy(target = it.target.copy(loadMg = 60_000_000L)) }, restS = 150) }))
        val s = (workouts.startRoutine(before.getValue("Pull"), "w1") as StartResult.Started).session
        workouts.finish(s.id)

        val b = parse("Plan B", "Push,1,Barbell Bench Press,4,6,,", "Upper,1,Overhead Press (Standing),3,8,,")
        val impact = plans.impact(b, all(b))
        assertThat(impact.asks).isTrue()
        assertThat(impact.replaceAll.updates).isEqualTo(1)
        assertThat(impact.replaceAll.adds).isEqualTo(1)
        assertThat(impact.replaceAll.removes).containsExactly("Pull", "Legs")

        val r = plans.import(b, all(b), MassUnit.KG, replace = true)
        assertThat(listOf(r.updated, r.created, r.removed)).containsExactly(1, 1, 2).inOrder()
        assertThat(names()).containsExactly("Push", "Upper")
        val state = plans.state.first()!!
        assertThat(state.name).isEqualTo("Plan B")
        assertThat(state.items[0].routineId).isEqualTo(before.getValue("Push"))
        // The file's 4 sets win; the weight and rest it leaves blank keep the goal set by hand.
        val newPush = routines.load(before.getValue("Push"))!!.exercises.single()
        assertThat(newPush.sets).hasSize(4)
        assertThat(newPush.sets.map { it.target.loadMg }.toSet()).containsExactly(60_000_000L)
        assertThat(newPush.sets.first().target.repsMin).isEqualTo(6)
        assertThat(newPush.restS).isEqualTo(150)
        // The workout done from the removed Pull routine is still in history.
        assertThat(db.sessionDao().byId(s.id)!!.routineId).isNull()
        assertThat(plans.paused.first()).isEmpty()
    }

    @Test fun keepBothPausesTheOldPlanWithItsPlaceAndCanSwitchBack() = runTest {
        val a = parse("Plan A", *planA)
        plans.import(a, all(a), MassUnit.KG)
        plans.skip(); plans.skip()
        val b = parse("Plan B", "Push,1,Barbell Bench Press,4,6,,", "Upper,1,Overhead Press (Standing),3,8,,")
        val r = plans.import(b, all(b), MassUnit.KG, replace = false)
        assertThat(r.created).isEqualTo(2)
        assertThat(names()).hasSize(5)
        assertThat(plans.state.first()!!.let { it.name to it.next }).isEqualTo("Plan B" to 0)
        assertThat(plans.paused.first().map { it.name to it.next }).containsExactly("Plan A" to 2)

        assertThat(plans.resume(0)).isTrue()
        assertThat(plans.state.first()!!.let { it.name to it.next }).isEqualTo("Plan A" to 2)
        assertThat(plans.paused.first().map { it.name }).containsExactly("Plan B")

        // Pausing keeps the place too, and a paused plan whose routines were all deleted is dropped.
        plans.stop()
        assertThat(plans.state.first()).isNull()
        assertThat(plans.paused.first().map { it.name to it.next }).containsExactly("Plan A" to 2, "Plan B" to 0).inOrder()
        plans.paused.first()[1].items.forEach { it.routineId?.let { id -> routines.delete(id) } }
        assertThat(plans.resume(1)).isFalse()
        assertThat(plans.paused.first().map { it.name }).containsExactly("Plan A")
        plans.forget(0)
        assertThat(plans.paused.first()).isEmpty()
    }

    @Test fun keepPlaceCarriesOnFromTheSameDay() = runTest {
        val a = parse("Plan A", *planA)
        plans.import(a, all(a), MassUnit.KG)
        plans.skip()
        val a2 = parse("Plan A", "Push,1,Barbell Bench Press,3,10,,", "Pull,1,Pull-Up,4,6,BW,", "Legs,1,Barbell Back Squat,3,5,70,kg")
        plans.import(a2, all(a2), MassUnit.KG, replace = true, keepPlace = true)
        assertThat(plans.state.first()!!.let { it.current?.title to it.round }).isEqualTo("Pull" to 1)
        assertThat(names()).containsExactly("Push", "Pull", "Legs").inOrder()
        plans.import(a2, all(a2), MassUnit.KG, replace = true, keepPlace = false)
        assertThat(plans.state.first()!!.next).isEqualTo(0)
        assertThat(names()).hasSize(3)
    }

    @Test fun nothingToReplaceDoesNotAsk() = runTest {
        val a = parse("Plan A", *planA)
        assertThat(plans.impact(a, all(a)).asks).isFalse()
    }

    /** The owner's report: after Replace, routines from earlier imports, the starter routines and hand-made ones were still there. */
    @Test fun replaceClearsEveryLeftoverUnlessYouKeepYourOwn() = runTest {
        val own = routines.save(RoutineDraft(name = "My arms"))
        routines.save(RoutineDraft(name = "Full body A", note = "Starter routine. Change, add or remove anything."))
        val old = parse("Old plan", "Chest,1,Barbell Bench Press,3,8,,")
        plans.import(old, all(old), MassUnit.KG)
        plans.stop() // a plan that is no longer followed: its routine is a leftover
        val a = parse("Plan A", *planA)
        plans.import(a, all(a), MassUnit.KG)
        assertThat(names()).hasSize(6)

        val b = parse("Plan B", "Push,1,Barbell Bench Press,4,6,,", "Upper,1,Overhead Press (Standing),3,8,,")
        val impact = plans.impact(b, all(b))
        assertThat(impact.existing).isEqualTo(6)
        assertThat(impact.own).isEqualTo(1)
        assertThat(impact.replaceAll.removes).containsExactly("Pull", "Legs", "My arms", "Full body A", "Chest")
        assertThat(impact.replaceKeepOwn.removes).containsExactly("Pull", "Legs", "Full body A", "Chest")

        plans.import(b, all(b), MassUnit.KG, replace = true, keepOwn = true)
        assertThat(names()).containsExactly("Push", "Upper", "My arms").inOrder()
        assertThat(plans.paused.first()).isEmpty() // the paused "Old plan" lost its only routine
        assertThat(routines.load(own)).isNotNull()

        plans.import(b, all(b), MassUnit.KG, replace = true, keepOwn = false)
        assertThat(names()).containsExactly("Push", "Upper").inOrder()
    }

    @Test fun repeatedWeeksShareOneRoutine() = runTest {
        val rows = (1..8).flatMap { w ->
            val squat = if (w <= 4) "3,5,60,kg" else "3,5,70,kg"
            listOf("Plan,$w,1,Push,1,Barbell Bench Press,3,8,,", "Plan,$w,2,Legs,1,Barbell Back Squat,$squat", "Plan,$w,3,Rest,,,,,,")
        }
        val p = plans.parseText((listOf("plan,week,day,day_name,order,exercise,sets,reps,weight,unit") + rows).joinToString("\n"), MassUnit.KG)
        assertThat(p.ok).isTrue()
        val r = plans.import(p, all(p), MassUnit.KG)
        assertThat(r.created).isEqualTo(3)
        assertThat(names()).containsExactly("Push", "Legs · Week 1", "Legs · Week 5").inOrder()
        val items = plans.state.first()!!.items
        assertThat(items).hasSize(24)
        assertThat(items.map { it.routineId }.filterNotNull().toSet()).hasSize(3)
        assertThat(items[3].title).isEqualTo("Push · Week 2")
        assertThat(items[3].routineId).isEqualTo(items[0].routineId)
        assertThat(items[2].routineId).isNull()
        // Keep my place stays in the same week even though weeks share routines.
        repeat(6) { plans.skip() }
        plans.import(p, all(p), MassUnit.KG, replace = true, keepPlace = true)
        assertThat(plans.state.first()!!.next).isEqualTo(6)
    }

    @Test fun deletingARoutineKeepsThePlanWhole() = runTest {
        val a = parse("Plan A", *planA)
        plans.import(a, all(a), MassUnit.KG)
        val ids = plans.state.first()!!.items.map { it.routineId!! }
        plans.deleteRoutine(ids[0])
        assertThat(plans.state.first()!!.items[0].let { it.routineId to it.title }).isEqualTo(null to "Push (deleted)")
        plans.deleteRoutine(ids[1]); plans.deleteRoutine(ids[2])
        assertThat(plans.state.first()).isNull()
    }

    @Test fun clearAllRoutinesKeepsWorkouts() = runTest {
        val a = parse("Plan A", *planA)
        plans.import(a, all(a), MassUnit.KG)
        val s = (workouts.startRoutine(plans.state.first()!!.items[0].routineId!!, "w1") as StartResult.Started).session
        workouts.finish(s.id)
        val b = parse("Plan B", "Upper,1,Overhead Press (Standing),3,8,,")
        plans.import(b, all(b), MassUnit.KG) // keep both: Plan A paused
        routines.save(RoutineDraft(name = "My arms"))
        assertThat(plans.clearAllRoutines()).isEqualTo(5)
        assertThat(names()).isEmpty()
        assertThat(plans.state.first()).isNull()
        assertThat(plans.paused.first()).isEmpty()
        assertThat(db.sessionDao().byId(s.id)).isNotNull()
    }
}
