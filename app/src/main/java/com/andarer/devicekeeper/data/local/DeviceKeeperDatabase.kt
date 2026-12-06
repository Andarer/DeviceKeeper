package com.andarer.devicekeeper.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [DeviceEntity::class],
    version = 2,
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

        @Volatile private var INSTANCE: DeviceKeeperDatabase? = null

        fun getInstance(context: Context): DeviceKeeperDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DeviceKeeperDatabase::class.java,
                    "devicekeeper.db"
                ).addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
            }
    }
}
