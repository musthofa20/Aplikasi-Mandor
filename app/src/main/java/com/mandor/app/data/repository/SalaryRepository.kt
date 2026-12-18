package com.mandor.app.data.repository

import com.mandor.app.core.util.MandorDateTime
import com.mandor.app.data.local.dao.AttendanceDao
import com.mandor.app.data.local.dao.AuditLogDao
import com.mandor.app.data.local.dao.EmployeeDao
import com.mandor.app.data.local.dao.SalaryHistoryDao
import com.mandor.app.data.local.entity.AuditLogEntity
import com.mandor.app.data.local.entity.EmployeeSalaryHistoryEntity
import com.mandor.app.domain.model.AttendanceStatus
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.util.UUID

data class SalaryChangeInput(
    val employeeId: String,
    val dailySalary: Long,
    val effectiveDate: String,
    val notes: String? = null,
)

data class SalaryChangePreview(
    val employeeId: String,
    val effectiveDate: String,
    val affectedAttendanceCount: Int,
)

data class SalaryChangeResult(
    val historyEntry: EmployeeSalaryHistoryEntity,
    val correctedAttendanceCount: Int,
)

class SalaryRepository(
    private val employeeDao: EmployeeDao,
    private val salaryHistoryDao: SalaryHistoryDao,
    private val attendanceDao: AttendanceDao,
    private val auditLogDao: AuditLogDao,
    private val runInTransaction: suspend (suspend () -> Unit) -> Unit,
    private val clockMillis: () -> Long = MandorDateTime::nowEpochMillis,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
) {
    fun observeHistoryByEmployee(employeeId: String): Flow<List<EmployeeSalaryHistoryEntity>> =
        salaryHistoryDao.observeByEmployee(employeeId)

    fun observeEffectiveSalary(
        employeeId: String,
        targetDate: String = MandorDateTime.todayIso(),
    ): Flow<EmployeeSalaryHistoryEntity?> =
        salaryHistoryDao.observeEffectiveSalaryForDate(employeeId, targetDate)

    suspend fun getEffectiveDailySalary(
        employeeId: String,
        targetDate: String,
    ): Long? = salaryHistoryDao.getEffectiveSalaryForDate(employeeId, targetDate)?.dailySalary

    suspend fun previewSalaryChange(
        employeeId: String,
        effectiveDate: String,
    ): SalaryChangePreview {
        val normalizedDate = normalizeRequiredDate(effectiveDate)
        employeeDao.getById(employeeId)
            ?: throw IllegalArgumentException("Pekerja tidak ditemukan")
        val affectedCount = attendanceDao.countByEmployeeFromDate(employeeId, normalizedDate)
        return SalaryChangePreview(
            employeeId = employeeId,
            effectiveDate = normalizedDate,
            affectedAttendanceCount = affectedCount,
        )
    }

    suspend fun addSalaryChange(
        input: SalaryChangeInput,
        confirmRetroactiveCorrection: Boolean = false,
    ): SalaryChangeResult {
        require(input.dailySalary >= 0L) { "Nominal gaji harian tidak boleh negatif" }
        val normalizedDate = normalizeRequiredDate(input.effectiveDate)
        val normalizedNotes = input.notes?.trim()?.takeIf { it.isNotEmpty() }
        val now = clockMillis()

        lateinit var createdHistory: EmployeeSalaryHistoryEntity
        var correctedCount = 0

        runInTransaction {
            val employee = employeeDao.getById(input.employeeId)
                ?: throw IllegalArgumentException("Pekerja tidak ditemukan")

            val affectedAttendances = attendanceDao.getByEmployeeFromDate(employee.id, normalizedDate)
            if (affectedAttendances.isNotEmpty() && !confirmRetroactiveCorrection) {
                throw IllegalStateException(
                    "Tanggal efektif $normalizedDate memengaruhi ${affectedAttendances.size} data absensi dan membutuhkan konfirmasi koreksi",
                )
            }

            createdHistory = EmployeeSalaryHistoryEntity(
                id = idGenerator(),
                employeeId = employee.id,
                dailySalary = input.dailySalary,
                effectiveDate = normalizedDate,
                createdAt = now,
                notes = normalizedNotes,
            )
            salaryHistoryDao.insert(createdHistory)

            auditLogDao.insert(
                AuditLogEntity(
                    id = idGenerator(),
                    entityType = ENTITY_TYPE_SALARY,
                    entityId = createdHistory.id,
                    action = if (affectedAttendances.isNotEmpty()) "CREATE_RETROACTIVE" else "CREATE",
                    oldValue = null,
                    newValue = "employee=${employee.employeeCode}|salary=${createdHistory.dailySalary}|effective=${createdHistory.effectiveDate}",
                    createdAt = now,
                ),
            )

            if (affectedAttendances.isNotEmpty() && confirmRetroactiveCorrection) {
                for (attendance in affectedAttendances) {
                    if (attendance.status != AttendanceStatus.PRESENT) continue
                    val applicableSalary = salaryHistoryDao
                        .getEffectiveSalaryForDate(employee.id, attendance.attendanceDate)
                        ?.dailySalary ?: 0L
                    if (attendance.dailySalarySnapshot != applicableSalary) {
                        val updatedAttendance = attendance.copy(
                            dailySalarySnapshot = applicableSalary,
                            updatedAt = now,
                        )
                        attendanceDao.update(updatedAttendance)
                        auditLogDao.insert(
                            AuditLogEntity(
                                id = idGenerator(),
                                entityType = ENTITY_TYPE_ATTENDANCE,
                                entityId = attendance.id,
                                action = "RETROACTIVE_SALARY_CORRECTION",
                                oldValue = "date=${attendance.attendanceDate}|snapshot=${attendance.dailySalarySnapshot}",
                                newValue = "date=${attendance.attendanceDate}|snapshot=$applicableSalary",
                                createdAt = now,
                            ),
                        )
                        correctedCount++
                    }
                }
            }
        }

        return SalaryChangeResult(
            historyEntry = createdHistory,
            correctedAttendanceCount = correctedCount,
        )
    }

    private fun normalizeRequiredDate(raw: String): String {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { "Tanggal efektif wajib diisi" }
        return runCatching { LocalDate.parse(trimmed).toString() }
            .getOrElse {
                throw IllegalArgumentException("Format tanggal efektif harus YYYY-MM-DD")
            }
    }

    private companion object {
        const val ENTITY_TYPE_SALARY = "employee_salary_history"
        const val ENTITY_TYPE_ATTENDANCE = "attendance"
    }
}
