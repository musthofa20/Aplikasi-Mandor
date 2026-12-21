package com.mandor.app.core.util

object PhoneNumberFormatter {
    fun toWhatsAppNumber(rawPhone: String?): String? {
        val raw = rawPhone?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val cleaned = buildString {
            raw.forEach { ch ->
                if (ch.isDigit()) append(ch)
            }
        }
        if (cleaned.length < 9 || cleaned.length > 15) return null

        val international = when {
            cleaned.startsWith("62") -> cleaned
            cleaned.startsWith("0") -> "62" + cleaned.drop(1)
            cleaned.startsWith("8") -> "62$cleaned"
            else -> cleaned
        }
        return international.takeIf { it.length in 10..15 }
    }
}
