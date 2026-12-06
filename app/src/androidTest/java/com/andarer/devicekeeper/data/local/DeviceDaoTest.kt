package com.andarer.devicekeeper.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DeviceDaoTest {
    private lateinit var database: DeviceKeeperDatabase
    private lateinit var dao: DeviceDao

    @Before
    fun createDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, DeviceKeeperDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.deviceDao()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun deviceIssueRepairAndAttachmentArePersisted() = runBlocking {
        val deviceId = dao.insert(DeviceEntity(name = "Тестовый смартфон", category = "Смартфон"))
        val issueId = dao.insertIssue(IssueEntity(deviceId = deviceId, title = "Не заряжается"))
        val repairId = dao.insertRepair(
            RepairEntity(
                deviceId = deviceId,
                issueId = issueId,
                title = "Замена разъёма",
                laborCostMinor = 15000,
                partsCostMinor = 8500
            )
        )
        dao.insertAttachment(
            AttachmentEntity(
                ownerType = "repair",
                ownerId = repairId,
                fileUri = "/tmp/receipt.img",
                mimeType = "application/pdf",
                fileName = "Чек.pdf"
            )
        )

        assertEquals("Тестовый смартфон", dao.observeAll().first().single().name)
        assertEquals("Не заряжается", dao.observeIssues().first().single().title)
        assertEquals(23500L, dao.observeRepairs().first().single().let {
            it.laborCostMinor + it.partsCostMinor
        })
        val attachment = dao.observeAttachments("repair", repairId).first().single()
        assertEquals("Чек.pdf", attachment.fileName)
        assertEquals("application/pdf", attachment.mimeType)
        assertNotNull(dao.getAttachment(attachment.id))
    }

    @Test
    fun archiveDoesNotDeleteDeviceOrItsHistory() = runBlocking {
        val deviceId = dao.insert(DeviceEntity(name = "Архивное устройство", category = "Другое"))
        dao.insertIssue(IssueEntity(deviceId = deviceId, title = "Проверка архива"))
        dao.setArchived(deviceId, true, System.currentTimeMillis())

        assertEquals(0, dao.observeAll().first().size)
        assertEquals(1, dao.observeAllIncludingArchived().first().size)
        assertEquals(1, dao.observeIssuesForDevice(deviceId).first().size)
    }
}
