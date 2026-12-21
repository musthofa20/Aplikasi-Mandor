package com.mandor.app.data.repository

import com.mandor.app.data.local.dao.AttendanceDao
import com.mandor.app.data.local.dao.EmployeeDao
import com.mandor.app.data.local.dao.FuelTransactionDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class CombinedWorkerReportRow(
    val employeeId: String,
    val employeeCode: String,
    val employeeName: String,
    val employeePhone: String? = null,
    val isActive: Boolean,
    val presentDays: Int,
    val sickDays: Int,
    val permitDays: Int,
    val absentDays: Int,
    val holidayDays: Int,
    val totalSalary: Long,
    val fuelTransactionCount: Int,
    val totalFuel: Long,
) {
    val totalCost: Long
        get() = totalSalary + totalFuel
}

data class CombinedReportSummary(
    val startDate: String,
    val endDate: String,
    val rows: List<CombinedWorkerReportRow> = emptyList(),
    val totalPresentDays: Int = 0,
    val totalSalary: Long = 0L,
    val totalFuel: Long = 0L,
) {
    val totalCost: Long
        get() = totalSalary + totalFuel
}

class ReportRepository(
    private val employeeDao: EmployeeDao,
    private val attendanceDao: AttendanceDao,
    private val fuelTransactionDao: FuelTransactionDao,
) {
    fun observeReport(
        startDate: String,
        endDate: String,
        employeeId: String? = null,
    ): Flow<CombinedReportSummary> =
        combine(
            employeeDao.observeAllEmployees(),
            attendanceDao.observeSalaryRecapByRange(startDate, endDate, employeeId),
            fuelTransactionDao.observeFuelRecapByRange(startDate, endDate, employeeId),
        ) { allEmployees, salaryRows, fuelRows ->
            val employeesById = allEmployees.associateBy { it.id }
            val salaryById = salaryRows.associateBy { it.employeeId }
            val fuelById = fuelRows.associateBy { it.employeeId }
            val allEmployeeIds = (salaryById.keys + fuelById.keys).distinct()

            val mergedRows = allEmployeeIds.map { empId ->
                val emp = employeesById[empId]
                val sal = salaryById[empId]
                val fuel = fuelById[empId]
                CombinedWorkerReportRow(
                    employeeId = empId,
                    employeeCode = sal?.employeeCode ?: fuel?.employeeCode ?: emp?.employeeCode.orEmpty(),
                    employeeName = sal?.employeeName ?: fuel?.employeeName ?: emp?.name.orEmpty(),
                    employeePhone = emp?.phone,
                    isActive = sal?.isActive ?: fuel?.isActive ?: emp?.isActive ?: true,
                    presentDays = sal?.presentDays ?: 0,
                    sickDays = sal?.sickDays ?: 0,
                    permitDays = sal?.permitDays ?: 0,
                    absentDays = sal?.absentDays ?: 0,
                    holidayDays = sal?.holidayDays ?: 0,
                    totalSalary = sal?.totalSalary ?: 0L,
                    fuelTransactionCount = fuel?.transactionCount ?: 0,
                    totalFuel = fuel?.totalFuel ?: 0L,
                )
            }.sortedBy { it.employeeName }

            CombinedReportSummary(
                startDate = startDate,
                endDate = endDate,
                rows = mergedRows,
                totalPresentDays = mergedRows.sumOf { it.presentDays },
                totalSalary = mergedRows.sumOf { it.totalSalary },
                totalFuel = mergedRows.sumOf { it.totalFuel },
            )
        }
}
