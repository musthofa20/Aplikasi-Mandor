package com.mandor.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mandor.app.data.local.entity.AppSettingEntity
import com.mandor.app.data.local.entity.AttendanceEntity
import com.mandor.app.data.local.entity.AuditLogEntity
import com.mandor.app.data.local.entity.EmployeeEntity
import com.mandor.app.data.local.entity.EmployeeSalaryHistoryEntity
import com.mandor.app.data.local.entity.FuelTransactionEntity

@Dao
interface BackupDao {
    @Query("SELECT * FROM employees ORDER BY created_at ASC")
    suspend fun getAllEmployees(): List<EmployeeEntity>

    @Query("SELECT * FROM employee_salary_history ORDER BY created_at ASC")
    suspend fun getAllSalaryHistories(): List<EmployeeSalaryHistoryEntity>

    @Query("SELECT * FROM attendances ORDER BY attendance_date ASC, created_at ASC")
    suspend fun getAllAttendances(): List<AttendanceEntity>

    @Query("SELECT * FROM fuel_transactions ORDER BY transaction_date ASC, created_at ASC")
    suspend fun getAllFuelTransactions(): List<FuelTransactionEntity>

    @Query("SELECT * FROM audit_logs ORDER BY created_at ASC")
    suspend fun getAllAuditLogs(): List<AuditLogEntity>

    @Query("SELECT * FROM app_settings ORDER BY setting_key ASC")
    suspend fun getAllSettings(): List<AppSettingEntity>

    @Query("DELETE FROM fuel_transactions")
    suspend fun clearFuelTransactions()

    @Query("DELETE FROM attendances")
    suspend fun clearAttendances()

    @Query("DELETE FROM employee_salary_history")
    suspend fun clearSalaryHistories()

    @Query("DELETE FROM audit_logs")
    suspend fun clearAuditLogs()

    @Query("DELETE FROM app_settings")
    suspend fun clearSettings()

    @Query("DELETE FROM employees")
    suspend fun clearEmployees()

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertEmployees(items: List<EmployeeEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSalaryHistories(items: List<EmployeeSalaryHistoryEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAttendances(items: List<AttendanceEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertFuelTransactions(items: List<FuelTransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAuditLogs(items: List<AuditLogEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSettings(items: List<AppSettingEntity>)
}
