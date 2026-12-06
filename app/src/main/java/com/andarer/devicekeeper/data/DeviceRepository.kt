package com.andarer.devicekeeper.data

import com.andarer.devicekeeper.data.local.DeviceDao
import com.andarer.devicekeeper.data.local.DeviceEntity
import kotlinx.coroutines.flow.Flow

class DeviceRepository(private val dao: DeviceDao) {
    fun observeDevices(): Flow<List<DeviceEntity>> = dao.observeAll()
    fun searchDevices(query: String): Flow<List<DeviceEntity>> = dao.search(query)
    fun observeCount(): Flow<Int> = dao.observeCount()

    suspend fun save(device: DeviceEntity) {
        val now = System.currentTimeMillis()
        if (device.id == 0L) dao.insert(device.copy(createdAt = now, updatedAt = now))
        else dao.update(device.copy(updatedAt = now))
    }

    suspend fun delete(device: DeviceEntity) = dao.delete(device)
}
