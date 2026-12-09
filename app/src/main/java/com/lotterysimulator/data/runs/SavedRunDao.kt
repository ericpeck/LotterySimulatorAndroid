package com.lotterysimulator.data.runs

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedRunDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(run: SavedRunEntity): Long

    @Query("SELECT * FROM saved_runs ORDER BY savedAtEpochMillis DESC")
    fun observeAll(): Flow<List<SavedRunEntity>>

    @Query("SELECT COUNT(*) FROM saved_runs")
    suspend fun count(): Int

    @Query("DELETE FROM saved_runs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM saved_runs")
    suspend fun deleteAll()
}
