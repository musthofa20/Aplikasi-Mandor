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
import com.mandor.app.data.repository.AttendanceRepository
import com.mandor.app.data.repository.DuplicateAttendanceException
import com.mandor.app.data.repository.MissingEffectiveSalaryException
import com.mandor.app.domain.model.AttendanceStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class AttendanceRepositoryTest {

    @Test
    fun `PRESENT snapshots effective salary for attendance date while non-paid statuses pay zero`() = runTest {
        val emp = sampleEmployee("emp-1", isActive = true)
        val salaries = listOf(
            EmployeeSalaryHistoryEntity("s1", emp.id, 100_000L, "2026-12-01", 10L),
            EmployeeSalaryHistoryEntity("s2", emp.id, 125_000L, "2026-12-11", 20L),
        )
        val repo = createRepo(employees = listOf(emp), salaries = salaries)

        val beforeRaise = repo.createAttendance(emp.id, "2026-12-10", AttendanceStatus.PRESENT)
        val afterRaise = repo.createAttendance(emp.id, "2026-12-11", AttendanceStatus.PRESENT)
        val sickDay = repo.createAttendance(emp.id, "2026-12-12", AttendanceStatus.SICK)
        val permitDay = repo.createAttendance(emp.id, "2026-12-13", AttendanceStatus.PERMIT)
        val absentDay = repo.createAttendance(emp.id, "2026-12-14", AttendanceStatus.ABSENT)
        val holidayDay = repo.createAttendance(emp.id, "2026-12-15", AttendanceStatus.HOLIDAY)

        assertEquals(100_000L, beforeRaise.dailySalarySnapshot)
        assertEquals(125_000L, afterRaise.dailySalarySnapshot)
        assertEquals(0L, sickDay.dailySalarySnapshot)
        assertEquals(0L, permitDay.dailySalarySnapshot)
        assertEquals(0L, absentDay.dailySalarySnapshot)
        assertEquals(0L, holidayDay.dailySalarySnapshot)
    }

    @Test(expected = DuplicateAttendanceException::class)
    fun `duplicate attendance for same employee and date is rejected per BR-001`() = runTest {
        val emp = sampleEmployee("emp-1", isActive = true)
        val repo = createRepo(
            employees = listOf(emp),
            salaries = listOf(EmployeeSalaryHistoryEntity("s1", emp.id, 100_000L, "2026-12-01", 10L)),
        )

        repo.createAttendance(emp.id, "2026-12-18", AttendanceStatus.PRESENT)
        repo.createAttendance(emp.id, "2026-12-18", AttendanceStatus.SICK)
    }

    @Test(expected = IllegalStateException::class)
    fun `inactive worker cannot receive new attendance per BR-007`() = runTest {
        val emp = sampleEmployee("emp-1", isActive = false)
        val repo = createRepo(
            employees = listOf(emp),
            salaries = listOf(EmployeeSalaryHistoryEntity("s1", emp.id, 100_000L, "2026-12-01", 10L)),
        )

        repo.createAttendance(emp.id, "2026-12-18", AttendanceStatus.PRESENT)
    }

    @Test(expected = MissingEffectiveSalaryException::class)
    fun `PRESENT requires an effective salary on or before attendance date`() = runTest {
        val emp = sampleEmployee("emp-1", isActive = true)
        val repo = createRepo(employees = listOf(emp), salaries = emptyList())

        repo.createAttendance(emp.id, "2026-12-18", AttendanceStatus.PRESENT)
    }

    @Test
    fun `updateAttendance recalculates snapshot and records UPDATE audit log`() = runTest {
        val emp = sampleEmployee("emp-1", isActive = true)
        val auditDao = FakeAuditLogDao()
        var now = 1_000L
        val repo = AttendanceRepository(
            employeeDao = FakeEmployeeDao(listOf(emp)),
            salaryHistoryDao = FakeSalaryHistoryDao(
                listOf(EmployeeSalaryHistoryEntity("s1", emp.id, 120_000L, "2026-12-01", 10L)),
            ),
            attendanceDao = FakeAttendanceDao(),
            auditLogDao = auditDao,
            runInTransaction = { block -> block() },
            clockMillis = { now },
        )

        val created = repo.createAttendance(emp.id, "2026-12-18", AttendanceStatus.PRESENT)
        assertEquals(120_000L, created.dailySalarySnapshot)

        now = 2_000L
        val changedToSick = repo.updateAttendance(emp.id, "2026-12-18", AttendanceStatus.SICK, notes = "Demam")
        assertEquals(AttendanceStatus.SICK, changedToSick.status)
        assertEquals(0L, changedToSick.dailySalarySnapshot)
        assertEquals("Demam", changedToSick.notes)
        assertEquals(2_000L, changedToSick.updatedAt)

        now = 3_000L
        val changedBackToPresent = repo.updateAttendance(emp.id, "2026-12-18", AttendanceStatus.PRESENT, notes = null)
        assertEquals(120_000L, changedBackToPresent.dailySalarySnapshot)
        assertEquals(listOf("CREATE", "UPDATE", "UPDATE"), auditDao.logs.map { it.action })
    }

    private fun createRepo(
        employees: List<EmployeeEntity>,
        salaries: List<EmployeeSalaryHistoryEntity>,
    ): AttendanceRepository = AttendanceRepository(
        employeeDao = FakeEmployeeDao(employees),
        salaryHistoryDao = FakeSalaryHistoryDao(salaries),
        attendanceDao = FakeAttendanceDao(),
        auditLogDao = FakeAuditLogDao(),
        runInTransaction = { block -> block() },
        clockMillis = { 1_000L },
    )

    private fun sampleEmployee(id: String, isActive: Boolean) = EmployeeEntity(
        id = id,
        employeeCode = "PKJ-001",
        name = "Budi",
        isActive = isActive,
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

    private class FakeSalaryHistoryDao(initial: List<EmployeeSalaryHistoryEntity>) : SalaryHistoryDao {
        private val data = MutableStateFlow(initial)
        override fun observeByEmployee(employeeId: String): Flow<List<EmployeeSalaryHistoryEntity>> = data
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
        ): Flow<EmployeeSalaryHistoryEntity?> = MutableStateFlow(null)
        override suspend fun insert(entry: EmployeeSalaryHistoryEntity) { data.value += entry }
    }

    private class FakeAttendanceDao : AttendanceDao {
        private val data = MutableStateFlow<List<AttendanceEntity>>(emptyList())
        override fun observeByDate(date: String): Flow<List<AttendanceEntity>> =
            data.map { it.filter { a -> a.attendanceDate == date } }
        override fun observeStatusCountsForDate(date: String): Flow<List<AttendanceStatusCount>> = MutableStateFlow(emptyList())
        override fun observeTotalSalaryForDate(date: String): Flow<Long> = MutableStateFlow(0L)
        override suspend fun getByEmployeeAndDate(employeeId: String, date: String): AttendanceEntity? =
            data.value.firstOrNull { it.employeeId == employeeId && it.attendanceDate == date }
        override suspend fun countByEmployeeFromDate(employeeId: String, fromDate: String): Int =
            data.value.count { it.employeeId == employeeId && it.attendanceDate >= fromDate }
        override suspend fun getByEmployeeFromDate(employeeId: String, fromDate: String): List<AttendanceEntity> =
            data.value.filter { it.employeeId == employeeId && it.attendanceDate >= fromDate }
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
        override suspend fun insert(attendance: AttendanceEntity) {
            if (getByEmployeeAndDate(attendance.employeeId, attendance.attendanceDate) != null) {
                throw IllegalStateException("UNIQUE constraint failed")
            }
            data.value += attendance
        }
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
