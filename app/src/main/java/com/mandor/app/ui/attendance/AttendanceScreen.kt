package com.mandor.app.ui.attendance

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mandor.app.core.util.CurrencyFormatter
import com.mandor.app.core.util.MandorDateTime
import com.mandor.app.domain.model.AttendanceStatus

@Composable
fun AttendanceScreen(
    viewModel: AttendanceViewModel,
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
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(10.dp))
            DateHeaderBar(
                selectedDate = uiState.selectedDate,
                onPreviousDay = { viewModel.shiftDate(-1) },
                onNextDay = { viewModel.shiftDate(1) },
                onOpenDateDialog = viewModel::openDateDialog,
                onJumpToday = viewModel::jumpToToday,
            )

            Spacer(modifier = Modifier.height(8.dp))
            StatusSummaryStrip(summary = uiState.summary)

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = viewModel::onSearchQueryChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Cari pekerja (nama / kode)") },
                leadingIcon = {
                    Icon(imageVector = Icons.Filled.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                            Icon(imageVector = Icons.Filled.Clear, contentDescription = "Hapus pencarian")
                        }
                    }
                },
            )

            Spacer(modifier = Modifier.height(8.dp))
            if (uiState.items.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (uiState.searchQuery.isBlank()) {
                            "Belum ada pekerja aktif untuk absensi."
                        } else {
                            "Pekerja tidak ditemukan."
                        },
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
                        items = uiState.items,
                        key = { it.employee.id },
                    ) { item ->
                        WorkerAttendanceCard(
                            item = item,
                            onSelectStatus = { status -> viewModel.onSelectStatus(item, status) },
                            onEditNotes = { viewModel.openEditDialog(item) },
                        )
                    }
                }
            }
        }
    }

    if (uiState.showDatePickerDialog) {
        DateInputDialog(
            initialDate = uiState.selectedDate,
            error = uiState.dateInputError,
            onApply = viewModel::applyDateInput,
            onDismiss = viewModel::closeDateDialog,
        )
    }

    uiState.pendingEdit?.let { edit ->
        EditAttendanceDialog(
            edit = edit,
            onUpdate = viewModel::updatePendingEdit,
            onConfirm = viewModel::confirmEdit,
            onDismiss = viewModel::cancelEdit,
        )
    }
}

@Composable
private fun DateHeaderBar(
    selectedDate: String,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onOpenDateDialog: () -> Unit,
    onJumpToday: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onPreviousDay) {
                Icon(imageVector = Icons.Filled.ChevronLeft, contentDescription = "Hari sebelumnya")
            }
            OutlinedButton(onClick = onOpenDateDialog) {
                Icon(imageVector = Icons.Filled.CalendarToday, contentDescription = null)
                Spacer(modifier = Modifier.padding(horizontal = 4.dp))
                Text(
                    text = MandorDateTime.formatDisplayDate(selectedDate),
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selectedDate != MandorDateTime.todayIso()) {
                    TextButton(onClick = onJumpToday) {
                        Text("Hari Ini")
                    }
                }
                IconButton(onClick = onNextDay) {
                    Icon(imageVector = Icons.Filled.ChevronRight, contentDescription = "Hari berikutnya")
                }
            }
        }
    }
}

@Composable
private fun StatusSummaryStrip(summary: AttendanceDateSummary) {
    val chips = listOf(
        "HADIR ${summary.presentCount}",
        "SAKIT ${summary.sickCount}",
        "IZIN ${summary.permitCount}",
        "ALPHA ${summary.absentCount}",
        "LIBUR ${summary.holidayCount}",
        "Belum ${summary.unrecordedCount}",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        chips.forEach { label ->
            AssistChip(
                onClick = {},
                label = { Text(label) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WorkerAttendanceCard(
    item: WorkerAttendanceItem,
    onSelectStatus: (AttendanceStatus) -> Unit,
    onEditNotes: () -> Unit,
) {
    val attendance = item.attendance
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = item.employee.employeeCode,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        if (!item.employee.isActive) {
                            Text(
                                text = "[Tidak Aktif]",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    Text(
                        text = item.employee.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                if (attendance != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = if (attendance.status.isPaid) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Text(
                                text = CurrencyFormatter.formatRupiah(attendance.dailySalarySnapshot),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        IconButton(onClick = onEditNotes) {
                            Icon(
                                imageVector = Icons.Filled.EditNote,
                                contentDescription = "Ubah catatan absensi",
                            )
                        }
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                AttendanceStatus.entries.forEach { status ->
                    FilterChip(
                        selected = attendance?.status == status,
                        onClick = { onSelectStatus(status) },
                        label = { Text(status.labelId) },
                    )
                }
            }

            if (!attendance?.notes.isNullOrBlank()) {
                Text(
                    text = "Catatan: ${attendance?.notes}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DateInputDialog(
    initialDate: String,
    error: String?,
    onApply: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var dateText by remember(initialDate) { mutableStateOf(initialDate) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pilih Tanggal Absensi") },
        text = {
            OutlinedTextField(
                value = dateText,
                onValueChange = { dateText = it },
                label = { Text("Tanggal (YYYY-MM-DD)") },
                isError = error != null,
                supportingText = error?.let { msg -> { Text(msg) } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onApply(dateText) }) {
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditAttendanceDialog(
    edit: PendingAttendanceEdit,
    onUpdate: ((PendingAttendanceEdit) -> PendingAttendanceEdit) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!edit.isSaving) onDismiss() },
        title = { Text("Ubah Absensi Tercatat") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${edit.employee.name} (${edit.employee.employeeCode}) — ${MandorDateTime.formatDisplayDate(edit.currentAttendance.attendanceDate)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "Status sebelumnya: ${edit.currentAttendance.status.labelId}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AttendanceStatus.entries.forEach { status ->
                        FilterChip(
                            selected = edit.targetStatus == status,
                            onClick = { onUpdate { it.copy(targetStatus = status) } },
                            label = { Text(status.labelId) },
                        )
                    }
                }
                OutlinedTextField(
                    value = edit.notes,
                    onValueChange = { value -> onUpdate { it.copy(notes = value) } },
                    label = { Text("Catatan (opsional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Perubahan ini akan memperbarui snapshot gaji tanggal tersebut dan dicatat ke audit log.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = !edit.isSaving,
            ) {
                Text(if (edit.isSaving) "Menyimpan..." else "Simpan Perubahan")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !edit.isSaving,
            ) {
                Text("Batal")
            }
        },
    )
}
