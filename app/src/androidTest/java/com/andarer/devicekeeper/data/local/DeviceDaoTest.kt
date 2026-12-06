package com.andarer.devicekeeper.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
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
    @Test
    fun migration3To4PreservesExistingDevices() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "migration-test.db"
        context.deleteDatabase(databaseName)
        val file = context.getDatabasePath(databaseName)
        file.parentFile?.mkdirs()
        val legacy = SQLiteDatabase.openOrCreateDatabase(file, null)
        legacy.execSQL("""
            CREATE TABLE devices (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                name TEXT NOT NULL,
                category TEXT NOT NULL,
                manufacturer TEXT NOT NULL,
                model TEXT NOT NULL,
                serialNumber TEXT NOT NULL,
                notes TEXT NOT NULL,
                status TEXT NOT NULL,
                photoUri TEXT NOT NULL,
                isArchived INTEGER NOT NULL,
                createdAt INTEGER NOT NULL,
                updatedAt INTEGER NOT NULL
            )
        """.trimIndent())
        legacy.execSQL("""
            INSERT INTO devices
            (id, name, category, manufacturer, model, serialNumber, notes, status, photoUri, isArchived, createdAt, updatedAt)
            VALUES (41, 'Старое устройство', 'Смартфон', 'Тест', 'Модель', '', '', 'Активно', '', 0, 100, 100)
        """.trimIndent())
        legacy.execSQL("""
            CREATE TABLE attachments (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                ownerType TEXT NOT NULL,
                ownerId INTEGER NOT NULL,
                fileUri TEXT NOT NULL,
                mimeType TEXT NOT NULL,
                fileName TEXT NOT NULL,
                description TEXT NOT NULL,
                createdAt INTEGER NOT NULL
            )
        """.trimIndent())
        legacy.execSQL("CREATE INDEX index_attachments_ownerType_ownerId ON attachments(ownerType, ownerId)")
        legacy.version = 3
        legacy.close()

        val migrated = Room.databaseBuilder(context, DeviceKeeperDatabase::class.java, databaseName)
            .addMigrations(DeviceKeeperDatabase.MIGRATION_3_4)
            .build()
        try {
            val stored = migrated.deviceDao().observeAll().first().single()
            assertEquals(41L, stored.id)
            assertEquals("Старое устройство", stored.name)
            assertEquals(0, migrated.deviceDao().observeIssues().first().size)
            assertEquals(0, migrated.deviceDao().observeRepairs().first().size)
        } finally {
            migrated.close()
            context.deleteDatabase(databaseName)
        }
    }

}
