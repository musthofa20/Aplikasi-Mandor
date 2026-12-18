package com.mandor.app.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mandor.app.di.AppContainer
import com.mandor.app.ui.common.ModulePlaceholderScreen
import com.mandor.app.ui.dashboard.DashboardScreen
import com.mandor.app.ui.dashboard.DashboardViewModel
import com.mandor.app.ui.navigation.MandorDestination
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MandorApp(
    appContainer: AppContainer,
) {
    val navController = rememberNavController()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = MandorDestination.fromRoute(backStackEntry?.destination?.route)

    val navigateTo: (MandorDestination) -> Unit = { destination ->
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "MANDOR",
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
                MandorDestination.entries.forEach { destination ->
                    NavigationDrawerItem(
                        label = { Text(destination.title) },
                        selected = currentDestination == destination,
                        icon = {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = destination.title,
                            )
                        },
                        onClick = {
                            scope.launch { drawerState.close() }
                            navigateTo(destination)
                        },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
        },
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(currentDestination.title) },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(
                                imageVector = Icons.Filled.Menu,
                                contentDescription = "Buka menu navigasi",
                            )
                        }
                    },
                )
            },
            bottomBar = {
                NavigationBar {
                    MandorDestination.entries
                        .filter { it.showInBottomBar }
                        .forEach { destination ->
                            NavigationBarItem(
                                selected = currentDestination == destination,
                                onClick = { navigateTo(destination) },
                                icon = {
                                    Icon(
                                        imageVector = destination.icon,
                                        contentDescription = destination.title,
                                    )
                                },
                                label = { Text(destination.title) },
                            )
                        }
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = MandorDestination.Dashboard.route,
                modifier = Modifier.padding(innerPadding),
            ) {
                composable(MandorDestination.Dashboard.route) {
                    val dashboardViewModel: DashboardViewModel = viewModel(
                        factory = DashboardViewModel.Factory(appContainer.dashboardRepository),
                    )
                    DashboardScreen(
                        viewModel = dashboardViewModel,
                        onNavigate = navigateTo,
                    )
                }
                composable(MandorDestination.Employees.route) {
                    ModulePlaceholderScreen(
                        destination = MandorDestination.Employees,
                        sprintLabel = "Sprint 2",
                        description = "Master data pekerja: tambah, ubah, cari, dan nonaktifkan pekerja.",
                    )
                }
                composable(MandorDestination.Attendance.route) {
                    ModulePlaceholderScreen(
                        destination = MandorDestination.Attendance,
                        sprintLabel = "Sprint 4",
                        description = "Absensi harian seluruh pekerja aktif dengan validasi satu absensi per tanggal.",
                    )
                }
                composable(MandorDestination.SalaryHistory.route) {
                    ModulePlaceholderScreen(
                        destination = MandorDestination.SalaryHistory,
                        sprintLabel = "Sprint 3",
                        description = "Riwayat perubahan gaji harian dan tanggal efektif per pekerja.",
                    )
                }
                composable(MandorDestination.Fuel.route) {
                    ModulePlaceholderScreen(
                        destination = MandorDestination.Fuel,
                        sprintLabel = "Sprint 6",
                        description = "Pencatatan transaksi tunjangan BBM terpisah dari gaji.",
                    )
                }
                composable(MandorDestination.SalaryRecap.route) {
                    ModulePlaceholderScreen(
                        destination = MandorDestination.SalaryRecap,
                        sprintLabel = "Sprint 5",
                        description = "Perhitungan dan rekap gaji berdasarkan snapshot absensi HADIR.",
                    )
                }
                composable(MandorDestination.Reports.route) {
                    ModulePlaceholderScreen(
                        destination = MandorDestination.Reports,
                        sprintLabel = "Sprint 7",
                        description = "Laporan absensi, gaji, dan BBM serta berbagi melalui Share Intent / WhatsApp.",
                    )
                }
                composable(MandorDestination.BackupRestore.route) {
                    ModulePlaceholderScreen(
                        destination = MandorDestination.BackupRestore,
                        sprintLabel = "Sprint 8",
                        description = "Cadangkan dan pulihkan seluruh database lokal melalui Storage Access Framework.",
                    )
                }
                composable(MandorDestination.Settings.route) {
                    ModulePlaceholderScreen(
                        destination = MandorDestination.Settings,
                        sprintLabel = "Sprint 8",
                        description = "Preferensi format tanggal, awal minggu laporan, dan versi aplikasi.",
                    )
                }
            }
        }
    }
}
