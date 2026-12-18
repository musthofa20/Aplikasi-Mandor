package com.mandor.app

import com.mandor.app.data.local.dao.AuditLogDao
import com.mandor.app.data.local.dao.EmployeeDao
import com.mandor.app.data.local.dao.FuelTransactionDao
import com.mandor.app.data.local.dao.FuelTransactionWithEmployeeRow
import com.mandor.app.data.local.dao.WorkerFuelRecapRow
import com.mandor.app.data.local.entity.AuditLogEntity
import com.mandor.app.data.local.entity.EmployeeEntity
import com.mandor.app.data.local.entity.FuelTransactionEntity
import com.mandor.app.data.repository.FuelRepository
import com.mandor.app.data.repository.FuelTransactionInput
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class FuelRepositoryTest {

    @Test
    fun `allows multiple BBM transactions per worker per day per PRD Example 4`() = runTest {
        val budi = EmployeeEntity("emp-1", "PKJ-001", "Budi", isActive = true, createdAt = 1L, updatedAt = 1L)
        val auditDao = FakeAuditLogDao()
        var seq = 1
        val repo = FuelRepository(
            employeeDao = FakeEmployeeDao(listOf(budi)),
            fuelTransactionDao = FakeFuelDao(listOf(budi)),
            auditLogDao = auditDao,
            runInTransaction = { block -> block() },
            clockMillis = { 1_000L + seq },
            idGenerator = { "fuel-${seq++}" },
        )

        repo.addTransaction(FuelTransactionInput(budi.id, "2026-12-18", 20_000L, "Pagi"))
        repo.addTransaction(FuelTransactionInput(budi.id, "2026-12-18", 15_000L, "Siang"))
        repo.addTransaction(FuelTransactionInput(budi.id, "2026-12-18", 25_000L, "Sore"))

        val overview = repo.observeFuelOverview("2026-12-18", "2026-12-18").first()
        assertEquals(3, overview.transactions.size)
        assertEquals(60_000L, overview.totalFuelAllWorkers)
        assertEquals(1, overview.workerTotals.size)
        assertEquals(3, overview.workerTotals.first().transactionCount)
        assertEquals(60_000L, overview.workerTotals.first().totalFuel)
    }

    @Test
    fun `update and delete BBM transaction update totals and log audit`() = runTest {
        val budi = EmployeeEntity("emp-1", "PKJ-001", "Budi", isActive = true, createdAt = 1L, updatedAt = 1L)
        val auditDao = FakeAuditLogDao()
        var now = 1_000L
        var seq = 1
        val repo = FuelRepository(
            employeeDao = FakeEmployeeDao(listOf(budi)),
            fuelTransactionDao = FakeFuelDao(listOf(budi)),
            auditLogDao = auditDao,
            runInTransaction = { block -> block() },
            clockMillis = { now },
            idGenerator = { "id-${seq++}" },
        )

        val created = repo.addTransaction(FuelTransactionInput(budi.id, "2026-12-18", 30_000L, "Pertalite"))
        now = 2_000L
        val updated = repo.updateTransaction(created.id, FuelTransactionInput(budi.id, "2026-12-18", 45_000L, "Pertamax"))
        assertEquals(45_000L, updated.amount)
        assertEquals(1_000L, updated.createdAt)
        assertEquals(2_000L, updated.updatedAt)

        val afterUpdate = repo.observeFuelOverview("2026-12-18", "2026-12-18").first()
        assertEquals(45_000L, afterUpdate.totalFuelAllWorkers)

        now = 3_000L
        repo.deleteTransaction(created.id)
        val afterDelete = repo.observeFuelOverview("2026-12-18", "2026-12-18").first()
        assertEquals(0, afterDelete.transactions.size)
        assertEquals(0L, afterDelete.totalFuelAllWorkers)
        assertEquals(listOf("CREATE", "UPDATE", "DELETE"), auditDao.logs.map { it.action })
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects non-positive BBM amount`() = runTest {
        val budi = EmployeeEntity("emp-1", "PKJ-001", "Budi", isActive = true, createdAt = 1L, updatedAt = 1L)
        val repo = FuelRepository(
            employeeDao = FakeEmployeeDao(listOf(budi)),
            fuelTransactionDao = FakeFuelDao(listOf(budi)),
            auditLogDao = FakeAuditLogDao(),
            runInTransaction = { block -> block() },
        )
        repo.addTransaction(FuelTransactionInput(budi.id, "2026-12-18", 0L))
    }

    @Test(expected = IllegalStateException::class)
    fun `rejects new BBM transaction for inactive employee`() = runTest {
        val inactive = EmployeeEntity("emp-2", "PKJ-002", "Tono", isActive = false, createdAt = 1L, updatedAt = 1L)
        val repo = FuelRepository(
            employeeDao = FakeEmployeeDao(listOf(inactive)),
            fuelTransactionDao = FakeFuelDao(listOf(inactive)),
            auditLogDao = FakeAuditLogDao(),
            runInTransaction = { block -> block() },
        )
        repo.addTransaction(FuelTransactionInput(inactive.id, "2026-12-18", 20_000L))
    }

    private class FakeEmployeeDao(initial: List<EmployeeEntity>) : EmployeeDao {
        private val data = MutableStateFlow(initial)
        override fun observeActiveEmployees(): Flow<List<EmployeeEntity>> = data
        override fun observeActiveEmployeeCount(): Flow<Int> = MutableStateFlow(data.value.count { it.isActive })
        override fun observeAllEmployees(): Flow<List<EmployeeEntity>> = data
        override fun searchEmployees(query: String, includeInactive: Boolean): Flow<List<EmployeeEntity>> = data
        override suspend fun getAllEmployeeCodes(): List<String> = emptyList()
        override suspend fun getById(id: String): EmployeeEntity? = data.value.firstOrNull { it.id == id }
        override suspend fun insert(employee: EmployeeEntity) {}
        override suspend fun update(employee: EmployeeEntity) {}
    }

    private class FakeFuelDao(
        private val employees: List<EmployeeEntity>,
    ) : FuelTransactionDao {
        private val data = MutableStateFlow<List<FuelTransactionEntity>>(emptyList())

        override fun observeByDate(date: String): Flow<List<FuelTransactionEntity>> =
            data.map { it.filter { f -> f.transactionDate == date } }

        override fun observeTotalAmountForDate(date: String): Flow<Long> =
            data.map { it.filter { f -> f.transactionDate == date }.sumOf { f -> f.amount } }

        override suspend fun getById(id: String): FuelTransactionEntity? =
            data.value.firstOrNull { it.id == id }

        override fun observeTransactionsInRange(
            startDate: String,
            endDate: String,
            employeeId: String?,
        ): Flow<List<FuelTransactionWithEmployeeRow>> = data.map { list ->
            list.filter { tx ->
                tx.transactionDate in startDate..endDate &&
                    (employeeId == null || tx.employeeId == employeeId)
            }.mapNotNull { tx ->
                val emp = employees.firstOrNull { it.id == tx.employeeId } ?: return@mapNotNull null
                FuelTransactionWithEmployeeRow(
                    id = tx.id,
                    employeeId = tx.employeeId,
                    employeeCode = emp.employeeCode,
                    employeeName = emp.name,
                    employeeIsActive = emp.isActive,
                    transactionDate = tx.transactionDate,
                    amount = tx.amount,
                    description = tx.description,
                    createdAt = tx.createdAt,
                    updatedAt = tx.updatedAt,
                )
            }
        }

        override fun observeFuelRecapByRange(
            startDate: String,
            endDate: String,
            employeeId: String?,
        ): Flow<List<WorkerFuelRecapRow>> = data.map { list ->
            val inRange = list.filter { it.transactionDate in startDate..endDate }
            employees
                .filter { employeeId == null || it.id == employeeId }
                .mapNotNull { emp ->
                    val rows = inRange.filter { it.employeeId == emp.id }
                    if (rows.isEmpty()) return@mapNotNull null
                    WorkerFuelRecapRow(
                        employeeId = emp.id,
                        employeeCode = emp.employeeCode,
                        employeeName = emp.name,
                        isActive = emp.isActive,
                        transactionCount = rows.size,
                        totalFuel = rows.sumOf { it.amount },
                    )
                }
        }

        override suspend fun insert(transaction: FuelTransactionEntity) {
            data.value += transaction
        }

        override suspend fun update(transaction: FuelTransactionEntity) {
            data.value = data.value.map { if (it.id == transaction.id) transaction else it }
        }

        override suspend fun deleteById(id: String) {
            data.value = data.value.filterNot { it.id == id }
        }
    }

    private class FakeAuditLogDao : AuditLogDao {
        val logs = mutableListOf<AuditLogEntity>()
        override fun observeRecent(limit: Int): Flow<List<AuditLogEntity>> = MutableStateFlow(logs)
        override suspend fun insert(log: AuditLogEntity) { logs.add(log) }
    }
}
