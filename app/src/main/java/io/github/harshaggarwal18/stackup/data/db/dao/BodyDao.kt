package io.github.harshaggarwal18.stackup.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import io.github.harshaggarwal18.stackup.data.db.entity.CustomMeasurementTypeEntity
import io.github.harshaggarwal18.stackup.data.db.entity.MeasurementEntity
import io.github.harshaggarwal18.stackup.data.db.entity.MeasurementKind
import io.github.harshaggarwal18.stackup.data.db.entity.ProgressPhotoEntity
import io.github.harshaggarwal18.stackup.data.db.entity.StepDayEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BodyDao {
    @Upsert suspend fun upsertMeasurement(m: MeasurementEntity)
    @Query("DELETE FROM measurement WHERE id = :id") suspend fun deleteMeasurement(id: String)
    @Query("SELECT * FROM measurement ORDER BY local_date DESC, measured_at DESC") fun observeMeasurements(): Flow<List<MeasurementEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM measurement WHERE kind = :kind)") fun observeHasKind(kind: MeasurementKind): Flow<Boolean>

    @Query("SELECT * FROM custom_measurement_type WHERE archived = 0 ORDER BY name COLLATE NOCASE") fun observeCustomTypes(): Flow<List<CustomMeasurementTypeEntity>>
    @Query("SELECT * FROM custom_measurement_type WHERE name = :name COLLATE NOCASE") suspend fun customTypeByName(name: String): CustomMeasurementTypeEntity?
    @Upsert suspend fun upsertCustomType(t: CustomMeasurementTypeEntity)

    @Insert suspend fun insertPhoto(p: ProgressPhotoEntity)
    @Update suspend fun updatePhoto(p: ProgressPhotoEntity)
    @Query("DELETE FROM progress_photo WHERE id = :id") suspend fun deletePhoto(id: String)
    @Query("SELECT * FROM progress_photo WHERE id = :id") suspend fun photo(id: String): ProgressPhotoEntity?
    @Query("SELECT * FROM progress_photo ORDER BY taken_at DESC") fun observePhotos(): Flow<List<ProgressPhotoEntity>>
    @Query("SELECT file_name FROM progress_photo") suspend fun photoFiles(): List<String>

    @Upsert suspend fun upsertSteps(days: List<StepDayEntity>)
    @Query("SELECT * FROM step_day WHERE local_date BETWEEN :from AND :to ORDER BY local_date") fun observeSteps(from: String, to: String): Flow<List<StepDayEntity>>
    @Query("SELECT MAX(fetched_at) FROM step_day") fun observeLastFetch(): Flow<Long?>
}
