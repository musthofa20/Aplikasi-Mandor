package com.mandor.app

import com.mandor.app.data.local.dao.AuditLogDao
import com.mandor.app.data.local.dao.EmployeeDao
import com.mandor.app.data.local.entity.AuditLogEntity
import com.mandor.app.data.local.entity.EmployeeEntity
import com.mandor.app.data.repository.EmployeeInput
import com.mandor.app.data.repository.EmployeeRepository
import com.mandor.app.domain.employee.EmployeeCodeGenerator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmployeeDomainAndRepositoryTest {

    @Test
    fun `employee code generator produces sequential PKJ codes`() {
        assertEquals("PKJ-001", EmployeeCodeGenerator.nextCode(emptyList()))
        assertEquals("PKJ-003", EmployeeCodeGenerator.nextCode(listOf("PKJ-001", "PKJ-002")))
        assertEquals("PKJ-011", EmployeeCodeGenerator.nextCode(listOf("pkj-010", "CUSTOM-1")))
    }

    @Test
    fun `create update and deactivate employee keeps history and logs audit`() = runTest {
        val employeeDao = FakeEmployeeDao()
        val auditDao = FakeAuditLogDao()
        var currentTime = 1_000L
        var nextId = 1
        val repo = EmployeeRepository(
            employeeDao = employeeDao,
            auditLogDao = auditDao,
            runInTransaction = { block -> block() },
            clockMillis = { currentTime },
            idGenerator = { "id-${nextId++}" },
        )

        val created = repo.createEmployee(
            EmployeeInput(
                name = "  Budi Santoso ",
                phone = "08123456789",
                joinDate = "2026-12-01",
            ),
        )
        assertEquals("PKJ-001", created.employeeCode)
        assertEquals("Budi Santoso", created.name)
        assertTrue(created.isActive)
        assertEquals(1, auditDao.logs.size)
        assertEquals("CREATE", auditDao.logs.last().action)

        currentTime = 2_000L
        val updated = repo.updateEmployee(
            created.id,
            EmployeeInput(
                name = "Budi S.",
                address = "Sleman",
                joinDate = "2026-12-01",
            ),
        )
        assertEquals("PKJ-001", updated.employeeCode)
        assertEquals(1_000L, updated.createdAt)
        assertEquals(2_000L, updated.updatedAt)
        assertEquals("UPDATE", auditDao.logs.last().action)

        currentTime = 3_000L
        val deactivated = repo.setEmployeeActive(created.id, isActive = false)
        assertFalse(deactivated.isActive)
        assertEquals("DEACTIVATE", auditDao.logs.last().action)
        assertEquals(1, employeeDao.records.value.size)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `createEmployee rejects blank name`() = runTest {
        val repo = EmployeeRepository(
            employeeDao = FakeEmployeeDao(),
            auditLogDao = FakeAuditLogDao(),
            runInTransaction = { block -> block() },
        )
        repo.createEmployee(EmployeeInput(name = "   "))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `createEmployee rejects invalid joinDate`() = runTest {
        val repo = EmployeeRepository(
            employeeDao = FakeEmployeeDao(),
            auditLogDao = FakeAuditLogDao(),
            runInTransaction = { block -> block() },
        )
        repo.createEmployee(EmployeeInput(name = "Budi", joinDate = "18-12-2026"))
    }

    private class FakeEmployeeDao : EmployeeDao {
        val records = MutableStateFlow<List<EmployeeEntity>>(emptyList())

        override fun observeActiveEmployees(): Flow<List<EmployeeEntity>> =
            records.map { list -> list.filter { it.isActive } }

        override fun observeActiveEmployeeCount(): Flow<Int> =
            records.map { list -> list.count { it.isActive } }

        override fun observeAllEmployees(): Flow<List<EmployeeEntity>> = records

        override fun searchEmployees(query: String, includeInactive: Boolean): Flow<List<EmployeeEntity>> =
            records.map { list ->
                list.filter { emp ->
                    (includeInactive || emp.isActive) &&
                        (query.isBlank() ||
                            emp.name.contains(query, ignoreCase = true) ||
                            emp.employeeCode.contains(query, ignoreCase = true))
                }
            }

        override suspend fun getAllEmployeeCodes(): List<String> =
            records.value.map { it.employeeCode }

        override suspend fun getById(id: String): EmployeeEntity? =
            records.value.firstOrNull { it.id == id }

        override suspend fun insert(employee: EmployeeEntity) {
            records.value = records.value + employee
        }

        override suspend fun update(employee: EmployeeEntity) {
            records.value = records.value.map { if (it.id == employee.id) employee else it }
        }
    }

    private class FakeAuditLogDao : AuditLogDao {
        val logs = mutableListOf<AuditLogEntity>()

        override fun observeRecent(limit: Int): Flow<List<AuditLogEntity>> =
            MutableStateFlow(logs.takeLast(limit))

        override suspend fun insert(log: AuditLogEntity) {
            logs.add(log)
        }
    }
}
