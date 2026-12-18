package com.mandor.app.data.local.converter

import androidx.room.TypeConverter
import com.mandor.app.domain.model.AttendanceStatus

class MandorTypeConverters {
    @TypeConverter
    fun fromAttendanceStatus(status: AttendanceStatus): String = status.code

    @TypeConverter
    fun toAttendanceStatus(code: String): AttendanceStatus = AttendanceStatus.fromCode(code)
}
