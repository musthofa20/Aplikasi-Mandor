package com.mandor.app.data.repository

import com.mandor.app.core.util.MandorDateTime
import com.mandor.app.data.local.dao.AttendanceDao
import com.mandor.app.data.local.dao.AuditLogDao
import com.mandor.app.data.local.dao.EmployeeDao
import com.mandor.app.data.local.dao.SalaryHistoryDao
import com.mandor.app.data.local.entity.AttendanceEntity
import com.mandor.app.data.local.entity.AuditLogEntity
import com.mandor.app.domain.model.AttendanceStatus
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.util.UUID

class DuplicateAttendanceException(
    employeeId: String,
    date: String,
) : IllegalStateException("Absensi untuk pekerja $employeeId pada tanggal $date sudah tercatat")

class MissingEffectiveSalaryException(
    date: String,
) : IllegalStateException("Gaji harian berlaku untuk tanggal $date belum diatur di Riwayat Gaji")

class AttendanceRepository(
    private val employeeDao: EmployeeDao,
    private val salaryHistoryDao: SalaryHistoryDao,
    private val attendanceDao: AttendanceDao,
    private val auditLogDao: AuditLogDao,
    private val runInTransaction: suspend (suspend () -> Unit) -> Unit,
    private val clockMillis: () -> Long = MandorDateTime::nowEpochMillis,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
) {
    fun observeByDate(date: String): Flow<List<AttendanceEntity>> =
        attendanceDao.observeByDate(date)

    suspend fun createAttendance(
        employeeId: String,
        date: String,
        status: AttendanceStatus,
        notes: String? = null,
    ): AttendanceEntity {
        val normalizedDate = normalizeRequiredDate(date)
        val normalizedNotes = notes?.trim()?.takeIf { it.isNotEmpty() }
        val now = clockMillis()

        lateinit var created: AttendanceEntity
        runInTransaction {
            val employee = employeeDao.getById(employeeId)
                ?: throw IllegalArgumentException("Pekerja tidak ditemukan")
            if (!employee.isActive) {
                throw IllegalStateException("Pekerja tidak aktif tidak dapat ditambahkan absensi baru")
            }

            if (attendanceDao.getByEmployeeAndDate(employee.id, normalizedDate) != null) {
                throw DuplicateAttendanceException(employee.id, normalizedDate)
            }

            val snapshot = resolveSnapshot(
                employeeId = employee.id,
                date = normalizedDate,
                status = status,
            )

            created = AttendanceEntity(
                id = idGenerator(),
                employeeId = employee.id,
                attendanceDate = normalizedDate,
                status = status,
                dailySalarySnapshot = snapshot,
                notes = normalizedNotes,
                createdAt = now,
                updatedAt = now,
            )
            attendanceDao.insert(created)
            auditLogDao.insert(
                AuditLogEntity(
                    id = idGenerator(),
                    entityType = ENTITY_TYPE,
                    entityId = created.id,
                    action = "CREATE",
                    oldValue = null,
                    newValue = "employee=${employee.employeeCode}|date=$normalizedDate|status=${status.code}|snapshot=$snapshot",
                    createdAt = now,
                ),
            )
        }
        return created
    }

    suspend fun updateAttendance(
        employeeId: String,
        date: String,
        newStatus: AttendanceStatus,
        notes: String? = null,
    ): AttendanceEntity {
        val normalizedDate = normalizeRequiredDate(date)
        val normalizedNotes = notes?.trim()?.takeIf { it.isNotEmpty() }
        val now = clockMillis()

        lateinit var updated: AttendanceEntity
        runInTransaction {
            val existing = attendanceDao.getByEmployeeAndDate(employeeId, normalizedDate)
                ?: throw IllegalArgumentException("Data absensi tidak ditemukan untuk diperbarui")

            val newSnapshot = resolveSnapshot(
                employeeId = employeeId,
                date = normalizedDate,
                status = newStatus,
            )

            updated = existing.copy(
                status = newStatus,
                dailySalarySnapshot = newSnapshot,
                notes = normalizedNotes,
                updatedAt = now,
            )
            attendanceDao.update(updated)
            auditLogDao.insert(
                AuditLogEntity(
                    id = idGenerator(),
                    entityType = ENTITY_TYPE,
                    entityId = existing.id,
                    action = "UPDATE",
                    oldValue = "date=$normalizedDate|status=${existing.status.code}|snapshot=${existing.dailySalarySnapshot}|notes=${existing.notes.orEmpty()}",
                    newValue = "date=$normalizedDate|status=${updated.status.code}|snapshot=${updated.dailySalarySnapshot}|notes=${updated.notes.orEmpty()}",
                    createdAt = now,
                ),
            )
        }
        return updated
    }

    private suspend fun resolveSnapshot(
        employeeId: String,
        date: String,
        status: AttendanceStatus,
    ): Long {
        if (!status.isPaid) return 0L
        return salaryHistoryDao.getEffectiveSalaryForDate(employeeId, date)?.dailySalary
            ?: throw MissingEffectiveSalaryException(date)
    }

    private fun normalizeRequiredDate(raw: String): String {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { "Tanggal absensi wajib diisi" }
        return runCatching { LocalDate.parse(trimmed).toString() }
            .getOrElse {
                throw IllegalArgumentException("Format tanggal absensi harus YYYY-MM-DD")
            }
    }

    private companion object {
        const val ENTITY_TYPE = "attendance"
    }
}
