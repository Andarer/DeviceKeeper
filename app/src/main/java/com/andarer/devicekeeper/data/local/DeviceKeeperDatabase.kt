package com.andarer.devicekeeper.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [DeviceEntity::class, AttachmentEntity::class, IssueEntity::class, RepairEntity::class],
    version = 4,
    exportSchema = false
)
abstract class DeviceKeeperDatabase : RoomDatabase() {
    abstract fun deviceDao(): DeviceDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE devices ADD COLUMN status TEXT NOT NULL DEFAULT 'Активно'")
                db.execSQL("ALTER TABLE devices ADD COLUMN photoUri TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE devices ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0")
            }
        }
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS attachments (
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
                db.execSQL("CREATE INDEX IF NOT EXISTS index_attachments_ownerType_ownerId ON attachments(ownerType, ownerId)")
            }
        }
        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS issues (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        deviceId INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        description TEXT NOT NULL,
                        diagnosis TEXT NOT NULL,
                        status TEXT NOT NULL,
                        priority TEXT NOT NULL,
                        reportedAt INTEGER NOT NULL,
                        resolvedAt INTEGER,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        FOREIGN KEY(deviceId) REFERENCES devices(id) ON UPDATE NO ACTION ON DELETE RESTRICT
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_issues_deviceId ON issues(deviceId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_issues_status ON issues(status)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_issues_priority ON issues(priority)")
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS repairs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        deviceId INTEGER NOT NULL,
                        issueId INTEGER,
                        title TEXT NOT NULL,
                        diagnosis TEXT NOT NULL,
                        workDescription TEXT NOT NULL,
                        partsDescription TEXT NOT NULL,
                        laborCostMinor INTEGER NOT NULL,
                        partsCostMinor INTEGER NOT NULL,
                        currencyCode TEXT NOT NULL,
                        performedAt INTEGER NOT NULL,
                        warrantyUntil INTEGER,
                        createdAt INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        FOREIGN KEY(deviceId) REFERENCES devices(id) ON UPDATE NO ACTION ON DELETE RESTRICT
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS index_repairs_deviceId ON repairs(deviceId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_repairs_issueId ON repairs(issueId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_repairs_performedAt ON repairs(performedAt)")
            }
        }

        @Volatile private var INSTANCE: DeviceKeeperDatabase? = null
        fun getInstance(context: Context): DeviceKeeperDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(context.applicationContext, DeviceKeeperDatabase::class.java, "devicekeeper.db")
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build().also { INSTANCE = it }
            }
    }
}
