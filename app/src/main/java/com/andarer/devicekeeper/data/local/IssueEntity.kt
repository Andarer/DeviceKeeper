package com.andarer.devicekeeper.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "issues",
    foreignKeys = [ForeignKey(
        entity = DeviceEntity::class,
        parentColumns = ["id"],
        childColumns = ["deviceId"],
        onDelete = ForeignKey.RESTRICT
    )],
    indices = [Index("deviceId"), Index("status"), Index("priority")]
)
data class IssueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deviceId: Long,
    val title: String,
    val description: String = "",
    val diagnosis: String = "",
    val status: String = "Новая",
    val priority: String = "Обычный",
    val reportedAt: Long = System.currentTimeMillis(),
    val resolvedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
