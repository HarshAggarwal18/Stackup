package io.github.harshaggarwal18.stackup.data.repo

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.harshaggarwal18.stackup.StackUpApp
import io.github.harshaggarwal18.stackup.data.catalog.CatalogSeeder
import io.github.harshaggarwal18.stackup.data.db.StackUpDatabase
import io.github.harshaggarwal18.stackup.data.db.entity.Tracking
import io.github.harshaggarwal18.stackup.data.plan.PlanRepository
import io.github.harshaggarwal18.stackup.data.prefs.AppIcon
import io.github.harshaggarwal18.stackup.data.prefs.AppIcons
import io.github.harshaggarwal18.stackup.data.prefs.IconChoice
import io.github.harshaggarwal18.stackup.data.start.StarterRepository
import io.github.harshaggarwal18.stackup.domain.start.StarterPlans
import io.github.harshaggarwal18.stackup.domain.start.TrainPlace
import io.github.harshaggarwal18.stackup.ui.help.parseFeatures
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.DayOfWeek

/** First run: starter plans, the settings it writes, the icon switcher and the features list. */
@RunWith(AndroidJUnit4::class)
class FirstRunTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val time = FakeTime()
    private lateinit var db: StackUpDatabase
    private val catalogJson = File("src/main/assets/catalog/exercises.json").readText()

    @Before fun open() = runTest {
        db = Room.inMemoryDatabaseBuilder(context, StackUpDatabase::class.java).allowMainThreadQueries().build()
        CatalogSeeder(db) { catalogJson }.seedIfNeeded(time.now)
    }

    @After fun close() = db.close()

    @Test fun everyStarterExerciseExistsAndFitsItsTracking() = runTest {
        val timed = setOf(Tracking.DURATION)
        TrainPlace.entries.forEach { place ->
            (1..7).forEach { days ->
                val plan = StarterPlans.forPlace(place, days)
                assertTrue("$place/$days has routines", plan.routines.isNotEmpty())
                plan.routines.forEach { r ->
                    assertTrue("${r.name} has exercises", r.exercises.size >= 3)
                    r.exercises.forEach { s ->
                        val e = db.exerciseDao().getById(s.id)
                        assertTrue("${s.id} in catalog", e != null)
                        if (s.seconds != null) assertTrue("${s.id} is timed (${e!!.tracking})", e.tracking in timed)
                        else assertTrue("${s.id} counts reps (${e!!.tracking})", e.tracking !in timed && s.repsMin != null)
                        assertTrue("${s.id} sets", s.sets in 1..6)
                    }
                }
            }
        }
    }

    @Test fun planSizeFollowsTrainingDays() {
        assertEquals(2, StarterPlans.forPlace(TrainPlace.GYM, 3).routines.size)
        assertEquals(4, StarterPlans.forPlace(TrainPlace.GYM, 4).routines.size)
        assertEquals(3, StarterPlans.forPlace(TrainPlace.GYM, 6).routines.size)
        assertEquals(3, StarterPlans.forPlace(TrainPlace.BODYWEIGHT, 5).routines.size)
    }

    @Test fun goalShapesWeightedRepRangesOnly() {
        val gym = StarterPlans.forPlace(TrainPlace.GYM, 3, io.github.harshaggarwal18.stackup.domain.start.TrainGoal.STRENGTH)
        val first = gym.routines.first().exercises.first() // 6-10 by default
        assertEquals(4, first.repsMin); assertEquals(8, first.repsMax)
        val general = StarterPlans.forPlace(TrainPlace.GYM, 3, io.github.harshaggarwal18.stackup.domain.start.TrainGoal.GENERAL).routines.first().exercises.first()
        assertEquals(8, general.repsMin); assertEquals(13, general.repsMax)
        // Holds keep their seconds, and bodyweight plans keep their ranges whatever the goal.
        assertTrue(gym.routines.flatMap { it.exercises }.filter { it.seconds != null }.all { it.repsMin == null })
        assertEquals(StarterPlans.forPlace(TrainPlace.BODYWEIGHT, 3), StarterPlans.forPlace(TrainPlace.BODYWEIGHT, 3, io.github.harshaggarwal18.stackup.domain.start.TrainGoal.STRENGTH))
        // Every range stays valid: at least 3 reps, max above min.
        io.github.harshaggarwal18.stackup.domain.start.TrainGoal.entries.forEach { g ->
            StarterPlans.forPlace(TrainPlace.GYM, 5, g).routines.flatMap { it.exercises }.filter { it.repsMin != null }.forEach {
                assertTrue(it.repsMin!! >= 3 && it.repsMax!! > it.repsMin)
            }
        }
    }

    @Test fun experienceShapesSetCounts() {
        val new = StarterPlans.forPlace(TrainPlace.GYM, 3, experience = io.github.harshaggarwal18.stackup.domain.start.Experience.NEW)
        assertTrue(new.routines.flatMap { it.exercises }.all { it.sets <= 2 })
        val years = StarterPlans.forPlace(TrainPlace.GYM, 3, experience = io.github.harshaggarwal18.stackup.domain.start.Experience.YEARS).routines.first().exercises
        val base = StarterPlans.forPlace(TrainPlace.GYM, 3).routines.first().exercises
        assertEquals(base[0].sets + 1, years[0].sets)
        assertEquals(base[1].sets + 1, years[1].sets)
        assertEquals(base[2].sets, years[2].sets)
    }

    @Test fun starterCreatesRoutinesAndFollowsThePlan() = runTest {
        val routines = RoutineRepository(db, time)
        val plans = PlanRepository(context, db, ExerciseRepository(db, time), routines)
        val made = StarterRepository(db, routines, plans).create(TrainPlace.GYM, 3)
        assertEquals("Gym full body", made.planName)
        assertEquals(listOf("Full body A", "Full body B"), made.routines.map { it.second })
        val saved = routines.routines.first()
        assertEquals(2, saved.size)
        val starter = StarterPlans.forPlace(TrainPlace.GYM, 3).routines.first()
        assertEquals(starter.exercises.size, saved.first { it.routine.name == "Full body A" }.exerciseNames.size)
        val state = plans.state.first()!!
        assertEquals("Gym full body", state.name)
        assertEquals(made.routines.map { it.first }, state.items.map { it.routineId })
        assertEquals(0, state.next)
    }

    @Test fun updatersWithDataSkipSetup() = runTest {
        assertEquals("catalog alone is not user data", false, db.metaDao().hasUserData())
        StarterRepository(db, RoutineRepository(db, time), PlanRepository(context, db, ExerciseRepository(db, time), RoutineRepository(db, time))).create(TrainPlace.YOGA, 2)
        assertEquals(true, db.metaDao().hasUserData())
    }

    @Test fun setupSettingsRoundTrip() = runTest {
        val store = (context as StackUpApp).container.settings
        store.update {
            it.copy(
                userName = "  Asha  ", setupDone = true, trainDays = setOf(DayOfWeek.FRIDAY, DayOfWeek.MONDAY), seenTips = setOf("workout", "BAD,tip"), startHidden = true,
                trainGoal = io.github.harshaggarwal18.stackup.domain.start.TrainGoal.STRENGTH, experience = io.github.harshaggarwal18.stackup.domain.start.Experience.YEARS,
            )
        }
        val s = store.settings.first()
        assertEquals("Asha", s.userName)
        assertTrue(s.setupDone)
        assertEquals(setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), s.trainDays)
        assertEquals("only safe tip keys are kept", setOf("workout"), s.seenTips)
        assertTrue(s.startHidden)
        assertEquals(io.github.harshaggarwal18.stackup.domain.start.TrainGoal.STRENGTH, s.trainGoal)
        assertEquals(io.github.harshaggarwal18.stackup.domain.start.Experience.YEARS, s.experience)
        store.update { it.copy(trainGoal = null) }
        assertEquals("cleared answers read back as not asked", null, store.settings.first().trainGoal)
    }

    @Test fun exactlyOneLauncherIconIsOn() {
        val pm = context.packageManager
        fun enabled() = AppIcons.all.filter { ch ->
            when (pm.getComponentEnabledSetting(ComponentName(context, AppIcons.aliasClass(ch)))) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> ch == AppIcons.DEFAULT
                else -> false
            }
        }
        assertEquals(listOf(AppIcons.DEFAULT), enabled())
        val clearCoach = IconChoice(AppIcon.COACH, background = false)
        AppIcons.apply(context, clearCoach)
        assertEquals(listOf(clearCoach), enabled())
        assertEquals(clearCoach, AppIcons.current(context))
        AppIcons.apply(context, AppIcons.DEFAULT)
        assertEquals(listOf(AppIcons.DEFAULT), enabled())
        // Every alias named in code exists in the manifest.
        AppIcons.all.forEach { pm.getActivityInfo(ComponentName(context, AppIcons.aliasClass(it)), PackageManager.MATCH_DISABLED_COMPONENTS) }
    }

    @Test fun featuresListParses() {
        val sections = parseFeatures(File("src/main/assets/help/features.txt").readText())
        assertTrue(sections.size >= 6)
        assertTrue(sections.all { it.items.isNotEmpty() })
        assertTrue(sections.flatMap { it.items }.all { (name, how) -> name.isNotBlank() && how.length in 10..160 })
        assertEquals(listOf(FeatureLine("A", "do b")), parseFeatures("# S\nA | do b\nno bar line\n").single().items.map { FeatureLine(it.first, it.second) })
    }

    private data class FeatureLine(val name: String, val how: String)
}
