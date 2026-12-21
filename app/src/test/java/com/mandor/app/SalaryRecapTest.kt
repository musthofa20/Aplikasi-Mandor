package com.mandor.app

import com.mandor.app.data.local.dao.AttendanceDao
import com.mandor.app.data.local.dao.AttendanceStatusCount
import com.mandor.app.data.local.dao.FuelTransactionDao
import com.mandor.app.data.local.dao.FuelTransactionWithEmployeeRow
import com.mandor.app.data.local.dao.WorkerFuelRecapRow
import com.mandor.app.data.local.dao.WorkerSalaryRecapRow
import com.mandor.app.data.local.entity.AttendanceEntity
import com.mandor.app.data.local.entity.EmployeeEntity
import com.mandor.app.data.local.entity.FuelTransactionEntity
import com.mandor.app.data.repository.SalaryRecapRepository
import com.mandor.app.domain.model.AttendanceStatus
import com.mandor.app.domain.model.DateRange
import com.mandor.app.domain.model.PeriodRangeCalculator
import com.mandor.app.domain.model.RecapPeriodType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class SalaryRecapTest {

    @Test
    fun `period range calculator resolves daily weekly monthly and custom ranges`() {
        val anchor = LocalDate.of(2026, 12, 18) // Friday

        assertEquals(
            DateRange("2026-12-18", "2026-12-18"),
            PeriodRangeCalculator.resolveRange(RecapPeriodType.DAILY, anchor),
        )
        assertEquals(
            DateRange("2026-12-14", "2026-12-20"),
            PeriodRangeCalculator.resolveRange(RecapPeriodType.WEEKLY, anchor, DayOfWeek.MONDAY),
        )
        assertEquals(
            DateRange("2026-12-13", "2026-12-19"),
            PeriodRangeCalculator.resolveRange(RecapPeriodType.WEEKLY, anchor, DayOfWeek.SUNDAY),
        )
        assertEquals(
            DateRange("2026-12-01", "2026-12-31"),
            PeriodRangeCalculator.resolveRange(RecapPeriodType.MONTHLY, anchor),
        )
        assertEquals(
            DateRange("2026-12-01", "2026-12-17"),
            PeriodRangeCalculator.resolveRange(
                periodType = RecapPeriodType.CUSTOM,
                anchorDate = anchor,
                customStart = LocalDate.of(2026, 12, 17),
                customEnd = LocalDate.of(2026, 12, 1),
            ),
        )
    }

    @Test
    fun `salary recap matches PRD Example 2 across salary raise and excludes non-paid statuses`() = runTest {
        val budi = EmployeeEntity("emp-1", "PKJ-001", "Budi", isActive = true, createdAt = 1L, updatedAt = 1L)
        val ani = EmployeeEntity("emp-2", "PKJ-002", "Ani", isActive = true, createdAt = 1L, updatedAt = 1L)

        val budiAttendances = buildList {
            for (day in 1..8) {
                add(attendance("b-$day", budi.id, "2026-12-${day.toString().padStart(2, '0')}", AttendanceStatus.PRESENT, 100_000L))
            }
            add(attendance("b-9", budi.id, "2026-12-09", AttendanceStatus.SICK, 0L))
            add(attendance("b-10", budi.id, "2026-12-10", AttendanceStatus.HOLIDAY, 0L))
            for (day in 11..15) {
                add(attendance("b-$day", budi.id, "2026-12-$day", AttendanceStatus.PRESENT, 125_000L))
            }
            add(attendance("b-16", budi.id, "2026-12-16", AttendanceStatus.ABSENT, 0L))
            // Out of query range (Dec 18)
            add(attendance("b-18", budi.id, "2026-12-18", AttendanceStatus.PRESENT, 125_000L))
        }
        val aniAttendances = listOf(
            attendance("a-1", ani.id, "2026-12-12", AttendanceStatus.PRESENT, 90_000L),
            attendance("a-2", ani.id, "2026-12-13", AttendanceStatus.PERMIT, 0L),
        )

        val repo = SalaryRecapRepository(
            attendanceDao = FakeRecapAttendanceDao(
                employees = listOf(budi, ani),
                attendances = budiAttendances + aniAttendances,
            ),
            fuelTransactionDao = FakeRecapFuelDao(
                rows = listOf(
                    WorkerFuelRecapRow(budi.id, budi.employeeCode, budi.name, true, 2, 50_000L),
                ),
            ),
        )

        val allSummary = repo.observeRecap("2026-12-01", "2026-12-17", employeeId = null).first()
        assertEquals(14, allSummary.totalPaidDays)
        assertEquals(1_515_000L, allSummary.totalSalaryAllWorkers)
        assertEquals(50_000L, allSummary.totalFuelAllWorkers)
        assertEquals(1_565_000L, allSummary.totalCostAllWorkers)

        val budiOnly = repo.observeRecap("2026-12-01", "2026-12-17", employeeId = budi.id).first()
        assertEquals(1, budiOnly.rows.size)
        val budiRow = budiOnly.rows.first()
        assertEquals(13, budiRow.presentDays)
        assertEquals(1, budiRow.sickDays)
        assertEquals(1, budiRow.holidayDays)
        assertEquals(1, budiRow.absentDays)
        assertEquals(1_425_000L, budiRow.totalSalary)
        assertEquals(50_000L, budiRow.totalFuel)
        assertEquals(1_475_000L, budiRow.totalCost)
    }

    private fun attendance(
        id: String,
        employeeId: String,
        date: String,
        status: AttendanceStatus,
        snapshot: Long,
    ) = AttendanceEntity(
        id = id,
        employeeId = employeeId,
        attendanceDate = date,
        status = status,
        dailySalarySnapshot = snapshot,
        createdAt = 100L,
        updatedAt = 100L,
    )

    private class FakeRecapAttendanceDao(
        private val employees: List<EmployeeEntity>,
        attendances: List<AttendanceEntity>,
    ) : AttendanceDao {
        private val data = MutableStateFlow(attendances)

        override fun observeByDate(date: String): Flow<List<AttendanceEntity>> = data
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
        ): Flow<List<WorkerSalaryRecapRow>> = data.map { list ->
            val inRange = list.filter { it.attendanceDate in startDate..endDate }
            employees
                .filter { employeeId == null || it.id == employeeId }
                .mapNotNull { emp ->
                    val empRows = inRange.filter { it.employeeId == emp.id }
                    if (empRows.isEmpty()) return@mapNotNull null
                    WorkerSalaryRecapRow(
                        employeeId = emp.id,
                        employeeCode = emp.employeeCode,
                        employeeName = emp.name,
                        isActive = emp.isActive,
                        presentDays = empRows.count { it.status == AttendanceStatus.PRESENT },
                        sickDays = empRows.count { it.status == AttendanceStatus.SICK },
                        permitDays = empRows.count { it.status == AttendanceStatus.PERMIT },
                        absentDays = empRows.count { it.status == AttendanceStatus.ABSENT },
                        holidayDays = empRows.count { it.status == AttendanceStatus.HOLIDAY },
                        totalSalary = empRows
                            .filter { it.status == AttendanceStatus.PRESENT }
                            .sumOf { it.dailySalarySnapshot },
                    )
                }
                .sortedBy { it.employeeName }
        }

        override fun observeEmployeeAttendancesInRange(
            employeeId: String,
            startDate: String,
            endDate: String,
        ): Flow<List<AttendanceEntity>> = data.map { list ->
            list.filter { it.employeeId == employeeId && it.attendanceDate in startDate..endDate }
                .sortedBy { it.attendanceDate }
        }
    }

    private class FakeRecapFuelDao(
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
}
