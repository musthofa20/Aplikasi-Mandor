package com.mandor.app.data.repository

import com.mandor.app.core.util.MandorDateTime
import com.mandor.app.data.backup.BackupAttendanceDto
import com.mandor.app.data.backup.BackupAuditLogDto
import com.mandor.app.data.backup.BackupEmployeeDto
import com.mandor.app.data.backup.BackupEnvelope
import com.mandor.app.data.backup.BackupFuelTransactionDto
import com.mandor.app.data.backup.BackupPreferencesDto
import com.mandor.app.data.backup.BackupSalaryHistoryDto
import com.mandor.app.data.backup.BackupSerializer
import com.mandor.app.data.backup.BackupSettingDto
import com.mandor.app.data.backup.BackupSummary
import com.mandor.app.data.local.dao.AuditLogDao
import com.mandor.app.data.local.dao.BackupDao
import com.mandor.app.data.local.entity.AuditLogEntity
import com.mandor.app.data.preferences.AppPreferences
import com.mandor.app.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.flow.first
import java.util.UUID

data class ExportedBackup(
    val jsonText: String,
    val summary: BackupSummary,
)

class BackupRepository(
    private val backupDao: BackupDao,
    private val auditLogDao: AuditLogDao,
    private val readPreferences: suspend () -> AppPreferences,
    private val writePreferences: suspend (AppPreferences) -> Unit,
    private val runInTransaction: suspend (suspend () -> Unit) -> Unit,
    private val clockMillis: () -> Long = MandorDateTime::nowEpochMillis,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
) {
    constructor(
        backupDao: BackupDao,
        auditLogDao: AuditLogDao,
        userPreferencesRepository: UserPreferencesRepository,
        runInTransaction: suspend (suspend () -> Unit) -> Unit,
    ) : this(
        backupDao = backupDao,
        auditLogDao = auditLogDao,
        readPreferences = { userPreferencesRepository.preferences.first() },
        writePreferences = { prefs ->
            userPreferencesRepository.setDateFormatPattern(prefs.dateFormatPattern)
            userPreferencesRepository.setWeekStartDay(prefs.weekStartDay)
            userPreferencesRepository.setAttendanceReminder(
                enabled = prefs.attendanceReminderEnabled,
                hour = prefs.attendanceReminderHour,
                minute = prefs.attendanceReminderMinute,
            )
        },
        runInTransaction = runInTransaction,
    )

    suspend fun exportBackup(): ExportedBackup {
        val now = clockMillis()
        val prefs = readPreferences()
        val employees = backupDao.getAllEmployees()
        val salaries = backupDao.getAllSalaryHistories()
        val attendances = backupDao.getAllAttendances()
        val fuels = backupDao.getAllFuelTransactions()
        val audits = backupDao.getAllAuditLogs()
        val settings = backupDao.getAllSettings()

        val envelope = BackupEnvelope(
            app = BackupSerializer.APP_IDENTIFIER,
            schemaVersion = BackupSerializer.CURRENT_SCHEMA_VERSION,
            exportedAtMillis = now,
            preferences = BackupPreferencesDto(
                dateFormatPattern = prefs.dateFormatPattern,
                weekStartDay = prefs.weekStartDay,
                attendanceReminderEnabled = prefs.attendanceReminderEnabled,
                attendanceReminderHour = prefs.attendanceReminderHour,
                attendanceReminderMinute = prefs.attendanceReminderMinute,
            ),
            employees = employees.map {
                BackupEmployeeDto(
                    id = it.id,
                    employeeCode = it.employeeCode,
                    name = it.name,
                    address = it.address,
                    phone = it.phone,
                    joinDate = it.joinDate,
                    isActive = it.isActive,
                    notes = it.notes,
                    createdAt = it.createdAt,
                    updatedAt = it.updatedAt,
                )
            },
            salaryHistories = salaries.map {
                BackupSalaryHistoryDto(
                    id = it.id,
                    employeeId = it.employeeId,
                    dailySalary = it.dailySalary,
                    effectiveDate = it.effectiveDate,
                    createdAt = it.createdAt,
                    notes = it.notes,
                )
            },
            attendances = attendances.map {
                BackupAttendanceDto(
                    id = it.id,
                    employeeId = it.employeeId,
                    attendanceDate = it.attendanceDate,
                    status = it.status.code,
                    dailySalarySnapshot = it.dailySalarySnapshot,
                    notes = it.notes,
                    createdAt = it.createdAt,
                    updatedAt = it.updatedAt,
                )
            },
            fuelTransactions = fuels.map {
                BackupFuelTransactionDto(
                    id = it.id,
                    employeeId = it.employeeId,
                    transactionDate = it.transactionDate,
                    amount = it.amount,
                    description = it.description,
                    createdAt = it.createdAt,
                    updatedAt = it.updatedAt,
                )
            },
            auditLogs = audits.map {
                BackupAuditLogDto(
                    id = it.id,
                    entityType = it.entityType,
                    entityId = it.entityId,
                    action = it.action,
                    oldValue = it.oldValue,
                    newValue = it.newValue,
                    createdAt = it.createdAt,
                )
            },
            appSettings = settings.map {
                BackupSettingDto(
                    id = it.id,
                    settingKey = it.settingKey,
                    settingValue = it.settingValue,
                )
            },
        )

        val summary = BackupSummary(
            schemaVersion = envelope.schemaVersion,
            exportedAtMillis = now,
            employeeCount = employees.size,
            salaryHistoryCount = salaries.size,
            attendanceCount = attendances.size,
            fuelTransactionCount = fuels.size,
            auditLogCount = audits.size,
            settingCount = settings.size,
        )
        return ExportedBackup(
            jsonText = BackupSerializer.encode(envelope),
            summary = summary,
        )
    }

    fun validateBackup(rawJson: String): BackupSummary =
        BackupSerializer.decodeAndValidate(rawJson).summary

    suspend fun restoreBackup(rawJson: String): BackupSummary {
        val validated = BackupSerializer.decodeAndValidate(rawJson)
        val now = clockMillis()

        runInTransaction {
            // Delete child tables before parent employees to satisfy foreign key constraints.
            backupDao.clearFuelTransactions()
            backupDao.clearAttendances()
            backupDao.clearSalaryHistories()
            backupDao.clearAuditLogs()
            backupDao.clearSettings()
            backupDao.clearEmployees()

            if (validated.employees.isNotEmpty()) {
                backupDao.insertEmployees(validated.employees)
            }
            if (validated.salaryHistories.isNotEmpty()) {
                backupDao.insertSalaryHistories(validated.salaryHistories)
            }
            if (validated.attendances.isNotEmpty()) {
                backupDao.insertAttendances(validated.attendances)
            }
            if (validated.fuelTransactions.isNotEmpty()) {
                backupDao.insertFuelTransactions(validated.fuelTransactions)
            }
            if (validated.auditLogs.isNotEmpty()) {
                backupDao.insertAuditLogs(validated.auditLogs)
            }
            if (validated.appSettings.isNotEmpty()) {
                backupDao.insertSettings(validated.appSettings)
            }

            auditLogDao.insert(
                AuditLogEntity(
                    id = idGenerator(),
                    entityType = "database",
                    entityId = "mandor.db",
                    action = "RESTORE",
                    oldValue = null,
                    newValue = "employees=${validated.employees.size}|attendances=${validated.attendances.size}|fuel=${validated.fuelTransactions.size}",
                    createdAt = now,
                ),
            )
        }

        writePreferences(
            AppPreferences(
                dateFormatPattern = validated.preferences.dateFormatPattern,
                weekStartDay = validated.preferences.weekStartDay,
                attendanceReminderEnabled = validated.preferences.attendanceReminderEnabled,
                attendanceReminderHour = validated.preferences.attendanceReminderHour,
                attendanceReminderMinute = validated.preferences.attendanceReminderMinute,
            ),
        )

        return validated.summary
    }
}
