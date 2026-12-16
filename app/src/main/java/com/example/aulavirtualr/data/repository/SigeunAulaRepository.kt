package com.example.aulavirtualr.data.repository

import com.example.aulavirtualr.data.*
import kotlinx.coroutines.withContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import com.example.aulavirtualr.data.local.TokenStore
import com.example.aulavirtualr.data.model.Activity
import com.example.aulavirtualr.data.model.ActivityDetail
import com.example.aulavirtualr.data.model.ActivityGrade
import com.example.aulavirtualr.data.model.ActivityStatus
import com.example.aulavirtualr.data.model.ActivityType
import com.example.aulavirtualr.data.model.AttendanceSummary
import com.example.aulavirtualr.data.model.CalendarEvent
import com.example.aulavirtualr.data.model.Course
import com.example.aulavirtualr.data.model.Participant
import com.example.aulavirtualr.data.model.RepositoryFile
import com.example.aulavirtualr.data.model.SubmissionFeedback
import com.example.aulavirtualr.data.model.TaskActionResult
import com.example.aulavirtualr.data.model.TaskAttachments
import com.example.aulavirtualr.data.model.Week
import com.example.aulavirtualr.data.remote.sigeun.SessionExpiredException
import com.example.aulavirtualr.data.remote.sigeun.SigeunApi
import com.example.aulavirtualr.data.remote.sigeun.SigeunApiException
import com.example.aulavirtualr.data.remote.sigeun.TwoFactorRequiredException
import com.example.aulavirtualr.data.remote.sigeun.cleanCode
import com.example.aulavirtualr.data.remote.sigeun.cleanText
import com.example.aulavirtualr.data.remote.sigeun.mapActivityStatus
import com.example.aulavirtualr.data.remote.sigeun.mapActivityType
import com.example.aulavirtualr.data.remote.sigeun.mapActivityTypeName
import com.example.aulavirtualr.data.remote.sigeun.parseAttendance
import com.example.aulavirtualr.data.remote.sigeun.parseGrades
import com.example.aulavirtualr.data.remote.sigeun.parseParticipants
import com.example.aulavirtualr.data.remote.sigeun.parseSigeunDateTime
import com.example.aulavirtualr.data.remote.sigeun.parseSubmission
import com.example.aulavirtualr.data.remote.sigeun.persIdInt
import com.example.aulavirtualr.data.remote.sigeun.toDomain
import com.example.aulavirtualr.data.remote.sigeun.toDto
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.util.concurrent.ConcurrentHashMap

private const val FULL_STATUS_SYNC_TTL_MS = 24L * 60 * 60 * 1000
private const val REPOSITORY_FILES_TTL_MS = 10L * 60 * 1000

class SigeunAulaRepository(
    private val api: SigeunApi,
    private val tokenStore: TokenStore,
    val cache: AcademicCache?
) : AulaRepository {

    private var coursesCache: List<Course>? = null
    private var repositoryFilesCache: List<RepositoryFile>? = null
    private var repositoryFilesCachedAt = 0L
    private val activitiesCache = ConcurrentHashMap<Pair<String, Int>, List<Activity>>()
    private val participantsCache = mutableMapOf<String, List<Participant>>()
    private val gradesCache = mutableMapOf<String, List<ActivityGrade>>()
    private val attendanceCache = mutableMapOf<String, AttendanceSummary>()
    private val feedbackCache = mutableMapOf<Int, SubmissionFeedback>()
    private val statusCache = ConcurrentHashMap<Int, ActivityStatus>()

    override suspend fun login(usuario: String, password: String): Result<Unit> = runCatching {
        val twoFactor = runCatching { api.checkTwoFactor(usuario, password) }.getOrNull()
        if (twoFactor?.data?.mod2FA == 1) {
            throw TwoFactorRequiredException()
        }

        val login = api.login(usuario, password)
        if (login.accessToken.isBlank()) {
            throw SigeunApiException(401, "Credenciales inválidas")
        }
        tokenStore.saveToken(login.accessToken, login.expiresIn)

        val studentLoginResult = runCatching {
            api.login(usuario, password, "URA_MODESTUD")
        }
        val studentLogin = studentLoginResult.getOrNull()
        android.util.Log.d(
            "SigeunAuth",
            "student token=${studentLogin?.accessToken?.isNotBlank() == true}, " +
                "error=${studentLoginResult.exceptionOrNull()?.message}"
        )
        if (studentLogin?.accessToken?.isNotBlank() == true) {
            tokenStore.saveStudentToken(studentLogin.accessToken, studentLogin.expiresIn)
        }

        val profile = api.getProfile()
        val persId = profile.persIdInt()
            ?: throw SigeunApiException(500, "No se pudo obtener el perfil del estudiante")
        val dni = profile.cCredUsuario?.cleanCode()?.takeIf { it.isNotBlank() } ?: usuario
        val studentCode = profile.estudiante.firstOrNull()?.cEstudCodUniv
            ?.cleanCode()
            .orEmpty()
        val estudId = profile.estudiante.firstOrNull()?.iEstudId ?: 0
        val period = runCatching {
            api.getSemesters()
                .firstOrNull { it.iControlEstado == 1 && it.bPregrado == 1 }
                ?.iControlCicloAcad
        }.getOrNull() ?: 20262

        val fullName = buildFullName(
            names = profile.persona?.names,
            paternal = profile.persona?.paternal,
            maternal = profile.persona?.maternal,
            fallback = dni
        )

        tokenStore.saveProfile(
            fullName = fullName,
            dni = dni,
            studentCode = studentCode,
            estudId = estudId,
            persId = persId,
            period = period
        )
        clearCaches()
        tokenStore.clearActivityStatuses()
    }

    override suspend fun ensureProfile() {
        val needsProfile = tokenStore.fullName().isNullOrBlank() ||
            tokenStore.studentCode().isNullOrBlank() ||
            tokenStore.estudId() <= 0
        if (!needsProfile) return

        val profile = api.getProfile()
        val persId = profile.persIdInt()
            ?: tokenStore.persId().takeIf { it > 0 }
            ?: return
        val dni = profile.cCredUsuario?.cleanCode()?.takeIf { it.isNotBlank() }
            ?: tokenStore.dni()
            ?: return

        tokenStore.saveProfile(
            fullName = buildFullName(
                names = profile.persona?.names,
                paternal = profile.persona?.paternal,
                maternal = profile.persona?.maternal,
                fallback = dni
            ),
            dni = dni,
            studentCode = profile.estudiante.firstOrNull()?.cEstudCodUniv
                ?.cleanCode()
                .orEmpty(),
            estudId = profile.estudiante.firstOrNull()?.iEstudId ?: tokenStore.estudId(),
            persId = persId,
            period = tokenStore.period()
        )
    }

    override suspend fun logout() {
        tokenStore.clearSession()
        clearCaches()
    }

    private fun jwtClaims(token: String?): String {
        if (token.isNullOrBlank()) return "sin token"
        return runCatching {
            val payload = token.split(".")[1]
            val decoded = android.util.Base64.decode(
                payload,
                android.util.Base64.URL_SAFE or
                    android.util.Base64.NO_PADDING or
                    android.util.Base64.NO_WRAP
            )
            val json = org.json.JSONObject(String(decoded))
            listOf(
                "aud", "iss", "sub", "modulo", "perfil", "role", "permissions",
                "prv", "jti", "iat", "nbf", "exp"
            )
                .mapNotNull { key -> json.opt(key)?.let { "$key=$it" } }
                .joinToString(", ")
        }.getOrDefault("no legible")
    }

    private fun buildFullName(
        names: String?,
        paternal: String?,
        maternal: String?,
        fallback: String
    ): String = listOf(names, paternal, maternal)
        .mapNotNull { it.cleanText().takeIf { value -> value.isNotBlank() } }
        .joinToString(" ")
        .ifBlank { fallback }

    private suspend inline fun <reified T : Any> cached(
        key: String, ttl: Long, crossinline fetch: suspend () -> T
    ): T = cache?.load(key, ttl) { fetch() } ?: fetch()

    override suspend fun getCourses(): List<Course> =
        cached("courses", COURSE_TTL) { fetchCourses() }.also { coursesCache = it }

    private suspend fun fetchCourses(): List<Course> {
        val dni = tokenStore.dni()?.takeIf { it.isNotBlank() } ?: throw SessionExpiredException()
        val period = tokenStore.period()
        val response = api.getCourses(dni, period)
        return response.cursosEstudiante
            .map { it.toDomain(period) }
            .filter { it.id.isNotBlank() }
            .also { coursesCache = it }
    }

    override suspend fun getCourse(courseId: String): Course? {
        val fallback = coursesCache?.firstOrNull { it.id == courseId }
            ?: cache?.local<List<Course>>("courses")?.firstOrNull { it.id == courseId }
        return try {
            cached("course/$courseId", COURSE_TTL) {
                api.getCourseDetail(courseId).courses.firstOrNull()?.toDomain(courseId, fallback)
                    ?: throw java.io.IOException("Curso no disponible")
            }
        } catch (e: Exception) {
            if (e is SessionExpiredException || e is kotlinx.coroutines.CancellationException) throw e
            fallback ?: throw e
        }
    }

    private suspend fun courseWeeks(courseId: String) = cached("weeks/$courseId", COURSE_TTL) {
        val response = api.getThemes(courseId, requirePersId())
        CourseWeeks(response.temas.map { it.toDomain(response.currentWeek) }.sortedBy { it.number },
            response.currentWeek?.week)
    }

    override suspend fun getWeeks(courseId: String): List<Week> = courseWeeks(courseId).items

    override suspend fun getCurrentWeek(courseId: String): Week? = courseWeeks(courseId).let { data ->
        data.items.firstOrNull { it.number == data.current }
    }

    override suspend fun getActivities(courseId: String, weekId: Int): List<Activity> =
        cached("activities/$courseId/$weekId", FEED_TTL) {
            fetchActivities(courseId, weekId)
        }.map { activity ->
            confirmed[activity.id]?.let { activity.copy(status = it) } ?: activity
        }.also { activitiesCache[courseId to weekId] = it }

    private val confirmed = ConcurrentHashMap<Int, ActivityStatus>()

    private suspend fun fetchActivities(courseId: String, weekId: Int): List<Activity> {
        val response = api.getActivities(weekId, courseId, requirePersId())
        return response.actividades
            .map { it.toDomain(courseId) }
            .onEach {
                cache?.checkSession()
                statusCache[it.id] = it.status

            }

    }

    override suspend fun getAllActivities(): List<Activity> {

        return loadAllActivitiesFromCourses()
    }

    override suspend fun getAllActivitiesForCourse(courseId: String): List<Activity> {
        val weeks = getWeeks(courseId)
        val semaphore = Semaphore(4)
        return coroutineScope {
            weeks.map { week ->
                async {
                    semaphore.withPermit {
                        runCatching { getActivities(courseId, week.id) }
                            .getOrDefault(emptyList())
                    }
                }
            }.awaitAll().flatten()
        }
    }

    override suspend fun getPendingActivities(): List<Activity> =
        getAllActivities()
            .filter { it.type == ActivityType.TAREA && it.status != ActivityStatus.COMPLETO }
            .sortedBy { it.dueDate }

    override suspend fun getRecentCourseActivities(): List<Activity> {
        val courses = getCourses()
        if (courses.isEmpty()) return emptyList()

        val today = LocalDate.now()
        val weeksByCourse = coroutineScope {
            courses.map { course ->
                async {
                    course.id to runCatching { getWeeks(course.id) }
                        .getOrDefault(emptyList())
                }
            }.awaitAll().toMap()
        }

        val fallbackWeekNumber = weeksByCourse.values
            .asSequence()
            .flatten()
            .firstOrNull { week ->
                val start = week.startDate
                val end = week.endDate
                start != null && end != null &&
                    !today.isBefore(start) && !today.isAfter(end)
            }
            ?.number
            ?: courses.firstOrNull()?.let { course ->
                runCatching { getCurrentWeek(course.id)?.number }.getOrNull()
            }
            ?: return emptyList()

        return coroutineScope {
            courses.map { course ->
                async {
                    val weeks = weeksByCourse[course.id].orEmpty()
                    val current = weeks.firstOrNull { week ->
                        val start = week.startDate
                        val end = week.endDate
                        start != null && end != null &&
                            !today.isBefore(start) && !today.isAfter(end)
                    } ?: weeks.firstOrNull { it.number == fallbackWeekNumber }
                        ?: return@async emptyList<Activity>()

                    val previous = weeks.firstOrNull { it.number == current.number - 1 }
                    listOfNotNull(current, previous)
                        .flatMap { week ->
                            runCatching { getActivities(course.id, week.id) }
                                .getOrDefault(emptyList())
                        }
                }
            }.awaitAll().flatten()
        }
    }

    override fun shouldSyncAllStatuses(): Boolean =
        System.currentTimeMillis() - tokenStore.fullStatusSyncAt() > FULL_STATUS_SYNC_TTL_MS

    override fun markAllStatusesSynced() {
        tokenStore.saveFullStatusSyncAt()
    }

    override fun invalidateCache() {
        clearCaches()
    }

    override suspend fun getCalendarEvents(onCurrentMonth: (List<CalendarEvent>) -> Unit): List<CalendarEvent> {


        val courses = getCourses()
        val persId = requirePersId()
        val period = tokenStore.period()
        val currentMonth = YearMonth.now()
        val months = listOf(0L, 1L, -1L, 2L, -2L, -3L).map { currentMonth.plusMonths(it) }

        val byHashed = courses.associateBy { it.id }
        val byCurric = courses.mapNotNull { course ->
            course.curricCursoId?.let { it to course }
        }.toMap()
        val byName = courses.associateBy { it.name.uppercase() }

        val events = mutableListOf<CalendarEvent>()
        var anySuccess = false
        var lastError: Exception? = null

        for (month in months) {
            try {
                val level = if (month == currentMonth) RequestLevel.visible else RequestLevel.background
                val batch = withContext(level) {
                    cached<List<CalendarEvent>>("month/$month", FEED_TTL) {
                        val found = mutableListOf<CalendarEvent>()
                        val items = api.getCalendarActivities(
                            year = month.year,
                            month = month.monthValue,
                            persId = persId,
                            period = period
                        )

                        items.forEach { item ->
                            val activityId = item.id.takeIf { it > 0 } ?: return@forEach
                            val dueDate = parseSigeunDateTime(item.dueDate) ?: return@forEach
                            val course = item.hashedId?.let { byHashed[it] }
                                ?: item.curricCursoId?.let { byCurric[it] }
                                ?: byName[item.courseName.cleanText().uppercase()]
                                ?: return@forEach

                            val type = if (item.typeId != null) {
                                mapActivityType(item.typeId)
                            } else {
                                mapActivityTypeName(item.typeName)
                            }
                            if (type != ActivityType.TAREA && type != ActivityType.EXAMEN) {
                                return@forEach
                            }

                            found += CalendarEvent(
                                activityId = activityId,
                                courseId = course.id,
                                courseCode = course.code,
                                courseName = course.name,
                                title = item.title.cleanText(),
                                type = type,
                                status = mapActivityStatus(item.studentStatus),
                                dueDate = dueDate,
                                descriptionHtml = item.descriptionHtml.orEmpty()
                            )
                        }
                        found.toList()
                    }
                }
                anySuccess = true
                events.addAll(batch)
                if (month == currentMonth) {
                    onCurrentMonth(events.distinctBy { it.activityId }.sortedBy { it.dueDate }.withCachedStatuses())
                }
            } catch (error: SessionExpiredException) {
                throw error
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                lastError = error
                android.util.Log.w(
                    "SigeunRepo",
                    "No se pudo cargar el calendario $month: ${error.message}"
                )
            }
        }

        if (!anySuccess) {
            android.util.Log.w("SigeunRepo", "Calendario no disponible; usando cursos")
            val fallback = loadAllActivitiesFromCourses()
            val fallbackEvents = fallback
                .filter { it.type == ActivityType.TAREA || it.type == ActivityType.EXAMEN }
                .mapNotNull { activity ->
                    val dueDate = activity.dueDate ?: return@mapNotNull null
                    val course = byHashed[activity.courseId] ?: return@mapNotNull null
                    CalendarEvent(
                        activityId = activity.id,
                        courseId = activity.courseId,
                        courseCode = course.code,
                        courseName = course.name,
                        title = activity.title,
                        type = activity.type,
                        status = activity.status,
                        dueDate = dueDate
                    )
                }
                .sortedBy { it.dueDate }
            val result = fallbackEvents.withCachedStatuses()
            return result
        }

        val result = events
            .distinctBy { it.activityId }
            .sortedBy { it.dueDate }
            .withCachedStatuses()
        return result
    }

    private fun List<CalendarEvent>.withCachedStatuses(): List<CalendarEvent> =
        map { event ->
            confirmed[event.activityId]?.let { return@map event.copy(status = it) }
            val cached = statusCache[event.activityId]
            if (cached != null && event.status == ActivityStatus.PENDIENTE) {
                statusCache[event.activityId] = cached
                event.copy(status = cached)
            } else {
                event
            }
        }

    private fun activityKey(
        courseId: String,
        title: String,
        dueDate: java.time.LocalDateTime?
    ): String = buildString {
        append(courseId)
        append('|')
        append(title.trim().replace(Regex("\\s+"), " ").lowercase())
        append('|')
        append(dueDate?.toString().orEmpty())
    }

    private suspend fun loadAllActivitiesFromCourses(): List<Activity> {
        val courses = getCourses()
        val semaphore = Semaphore(4)
        val result = coroutineScope {
            courses.map { course ->
                async {
                    try {
                        semaphore.withPermit {
                            val weeks = getWeeks(course.id)
                            weeks.flatMap { week -> getActivities(course.id, week.id) }
                        }
                    } catch (error: SessionExpiredException) {
                        throw error
                    } catch (error: Exception) {
                        android.util.Log.w(
                            "SigeunRepo",
                            "No se pudo cargar ${course.code}: ${error.message}"
                        )
                        emptyList()
                    }
                }
            }.awaitAll().flatten()
        }

        if (result.isEmpty() && courses.isNotEmpty()) {
            throw SigeunApiException(
                500,
                "No se pudieron cargar las tareas. Revisa tu conexión."
            )
        }
        return result
    }

    override suspend fun getParticipants(courseId: String): List<Participant> {
        participantsCache[courseId]?.let { return it }
        val json = api.getParticipants(courseId)
        return parseParticipants(json).also { participantsCache[courseId] = it }
    }

    override suspend fun getGrades(courseId: String): List<ActivityGrade> {
        gradesCache[courseId]?.let { return it }
        val response = api.getGrades(courseId, requirePersId())
        return parseGrades(response).also { gradesCache[courseId] = it }
    }

    override suspend fun getAttendance(course: Course): AttendanceSummary {
        attendanceCache[course.id]?.let { return it }

        val studentCode = tokenStore.studentCode()
            ?.takeIf { it.isNotBlank() }
            ?: throw SessionExpiredException()
        val code = course.rawCode.ifBlank {
            course.code.padEnd(20, ' ')
        }
        android.util.Log.d(
            "SigeunAttendance",
            "student=${studentCode}, code=$code, studentToken=${!tokenStore.studentToken().isNullOrBlank()}"
        )
        android.util.Log.d(
            "SigeunAttendance",
            "student claims=${jwtClaims(tokenStore.studentToken())}"
        )
        val items = try {
            api.getAttendance(studentCode, code, tokenStore.period())
        } catch (error: Exception) {
            android.util.Log.w("SigeunAttendance", "error=${error.message}")
            throw error
        }
        return parseAttendance(course.id, items)
            .also { attendanceCache[course.id] = it }
    }

    override suspend fun getSubmissionFeedback(
        courseId: String,
        activityId: Int
    ): SubmissionFeedback? {
        feedbackCache[activityId]?.let { return it }
        val json = api.getSubmission(activityId, requirePersId())
        return parseSubmission(json).also { feedbackCache[activityId] = it }
    }

    override suspend fun getRepositoryFiles(force: Boolean): List<RepositoryFile> {
        val now = System.currentTimeMillis()
        if (!force) {
            repositoryFilesCache
                ?.takeIf { now - repositoryFilesCachedAt < REPOSITORY_FILES_TTL_MS }
                ?.let { return it }
        }

        val persId = requirePersId()
        var lastError: Exception? = null
        repeat(2) {
            try {
                val result = api.getRepositoryFiles(persId).map { it.toDomain() }
                repositoryFilesCache = result
                repositoryFilesCachedAt = System.currentTimeMillis()
                return result
            } catch (error: SessionExpiredException) {
                throw error
            } catch (error: Exception) {
                lastError = error
            }
        }
        throw lastError ?: SigeunApiException(500, "No se pudieron cargar los recursos.")
    }

    override suspend fun uploadRepositoryFile(file: File, mediaType: String) {
        cache?.checkSession()
        check(cache?.online?.invoke() != false) { "Sin conexión" }
        api.uploadRepositoryFile(requirePersId(), file, mediaType)
        repositoryFilesCache = null
    }

    override suspend fun getTaskAttachments(activityId: Int): TaskAttachments {
        val persId = requirePersId()
        cache?.checkSession()
        check(cache?.online?.invoke() != false) { "Sin conexión" }
        return api.getTaskAttachments(activityId, persId).toDomain().also { cache?.checkSession() }
    }

    private suspend fun verifyOpen(activityId: Int) {
        cache?.checkSession()
        check(cache?.online?.invoke() != false) { "Sin conexión" }
        check(!getTaskAttachments(activityId).isClosed) { "La entrega ya está cerrada" }
    }

    override suspend fun respondActivity(
        activityId: Int,
        files: List<RepositoryFile>,
        groupId: Int
    ): TaskActionResult {
        verifyOpen(activityId)
        val persId = requirePersId()
        val estudId = tokenStore.estudId()
        if (estudId <= 0) {
            throw SigeunApiException(500, "No se pudo obtener el ID de estudiante.")
        }
        val response = api.respondActivity(
            activityId = activityId,
            estudId = estudId,
            persId = persId,
            files = files.map { it.toDto() },
            groupId = groupId
        )
        return TaskActionResult(response.validated, response.mensaje)
    }

    override suspend fun updateTaskClosure(
        activityId: Int,
        close: Boolean,
        groupId: Int
    ): TaskActionResult {
        verifyOpen(activityId)
        val persId = requirePersId()
        val estudId = tokenStore.estudId()
        if (estudId <= 0) {
            throw SigeunApiException(500, "No se pudo obtener el ID de estudiante.")
        }
        val response = api.updateTaskClosure(
            activityId = activityId,
            estudId = estudId,
            persId = persId,
            close = close,
            groupId = groupId
        )
        return TaskActionResult(response.validated, response.mensaje)
    }

    override suspend fun deleteTaskFile(attachmentId: Int): TaskActionResult {
        cache?.checkSession()
        val response = api.deleteTaskFile(attachmentId)
        return TaskActionResult(response.validated, response.mensaje)
    }

    override suspend fun downloadAttachment(
        address: String,
        destination: File
    ): File = api.downloadStorageFile(address, destination)

    override fun cacheActivityStatus(
        activityId: Int,
        status: ActivityStatus,
        courseId: String?,
        title: String?,
        dueDate: java.time.LocalDateTime?
    ) {
        cache?.checkSession()
        confirmed[activityId] = status
        statusCache[activityId] = status
        activitiesCache.keys.toList().forEach { key ->
            val activities = activitiesCache[key] ?: return@forEach
            if (activities.any { it.id == activityId }) {
                activitiesCache[key] = activities.map { activity ->
                    if (activity.id == activityId) {
                        activity.copy(status = status)
                    } else {
                        activity
                    }
                }
            }
        }
    }

    override suspend fun resolveActivityId(
        courseId: String,
        title: String,
        dueDate: java.time.LocalDateTime
    ): Int? {
        val slot = "id/" + activityKey(courseId, title, dueDate)
        val epoch = cache?.generation ?: 0
        cache?.local<Int>(slot)?.let { return it }
        suspend fun rememberId(id: Int): Int {
            cache?.save(slot, id, Long.MAX_VALUE, epoch)
            return id
        }
        fun matches(activity: Activity) =
            activity.title.trim().equals(title.trim(), ignoreCase = true) && activity.dueDate == dueDate

        activitiesCache.entries.asSequence()
            .filter { it.key.first == courseId }
            .flatMap { it.value.asSequence() }
            .firstOrNull(::matches)?.let { return rememberId(it.id) }

        val date = dueDate.toLocalDate()
        val weeks = getWeeks(courseId).sortedBy { week ->
            val start = week.startDate ?: return@sortedBy Long.MAX_VALUE
            val end = week.endDate ?: start
            when {
                date < start -> start.toEpochDay() - date.toEpochDay()
                date > end -> date.toEpochDay() - end.toEpochDay()
                else -> 0L
            }
        }
        for (week in weeks) {
            val match = getActivities(courseId, week.id).firstOrNull(::matches)
            if (match != null) return rememberId(match.id)
        }
        return null
    }

    override suspend fun getActivityDetail(courseId: String, activityId: Int): ActivityDetail {
        val header = getHeader(courseId, activityId)
        return if (header.resources.isNotEmpty()) header else header.copy(
            resources = additionalResources(courseId, activityId)
        )
    }

    suspend fun additionalResources(courseId: String, activityId: Int) =
        cached("resources/$courseId/$activityId", DETAIL_TTL) {
            api.getResources(activityId).files.map { it.toDomain(activityId) }
        }

    suspend fun getHeader(courseId: String, activityId: Int): ActivityDetail =
        cached("detail/$courseId/$activityId", DETAIL_TTL) {
            fetchDetail(courseId, activityId)
        }

    private suspend fun fetchDetail(courseId: String, activityId: Int): ActivityDetail {
        val detail = api.getActivityDetail(activityId)
        val weekId = detail.weekId ?: 0
        val fromWeek = activitiesCache[courseId to weekId]
            ?: cache?.local<List<Activity>>("activities/$courseId/$weekId")
        val activity = fromWeek?.firstOrNull { it.id == activityId } ?: detail.toDomain(courseId, ActivityStatus.PENDIENTE)
        cache?.checkSession()
        val resources = detail.files.map { it.toDomain(activityId) }
        return ActivityDetail(
            activity = activity,
            descriptionHtml = detail.descriptionHtml.orEmpty(),
            resources = resources,
            groupId = detail.groupId
        )
    }

    private fun requirePersId(): Int =
        tokenStore.persId().takeIf { it > 0 } ?: throw SessionExpiredException()

    private fun clearCaches() {
        coursesCache = null
        repositoryFilesCache = null
        repositoryFilesCachedAt = 0L
        activitiesCache.clear()
        participantsCache.clear()
        gradesCache.clear()
        attendanceCache.clear()
        feedbackCache.clear()
        statusCache.clear()
    }
}
