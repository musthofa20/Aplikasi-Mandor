package com.mandor.app

import com.mandor.app.data.backup.BackupSerializer
import com.mandor.app.data.backup.InvalidBackupException
import com.mandor.app.data.local.dao.AuditLogDao
import com.mandor.app.data.local.dao.BackupDao
import com.mandor.app.data.local.entity.AppSettingEntity
import com.mandor.app.data.local.entity.AttendanceEntity
import com.mandor.app.data.local.entity.AuditLogEntity
import com.mandor.app.data.local.entity.EmployeeEntity
import com.mandor.app.data.local.entity.EmployeeSalaryHistoryEntity
import com.mandor.app.data.local.entity.FuelTransactionEntity
import com.mandor.app.data.preferences.AppPreferences
import com.mandor.app.data.repository.BackupRepository
import com.mandor.app.domain.model.AttendanceStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupAndRestoreTest {

    @Test
    fun `full round-trip export and restore preserves all tables and preferences`() = runTest {
        val sourceBackupDao = FakeBackupDao(
            employees = mutableListOf(
                EmployeeEntity("e1", "PKJ-001", "Budi", isActive = true, createdAt = 10L, updatedAt = 10L),
            ),
            salaries = mutableListOf(
                EmployeeSalaryHistoryEntity("s1", "e1", 120_000L, "2026-12-01", 11L),
            ),
            attendances = mutableListOf(
                AttendanceEntity("a1", "e1", "2026-12-18", AttendanceStatus.PRESENT, 120_000L, createdAt = 12L, updatedAt = 12L),
            ),
            fuels = mutableListOf(
                FuelTransactionEntity("f1", "e1", "2026-12-18", 25_000L, "Bensin", 13L, 13L),
            ),
            audits = mutableListOf(
                AuditLogEntity("au1", "employee", "e1", "CREATE", null, "PKJ-001", 10L),
            ),
            settings = mutableListOf(
                AppSettingEntity("set1", "note", "ok"),
            ),
        )
        val sourceRepo = BackupRepository(
            backupDao = sourceBackupDao,
            auditLogDao = FakeAuditLogDao(),
            readPreferences = { AppPreferences(dateFormatPattern = "dd/MM/yyyy", weekStartDay = "SUNDAY") },
            writePreferences = {},
            runInTransaction = { block -> block() },
            clockMillis = { 99_999L },
        )

        val exported = sourceRepo.exportBackup()
        assertEquals(1, exported.summary.employeeCount)
        assertEquals(1, exported.summary.salaryHistoryCount)
        assertEquals(1, exported.summary.attendanceCount)
        assertEquals(1, exported.summary.fuelTransactionCount)

        val targetBackupDao = FakeBackupDao(
            employees = mutableListOf(
                EmployeeEntity("old", "PKJ-999", "Old Worker", isActive = true, createdAt = 1L, updatedAt = 1L),
            ),
        )
        val targetAuditDao = FakeAuditLogDao()
        var restoredPrefs = AppPreferences()
        val targetRepo = BackupRepository(
            backupDao = targetBackupDao,
            auditLogDao = targetAuditDao,
            readPreferences = { restoredPrefs },
            writePreferences = { restoredPrefs = it },
            runInTransaction = { block -> block() },
            clockMillis = { 100_000L },
        )

        val restoredSummary = targetRepo.restoreBackup(exported.jsonText)
        assertEquals(1, restoredSummary.employeeCount)
        assertEquals(listOf("PKJ-001"), targetBackupDao.employees.map { it.employeeCode })
        assertEquals(1, targetBackupDao.salaries.size)
        assertEquals(1, targetBackupDao.attendances.size)
        assertEquals(1, targetBackupDao.fuels.size)
        assertEquals(1, targetBackupDao.settings.size)
        assertEquals("dd/MM/yyyy", restoredPrefs.dateFormatPattern)
        assertEquals("SUNDAY", restoredPrefs.weekStartDay)
        assertEquals("RESTORE", targetAuditDao.logs.last().action)
        assertTrue(targetBackupDao.employeesClearedAfterChildren)
    }

    @Test(expected = InvalidBackupException::class)
    fun `rejects non-MANDOR backup format`() {
        BackupSerializer.decodeAndValidate("""{"app":"OTHER","schemaVersion":1,"exportedAtMillis":1}""")
    }

    @Test(expected = InvalidBackupException::class)
    fun `rejects unsupported schema version`() {
        BackupSerializer.decodeAndValidate("""{"app":"MANDOR","schemaVersion":99,"exportedAtMillis":1}""")
    }

    @Test(expected = InvalidBackupException::class)
    fun `rejects backup with broken foreign key reference`() {
        val json = """
            {
              "app": "MANDOR",
              "schemaVersion": 1,
              "exportedAtMillis": 100,
              "employees": [],
              "attendances": [
                {
                  "id": "a1",
                  "employeeId": "missing-emp",
                  "attendanceDate": "2026-12-18",
                  "status": "PRESENT",
                  "dailySalarySnapshot": 100000,
                  "createdAt": 1,
                  "updatedAt": 1
                }
              ]
            }
        """.trimIndent()
        BackupSerializer.decodeAndValidate(json)
    }

    @Test(expected = InvalidBackupException::class)
    fun `rejects backup with duplicate attendance for same worker and date`() {
        val json = """
            {
              "app": "MANDOR",
              "schemaVersion": 1,
              "exportedAtMillis": 100,
              "employees": [
                {
                  "id": "e1",
                  "employeeCode": "PKJ-001",
                  "name": "Budi",
                  "isActive": true,
                  "createdAt": 1,
                  "updatedAt": 1
                }
              ],
              "attendances": [
                {
                  "id": "a1",
                  "employeeId": "e1",
                  "attendanceDate": "2026-12-18",
                  "status": "PRESENT",
                  "dailySalarySnapshot": 100000,
                  "createdAt": 1,
                  "updatedAt": 1
                },
                {
                  "id": "a2",
                  "employeeId": "e1",
                  "attendanceDate": "2026-12-18",
                  "status": "SICK",
                  "dailySalarySnapshot": 0,
                  "createdAt": 2,
                  "updatedAt": 2
                }
              ]
            }
        """.trimIndent()
        BackupSerializer.decodeAndValidate(json)
    }

    private class FakeBackupDao(
        val employees: MutableList<EmployeeEntity> = mutableListOf(),
        val salaries: MutableList<EmployeeSalaryHistoryEntity> = mutableListOf(),
        val attendances: MutableList<AttendanceEntity> = mutableListOf(),
        val fuels: MutableList<FuelTransactionEntity> = mutableListOf(),
        val audits: MutableList<AuditLogEntity> = mutableListOf(),
        val settings: MutableList<AppSettingEntity> = mutableListOf(),
    ) : BackupDao {
        var employeesClearedAfterChildren = false

        override suspend fun getAllEmployees(): List<EmployeeEntity> = employees.toList()
        override suspend fun getAllSalaryHistories(): List<EmployeeSalaryHistoryEntity> = salaries.toList()
        override suspend fun getAllAttendances(): List<AttendanceEntity> = attendances.toList()
        override suspend fun getAllFuelTransactions(): List<FuelTransactionEntity> = fuels.toList()
        override suspend fun getAllAuditLogs(): List<AuditLogEntity> = audits.toList()
        override suspend fun getAllSettings(): List<AppSettingEntity> = settings.toList()

        override suspend fun clearFuelTransactions() { fuels.clear() }
        override suspend fun clearAttendances() { attendances.clear() }
        override suspend fun clearSalaryHistories() { salaries.clear() }
        override suspend fun clearAuditLogs() { audits.clear() }
        override suspend fun clearSettings() { settings.clear() }
        override suspend fun clearEmployees() {
            employeesClearedAfterChildren = fuels.isEmpty() && attendances.isEmpty() && salaries.isEmpty()
            employees.clear()
        }

        override suspend fun insertEmployees(items: List<EmployeeEntity>) { employees.addAll(items) }
        override suspend fun insertSalaryHistories(items: List<EmployeeSalaryHistoryEntity>) { salaries.addAll(items) }
        override suspend fun insertAttendances(items: List<AttendanceEntity>) { attendances.addAll(items) }
        override suspend fun insertFuelTransactions(items: List<FuelTransactionEntity>) { fuels.addAll(items) }
        override suspend fun insertAuditLogs(items: List<AuditLogEntity>) { audits.addAll(items) }
        override suspend fun insertSettings(items: List<AppSettingEntity>) { settings.addAll(items) }
    }

    private class FakeAuditLogDao : AuditLogDao {
        val logs = mutableListOf<AuditLogEntity>()
        override fun observeRecent(limit: Int): Flow<List<AuditLogEntity>> = MutableStateFlow(logs)
        override suspend fun insert(log: AuditLogEntity) { logs.add(log) }
    }
}
