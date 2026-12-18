package com.mandor.app.data.repository

import com.mandor.app.data.local.dao.AttendanceDao
import com.mandor.app.data.local.dao.EmployeeDao
import com.mandor.app.data.local.dao.FuelTransactionDao
import com.mandor.app.domain.model.AttendanceStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class DashboardSummary(
    val date: String,
    val activeEmployeesCount: Int = 0,
    val presentCount: Int = 0,
    val sickCount: Int = 0,
    val permitCount: Int = 0,
    val absentCount: Int = 0,
    val holidayCount: Int = 0,
    val estimatedSalaryTotal: Long = 0L,
    val totalFuelAmount: Long = 0L,
)

class DashboardRepository(
    private val employeeDao: EmployeeDao,
    private val attendanceDao: AttendanceDao,
    private val fuelTransactionDao: FuelTransactionDao,
) {
    fun observeSummary(date: String): Flow<DashboardSummary> =
        combine(
            employeeDao.observeActiveEmployeeCount(),
            attendanceDao.observeStatusCountsForDate(date),
            attendanceDao.observeTotalSalaryForDate(date),
            fuelTransactionDao.observeTotalAmountForDate(date),
        ) { activeCount, statusCounts, salaryTotal, fuelTotal ->
            val countsMap = statusCounts.associate { it.status to it.total }
            DashboardSummary(
                date = date,
                activeEmployeesCount = activeCount,
                presentCount = countsMap[AttendanceStatus.PRESENT] ?: 0,
                sickCount = countsMap[AttendanceStatus.SICK] ?: 0,
                permitCount = countsMap[AttendanceStatus.PERMIT] ?: 0,
                absentCount = countsMap[AttendanceStatus.ABSENT] ?: 0,
                holidayCount = countsMap[AttendanceStatus.HOLIDAY] ?: 0,
                estimatedSalaryTotal = salaryTotal,
                totalFuelAmount = fuelTotal,
            )
        }
}
