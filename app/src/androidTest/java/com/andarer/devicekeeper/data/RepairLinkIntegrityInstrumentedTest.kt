package com.andarer.devicekeeper.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.andarer.devicekeeper.data.local.DeviceEntity
import com.andarer.devicekeeper.data.local.DeviceKeeperDatabase
import com.andarer.devicekeeper.data.local.IssueEntity
import com.andarer.devicekeeper.data.local.RepairEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RepairLinkIntegrityInstrumentedTest {

    @Test
    fun repairCanOnlyReferenceAnIssueFromTheSameDevice() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(
            context,
            DeviceKeeperDatabase::class.java
        ).build()

        try {
            val dao = database.deviceDao()
            val firstDeviceId = dao.insert(
                DeviceEntity(name = "Device A", category = "Test")
            )
            val secondDeviceId = dao.insert(
                DeviceEntity(name = "Device B", category = "Test")
            )
            val issueId = dao.insertIssue(
                IssueEntity(deviceId = firstDeviceId, title = "Issue A")
            )
            val repository = DeviceRepository(dao)

            repository.saveRepair(
                RepairEntity(
                    deviceId = secondDeviceId,
                    issueId = issueId,
                    title = "Cross-device repair"
                )
            )
            repository.saveRepair(
                RepairEntity(
                    deviceId = firstDeviceId,
                    issueId = issueId,
                    title = "Valid repair"
                )
            )

            database.openHelper.readableDatabase.query(
                "SELECT deviceId, issueId FROM repairs ORDER BY id"
            ).use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(secondDeviceId, cursor.getLong(0))
                assertTrue("Cross-device issue link must be cleared", cursor.isNull(1))

                assertTrue(cursor.moveToNext())
                assertEquals(firstDeviceId, cursor.getLong(0))
                assertEquals(issueId, cursor.getLong(1))
                assertTrue(!cursor.moveToNext())
            }
        } finally {
            database.close()
        }
    }
}
