package com.mandor.app.di

import android.content.Context
import androidx.room.withTransaction
import com.mandor.app.data.local.MandorDatabase
import com.mandor.app.data.preferences.UserPreferencesRepository
import com.mandor.app.data.repository.AttendanceRepository
import com.mandor.app.data.repository.BackupRepository
import com.mandor.app.data.repository.DashboardRepository
import com.mandor.app.data.repository.EmployeeRepository
import com.mandor.app.data.repository.FuelRepository
import com.mandor.app.data.repository.ReportRepository
import com.mandor.app.data.repository.SalaryRecapRepository
import com.mandor.app.data.repository.SalaryRepository

interface AppContainer {
    val database: MandorDatabase
    val userPreferencesRepository: UserPreferencesRepository
    val dashboardRepository: DashboardRepository
    val employeeRepository: EmployeeRepository
    val salaryRepository: SalaryRepository
    val attendanceRepository: AttendanceRepository
    val salaryRecapRepository: SalaryRecapRepository
    val fuelRepository: FuelRepository
    val reportRepository: ReportRepository
    val backupRepository: BackupRepository
}

class DefaultAppContainer(
    private val context: Context,
) : AppContainer {
    override val database: MandorDatabase by lazy {
        MandorDatabase.create(context)
    }

    override val userPreferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(context)
    }

    override val dashboardRepository: DashboardRepository by lazy {
        DashboardRepository(
            employeeDao = database.employeeDao(),
            attendanceDao = database.attendanceDao(),
            fuelTransactionDao = database.fuelTransactionDao(),
        )
    }

    override val employeeRepository: EmployeeRepository by lazy {
        EmployeeRepository(
            employeeDao = database.employeeDao(),
            auditLogDao = database.auditLogDao(),
            runInTransaction = { block -> database.withTransaction { block() } },
        )
    }

    override val salaryRepository: SalaryRepository by lazy {
        SalaryRepository(
            employeeDao = database.employeeDao(),
            salaryHistoryDao = database.salaryHistoryDao(),
            attendanceDao = database.attendanceDao(),
            auditLogDao = database.auditLogDao(),
            runInTransaction = { block -> database.withTransaction { block() } },
        )
    }

    override val attendanceRepository: AttendanceRepository by lazy {
        AttendanceRepository(
            employeeDao = database.employeeDao(),
            salaryHistoryDao = database.salaryHistoryDao(),
            attendanceDao = database.attendanceDao(),
            auditLogDao = database.auditLogDao(),
            runInTransaction = { block -> database.withTransaction { block() } },
        )
    }

    override val salaryRecapRepository: SalaryRecapRepository by lazy {
        SalaryRecapRepository(
            attendanceDao = database.attendanceDao(),
            fuelTransactionDao = database.fuelTransactionDao(),
        )
    }

    override val fuelRepository: FuelRepository by lazy {
        FuelRepository(
            employeeDao = database.employeeDao(),
            fuelTransactionDao = database.fuelTransactionDao(),
            auditLogDao = database.auditLogDao(),
            runInTransaction = { block -> database.withTransaction { block() } },
        )
    }

    override val reportRepository: ReportRepository by lazy {
        ReportRepository(
            employeeDao = database.employeeDao(),
            attendanceDao = database.attendanceDao(),
            fuelTransactionDao = database.fuelTransactionDao(),
        )
    }

    override val backupRepository: BackupRepository by lazy {
        BackupRepository(
            backupDao = database.backupDao(),
            auditLogDao = database.auditLogDao(),
            userPreferencesRepository = userPreferencesRepository,
            runInTransaction = { block -> database.withTransaction { block() } },
        )
    }
}
