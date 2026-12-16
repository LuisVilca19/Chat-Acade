package com.example.aulavirtualr.data.repository

import com.example.aulavirtualr.data.model.Activity
import com.example.aulavirtualr.data.model.ActivityDetail
import com.example.aulavirtualr.data.model.ActivityGrade
import com.example.aulavirtualr.data.model.ActivityStatus
import com.example.aulavirtualr.data.model.AttendanceSummary
import com.example.aulavirtualr.data.model.CalendarEvent
import com.example.aulavirtualr.data.model.Course
import com.example.aulavirtualr.data.model.Participant
import com.example.aulavirtualr.data.model.RepositoryFile
import com.example.aulavirtualr.data.model.SubmissionFeedback
import com.example.aulavirtualr.data.model.TaskActionResult
import com.example.aulavirtualr.data.model.TaskAttachments
import com.example.aulavirtualr.data.model.Week
import java.io.File
import java.time.LocalDateTime

interface AulaRepository {
    suspend fun login(usuario: String, password: String): Result<Unit>
    suspend fun ensureProfile()
    suspend fun logout()
    suspend fun getCourses(): List<Course>
    suspend fun getCourse(courseId: String): Course?
    suspend fun getWeeks(courseId: String): List<Week>
    suspend fun getCurrentWeek(courseId: String): Week?
    suspend fun getActivities(courseId: String, weekId: Int): List<Activity>
    suspend fun getAllActivities(): List<Activity>
    suspend fun getAllActivitiesForCourse(courseId: String): List<Activity>
    suspend fun getPendingActivities(): List<Activity>
    suspend fun getRecentCourseActivities(): List<Activity>
    suspend fun getCalendarEvents(onCurrentMonth: (List<CalendarEvent>) -> Unit = {}): List<CalendarEvent>
    fun shouldSyncAllStatuses(): Boolean
    fun markAllStatusesSynced()
    fun invalidateCache()
    suspend fun getParticipants(courseId: String): List<Participant>
    suspend fun getGrades(courseId: String): List<ActivityGrade>
    suspend fun getAttendance(course: Course): AttendanceSummary
    suspend fun getSubmissionFeedback(courseId: String, activityId: Int): SubmissionFeedback?
    suspend fun getRepositoryFiles(force: Boolean = false): List<RepositoryFile>
    suspend fun uploadRepositoryFile(file: File, mediaType: String)
    suspend fun getTaskAttachments(activityId: Int): TaskAttachments
    suspend fun respondActivity(
        activityId: Int,
        files: List<RepositoryFile>,
        groupId: Int
    ): TaskActionResult
    suspend fun updateTaskClosure(
        activityId: Int,
        close: Boolean,
        groupId: Int
    ): TaskActionResult
    suspend fun deleteTaskFile(attachmentId: Int): TaskActionResult
    suspend fun downloadAttachment(address: String, destination: File): File
    fun cacheActivityStatus(
        activityId: Int,
        status: ActivityStatus,
        courseId: String? = null,
        title: String? = null,
        dueDate: LocalDateTime? = null
    )
    suspend fun resolveActivityId(
        courseId: String,
        title: String,
        dueDate: LocalDateTime
    ): Int?
    suspend fun getActivityDetail(courseId: String, activityId: Int): ActivityDetail?
}
