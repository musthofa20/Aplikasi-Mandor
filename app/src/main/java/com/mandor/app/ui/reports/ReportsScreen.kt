package com.mandor.app.ui.reports

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mandor.app.core.util.CurrencyFormatter
import com.mandor.app.core.util.MandorDateTime
import com.mandor.app.data.local.entity.EmployeeEntity
import com.mandor.app.data.repository.CombinedReportSummary
import com.mandor.app.data.repository.CombinedWorkerReportRow
import com.mandor.app.domain.model.DateRange
import com.mandor.app.domain.model.RecapPeriodType
import com.mandor.app.domain.report.ReportShareType

@Composable
fun ReportsScreen(
    viewModel: ReportsViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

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
        ReportPeriodBar(
            periodType = uiState.periodType,
            dateRange = uiState.dateRange,
            onPrevious = { viewModel.shiftPeriod(-1) },
            onNext = { viewModel.shiftPeriod(1) },
            onEditCustomRange = viewModel::openCustomRangeDialog,
        )

        Spacer(modifier = Modifier.height(8.dp))
        ReportWorkerDropdown(
            employees = uiState.employees,
            selectedEmployeeId = uiState.selectedEmployeeFilterId,
            onSelect = viewModel::selectEmployeeFilter,
        )

        Spacer(modifier = Modifier.height(10.dp))
        CombinedCostSummaryCard(
            summary = uiState.summary,
            onShareClick = {
                val defaultType = if (uiState.selectedEmployeeFilterId != null) {
                    ReportShareType.SALARY_SINGLE
                } else {
                    ReportShareType.TOTAL_COST_SUMMARY
                }
                viewModel.openShareDialog(initialType = defaultType)
            },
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
                    WorkerCombinedReportCard(
                        row = row,
                        onShareWorker = {
                            viewModel.openShareDialog(
                                initialType = ReportShareType.ATTENDANCE_SINGLE,
                                workerRow = row,
                            )
                        },
                    )
                }
            }
        }
    }

    uiState.shareDialog?.let { dialog ->
        ShareReportDialog(
            state = dialog,
            rows = uiState.summary.rows,
            onSelectType = viewModel::selectShareType,
            onSelectWorker = viewModel::selectShareWorker,
            onSendToWorkerWhatsApp = { waNumber ->
                sendToWhatsAppNumber(context, waNumber, dialog.previewText)
                viewModel.closeShareDialog()
            },
            onShare = {
                sharePlainText(context, dialog.previewText)
                viewModel.closeShareDialog()
            },
            onDismiss = viewModel::closeShareDialog,
        )
    }

    if (uiState.showCustomRangeDialog) {
        ReportCustomRangeDialog(
            initialRange = uiState.dateRange,
            error = uiState.customRangeError,
            onApply = viewModel::applyCustomRange,
            onDismiss = viewModel::closeCustomRangeDialog,
        )
    }
}

@Composable
private fun ReportPeriodBar(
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
private fun ReportWorkerDropdown(
    employees: List<EmployeeEntity>,
    selectedEmployeeId: String?,
    onSelect: (String?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = if (selectedEmployeeId == null) {
        "Seluruh Pekerja"
    } else {
        employees.firstOrNull { it.id == selectedEmployeeId }
            ?.let { "${it.employeeCode} - ${it.name}" }
            ?: "Seluruh Pekerja"
    }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text("Cakupan Pekerja") },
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
                text = { Text("Seluruh Pekerja") },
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
private fun CombinedCostSummaryCard(
    summary: CombinedReportSummary,
    onShareClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "Ringkasan Biaya Tenaga Kerja",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Total Gaji (${summary.totalPresentDays} hari HADIR)")
                Text(CurrencyFormatter.formatRupiah(summary.totalSalary), fontWeight = FontWeight.SemiBold)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Total BBM (terpisah)")
                Text(CurrencyFormatter.formatRupiah(summary.totalFuel), fontWeight = FontWeight.SemiBold)
            }
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Total Biaya", fontWeight = FontWeight.Bold)
                Text(
                    text = CurrencyFormatter.formatRupiah(summary.totalCost),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Button(
                onClick = onShareClick,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(imageVector = Icons.Filled.Share, contentDescription = null)
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                Text("Bagikan Laporan (WhatsApp / Lainnya)")
            }
        }
    }
}

@Composable
private fun WorkerCombinedReportCard(
    row: CombinedWorkerReportRow,
    onShareWorker: () -> Unit,
) {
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
                    if (!row.employeePhone.isNullOrBlank()) {
                        Text(
                            text = "WA: ${row.employeePhone}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = onShareWorker) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Kirim laporan ${row.employeeName}",
                    )
                }
            }
            Text(
                text = "HADIR: ${row.presentDays} | SAKIT: ${row.sickDays} | IZIN: ${row.permitDays} | ALPHA: ${row.absentDays} | LIBUR: ${row.holidayDays}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Total Gaji", style = MaterialTheme.typography.bodyMedium)
                Text(CurrencyFormatter.formatRupiah(row.totalSalary), style = MaterialTheme.typography.bodyMedium)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Total BBM (${row.fuelTransactionCount}x)", style = MaterialTheme.typography.bodyMedium)
                Text(CurrencyFormatter.formatRupiah(row.totalFuel), style = MaterialTheme.typography.bodyMedium)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Total Biaya", fontWeight = FontWeight.Bold)
                Text(
                    text = CurrencyFormatter.formatRupiah(row.totalCost),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareReportDialog(
    state: ShareDialogState,
    rows: List<CombinedWorkerReportRow>,
    onSelectType: (ReportShareType) -> Unit,
    onSelectWorker: (String) -> Unit,
    onSendToWorkerWhatsApp: (String) -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    var typeExpanded by remember { mutableStateOf(false) }
    var workerExpanded by remember { mutableStateOf(false) }
    val selectedWorker = rows.firstOrNull { it.employeeId == state.selectedWorkerId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bagikan Laporan") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ExposedDropdownMenuBox(
                    expanded = typeExpanded,
                    onExpandedChange = { typeExpanded = !typeExpanded },
                ) {
                    OutlinedTextField(
                        value = state.shareType.labelId,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Jenis Laporan") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = typeExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth(),
                    )
                    ExposedDropdownMenu(
                        expanded = typeExpanded,
                        onDismissRequest = { typeExpanded = false },
                    ) {
                        ReportShareType.entries.forEach { shareType ->
                            DropdownMenuItem(
                                text = { Text(shareType.labelId) },
                                onClick = {
                                    typeExpanded = false
                                    onSelectType(shareType)
                                },
                            )
                        }
                    }
                }

                if (state.shareType.requiresSingleWorker && rows.isNotEmpty()) {
                    ExposedDropdownMenuBox(
                        expanded = workerExpanded,
                        onExpandedChange = { workerExpanded = !workerExpanded },
                    ) {
                        OutlinedTextField(
                            value = selectedWorker?.let { "${it.employeeCode} - ${it.employeeName}" }.orEmpty(),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Pekerja") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = workerExpanded) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth(),
                        )
                        ExposedDropdownMenu(
                            expanded = workerExpanded,
                            onDismissRequest = { workerExpanded = false },
                        ) {
                            rows.forEach { row ->
                                DropdownMenuItem(
                                    text = { Text("${row.employeeCode} - ${row.employeeName}") },
                                    onClick = {
                                        workerExpanded = false
                                        onSelectWorker(row.employeeId)
                                    },
                                )
                            }
                        }
                    }

                    Text(
                        text = state.targetWhatsAppNumber?.let {
                            "Nomor WA tujuan: +$it"
                        } ?: "Nomor WA belum didaftarkan di Data Pekerja.",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.targetWhatsAppNumber != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                }

                Text(
                    text = "Pratinjau Teks:",
                    style = MaterialTheme.typography.labelLarge,
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = state.previewText,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.padding(12.dp),
                    )
                }

                if (state.shareType.requiresSingleWorker) {
                    Button(
                        onClick = {
                            state.targetWhatsAppNumber?.let(onSendToWorkerWhatsApp)
                        },
                        enabled = state.targetWhatsAppNumber != null,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = null)
                        Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                        Text("Kirim Langsung ke WA Pekerja")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onShare) {
                Text("Bagikan Lainnya")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        },
    )
}

@Composable
private fun ReportCustomRangeDialog(
    initialRange: DateRange,
    error: String?,
    onApply: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var startText by remember(initialRange) { mutableStateOf(initialRange.startDate) }
    var endText by remember(initialRange) { mutableStateOf(initialRange.endDate) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rentang Tanggal Laporan") },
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

private fun sendToWhatsAppNumber(
    context: Context,
    whatsAppNumber: String,
    text: String,
) {
    val uri = Uri.parse("https://wa.me/$whatsAppNumber?text=${Uri.encode(text)}")
    val packageCandidates = listOf("com.whatsapp", "com.whatsapp.w4b")
    for (pkg in packageCandidates) {
        val targetedIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage(pkg)
        }
        val launched = runCatching { context.startActivity(targetedIntent) }.isSuccess
        if (launched) return
    }

    val fallbackIntent = Intent(Intent.ACTION_VIEW, uri)
    runCatching { context.startActivity(fallbackIntent) }
        .onFailure {
            Toast.makeText(
                context,
                "WhatsApp atau browser tidak ditemukan di perangkat ini.",
                Toast.LENGTH_SHORT,
            ).show()
        }
}

private fun sharePlainText(context: Context, text: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val chooser = Intent.createChooser(sendIntent, "Bagikan Laporan MANDOR")
    context.startActivity(chooser)
}
