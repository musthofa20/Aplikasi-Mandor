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
import androidx.compose.runtime.LaunchedEffect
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
import com.mandor.app.ui.attendance.AttendanceScreen
import com.mandor.app.ui.attendance.AttendanceViewModel
import com.mandor.app.ui.backup.BackupRestoreScreen
import com.mandor.app.ui.backup.BackupRestoreViewModel
import com.mandor.app.ui.dashboard.DashboardScreen
import com.mandor.app.ui.dashboard.DashboardViewModel
import com.mandor.app.ui.employees.EmployeesScreen
import com.mandor.app.ui.employees.EmployeesViewModel
import com.mandor.app.ui.fuel.FuelScreen
import com.mandor.app.ui.fuel.FuelViewModel
import com.mandor.app.ui.navigation.MandorDestination
import com.mandor.app.ui.recap.SalaryRecapScreen
import com.mandor.app.ui.recap.SalaryRecapViewModel
import com.mandor.app.ui.reports.ReportsScreen
import com.mandor.app.ui.reports.ReportsViewModel
import com.mandor.app.ui.salary.SalaryHistoryScreen
import com.mandor.app.ui.salary.SalaryHistoryViewModel
import com.mandor.app.ui.settings.SettingsScreen
import com.mandor.app.ui.settings.SettingsViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MandorApp(
    appContainer: AppContainer,
    requestedRoute: String? = null,
    onRequestedRouteHandled: () -> Unit = {},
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

    LaunchedEffect(requestedRoute) {
        val route = requestedRoute ?: return@LaunchedEffect
        navigateTo(MandorDestination.fromRoute(route))
        onRequestedRouteHandled()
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
                    val employeesViewModel: EmployeesViewModel = viewModel(
                        factory = EmployeesViewModel.Factory(appContainer.employeeRepository),
                    )
                    EmployeesScreen(viewModel = employeesViewModel)
                }
                composable(MandorDestination.Attendance.route) {
                    val attendanceViewModel: AttendanceViewModel = viewModel(
                        factory = AttendanceViewModel.Factory(
                            employeeRepository = appContainer.employeeRepository,
                            attendanceRepository = appContainer.attendanceRepository,
                        ),
                    )
                    AttendanceScreen(viewModel = attendanceViewModel)
                }
                composable(MandorDestination.SalaryHistory.route) {
                    val salaryHistoryViewModel: SalaryHistoryViewModel = viewModel(
                        factory = SalaryHistoryViewModel.Factory(
                            employeeRepository = appContainer.employeeRepository,
                            salaryRepository = appContainer.salaryRepository,
                        ),
                    )
                    SalaryHistoryScreen(viewModel = salaryHistoryViewModel)
                }
                composable(MandorDestination.Fuel.route) {
                    val fuelViewModel: FuelViewModel = viewModel(
                        factory = FuelViewModel.Factory(
                            employeeRepository = appContainer.employeeRepository,
                            fuelRepository = appContainer.fuelRepository,
                            userPreferencesRepository = appContainer.userPreferencesRepository,
                        ),
                    )
                    FuelScreen(viewModel = fuelViewModel)
                }
                composable(MandorDestination.SalaryRecap.route) {
                    val salaryRecapViewModel: SalaryRecapViewModel = viewModel(
                        factory = SalaryRecapViewModel.Factory(
                            employeeRepository = appContainer.employeeRepository,
                            salaryRecapRepository = appContainer.salaryRecapRepository,
                            userPreferencesRepository = appContainer.userPreferencesRepository,
                        ),
                    )
                    SalaryRecapScreen(viewModel = salaryRecapViewModel)
                }
                composable(MandorDestination.Reports.route) {
                    val reportsViewModel: ReportsViewModel = viewModel(
                        factory = ReportsViewModel.Factory(
                            employeeRepository = appContainer.employeeRepository,
                            reportRepository = appContainer.reportRepository,
                            userPreferencesRepository = appContainer.userPreferencesRepository,
                        ),
                    )
                    ReportsScreen(viewModel = reportsViewModel)
                }
                composable(MandorDestination.BackupRestore.route) {
                    val backupViewModel: BackupRestoreViewModel = viewModel(
                        factory = BackupRestoreViewModel.Factory(appContainer.backupRepository),
                    )
                    BackupRestoreScreen(viewModel = backupViewModel)
                }
                composable(MandorDestination.Settings.route) {
                    val settingsViewModel: SettingsViewModel = viewModel(
                        factory = SettingsViewModel.Factory(appContainer.userPreferencesRepository),
                    )
                    SettingsScreen(
                        viewModel = settingsViewModel,
                        onOpenBackupRestore = { navigateTo(MandorDestination.BackupRestore) },
                    )
                }
            }
        }
    }
}
