package com.mandor.app.data.local.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mandor.app.data.local.entity.FuelTransactionEntity
import kotlinx.coroutines.flow.Flow

data class FuelTransactionWithEmployeeRow(
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "employee_id")
    val employeeId: String,
    @ColumnInfo(name = "employee_code")
    val employeeCode: String,
    @ColumnInfo(name = "employee_name")
    val employeeName: String,
    @ColumnInfo(name = "employee_is_active")
    val employeeIsActive: Boolean,
    @ColumnInfo(name = "transaction_date")
    val transactionDate: String,
    @ColumnInfo(name = "amount")
    val amount: Long,
    @ColumnInfo(name = "description")
    val description: String?,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)

data class WorkerFuelRecapRow(
    @ColumnInfo(name = "employee_id")
    val employeeId: String,
    @ColumnInfo(name = "employee_code")
    val employeeCode: String,
    @ColumnInfo(name = "employee_name")
    val employeeName: String,
    @ColumnInfo(name = "is_active")
    val isActive: Boolean,
    @ColumnInfo(name = "transaction_count")
    val transactionCount: Int,
    @ColumnInfo(name = "total_fuel")
    val totalFuel: Long,
)

@Dao
interface FuelTransactionDao {
    @Query("SELECT * FROM fuel_transactions WHERE transaction_date = :date ORDER BY created_at DESC")
    fun observeByDate(date: String): Flow<List<FuelTransactionEntity>>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM fuel_transactions WHERE transaction_date = :date")
    fun observeTotalAmountForDate(date: String): Flow<Long>

    @Query("SELECT * FROM fuel_transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): FuelTransactionEntity?

    @Query(
        """
        SELECT
            f.id AS id,
            f.employee_id AS employee_id,
            e.employee_code AS employee_code,
            e.name AS employee_name,
            e.is_active AS employee_is_active,
            f.transaction_date AS transaction_date,
            f.amount AS amount,
            f.description AS description,
            f.created_at AS created_at,
            f.updated_at AS updated_at
        FROM fuel_transactions f
        INNER JOIN employees e ON e.id = f.employee_id
        WHERE f.transaction_date BETWEEN :startDate AND :endDate
          AND (:employeeId IS NULL OR f.employee_id = :employeeId)
        ORDER BY f.transaction_date DESC, f.created_at DESC
        """
    )
    fun observeTransactionsInRange(
        startDate: String,
        endDate: String,
        employeeId: String?,
    ): Flow<List<FuelTransactionWithEmployeeRow>>

    @Query(
        """
        SELECT
            e.id AS employee_id,
            e.employee_code AS employee_code,
            e.name AS employee_name,
            e.is_active AS is_active,
            COUNT(f.id) AS transaction_count,
            COALESCE(SUM(f.amount), 0) AS total_fuel
        FROM employees e
        INNER JOIN fuel_transactions f ON f.employee_id = e.id
        WHERE f.transaction_date BETWEEN :startDate AND :endDate
          AND (:employeeId IS NULL OR e.id = :employeeId)
        GROUP BY e.id, e.employee_code, e.name, e.is_active
        ORDER BY e.name ASC
        """
    )
    fun observeFuelRecapByRange(
        startDate: String,
        endDate: String,
        employeeId: String?,
    ): Flow<List<WorkerFuelRecapRow>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: FuelTransactionEntity)

    @Update
    suspend fun update(transaction: FuelTransactionEntity)

    @Query("DELETE FROM fuel_transactions WHERE id = :id")
    suspend fun deleteById(id: String)
}
