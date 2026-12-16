@file:kotlinx.serialization.UseSerializers(DateCodec::class, DateTimeCodec::class)

package com.example.aulavirtualr.data.model

import java.time.LocalDate
import java.time.LocalDateTime

@kotlinx.serialization.Serializable
data class Course(
    val id: String,
    val code: String,
    val name: String,
    val teacher: String,
    val section: String,
    val period: String,
    val participants: Int,
    val credits: Int,
    val hoursTheory: Int,
    val hoursPractice: Int,
    val color: Long,
    val curricCursoId: Int? = null,
    val rawCode: String = ""
)

@kotlinx.serialization.Serializable
data class Week(
    val id: Int,
    val number: Int,
    val unit: String,
    val unitTitle: String,
    val topic: String,
    val outcome: String,
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null
)

enum class ActivityType(val label: String) {
    TAREA("Tarea"),
    MATERIAL("Material"),
    FORO("Foro"),
    EXAMEN("Examen"),
    OTRO("Actividad")
}

enum class ActivityStatus(val label: String) {
    COMPLETO("Completo"),
    NO_ENTREGADO("No entregado"),
    VENCIDO("Vencido"),
    PENDIENTE("Pendiente")
}

@kotlinx.serialization.Serializable
data class Activity(
    val id: Int,
    val weekId: Int,
    val courseId: String,
    val title: String,
    val type: ActivityType,
    val status: ActivityStatus,
    val dueDate: LocalDateTime?,
    val publishedAt: LocalDateTime?,
    val hasResources: Boolean = false
)

@kotlinx.serialization.Serializable
data class Resource(
    val id: Int,
    val activityId: Int,
    val name: String,
    val type: String,
    val sizeKb: Double,
    val address: String
)

@kotlinx.serialization.Serializable
data class ActivityDetail(
    val activity: Activity,
    val descriptionHtml: String,
    val resources: List<Resource>,
    val groupId: Int? = null
)

@kotlinx.serialization.Serializable
data class CalendarEvent(
    val activityId: Int,
    val courseId: String,
    val courseCode: String,
    val courseName: String,
    val title: String,
    val type: ActivityType,
    val status: ActivityStatus,
    val dueDate: LocalDateTime,
    val descriptionHtml: String = ""
)

data class Participant(
    val id: Int,
    val fullName: String,
    val code: String,
    val paternalSurname: String = ""
)

data class ActivityGrade(
    val activityId: Int,
    val title: String,
    val unit: Int,
    val week: Int,
    val grade: String?,
    val type: ActivityType
)

data class SubmissionFile(
    val name: String,
    val sizeKb: Double,
    val url: String?
)

data class SubmissionFeedback(
    val grade: String?,
    val comment: String?,
    val submittedAt: LocalDateTime?,
    val files: List<SubmissionFile>
)

data class RepositoryFile(
    val id: Int,
    val name: String,
    val type: String,
    val sizeKb: Double,
    val address: String,
    val uploadedAt: LocalDateTime?,
    val personId: Int?,
    val active: Boolean,
    val programId: Int?,
    val location: String?,
    val category: Int?
)

data class TaskAttachment(
    val activityId: Int,
    val responseId: Int?,
    val closureState: Int?,
    val attachmentId: Int,
    val fileId: String?,
    val name: String,
    val address: String,
    val grade: String?,
    val comment: String?,
    val evaluatedAt: LocalDateTime?,
    val filesCount: Int?
)

data class TaskAttachments(
    val attachments: List<TaskAttachment>,
    val closureState: Int?
) {
    val isClosed: Boolean
        get() = closureState == 1
}

data class TaskActionResult(
    val success: Boolean,
    val message: String?
)

enum class AttendanceStatus(val label: String) {
    PRESENT("Asistió"),
    ABSENT("Falta"),
    PENDING("Pendiente"),
    HOLIDAY("Feriado / no dictado"),
    FUTURE("Clase futura"),
    UNKNOWN("Desconocido")
}

data class AttendanceRecord(
    val date: LocalDate,
    val status: AttendanceStatus
)

data class AttendanceSummary(
    val courseId: String,
    val records: List<AttendanceRecord>,
    val present: Int,
    val absent: Int,
    val pending: Int,
    val holidays: Int,
    val future: Int,
    val evaluated: Int,
    val scheduled: Int,
    val percentage: Double,
    val evaluatedPercentage: Double,
    val limit: Int,
    val remaining: Int
)
