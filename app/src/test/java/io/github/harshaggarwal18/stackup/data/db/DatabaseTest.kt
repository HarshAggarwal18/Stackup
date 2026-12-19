package io.github.harshaggarwal18.stackup.data.db

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import io.github.harshaggarwal18.stackup.data.db.Fixtures.exercise
import io.github.harshaggarwal18.stackup.data.db.Fixtures.session
import io.github.harshaggarwal18.stackup.data.db.Fixtures.sessionExercise
import io.github.harshaggarwal18.stackup.data.db.Fixtures.set
import io.github.harshaggarwal18.stackup.data.db.dao.StartResult
import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseSource
import io.github.harshaggarwal18.stackup.data.db.entity.RoutineEntity
import io.github.harshaggarwal18.stackup.data.db.entity.RoutineExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionStatus
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseTest {
    private lateinit var db: StackUpDatabase

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), StackUpDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After fun close() = db.close()

    @Test fun startIsIdempotentAndSingleActive() = runTest {
        val dao = db.sessionDao()
        val first = dao.start(session("s1"), emptyList(), emptyList())
        assertThat(first).isInstanceOf(StartResult.Started::class.java)
        // Double tap: same token returns the same session and creates nothing new.
        val retry = dao.start(session("s1-dup", token = "tok-s1"), emptyList(), emptyList())
        assertThat(retry).isInstanceOf(StartResult.AlreadyStarted::class.java)
        assertThat(retry.session.id).isEqualTo("s1")
        assertThat(dao.byId("s1-dup")).isNull()
        // A second workout while one is active is refused.
        val other = dao.start(session("s2"), emptyList(), emptyList())
        assertThat(other).isInstanceOf(StartResult.OtherActive::class.java)
        assertThat(other.session.id).isEqualTo("s1")
        // After finishing, a new one can start.
        dao.finish("s1", endedAt = 5_000L)
        assertThat(dao.start(session("s2"), emptyList(), emptyList())).isInstanceOf(StartResult.Started::class.java)
        assertThat(dao.active()?.id).isEqualTo("s2")
    }

    @Test fun finishDropsOnlyUntouchedSets() = runTest {
        db.exerciseDao().upsertExercise(exercise("BB03", "Barbell Bench Press"))
        val dao = db.sessionDao()
        dao.start(
            session("s1"),
            listOf(sessionExercise("se1", "s1", "BB03")),
            listOf(
                set("a", "se1", 0, kg = 70, reps = 8, done = true),
                set("b", "se1", 1, kg = 72, reps = null, done = false), // typed but not ticked: kept
                set("c", "se1", 2), // never touched: removed
            ),
        )
        val done = dao.finish("s1", endedAt = 9_000L)!!
        assertThat(done.status).isEqualTo(SessionStatus.FINISHED)
        assertThat(dao.sets("se1").map { it.id }).containsExactly("a", "b").inOrder()
        assertThat(dao.active()).isNull()
        // Finishing twice changes nothing.
        assertThat(dao.finish("s1", endedAt = 10_000L)!!.endedAt).isEqualTo(9_000L)
    }

    @Test fun lastTimeComesFromLatestFinishedSession() = runTest {
        db.exerciseDao().upsertExercise(exercise("BB03", "Barbell Bench Press"))
        val dao = db.sessionDao()
        dao.start(session("old", startedAt = 1_000), listOf(sessionExercise("se-old", "old", "BB03")), listOf(set("o1", "se-old", 0, 60, 8, true)))
        dao.finish("old", 2_000)
        dao.start(session("new", startedAt = 3_000), listOf(sessionExercise("se-new", "new", "BB03")), listOf(set("n1", "se-new", 0, 70, 8, true), set("n2", "se-new", 1, 70, 7, true)))
        dao.finish("new", 4_000)
        dao.start(session("today", startedAt = 5_000), listOf(sessionExercise("se-today", "today", "BB03")), emptyList())
        val last = dao.lastFinishedSets("BB03", excludeSessionId = "today")
        assertThat(last.map { it.id }).containsExactly("n1", "n2").inOrder()
    }

    @Test fun deletingSessionCascadesAndHistoryKeepsSnapshotNames() = runTest {
        val ex = db.exerciseDao()
        ex.upsertExercise(exercise("C1", "My Custom Press", source = ExerciseSource.USER))
        val dao = db.sessionDao()
        dao.start(session("s1"), listOf(sessionExercise("se1", "s1", "C1", name = "My Custom Press")), listOf(set("a", "se1", 0, 40, 10, true)))
        dao.finish("s1", 2_000)
        // Deleting the custom exercise keeps the history row, with its snapshot name.
        db.openHelper.writableDatabase.execSQL("DELETE FROM exercise WHERE id = 'C1'")
        val kept = dao.exercises("s1").single()
        assertThat(kept.exerciseId).isNull()
        assertThat(kept.nameSnapshot).isEqualTo("My Custom Press")
        // Deleting the session removes its exercises and sets.
        db.openHelper.writableDatabase.execSQL("DELETE FROM session WHERE id = 's1'")
        assertThat(dao.exercises("s1")).isEmpty()
        assertThat(dao.sets("se1")).isEmpty()
    }

    @Test fun exerciseInARoutineCannotBeDeletedSilently() = runTest {
        db.exerciseDao().upsertExercise(exercise("C1", "Custom", source = ExerciseSource.USER))
        val r = db.routineDao()
        r.replaceContent(
            RoutineEntity(id = "r1", name = "Push", position = 0, createdAt = 0, updatedAt = 0),
            listOf(RoutineExerciseEntity(id = "re1", routineId = "r1", exerciseId = "C1", position = 0)),
            emptyList(),
        )
        assertThrows(SQLiteConstraintException::class.java) {
            db.openHelper.writableDatabase.execSQL("DELETE FROM exercise WHERE id = 'C1'")
        }
    }

    @Test fun searchFindsAliasesAndIgnoresAccents() = runTest {
        val ex = db.exerciseDao()
        ex.writeFull(exercise("IN02", "Baithak", tracking = io.github.harshaggarwal18.stackup.data.db.entity.Tracking.BODYWEIGHT_REPS), listOf("Bethak", "Hindu Squat"), emptyList())
        ex.writeFull(exercise("BB03", "Barbell Bench Press"), listOf("Flat Bench"), emptyList())
        ex.writeFull(exercise("YO01", "Tāḍāsana"), listOf("Mountain Pose"), emptyList())
        assertThat(ex.searchFts("bethak*", 20).map { it.id }).containsExactly("IN02")
        assertThat(ex.searchFts("hindu* squat*", 20).map { it.id }).containsExactly("IN02")
        assertThat(ex.searchFts("bench*", 20).map { it.id }).containsExactly("BB03")
        assertThat(ex.searchFts("tadasana*", 20).map { it.id }).containsExactly("YO01")
        // Rewriting an exercise replaces its search row instead of adding a second one.
        ex.writeFull(exercise("BB03", "Barbell Bench Press"), listOf("Chest Press"), emptyList())
        assertThat(ex.searchFts("flat*", 20)).isEmpty()
        assertThat(ex.searchFts("chest*", 20).map { it.id }).containsExactly("BB03")
    }
}
