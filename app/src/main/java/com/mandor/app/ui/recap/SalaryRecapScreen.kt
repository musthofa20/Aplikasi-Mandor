package com.mandor.app.ui.recap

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mandor.app.core.util.CurrencyFormatter
import com.mandor.app.core.util.MandorDateTime
import com.mandor.app.data.local.dao.FuelTransactionWithEmployeeRow
import com.mandor.app.data.local.entity.AttendanceEntity
import com.mandor.app.data.local.entity.EmployeeEntity
import com.mandor.app.data.repository.SalaryRecapWorkerRow
import com.mandor.app.domain.model.DateRange
import com.mandor.app.domain.model.RecapPeriodType

@Composable
fun SalaryRecapScreen(
    viewModel: SalaryRecapViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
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
        PeriodRangeCard(
            periodType = uiState.periodType,
            dateRange = uiState.dateRange,
            onPrevious = { viewModel.shiftPeriod(-1) },
            onNext = { viewModel.shiftPeriod(1) },
            onEditCustomRange = viewModel::openCustomRangeDialog,
        )

        Spacer(modifier = Modifier.height(8.dp))
        WorkerFilterDropdown(
            employees = uiState.employees,
            selectedEmployeeId = uiState.selectedEmployeeFilterId,
            onSelect = viewModel::selectEmployeeFilter,
        )

        Spacer(modifier = Modifier.height(10.dp))
        TotalSalaryCard(
            totalSalary = uiState.summary.totalSalaryAllWorkers,
            totalFuel = uiState.summary.totalFuelAllWorkers,
            totalCost = uiState.summary.totalCostAllWorkers,
            totalPaidDays = uiState.summary.totalPaidDays,
        )

        Spacer(modifier = Modifier.height(10.dp))
        if (uiState.summary.rows.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Belum ada data absensi atau BBM pada periode ini.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(
                    items = uiState.summary.rows,
                    key = { it.employeeId },
                ) { row ->
                    WorkerRecapCard(
                        row = row,
                        onClick = { viewModel.openWorkerDetail(row) },
                    )
                }
            }
        }
    }

    if (uiState.showCustomRangeDialog) {
        CustomRangeDialog(
            initialRange = uiState.dateRange,
            error = uiState.customRangeError,
            onApply = viewModel::applyCustomRange,
            onDismiss = viewModel::closeCustomRangeDialog,
        )
    }

    uiState.detailWorker?.let { worker ->
        WorkerSalaryDetailDialog(
            worker = worker,
            dateRange = uiState.dateRange,
            attendances = uiState.detailAttendances,
            fuelTransactions = uiState.detailFuelTransactions,
            onDismiss = viewModel::closeWorkerDetail,
        )
    }
}

@Composable
private fun PeriodRangeCard(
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
private fun WorkerFilterDropdown(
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
private fun TotalSalaryCard(
    totalSalary: Long,
    totalFuel: Long,
    totalCost: Long,
    totalPaidDays: Int,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "Rekap Gaji & Tunjangan BBM",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Total Gaji ($totalPaidDays hari HADIR)", style = MaterialTheme.typography.bodyMedium)
                Text(CurrencyFormatter.formatRupiah(totalSalary), fontWeight = FontWeight.SemiBold)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Total BBM (terpisah)", style = MaterialTheme.typography.bodyMedium)
                Text(CurrencyFormatter.formatRupiah(totalFuel), fontWeight = FontWeight.SemiBold)
            }
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Total Biaya", fontWeight = FontWeight.Bold)
                Text(
                    text = CurrencyFormatter.formatRupiah(totalCost),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

@Composable
private fun WorkerRecapCard(
    row: SalaryRecapWorkerRow,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.employeeCode,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = row.employeeName + if (row.isActive) "" else " [Tidak Aktif]",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    text = CurrencyFormatter.formatRupiah(row.totalCost),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Text(
                text = "HADIR: ${row.presentDays} hari | SAKIT: ${row.sickDays} | IZIN: ${row.permitDays} | ALPHA: ${row.absentDays} | LIBUR: ${row.holidayDays}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Gaji: ${CurrencyFormatter.formatRupiah(row.totalSalary)}", style = MaterialTheme.typography.bodySmall)
                Text(
                    text = "BBM (${row.fuelTransactionCount}x): ${CurrencyFormatter.formatRupiah(row.totalFuel)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Text(
                text = "Ketuk untuk rincian absensi, gaji & BBM",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
            )
        }
    }
}

@Composable
private fun WorkerSalaryDetailDialog(
    worker: SalaryRecapWorkerRow,
    dateRange: DateRange,
    attendances: List<AttendanceEntity>,
    fuelTransactions: List<FuelTransactionWithEmployeeRow>,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${worker.employeeName} (${worker.employeeCode})") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Periode: ${dateRange.startDate} s.d. ${dateRange.endDate}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider()
                Text("Rincian Absensi & Gaji", style = MaterialTheme.typography.labelLarge)
                if (attendances.isEmpty()) {
                    Text("Tidak ada catatan absensi", style = MaterialTheme.typography.bodySmall)
                } else {
                    attendances.forEach { att ->
                        val amount = if (att.status.isPaid) att.dailySalarySnapshot else 0L
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${att.attendanceDate} (${att.status.labelId})",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = CurrencyFormatter.formatRupiah(amount),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
                HorizontalDivider()
                Text("Rincian Tunjangan BBM", style = MaterialTheme.typography.labelLarge)
                if (fuelTransactions.isEmpty()) {
                    Text("Tidak ada transaksi BBM", style = MaterialTheme.typography.bodySmall)
                } else {
                    fuelTransactions.forEach { fuel ->
                        val desc = fuel.description?.let { " ($it)" }.orEmpty()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${fuel.transactionDate}$desc",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = CurrencyFormatter.formatRupiah(fuel.amount),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Total Gaji (${worker.presentDays} hari HADIR)")
                    Text(CurrencyFormatter.formatRupiah(worker.totalSalary), fontWeight = FontWeight.SemiBold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Total BBM (${worker.fuelTransactionCount}x)")
                    Text(CurrencyFormatter.formatRupiah(worker.totalFuel), fontWeight = FontWeight.SemiBold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Total Biaya", fontWeight = FontWeight.Bold)
                    Text(CurrencyFormatter.formatRupiah(worker.totalCost), fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        },
    )
}

@Composable
private fun CustomRangeDialog(
    initialRange: DateRange,
    error: String?,
    onApply: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var startText by remember(initialRange) { mutableStateOf(initialRange.startDate) }
    var endText by remember(initialRange) { mutableStateOf(initialRange.endDate) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rentang Tanggal Rekap") },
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
