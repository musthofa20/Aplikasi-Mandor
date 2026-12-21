package com.mandor.app.ui.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mandor.app.core.util.MandorDateTime
import com.mandor.app.core.util.PhoneNumberFormatter
import com.mandor.app.data.local.entity.EmployeeEntity
import com.mandor.app.data.preferences.UserPreferencesRepository
import com.mandor.app.data.repository.CombinedReportSummary
import com.mandor.app.data.repository.CombinedWorkerReportRow
import com.mandor.app.data.repository.EmployeeRepository
import com.mandor.app.data.repository.ReportRepository
import com.mandor.app.domain.model.DateRange
import com.mandor.app.domain.model.PeriodRangeCalculator
import com.mandor.app.domain.model.RecapPeriodType
import com.mandor.app.domain.report.ReportShareType
import com.mandor.app.domain.report.ReportTextFormatter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

data class ShareDialogState(
    val shareType: ReportShareType = ReportShareType.TOTAL_COST_SUMMARY,
    val selectedWorkerId: String? = null,
    val targetWorkerPhone: String? = null,
    val targetWhatsAppNumber: String? = null,
    val previewText: String = "",
)

data class ReportsUiState(
    val periodType: RecapPeriodType = RecapPeriodType.WEEKLY,
    val dateRange: DateRange = DateRange(MandorDateTime.todayIso(), MandorDateTime.todayIso()),
    val employees: List<EmployeeEntity> = emptyList(),
    val selectedEmployeeFilterId: String? = null,
    val summary: CombinedReportSummary = CombinedReportSummary(
        startDate = MandorDateTime.todayIso(),
        endDate = MandorDateTime.todayIso(),
    ),
    val shareDialog: ShareDialogState? = null,
    val showCustomRangeDialog: Boolean = false,
    val customRangeError: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class ReportsViewModel(
    employeeRepository: EmployeeRepository,
    private val reportRepository: ReportRepository,
    userPreferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    private val initialToday = LocalDate.parse(MandorDateTime.todayIso())
    private val periodType = MutableStateFlow(RecapPeriodType.WEEKLY)
    private val anchorDate = MutableStateFlow(initialToday)
    private val customRange = MutableStateFlow(initialToday.minusDays(6) to initialToday)
    private val selectedEmployeeFilterId = MutableStateFlow<String?>(null)
    private val shareSelection = MutableStateFlow<Pair<ReportShareType, String?>?>(null)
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

    private val reportFlow = combine(dateRangeFlow, selectedEmployeeFilterId) { range, empId ->
        range to empId
    }.flatMapLatest { (range, empId) ->
        reportRepository.observeReport(
            startDate = range.startDate,
            endDate = range.endDate,
            employeeId = empId,
        )
    }

    private val filterControlsFlow = combine(
        periodType,
        dateRangeFlow,
        employeesFlow,
        selectedEmployeeFilterId,
    ) { type, range, employees, filterId ->
        FilterControlsState(type, range, employees, filterId)
    }

    private val overlayFlow = combine(
        shareSelection,
        showCustomRangeDialog,
        customRangeError,
    ) { share, showRange, rangeErr ->
        Triple(share, showRange, rangeErr)
    }

    val uiState: StateFlow<ReportsUiState> = combine(
        filterControlsFlow,
        reportFlow,
        overlayFlow,
    ) { controls, summary, overlay ->
        val shareDialogState = overlay.first?.let { (type, explicitWorkerId) ->
            val resolvedWorkerId = explicitWorkerId ?: summary.rows.firstOrNull()?.employeeId
            val targetWorker = summary.rows.firstOrNull { it.employeeId == resolvedWorkerId }
            ShareDialogState(
                shareType = type,
                selectedWorkerId = targetWorker?.employeeId,
                targetWorkerPhone = targetWorker?.employeePhone,
                targetWhatsAppNumber = PhoneNumberFormatter.toWhatsAppNumber(targetWorker?.employeePhone),
                previewText = ReportTextFormatter.formatReport(
                    type = type,
                    summary = summary,
                    targetWorker = targetWorker,
                ),
            )
        }

        ReportsUiState(
            periodType = controls.periodType,
            dateRange = controls.dateRange,
            employees = controls.employees,
            selectedEmployeeFilterId = controls.selectedEmployeeFilterId,
            summary = summary,
            shareDialog = shareDialogState,
            showCustomRangeDialog = overlay.second,
            customRangeError = overlay.third,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReportsUiState(),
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

    fun openShareDialog(
        initialType: ReportShareType = ReportShareType.TOTAL_COST_SUMMARY,
        workerRow: CombinedWorkerReportRow? = null,
    ) {
        val chosenWorkerId = workerRow?.employeeId ?: selectedEmployeeFilterId.value
        shareSelection.value = initialType to chosenWorkerId
    }

    fun selectShareType(type: ReportShareType) {
        val currentWorkerId = shareSelection.value?.second
        shareSelection.value = type to currentWorkerId
    }

    fun selectShareWorker(workerId: String) {
        val currentType = shareSelection.value?.first ?: ReportShareType.SALARY_SINGLE
        shareSelection.value = currentType to workerId
    }

    fun closeShareDialog() {
        shareSelection.value = null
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

    class Factory(
        private val employeeRepository: EmployeeRepository,
        private val reportRepository: ReportRepository,
        private val userPreferencesRepository: UserPreferencesRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(ReportsViewModel::class.java)) {
                return ReportsViewModel(
                    employeeRepository = employeeRepository,
                    reportRepository = reportRepository,
                    userPreferencesRepository = userPreferencesRepository,
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
