package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.StreamQuality
import kotlinx.coroutines.flow.Flow

@Dao
interface CameraDao {
    @Query("SELECT * FROM cameras ORDER BY sortOrder ASC, id ASC")
    fun observeAll(): Flow<List<CameraEntity>>

    @Query("SELECT * FROM cameras WHERE id = :id LIMIT 1")
    suspend fun getById(id: Int): CameraEntity?

    @Query("SELECT COUNT(*) FROM cameras")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(camera: CameraEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(cameras: List<CameraEntity>)

    @Update
    suspend fun update(camera: CameraEntity)

    @Query("UPDATE cameras SET streamQuality = :quality")
    suspend fun updateAllStreamQuality(quality: StreamQuality)

    @Query("DELETE FROM cameras WHERE id = :id")
    suspend fun deleteById(id: Int)
}
