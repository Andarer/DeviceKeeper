package com.andarer.devicekeeper.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "attachments",
    indices = [Index(value = ["ownerType", "ownerId"])]
)
data class AttachmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerType: String,
    val ownerId: Long,
    val fileUri: String,
    val mimeType: String = "image/*",
    val fileName: String = "",
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
