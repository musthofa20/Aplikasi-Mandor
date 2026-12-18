package com.mandor.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "audit_logs",
    indices = [
        Index(value = ["entity_type", "entity_id"]),
        Index(value = ["created_at"]),
    ],
)
data class AuditLogEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "entity_type")
    val entityType: String,
    @ColumnInfo(name = "entity_id")
    val entityId: String,
    @ColumnInfo(name = "action")
    val action: String,
    @ColumnInfo(name = "old_value")
    val oldValue: String? = null,
    @ColumnInfo(name = "new_value")
    val newValue: String? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)
