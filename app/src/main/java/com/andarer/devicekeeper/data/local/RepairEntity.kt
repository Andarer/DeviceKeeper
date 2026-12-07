package com.andarer.devicekeeper.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "repairs",
    foreignKeys = [ForeignKey(
        entity = DeviceEntity::class,
        parentColumns = ["id"],
        childColumns = ["deviceId"],
        onDelete = ForeignKey.RESTRICT
    ), ForeignKey(
        entity = IssueEntity::class,
        parentColumns = ["id"],
        childColumns = ["issueId"],
        onDelete = ForeignKey.SET_NULL
    )],
    indices = [Index("deviceId"), Index("issueId"), Index("performedAt") ]
)
data class RepairEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val deviceId: Long,
    val issueId: Long? = null,
    val title: String,
    val diagnosis: String = "",
    val workDescription: String = "",
    val partsDescription: String = "",
    val laborCostMinor: Long = 0,
    val partsCostMinor: Long = 0,
    val currencyCode: String = "UAH",
    val performedAt: Long = System.currentTimeMillis(),
    val warrantyUntil: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
