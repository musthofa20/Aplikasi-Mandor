package com.mandor.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mandor.app.data.local.entity.FuelTransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FuelTransactionDao {
    @Query("SELECT * FROM fuel_transactions WHERE transaction_date = :date ORDER BY created_at DESC")
    fun observeByDate(date: String): Flow<List<FuelTransactionEntity>>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM fuel_transactions WHERE transaction_date = :date")
    fun observeTotalAmountForDate(date: String): Flow<Long>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: FuelTransactionEntity)

    @Update
    suspend fun update(transaction: FuelTransactionEntity)

    @Query("DELETE FROM fuel_transactions WHERE id = :id")
    suspend fun deleteById(id: String)
}
