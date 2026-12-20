package io.github.harshaggarwal18.stackup.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import io.github.harshaggarwal18.stackup.data.db.entity.AppMetaEntity
import io.github.harshaggarwal18.stackup.data.db.entity.RestTimerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MetaDao {
    @Upsert suspend fun put(meta: AppMetaEntity)

    /** True once the person has made anything: a routine, a workout or a body entry. */
    @Query("SELECT EXISTS(SELECT 1 FROM routine) OR EXISTS(SELECT 1 FROM session) OR EXISTS(SELECT 1 FROM measurement)")
    suspend fun hasUserData(): Boolean
    @Query("SELECT value FROM app_meta WHERE `key` = :key") suspend fun get(key: String): String?
    @Query("SELECT value FROM app_meta WHERE `key` = :key") fun observe(key: String): Flow<String?>
    @Query("DELETE FROM app_meta WHERE `key` = :key") suspend fun delete(key: String)

    @Upsert suspend fun putTimer(timer: RestTimerEntity)
    @Query("SELECT * FROM rest_timer WHERE id = 1") suspend fun timer(): RestTimerEntity?
    @Query("SELECT * FROM rest_timer WHERE id = 1") fun observeTimer(): Flow<RestTimerEntity?>
}
