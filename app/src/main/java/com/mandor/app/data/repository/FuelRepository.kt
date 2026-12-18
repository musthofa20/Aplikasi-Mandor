package com.mandor.app.data.repository

import com.mandor.app.core.util.MandorDateTime
import com.mandor.app.data.local.dao.AuditLogDao
import com.mandor.app.data.local.dao.EmployeeDao
import com.mandor.app.data.local.dao.FuelTransactionDao
import com.mandor.app.data.local.dao.FuelTransactionWithEmployeeRow
import com.mandor.app.data.local.dao.WorkerFuelRecapRow
import com.mandor.app.data.local.entity.AuditLogEntity
import com.mandor.app.data.local.entity.FuelTransactionEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.util.UUID

data class FuelTransactionInput(
    val employeeId: String,
    val transactionDate: String,
    val amount: Long,
    val description: String? = null,
)

data class FuelOverview(
    val startDate: String,
    val endDate: String,
    val transactions: List<FuelTransactionWithEmployeeRow> = emptyList(),
    val workerTotals: List<WorkerFuelRecapRow> = emptyList(),
    val totalFuelAllWorkers: Long = 0L,
)

class FuelRepository(
    private val employeeDao: EmployeeDao,
    private val fuelTransactionDao: FuelTransactionDao,
    private val auditLogDao: AuditLogDao,
    private val runInTransaction: suspend (suspend () -> Unit) -> Unit,
    private val clockMillis: () -> Long = MandorDateTime::nowEpochMillis,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
) {
    fun observeFuelOverview(
        startDate: String,
        endDate: String,
        employeeId: String? = null,
    ): Flow<FuelOverview> =
        combine(
            fuelTransactionDao.observeTransactionsInRange(startDate, endDate, employeeId),
            fuelTransactionDao.observeFuelRecapByRange(startDate, endDate, employeeId),
        ) { transactions, recapRows ->
            FuelOverview(
                startDate = startDate,
                endDate = endDate,
                transactions = transactions,
                workerTotals = recapRows,
                totalFuelAllWorkers = recapRows.sumOf { it.totalFuel },
            )
        }

    suspend fun addTransaction(input: FuelTransactionInput): FuelTransactionEntity {
        require(input.amount > 0L) { "Nominal BBM harus lebih dari Rp0" }
        val normalizedDate = normalizeRequiredDate(input.transactionDate)
        val normalizedDesc = input.description?.trim()?.takeIf { it.isNotEmpty() }
        val now = clockMillis()

        lateinit var created: FuelTransactionEntity
        runInTransaction {
            val employee = employeeDao.getById(input.employeeId)
                ?: throw IllegalArgumentException("Pekerja tidak ditemukan")
            if (!employee.isActive) {
                throw IllegalStateException("Pekerja tidak aktif tidak dapat ditambahkan transaksi BBM baru")
            }

            created = FuelTransactionEntity(
                id = idGenerator(),
                employeeId = employee.id,
                transactionDate = normalizedDate,
                amount = input.amount,
                description = normalizedDesc,
                createdAt = now,
                updatedAt = now,
            )
            fuelTransactionDao.insert(created)
            auditLogDao.insert(
                AuditLogEntity(
                    id = idGenerator(),
                    entityType = ENTITY_TYPE,
                    entityId = created.id,
                    action = "CREATE",
                    oldValue = null,
                    newValue = "employee=${employee.employeeCode}|date=$normalizedDate|amount=${created.amount}|desc=${normalizedDesc.orEmpty()}",
                    createdAt = now,
                ),
            )
        }
        return created
    }

    suspend fun updateTransaction(
        transactionId: String,
        input: FuelTransactionInput,
    ): FuelTransactionEntity {
        require(input.amount > 0L) { "Nominal BBM harus lebih dari Rp0" }
        val normalizedDate = normalizeRequiredDate(input.transactionDate)
        val normalizedDesc = input.description?.trim()?.takeIf { it.isNotEmpty() }
        val now = clockMillis()

        lateinit var updated: FuelTransactionEntity
        runInTransaction {
            val existing = fuelTransactionDao.getById(transactionId)
                ?: throw IllegalArgumentException("Transaksi BBM tidak ditemukan")
            val employee = employeeDao.getById(input.employeeId)
                ?: throw IllegalArgumentException("Pekerja tidak ditemukan")

            updated = existing.copy(
                employeeId = employee.id,
                transactionDate = normalizedDate,
                amount = input.amount,
                description = normalizedDesc,
                updatedAt = now,
            )
            fuelTransactionDao.update(updated)
            auditLogDao.insert(
                AuditLogEntity(
                    id = idGenerator(),
                    entityType = ENTITY_TYPE,
                    entityId = existing.id,
                    action = "UPDATE",
                    oldValue = "employeeId=${existing.employeeId}|date=${existing.transactionDate}|amount=${existing.amount}|desc=${existing.description.orEmpty()}",
                    newValue = "employeeId=${updated.employeeId}|date=${updated.transactionDate}|amount=${updated.amount}|desc=${updated.description.orEmpty()}",
                    createdAt = now,
                ),
            )
        }
        return updated
    }

    suspend fun deleteTransaction(transactionId: String) {
        val now = clockMillis()
        runInTransaction {
            val existing = fuelTransactionDao.getById(transactionId)
                ?: throw IllegalArgumentException("Transaksi BBM tidak ditemukan")

            fuelTransactionDao.deleteById(existing.id)
            auditLogDao.insert(
                AuditLogEntity(
                    id = idGenerator(),
                    entityType = ENTITY_TYPE,
                    entityId = existing.id,
                    action = "DELETE",
                    oldValue = "employeeId=${existing.employeeId}|date=${existing.transactionDate}|amount=${existing.amount}|desc=${existing.description.orEmpty()}",
                    newValue = null,
                    createdAt = now,
                ),
            )
        }
    }

    private fun normalizeRequiredDate(raw: String): String {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { "Tanggal transaksi wajib diisi" }
        return runCatching { LocalDate.parse(trimmed).toString() }
            .getOrElse {
                throw IllegalArgumentException("Format tanggal transaksi harus YYYY-MM-DD")
            }
    }

    private companion object {
        const val ENTITY_TYPE = "fuel_transaction"
    }
}
