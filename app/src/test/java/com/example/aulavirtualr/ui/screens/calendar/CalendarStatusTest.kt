package com.example.aulavirtualr.ui.screens.calendar

import com.example.aulavirtualr.data.model.ActivityStatus
import com.example.aulavirtualr.data.model.ActivityType
import com.example.aulavirtualr.data.model.CalendarEvent
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class CalendarStatusTest {
    private val now = LocalDateTime.of(2026, 12, 15, 12, 0)
    private val task = CalendarEvent(1, "a", "A", "Curso", "Informe",
        ActivityType.TAREA, ActivityStatus.NO_ENTREGADO, now.plusHours(1))

    @Test fun submittedRemainsGreenAfterDeadline() {
        val submitted = task.copy(status = ActivityStatus.COMPLETO)
        assertEquals(CalendarStatus.SUBMITTED, calendarStatus(submitted, now.plusDays(1)))
    }

    @Test fun explicitExpiryTakesPrecedenceOverDate() {
        assertEquals(CalendarStatus.OVERDUE, calendarStatus(task.copy(status = ActivityStatus.VENCIDO), now))
    }

    @Test fun deadlineAndPendingExam() {
        assertEquals(CalendarStatus.PENDING, calendarStatus(task, now))
        assertEquals(CalendarStatus.OVERDUE, calendarStatus(task, task.dueDate))
        assertEquals(CalendarStatus.EXAM, calendarStatus(task.copy(type = ActivityType.EXAMEN), now))
    }
}
