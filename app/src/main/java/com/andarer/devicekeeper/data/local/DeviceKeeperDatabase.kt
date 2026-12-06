package com.andarer.devicekeeper.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [DeviceEntity::class],
    version = 1,
    exportSchema = false
)
abstract class DeviceKeeperDatabase : RoomDatabase() {
    abstract fun deviceDao(): DeviceDao

    companion object {
        @Volatile private var INSTANCE: DeviceKeeperDatabase? = null

        fun getInstance(context: Context): DeviceKeeperDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DeviceKeeperDatabase::class.java,
                    "devicekeeper.db"
                ).build().also { INSTANCE = it }
            }
    }
}
