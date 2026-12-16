package com.example.aulavirtualr.data

import com.example.aulavirtualr.data.model.Activity
import com.example.aulavirtualr.data.model.ActivityStatus
import com.example.aulavirtualr.data.model.ActivityType
import com.example.aulavirtualr.data.model.CalendarEvent
import com.example.aulavirtualr.data.model.Course
import com.example.aulavirtualr.data.model.Week
import com.example.aulavirtualr.data.repository.AulaRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import com.example.aulavirtualr.data.repository.SigeunAulaRepository
import java.time.LocalDateTime

data class DashboardState(
    val loading: Boolean = false,
    val updated: Long = 0,
    val manual: Boolean = false,
    val stale: Boolean = false,
    val activitiesLoading: Boolean = false,
    val syncingStatuses: Boolean = false,
    val courses: List<Course> = emptyList(),
    val activities: List<Activity> = emptyList(),
    val calendarEvents: List<CalendarEvent> = emptyList(),
    val currentWeek: Week? = null,
    val error: String? = null
)

class DashboardStore(
    private val repositoryProvider: () -> AulaRepository,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(DashboardState())
    val state: StateFlow<DashboardState> = _state.asStateFlow()

    private var job: Job? = null
    private var fullSyncJob: Job? = null

    private var refreshedAt = 0L
    private val verified = java.util.concurrent.ConcurrentHashMap<String, ActivityStatus>()
    private fun List<CalendarEvent>.verifiedEvents() = map { event ->
        verified[event.matchKey()]?.let { event.copy(status = it) } ?: event
    }

    @Synchronized
    fun refresh(force: Boolean = false) {
        if (!force && (job?.isActive == true || System.currentTimeMillis() - refreshedAt < FEED_TTL)) return
        if (force) {
            job?.cancel()
            fullSyncJob?.cancel()
        }
        val repository = repositoryProvider()
        val cache = (repository as? SigeunAulaRepository)?.cache
        job = scope.launch(RequestLevel.visible) {
            _state.update { it.copy(loading = it.courses.isEmpty(), manual = force, activitiesLoading = true, error = null) }
            if (cache != null) {
                val row = cache.dao.observe(cache.owner, cache.agendaKey).first()
                val agenda = cache.decode<Agenda>(row)
                val savedCourses = cache.local<List<Course>>("courses").orEmpty()
                coroutineContext.ensureActive()
                if (savedCourses.isNotEmpty()) {
                    val saved = agenda?.events.orEmpty().verifiedEvents()
                    _state.update { state ->
                        if (state.courses.isNotEmpty()) state else state.copy(
                            courses = savedCourses, loading = false, updated = row?.saved ?: 0,
                            calendarEvents = saved, activities = saved.toDashboardActivities(),
                            currentWeek = agenda?.week
                        )
                    }
                }
                if (!cache.online()) {
                    _state.update { it.copy(loading = false, manual = false, activitiesLoading = false, stale = true,
                        error = if (it.courses.isEmpty()) "Sin conexión y sin cursos guardados." else null) }
                    return@launch
                }
                if (force) cache.invalidate()
            }
            val epoch = cache?.generation ?: 0
            if (force) repository.invalidateCache()
            runCatching { repository.ensureProfile() }
            coroutineContext.ensureActive()
            val courses = try {
                repository.getCourses()
            } catch (error: Exception) {
                coroutineContext.ensureActive()
                _state.update {
                    it.copy(
                        loading = false,
                        activitiesLoading = false,
                        manual = false, stale = true,
                        error = if (it.courses.isEmpty()) "No se pudieron cargar los cursos." else null
                    )
                }
                return@launch
            }
            coroutineContext.ensureActive()
            _state.update { it.copy(courses = courses, loading = false) }

            // El primer mes tiene prioridad en la cola compartida de SIGEUN.
            val eventsDeferred = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                runCatching {
                    repository.getCalendarEvents { current ->
                        coroutineContext.ensureActive()
                        _state.update {
                            if (it.calendarEvents.isNotEmpty()) it else it.copy(
                                calendarEvents = current,
                                activities = current.toDashboardActivities(),
                                loading = false
                            )
                        }
                    }
                }
            }
            val recentActivitiesDeferred = async(RequestLevel.background) {
                runCatching { repository.getRecentCourseActivities() }
                    .getOrDefault(emptyList())
            }

            // Primero se muestran los eventos del calendario para no bloquear la pantalla.
            val result = eventsDeferred.await()
            val events = (result.getOrNull() ?: _state.value.calendarEvents).verifiedEvents()
            _state.update {
                it.copy(
                    calendarEvents = it.calendarEvents.ifEmpty { events },
                    activities = it.activities.ifEmpty { events.toDashboardActivities() },
                    loading = false
                )
            }

            val currentWeek = courses.firstOrNull()?.let { firstCourse ->
                runCatching { repository.getCurrentWeek(firstCourse.id) }.getOrNull()
            }

            // El calendario no siempre trae el estado de entrega ni las tareas recién
            // publicadas. Las actividades del curso sí son la fuente confiable.
            val recentActivities = recentActivitiesDeferred.await()

            coroutineContext.ensureActive()
            val incomplete = result.isFailure || cache?.failures?.value.orEmpty().any {
                it == "courses" || it.startsWith("month/") || it.startsWith("weeks/") || it.startsWith("activities/")
            }
            val previous = if (incomplete) _state.value.calendarEvents else emptyList()
            val mergedEvents = mergeEvents((events + previous).distinctBy { it.matchKey() }, recentActivities, courses).verifiedEvents()
            if (!incomplete) {
                val saved = cache?.dao?.read(cache.owner, cache.agendaKey)
                if (saved == null || saved.expires <= System.currentTimeMillis() || cache.decode<Agenda>(saved)?.events != mergedEvents) {
                    cache?.save(cache.agendaKey, Agenda(mergedEvents, currentWeek), FEED_TTL, epoch)
                }
                refreshedAt = System.currentTimeMillis()
            }
            coroutineContext.ensureActive()

            val stamp = cache?.dao?.read(cache.owner, cache.agendaKey)?.saved ?: 0
            coroutineContext.ensureActive()
            _state.update { DashboardState(
                updated = stamp, stale = incomplete,
                loading = false,
                activitiesLoading = false,
                syncingStatuses = false,
                courses = courses,
                activities = mergedEvents.verifiedEvents().toDashboardActivities(),
                calendarEvents = mergedEvents.verifiedEvents(),
                currentWeek = currentWeek,
                error = if (result.isFailure && mergedEvents.isEmpty()) "Revisa tu conexión e inténtalo de nuevo." else null
            ) }

            if (!incomplete && repository.shouldSyncAllStatuses()) {
                syncAllStatuses()
            }
        }
    }

    fun syncAllStatuses() {
        if (fullSyncJob?.isActive == true) return
        fullSyncJob = scope.launch(RequestLevel.background) {
            delay(1_000)
            val repository = repositoryProvider()
            val courses = _state.value.courses.ifEmpty {
                runCatching { repository.getCourses() }.getOrDefault(emptyList())
            }
            if (courses.isEmpty()) return@launch

            _state.update { it.copy(syncingStatuses = true) }
            try {
                courses.forEach { course ->
                    val activities = runCatching {
                        repository.getAllActivitiesForCourse(course.id)
                    }.getOrDefault(emptyList())
                    android.util.Log.d(
                        "SigeunSync",
                        "Curso ${course.code}: ${activities.size} actividades"
                    )
                    coroutineContext.ensureActive()
                    if (activities.isNotEmpty()) applyStatuses(activities)
                }
                coroutineContext.ensureActive()
                if ((repository as? SigeunAulaRepository)?.cache?.failures?.value.isNullOrEmpty()) repository.markAllStatusesSynced()
                android.util.Log.d("SigeunSync", "Sincronización completa")
            } finally {
                _state.update { it.copy(syncingStatuses = false) }
            }
        }
    }

    private fun applyStatuses(activities: List<Activity>) {
        if (activities.isEmpty()) return
        val byId = activities.associateBy { it.id }
        val byKey = activities.associateBy { it.matchKey() }

        _state.update { state ->
            state.copy(
                calendarEvents = state.calendarEvents.map { event ->
                    if (verified.containsKey(event.matchKey())) return@map event
                    val match = byId[event.activityId] ?: byKey[event.matchKey()]
                    if (match != null) event.copy(status = match.status) else event
                },
                activities = state.activities.map { activity ->
                    if (verified.containsKey(activity.matchKey())) return@map activity
                    val match = byId[activity.id] ?: byKey[activity.matchKey()]
                    if (match != null) activity.copy(status = match.status) else activity
                }
            )
        }
    }

    fun updateActivityStatus(
        activityId: Int,
        status: ActivityStatus,
        courseId: String? = null,
        title: String? = null,
        dueDate: LocalDateTime? = null
    ) {
        if (courseId != null && title != null && dueDate != null) verified[activityKey(courseId, title, dueDate)] = status
        fun matches(
            id: Int,
            itemCourseId: String,
            itemTitle: String,
            itemDueDate: LocalDateTime?
        ): Boolean =
            id == activityId ||
                (
                    courseId == itemCourseId &&
                        title != null &&
                        dueDate != null &&
                        itemDueDate == dueDate &&
                        itemTitle.equals(title, ignoreCase = true)
                    )

        _state.update { state ->
            state.copy(
                calendarEvents = state.calendarEvents.map { event ->
                    if (matches(
                            event.activityId,
                            event.courseId,
                            event.title,
                            event.dueDate
                        )
                    ) {
                        event.copy(status = status)
                    } else {
                        event
                    }
                },
                activities = state.activities.map { activity ->
                    if (matches(
                            activity.id,
                            activity.courseId,
                            activity.title,
                            activity.dueDate
                        )
                    ) {
                        activity.copy(status = status)
                    } else {
                        activity
                    }
                }
            )
        }
    }

    @Synchronized
    fun reset() {
        verified.clear()
        refreshedAt = 0
        job?.cancel()
        job = null
        fullSyncJob?.cancel()
        fullSyncJob = null
        _state.value = DashboardState()
    }

    private fun List<CalendarEvent>.toDashboardActivities(): List<Activity> =
        map { event ->
            Activity(
                id = event.activityId,
                weekId = 0,
                courseId = event.courseId,
                title = event.title,
                type = event.type,
                status = event.status,
                dueDate = event.dueDate,
                publishedAt = null,
                hasResources = event.type == ActivityType.TAREA ||
                    event.type == ActivityType.MATERIAL
            )
        }

    private fun mergeEvents(
        events: List<CalendarEvent>,
        currentActivities: List<Activity>,
        courses: List<Course>
    ): List<CalendarEvent> {
        val courseById = courses.associateBy { it.id }
        val activityById = currentActivities.associateBy { it.id }
        val activityByKey = currentActivities.associateBy { it.matchKey() }
        val merged = mutableListOf<CalendarEvent>()
        val matchedIds = mutableSetOf<Int>()

        events.forEach { event ->
            val match = activityById[event.activityId]
                ?: activityByKey[event.matchKey()]

            if (match != null) {
                matchedIds += match.id
                merged += event.copy(
                    title = match.title.ifBlank { event.title },
                    type = match.type,
                    status = match.status
                )
            } else {
                merged += event
            }
        }

        currentActivities.forEach { activity ->
            val dueDate = activity.dueDate ?: return@forEach
            if (activity.type != ActivityType.TAREA && activity.type != ActivityType.EXAMEN) {
                return@forEach
            }
            if (activity.id in matchedIds) return@forEach
            if (merged.any { it.matchKey() == activity.matchKey() }) return@forEach

            val course = courseById[activity.courseId] ?: return@forEach
            merged += CalendarEvent(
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

        return merged
            .distinctBy { it.activityId }
            .distinctBy { it.matchKey() }
            .sortedBy { it.dueDate }
    }

    private fun CalendarEvent.matchKey(): String =
        activityKey(courseId, title, dueDate)

    private fun Activity.matchKey(): String =
        activityKey(courseId, title, dueDate)

    private fun activityKey(
        courseId: String,
        title: String,
        dueDate: LocalDateTime?
    ): String = buildString {
        append(courseId)
        append('|')
        append(title.trim().replace(Regex("\\s+"), " ").lowercase())
        append('|')
        append(dueDate?.toString().orEmpty())
    }
}
