package com.mandor.app.domain.report

import com.mandor.app.core.util.CurrencyFormatter
import com.mandor.app.data.repository.CombinedReportSummary
import com.mandor.app.data.repository.CombinedWorkerReportRow
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class ReportShareType(
    val labelId: String,
    val requiresSingleWorker: Boolean,
) {
    SALARY_SINGLE("Rekap Gaji Satu Pekerja", requiresSingleWorker = true),
    SALARY_ALL("Rekap Gaji Seluruh Pekerja", requiresSingleWorker = false),
    ATTENDANCE_SINGLE("Absensi Satu Pekerja", requiresSingleWorker = true),
    ATTENDANCE_ALL("Absensi Seluruh Pekerja", requiresSingleWorker = false),
    FUEL_RECAP("Rekap BBM", requiresSingleWorker = false),
    TOTAL_COST_SUMMARY("Ringkasan Total Biaya", requiresSingleWorker = false),
}

object ReportTextFormatter {
    private val ID_LOCALE = Locale("id", "ID")
    private val DAY_FORMAT = DateTimeFormatter.ofPattern("dd", ID_LOCALE)
    private val FULL_DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMMM yyyy", ID_LOCALE)

    fun formatPeriodLabel(startDate: String, endDate: String): String {
        val start = LocalDate.parse(startDate)
        val end = LocalDate.parse(endDate)
        return when {
            start == end -> start.format(FULL_DATE_FORMAT)
            start.year == end.year && start.month == end.month ->
                "${start.format(DAY_FORMAT)}–${end.format(FULL_DATE_FORMAT)}"
            else ->
                "${start.format(FULL_DATE_FORMAT)} – ${end.format(FULL_DATE_FORMAT)}"
        }
    }

    fun formatReport(
        type: ReportShareType,
        summary: CombinedReportSummary,
        targetWorker: CombinedWorkerReportRow? = null,
    ): String {
        val periodLabel = formatPeriodLabel(summary.startDate, summary.endDate)
        return when (type) {
            ReportShareType.SALARY_SINGLE -> {
                val worker = targetWorker ?: summary.rows.firstOrNull()
                formatSalarySingle(periodLabel, worker)
            }
            ReportShareType.SALARY_ALL -> formatSalaryAll(periodLabel, summary)
            ReportShareType.ATTENDANCE_SINGLE -> {
                val worker = targetWorker ?: summary.rows.firstOrNull()
                formatAttendanceSingle(periodLabel, worker)
            }
            ReportShareType.ATTENDANCE_ALL -> formatAttendanceAll(periodLabel, summary)
            ReportShareType.FUEL_RECAP -> formatFuelRecap(periodLabel, summary)
            ReportShareType.TOTAL_COST_SUMMARY -> formatTotalCostSummary(periodLabel, summary)
        }
    }

    private fun formatSalarySingle(
        periodLabel: String,
        worker: CombinedWorkerReportRow?,
    ): String {
        if (worker == null) {
            return "REKAP GAJI PEKERJA\nPeriode: $periodLabel\n\nBelum ada data pekerja pada periode ini."
        }
        return buildString {
            appendLine("REKAP GAJI PEKERJA")
            appendLine("Periode: $periodLabel")
            appendLine()
            appendLine("Nama: ${worker.employeeName} (${worker.employeeCode})")
            appendLine("Hari Hadir: ${worker.presentDays} hari")
            appendLine("Total Gaji: ${CurrencyFormatter.formatRupiah(worker.totalSalary)}")
            appendLine("Total BBM: ${CurrencyFormatter.formatRupiah(worker.totalFuel)}")
            appendLine()
            append("Total Biaya: ${CurrencyFormatter.formatRupiah(worker.totalCost)}")
        }
    }

    private fun formatSalaryAll(
        periodLabel: String,
        summary: CombinedReportSummary,
    ): String = buildString {
        appendLine("REKAP GAJI SELURUH PEKERJA")
        appendLine("Periode: $periodLabel")
        appendLine()
        if (summary.rows.isEmpty()) {
            append("Belum ada data pada periode ini.")
            return@buildString
        }
        summary.rows.forEachIndexed { index, row ->
            appendLine("${index + 1}. ${row.employeeName} (${row.employeeCode})")
            appendLine("   Hadir: ${row.presentDays} hari | Gaji: ${CurrencyFormatter.formatRupiah(row.totalSalary)} | BBM: ${CurrencyFormatter.formatRupiah(row.totalFuel)}")
            appendLine("   Total Biaya: ${CurrencyFormatter.formatRupiah(row.totalCost)}")
        }
        appendLine()
        appendLine("Total Gaji: ${CurrencyFormatter.formatRupiah(summary.totalSalary)}")
        appendLine("Total BBM: ${CurrencyFormatter.formatRupiah(summary.totalFuel)}")
        append("Total Biaya: ${CurrencyFormatter.formatRupiah(summary.totalCost)}")
    }

    private fun formatAttendanceSingle(
        periodLabel: String,
        worker: CombinedWorkerReportRow?,
    ): String {
        if (worker == null) {
            return "LAPORAN ABSENSI PEKERJA\nPeriode: $periodLabel\n\nBelum ada data absensi pada periode ini."
        }
        return buildString {
            appendLine("LAPORAN ABSENSI PEKERJA")
            appendLine("Periode: $periodLabel")
            appendLine()
            appendLine("Nama: ${worker.employeeName} (${worker.employeeCode})")
            appendLine("HADIR: ${worker.presentDays} hari")
            appendLine("SAKIT: ${worker.sickDays} hari")
            appendLine("IZIN: ${worker.permitDays} hari")
            appendLine("ALPHA: ${worker.absentDays} hari")
            append("LIBUR: ${worker.holidayDays} hari")
        }
    }

    private fun formatAttendanceAll(
        periodLabel: String,
        summary: CombinedReportSummary,
    ): String = buildString {
        appendLine("LAPORAN ABSENSI SELURUH PEKERJA")
        appendLine("Periode: $periodLabel")
        appendLine()
        if (summary.rows.isEmpty()) {
            append("Belum ada data absensi pada periode ini.")
            return@buildString
        }
        summary.rows.forEachIndexed { index, row ->
            appendLine(
                "${index + 1}. ${row.employeeName} (${row.employeeCode}): H=${row.presentDays}, S=${row.sickDays}, I=${row.permitDays}, A=${row.absentDays}, L=${row.holidayDays}",
            )
        }
        appendLine()
        append("Total Hari Hadir: ${summary.totalPresentDays} hari")
    }

    private fun formatFuelRecap(
        periodLabel: String,
        summary: CombinedReportSummary,
    ): String = buildString {
        appendLine("REKAP TUNJANGAN BBM")
        appendLine("Periode: $periodLabel")
        appendLine()
        val fuelRows = summary.rows.filter { it.totalFuel > 0L || it.fuelTransactionCount > 0 }
        if (fuelRows.isEmpty()) {
            append("Belum ada transaksi BBM pada periode ini.")
            return@buildString
        }
        fuelRows.forEachIndexed { index, row ->
            appendLine("${index + 1}. ${row.employeeName} (${row.employeeCode}): ${CurrencyFormatter.formatRupiah(row.totalFuel)} (${row.fuelTransactionCount}x)")
        }
        appendLine()
        append("Total BBM: ${CurrencyFormatter.formatRupiah(summary.totalFuel)}")
    }

    private fun formatTotalCostSummary(
        periodLabel: String,
        summary: CombinedReportSummary,
    ): String = buildString {
        appendLine("RINGKASAN TOTAL BIAYA TENAGA KERJA")
        appendLine("Periode: $periodLabel")
        appendLine()
        appendLine("Jumlah Pekerja: ${summary.rows.size} orang")
        appendLine("Total Hari Hadir: ${summary.totalPresentDays} hari")
        appendLine("Total Gaji: ${CurrencyFormatter.formatRupiah(summary.totalSalary)}")
        appendLine("Total BBM: ${CurrencyFormatter.formatRupiah(summary.totalFuel)}")
        appendLine()
        append("Total Biaya: ${CurrencyFormatter.formatRupiah(summary.totalCost)}")
    }
}
