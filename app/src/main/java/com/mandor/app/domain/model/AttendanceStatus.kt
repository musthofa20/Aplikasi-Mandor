package com.mandor.app.domain.model

enum class AttendanceStatus(
    val code: String,
    val labelId: String,
    val isPaid: Boolean,
) {
    PRESENT(code = "PRESENT", labelId = "HADIR", isPaid = true),
    SICK(code = "SICK", labelId = "SAKIT", isPaid = false),
    PERMIT(code = "PERMIT", labelId = "IZIN", isPaid = false),
    ABSENT(code = "ABSENT", labelId = "ALPHA", isPaid = false),
    HOLIDAY(code = "HOLIDAY", labelId = "LIBUR", isPaid = false);

    companion object {
        fun fromCode(code: String): AttendanceStatus =
            entries.firstOrNull { it.code == code }
                ?: throw IllegalArgumentException("Unknown AttendanceStatus code: $code")
    }
}
