package com.mandor.app.ui.recap

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mandor.app.core.util.MandorDateTime
import com.mandor.app.data.local.dao.FuelTransactionWithEmployeeRow
import com.mandor.app.data.local.entity.AttendanceEntity
import com.mandor.app.data.local.entity.EmployeeEntity
import com.mandor.app.data.preferences.UserPreferencesRepository
import com.mandor.app.data.repository.EmployeeRepository
import com.mandor.app.data.repository.SalaryRecapRepository
import com.mandor.app.data.repository.SalaryRecapSummary
import com.mandor.app.data.repository.SalaryRecapWorkerRow
import com.mandor.app.domain.model.DateRange
import com.mandor.app.domain.model.PeriodRangeCalculator
import com.mandor.app.domain.model.RecapPeriodType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class SalaryRecapUiState(
    val periodType: RecapPeriodType = RecapPeriodType.WEEKLY,
    val dateRange: DateRange = DateRange(MandorDateTime.todayIso(), MandorDateTime.todayIso()),
    val employees: List<EmployeeEntity> = emptyList(),
    val selectedEmployeeFilterId: String? = null,
    val summary: SalaryRecapSummary = SalaryRecapSummary(
        startDate = MandorDateTime.todayIso(),
        endDate = MandorDateTime.todayIso(),
    ),
    val detailWorker: SalaryRecapWorkerRow? = null,
    val detailAttendances: List<AttendanceEntity> = emptyList(),
    val detailFuelTransactions: List<FuelTransactionWithEmployeeRow> = emptyList(),
    val showCustomRangeDialog: Boolean = false,
    val customRangeError: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class SalaryRecapViewModel(
    employeeRepository: EmployeeRepository,
    private val salaryRecapRepository: SalaryRecapRepository,
    userPreferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    private val initialToday = LocalDate.parse(MandorDateTime.todayIso())
    private val periodType = MutableStateFlow(RecapPeriodType.WEEKLY)
    private val anchorDate = MutableStateFlow(initialToday)
    private val customRange = MutableStateFlow(initialToday.minusDays(6) to initialToday)
    private val selectedEmployeeFilterId = MutableStateFlow<String?>(null)
    private val detailWorker = MutableStateFlow<SalaryRecapWorkerRow?>(null)
    private val showCustomRangeDialog = MutableStateFlow(false)
    private val customRangeError = MutableStateFlow<String?>(null)

    private val employeesFlow = employeeRepository.searchEmployees(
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

    private val recapSummaryFlow = combine(dateRangeFlow, selectedEmployeeFilterId) { range, empId ->
        range to empId
    }.flatMapLatest { (range, empId) ->
        salaryRecapRepository.observeRecap(
            startDate = range.startDate,
            endDate = range.endDate,
            employeeId = empId,
        )
    }

    private val detailAttendancesFlow = combine(detailWorker, dateRangeFlow) { worker, range ->
        worker to range
    }.flatMapLatest { (worker, range) ->
        if (worker == null) {
            flowOf(emptyList())
        } else {
            salaryRecapRepository.observeWorkerBreakdown(
                employeeId = worker.employeeId,
                startDate = range.startDate,
                endDate = range.endDate,
            )
        }
    }

    private val detailFuelsFlow = combine(detailWorker, dateRangeFlow) { worker, range ->
        worker to range
    }.flatMapLatest { (worker, range) ->
        if (worker == null) {
            flowOf(emptyList())
        } else {
            salaryRecapRepository.observeWorkerFuelBreakdown(
                employeeId = worker.employeeId,
                startDate = range.startDate,
                endDate = range.endDate,
            )
        }
    }

    private val filterControlsFlow = combine(
        periodType,
        dateRangeFlow,
        employeesFlow,
        selectedEmployeeFilterId,
    ) { type, range, employees, filterId ->
        FilterControlsState(type, range, employees, filterId)
    }

    private val detailOverlayFlow = combine(
        detailWorker,
        detailAttendancesFlow,
        detailFuelsFlow,
        showCustomRangeDialog,
        customRangeError,
    ) { worker, details, fuels, showDialog, rangeError ->
        DetailOverlayState(worker, details, fuels, showDialog, rangeError)
    }

    val uiState: StateFlow<SalaryRecapUiState> = combine(
        filterControlsFlow,
        recapSummaryFlow,
        detailOverlayFlow,
    ) { controls, summary, overlay ->
        SalaryRecapUiState(
            periodType = controls.periodType,
            dateRange = controls.dateRange,
            employees = controls.employees,
            selectedEmployeeFilterId = controls.selectedEmployeeFilterId,
            summary = summary,
            detailWorker = overlay.detailWorker,
            detailAttendances = overlay.detailAttendances,
            detailFuelTransactions = overlay.detailFuelTransactions,
            showCustomRangeDialog = overlay.showCustomRangeDialog,
            customRangeError = overlay.customRangeError,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SalaryRecapUiState(),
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

    fun openWorkerDetail(row: SalaryRecapWorkerRow) {
        detailWorker.value = row
    }

    fun closeWorkerDetail() {
        detailWorker.value = null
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

    private data class FilterControlsState(
        val periodType: RecapPeriodType,
        val dateRange: DateRange,
        val employees: List<EmployeeEntity>,
        val selectedEmployeeFilterId: String?,
    )

    private data class DetailOverlayState(
        val detailWorker: SalaryRecapWorkerRow?,
        val detailAttendances: List<AttendanceEntity>,
        val detailFuelTransactions: List<FuelTransactionWithEmployeeRow>,
        val showCustomRangeDialog: Boolean,
        val customRangeError: String?,
    )

    class Factory(
        private val employeeRepository: EmployeeRepository,
        private val salaryRecapRepository: SalaryRecapRepository,
        private val userPreferencesRepository: UserPreferencesRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(SalaryRecapViewModel::class.java)) {
                return SalaryRecapViewModel(
                    employeeRepository = employeeRepository,
                    salaryRecapRepository = salaryRecapRepository,
                    userPreferencesRepository = userPreferencesRepository,
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
