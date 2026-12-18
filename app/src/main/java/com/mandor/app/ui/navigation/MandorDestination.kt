package com.mandor.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector

enum class MandorDestination(
    val route: String,
    val title: String,
    val icon: ImageVector,
    val showInBottomBar: Boolean = false,
) {
    Dashboard(
        route = "dashboard",
        title = "Dashboard",
        icon = Icons.Filled.Dashboard,
        showInBottomBar = true,
    ),
    Employees(
        route = "employees",
        title = "Data Pekerja",
        icon = Icons.Filled.Groups,
    ),
    Attendance(
        route = "attendance",
        title = "Absensi",
        icon = Icons.Filled.FactCheck,
        showInBottomBar = true,
    ),
    SalaryHistory(
        route = "salary_history",
        title = "Riwayat Gaji",
        icon = Icons.Filled.AttachMoney,
    ),
    Fuel(
        route = "fuel",
        title = "BBM",
        icon = Icons.Filled.LocalGasStation,
        showInBottomBar = true,
    ),
    SalaryRecap(
        route = "salary_recap",
        title = "Rekap Gaji",
        icon = Icons.Filled.Payments,
        showInBottomBar = true,
    ),
    Reports(
        route = "reports",
        title = "Laporan",
        icon = Icons.Filled.Assessment,
    ),
    BackupRestore(
        route = "backup_restore",
        title = "Backup & Restore",
        icon = Icons.Filled.Backup,
    ),
    Settings(
        route = "settings",
        title = "Pengaturan",
        icon = Icons.Filled.Settings,
    );

    companion object {
        fun fromRoute(route: String?): MandorDestination =
            entries.firstOrNull { it.route == route } ?: Dashboard
    }
}
