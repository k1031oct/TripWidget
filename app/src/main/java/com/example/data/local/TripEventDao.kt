package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TripEventDao {
    @Query("SELECT * FROM trip_events ORDER BY eventDate ASC, startTime ASC, checkInTime ASC, createdAtMillis ASC")
    fun observeAll(): Flow<List<TripEventEntity>>

    @Query("SELECT * FROM trip_events ORDER BY eventDate ASC, startTime ASC, checkInTime ASC, createdAtMillis ASC")
    suspend fun getAllOnce(): List<TripEventEntity>

    @Query("SELECT * FROM trip_events WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TripEventEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: TripEventEntity): Long

    @Update
    suspend fun update(event: TripEventEntity)

    @Query("DELETE FROM trip_events WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM trip_events")
    suspend fun deleteAll()
}
