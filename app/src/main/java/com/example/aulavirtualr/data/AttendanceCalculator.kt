package com.example.aulavirtualr.data

import com.example.aulavirtualr.data.model.AttendanceRecord
import com.example.aulavirtualr.data.model.AttendanceStatus
import com.example.aulavirtualr.data.model.AttendanceSummary
import kotlin.math.floor

fun buildAttendanceSummary(
    courseId: String,
    records: List<AttendanceRecord>
): AttendanceSummary {
    val present = records.count { it.status == AttendanceStatus.PRESENT }
    val absent = records.count { it.status == AttendanceStatus.ABSENT }
    val pending = records.count { it.status == AttendanceStatus.PENDING }
    val holidays = records.count { it.status == AttendanceStatus.HOLIDAY }
    val future = records.count { it.status == AttendanceStatus.FUTURE }

    val evaluated = present + absent
    val scheduled = present + absent + pending + future
    val percentage = if (scheduled > 0) absent * 100.0 / scheduled else 0.0
    val evaluatedPercentage = if (evaluated > 0) absent * 100.0 / evaluated else 0.0
    val limit = floor(scheduled * 0.20).toInt()
    val remaining = (limit - absent).coerceAtLeast(0)

    return AttendanceSummary(
        courseId = courseId,
        records = records.sortedBy { it.date },
        present = present,
        absent = absent,
        pending = pending,
        holidays = holidays,
        future = future,
        evaluated = evaluated,
        scheduled = scheduled,
        percentage = percentage,
        evaluatedPercentage = evaluatedPercentage,
        limit = limit,
        remaining = remaining
    )
}
