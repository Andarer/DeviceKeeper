package com.andarer.devicekeeper.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DeviceDao {
    @Query("SELECT * FROM devices WHERE isArchived = 0 ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<DeviceEntity>>

    @Query("""
        SELECT * FROM devices
        WHERE isArchived = 0 AND (
            name LIKE '%' || :query || '%'
            OR category LIKE '%' || :query || '%'
            OR manufacturer LIKE '%' || :query || '%'
            OR model LIKE '%' || :query || '%'
            OR serialNumber LIKE '%' || :query || '%'
            OR status LIKE '%' || :query || '%'
        )
        ORDER BY updatedAt DESC
    """)
    fun search(query: String): Flow<List<DeviceEntity>>

    @Query("SELECT * FROM devices WHERE isArchived = 1 ORDER BY updatedAt DESC")
    fun observeArchived(): Flow<List<DeviceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(device: DeviceEntity): Long

    @Update
    suspend fun update(device: DeviceEntity)

    @Query("UPDATE devices SET isArchived = :archived, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean, updatedAt: Long)

    @Query("SELECT COUNT(*) FROM devices WHERE isArchived = 0")
    fun observeCount(): Flow<Int>

    @Insert
    suspend fun insertAttachment(attachment: AttachmentEntity): Long

    @Query("SELECT * FROM attachments WHERE ownerType = :ownerType AND ownerId = :ownerId ORDER BY createdAt DESC")
    fun observeAttachments(ownerType: String, ownerId: Long): Flow<List<AttachmentEntity>>

    @Query("DELETE FROM attachments WHERE id = :attachmentId")
    suspend fun deleteAttachment(attachmentId: Long)
}
