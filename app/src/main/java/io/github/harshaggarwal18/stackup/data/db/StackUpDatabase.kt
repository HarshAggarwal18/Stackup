package io.github.harshaggarwal18.stackup.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import io.github.harshaggarwal18.stackup.data.db.dao.BodyDao
import io.github.harshaggarwal18.stackup.data.db.dao.ExerciseDao
import io.github.harshaggarwal18.stackup.data.db.dao.MetaDao
import io.github.harshaggarwal18.stackup.data.db.dao.RoutineDao
import io.github.harshaggarwal18.stackup.data.db.dao.SessionDao
import io.github.harshaggarwal18.stackup.data.db.dao.StatsDao
import io.github.harshaggarwal18.stackup.data.db.entity.ActiveWorkoutEntity
import io.github.harshaggarwal18.stackup.data.db.entity.AppMetaEntity
import io.github.harshaggarwal18.stackup.data.db.entity.CustomMeasurementTypeEntity
import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseAliasEntity
import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseFtsEntity
import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseMuscleEntity
import io.github.harshaggarwal18.stackup.data.db.entity.ExerciseUserEntity
import io.github.harshaggarwal18.stackup.data.db.entity.MeasurementEntity
import io.github.harshaggarwal18.stackup.data.db.entity.ProgressPhotoEntity
import io.github.harshaggarwal18.stackup.data.db.entity.RestTimerEntity
import io.github.harshaggarwal18.stackup.data.db.entity.RoutineEntity
import io.github.harshaggarwal18.stackup.data.db.entity.RoutineExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.RoutineSetEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionExerciseEntity
import io.github.harshaggarwal18.stackup.data.db.entity.SessionSetEntity
import io.github.harshaggarwal18.stackup.data.db.entity.StepDayEntity

/**
 * Schema history lives in app/schemas. Never use destructive migration: every version bump
 * ships a migration (auto or manual) with a test in MigrationTest.
 */
@Database(
    version = 1,
    exportSchema = true,
    entities = [
        ExerciseEntity::class, ExerciseAliasEntity::class, ExerciseMuscleEntity::class, ExerciseFtsEntity::class,
        ExerciseUserEntity::class,
        RoutineEntity::class, RoutineExerciseEntity::class, RoutineSetEntity::class,
        SessionEntity::class, ActiveWorkoutEntity::class, SessionExerciseEntity::class, SessionSetEntity::class,
        CustomMeasurementTypeEntity::class, MeasurementEntity::class, ProgressPhotoEntity::class,
        StepDayEntity::class, RestTimerEntity::class, AppMetaEntity::class,
    ],
)
abstract class StackUpDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao
    abstract fun sessionDao(): SessionDao
    abstract fun routineDao(): RoutineDao
    abstract fun metaDao(): MetaDao
    abstract fun statsDao(): StatsDao
    abstract fun bodyDao(): BodyDao

    companion object {
        const val FILE_NAME = "stackup.db"

        fun build(context: Context): StackUpDatabase =
            Room.databaseBuilder(context.applicationContext, StackUpDatabase::class.java, FILE_NAME)
                .addMigrations(*Migrations.ALL)
                .build()
    }
}
