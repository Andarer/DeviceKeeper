package com.andarer.devicekeeper.data

import com.andarer.devicekeeper.data.local.DeviceDao
import com.andarer.devicekeeper.data.local.AttachmentEntity
import com.andarer.devicekeeper.data.local.DeviceEntity
import com.andarer.devicekeeper.data.local.IssueEntity
import com.andarer.devicekeeper.data.local.RepairEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.withLock

class DeviceRepository(private val dao: DeviceDao) {
    fun observeDevices(): Flow<List<DeviceEntity>> = dao.observeAll()
    suspend fun getDevice(id: Long): DeviceEntity? = dao.getDevice(id)
    fun observeAllDevicesIncludingArchived(): Flow<List<DeviceEntity>> = dao.observeAllIncludingArchived()
    fun searchDevices(query: String): Flow<List<DeviceEntity>> = dao.search(query)
    fun observeArchived(): Flow<List<DeviceEntity>> = dao.observeArchived()
    fun observeCount(): Flow<Int> = dao.observeCount()
    fun observeIssues(): Flow<List<IssueEntity>> = dao.observeIssues()
    fun observeIssuesForDevice(deviceId: Long): Flow<List<IssueEntity>> = dao.observeIssuesForDevice(deviceId)
    fun observeOpenIssueCount(): Flow<Int> = dao.observeOpenIssueCount()
    fun observeRepairs(): Flow<List<RepairEntity>> = dao.observeRepairs()
    fun observeRepairsForDevice(deviceId: Long): Flow<List<RepairEntity>> = dao.observeRepairsForDevice(deviceId)
    fun observeRepairCount(): Flow<Int> = dao.observeRepairCount()
    fun observeAllAttachments(): Flow<List<AttachmentEntity>> = dao.observeAllAttachments()
    suspend fun saveAttachment(attachment: AttachmentEntity): Long =
        BackupCoordinator.mutex.withLock { dao.insertAttachment(attachment) }
    suspend fun getAttachment(id: Long): AttachmentEntity? = dao.getAttachment(id)
    suspend fun deleteAttachment(id: Long) = BackupCoordinator.mutex.withLock { dao.deleteAttachment(id) }

    suspend fun save(device: DeviceEntity) = BackupCoordinator.mutex.withLock {
        val now = System.currentTimeMillis()
        if (device.id == 0L) dao.insert(device.copy(createdAt = now, updatedAt = now))
        else dao.update(device.copy(updatedAt = now))
    }

    suspend fun saveIssue(issue: IssueEntity) = BackupCoordinator.mutex.withLock {
        val now = System.currentTimeMillis()
        if (issue.id == 0L) dao.insertIssue(issue.copy(createdAt = now, updatedAt = now))
        else dao.updateIssue(issue.copy(updatedAt = now))
    }

    suspend fun setIssueStatus(issueId: Long, status: String) = BackupCoordinator.mutex.withLock {
        val now = System.currentTimeMillis()
        dao.updateIssueStatus(issueId, status, if (status == "Решена" || status == "Закрыта") now else null, now)
    }

    suspend fun saveRepair(repair: RepairEntity) = BackupCoordinator.mutex.withLock {
        val now = System.currentTimeMillis()
        if (repair.id == 0L) dao.insertRepair(repair.copy(createdAt = now, updatedAt = now))
        else dao.updateRepair(repair.copy(updatedAt = now))
    }

    suspend fun archive(device: DeviceEntity) =
        BackupCoordinator.mutex.withLock { dao.setArchived(device.id, true, System.currentTimeMillis()) }
    suspend fun restore(device: DeviceEntity) =
        BackupCoordinator.mutex.withLock { dao.setArchived(device.id, false, System.currentTimeMillis()) }
}
