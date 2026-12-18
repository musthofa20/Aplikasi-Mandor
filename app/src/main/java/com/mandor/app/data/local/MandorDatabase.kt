package com.mandor.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.mandor.app.data.local.converter.MandorTypeConverters
import com.mandor.app.data.local.dao.AppSettingDao
import com.mandor.app.data.local.dao.AttendanceDao
import com.mandor.app.data.local.dao.AuditLogDao
import com.mandor.app.data.local.dao.BackupDao
import com.mandor.app.data.local.dao.EmployeeDao
import com.mandor.app.data.local.dao.FuelTransactionDao
import com.mandor.app.data.local.dao.SalaryHistoryDao
import com.mandor.app.data.local.entity.AppSettingEntity
import com.mandor.app.data.local.entity.AttendanceEntity
import com.mandor.app.data.local.entity.AuditLogEntity
import com.mandor.app.data.local.entity.EmployeeEntity
import com.mandor.app.data.local.entity.EmployeeSalaryHistoryEntity
import com.mandor.app.data.local.entity.FuelTransactionEntity

@Database(
    entities = [
        EmployeeEntity::class,
        EmployeeSalaryHistoryEntity::class,
        AttendanceEntity::class,
        FuelTransactionEntity::class,
        AuditLogEntity::class,
        AppSettingEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(MandorTypeConverters::class)
abstract class MandorDatabase : RoomDatabase() {
    abstract fun employeeDao(): EmployeeDao
    abstract fun salaryHistoryDao(): SalaryHistoryDao
    abstract fun attendanceDao(): AttendanceDao
    abstract fun fuelTransactionDao(): FuelTransactionDao
    abstract fun auditLogDao(): AuditLogDao
    abstract fun appSettingDao(): AppSettingDao
    abstract fun backupDao(): BackupDao

    companion object {
        private const val DATABASE_NAME = "mandor.db"

        fun create(context: Context): MandorDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                MandorDatabase::class.java,
                DATABASE_NAME,
            )
                .addCallback(object : Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        db.execSQL("PRAGMA foreign_keys = ON;")
                    }
                })
                .build()
    }
}
