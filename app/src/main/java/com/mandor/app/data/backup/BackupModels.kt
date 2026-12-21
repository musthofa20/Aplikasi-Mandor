package com.mandor.app.data.backup

import com.mandor.app.data.local.entity.AppSettingEntity
import com.mandor.app.data.local.entity.AttendanceEntity
import com.mandor.app.data.local.entity.AuditLogEntity
import com.mandor.app.data.local.entity.EmployeeEntity
import com.mandor.app.data.local.entity.EmployeeSalaryHistoryEntity
import com.mandor.app.data.local.entity.FuelTransactionEntity
import com.mandor.app.domain.model.AttendanceStatus
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate

@Serializable
data class BackupPreferencesDto(
    val dateFormatPattern: String = "dd MMMM yyyy",
    val weekStartDay: String = "MONDAY",
    val attendanceReminderEnabled: Boolean = false,
    val attendanceReminderHour: Int = 17,
    val attendanceReminderMinute: Int = 0,
)

@Serializable
data class BackupEmployeeDto(
    val id: String,
    val employeeCode: String,
    val name: String,
    val address: String? = null,
    val phone: String? = null,
    val joinDate: String? = null,
    val isActive: Boolean = true,
    val notes: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class BackupSalaryHistoryDto(
    val id: String,
    val employeeId: String,
    val dailySalary: Long,
    val effectiveDate: String,
    val createdAt: Long,
    val notes: String? = null,
)

@Serializable
data class BackupAttendanceDto(
    val id: String,
    val employeeId: String,
    val attendanceDate: String,
    val status: String,
    val dailySalarySnapshot: Long,
    val notes: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class BackupFuelTransactionDto(
    val id: String,
    val employeeId: String,
    val transactionDate: String,
    val amount: Long,
    val description: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
data class BackupAuditLogDto(
    val id: String,
    val entityType: String,
    val entityId: String,
    val action: String,
    val oldValue: String? = null,
    val newValue: String? = null,
    val createdAt: Long,
)

@Serializable
data class BackupSettingDto(
    val id: String,
    val settingKey: String,
    val settingValue: String,
)

@Serializable
data class BackupEnvelope(
    val app: String,
    val schemaVersion: Int,
    val exportedAtMillis: Long,
    val preferences: BackupPreferencesDto = BackupPreferencesDto(),
    val employees: List<BackupEmployeeDto> = emptyList(),
    val salaryHistories: List<BackupSalaryHistoryDto> = emptyList(),
    val attendances: List<BackupAttendanceDto> = emptyList(),
    val fuelTransactions: List<BackupFuelTransactionDto> = emptyList(),
    val auditLogs: List<BackupAuditLogDto> = emptyList(),
    val appSettings: List<BackupSettingDto> = emptyList(),
)

data class BackupSummary(
    val schemaVersion: Int,
    val exportedAtMillis: Long,
    val employeeCount: Int,
    val salaryHistoryCount: Int,
    val attendanceCount: Int,
    val fuelTransactionCount: Int,
    val auditLogCount: Int,
    val settingCount: Int,
)

data class ValidatedBackup(
    val preferences: BackupPreferencesDto,
    val employees: List<EmployeeEntity>,
    val salaryHistories: List<EmployeeSalaryHistoryEntity>,
    val attendances: List<AttendanceEntity>,
    val fuelTransactions: List<FuelTransactionEntity>,
    val auditLogs: List<AuditLogEntity>,
    val appSettings: List<AppSettingEntity>,
    val summary: BackupSummary,
)

class InvalidBackupException(message: String) : IllegalArgumentException(message)

object BackupSerializer {
    const val APP_IDENTIFIER = "MANDOR"
    const val CURRENT_SCHEMA_VERSION = 1

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = false
        encodeDefaults = true
    }

    fun encode(envelope: BackupEnvelope): String = json.encodeToString(envelope)

    fun decodeAndValidate(rawJson: String): ValidatedBackup {
        if (rawJson.isBlank()) {
            throw InvalidBackupException("File backup kosong")
        }

        val envelope = runCatching { json.decodeFromString<BackupEnvelope>(rawJson) }
            .getOrElse { throw InvalidBackupException("Format JSON backup tidak valid: ${it.message}") }

        if (envelope.app != APP_IDENTIFIER) {
            throw InvalidBackupException("File bukan backup aplikasi MANDOR")
        }
        if (envelope.schemaVersion !in 1..CURRENT_SCHEMA_VERSION) {
            throw InvalidBackupException("Versi backup (${envelope.schemaVersion}) tidak didukung")
        }

        val employeeIds = HashSet<String>()
        val employeeCodes = HashSet<String>()
        val employees = envelope.employees.map { dto ->
            if (dto.id.isBlank() || !employeeIds.add(dto.id)) {
                throw InvalidBackupException("ID pekerja kosong atau duplikat: ${dto.id}")
            }
            if (dto.employeeCode.isBlank() || !employeeCodes.add(dto.employeeCode)) {
                throw InvalidBackupException("Kode pekerja kosong atau duplikat: ${dto.employeeCode}")
            }
            if (dto.name.isBlank()) {
                throw InvalidBackupException("Nama pekerja kosong pada kode ${dto.employeeCode}")
            }
            dto.joinDate?.let { validateIsoDate(it, "joinDate pekerja ${dto.employeeCode}") }
            EmployeeEntity(
                id = dto.id,
                employeeCode = dto.employeeCode,
                name = dto.name,
                address = dto.address,
                phone = dto.phone,
                joinDate = dto.joinDate,
                isActive = dto.isActive,
                notes = dto.notes,
                createdAt = dto.createdAt,
                updatedAt = dto.updatedAt,
            )
        }

        val salaryIds = HashSet<String>()
        val salaryHistories = envelope.salaryHistories.map { dto ->
            if (dto.id.isBlank() || !salaryIds.add(dto.id)) {
                throw InvalidBackupException("ID riwayat gaji duplikat atau kosong")
            }
            if (dto.employeeId !in employeeIds) {
                throw InvalidBackupException("Riwayat gaji merujuk pekerja tidak dikenal: ${dto.employeeId}")
            }
            if (dto.dailySalary < 0L) {
                throw InvalidBackupException("Nominal gaji negatif pada riwayat ${dto.id}")
            }
            validateIsoDate(dto.effectiveDate, "effectiveDate gaji ${dto.id}")
            EmployeeSalaryHistoryEntity(
                id = dto.id,
                employeeId = dto.employeeId,
                dailySalary = dto.dailySalary,
                effectiveDate = dto.effectiveDate,
                createdAt = dto.createdAt,
                notes = dto.notes,
            )
        }

        val attendanceIds = HashSet<String>()
        val attendanceKeys = HashSet<Pair<String, String>>()
        val attendances = envelope.attendances.map { dto ->
            if (dto.id.isBlank() || !attendanceIds.add(dto.id)) {
                throw InvalidBackupException("ID absensi duplikat atau kosong")
            }
            if (dto.employeeId !in employeeIds) {
                throw InvalidBackupException("Absensi merujuk pekerja tidak dikenal: ${dto.employeeId}")
            }
            validateIsoDate(dto.attendanceDate, "attendanceDate ${dto.id}")
            if (!attendanceKeys.add(dto.employeeId to dto.attendanceDate)) {
                throw InvalidBackupException("Terdapat duplikasi absensi pada ${dto.employeeId} tanggal ${dto.attendanceDate}")
            }
            val parsedStatus = runCatching { AttendanceStatus.fromCode(dto.status) }
                .getOrElse { throw InvalidBackupException("Status absensi tidak valid: ${dto.status}") }
            if (dto.dailySalarySnapshot < 0L) {
                throw InvalidBackupException("Snapshot gaji negatif pada absensi ${dto.id}")
            }
            AttendanceEntity(
                id = dto.id,
                employeeId = dto.employeeId,
                attendanceDate = dto.attendanceDate,
                status = parsedStatus,
                dailySalarySnapshot = dto.dailySalarySnapshot,
                notes = dto.notes,
                createdAt = dto.createdAt,
                updatedAt = dto.updatedAt,
            )
        }

        val fuelIds = HashSet<String>()
        val fuelTransactions = envelope.fuelTransactions.map { dto ->
            if (dto.id.isBlank() || !fuelIds.add(dto.id)) {
                throw InvalidBackupException("ID transaksi BBM duplikat atau kosong")
            }
            if (dto.employeeId !in employeeIds) {
                throw InvalidBackupException("Transaksi BBM merujuk pekerja tidak dikenal: ${dto.employeeId}")
            }
            validateIsoDate(dto.transactionDate, "transactionDate BBM ${dto.id}")
            if (dto.amount <= 0L) {
                throw InvalidBackupException("Nominal BBM tidak valid pada transaksi ${dto.id}")
            }
            FuelTransactionEntity(
                id = dto.id,
                employeeId = dto.employeeId,
                transactionDate = dto.transactionDate,
                amount = dto.amount,
                description = dto.description,
                createdAt = dto.createdAt,
                updatedAt = dto.updatedAt,
            )
        }

        val auditIds = HashSet<String>()
        val auditLogs = envelope.auditLogs.map { dto ->
            if (dto.id.isBlank() || !auditIds.add(dto.id)) {
                throw InvalidBackupException("ID audit log duplikat atau kosong")
            }
            AuditLogEntity(
                id = dto.id,
                entityType = dto.entityType,
                entityId = dto.entityId,
                action = dto.action,
                oldValue = dto.oldValue,
                newValue = dto.newValue,
                createdAt = dto.createdAt,
            )
        }

        val settingKeys = HashSet<String>()
        val appSettings = envelope.appSettings.map { dto ->
            if (dto.id.isBlank() || dto.settingKey.isBlank() || !settingKeys.add(dto.settingKey)) {
                throw InvalidBackupException("Kunci pengaturan kosong atau duplikat: ${dto.settingKey}")
            }
            AppSettingEntity(
                id = dto.id,
                settingKey = dto.settingKey,
                settingValue = dto.settingValue,
            )
        }

        val summary = BackupSummary(
            schemaVersion = envelope.schemaVersion,
            exportedAtMillis = envelope.exportedAtMillis,
            employeeCount = employees.size,
            salaryHistoryCount = salaryHistories.size,
            attendanceCount = attendances.size,
            fuelTransactionCount = fuelTransactions.size,
            auditLogCount = auditLogs.size,
            settingCount = appSettings.size,
        )

        return ValidatedBackup(
            preferences = envelope.preferences,
            employees = employees,
            salaryHistories = salaryHistories,
            attendances = attendances,
            fuelTransactions = fuelTransactions,
            auditLogs = auditLogs,
            appSettings = appSettings,
            summary = summary,
        )
    }

    private fun validateIsoDate(value: String, fieldName: String) {
        if (runCatching { LocalDate.parse(value) }.isFailure) {
            throw InvalidBackupException("Format tanggal $fieldName tidak valid: $value")
        }
    }
}
