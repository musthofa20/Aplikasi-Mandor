package com.mandor.app.data.repository

import com.mandor.app.data.local.dao.AttendanceDao
import com.mandor.app.data.local.dao.FuelTransactionDao
import com.mandor.app.data.local.dao.FuelTransactionWithEmployeeRow
import com.mandor.app.data.local.entity.AttendanceEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class SalaryRecapWorkerRow(
    val employeeId: String,
    val employeeCode: String,
    val employeeName: String,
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

data class SalaryRecapSummary(
    val startDate: String,
    val endDate: String,
    val rows: List<SalaryRecapWorkerRow> = emptyList(),
    val totalPaidDays: Int = 0,
    val totalSalaryAllWorkers: Long = 0L,
    val totalFuelAllWorkers: Long = 0L,
) {
    val totalCostAllWorkers: Long
        get() = totalSalaryAllWorkers + totalFuelAllWorkers
}

class SalaryRecapRepository(
    private val attendanceDao: AttendanceDao,
    private val fuelTransactionDao: FuelTransactionDao,
) {
    fun observeRecap(
        startDate: String,
        endDate: String,
        employeeId: String? = null,
    ): Flow<SalaryRecapSummary> =
        combine(
            attendanceDao.observeSalaryRecapByRange(
                startDate = startDate,
                endDate = endDate,
                employeeId = employeeId,
            ),
            fuelTransactionDao.observeFuelRecapByRange(
                startDate = startDate,
                endDate = endDate,
                employeeId = employeeId,
            ),
        ) { salaryRows, fuelRows ->
            val salaryById = salaryRows.associateBy { it.employeeId }
            val fuelById = fuelRows.associateBy { it.employeeId }
            val allEmployeeIds = (salaryById.keys + fuelById.keys).distinct()

            val merged = allEmployeeIds.map { empId ->
                val sal = salaryById[empId]
                val fuel = fuelById[empId]
                SalaryRecapWorkerRow(
                    employeeId = empId,
                    employeeCode = sal?.employeeCode ?: fuel?.employeeCode.orEmpty(),
                    employeeName = sal?.employeeName ?: fuel?.employeeName.orEmpty(),
                    isActive = sal?.isActive ?: fuel?.isActive ?: true,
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

            SalaryRecapSummary(
                startDate = startDate,
                endDate = endDate,
                rows = merged,
                totalPaidDays = merged.sumOf { it.presentDays },
                totalSalaryAllWorkers = merged.sumOf { it.totalSalary },
                totalFuelAllWorkers = merged.sumOf { it.totalFuel },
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

    fun observeWorkerFuelBreakdown(
        employeeId: String,
        startDate: String,
        endDate: String,
    ): Flow<List<FuelTransactionWithEmployeeRow>> =
        fuelTransactionDao.observeTransactionsInRange(
            startDate = startDate,
            endDate = endDate,
            employeeId = employeeId,
        )
}
