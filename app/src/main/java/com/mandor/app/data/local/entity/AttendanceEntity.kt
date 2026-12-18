package com.mandor.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mandor.app.domain.model.AttendanceStatus

@Entity(
    tableName = "attendances",
    foreignKeys = [
        ForeignKey(
            entity = EmployeeEntity::class,
            parentColumns = ["id"],
            childColumns = ["employee_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["employee_id", "attendance_date"], unique = true),
        Index(value = ["attendance_date"]),
    ],
)
data class AttendanceEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "employee_id")
    val employeeId: String,
    @ColumnInfo(name = "attendance_date")
    val attendanceDate: String,
    @ColumnInfo(name = "status")
    val status: AttendanceStatus,
    @ColumnInfo(name = "daily_salary_snapshot")
    val dailySalarySnapshot: Long,
    @ColumnInfo(name = "notes")
    val notes: String? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)
