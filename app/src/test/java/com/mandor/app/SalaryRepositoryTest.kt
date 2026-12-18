package com.mandor.app

import com.mandor.app.data.local.dao.AttendanceDao
import com.mandor.app.data.local.dao.AttendanceStatusCount
import com.mandor.app.data.local.dao.AuditLogDao
import com.mandor.app.data.local.dao.EmployeeDao
import com.mandor.app.data.local.dao.SalaryHistoryDao
import com.mandor.app.data.local.dao.WorkerSalaryRecapRow
import com.mandor.app.data.local.entity.AttendanceEntity
import com.mandor.app.data.local.entity.AuditLogEntity
import com.mandor.app.data.local.entity.EmployeeEntity
import com.mandor.app.data.local.entity.EmployeeSalaryHistoryEntity
import com.mandor.app.data.repository.SalaryChangeInput
import com.mandor.app.data.repository.SalaryRepository
import com.mandor.app.domain.model.AttendanceStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SalaryRepositoryTest {

    @Test
    fun `effective salary resolves latest entry on or before target date`() = runTest {
        val employee = sampleEmployee("emp-1")
        val repo = createRepo(employees = listOf(employee))

        repo.addSalaryChange(
            SalaryChangeInput(
                employeeId = employee.id,
                dailySalary = 100_000L,
                effectiveDate = "2026-12-01",
            ),
        )
        repo.addSalaryChange(
            SalaryChangeInput(
                employeeId = employee.id,
                dailySalary = 125_000L,
                effectiveDate = "2026-12-11",
            ),
        )

        assertNull(repo.getEffectiveDailySalary(employee.id, "2026-11-30"))
        assertEquals(100_000L, repo.getEffectiveDailySalary(employee.id, "2026-12-01"))
        assertEquals(100_000L, repo.getEffectiveDailySalary(employee.id, "2026-12-10"))
        assertEquals(125_000L, repo.getEffectiveDailySalary(employee.id, "2026-12-11"))
        assertEquals(125_000L, repo.getEffectiveDailySalary(employee.id, "2026-12-17"))
    }

    @Test(expected = IllegalStateException::class)
    fun `retroactive change without confirmation is rejected`() = runTest {
        val employee = sampleEmployee("emp-1")
        val existingAttendance = AttendanceEntity(
            id = "att-1",
            employeeId = employee.id,
            attendanceDate = "2026-12-10",
            status = AttendanceStatus.PRESENT,
            dailySalarySnapshot = 100_000L,
            createdAt = 1_000L,
            updatedAt = 1_000L,
        )
        val repo = createRepo(
            employees = listOf(employee),
            attendances = listOf(existingAttendance),
        )

        repo.addSalaryChange(
            input = SalaryChangeInput(
                employeeId = employee.id,
                dailySalary = 120_000L,
                effectiveDate = "2026-12-05",
            ),
            confirmRetroactiveCorrection = false,
        )
    }

    @Test
    fun `confirmed retroactive salary updates only affected PRESENT records and writes audit logs`() = runTest {
        val employee = sampleEmployee("emp-1")
        val attendanceDao = FakeAttendanceDao(
            initial = listOf(
                AttendanceEntity(
                    id = "att-present-old",
                    employeeId = employee.id,
                    attendanceDate = "2026-12-05",
                    status = AttendanceStatus.PRESENT,
                    dailySalarySnapshot = 100_000L,
                    createdAt = 1_000L,
                    updatedAt = 1_000L,
                ),
                AttendanceEntity(
                    id = "att-sick",
                    employeeId = employee.id,
                    attendanceDate = "2026-12-06",
                    status = AttendanceStatus.SICK,
                    dailySalarySnapshot = 0L,
                    createdAt = 1_000L,
                    updatedAt = 1_000L,
                ),
                AttendanceEntity(
                    id = "att-present-newer-raise",
                    employeeId = employee.id,
                    attendanceDate = "2026-12-12",
                    status = AttendanceStatus.PRESENT,
                    dailySalarySnapshot = 130_000L,
                    createdAt = 1_000L,
                    updatedAt = 1_000L,
                ),
            ),
        )
        val auditDao = FakeAuditLogDao()
        val salaryDao = FakeSalaryHistoryDao(
            initial = listOf(
                EmployeeSalaryHistoryEntity(
                    id = "sal-1",
                    employeeId = employee.id,
                    dailySalary = 100_000L,
                    effectiveDate = "2026-12-01",
                    createdAt = 100L,
                ),
                EmployeeSalaryHistoryEntity(
                    id = "sal-2",
                    employeeId = employee.id,
                    dailySalary = 130_000L,
                    effectiveDate = "2026-12-11",
                    createdAt = 200L,
                ),
            ),
        )
        val repo = SalaryRepository(
            employeeDao = FakeEmployeeDao(listOf(employee)),
            salaryHistoryDao = salaryDao,
            attendanceDao = attendanceDao,
            auditLogDao = auditDao,
            runInTransaction = { block -> block() },
            clockMillis = { 5_000L },
        )

        val preview = repo.previewSalaryChange(employee.id, "2026-12-04")
        assertEquals(3, preview.affectedAttendanceCount)

        val result = repo.addSalaryChange(
            input = SalaryChangeInput(
                employeeId = employee.id,
                dailySalary = 115_000L,
                effectiveDate = "2026-12-04",
                notes = "Koreksi tarif Desember",
            ),
            confirmRetroactiveCorrection = true,
        )

        assertEquals(1, result.correctedAttendanceCount)
        assertEquals(115_000L, attendanceDao.getByEmployeeAndDate(employee.id, "2026-12-05")?.dailySalarySnapshot)
        assertEquals(0L, attendanceDao.getByEmployeeAndDate(employee.id, "2026-12-06")?.dailySalarySnapshot)
        assertEquals(130_000L, attendanceDao.getByEmployeeAndDate(employee.id, "2026-12-12")?.dailySalarySnapshot)
        assertEquals(listOf("CREATE_RETROACTIVE", "RETROACTIVE_SALARY_CORRECTION"), auditDao.logs.map { it.action })
    }

    @Test(expected = IllegalArgumentException::class)
    fun `negative daily salary is rejected`() = runTest {
        val employee = sampleEmployee("emp-1")
        val repo = createRepo(employees = listOf(employee))
        repo.addSalaryChange(
            SalaryChangeInput(
                employeeId = employee.id,
                dailySalary = -500L,
                effectiveDate = "2026-12-01",
            ),
        )
    }

    private fun createRepo(
        employees: List<EmployeeEntity>,
        attendances: List<AttendanceEntity> = emptyList(),
    ): SalaryRepository = SalaryRepository(
        employeeDao = FakeEmployeeDao(employees),
        salaryHistoryDao = FakeSalaryHistoryDao(),
        attendanceDao = FakeAttendanceDao(attendances),
        auditLogDao = FakeAuditLogDao(),
        runInTransaction = { block -> block() },
        clockMillis = { 1_000L },
    )

    private fun sampleEmployee(id: String) = EmployeeEntity(
        id = id,
        employeeCode = "PKJ-001",
        name = "Budi",
        isActive = true,
        createdAt = 100L,
        updatedAt = 100L,
    )

    private class FakeEmployeeDao(initial: List<EmployeeEntity>) : EmployeeDao {
        private val data = MutableStateFlow(initial)
        override fun observeActiveEmployees(): Flow<List<EmployeeEntity>> = data.map { it.filter { e -> e.isActive } }
        override fun observeActiveEmployeeCount(): Flow<Int> = data.map { it.count { e -> e.isActive } }
        override fun observeAllEmployees(): Flow<List<EmployeeEntity>> = data
        override fun searchEmployees(query: String, includeInactive: Boolean): Flow<List<EmployeeEntity>> = data
        override suspend fun getAllEmployeeCodes(): List<String> = data.value.map { it.employeeCode }
        override suspend fun getById(id: String): EmployeeEntity? = data.value.firstOrNull { it.id == id }
        override suspend fun insert(employee: EmployeeEntity) { data.value += employee }
        override suspend fun update(employee: EmployeeEntity) {
            data.value = data.value.map { if (it.id == employee.id) employee else it }
        }
    }

    private class FakeSalaryHistoryDao(
        initial: List<EmployeeSalaryHistoryEntity> = emptyList(),
    ) : SalaryHistoryDao {
        private val data = MutableStateFlow(initial)

        override fun observeByEmployee(employeeId: String): Flow<List<EmployeeSalaryHistoryEntity>> =
            data.map { list ->
                list.filter { it.employeeId == employeeId }
                    .sortedWith(compareByDescending<EmployeeSalaryHistoryEntity> { it.effectiveDate }.thenByDescending { it.createdAt })
            }

        override suspend fun getEffectiveSalaryForDate(
            employeeId: String,
            targetDate: String,
        ): EmployeeSalaryHistoryEntity? =
            data.value
                .filter { it.employeeId == employeeId && it.effectiveDate <= targetDate }
                .sortedWith(compareByDescending<EmployeeSalaryHistoryEntity> { it.effectiveDate }.thenByDescending { it.createdAt })
                .firstOrNull()

        override fun observeEffectiveSalaryForDate(
            employeeId: String,
            targetDate: String,
        ): Flow<EmployeeSalaryHistoryEntity?> =
            data.map {
                it.filter { entry -> entry.employeeId == employeeId && entry.effectiveDate <= targetDate }
                    .sortedWith(compareByDescending<EmployeeSalaryHistoryEntity> { e -> e.effectiveDate }.thenByDescending { e -> e.createdAt })
                    .firstOrNull()
            }

        override suspend fun insert(entry: EmployeeSalaryHistoryEntity) {
            data.value += entry
        }
    }

    private class FakeAttendanceDao(
        initial: List<AttendanceEntity> = emptyList(),
    ) : AttendanceDao {
        private val data = MutableStateFlow(initial)
        override fun observeByDate(date: String): Flow<List<AttendanceEntity>> = data
        override fun observeStatusCountsForDate(date: String): Flow<List<AttendanceStatusCount>> = MutableStateFlow(emptyList())
        override fun observeTotalSalaryForDate(date: String): Flow<Long> = MutableStateFlow(0L)
        override suspend fun getByEmployeeAndDate(employeeId: String, date: String): AttendanceEntity? =
            data.value.firstOrNull { it.employeeId == employeeId && it.attendanceDate == date }
        override suspend fun countByEmployeeFromDate(employeeId: String, fromDate: String): Int =
            data.value.count { it.employeeId == employeeId && it.attendanceDate >= fromDate }
        override suspend fun getByEmployeeFromDate(employeeId: String, fromDate: String): List<AttendanceEntity> =
            data.value.filter { it.employeeId == employeeId && it.attendanceDate >= fromDate }.sortedBy { it.attendanceDate }
        override fun observeSalaryRecapByRange(
            startDate: String,
            endDate: String,
            employeeId: String?,
        ): Flow<List<WorkerSalaryRecapRow>> = MutableStateFlow(emptyList())
        override fun observeEmployeeAttendancesInRange(
            employeeId: String,
            startDate: String,
            endDate: String,
        ): Flow<List<AttendanceEntity>> = MutableStateFlow(emptyList())
        override suspend fun insert(attendance: AttendanceEntity) { data.value += attendance }
        override suspend fun update(attendance: AttendanceEntity) {
            data.value = data.value.map { if (it.id == attendance.id) attendance else it }
        }
    }

    private class FakeAuditLogDao : AuditLogDao {
        val logs = mutableListOf<AuditLogEntity>()
        override fun observeRecent(limit: Int): Flow<List<AuditLogEntity>> = MutableStateFlow(logs)
        override suspend fun insert(log: AuditLogEntity) { logs.add(log) }
    }
}
