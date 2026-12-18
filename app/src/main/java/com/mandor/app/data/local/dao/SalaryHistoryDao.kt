package com.mandor.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mandor.app.data.local.entity.EmployeeSalaryHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SalaryHistoryDao {
    @Query(
        """
        SELECT * FROM employee_salary_history
        WHERE employee_id = :employeeId
        ORDER BY effective_date DESC, created_at DESC
        """
    )
    fun observeByEmployee(employeeId: String): Flow<List<EmployeeSalaryHistoryEntity>>

    @Query(
        """
        SELECT * FROM employee_salary_history
        WHERE employee_id = :employeeId AND effective_date <= :targetDate
        ORDER BY effective_date DESC, created_at DESC
        LIMIT 1
        """
    )
    suspend fun getEffectiveSalaryForDate(
        employeeId: String,
        targetDate: String,
    ): EmployeeSalaryHistoryEntity?

    @Query(
        """
        SELECT * FROM employee_salary_history
        WHERE employee_id = :employeeId AND effective_date <= :targetDate
        ORDER BY effective_date DESC, created_at DESC
        LIMIT 1
        """
    )
    fun observeEffectiveSalaryForDate(
        employeeId: String,
        targetDate: String,
    ): Flow<EmployeeSalaryHistoryEntity?>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entry: EmployeeSalaryHistoryEntity)
}
