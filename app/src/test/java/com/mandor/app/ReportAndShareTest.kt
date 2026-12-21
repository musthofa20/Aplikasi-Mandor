package com.mandor.app

import com.mandor.app.data.local.dao.AttendanceDao
import com.mandor.app.data.local.dao.AttendanceStatusCount
import com.mandor.app.data.local.dao.EmployeeDao
import com.mandor.app.data.local.dao.FuelTransactionDao
import com.mandor.app.data.local.dao.FuelTransactionWithEmployeeRow
import com.mandor.app.data.local.dao.WorkerFuelRecapRow
import com.mandor.app.data.local.dao.WorkerSalaryRecapRow
import com.mandor.app.data.local.entity.AttendanceEntity
import com.mandor.app.data.local.entity.EmployeeEntity
import com.mandor.app.data.local.entity.FuelTransactionEntity
import com.mandor.app.data.repository.ReportRepository
import com.mandor.app.domain.report.ReportShareType
import com.mandor.app.domain.report.ReportTextFormatter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportAndShareTest {

    @Test
    fun `report repository merges salary and fuel rows separately and computes total cost`() = runTest {
        val repo = ReportRepository(
            employeeDao = FakeReportEmployeeDao(
                listOf(
                    EmployeeEntity("emp-1", "PKJ-001", "Budi", phone = "081234567890", isActive = true, createdAt = 1L, updatedAt = 1L),
                    EmployeeEntity("emp-2", "PKJ-002", "Ani", phone = null, isActive = true, createdAt = 1L, updatedAt = 1L),
                    EmployeeEntity("emp-3", "PKJ-003", "Candra", phone = "+628111111111", isActive = true, createdAt = 1L, updatedAt = 1L),
                ),
            ),
            attendanceDao = FakeAttendanceRecapDao(
                listOf(
                    WorkerSalaryRecapRow("emp-1", "PKJ-001", "Budi", true, 5, 0, 0, 0, 0, 500_000L),
                    WorkerSalaryRecapRow("emp-2", "PKJ-002", "Ani", true, 4, 1, 0, 0, 0, 400_000L),
                ),
            ),
            fuelTransactionDao = FakeFuelRecapDao(
                listOf(
                    WorkerFuelRecapRow("emp-1", "PKJ-001", "Budi", true, 2, 50_000L),
                    WorkerFuelRecapRow("emp-3", "PKJ-003", "Candra", true, 1, 25_000L),
                ),
            ),
        )

        val summary = repo.observeReport("2026-12-01", "2026-12-07").first()
        assertEquals(3, summary.rows.size)
        assertEquals(9, summary.totalPresentDays)
        assertEquals(900_000L, summary.totalSalary)
        assertEquals(75_000L, summary.totalFuel)
        assertEquals(975_000L, summary.totalCost)

        val budi = summary.rows.first { it.employeeId == "emp-1" }
        assertEquals("081234567890", budi.employeePhone)
        assertEquals(500_000L, budi.totalSalary)
        assertEquals(50_000L, budi.totalFuel)
        assertEquals(550_000L, budi.totalCost)

        val candra = summary.rows.first { it.employeeId == "emp-3" }
        assertEquals(0L, candra.totalSalary)
        assertEquals(25_000L, candra.totalFuel)
        assertEquals(25_000L, candra.totalCost)
    }

    @Test
    fun `report formatter produces all six share formats cleanly`() = runTest {
        val repo = ReportRepository(
            employeeDao = FakeReportEmployeeDao(
                listOf(EmployeeEntity("emp-1", "PKJ-001", "Budi", phone = "081234567890", isActive = true, createdAt = 1L, updatedAt = 1L)),
            ),
            attendanceDao = FakeAttendanceRecapDao(
                listOf(WorkerSalaryRecapRow("emp-1", "PKJ-001", "Budi", true, 5, 1, 0, 0, 1, 500_000L)),
            ),
            fuelTransactionDao = FakeFuelRecapDao(
                listOf(WorkerFuelRecapRow("emp-1", "PKJ-001", "Budi", true, 2, 50_000L)),
            ),
        )
        val summary = repo.observeReport("2026-12-01", "2026-12-07").first()
        val budi = summary.rows.first()

        val salarySingle = ReportTextFormatter.formatReport(ReportShareType.SALARY_SINGLE, summary, budi)
        assertTrue(salarySingle.contains("REKAP GAJI PEKERJA"))
        assertTrue(salarySingle.contains("Periode: 01–07 Desember 2026"))
        assertTrue(salarySingle.contains("Hari Hadir: 5 hari"))
        assertTrue(salarySingle.contains("Total Gaji: Rp500.000"))
        assertTrue(salarySingle.contains("Total BBM: Rp50.000"))
        assertTrue(salarySingle.contains("Total Biaya: Rp550.000"))

        val salaryAll = ReportTextFormatter.formatReport(ReportShareType.SALARY_ALL, summary)
        assertTrue(salaryAll.contains("REKAP GAJI SELURUH PEKERJA"))
        assertTrue(salaryAll.contains("Total Biaya: Rp550.000"))

        val attSingle = ReportTextFormatter.formatReport(ReportShareType.ATTENDANCE_SINGLE, summary, budi)
        assertTrue(attSingle.contains("HADIR: 5 hari"))
        assertTrue(attSingle.contains("SAKIT: 1 hari"))

        val attAll = ReportTextFormatter.formatReport(ReportShareType.ATTENDANCE_ALL, summary)
        assertTrue(attAll.contains("Total Hari Hadir: 5 hari"))

        val fuelRecap = ReportTextFormatter.formatReport(ReportShareType.FUEL_RECAP, summary)
        assertTrue(fuelRecap.contains("REKAP TUNJANGAN BBM"))
        assertTrue(fuelRecap.contains("Total BBM: Rp50.000"))

        val totalSummary = ReportTextFormatter.formatReport(ReportShareType.TOTAL_COST_SUMMARY, summary)
        assertTrue(totalSummary.contains("RINGKASAN TOTAL BIAYA TENAGA KERJA"))
        assertTrue(totalSummary.contains("Total Gaji: Rp500.000"))
        assertTrue(totalSummary.contains("Total BBM: Rp50.000"))
        assertTrue(totalSummary.contains("Total Biaya: Rp550.000"))
    }

    private class FakeAttendanceRecapDao(
        private val rows: List<WorkerSalaryRecapRow>,
    ) : AttendanceDao {
        override fun observeByDate(date: String): Flow<List<AttendanceEntity>> = MutableStateFlow(emptyList())
        override fun observeStatusCountsForDate(date: String): Flow<List<AttendanceStatusCount>> = MutableStateFlow(emptyList())
        override fun observeTotalSalaryForDate(date: String): Flow<Long> = MutableStateFlow(0L)
        override suspend fun getByEmployeeAndDate(employeeId: String, date: String): AttendanceEntity? = null
        override suspend fun countByEmployeeFromDate(employeeId: String, fromDate: String): Int = 0
        override suspend fun getByEmployeeFromDate(employeeId: String, fromDate: String): List<AttendanceEntity> = emptyList()
        override suspend fun insert(attendance: AttendanceEntity) {}
        override suspend fun update(attendance: AttendanceEntity) {}
        override fun observeSalaryRecapByRange(
            startDate: String,
            endDate: String,
            employeeId: String?,
        ): Flow<List<WorkerSalaryRecapRow>> = MutableStateFlow(
            rows.filter { employeeId == null || it.employeeId == employeeId },
        )
        override fun observeEmployeeAttendancesInRange(
            employeeId: String,
            startDate: String,
            endDate: String,
        ): Flow<List<AttendanceEntity>> = MutableStateFlow(emptyList())
    }

    private class FakeFuelRecapDao(
        private val rows: List<WorkerFuelRecapRow>,
    ) : FuelTransactionDao {
        override fun observeByDate(date: String): Flow<List<FuelTransactionEntity>> = MutableStateFlow(emptyList())
        override fun observeTotalAmountForDate(date: String): Flow<Long> = MutableStateFlow(0L)
        override suspend fun getById(id: String): FuelTransactionEntity? = null
        override fun observeTransactionsInRange(
            startDate: String,
            endDate: String,
            employeeId: String?,
        ): Flow<List<FuelTransactionWithEmployeeRow>> = MutableStateFlow(emptyList())
        override fun observeFuelRecapByRange(
            startDate: String,
            endDate: String,
            employeeId: String?,
        ): Flow<List<WorkerFuelRecapRow>> = MutableStateFlow(
            rows.filter { employeeId == null || it.employeeId == employeeId },
        )
        override suspend fun insert(transaction: FuelTransactionEntity) {}
        override suspend fun update(transaction: FuelTransactionEntity) {}
        override suspend fun deleteById(id: String) {}
    }

    private class FakeReportEmployeeDao(
        private val employees: List<EmployeeEntity>,
    ) : EmployeeDao {
        override fun observeActiveEmployees(): Flow<List<EmployeeEntity>> = MutableStateFlow(employees.filter { it.isActive })
        override fun observeActiveEmployeeCount(): Flow<Int> = MutableStateFlow(employees.count { it.isActive })
        override fun observeAllEmployees(): Flow<List<EmployeeEntity>> = MutableStateFlow(employees)
        override fun searchEmployees(query: String, includeInactive: Boolean): Flow<List<EmployeeEntity>> = MutableStateFlow(employees)
        override suspend fun getAllEmployeeCodes(): List<String> = employees.map { it.employeeCode }
        override suspend fun getById(id: String): EmployeeEntity? = employees.firstOrNull { it.id == id }
        override suspend fun insert(employee: EmployeeEntity) {}
        override suspend fun update(employee: EmployeeEntity) {}
    }
}
