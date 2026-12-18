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

data class WorkerSalaryRecapRow(
    @ColumnInfo(name = "employee_id")
    val employeeId: String,
    @ColumnInfo(name = "employee_code")
    val employeeCode: String,
    @ColumnInfo(name = "employee_name")
    val employeeName: String,
    @ColumnInfo(name = "is_active")
    val isActive: Boolean,
    @ColumnInfo(name = "present_days")
    val presentDays: Int,
    @ColumnInfo(name = "sick_days")
    val sickDays: Int,
    @ColumnInfo(name = "permit_days")
    val permitDays: Int,
    @ColumnInfo(name = "absent_days")
    val absentDays: Int,
    @ColumnInfo(name = "holiday_days")
    val holidayDays: Int,
    @ColumnInfo(name = "total_salary")
    val totalSalary: Long,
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

    @Query(
        """
        SELECT COUNT(*) FROM attendances
        WHERE employee_id = :employeeId AND attendance_date >= :fromDate
        """
    )
    suspend fun countByEmployeeFromDate(employeeId: String, fromDate: String): Int

    @Query(
        """
        SELECT * FROM attendances
        WHERE employee_id = :employeeId AND attendance_date >= :fromDate
        ORDER BY attendance_date ASC
        """
    )
    suspend fun getByEmployeeFromDate(employeeId: String, fromDate: String): List<AttendanceEntity>

    @Query(
        """
        SELECT
            e.id AS employee_id,
            e.employee_code AS employee_code,
            e.name AS employee_name,
            e.is_active AS is_active,
            COUNT(CASE WHEN a.status = 'PRESENT' THEN 1 END) AS present_days,
            COUNT(CASE WHEN a.status = 'SICK' THEN 1 END) AS sick_days,
            COUNT(CASE WHEN a.status = 'PERMIT' THEN 1 END) AS permit_days,
            COUNT(CASE WHEN a.status = 'ABSENT' THEN 1 END) AS absent_days,
            COUNT(CASE WHEN a.status = 'HOLIDAY' THEN 1 END) AS holiday_days,
            COALESCE(SUM(CASE WHEN a.status = 'PRESENT' THEN a.daily_salary_snapshot ELSE 0 END), 0) AS total_salary
        FROM employees e
        INNER JOIN attendances a ON a.employee_id = e.id
        WHERE a.attendance_date BETWEEN :startDate AND :endDate
          AND (:employeeId IS NULL OR e.id = :employeeId)
        GROUP BY e.id, e.employee_code, e.name, e.is_active
        ORDER BY e.name ASC
        """
    )
    fun observeSalaryRecapByRange(
        startDate: String,
        endDate: String,
        employeeId: String?,
    ): Flow<List<WorkerSalaryRecapRow>>

    @Query(
        """
        SELECT * FROM attendances
        WHERE employee_id = :employeeId
          AND attendance_date BETWEEN :startDate AND :endDate
        ORDER BY attendance_date ASC
        """
    )
    fun observeEmployeeAttendancesInRange(
        employeeId: String,
        startDate: String,
        endDate: String,
    ): Flow<List<AttendanceEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(attendance: AttendanceEntity)

    @Update
    suspend fun update(attendance: AttendanceEntity)
}
