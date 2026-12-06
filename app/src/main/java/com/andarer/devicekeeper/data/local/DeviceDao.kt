package com.andarer.devicekeeper.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DeviceDao {
    @Query("SELECT * FROM devices ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<DeviceEntity>>

    @Query("""
        SELECT * FROM devices
        WHERE name LIKE '%' || :query || '%'
           OR category LIKE '%' || :query || '%'
           OR manufacturer LIKE '%' || :query || '%'
           OR model LIKE '%' || :query || '%'
           OR serialNumber LIKE '%' || :query || '%'
        ORDER BY updatedAt DESC
    """)
    fun search(query: String): Flow<List<DeviceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(device: DeviceEntity): Long

    @Update
    suspend fun update(device: DeviceEntity)

    @Delete
    suspend fun delete(device: DeviceEntity)

    @Query("SELECT COUNT(*) FROM devices")
    fun observeCount(): Flow<Int>
}
