package com.mandor.app.core.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object MandorDateTime {
    val JAKARTA_ZONE: ZoneId = ZoneId.of("Asia/Jakarta")
    private val ID_LOCALE: Locale = Locale("id", "ID")
    private val DISPLAY_DATE_FORMAT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd MMMM yyyy", ID_LOCALE)

    fun todayIso(now: Instant = Instant.now()): String =
        now.atZone(JAKARTA_ZONE).toLocalDate().toString()

    fun formatDisplayDate(isoDate: String): String =
        LocalDate.parse(isoDate).format(DISPLAY_DATE_FORMAT)

    fun nowEpochMillis(): Long = System.currentTimeMillis()
}

object CurrencyFormatter {
    private val symbols = DecimalFormatSymbols(Locale("id", "ID")).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }

    private val integerFormatter = DecimalFormat("#,##0", symbols)

    fun formatRupiah(amount: Long): String {
        val prefix = if (amount < 0) "-Rp" else "Rp"
        val absolute = kotlin.math.abs(amount)
        return "$prefix${integerFormatter.format(absolute)}"
    }
}
