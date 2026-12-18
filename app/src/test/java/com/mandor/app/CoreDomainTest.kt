package com.mandor.app

import com.mandor.app.core.util.CurrencyFormatter
import com.mandor.app.core.util.MandorDateTime
import com.mandor.app.domain.model.AttendanceStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class CoreDomainTest {

    @Test
    fun `only PRESENT status is paid per BR-003`() {
        assertTrue(AttendanceStatus.PRESENT.isPaid)
        assertFalse(AttendanceStatus.SICK.isPaid)
        assertFalse(AttendanceStatus.PERMIT.isPaid)
        assertFalse(AttendanceStatus.ABSENT.isPaid)
        assertFalse(AttendanceStatus.HOLIDAY.isPaid)
    }

    @Test
    fun `currency formatter formats integer IDR without decimals`() {
        assertEquals("Rp0", CurrencyFormatter.formatRupiah(0))
        assertEquals("Rp120.000", CurrencyFormatter.formatRupiah(120_000))
        assertEquals("Rp1.625.000", CurrencyFormatter.formatRupiah(1_625_000))
    }

    @Test
    fun `todayIso uses Asia Jakarta local calendar date`() {
        // 2026-12-17T18:00:00Z is 2026-12-18T01:00:00+07:00 in Asia/Jakarta
        val instant = Instant.parse("2026-12-17T18:00:00Z")
        assertEquals("2026-12-18", MandorDateTime.todayIso(instant))
    }
}
