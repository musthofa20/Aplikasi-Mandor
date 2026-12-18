package com.mandor.app.data.repository

import com.mandor.app.data.local.dao.AttendanceDao
import com.mandor.app.data.local.dao.WorkerSalaryRecapRow
import com.mandor.app.data.local.entity.AttendanceEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class SalaryRecapSummary(
    val startDate: String,
    val endDate: String,
    val rows: List<WorkerSalaryRecapRow> = emptyList(),
    val totalPaidDays: Int = 0,
    val totalSalaryAllWorkers: Long = 0L,
)

class SalaryRecapRepository(
    private val attendanceDao: AttendanceDao,
) {
    fun observeRecap(
        startDate: String,
        endDate: String,
        employeeId: String? = null,
    ): Flow<SalaryRecapSummary> =
        attendanceDao.observeSalaryRecapByRange(
            startDate = startDate,
            endDate = endDate,
            employeeId = employeeId,
        ).map { rows ->
            SalaryRecapSummary(
                startDate = startDate,
                endDate = endDate,
                rows = rows,
                totalPaidDays = rows.sumOf { it.presentDays },
                totalSalaryAllWorkers = rows.sumOf { it.totalSalary },
            )
        }

    fun observeWorkerBreakdown(
        employeeId: String,
        startDate: String,
        endDate: String,
    ): Flow<List<AttendanceEntity>> =
        attendanceDao.observeEmployeeAttendancesInRange(
            employeeId = employeeId,
            startDate = startDate,
            endDate = endDate,
        )
}
