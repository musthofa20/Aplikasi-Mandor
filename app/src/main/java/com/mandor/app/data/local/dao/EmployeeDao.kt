package com.mandor.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mandor.app.data.local.entity.EmployeeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EmployeeDao {
    @Query("SELECT * FROM employees WHERE is_active = 1 ORDER BY name ASC")
    fun observeActiveEmployees(): Flow<List<EmployeeEntity>>

    @Query("SELECT COUNT(*) FROM employees WHERE is_active = 1")
    fun observeActiveEmployeeCount(): Flow<Int>

    @Query("SELECT * FROM employees ORDER BY is_active DESC, name ASC")
    fun observeAllEmployees(): Flow<List<EmployeeEntity>>

    @Query(
        """
        SELECT * FROM employees
        WHERE (:includeInactive = 1 OR is_active = 1)
          AND (
            :query = ''
            OR name LIKE '%' || :query || '%' COLLATE NOCASE
            OR employee_code LIKE '%' || :query || '%' COLLATE NOCASE
          )
        ORDER BY is_active DESC, name ASC
        """
    )
    fun searchEmployees(
        query: String,
        includeInactive: Boolean,
    ): Flow<List<EmployeeEntity>>

    @Query("SELECT employee_code FROM employees")
    suspend fun getAllEmployeeCodes(): List<String>

    @Query("SELECT * FROM employees WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): EmployeeEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(employee: EmployeeEntity)

    @Update
    suspend fun update(employee: EmployeeEntity)
}
