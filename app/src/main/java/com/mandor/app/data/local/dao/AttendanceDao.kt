package com.mandor.app.data.local.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mandor.app.data.local.entity.AttendanceEntity
import com.mandor.app.domain.model.AttendanceStatus
import kotlinx.coroutines.flow.Flow

data class AttendanceStatusCount(
    @ColumnInfo(name = "status")
    val status: AttendanceStatus,
    @ColumnInfo(name = "total")
    val total: Int,
)

@Dao
interface AttendanceDao {
    @Query("SELECT * FROM attendances WHERE attendance_date = :date ORDER BY created_at ASC")
    fun observeByDate(date: String): Flow<List<AttendanceEntity>>

    @Query(
        """
        SELECT status, COUNT(*) AS total
        FROM attendances
        WHERE attendance_date = :date
        GROUP BY status
        """
    )
    fun observeStatusCountsForDate(date: String): Flow<List<AttendanceStatusCount>>

    @Query(
        """
        SELECT COALESCE(
            SUM(CASE WHEN status = 'PRESENT' THEN daily_salary_snapshot ELSE 0 END),
            0
        )
        FROM attendances
        WHERE attendance_date = :date
        """
    )
    fun observeTotalSalaryForDate(date: String): Flow<Long>

    @Query(
        """
        SELECT * FROM attendances
        WHERE employee_id = :employeeId AND attendance_date = :date
        LIMIT 1
        """
    )
    suspend fun getByEmployeeAndDate(employeeId: String, date: String): AttendanceEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(attendance: AttendanceEntity)

    @Update
    suspend fun update(attendance: AttendanceEntity)
}
