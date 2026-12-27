package com.andarer.devicekeeper.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DeviceDao {
    @Query("SELECT * FROM devices WHERE id = :deviceId LIMIT 1")
    suspend fun getDevice(deviceId: Long): DeviceEntity?

    @Query("SELECT * FROM devices WHERE isArchived = 0 ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<DeviceEntity>>

    @Query("SELECT * FROM devices ORDER BY updatedAt DESC")
    fun observeAllIncludingArchived(): Flow<List<DeviceEntity>>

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

    @Query("""
        SELECT * FROM devices
        WHERE isArchived = 1 AND (
            name LIKE '%' || :query || '%'
            OR category LIKE '%' || :query || '%'
            OR manufacturer LIKE '%' || :query || '%'
            OR model LIKE '%' || :query || '%'
            OR serialNumber LIKE '%' || :query || '%'
            OR status LIKE '%' || :query || '%'
        )
        ORDER BY updatedAt DESC
    """)
    fun searchArchived(query: String): Flow<List<DeviceEntity>>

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

    @Query("SELECT * FROM attachments ORDER BY createdAt DESC")
    fun observeAllAttachments(): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments WHERE id = :attachmentId LIMIT 1")
    suspend fun getAttachment(attachmentId: Long): AttachmentEntity?

    @Query("DELETE FROM attachments WHERE id = :attachmentId")
    suspend fun deleteAttachment(attachmentId: Long)

    @Query("SELECT * FROM issues ORDER BY updatedAt DESC")
    fun observeIssues(): Flow<List<IssueEntity>>

    @Query("SELECT * FROM issues WHERE deviceId = :deviceId ORDER BY updatedAt DESC")
    fun observeIssuesForDevice(deviceId: Long): Flow<List<IssueEntity>>

    @Query("SELECT deviceId FROM issues WHERE id = :issueId LIMIT 1")
    suspend fun getIssueDeviceId(issueId: Long): Long?

    @Insert
    suspend fun insertIssue(issue: IssueEntity): Long

    @Update
    suspend fun updateIssue(issue: IssueEntity)

    @Query("UPDATE issues SET status = :status, resolvedAt = :resolvedAt, updatedAt = :updatedAt WHERE id = :issueId")
    suspend fun updateIssueStatus(issueId: Long, status: String, resolvedAt: Long?, updatedAt: Long)

    @Query("SELECT COUNT(*) FROM issues WHERE status NOT IN ('Решена', 'Закрыта')")
    fun observeOpenIssueCount(): Flow<Int>

    @Query("SELECT * FROM repairs ORDER BY performedAt DESC")
    fun observeRepairs(): Flow<List<RepairEntity>>

    @Query("SELECT * FROM repairs WHERE deviceId = :deviceId ORDER BY performedAt DESC")
    fun observeRepairsForDevice(deviceId: Long): Flow<List<RepairEntity>>

    @Insert
    suspend fun insertRepair(repair: RepairEntity): Long

    @Update
    suspend fun updateRepair(repair: RepairEntity)

    @Query("SELECT COUNT(*) FROM repairs")
    fun observeRepairCount(): Flow<Int>
}
