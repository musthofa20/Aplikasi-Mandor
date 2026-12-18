package com.mandor.app.ui.fuel

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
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
import com.mandor.app.data.local.dao.FuelTransactionWithEmployeeRow
import com.mandor.app.data.local.entity.EmployeeEntity
import com.mandor.app.domain.model.DateRange
import com.mandor.app.domain.model.RecapPeriodType
import java.time.Instant
import java.time.format.DateTimeFormatter

private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun FuelScreen(
    viewModel: FuelViewModel,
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
            FloatingActionButton(onClick = viewModel::openAddForm) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Tambah transaksi BBM",
                )
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RecapPeriodType.entries.forEach { period ->
                    FilterChip(
                        selected = uiState.periodType == period,
                        onClick = { viewModel.selectPeriodType(period) },
                        label = { Text(period.labelId) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            FuelPeriodBar(
                periodType = uiState.periodType,
                dateRange = uiState.dateRange,
                onPrevious = { viewModel.shiftPeriod(-1) },
                onNext = { viewModel.shiftPeriod(1) },
                onEditCustomRange = viewModel::openCustomRangeDialog,
            )

            Spacer(modifier = Modifier.height(8.dp))
            FuelWorkerFilterDropdown(
                employees = uiState.allEmployees,
                selectedEmployeeId = uiState.selectedEmployeeFilterId,
                onSelect = viewModel::selectEmployeeFilter,
            )

            Spacer(modifier = Modifier.height(10.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                ),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Total Tunjangan BBM (Terpisah dari Gaji)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = CurrencyFormatter.formatRupiah(uiState.overview.totalFuelAllWorkers),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    Text(
                        text = "${uiState.overview.transactions.size} transaksi pada periode ini",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }

            if (uiState.overview.workerTotals.isNotEmpty() && uiState.selectedEmployeeFilterId == null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    uiState.overview.workerTotals.forEach { worker ->
                        AssistChip(
                            onClick = { viewModel.selectEmployeeFilter(worker.employeeId) },
                            label = {
                                Text("${worker.employeeName}: ${CurrencyFormatter.formatRupiah(worker.totalFuel)} (${worker.transactionCount}x)")
                            },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            if (uiState.overview.transactions.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Belum ada transaksi BBM pada periode ini. Tekan + untuk menambah.",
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
                        items = uiState.overview.transactions,
                        key = { it.id },
                    ) { tx ->
                        FuelTransactionCard(
                            transaction = tx,
                            onEdit = { viewModel.openEditForm(tx) },
                            onDelete = { viewModel.requestDelete(tx) },
                        )
                    }
                }
            }
        }
    }

    uiState.formState?.let { form ->
        val selectableEmployees = if (form.editingTransactionId == null) {
            uiState.activeEmployees
        } else {
            uiState.allEmployees.filter { it.isActive || it.id == form.selectedEmployeeId }
        }
        FuelFormDialog(
            form = form,
            employees = selectableEmployees,
            onUpdate = viewModel::updateForm,
            onSave = viewModel::saveForm,
            onDismiss = viewModel::closeForm,
        )
    }

    uiState.pendingDelete?.let { tx ->
        AlertDialog(
            onDismissRequest = viewModel::cancelDelete,
            title = { Text("Hapus Transaksi BBM?") },
            text = {
                Text(
                    "Transaksi BBM ${tx.employeeName} tanggal ${tx.transactionDate} sebesar ${CurrencyFormatter.formatRupiah(tx.amount)} akan dihapus.",
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmDelete) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelDelete) {
                    Text("Batal")
                }
            },
        )
    }

    if (uiState.showCustomRangeDialog) {
        FuelCustomRangeDialog(
            initialRange = uiState.dateRange,
            error = uiState.customRangeError,
            onApply = viewModel::applyCustomRange,
            onDismiss = viewModel::closeCustomRangeDialog,
        )
    }
}

@Composable
private fun FuelPeriodBar(
    periodType: RecapPeriodType,
    dateRange: DateRange,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onEditCustomRange: () -> Unit,
) {
    val label = if (dateRange.startDate == dateRange.endDate) {
        MandorDateTime.formatDisplayDate(dateRange.startDate)
    } else {
        "${MandorDateTime.formatDisplayDate(dateRange.startDate)} – ${MandorDateTime.formatDisplayDate(dateRange.endDate)}"
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (periodType == RecapPeriodType.CUSTOM) {
                OutlinedButton(
                    onClick = onEditCustomRange,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(imageVector = Icons.Filled.DateRange, contentDescription = null)
                    Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                    Text(label)
                }
            } else {
                IconButton(onClick = onPrevious) {
                    Icon(imageVector = Icons.Filled.ChevronLeft, contentDescription = "Periode sebelumnya")
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(onClick = onNext) {
                    Icon(imageVector = Icons.Filled.ChevronRight, contentDescription = "Periode berikutnya")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FuelWorkerFilterDropdown(
    employees: List<EmployeeEntity>,
    selectedEmployeeId: String?,
    onSelect: (String?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = if (selectedEmployeeId == null) {
        "Semua Pekerja"
    } else {
        employees.firstOrNull { it.id == selectedEmployeeId }
            ?.let { "${it.employeeCode} - ${it.name}" }
            ?: "Semua Pekerja"
    }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text("Filter Pekerja") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            DropdownMenuItem(
                text = { Text("Semua Pekerja") },
                onClick = {
                    expanded = false
                    onSelect(null)
                },
            )
            employees.forEach { emp ->
                val suffix = if (emp.isActive) "" else " [Tidak Aktif]"
                DropdownMenuItem(
                    text = { Text("${emp.employeeCode} - ${emp.name}$suffix") },
                    onClick = {
                        expanded = false
                        onSelect(emp.id)
                    },
                )
            }
        }
    }
}

@Composable
private fun FuelTransactionCard(
    transaction: FuelTransactionWithEmployeeRow,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val inputTime = Instant.ofEpochMilli(transaction.createdAt)
        .atZone(MandorDateTime.JAKARTA_ZONE)
        .format(TIME_FORMATTER)

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${transaction.employeeCode} - ${transaction.employeeName}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${MandorDateTime.formatDisplayDate(transaction.transactionDate)} • $inputTime WIB",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = CurrencyFormatter.formatRupiah(transaction.amount),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary,
                )
                if (!transaction.description.isNullOrBlank()) {
                    Text(
                        text = transaction.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onEdit) {
                Icon(imageVector = Icons.Filled.Edit, contentDescription = "Ubah transaksi BBM")
            }
            IconButton(onClick = onDelete) {
                Icon(imageVector = Icons.Filled.Delete, contentDescription = "Hapus transaksi BBM")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FuelFormDialog(
    form: FuelFormState,
    employees: List<EmployeeEntity>,
    onUpdate: ((FuelFormState) -> FuelFormState) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedEmployee = employees.firstOrNull { it.id == form.selectedEmployeeId }
    val employeeLabel = selectedEmployee?.let { "${it.employeeCode} - ${it.name}" }.orEmpty()

    AlertDialog(
        onDismissRequest = { if (!form.isSaving) onDismiss() },
        title = {
            Text(if (form.editingTransactionId == null) "Tambah Transaksi BBM" else "Ubah Transaksi BBM")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded },
                ) {
                    OutlinedTextField(
                        value = employeeLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Pekerja *") },
                        isError = form.employeeError != null,
                        supportingText = form.employeeError?.let { err -> { Text(err) } },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth(),
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                    ) {
                        employees.forEach { emp ->
                            DropdownMenuItem(
                                text = { Text("${emp.employeeCode} - ${emp.name}") },
                                onClick = {
                                    expanded = false
                                    onUpdate { it.copy(selectedEmployeeId = emp.id) }
                                },
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = form.transactionDate,
                    onValueChange = { value -> onUpdate { it.copy(transactionDate = value) } },
                    label = { Text("Tanggal transaksi (YYYY-MM-DD) *") },
                    isError = form.dateError != null,
                    supportingText = form.dateError?.let { err -> { Text(err) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = form.amountText,
                    onValueChange = { raw ->
                        val digitsOnly = raw.filter { it.isDigit() }
                        onUpdate { it.copy(amountText = digitsOnly) }
                    },
                    label = { Text("Nominal BBM (Rp) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = form.amountError != null,
                    supportingText = form.amountError?.let { err -> { Text(err) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = form.description,
                    onValueChange = { value -> onUpdate { it.copy(description = value) } },
                    label = { Text("Keterangan / tujuan (opsional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onSave,
                enabled = !form.isSaving,
            ) {
                Text(if (form.isSaving) "Menyimpan..." else "Simpan")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !form.isSaving,
            ) {
                Text("Batal")
            }
        },
    )
}

@Composable
private fun FuelCustomRangeDialog(
    initialRange: DateRange,
    error: String?,
    onApply: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var startText by remember(initialRange) { mutableStateOf(initialRange.startDate) }
    var endText by remember(initialRange) { mutableStateOf(initialRange.endDate) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rentang Tanggal BBM") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = startText,
                    onValueChange = { startText = it },
                    label = { Text("Tanggal mulai (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = endText,
                    onValueChange = { endText = it },
                    label = { Text("Tanggal akhir (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (error != null) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(startText, endText) }) {
                Text("Terapkan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        },
    )
}
