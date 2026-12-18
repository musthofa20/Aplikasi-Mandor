package com.mandor.app.data.repository

import com.mandor.app.core.util.MandorDateTime
import com.mandor.app.data.local.dao.AuditLogDao
import com.mandor.app.data.local.dao.EmployeeDao
import com.mandor.app.data.local.entity.AuditLogEntity
import com.mandor.app.data.local.entity.EmployeeEntity
import com.mandor.app.domain.employee.EmployeeCodeGenerator
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.util.UUID

data class EmployeeInput(
    val name: String,
    val address: String? = null,
    val phone: String? = null,
    val joinDate: String? = null,
    val notes: String? = null,
)

class EmployeeRepository(
    private val employeeDao: EmployeeDao,
    private val auditLogDao: AuditLogDao,
    private val runInTransaction: suspend (suspend () -> Unit) -> Unit,
    private val clockMillis: () -> Long = MandorDateTime::nowEpochMillis,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
) {
    fun searchEmployees(
        query: String,
        includeInactive: Boolean,
    ): Flow<List<EmployeeEntity>> =
        employeeDao.searchEmployees(
            query = query.trim(),
            includeInactive = includeInactive,
        )

    suspend fun getEmployee(id: String): EmployeeEntity? = employeeDao.getById(id)

    suspend fun createEmployee(input: EmployeeInput): EmployeeEntity {
        val normalizedName = input.name.trim()
        require(normalizedName.isNotEmpty()) { "Nama pekerja wajib diisi" }

        val normalizedJoinDate = normalizeOptionalDate(input.joinDate)
        val now = clockMillis()

        lateinit var created: EmployeeEntity
        runInTransaction {
            val code = EmployeeCodeGenerator.nextCode(employeeDao.getAllEmployeeCodes())
            created = EmployeeEntity(
                id = idGenerator(),
                employeeCode = code,
                name = normalizedName,
                address = input.address?.trim()?.takeIf { it.isNotEmpty() },
                phone = input.phone?.trim()?.takeIf { it.isNotEmpty() },
                joinDate = normalizedJoinDate,
                isActive = true,
                notes = input.notes?.trim()?.takeIf { it.isNotEmpty() },
                createdAt = now,
                updatedAt = now,
            )
            employeeDao.insert(created)
            auditLogDao.insert(
                AuditLogEntity(
                    id = idGenerator(),
                    entityType = ENTITY_TYPE,
                    entityId = created.id,
                    action = "CREATE",
                    oldValue = null,
                    newValue = "${created.employeeCode}|${created.name}|active=${created.isActive}",
                    createdAt = now,
                ),
            )
        }
        return created
    }

    suspend fun updateEmployee(
        employeeId: String,
        input: EmployeeInput,
    ): EmployeeEntity {
        val normalizedName = input.name.trim()
        require(normalizedName.isNotEmpty()) { "Nama pekerja wajib diisi" }

        val normalizedJoinDate = normalizeOptionalDate(input.joinDate)
        val now = clockMillis()

        lateinit var updated: EmployeeEntity
        runInTransaction {
            val existing = employeeDao.getById(employeeId)
                ?: throw IllegalArgumentException("Pekerja tidak ditemukan")

            updated = existing.copy(
                name = normalizedName,
                address = input.address?.trim()?.takeIf { it.isNotEmpty() },
                phone = input.phone?.trim()?.takeIf { it.isNotEmpty() },
                joinDate = normalizedJoinDate,
                notes = input.notes?.trim()?.takeIf { it.isNotEmpty() },
                updatedAt = now,
            )
            employeeDao.update(updated)
            auditLogDao.insert(
                AuditLogEntity(
                    id = idGenerator(),
                    entityType = ENTITY_TYPE,
                    entityId = existing.id,
                    action = "UPDATE",
                    oldValue = "${existing.employeeCode}|${existing.name}|phone=${existing.phone.orEmpty()}",
                    newValue = "${updated.employeeCode}|${updated.name}|phone=${updated.phone.orEmpty()}",
                    createdAt = now,
                ),
            )
        }
        return updated
    }

    suspend fun setEmployeeActive(
        employeeId: String,
        isActive: Boolean,
    ): EmployeeEntity {
        val now = clockMillis()
        lateinit var updated: EmployeeEntity
        runInTransaction {
            val existing = employeeDao.getById(employeeId)
                ?: throw IllegalArgumentException("Pekerja tidak ditemukan")

            if (existing.isActive == isActive) {
                updated = existing
                return@runInTransaction
            }

            updated = existing.copy(
                isActive = isActive,
                updatedAt = now,
            )
            employeeDao.update(updated)
            auditLogDao.insert(
                AuditLogEntity(
                    id = idGenerator(),
                    entityType = ENTITY_TYPE,
                    entityId = existing.id,
                    action = if (isActive) "REACTIVATE" else "DEACTIVATE",
                    oldValue = "is_active=${existing.isActive}",
                    newValue = "is_active=${updated.isActive}",
                    createdAt = now,
                ),
            )
        }
        return updated
    }

    private fun normalizeOptionalDate(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching { LocalDate.parse(trimmed).toString() }
            .getOrElse {
                throw IllegalArgumentException("Format tanggal bergabung harus YYYY-MM-DD")
            }
    }

    private companion object {
        const val ENTITY_TYPE = "employee"
    }
}
