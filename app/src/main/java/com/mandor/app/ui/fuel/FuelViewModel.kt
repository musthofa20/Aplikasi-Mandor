package com.mandor.app.ui.fuel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mandor.app.core.util.MandorDateTime
import com.mandor.app.data.local.dao.FuelTransactionWithEmployeeRow
import com.mandor.app.data.local.entity.EmployeeEntity
import com.mandor.app.data.preferences.UserPreferencesRepository
import com.mandor.app.data.repository.EmployeeRepository
import com.mandor.app.data.repository.FuelOverview
import com.mandor.app.data.repository.FuelRepository
import com.mandor.app.data.repository.FuelTransactionInput
import com.mandor.app.domain.model.DateRange
import com.mandor.app.domain.model.PeriodRangeCalculator
import com.mandor.app.domain.model.RecapPeriodType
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

data class FuelFormState(
    val editingTransactionId: String? = null,
    val selectedEmployeeId: String = "",
    val transactionDate: String = MandorDateTime.todayIso(),
    val amountText: String = "",
    val description: String = "",
    val employeeError: String? = null,
    val dateError: String? = null,
    val amountError: String? = null,
    val isSaving: Boolean = false,
)

data class FuelUiState(
    val periodType: RecapPeriodType = RecapPeriodType.DAILY,
    val dateRange: DateRange = DateRange(MandorDateTime.todayIso(), MandorDateTime.todayIso()),
    val allEmployees: List<EmployeeEntity> = emptyList(),
    val activeEmployees: List<EmployeeEntity> = emptyList(),
    val selectedEmployeeFilterId: String? = null,
    val overview: FuelOverview = FuelOverview(
        startDate = MandorDateTime.todayIso(),
        endDate = MandorDateTime.todayIso(),
    ),
    val formState: FuelFormState? = null,
    val pendingDelete: FuelTransactionWithEmployeeRow? = null,
    val showCustomRangeDialog: Boolean = false,
    val customRangeError: String? = null,
    val feedbackMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class FuelViewModel(
    employeeRepository: EmployeeRepository,
    private val fuelRepository: FuelRepository,
    userPreferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    private val initialToday = LocalDate.parse(MandorDateTime.todayIso())
    private val periodType = MutableStateFlow(RecapPeriodType.DAILY)
    private val anchorDate = MutableStateFlow(initialToday)
    private val customRange = MutableStateFlow(initialToday.minusDays(6) to initialToday)
    private val selectedEmployeeFilterId = MutableStateFlow<String?>(null)
    private val formState = MutableStateFlow<FuelFormState?>(null)
    private val pendingDelete = MutableStateFlow<FuelTransactionWithEmployeeRow?>(null)
    private val showCustomRangeDialog = MutableStateFlow(false)
    private val customRangeError = MutableStateFlow<String?>(null)
    private val feedbackMessage = MutableStateFlow<String?>(null)

    private val allEmployeesFlow = employeeRepository.searchEmployees(
        query = "",
        includeInactive = true,
    )

    private val dateRangeFlow = combine(
        periodType,
        anchorDate,
        customRange,
        userPreferencesRepository.preferences,
    ) { type, anchor, custom, prefs ->
        PeriodRangeCalculator.resolveRange(
            periodType = type,
            anchorDate = anchor,
            weekStartDay = PeriodRangeCalculator.parseWeekStartDay(prefs.weekStartDay),
            customStart = custom.first,
            customEnd = custom.second,
        )
    }

    private val overviewFlow = combine(dateRangeFlow, selectedEmployeeFilterId) { range, empId ->
        range to empId
    }.flatMapLatest { (range, empId) ->
        fuelRepository.observeFuelOverview(
            startDate = range.startDate,
            endDate = range.endDate,
            employeeId = empId,
        )
    }

    private val filterControlsFlow = combine(
        periodType,
        dateRangeFlow,
        allEmployeesFlow,
        selectedEmployeeFilterId,
    ) { type, range, employees, filterId ->
        FilterControlsState(type, range, employees, filterId)
    }

    private val modalStateFlow = combine(
        formState,
        pendingDelete,
        showCustomRangeDialog,
        customRangeError,
        feedbackMessage,
    ) { form, toDelete, showRange, rangeErr, msg ->
        ModalState(form, toDelete, showRange, rangeErr, msg)
    }

    val uiState: StateFlow<FuelUiState> = combine(
        filterControlsFlow,
        overviewFlow,
        modalStateFlow,
    ) { controls, overview, modal ->
        FuelUiState(
            periodType = controls.periodType,
            dateRange = controls.dateRange,
            allEmployees = controls.employees,
            activeEmployees = controls.employees.filter { it.isActive },
            selectedEmployeeFilterId = controls.selectedEmployeeFilterId,
            overview = overview,
            formState = modal.formState,
            pendingDelete = modal.pendingDelete,
            showCustomRangeDialog = modal.showCustomRangeDialog,
            customRangeError = modal.customRangeError,
            feedbackMessage = modal.feedbackMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FuelUiState(),
    )

    fun selectPeriodType(type: RecapPeriodType) {
        periodType.value = type
        if (type == RecapPeriodType.CUSTOM) {
            openCustomRangeDialog()
        }
    }

    fun shiftPeriod(step: Long) {
        anchorDate.value = PeriodRangeCalculator.shiftAnchor(
            periodType = periodType.value,
            anchorDate = anchorDate.value,
            step = step,
        )
    }

    fun selectEmployeeFilter(employeeId: String?) {
        selectedEmployeeFilterId.value = employeeId
    }

    fun openAddForm() {
        val currentState = uiState.value
        val defaultEmployeeId = currentState.selectedEmployeeFilterId
            ?.takeIf { id -> currentState.activeEmployees.any { it.id == id } }
            ?: currentState.activeEmployees.firstOrNull()?.id.orEmpty()

        if (defaultEmployeeId.isEmpty()) {
            feedbackMessage.value = "Tambahkan pekerja aktif terlebih dahulu di menu Data Pekerja"
            return
        }

        val defaultDate = if (currentState.periodType == RecapPeriodType.DAILY) {
            currentState.dateRange.startDate
        } else {
            MandorDateTime.todayIso()
        }

        formState.value = FuelFormState(
            selectedEmployeeId = defaultEmployeeId,
            transactionDate = defaultDate,
        )
    }

    fun openEditForm(row: FuelTransactionWithEmployeeRow) {
        formState.value = FuelFormState(
            editingTransactionId = row.id,
            selectedEmployeeId = row.employeeId,
            transactionDate = row.transactionDate,
            amountText = row.amount.toString(),
            description = row.description.orEmpty(),
        )
    }

    fun closeForm() {
        formState.value = null
    }

    fun updateForm(transform: (FuelFormState) -> FuelFormState) {
        formState.update { current ->
            current?.let {
                transform(it).copy(
                    employeeError = null,
                    dateError = null,
                    amountError = null,
                )
            }
        }
    }

    fun saveForm() {
        val current = formState.value ?: return
        val parsedAmount = current.amountText.trim().toLongOrNull()
        val trimmedDate = current.transactionDate.trim()

        val empError = if (current.selectedEmployeeId.isBlank()) "Pilih pekerja terlebih dahulu" else null
        val dateError = when {
            trimmedDate.isEmpty() -> "Tanggal wajib diisi"
            runCatching { LocalDate.parse(trimmedDate) }.isFailure -> "Format tanggal harus YYYY-MM-DD"
            else -> null
        }
        val amountError = when {
            current.amountText.isBlank() -> "Nominal BBM wajib diisi"
            parsedAmount == null || parsedAmount <= 0L -> "Nominal harus lebih dari Rp0"
            else -> null
        }

        if (empError != null || dateError != null || amountError != null || parsedAmount == null) {
            formState.value = current.copy(
                employeeError = empError,
                dateError = dateError,
                amountError = amountError,
            )
            return
        }

        formState.value = current.copy(isSaving = true)
        viewModelScope.launch {
            val input = FuelTransactionInput(
                employeeId = current.selectedEmployeeId,
                transactionDate = trimmedDate,
                amount = parsedAmount,
                description = current.description,
            )
            val result = runCatching {
                if (current.editingTransactionId == null) {
                    fuelRepository.addTransaction(input)
                    "Transaksi BBM berhasil ditambahkan"
                } else {
                    fuelRepository.updateTransaction(current.editingTransactionId, input)
                    "Transaksi BBM diperbarui"
                }
            }
            result.onSuccess { msg ->
                formState.value = null
                feedbackMessage.value = msg
            }.onFailure { error ->
                formState.value = current.copy(
                    isSaving = false,
                    amountError = error.message ?: "Gagal menyimpan transaksi BBM",
                )
            }
        }
    }

    fun requestDelete(row: FuelTransactionWithEmployeeRow) {
        pendingDelete.value = row
    }

    fun cancelDelete() {
        pendingDelete.value = null
    }

    fun confirmDelete() {
        val target = pendingDelete.value ?: return
        pendingDelete.value = null
        viewModelScope.launch {
            runCatching {
                fuelRepository.deleteTransaction(target.id)
            }.onSuccess {
                feedbackMessage.value = "Transaksi BBM dihapus"
            }.onFailure { error ->
                feedbackMessage.value = error.message ?: "Gagal menghapus transaksi BBM"
            }
        }
    }

    fun openCustomRangeDialog() {
        customRangeError.value = null
        showCustomRangeDialog.value = true
    }

    fun closeCustomRangeDialog() {
        customRangeError.value = null
        showCustomRangeDialog.value = false
    }

    fun applyCustomRange(startRaw: String, endRaw: String) {
        val start = runCatching { LocalDate.parse(startRaw.trim()) }.getOrNull()
        val end = runCatching { LocalDate.parse(endRaw.trim()) }.getOrNull()
        if (start == null || end == null) {
            customRangeError.value = "Format tanggal harus YYYY-MM-DD"
            return
        }
        if (start > end) {
            customRangeError.value = "Tanggal mulai tidak boleh melebihi tanggal akhir"
            return
        }
        customRange.value = start to end
        periodType.value = RecapPeriodType.CUSTOM
        customRangeError.value = null
        showCustomRangeDialog.value = false
    }

    fun consumeFeedbackMessage() {
        feedbackMessage.value = null
    }

    private data class FilterControlsState(
        val periodType: RecapPeriodType,
        val dateRange: DateRange,
        val employees: List<EmployeeEntity>,
        val selectedEmployeeFilterId: String?,
    )

    private data class ModalState(
        val formState: FuelFormState?,
        val pendingDelete: FuelTransactionWithEmployeeRow?,
        val showCustomRangeDialog: Boolean,
        val customRangeError: String?,
        val feedbackMessage: String?,
    )

    class Factory(
        private val employeeRepository: EmployeeRepository,
        private val fuelRepository: FuelRepository,
        private val userPreferencesRepository: UserPreferencesRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(FuelViewModel::class.java)) {
                return FuelViewModel(
                    employeeRepository = employeeRepository,
                    fuelRepository = fuelRepository,
                    userPreferencesRepository = userPreferencesRepository,
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
