package com.mandor.app.ui.salary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mandor.app.core.util.MandorDateTime
import com.mandor.app.data.local.entity.EmployeeEntity
import com.mandor.app.data.local.entity.EmployeeSalaryHistoryEntity
import com.mandor.app.data.repository.EmployeeRepository
import com.mandor.app.data.repository.SalaryChangeInput
import com.mandor.app.data.repository.SalaryRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class SalaryFormState(
    val employeeId: String,
    val employeeLabel: String,
    val dailySalaryText: String = "",
    val effectiveDate: String = MandorDateTime.todayIso(),
    val notes: String = "",
    val salaryError: String? = null,
    val effectiveDateError: String? = null,
    val isChecking: Boolean = false,
)

data class SalaryChangeConfirmation(
    val employeeId: String,
    val employeeLabel: String,
    val dailySalary: Long,
    val effectiveDate: String,
    val notes: String,
    val affectedAttendanceCount: Int,
    val isSaving: Boolean = false,
)

data class SalaryHistoryUiState(
    val employees: List<EmployeeEntity> = emptyList(),
    val selectedEmployee: EmployeeEntity? = null,
    val currentEffectiveSalary: EmployeeSalaryHistoryEntity? = null,
    val history: List<EmployeeSalaryHistoryEntity> = emptyList(),
    val formState: SalaryFormState? = null,
    val pendingConfirmation: SalaryChangeConfirmation? = null,
    val feedbackMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class SalaryHistoryViewModel(
    private val employeeRepository: EmployeeRepository,
    private val salaryRepository: SalaryRepository,
) : ViewModel() {

    private val selectedEmployeeId = MutableStateFlow<String?>(null)
    private val formState = MutableStateFlow<SalaryFormState?>(null)
    private val pendingConfirmation = MutableStateFlow<SalaryChangeConfirmation?>(null)
    private val feedbackMessage = MutableStateFlow<String?>(null)

    private val employeesFlow = employeeRepository.searchEmployees(
        query = "",
        includeInactive = true,
    )

    private val resolvedEmployeeFlow = combine(employeesFlow, selectedEmployeeId) { employees, chosenId ->
        employees.firstOrNull { it.id == chosenId } ?: employees.firstOrNull()
    }

    private val historyFlow = resolvedEmployeeFlow.flatMapLatest { employee ->
        if (employee == null) flowOf(emptyList()) else salaryRepository.observeHistoryByEmployee(employee.id)
    }

    private val currentEffectiveFlow = resolvedEmployeeFlow.flatMapLatest { employee ->
        if (employee == null) {
            flowOf(null)
        } else {
            salaryRepository.observeEffectiveSalary(employee.id, MandorDateTime.todayIso())
        }
    }

    private val modalStateFlow = combine(
        formState,
        pendingConfirmation,
        feedbackMessage,
    ) { form, confirmation, message ->
        Triple(form, confirmation, message)
    }

    val uiState: StateFlow<SalaryHistoryUiState> = combine(
        employeesFlow,
        resolvedEmployeeFlow,
        currentEffectiveFlow,
        historyFlow,
        modalStateFlow,
    ) { employees, selected, effectiveSalary, history, modals ->
        SalaryHistoryUiState(
            employees = employees,
            selectedEmployee = selected,
            currentEffectiveSalary = effectiveSalary,
            history = history,
            formState = modals.first,
            pendingConfirmation = modals.second,
            feedbackMessage = modals.third,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SalaryHistoryUiState(),
    )

    fun selectEmployee(employeeId: String) {
        selectedEmployeeId.value = employeeId
    }

    fun openAddForm(employee: EmployeeEntity) {
        formState.value = SalaryFormState(
            employeeId = employee.id,
            employeeLabel = "${employee.name} (${employee.employeeCode})",
            effectiveDate = MandorDateTime.todayIso(),
        )
    }

    fun closeForm() {
        formState.value = null
    }

    fun updateForm(transform: (SalaryFormState) -> SalaryFormState) {
        formState.update { current ->
            current?.let {
                transform(it).copy(
                    salaryError = null,
                    effectiveDateError = null,
                )
            }
        }
    }

    fun submitFormForConfirmation() {
        val current = formState.value ?: return
        val parsedSalary = current.dailySalaryText.trim().toLongOrNull()
        val trimmedDate = current.effectiveDate.trim()

        val salaryError = when {
            current.dailySalaryText.isBlank() -> "Nominal gaji harian wajib diisi"
            parsedSalary == null || parsedSalary < 0L -> "Nominal harus bilangan bulat >= 0"
            else -> null
        }

        val dateError = when {
            trimmedDate.isEmpty() -> "Tanggal efektif wajib diisi"
            runCatching { LocalDate.parse(trimmedDate) }.isFailure -> "Format tanggal harus YYYY-MM-DD"
            else -> null
        }

        if (salaryError != null || dateError != null || parsedSalary == null) {
            formState.value = current.copy(
                salaryError = salaryError,
                effectiveDateError = dateError,
            )
            return
        }

        formState.value = current.copy(isChecking = true)
        viewModelScope.launch {
            runCatching {
                salaryRepository.previewSalaryChange(
                    employeeId = current.employeeId,
                    effectiveDate = trimmedDate,
                )
            }.onSuccess { preview ->
                formState.value = null
                pendingConfirmation.value = SalaryChangeConfirmation(
                    employeeId = current.employeeId,
                    employeeLabel = current.employeeLabel,
                    dailySalary = parsedSalary,
                    effectiveDate = preview.effectiveDate,
                    notes = current.notes.trim(),
                    affectedAttendanceCount = preview.affectedAttendanceCount,
                )
            }.onFailure { error ->
                formState.value = current.copy(
                    isChecking = false,
                    effectiveDateError = error.message ?: "Gagal memeriksa tanggal efektif",
                )
            }
        }
    }

    fun cancelConfirmation() {
        pendingConfirmation.value = null
    }

    fun confirmAndSaveSalary() {
        val confirmation = pendingConfirmation.value ?: return
        pendingConfirmation.value = confirmation.copy(isSaving = true)

        viewModelScope.launch {
            runCatching {
                salaryRepository.addSalaryChange(
                    input = SalaryChangeInput(
                        employeeId = confirmation.employeeId,
                        dailySalary = confirmation.dailySalary,
                        effectiveDate = confirmation.effectiveDate,
                        notes = confirmation.notes,
                    ),
                    confirmRetroactiveCorrection = confirmation.affectedAttendanceCount > 0,
                )
            }.onSuccess { result ->
                pendingConfirmation.value = null
                feedbackMessage.value = if (result.correctedAttendanceCount > 0) {
                    "Gaji baru disimpan & ${result.correctedAttendanceCount} absensi HADIR dikoreksi tercatat"
                } else {
                    "Riwayat gaji baru berhasil disimpan"
                }
            }.onFailure { error ->
                pendingConfirmation.value = null
                feedbackMessage.value = error.message ?: "Gagal menyimpan perubahan gaji"
            }
        }
    }

    fun consumeFeedbackMessage() {
        feedbackMessage.value = null
    }

    class Factory(
        private val employeeRepository: EmployeeRepository,
        private val salaryRepository: SalaryRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(SalaryHistoryViewModel::class.java)) {
                return SalaryHistoryViewModel(employeeRepository, salaryRepository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
