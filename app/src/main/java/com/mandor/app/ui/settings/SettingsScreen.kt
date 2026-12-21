package com.mandor.app.ui.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mandor.app.BuildConfig
import com.mandor.app.core.util.CurrencyFormatter
import com.mandor.app.notification.AttendanceReminderNotifier
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenBackupRestore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showTimeDialog by remember { mutableStateOf(false) }

    var pendingActionAfterPermission by remember { mutableStateOf<(() -> Unit)?>(null) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val action = pendingActionAfterPermission
        pendingActionAfterPermission = null
        if (granted) {
            action?.invoke()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Izin notifikasi ditolak. Aktifkan izin notifikasi di setelan HP.")
            }
        }
    }

    fun runWithNotificationPermission(action: () -> Unit) {
        if (AttendanceReminderNotifier.hasNotificationPermission(context) ||
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
        ) {
            action()
        } else {
            pendingActionAfterPermission = action
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val dateFormatOptions = listOf(
        "dd MMMM yyyy" to "18 Desember 2026",
        "dd/MM/yyyy" to "18/12/2026",
        "yyyy-MM-dd" to "2026-12-18",
    )

    val weekStartOptions = listOf(
        "MONDAY" to "Senin",
        "SUNDAY" to "Minggu",
    )

    val reminderTimePresets = listOf(
        8 to 0,
        12 to 0,
        17 to 0,
        19 to 0,
    )

    val formattedReminderTime = String.format(
        Locale.US,
        "%02d:%02d WIB",
        prefs.attendanceReminderHour,
        prefs.attendanceReminderMinute,
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pengingat Absensi Harian",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = if (prefs.attendanceReminderEnabled) {
                                    "Aktif setiap hari pukul $formattedReminderTime"
                                } else {
                                    "Nonaktif"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = prefs.attendanceReminderEnabled,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    runWithNotificationPermission {
                                        viewModel.updateAttendanceReminder(
                                            context = context,
                                            enabled = true,
                                        )
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Pengingat absensi dijadwalkan pukul $formattedReminderTime")
                                        }
                                    }
                                } else {
                                    viewModel.updateAttendanceReminder(
                                        context = context,
                                        enabled = false,
                                    )
                                }
                            },
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        reminderTimePresets.forEach { (h, m) ->
                            val label = String.format(Locale.US, "%02d:%02d", h, m)
                            FilterChip(
                                selected = prefs.attendanceReminderHour == h && prefs.attendanceReminderMinute == m,
                                onClick = {
                                    if (prefs.attendanceReminderEnabled) {
                                        runWithNotificationPermission {
                                            viewModel.updateAttendanceReminder(context, true, h, m)
                                        }
                                    } else {
                                        viewModel.updateAttendanceReminder(context, false, h, m)
                                    }
                                },
                                label = { Text(label) },
                            )
                        }
                        FilterChip(
                            selected = reminderTimePresets.none {
                                it.first == prefs.attendanceReminderHour && it.second == prefs.attendanceReminderMinute
                            },
                            onClick = { showTimeDialog = true },
                            label = { Text("Jam Lain") },
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            runWithNotificationPermission {
                                viewModel.sendTestNotification(context)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(imageVector = Icons.Filled.Notifications, contentDescription = null)
                        Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                        Text("Kirim Notifikasi Uji")
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Format Tanggal",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        dateFormatOptions.forEach { (pattern, sample) ->
                            FilterChip(
                                selected = prefs.dateFormatPattern == pattern,
                                onClick = { viewModel.setDateFormatPattern(pattern) },
                                label = { Text(sample) },
                            )
                        }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Awal Minggu Laporan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        weekStartOptions.forEach { (value, label) ->
                            FilterChip(
                                selected = prefs.weekStartDay == value,
                                onClick = { viewModel.setWeekStartDay(value) },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Mata Uang & Zona Waktu",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Format Rupiah: IDR bilangan bulat (contoh: ${CurrencyFormatter.formatRupiah(120_000)})",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "Zona Waktu: Asia/Jakarta (WIB)",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Cadangan Data (Backup & Restore)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Seluruh data pekerja, gaji, absensi, dan BBM hanya tersimpan di perangkat ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = onOpenBackupRestore,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(imageVector = Icons.Filled.Backup, contentDescription = null)
                        Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                        Text("Buka Backup & Restore")
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Informasi Aplikasi",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "MANDOR v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "Mode operasional: Offline / lokal pada satu perangkat",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (showTimeDialog) {
        ReminderTimeDialog(
            initialHour = prefs.attendanceReminderHour,
            initialMinute = prefs.attendanceReminderMinute,
            onSave = { hour, minute ->
                showTimeDialog = false
                if (prefs.attendanceReminderEnabled) {
                    runWithNotificationPermission {
                        viewModel.updateAttendanceReminder(context, true, hour, minute)
                    }
                } else {
                    viewModel.updateAttendanceReminder(context, false, hour, minute)
                }
            },
            onDismiss = { showTimeDialog = false },
        )
    }
}

@Composable
private fun ReminderTimeDialog(
    initialHour: Int,
    initialMinute: Int,
    onSave: (Int, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var hourText by remember(initialHour) { mutableStateOf(initialHour.toString().padStart(2, '0')) }
    var minuteText by remember(initialMinute) { mutableStateOf(initialMinute.toString().padStart(2, '0')) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Atur Jam Pengingat (WIB)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = hourText,
                        onValueChange = { raw ->
                            hourText = raw.filter { it.isDigit() }.take(2)
                            error = null
                        },
                        label = { Text("Jam (0-23)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = minuteText,
                        onValueChange = { raw ->
                            minuteText = raw.filter { it.isDigit() }.take(2)
                            error = null
                        },
                        label = { Text("Menit (0-59)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (error != null) {
                    Text(
                        text = error!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val h = hourText.toIntOrNull()
                    val m = minuteText.toIntOrNull()
                    if (h == null || h !in 0..23 || m == null || m !in 0..59) {
                        error = "Masukkan jam 0-23 dan menit 0-59"
                    } else {
                        onSave(h, m)
                    }
                },
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        },
    )
}
