package com.mandor.app.ui.backup

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mandor.app.data.backup.BackupSummary
import com.mandor.app.data.repository.BackupRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PendingRestoreState(
    val rawJson: String,
    val summary: BackupSummary,
)

data class BackupRestoreUiState(
    val isBusy: Boolean = false,
    val pendingRestore: PendingRestoreState? = null,
    val lastResultTitle: String? = null,
    val lastResultSummary: BackupSummary? = null,
    val feedbackMessage: String? = null,
    val isError: Boolean = false,
)

class BackupRestoreViewModel(
    private val backupRepository: BackupRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BackupRestoreUiState())
    val uiState: StateFlow<BackupRestoreUiState> = _uiState.asStateFlow()

    fun exportToUri(
        contentResolver: ContentResolver,
        uri: Uri,
    ) {
        _uiState.update { it.copy(isBusy = true, feedbackMessage = null, isError = false) }
        viewModelScope.launch {
            val result = runCatching {
                val exported = backupRepository.exportBackup()
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(exported.jsonText.toByteArray(Charsets.UTF_8))
                        stream.flush()
                    } ?: error("Tidak dapat membuka lokasi file tujuan")
                }
                exported.summary
            }
            result.onSuccess { summary ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        lastResultTitle = "Backup Berhasil Disimpan",
                        lastResultSummary = summary,
                        feedbackMessage = "File backup berhasil dibuat (${summary.employeeCount} pekerja, ${summary.attendanceCount} absensi, ${summary.fuelTransactionCount} BBM)",
                        isError = false,
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        feedbackMessage = error.message ?: "Gagal membuat file backup",
                        isError = true,
                    )
                }
            }
        }
    }

    fun inspectBackupUri(
        contentResolver: ContentResolver,
        uri: Uri,
    ) {
        _uiState.update { it.copy(isBusy = true, feedbackMessage = null, isError = false) }
        viewModelScope.launch {
            val result = runCatching {
                val rawJson = withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.use { stream ->
                        stream.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("Tidak dapat membaca file backup yang dipilih")
                }
                val summary = backupRepository.validateBackup(rawJson)
                PendingRestoreState(rawJson = rawJson, summary = summary)
            }
            result.onSuccess { pending ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        pendingRestore = pending,
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        feedbackMessage = error.message ?: "File backup tidak valid",
                        isError = true,
                    )
                }
            }
        }
    }

    fun cancelRestore() {
        _uiState.update { it.copy(pendingRestore = null) }
    }

    fun confirmRestore() {
        val pending = _uiState.value.pendingRestore ?: return
        _uiState.update { it.copy(isBusy = true, pendingRestore = null) }
        viewModelScope.launch {
            val result = runCatching {
                backupRepository.restoreBackup(pending.rawJson)
            }
            result.onSuccess { summary ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        lastResultTitle = "Restore Berhasil Diterapkan",
                        lastResultSummary = summary,
                        feedbackMessage = "Data berhasil dipulihkan (${summary.employeeCount} pekerja, ${summary.attendanceCount} absensi, ${summary.fuelTransactionCount} BBM)",
                        isError = false,
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isBusy = false,
                        feedbackMessage = error.message ?: "Gagal memulihkan data backup",
                        isError = true,
                    )
                }
            }
        }
    }

    fun consumeFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    class Factory(
        private val backupRepository: BackupRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(BackupRestoreViewModel::class.java)) {
                return BackupRestoreViewModel(backupRepository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
