package com.mandor.app.ui.attendance

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mandor.app.core.util.MandorDateTime
import com.mandor.app.data.local.entity.AttendanceEntity
import com.mandor.app.data.local.entity.EmployeeEntity
import com.mandor.app.data.repository.AttendanceRepository
import com.mandor.app.data.repository.EmployeeRepository
import com.mandor.app.domain.model.AttendanceStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class WorkerAttendanceItem(
    val employee: EmployeeEntity,
    val attendance: AttendanceEntity?,
)

data class AttendanceDateSummary(
    val presentCount: Int = 0,
    val sickCount: Int = 0,
    val permitCount: Int = 0,
    val absentCount: Int = 0,
    val holidayCount: Int = 0,
    val unrecordedCount: Int = 0,
)

data class PendingAttendanceEdit(
    val employee: EmployeeEntity,
    val currentAttendance: AttendanceEntity,
    val targetStatus: AttendanceStatus,
    val notes: String,
    val isSaving: Boolean = false,
)

data class AttendanceUiState(
    val selectedDate: String = MandorDateTime.todayIso(),
    val searchQuery: String = "",
    val summary: AttendanceDateSummary = AttendanceDateSummary(),
    val items: List<WorkerAttendanceItem> = emptyList(),
    val pendingEdit: PendingAttendanceEdit? = null,
    val showDatePickerDialog: Boolean = false,
    val dateInputError: String? = null,
    val feedbackMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceViewModel(
    private val employeeRepository: EmployeeRepository,
    private val attendanceRepository: AttendanceRepository,
) : ViewModel() {

    private val selectedDate = MutableStateFlow(MandorDateTime.todayIso())
    private val searchQuery = MutableStateFlow("")
    private val pendingEdit = MutableStateFlow<PendingAttendanceEdit?>(null)
    private val showDateDialog = MutableStateFlow(false)
    private val dateInputError = MutableStateFlow<String?>(null)
    private val feedbackMessage = MutableStateFlow<String?>(null)

    private val allEmployeesFlow = employeeRepository.searchEmployees(
        query = "",
        includeInactive = true,
    )

    private val attendancesForDateFlow = selectedDate.flatMapLatest { date ->
        attendanceRepository.observeByDate(date)
    }

    private val dialogStateFlow = combine(
        pendingEdit,
        showDateDialog,
        dateInputError,
        feedbackMessage,
    ) { edit, showDialog, dateErr, message ->
        DialogOverlayState(edit, showDialog, dateErr, message)
    }

    val uiState: StateFlow<AttendanceUiState> = combine(
        selectedDate,
        searchQuery,
        allEmployeesFlow,
        attendancesForDateFlow,
        dialogStateFlow,
    ) { date, query, allEmployees, attendances, overlay ->
        val attendanceByEmployee = attendances.associateBy { it.employeeId }

        // BR-007: Active workers are shown by default; inactive workers only appear if they already have an attendance record on this date.
        val visibleEmployees = allEmployees.filter { emp ->
            emp.isActive || attendanceByEmployee.containsKey(emp.id)
        }

        val allItems = visibleEmployees.map { emp ->
            WorkerAttendanceItem(
                employee = emp,
                attendance = attendanceByEmployee[emp.id],
            )
        }

        val summary = AttendanceDateSummary(
            presentCount = allItems.count { it.attendance?.status == AttendanceStatus.PRESENT },
            sickCount = allItems.count { it.attendance?.status == AttendanceStatus.SICK },
            permitCount = allItems.count { it.attendance?.status == AttendanceStatus.PERMIT },
            absentCount = allItems.count { it.attendance?.status == AttendanceStatus.ABSENT },
            holidayCount = allItems.count { it.attendance?.status == AttendanceStatus.HOLIDAY },
            unrecordedCount = allItems.count { it.attendance == null },
        )

        val trimmedQuery = query.trim()
        val filteredItems = if (trimmedQuery.isEmpty()) {
            allItems
        } else {
            allItems.filter { item ->
                item.employee.name.contains(trimmedQuery, ignoreCase = true) ||
                    item.employee.employeeCode.contains(trimmedQuery, ignoreCase = true)
            }
        }

        AttendanceUiState(
            selectedDate = date,
            searchQuery = query,
            summary = summary,
            items = filteredItems,
            pendingEdit = overlay.pendingEdit,
            showDatePickerDialog = overlay.showDateDialog,
            dateInputError = overlay.dateInputError,
            feedbackMessage = overlay.feedbackMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AttendanceUiState(),
    )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun shiftDate(days: Long) {
        val current = LocalDate.parse(selectedDate.value)
        selectedDate.value = current.plusDays(days).toString()
    }

    fun jumpToToday() {
        selectedDate.value = MandorDateTime.todayIso()
    }

    fun openDateDialog() {
        dateInputError.value = null
        showDateDialog.value = true
    }

    fun closeDateDialog() {
        dateInputError.value = null
        showDateDialog.value = false
    }

    fun applyDateInput(rawDate: String) {
        val parsed = runCatching { LocalDate.parse(rawDate.trim()).toString() }
        parsed.onSuccess { validDate ->
            selectedDate.value = validDate
            dateInputError.value = null
            showDateDialog.value = false
        }.onFailure {
            dateInputError.value = "Format tanggal harus YYYY-MM-DD"
        }
    }

    fun onSelectStatus(
        item: WorkerAttendanceItem,
        status: AttendanceStatus,
    ) {
        val existing = item.attendance
        if (existing == null) {
            val targetDate = selectedDate.value
            viewModelScope.launch {
                runCatching {
                    attendanceRepository.createAttendance(
                        employeeId = item.employee.id,
                        date = targetDate,
                        status = status,
                    )
                }.onSuccess {
                    feedbackMessage.value = "${item.employee.name}: ${status.labelId} disimpan"
                }.onFailure { error ->
                    feedbackMessage.value = error.message ?: "Gagal menyimpan absensi"
                }
            }
        } else {
            pendingEdit.value = PendingAttendanceEdit(
                employee = item.employee,
                currentAttendance = existing,
                targetStatus = status,
                notes = existing.notes.orEmpty(),
            )
        }
    }

    fun openEditDialog(item: WorkerAttendanceItem) {
        val existing = item.attendance ?: return
        pendingEdit.value = PendingAttendanceEdit(
            employee = item.employee,
            currentAttendance = existing,
            targetStatus = existing.status,
            notes = existing.notes.orEmpty(),
        )
    }

    fun updatePendingEdit(transform: (PendingAttendanceEdit) -> PendingAttendanceEdit) {
        pendingEdit.value = pendingEdit.value?.let(transform)
    }

    fun cancelEdit() {
        pendingEdit.value = null
    }

    fun confirmEdit() {
        val edit = pendingEdit.value ?: return
        pendingEdit.value = edit.copy(isSaving = true)
        viewModelScope.launch {
            runCatching {
                attendanceRepository.updateAttendance(
                    employeeId = edit.employee.id,
                    date = edit.currentAttendance.attendanceDate,
                    newStatus = edit.targetStatus,
                    notes = edit.notes,
                )
            }.onSuccess { updated ->
                pendingEdit.value = null
                feedbackMessage.value = "${edit.employee.name}: absensi diperbarui ke ${updated.status.labelId}"
            }.onFailure { error ->
                pendingEdit.value = null
                feedbackMessage.value = error.message ?: "Gagal memperbarui absensi"
            }
        }
    }

    fun consumeFeedbackMessage() {
        feedbackMessage.value = null
    }

    private data class DialogOverlayState(
        val pendingEdit: PendingAttendanceEdit?,
        val showDateDialog: Boolean,
        val dateInputError: String?,
        val feedbackMessage: String?,
    )

    class Factory(
        private val employeeRepository: EmployeeRepository,
        private val attendanceRepository: AttendanceRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(AttendanceViewModel::class.java)) {
                return AttendanceViewModel(employeeRepository, attendanceRepository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
