package io.github.harshaggarwal18.stackup.data.repo

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.harshaggarwal18.stackup.core.MassUnit
import io.github.harshaggarwal18.stackup.data.backup.BackupException
import io.github.harshaggarwal18.stackup.data.backup.BackupManager
import io.github.harshaggarwal18.stackup.data.backup.CsvExporter
import io.github.harshaggarwal18.stackup.data.catalog.CatalogSeeder
import io.github.harshaggarwal18.stackup.data.db.StackUpDatabase
import io.github.harshaggarwal18.stackup.data.db.dao.StartResult
import io.github.harshaggarwal18.stackup.data.db.entity.LoadConvention
import io.github.harshaggarwal18.stackup.data.db.entity.MeasurementKind
import io.github.harshaggarwal18.stackup.data.db.entity.Muscle
import io.github.harshaggarwal18.stackup.data.db.entity.ProgressPhotoEntity
import io.github.harshaggarwal18.stackup.data.db.entity.Tracking
import io.github.harshaggarwal18.stackup.data.health.StepsAvailability
import io.github.harshaggarwal18.stackup.data.health.StepsRepository
import io.github.harshaggarwal18.stackup.data.health.StepsSource
import io.github.harshaggarwal18.stackup.data.health.DailySteps
import io.github.harshaggarwal18.stackup.data.health.StepApps
import io.github.harshaggarwal18.stackup.data.health.StepsState
import io.github.harshaggarwal18.stackup.data.plan.Match
import io.github.harshaggarwal18.stackup.data.plan.PlanRepository
import io.github.harshaggarwal18.stackup.data.plan.Xlsx
import io.github.harshaggarwal18.stackup.domain.analytics.RecordKind
import io.github.harshaggarwal18.stackup.ui.progress.Period
import io.github.harshaggarwal18.stackup.ui.progress.periodRange
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigDecimal
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Phase C and D data paths on a real in-memory database with the bundled catalog. */
@RunWith(AndroidJUnit4::class)
class PhaseDTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val time = FakeTime()
    private lateinit var db: StackUpDatabase
    private lateinit var workouts: WorkoutRepository
    private lateinit var routines: RoutineRepository
    private lateinit var exercises: ExerciseRepository
    private val catalogJson = File("src/main/assets/catalog/exercises.json").readText()
    private val dbs = ArrayList<StackUpDatabase>()

    private fun newDb() = Room.inMemoryDatabaseBuilder(context, StackUpDatabase::class.java).allowMainThreadQueries().build().also { dbs += it }

    @Before fun open() = runTest {
        db = newDb()
        CatalogSeeder(db) { catalogJson }.seedIfNeeded(time.now)
        workouts = WorkoutRepository(db, time); routines = RoutineRepository(db, time); exercises = ExerciseRepository(db, time)
    }

    @After fun close() { dbs.forEach { it.close() } }

    /** Logs one finished workout of [exerciseId] with (kg, reps) sets, one day after the last. */
    private suspend fun workout(exerciseId: String, vararg sets: Pair<Int, Int>): String {
        time.advance(86_400_000)
        val s = (workouts.startEmpty("t${time.now}") as StartResult.Started).session
        workouts.addExercises(s.id, listOf(exerciseId))
        val se = db.sessionDao().exercises(s.id).first()
        while (db.sessionDao().sets(se.id).size < sets.size) workouts.addSet(se.id)
        db.sessionDao().sets(se.id).zip(sets).forEach { (row, v) -> workouts.setCompleted(row.copy(loadMg = v.first * 1_000_000L, reps = v.second), true, null, Tracking.WEIGHT_REPS) }
        time.advance(3_600_000)
        workouts.finish(s.id)
        return s.id
    }

    @Test fun recordsSummariesAndRecalculationAfterDelete() = runTest {
        val stats = StatsRepository(db, time)
        workout("BB03", 60 to 5, 60 to 5)
        val w2 = workout("BB03", 70 to 5)
        workout("BB03", 65 to 5)
        val bench = db.exerciseDao().getById("BB03")!!
        var s = stats.exerciseStats(bench)
        assertThat(s.prs.filter { it.kind == RecordKind.HEAVIEST }.map { it.sessionId }).containsExactly(w2)
        assertThat(stats.prsIn(w2).map { it.event.kind }).contains(RecordKind.E1RM)
        workouts.delete(w2)
        s = stats.exerciseStats(bench)
        assertThat(s.records.first { it.kind == RecordKind.HEAVIEST }.value).isEqualTo(65_000_000)
        val today = java.time.Instant.ofEpochMilli(time.now).atZone(time.zone()).toLocalDate()
        val (from, to) = periodRange(today, Period.MONTH, 0)
        val sum = stats.summary(from.minusMonths(2), to)
        assertThat(sum.sessions).hasSize(2)
        assertThat(sum.muscles.primary[Muscle.CHEST]).isEqualTo(3)
        assertThat(sum.volumeMgReps).isEqualTo((600L + 325L) * 1_000_000)
    }

    @Test fun weekStartsMondayAndMonthIsWhole() {
        val wed = LocalDate.of(2026, 12, 16)
        assertThat(periodRange(wed, Period.WEEK, 0)).isEqualTo(LocalDate.of(2026, 12, 14) to LocalDate.of(2026, 12, 20))
        assertThat(periodRange(wed, Period.WEEK, -1).first).isEqualTo(LocalDate.of(2026, 12, 7))
        assertThat(periodRange(wed, Period.MONTH, -10)).isEqualTo(LocalDate.of(2026, 2, 1) to LocalDate.of(2026, 2, 28))
    }

    @Test fun backupRoundTripRestoresEverything() = runTest {
        val custom = exercises.createCustom(CustomExerciseInput("Gada swing (heavy)", "custom", "traditional", Tracking.WEIGHT_REPS, LoadConvention.TOTAL, 1, listOf(Muscle.SHOULDERS), emptyList()))
        workout(custom, 10 to 20)
        workout("BB03", 60 to 5)
        val body = BodyRepository(context, db, time)
        assertThat(body.addMeasurement(MeasurementKind.BODY_WEIGHT, null, BodyRepository.Value.Mass(BigDecimal("72.4"), MassUnit.KG), java.time.Instant.ofEpochMilli(time.now).atZone(time.zone()).toLocalDate(), "morning")).isTrue()
        assertThat(body.addMeasurement(MeasurementKind.BODY_WEIGHT, null, BodyRepository.Value.Mass(BigDecimal("5"), MassUnit.KG), java.time.Instant.ofEpochMilli(time.now).atZone(time.zone()).toLocalDate(), null)).isFalse()
        exercises.toggleFavorite("BB03")
        val out = ByteArrayOutputStream()
        BackupManager(db, File(context.filesDir, "p1"), File(context.cacheDir, "s1")).write(out, includePhotos = false, appVersion = "test", now = time.now)

        val other = newDb()
        CatalogSeeder(other) { catalogJson }.seedIfNeeded(time.now)
        val mgr = BackupManager(other, File(context.filesDir, "p2"), File(context.cacheDir, "s2"))
        val content = mgr.read(ByteArrayInputStream(out.toByteArray()))
        assertThat(content.count("session")).isEqualTo(2)
        mgr.restore(content, BackupManager.Mode.REPLACE)
        assertThat(other.sessionDao().finishedPage(10, 0)).hasSize(2)
        assertThat(other.exerciseDao().getById(custom)!!.name).isEqualTo("Gada swing (heavy)")
        assertThat(ExerciseRepository(other, time).searchIds("gada swing")).contains(custom)
        assertThat(other.exerciseDao().userState("BB03")!!.favorite).isTrue()
        assertThat(other.bodyDao().observeMeasurements().first().single().note).isEqualTo("morning")
        // Merging the same backup again adds nothing twice.
        mgr.restore(mgr.read(ByteArrayInputStream(out.toByteArray())), BackupManager.Mode.MERGE)
        assertThat(other.sessionDao().finishedPage(10, 0)).hasSize(2)
        // CSV export runs over the same data.
        val csv = ByteArrayOutputStream(); CsvExporter(other).write(csv)
        assertThat(csv.size()).isGreaterThan(100)
    }

    private fun zip(vararg entries: Pair<String, String>): ByteArray {
        val b = ByteArrayOutputStream()
        ZipOutputStream(b).use { z -> entries.forEach { (n, t) -> z.putNextEntry(ZipEntry(n)); z.write(t.toByteArray()); z.closeEntry() } }
        return b.toByteArray()
    }

    @Test fun invalidBackupsAreRejectedBeforeAnyChange() = runTest {
        val mgr = BackupManager(db, File(context.filesDir, "p3"), File(context.cacheDir, "s3"))
        fun reject(bytes: ByteArray, msg: String) {
            val e = runCatching { kotlinx.coroutines.runBlocking { mgr.read(ByteArrayInputStream(bytes)) } }.exceptionOrNull()
            assertThat(e).isInstanceOf(BackupException::class.java)
            assertThat(e!!.message).contains(msg)
        }
        reject("not a zip".toByteArray(), "not a StackUp backup")
        reject(zip("other.txt" to "x"), "not a StackUp backup")
        reject(zip("backup.json" to """{"format":"x"}"""), "not a StackUp backup")
        reject(zip("backup.json" to """{"format":"stackup-backup","version":99,"tables":{}}"""), "newer")
        reject(zip("backup.json" to """{"format":"stackup-backup","version":1,"schema":1,"tables":{"sqlite_master":[]}}"""), "Unknown table")
        reject(zip("backup.json" to """{"format":"stackup-backup","version":1,"schema":1,"tables":{"routine":[{"id":"x","evil":1}]}}"""), "Unknown column")
        reject(zip("backup.json" to """{"format":"stackup-backup","version":1,"schema":1,"tables":{}}""", "photos/../../x.jpg" to "x"), "unexpected path")
        assertThat(File(context.filesDir, "x.jpg").exists()).isFalse()
    }

    @Test fun photoDeleteRemovesOnlyTheAppCopy() = runTest {
        // The app's own start-up clean-up shares the photo folder: let it finish first so it can't race this test.
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            (context as io.github.harshaggarwal18.stackup.StackUpApp).container.catalogReady.first { it }
        }
        val body = BodyRepository(context, db, time)
        val f = File(body.photoDir, "p1.jpg").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val orphan = File(body.photoDir, "orphan.jpg").apply { writeBytes(byteArrayOf(1)) }
        val p = ProgressPhotoEntity("p1", f.name, time.now, "UTC", "2026-01-01", null, null, 10, 10, 3, "abc")
        db.bodyDao().insertPhoto(p)
        body.cleanOrphanPhotos()
        assertThat(orphan.exists()).isFalse()
        assertThat(f.exists()).isTrue()
        body.deletePhoto(p)
        assertThat(f.exists()).isFalse()
        assertThat(db.bodyDao().photo("p1")).isNull()
    }

    private class FakeSteps(var avail: StepsAvailability = StepsAvailability.AVAILABLE, var granted: Boolean = true, var data: Map<LocalDate, Long?> = emptyMap(), var fail: Exception? = null, var origins: Set<String> = emptySet()) : StepsSource {
        var asked: Pair<LocalDate, LocalDate>? = null
        override fun availability() = avail
        override suspend fun hasPermission() = granted
        override suspend fun dailySteps(from: LocalDate, toInclusive: LocalDate): DailySteps {
            asked = from to toInclusive; fail?.let { throw it }
            return DailySteps(generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(toInclusive) }.associateWith { data[it] }, origins)
        }
    }

    @Test fun stepSourcesAreKeptFromTheLastGoodRefresh() = runTest {
        val today = java.time.Instant.ofEpochMilli(time.now).atZone(time.zone()).toLocalDate()
        val fake = FakeSteps(data = mapOf(today to 1000L), origins = setOf("com.sec.android.app.shealth", "com.google.android.apps.fitness", "bad pkg;drop"))
        val repo = StepsRepository(fake, db, time)
        assertEquals("never refreshed", null, repo.sources.first())
        repo.refresh()
        assertEquals(listOf("com.google.android.apps.fitness", "com.sec.android.app.shealth"), repo.sources.first())
        fake.fail = IllegalStateException("offline")
        repo.refresh()
        assertEquals("a failed refresh keeps the last list", 2, repo.sources.first()!!.size)
        fake.fail = null; fake.origins = emptySet()
        repo.refresh()
        assertEquals("no app shared steps", emptyList<String>(), repo.sources.first())
        assertEquals("Samsung Health", StepApps.label(context, "com.sec.android.app.shealth"))
        assertEquals("unknown apps show their package name", "org.example.walker", StepApps.label(context, "org.example.walker"))
    }

    @Test fun removeAnimationsIsDetected() {
        val r = context.contentResolver
        assertEquals(false, io.github.harshaggarwal18.stackup.ui.theme.animationsOff(context))
        android.provider.Settings.Global.putFloat(r, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        assertEquals(true, io.github.harshaggarwal18.stackup.ui.theme.animationsOff(context))
        android.provider.Settings.Global.putFloat(r, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 0.5f)
        assertEquals(false, io.github.harshaggarwal18.stackup.ui.theme.animationsOff(context))
    }

    @Test fun stepsStatesCacheAndDateRange() = runTest {
        val today = java.time.Instant.ofEpochMilli(time.now).atZone(time.zone()).toLocalDate()
        val fake = FakeSteps(data = mapOf(today to 4200L, today.minusDays(1) to 0L))
        val repo = StepsRepository(fake, db, time)
        assertThat(repo.refresh()).isEqualTo(StepsRepository.Refresh.Done(2))
        assertThat(fake.asked).isEqualTo(today.minusDays(29) to today)
        val cached = repo.observe(today.minusDays(29), today).first()
        // A real zero is kept; days with no data are not turned into zeros.
        assertThat(cached.map { it.steps }).containsExactly(0L, 4200L).inOrder()
        assertThat(cached.last().complete).isFalse()
        fake.granted = false
        assertThat(repo.refresh()).isEqualTo(StepsRepository.Refresh.Blocked(StepsState.NeedsPermission))
        fake.avail = StepsAvailability.NOT_INSTALLED
        assertThat(repo.state()).isEqualTo(StepsState.NotInstalled)
        fake.avail = StepsAvailability.AVAILABLE; fake.granted = true; fake.fail = SecurityException("revoked")
        assertThat(repo.refresh()).isEqualTo(StepsRepository.Refresh.Blocked(StepsState.NeedsPermission))
        fake.fail = IllegalStateException("busy")
        assertThat(repo.refresh()).isInstanceOf(StepsRepository.Refresh.Failed::class.java)
        // The cache is still there for offline display.
        assertThat(repo.observe(today.minusDays(29), today).first()).hasSize(2)
    }

    @Test fun planTemplateImportFollowAndExport() = runTest {
        val plans = PlanRepository(context, db, exercises, routines)
        val out = ByteArrayOutputStream(); plans.writeTemplate(out)
        // The template's Example sheet is a valid plan once copied to the Plan sheet.
        val example = PlanRepository.EXAMPLE
        val rows = listOf(io.github.harshaggarwal18.stackup.domain.plan.PlanParser.COLUMNS) + example.map { r -> io.github.harshaggarwal18.stackup.domain.plan.PlanParser.COLUMNS.map { r[it].orEmpty() } }
        val xlsx = ByteArrayOutputStream(); Xlsx.write(xlsx, listOf("Plan" to rows))
        assertThat(Xlsx.read(ByteArrayInputStream(xlsx.toByteArray()))).isEqualTo(rows)
        assertThat(Xlsx.read(ByteArrayInputStream(out.toByteArray())).first()).isEqualTo(io.github.harshaggarwal18.stackup.domain.plan.PlanParser.COLUMNS)

        val parsed = plans.parseStream(ByteArrayInputStream(xlsx.toByteArray()), isXlsx = true, MassUnit.KG)
        assertThat(parsed.ok).isTrue()
        val found = plans.match(parsed)
        assertThat(found.values.all { it != null }).isTrue()
        val made = plans.import(parsed, found.mapValues { Match.Existing(it.value!!) }, MassUnit.KG)
        assertThat(made.created).isEqualTo(2)
        val state = plans.state.first()!!
        assertThat(state.items.map { it.title }).containsExactly("Full Body A", "Rest", "Full Body B").inOrder()
        val dayA = routines.load(state.items[0].routineId!!)!!
        assertThat(dayA.exercises.map { it.exerciseId }).containsExactly("BB01", "BB03", "CB01", "CO01").inOrder()
        assertThat(dayA.exercises[0].sets).hasSize(5)
        assertThat(dayA.exercises[1].sets.first().target.pct1rmX10).isEqualTo(700)
        // Finishing the plan's day moves it on; finishing twice does not skip a day.
        val s = (workouts.startRoutine(state.items[0].routineId!!, "plan-1") as StartResult.Started).session
        workouts.finish(s.id)
        plans.advanceAfter(s.id); plans.advanceAfter(s.id)
        assertThat(plans.state.first()!!.next).isEqualTo(1)
        plans.skip(); plans.skip()
        assertThat(plans.state.first()!!.let { it.next to it.round }).isEqualTo(0 to 2)
        // Routines export in the same format and read back as the same days.
        val exported = ByteArrayOutputStream(); plans.exportRoutines(exported, MassUnit.KG)
        val again = plans.parseStream(ByteArrayInputStream(exported.toByteArray()), isXlsx = true, MassUnit.KG)
        assertThat(again.issues.filter { it.error }).isEmpty()
        assertThat(again.days.map { it.name }).containsExactly("Full Body A", "Full Body B").inOrder()
        assertThat(again.days[0].totalSets).isEqualTo(parsed.days[0].totalSets)
    }
}
