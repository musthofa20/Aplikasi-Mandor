package com.mandor.app.ui.salary

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mandor.app.core.util.CurrencyFormatter
import com.mandor.app.core.util.MandorDateTime
import com.mandor.app.data.local.entity.EmployeeEntity
import com.mandor.app.data.local.entity.EmployeeSalaryHistoryEntity
import java.time.Instant
import java.time.format.DateTimeFormatter

private val TIMESTAMP_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

@Composable
fun SalaryHistoryScreen(
    viewModel: SalaryHistoryViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.feedbackMessage) {
        val message = uiState.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeFeedbackMessage()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            uiState.selectedEmployee?.let { employee ->
                FloatingActionButton(onClick = { viewModel.openAddForm(employee) }) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Tambah perubahan gaji",
                    )
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            if (uiState.employees.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Belum ada pekerja. Tambahkan pekerja di menu Data Pekerja terlebih dahulu.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                EmployeeDropdownSelector(
                    employees = uiState.employees,
                    selected = uiState.selectedEmployee,
                    onSelect = viewModel::selectEmployee,
                )

                Spacer(modifier = Modifier.height(12.dp))
                CurrentSalaryBanner(currentSalary = uiState.currentEffectiveSalary)

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Riwayat Perubahan Gaji",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (uiState.history.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Belum ada riwayat gaji untuk pekerja ini. Tekan + untuk menetapkan gaji harian.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(
                            items = uiState.history,
                            key = { it.id },
                        ) { item ->
                            SalaryHistoryCard(
                                entry = item,
                                isCurrentlyEffective = item.id == uiState.currentEffectiveSalary?.id,
                            )
                        }
                    }
                }
            }
        }
    }

    uiState.formState?.let { form ->
        AddSalaryDialog(
            form = form,
            onUpdate = viewModel::updateForm,
            onNext = viewModel::submitFormForConfirmation,
            onDismiss = viewModel::closeForm,
        )
    }

    uiState.pendingConfirmation?.let { confirm ->
        SalaryConfirmationDialog(
            confirmation = confirm,
            onConfirm = viewModel::confirmAndSaveSalary,
            onDismiss = viewModel::cancelConfirmation,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EmployeeDropdownSelector(
    employees: List<EmployeeEntity>,
    selected: EmployeeEntity?,
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedText = selected?.let {
        val statusSuffix = if (it.isActive) "" else " [Tidak Aktif]"
        "${it.employeeCode} - ${it.name}$statusSuffix"
    }.orEmpty()

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
    ) {
        OutlinedTextField(
            value = selectedText,
            onValueChange = {},
            readOnly = true,
            label = { Text("Pilih Pekerja") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            employees.forEach { employee ->
                val suffix = if (employee.isActive) "" else " [Tidak Aktif]"
                DropdownMenuItem(
                    text = { Text("${employee.employeeCode} - ${employee.name}$suffix") },
                    onClick = {
                        expanded = false
                        onSelect(employee.id)
                    },
                )
            }
        }
    }
}

@Composable
private fun CurrentSalaryBanner(currentSalary: EmployeeSalaryHistoryEntity?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Gaji Harian Berlaku Hari Ini",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = currentSalary?.let { CurrencyFormatter.formatRupiah(it.dailySalary) } ?: "Belum ditetapkan",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            currentSalary?.let {
                Text(
                    text = "Berlaku sejak ${MandorDateTime.formatDisplayDate(it.effectiveDate)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

@Composable
private fun SalaryHistoryCard(
    entry: EmployeeSalaryHistoryEntity,
    isCurrentlyEffective: Boolean,
) {
    val recordedAt = Instant.ofEpochMilli(entry.createdAt)
        .atZone(MandorDateTime.JAKARTA_ZONE)
        .format(TIMESTAMP_FORMATTER)

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = CurrencyFormatter.formatRupiah(entry.dailySalary),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                if (isCurrentlyEffective) {
                    Text(
                        text = "Aktif saat ini",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Text(
                text = "Tanggal efektif: ${MandorDateTime.formatDisplayDate(entry.effectiveDate)} (${entry.effectiveDate})",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = "Dicatat: $recordedAt WIB",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!entry.notes.isNullOrBlank()) {
                Text(
                    text = "Catatan: ${entry.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AddSalaryDialog(
    form: SalaryFormState,
    onUpdate: ((SalaryFormState) -> SalaryFormState) -> Unit,
    onNext: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!form.isChecking) onDismiss() },
        title = { Text("Perubahan Gaji Harian") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Pekerja: ${form.employeeLabel}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                OutlinedTextField(
                    value = form.dailySalaryText,
                    onValueChange = { raw ->
                        val digitsOnly = raw.filter { it.isDigit() }
                        onUpdate { it.copy(dailySalaryText = digitsOnly) }
                    },
                    label = { Text("Nominal gaji harian (Rp) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = form.salaryError != null,
                    supportingText = form.salaryError?.let { error -> { Text(error) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = form.effectiveDate,
                    onValueChange = { value -> onUpdate { it.copy(effectiveDate = value) } },
                    label = { Text("Tanggal efektif (YYYY-MM-DD) *") },
                    isError = form.effectiveDateError != null,
                    supportingText = form.effectiveDateError?.let { error -> { Text(error) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = form.notes,
                    onValueChange = { value -> onUpdate { it.copy(notes = value) } },
                    label = { Text("Catatan perubahan (opsional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onNext,
                enabled = !form.isChecking,
            ) {
                Text(if (form.isChecking) "Memeriksa..." else "Lanjut")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !form.isChecking,
            ) {
                Text("Batal")
            }
        },
    )
}

@Composable
private fun SalaryConfirmationDialog(
    confirmation: SalaryChangeConfirmation,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isRetroactive = confirmation.affectedAttendanceCount > 0
    AlertDialog(
        onDismissRequest = { if (!confirmation.isSaving) onDismiss() },
        title = {
            Text(if (isRetroactive) "Konfirmasi Perubahan Retroaktif" else "Konfirmasi Simpan Gaji")
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Pekerja: ${confirmation.employeeLabel}")
                Text("Nominal baru: ${CurrencyFormatter.formatRupiah(confirmation.dailySalary)} / hari")
                Text("Tanggal efektif: ${MandorDateTime.formatDisplayDate(confirmation.effectiveDate)}")
                if (isRetroactive) {
                    Text(
                        text = "Perhatian: Sudah ada ${confirmation.affectedAttendanceCount} data absensi sejak tanggal efektif ini. Jika dilanjutkan, snapshot gaji pada absensi HADIR terkait akan dikoreksi dan dicatat ke audit log.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    Text(
                        text = "Absensi sebelum tanggal efektif tetap menggunakan gaji sebelumnya.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = !confirmation.isSaving,
            ) {
                Text(if (confirmation.isSaving) "Menyimpan..." else "Simpan")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !confirmation.isSaving,
            ) {
                Text("Batal")
            }
        },
    )
}
