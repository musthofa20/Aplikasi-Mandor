package com.mandor.app.ui.employees

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mandor.app.core.util.MandorDateTime
import com.mandor.app.data.local.entity.EmployeeEntity
import com.mandor.app.data.repository.EmployeeInput
import com.mandor.app.data.repository.EmployeeRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class EmployeeFormState(
    val editingEmployeeId: String? = null,
    val existingCode: String? = null,
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val joinDate: String = MandorDateTime.todayIso(),
    val notes: String = "",
    val nameError: String? = null,
    val joinDateError: String? = null,
    val isSaving: Boolean = false,
)

data class EmployeesUiState(
    val searchQuery: String = "",
    val includeInactive: Boolean = false,
    val employees: List<EmployeeEntity> = emptyList(),
    val viewingEmployee: EmployeeEntity? = null,
    val formState: EmployeeFormState? = null,
    val pendingStatusChange: EmployeeEntity? = null,
    val feedbackMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class EmployeesViewModel(
    private val repository: EmployeeRepository,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val includeInactive = MutableStateFlow(false)
    private val viewingEmployee = MutableStateFlow<EmployeeEntity?>(null)
    private val formState = MutableStateFlow<EmployeeFormState?>(null)
    private val pendingStatusChange = MutableStateFlow<EmployeeEntity?>(null)
    private val feedbackMessage = MutableStateFlow<String?>(null)

    private val employeesFlow = combine(searchQuery, includeInactive) { query, showInactive ->
        query to showInactive
    }.flatMapLatest { (query, showInactive) ->
        repository.searchEmployees(query = query, includeInactive = showInactive)
    }

    private val dialogStateFlow = combine(
        viewingEmployee,
        formState,
        pendingStatusChange,
        feedbackMessage,
    ) { viewing, form, pendingToggle, message ->
        DialogState(
            viewingEmployee = viewing,
            formState = form,
            pendingStatusChange = pendingToggle,
            feedbackMessage = message,
        )
    }

    val uiState: StateFlow<EmployeesUiState> = combine(
        searchQuery,
        includeInactive,
        employeesFlow,
        dialogStateFlow,
    ) { query, showInactive, employees, dialogs ->
        EmployeesUiState(
            searchQuery = query,
            includeInactive = showInactive,
            employees = employees,
            viewingEmployee = dialogs.viewingEmployee,
            formState = dialogs.formState,
            pendingStatusChange = dialogs.pendingStatusChange,
            feedbackMessage = dialogs.feedbackMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = EmployeesUiState(),
    )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onToggleIncludeInactive(include: Boolean) {
        includeInactive.value = include
    }

    fun openEmployeeDetail(employee: EmployeeEntity) {
        viewingEmployee.value = employee
    }

    fun closeEmployeeDetail() {
        viewingEmployee.value = null
    }

    fun openAddForm() {
        formState.value = EmployeeFormState(
            joinDate = MandorDateTime.todayIso(),
        )
    }

    fun openEditForm(employee: EmployeeEntity) {
        viewingEmployee.value = null
        formState.value = EmployeeFormState(
            editingEmployeeId = employee.id,
            existingCode = employee.employeeCode,
            name = employee.name,
            phone = employee.phone.orEmpty(),
            address = employee.address.orEmpty(),
            joinDate = employee.joinDate.orEmpty(),
            notes = employee.notes.orEmpty(),
        )
    }

    fun closeForm() {
        formState.value = null
    }

    fun updateForm(transform: (EmployeeFormState) -> EmployeeFormState) {
        formState.update { current ->
            current?.let { transform(it).copy(nameError = null, joinDateError = null) }
        }
    }

    fun saveForm() {
        val current = formState.value ?: return
        val trimmedName = current.name.trim()
        val trimmedJoinDate = current.joinDate.trim()

        val nameError = if (trimmedName.isEmpty()) "Nama pekerja wajib diisi" else null
        val joinDateError = if (trimmedJoinDate.isNotEmpty() && runCatching { LocalDate.parse(trimmedJoinDate) }.isFailure) {
            "Format tanggal harus YYYY-MM-DD"
        } else {
            null
        }

        if (nameError != null || joinDateError != null) {
            formState.value = current.copy(
                nameError = nameError,
                joinDateError = joinDateError,
            )
            return
        }

        formState.value = current.copy(isSaving = true)
        viewModelScope.launch {
            val input = EmployeeInput(
                name = trimmedName,
                address = current.address,
                phone = current.phone,
                joinDate = trimmedJoinDate.ifEmpty { null },
                notes = current.notes,
            )
            val result = runCatching {
                if (current.editingEmployeeId == null) {
                    val created = repository.createEmployee(input)
                    "Pekerja ${created.name} (${created.employeeCode}) ditambahkan"
                } else {
                    val updated = repository.updateEmployee(current.editingEmployeeId, input)
                    "Data ${updated.name} diperbarui"
                }
            }
            result.onSuccess { message ->
                formState.value = null
                feedbackMessage.value = message
            }.onFailure { error ->
                formState.value = current.copy(
                    isSaving = false,
                    nameError = error.message ?: "Gagal menyimpan data pekerja",
                )
            }
        }
    }

    fun requestStatusChange(employee: EmployeeEntity) {
        viewingEmployee.value = null
        pendingStatusChange.value = employee
    }

    fun cancelStatusChange() {
        pendingStatusChange.value = null
    }

    fun confirmStatusChange() {
        val target = pendingStatusChange.value ?: return
        pendingStatusChange.value = null
        viewModelScope.launch {
            val newActive = !target.isActive
            runCatching {
                repository.setEmployeeActive(target.id, newActive)
            }.onSuccess { updated ->
                feedbackMessage.value = if (updated.isActive) {
                    "${updated.name} diaktifkan kembali"
                } else {
                    "${updated.name} dinonaktifkan"
                }
            }.onFailure { error ->
                feedbackMessage.value = error.message ?: "Gagal mengubah status pekerja"
            }
        }
    }

    fun consumeFeedbackMessage() {
        feedbackMessage.value = null
    }

    private data class DialogState(
        val viewingEmployee: EmployeeEntity?,
        val formState: EmployeeFormState?,
        val pendingStatusChange: EmployeeEntity?,
        val feedbackMessage: String?,
    )

    class Factory(
        private val repository: EmployeeRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(EmployeesViewModel::class.java)) {
                return EmployeesViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
