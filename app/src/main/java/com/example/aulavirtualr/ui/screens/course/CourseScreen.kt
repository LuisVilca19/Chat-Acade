package com.example.aulavirtualr.ui.screens.course

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.aulavirtualr.data.RepositoryProvider
import com.example.aulavirtualr.data.model.Activity
import com.example.aulavirtualr.data.model.ActivityGrade
import com.example.aulavirtualr.data.model.AttendanceStatus
import com.example.aulavirtualr.data.model.AttendanceSummary
import com.example.aulavirtualr.data.model.Course
import com.example.aulavirtualr.data.model.Participant
import com.example.aulavirtualr.data.model.SubmissionFeedback
import com.example.aulavirtualr.data.model.Week
import com.example.aulavirtualr.ui.components.EmptyState
import com.example.aulavirtualr.ui.components.SectionTitle
import com.example.aulavirtualr.ui.components.StatusChip
import com.example.aulavirtualr.ui.util.formatDueDate
import com.example.aulavirtualr.ui.util.htmlToPlainText
import com.example.aulavirtualr.ui.util.icon
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CourseScreen(
    courseId: String,
    onBack: () -> Unit,
    onActivityClick: (Int) -> Unit
) {
    val repository = RepositoryProvider.repository
    var course by remember { mutableStateOf<Course?>(null) }
    var weeks by remember { mutableStateOf<List<Week>>(emptyList()) }
    var activitiesByWeek by remember { mutableStateOf<Map<Int, List<Activity>>>(emptyMap()) }
    var expandedWeekId by rememberSaveable { mutableStateOf(-2) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var selectedTabOrdinal by rememberSaveable {
        mutableStateOf(CourseTab.CONTENIDO.ordinal)
    }
    val selectedTab = CourseTab.entries.getOrElse(selectedTabOrdinal) {
        CourseTab.CONTENIDO
    }
    val listState = rememberLazyListState()
    var savedScrollIndex by rememberSaveable { mutableStateOf(0) }
    var savedScrollOffset by rememberSaveable { mutableStateOf(0) }
    var scrollReady by remember { mutableStateOf(false) }

    LaunchedEffect(weeks.isNotEmpty()) {
        if (!weeks.isNotEmpty()) return@LaunchedEffect
        if (!scrollReady) {
            if (savedScrollIndex > 0 || savedScrollOffset > 0) {
                listState.scrollToItem(savedScrollIndex, savedScrollOffset)
            }
            scrollReady = true
        }
    }

    LaunchedEffect(listState, weeks.isNotEmpty(), scrollReady) {
        if (!weeks.isNotEmpty() || !scrollReady) return@LaunchedEffect
        snapshotFlow {
            listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        }.collect { (index, offset) ->
            savedScrollIndex = index
            savedScrollOffset = offset
        }
    }
    var participants by remember { mutableStateOf<List<Participant>>(emptyList()) }
    var participantsLoading by remember { mutableStateOf(false) }
    var participantsError by remember { mutableStateOf<String?>(null) }
    var grades by remember { mutableStateOf<List<ActivityGrade>>(emptyList()) }
    var gradesLoading by remember { mutableStateOf(false) }
    var gradesError by remember { mutableStateOf<String?>(null) }
    var selectedGrade by remember { mutableStateOf<ActivityGrade?>(null) }
    var attendance by remember { mutableStateOf<AttendanceSummary?>(null) }
    var attendanceLoading by remember { mutableStateOf(false) }
    var attendanceError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(courseId) {
        loading = true
        error = null
        participants = emptyList()
        grades = emptyList()
        attendance = null
        try {
            val local = RepositoryProvider.local
            val saved = local?.local<com.example.aulavirtualr.data.CourseWeeks>("weeks/$courseId")
            course = local?.local<Course>("course/$courseId")
                ?: RepositoryProvider.dashboard.state.value.courses.firstOrNull { it.id == courseId }
            if (saved != null) {
                weeks = saved.items
                if (expandedWeekId == -2) expandedWeekId = saved.items.firstOrNull { it.number == saved.current }?.id
                    ?: saved.items.firstOrNull()?.id ?: -1
            }
            course = repository.getCourse(courseId) ?: course
            val loadedWeeks = repository.getWeeks(courseId)
            weeks = loadedWeeks
            if (expandedWeekId == -2) {
                expandedWeekId = repository.getCurrentWeek(courseId)?.id
                    ?: loadedWeeks.firstOrNull()?.id
                    ?: -1
            }
        } catch (exception: Exception) {
            error = exception.message ?: "No se pudo cargar el curso."
        } finally {
            loading = false
        }
    }

    LaunchedEffect(expandedWeekId, courseId) {
        val weekId = expandedWeekId.takeIf { it > 0 } ?: return@LaunchedEffect
        if (activitiesByWeek.containsKey(weekId)) return@LaunchedEffect

        RepositoryProvider.local?.local<List<Activity>>("activities/$courseId/$weekId")?.let {
            activitiesByWeek = activitiesByWeek + (weekId to it)
        }
        val loaded = runCatching { repository.getActivities(courseId, weekId) }
            .getOrNull()
            ?: return@LaunchedEffect
        activitiesByWeek = activitiesByWeek + (weekId to loaded)
    }

    LaunchedEffect(selectedTab, courseId, course?.id) {
        when (selectedTab) {
            CourseTab.PARTICIPANTES -> {
                if (participants.isEmpty() && !participantsLoading) {
                    participantsLoading = true
                    participantsError = null
                    try {
                        participants = repository.getParticipants(courseId)
                    } catch (exception: Exception) {
                        participantsError = exception.message
                            ?: "No se pudieron cargar los compañeros."
                    } finally {
                        participantsLoading = false
                    }
                }
            }

            CourseTab.CALIFICACIONES -> {
                if (grades.isEmpty() && !gradesLoading) {
                    gradesLoading = true
                    gradesError = null
                    try {
                        grades = repository.getGrades(courseId)
                    } catch (exception: Exception) {
                        gradesError = exception.message
                            ?: "No se pudieron cargar las calificaciones."
                    } finally {
                        gradesLoading = false
                    }
                }
            }

            CourseTab.ASISTENCIA -> {
                val currentCourse = course
                if (currentCourse != null && attendance == null && !attendanceLoading) {
                    attendanceLoading = true
                    attendanceError = null
                    try {
                        attendance = repository.getAttendance(currentCourse)
                    } catch (exception: Exception) {
                        attendanceError = exception.message
                            ?: "No se pudo cargar la asistencia."
                    } finally {
                        attendanceLoading = false
                    }
                }
            }

            CourseTab.CONTENIDO -> Unit
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                ),
                title = {
                    Text(
                        text = course?.code ?: "Curso",
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (loading && course == null) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            if (error != null) {
                item {
                    EmptyState(
                        icon = Icons.Outlined.Warning,
                        title = "No se pudo cargar el curso",
                        message = error
                    )
                }
            }

            course?.let { current ->
                item { CourseHeader(current) }
            }

            item {
                CourseTabs(
                    selected = selectedTab,
                    onSelect = { selectedTabOrdinal = it.ordinal }
                )
            }

            when (selectedTab) {
                CourseTab.CONTENIDO -> {
                    item { SectionTitle("Contenido") }

                    if (!loading && error == null && weeks.isEmpty()) {
                        item {
                            EmptyState(
                                icon = Icons.AutoMirrored.Outlined.MenuBook,
                                title = "Contenido no disponible",
                                message = "No se encontraron semanas para este curso."
                            )
                        }
                    } else {
                        items(weeks) { week ->
                            WeekCard(
                                week = week,
                                activities = activitiesByWeek[week.id].orEmpty(),
                                loadingActivities = expandedWeekId == week.id &&
                                    !activitiesByWeek.containsKey(week.id),
                                expanded = expandedWeekId == week.id,
                                onToggle = {
                                    expandedWeekId = if (expandedWeekId == week.id) -1 else week.id
                                },
                                onActivityClick = onActivityClick
                            )
                        }
                    }
                }

                CourseTab.PARTICIPANTES -> {
                    item {
                        SectionTitle(
                            title = if (participants.isEmpty()) "Compañeros"
                            else "Compañeros (${participants.size})"
                        )
                    }

                    if (participantsLoading) {
                        item { LoadingRow() }
                    }

                    participantsError?.let { message ->
                        item {
                            EmptyState(
                                icon = Icons.Outlined.Warning,
                                title = "No se pudieron cargar los compañeros",
                                message = message
                            )
                        }
                    }

                    if (!participantsLoading && participantsError == null && participants.isEmpty()) {
                        item {
                            EmptyState(
                                icon = Icons.Outlined.People,
                                title = "Sin compañeros",
                                message = "No se encontraron estudiantes en este curso."
                            )
                        }
                    }

                    items(participants, key = { it.id }) { participant ->
                        ParticipantRow(participant)
                    }
                }

                CourseTab.CALIFICACIONES -> {
                    item { SectionTitle("Calificaciones") }

                    if (gradesLoading) {
                        item { LoadingRow() }
                    }

                    gradesError?.let { message ->
                        item {
                            EmptyState(
                                icon = Icons.Outlined.Warning,
                                title = "No se pudieron cargar las calificaciones",
                                message = message
                            )
                        }
                    }

                    if (!gradesLoading && gradesError == null && grades.isEmpty()) {
                        item {
                            EmptyState(
                                icon = Icons.Outlined.Warning,
                                title = "Sin calificaciones",
                                message = "Aún no hay notas registradas para este curso."
                            )
                        }
                    }

                    items(grades, key = { it.activityId }) { grade ->
                        ActivityGradeRow(
                            grade = grade,
                            onClick = { selectedGrade = grade }
                        )
                    }
                }

                CourseTab.ASISTENCIA -> {
                    item { SectionTitle("Asistencia") }

                    if (attendanceLoading) {
                        item { LoadingRow() }
                    }

                    attendanceError?.let { message ->
                        item {
                            EmptyState(
                                icon = Icons.Outlined.Warning,
                                title = "No se pudo cargar la asistencia",
                                message = message
                            )
                        }
                    }

                    val current = attendance
                    if (current != null) {
                        item { AttendanceSummaryCard(current) }
                        item { AttendanceCalendar(current.records) }

                        val absences = current.records.filter {
                            it.status == AttendanceStatus.ABSENT
                        }
                        if (absences.isNotEmpty()) {
                            item { SectionTitle("Faltas registradas") }
                            items(absences) { absence ->
                                AbsenceRow(absence)
                            }
                        }
                    } else if (!attendanceLoading && attendanceError == null) {
                        item {
                            EmptyState(
                                icon = Icons.Outlined.Warning,
                                title = "Sin datos de asistencia",
                                message = "No se encontraron sesiones para este curso."
                            )
                        }
                    }
                }
            }
        }
    }

    selectedGrade?.let { grade ->
        GradeFeedbackSheet(
            courseId = courseId,
            grade = grade,
            onDismiss = { selectedGrade = null }
        )
    }
}

@Composable
private fun CourseHeader(course: Course) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = course.code,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = "Sección ${course.section}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = course.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = course.teacher,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = "${course.participants} participantes · ${course.credits} créditos",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${course.hoursTheory} h teoría · ${course.hoursPractice} h práctica",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WeekCard(
    week: Week,
    activities: List<Activity>,
    loadingActivities: Boolean,
    expanded: Boolean,
    onToggle: () -> Unit,
    onActivityClick: (Int) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "${week.number}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Semana ${week.number} · ${week.unit}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = week.topic,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider()
                    if (loadingActivities) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Cargando actividades...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (activities.isEmpty()) {
                        Text(
                            text = "Sin actividades registradas",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        activities.forEach { activity ->
                            ActivityRow(
                                activity = activity,
                                onClick = { onActivityClick(activity.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityRow(
    activity: Activity,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = activity.type.icon(),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(Modifier.width(10.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = activity.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = activity.dueDate?.formatDueDate() ?: "Sin fecha",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Spacer(Modifier.width(8.dp))
        StatusChip(activity.status)
    }
}

private enum class CourseTab(val label: String) {
    CONTENIDO("Contenido"),
    PARTICIPANTES("Compañeros"),
    CALIFICACIONES("Calificaciones"),
    ASISTENCIA("Asistencia")
}

@Composable
private fun CourseTabs(
    selected: CourseTab,
    onSelect: (CourseTab) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CourseTab.entries.forEach { tab ->
            val isSelected = tab == selected
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .clickable { onSelect(tab) },
                color = if (isSelected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant,
                contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadingRow() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
private fun ParticipantRow(participant: Participant) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = participant.fullName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                if (participant.code.isNotBlank()) {
                    Text(
                        text = participant.code,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ActivityGradeRow(
    grade: ActivityGrade,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = grade.type.icon(),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = grade.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Unidad ${grade.unit} · Semana ${grade.week}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = formatGrade(grade.grade),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GradeFeedbackSheet(
    courseId: String,
    grade: ActivityGrade,
    onDismiss: () -> Unit
) {
    var feedback by remember(grade.activityId) { mutableStateOf<SubmissionFeedback?>(null) }
    var loading by remember(grade.activityId) { mutableStateOf(true) }
    var error by remember(grade.activityId) { mutableStateOf<String?>(null) }

    LaunchedEffect(grade.activityId) {
        loading = true
        error = null
        try {
            feedback = RepositoryProvider.repository.getSubmissionFeedback(
                courseId = courseId,
                activityId = grade.activityId
            )
        } catch (exception: Exception) {
            error = exception.message ?: "No se pudo cargar la entrega."
        } finally {
            loading = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = grade.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Unidad ${grade.unit} · Semana ${grade.week}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (loading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else {
                val message = error
                if (message != null) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    val current = feedback
                    Text(
                        text = "Nota",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatGrade(current?.grade ?: grade.grade),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )

                    val comment = current?.comment
                        ?.htmlToPlainText()
                        ?.takeIf { it.isNotBlank() }
                    if (comment != null) {
                        Text(
                            text = "Comentario del docente",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = comment,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    current?.submittedAt?.let { submittedAt ->
                        Text(
                            text = "Entregado: ${submittedAt.formatDueDate()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val files = current?.files.orEmpty()
                    if (files.isNotEmpty()) {
                        Text(
                            text = "Archivos",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        files.forEach { file ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = file.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "%.1f KB".format(file.sizeKb),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    if (current == null) {
                        Text(
                            text = "Sin detalles de entrega.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun formatGrade(value: String?): String {
    val clean = value?.trim().orEmpty()
    if (clean.isBlank()) return "—"
    return if (clean.startsWith(".")) "0$clean" else clean
}
