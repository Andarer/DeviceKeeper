package com.andarer.devicekeeper.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RepairIssueMigrationTest {
    @Test
    fun migrationPreservesRepairsAndNullsOrphanIssueReferences() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "repair-issue-migration.db"
        context.deleteDatabase(name)
        val file = context.getDatabasePath(name)
        file.parentFile?.mkdirs()
        val legacy = SQLiteDatabase.openOrCreateDatabase(file, null)
        legacy.execSQL("""
            CREATE TABLE devices (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                name TEXT NOT NULL, category TEXT NOT NULL, manufacturer TEXT NOT NULL,
                model TEXT NOT NULL, serialNumber TEXT NOT NULL, notes TEXT NOT NULL,
                status TEXT NOT NULL, photoUri TEXT NOT NULL, isArchived INTEGER NOT NULL,
                createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL
            )
        """.trimIndent())
        legacy.execSQL("""
            CREATE TABLE issues (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                deviceId INTEGER NOT NULL, title TEXT NOT NULL, description TEXT NOT NULL,
                diagnosis TEXT NOT NULL, status TEXT NOT NULL, priority TEXT NOT NULL,
                reportedAt INTEGER NOT NULL, resolvedAt INTEGER, createdAt INTEGER NOT NULL,
                updatedAt INTEGER NOT NULL,
                FOREIGN KEY(deviceId) REFERENCES devices(id) ON UPDATE NO ACTION ON DELETE RESTRICT
            )
        """.trimIndent())
        legacy.execSQL("CREATE INDEX index_issues_deviceId ON issues(deviceId)")
        legacy.execSQL("CREATE INDEX index_issues_status ON issues(status)")
        legacy.execSQL("CREATE INDEX index_issues_priority ON issues(priority)")
        legacy.execSQL("""
            CREATE TABLE repairs (
                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                deviceId INTEGER NOT NULL, issueId INTEGER, title TEXT NOT NULL,
                diagnosis TEXT NOT NULL, workDescription TEXT NOT NULL,
                partsDescription TEXT NOT NULL, laborCostMinor INTEGER NOT NULL,
                partsCostMinor INTEGER NOT NULL, currencyCode TEXT NOT NULL,
                performedAt INTEGER NOT NULL, warrantyUntil INTEGER,
                createdAt INTEGER NOT NULL, updatedAt INTEGER NOT NULL,
                FOREIGN KEY(deviceId) REFERENCES devices(id) ON UPDATE NO ACTION ON DELETE RESTRICT
            )
        """.trimIndent())
        legacy.execSQL("CREATE INDEX index_repairs_deviceId ON repairs(deviceId)")
        legacy.execSQL("CREATE INDEX index_repairs_issueId ON repairs(issueId)")
        legacy.execSQL("CREATE INDEX index_repairs_performedAt ON repairs(performedAt)")
        legacy.execSQL("""
            INSERT INTO devices VALUES (1, 'Тест', 'Телефон', '', '', '', '', 'Активно', '', 0, 1, 1)
        """.trimIndent())
        legacy.execSQL("""
            INSERT INTO issues VALUES (10, 1, 'Поломка', '', '', 'Новая', 'Обычный', 1, NULL, 1, 1)
        """.trimIndent())
        legacy.execSQL("""
            INSERT INTO repairs VALUES
            (20, 1, 10, 'Связанная запись', '', '', '', 100, 200, 'UAH', 1, NULL, 1, 1)
        """.trimIndent())
        legacy.execSQL("""
            INSERT INTO repairs VALUES
            (21, 1, 999, 'Старая запись без поломки', '', '', '', 300, 400, 'UAH', 2, NULL, 2, 2)
        """.trimIndent())
        legacy.version = 4
        legacy.close()

        val migrated = Room.databaseBuilder(context, DeviceKeeperDatabase::class.java, name)
            .addMigrations(DeviceKeeperDatabase.MIGRATION_4_5)
            .build()
        try {
            val repairs = migrated.deviceDao().observeRepairs().first().associateBy { it.id }
            assertEquals(2, repairs.size)
            assertEquals(10L, repairs.getValue(20L).issueId)
            assertNull(repairs.getValue(21L).issueId)
            val foreignKeys = migrated.openHelper.readableDatabase
                .query("PRAGMA foreign_key_list(repairs)")
            try {
                var foundIssueForeignKey = false
                while (foreignKeys.moveToNext()) {
                    if (foreignKeys.getString(foreignKeys.getColumnIndexOrThrow("from")) == "issueId") {
                        foundIssueForeignKey = true
                        assertEquals("issues", foreignKeys.getString(foreignKeys.getColumnIndexOrThrow("table")))
                        assertEquals("SET NULL", foreignKeys.getString(foreignKeys.getColumnIndexOrThrow("on_delete")))
                    }
                }
                assertEquals(true, foundIssueForeignKey)
            } finally {
                foreignKeys.close()
            }
        } finally {
            migrated.close()
            context.deleteDatabase(name)
        }
    }
}
