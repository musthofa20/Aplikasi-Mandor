package com.mandor.app.ui.employees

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
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mandor.app.data.local.entity.EmployeeEntity

@Composable
fun EmployeesScreen(
    viewModel: EmployeesViewModel,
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
                    contentDescription = "Tambah pekerja",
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
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = viewModel::onSearchQueryChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("Cari nama atau kode pekerja") },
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = uiState.includeInactive,
                    onClick = { viewModel.onToggleIncludeInactive(!uiState.includeInactive) },
                    label = { Text("Tampilkan pekerja tidak aktif") },
                )
                Text(
                    text = "${uiState.employees.size} pekerja",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            if (uiState.employees.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (uiState.searchQuery.isBlank()) {
                            "Belum ada data pekerja. Tekan + untuk menambah."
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
                    contentPadding = PaddingValues(bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(
                        items = uiState.employees,
                        key = { it.id },
                    ) { employee ->
                        EmployeeCard(
                            employee = employee,
                            onClick = { viewModel.openEmployeeDetail(employee) },
                            onEdit = { viewModel.openEditForm(employee) },
                            onToggleActive = { viewModel.requestStatusChange(employee) },
                        )
                    }
                }
            }
        }
    }

    uiState.viewingEmployee?.let { employee ->
        EmployeeDetailDialog(
            employee = employee,
            onDismiss = viewModel::closeEmployeeDetail,
            onEdit = { viewModel.openEditForm(employee) },
            onToggleActive = { viewModel.requestStatusChange(employee) },
        )
    }

    uiState.formState?.let { form ->
        EmployeeFormDialog(
            form = form,
            onUpdate = viewModel::updateForm,
            onSave = viewModel::saveForm,
            onDismiss = viewModel::closeForm,
        )
    }

    uiState.pendingStatusChange?.let { employee ->
        val actionTitle = if (employee.isActive) "Nonaktifkan Pekerja?" else "Aktifkan Pekerja?"
        val actionBody = if (employee.isActive) {
            "${employee.name} (${employee.employeeCode}) tidak akan muncul sebagai pilihan default absensi baru. Riwayat absensi, gaji, dan BBM tetap tersimpan."
        } else {
            "${employee.name} (${employee.employeeCode}) akan aktif kembali dan muncul di daftar absensi harian."
        }
        AlertDialog(
            onDismissRequest = viewModel::cancelStatusChange,
            title = { Text(actionTitle) },
            text = { Text(actionBody) },
            confirmButton = {
                TextButton(onClick = viewModel::confirmStatusChange) {
                    Text(if (employee.isActive) "Nonaktifkan" else "Aktifkan")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancelStatusChange) {
                    Text("Batal")
                }
            },
        )
    }
}

@Composable
private fun EmployeeCard(
    employee: EmployeeEntity,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (employee.isActive) {
                MaterialTheme.colorScheme.surface
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = employee.employeeCode,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    StatusBadge(isActive = employee.isActive)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = employee.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (!employee.phone.isNullOrBlank()) {
                    Text(
                        text = "HP: ${employee.phone}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (!employee.joinDate.isNullOrBlank()) {
                    Text(
                        text = "Bergabung: ${employee.joinDate}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            IconButton(onClick = onEdit) {
                Icon(imageVector = Icons.Filled.Edit, contentDescription = "Ubah ${employee.name}")
            }
            IconButton(onClick = onToggleActive) {
                Icon(
                    imageVector = if (employee.isActive) Icons.Filled.PersonOff else Icons.Filled.PersonAdd,
                    contentDescription = if (employee.isActive) "Nonaktifkan" else "Aktifkan",
                )
            }
        }
    }
}

@Composable
private fun StatusBadge(isActive: Boolean) {
    val containerColor = if (isActive) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = if (isActive) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onErrorContainer
    }

    Surface(
        color = containerColor,
        shape = MaterialTheme.shapes.small,
    ) {
        Text(
            text = if (isActive) "Aktif" else "Tidak Aktif",
            color = contentColor,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun EmployeeDetailDialog(
    employee: EmployeeEntity,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onToggleActive: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${employee.name} (${employee.employeeCode})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Status: ${if (employee.isActive) "Aktif" else "Tidak Aktif"}")
                Text("Nomor HP: ${employee.phone ?: "-"}")
                Text("Alamat: ${employee.address ?: "-"}")
                Text("Tanggal Bergabung: ${employee.joinDate ?: "-"}")
                Text("Catatan: ${employee.notes ?: "-"}")
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Gaji harian dikelola melalui menu Riwayat Gaji.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onEdit) {
                Text("Ubah")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onToggleActive) {
                    Text(if (employee.isActive) "Nonaktifkan" else "Aktifkan")
                }
                TextButton(onClick = onDismiss) {
                    Text("Tutup")
                }
            }
        },
    )
}

@Composable
private fun EmployeeFormDialog(
    form: EmployeeFormState,
    onUpdate: ((EmployeeFormState) -> EmployeeFormState) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    val isEdit = form.editingEmployeeId != null
    AlertDialog(
        onDismissRequest = { if (!form.isSaving) onDismiss() },
        title = {
            Text(if (isEdit) "Ubah Pekerja (${form.existingCode.orEmpty()})" else "Tambah Pekerja")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!isEdit) {
                    AssistChip(
                        onClick = {},
                        label = { Text("Kode pekerja dibuat otomatis") },
                    )
                }
                OutlinedTextField(
                    value = form.name,
                    onValueChange = { value -> onUpdate { it.copy(name = value) } },
                    label = { Text("Nama pekerja *") },
                    isError = form.nameError != null,
                    supportingText = form.nameError?.let { error -> { Text(error) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = form.phone,
                    onValueChange = { value -> onUpdate { it.copy(phone = value) } },
                    label = { Text("Nomor HP / WhatsApp") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = form.address,
                    onValueChange = { value -> onUpdate { it.copy(address = value) } },
                    label = { Text("Alamat") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = form.joinDate,
                    onValueChange = { value -> onUpdate { it.copy(joinDate = value) } },
                    label = { Text("Tanggal bergabung (YYYY-MM-DD)") },
                    isError = form.joinDateError != null,
                    supportingText = form.joinDateError?.let { error -> { Text(error) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = form.notes,
                    onValueChange = { value -> onUpdate { it.copy(notes = value) } },
                    label = { Text("Catatan") },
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
