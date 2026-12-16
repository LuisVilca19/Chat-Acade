package com.example.aulavirtualr.data.mock

import com.example.aulavirtualr.data.model.Activity
import com.example.aulavirtualr.data.model.ActivityDetail
import com.example.aulavirtualr.data.buildAttendanceSummary
import com.example.aulavirtualr.data.model.ActivityGrade
import com.example.aulavirtualr.data.model.ActivityStatus
import com.example.aulavirtualr.data.model.ActivityType
import com.example.aulavirtualr.data.model.AttendanceRecord
import com.example.aulavirtualr.data.model.AttendanceStatus
import com.example.aulavirtualr.data.model.AttendanceSummary
import com.example.aulavirtualr.data.model.CalendarEvent
import com.example.aulavirtualr.data.model.Course
import com.example.aulavirtualr.data.model.Participant
import com.example.aulavirtualr.data.model.RepositoryFile
import com.example.aulavirtualr.data.model.SubmissionFeedback
import com.example.aulavirtualr.data.model.TaskActionResult
import com.example.aulavirtualr.data.model.TaskAttachments
import com.example.aulavirtualr.data.model.Week
import com.example.aulavirtualr.data.repository.AulaRepository
import kotlinx.coroutines.delay
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

class MockAulaRepository : AulaRepository {

    override suspend fun login(usuario: String, password: String): Result<Unit> {
        delay(450)
        return Result.success(Unit)
    }

    override suspend fun ensureProfile() = Unit

    override suspend fun logout() = Unit

    override suspend fun getCourses(): List<Course> {
        delay(250)
        return MockData.courses
    }

    override suspend fun getCourse(courseId: String): Course? {
        delay(150)
        return MockData.courses.firstOrNull { it.id == courseId }
    }

    override suspend fun getWeeks(courseId: String): List<Week> {
        delay(200)
        return MockData.weeksByCourse[courseId].orEmpty()
    }

    override suspend fun getCurrentWeek(courseId: String): Week? {
        delay(100)
        return if (courseId == MockData.IS621_ID) MockData.currentWeek else null
    }

    override suspend fun getActivities(courseId: String, weekId: Int): List<Activity> {
        delay(120)
        return MockData.activities.filter { it.weekId == weekId }
    }

    override suspend fun getAllActivities(): List<Activity> {
        delay(200)
        return MockData.activities
    }

    override suspend fun getAllActivitiesForCourse(courseId: String): List<Activity> {
        delay(200)
        return MockData.activities.filter { it.courseId == courseId }
    }

    override suspend fun getPendingActivities(): List<Activity> {
        delay(200)
        return MockData.activities
            .filter { it.type == ActivityType.TAREA && it.status != ActivityStatus.COMPLETO }
            .sortedBy { it.dueDate }
    }

    override suspend fun getRecentCourseActivities(): List<Activity> {
        delay(200)
        return MockData.activities.filter { it.weekId == MockData.currentWeek.id }
    }

    override fun shouldSyncAllStatuses(): Boolean = false

    override fun markAllStatusesSynced() = Unit

    override fun invalidateCache() = Unit

    override suspend fun getCalendarEvents(onCurrentMonth: (List<CalendarEvent>) -> Unit): List<CalendarEvent> {
        delay(200)
        val courses = MockData.courses.associateBy { it.id }
        return MockData.activities
            .filter {
                (it.type == ActivityType.TAREA || it.type == ActivityType.EXAMEN) &&
                    it.dueDate != null
            }
            .mapNotNull { activity ->
                val course = courses[activity.courseId] ?: return@mapNotNull null
                CalendarEvent(
                    activityId = activity.id,
                    courseId = activity.courseId,
                    courseCode = course.code,
                    courseName = course.name,
                    title = activity.title,
                    type = activity.type,
                    status = activity.status,
                    dueDate = activity.dueDate ?: return@mapNotNull null
                )
            }
            .sortedBy { it.dueDate }
    }

    override suspend fun getParticipants(courseId: String): List<Participant> {
        delay(250)
        return listOf(
            "Compañero Uno", "Compañero Dos", "Compañera Tres", "Compañero Cuatro",
            "Compañera Cinco", "Compañero Seis", "Compañera Siete", "Compañero Ocho",
            "Compañera Nueve", "Compañero Diez"
        ).mapIndexed { index, name ->
            Participant(
                id = index + 1,
                fullName = name,
                code = "20232040${(index + 1).toString().padStart(2, '0')}"
            )
        }
    }

    override suspend fun getGrades(courseId: String): List<ActivityGrade> {
        delay(250)
        return MockData.activities
            .filter { it.courseId == MockData.IS621_ID }
            .map { activity ->
                val week = MockData.weeks.firstOrNull { it.id == activity.weekId }
                ActivityGrade(
                    activityId = activity.id,
                    title = activity.title,
                    unit = if ((week?.number ?: 1) <= 8) 1 else 2,
                    week = week?.number ?: 0,
                    grade = when (activity.id) {
                        1001 -> "19.00"
                        1003 -> "19.00"
                        1006 -> "16.00"
                        else -> null
                    },
                    type = activity.type
                )
            }
            .sortedWith(compareBy({ it.unit }, { it.week }, { it.activityId }))
    }

    override suspend fun getAttendance(course: Course): AttendanceSummary {
        delay(250)
        val today = LocalDate.now()
        val records = listOf(
            AttendanceRecord(today.minusDays(16), AttendanceStatus.PRESENT),
            AttendanceRecord(today.minusDays(14), AttendanceStatus.PRESENT),
            AttendanceRecord(today.minusDays(12), AttendanceStatus.ABSENT),
            AttendanceRecord(today.minusDays(9), AttendanceStatus.PRESENT),
            AttendanceRecord(today.minusDays(7), AttendanceStatus.PRESENT),
            AttendanceRecord(today.minusDays(5), AttendanceStatus.ABSENT),
            AttendanceRecord(today.minusDays(3), AttendanceStatus.PRESENT),
            AttendanceRecord(today.minusDays(1), AttendanceStatus.PRESENT),
            AttendanceRecord(today, AttendanceStatus.PENDING),
            AttendanceRecord(today.plusDays(2), AttendanceStatus.FUTURE),
            AttendanceRecord(today.plusDays(4), AttendanceStatus.FUTURE),
            AttendanceRecord(today.minusDays(10), AttendanceStatus.HOLIDAY)
        )
        return buildAttendanceSummary(course.id, records)
    }

    override suspend fun getRepositoryFiles(force: Boolean): List<RepositoryFile> {
        delay(200)
        return emptyList()
    }

    override suspend fun uploadRepositoryFile(file: File, mediaType: String) {
        delay(300)
    }

    override suspend fun getTaskAttachments(activityId: Int): TaskAttachments {
        delay(200)
        return TaskAttachments(emptyList(), null)
    }

    override suspend fun respondActivity(
        activityId: Int,
        files: List<RepositoryFile>,
        groupId: Int
    ): TaskActionResult {
        delay(300)
        return TaskActionResult(false, "Las entregas no están disponibles en el modo demo.")
    }

    override suspend fun updateTaskClosure(
        activityId: Int,
        close: Boolean,
        groupId: Int
    ): TaskActionResult {
        delay(300)
        return TaskActionResult(false, "Las entregas no están disponibles en el modo demo.")
    }

    override suspend fun deleteTaskFile(attachmentId: Int): TaskActionResult {
        delay(200)
        return TaskActionResult(false, "Las entregas no están disponibles en el modo demo.")
    }

    override suspend fun downloadAttachment(address: String, destination: File): File {
        delay(200)
        throw IllegalStateException("La previsualización no está disponible en el modo demo.")
    }

    override fun cacheActivityStatus(
        activityId: Int,
        status: ActivityStatus,
        courseId: String?,
        title: String?,
        dueDate: LocalDateTime?
    ) = Unit

    override suspend fun getSubmissionFeedback(
        courseId: String,
        activityId: Int
    ): SubmissionFeedback? {
        delay(200)
        return when (activityId) {
            1001 -> SubmissionFeedback(
                grade = "19.00",
                comment = "Buen trabajo. Mantén el formato y la claridad de las ideas.",
                submittedAt = LocalDateTime.of(2026, 9, 29, 18, 0),
                files = emptyList()
            )
            1003 -> SubmissionFeedback(
                grade = "19.00",
                comment = "El análisis relaciona correctamente los conceptos del curso.",
                submittedAt = LocalDateTime.of(2026, 9, 30, 17, 30),
                files = emptyList()
            )
            1006 -> SubmissionFeedback(
                grade = "16.00",
                comment = "Se recomienda usar un diagrama Gantt para el cronograma y no es necesario poner conclusiones.",
                submittedAt = LocalDateTime.of(2026, 11, 12, 16, 58),
                files = emptyList()
            )
            else -> null
        }
    }

    override suspend fun resolveActivityId(
        courseId: String,
        title: String,
        dueDate: LocalDateTime
    ): Int? {
        delay(100)
        return MockData.activities.firstOrNull {
            it.courseId == courseId &&
                it.title.equals(title, ignoreCase = true) &&
                it.dueDate == dueDate
        }?.id
    }

    override suspend fun getActivityDetail(courseId: String, activityId: Int): ActivityDetail? {
        delay(150)
        return MockData.details[activityId]
    }
}
