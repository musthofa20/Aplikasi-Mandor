package com.mandor.app

import com.mandor.app.core.util.CurrencyFormatter
import com.mandor.app.core.util.MandorDateTime
import com.mandor.app.core.util.PhoneNumberFormatter
import com.mandor.app.domain.model.AttendanceStatus
import com.mandor.app.notification.AttendanceReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test
    fun `phone formatter normalizes Indonesian numbers for WhatsApp`() {
        assertEquals("6281234567890", PhoneNumberFormatter.toWhatsAppNumber("0812-3456-7890"))
        assertEquals("6281234567890", PhoneNumberFormatter.toWhatsAppNumber("+62 812 3456 7890"))
        assertEquals("6281234567890", PhoneNumberFormatter.toWhatsAppNumber("6281234567890"))
        assertEquals("628123456789", PhoneNumberFormatter.toWhatsAppNumber("8123456789"))
        assertNull(PhoneNumberFormatter.toWhatsAppNumber(null))
        assertNull(PhoneNumberFormatter.toWhatsAppNumber("  "))
        assertNull(PhoneNumberFormatter.toWhatsAppNumber("12345"))
    }

    @Test
    fun `reminder scheduler picks same day when time is in future or next day when passed`() {
        // 2026-12-21T03:00:00Z == 2026-12-21T10:00:00+07:00 (Asia/Jakarta)
        val morningNow = Instant.parse("2026-12-21T03:00:00Z")
        val sameDayTrigger = AttendanceReminderScheduler.computeNextTriggerMillis(17, 0, morningNow)
        assertEquals(
            Instant.parse("2026-12-21T10:00:00Z").toEpochMilli(),
            sameDayTrigger,
        )

        val nextDayTrigger = AttendanceReminderScheduler.computeNextTriggerMillis(9, 30, morningNow)
        assertEquals(
            Instant.parse("2026-12-22T02:30:00Z").toEpochMilli(),
            nextDayTrigger,
        )
    }
}
