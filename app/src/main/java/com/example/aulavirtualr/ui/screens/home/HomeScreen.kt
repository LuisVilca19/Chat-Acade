package com.example.aulavirtualr.ui.screens.home

import com.example.aulavirtualr.data.LoadTrace
import com.example.aulavirtualr.ui.navigation.ModeSelector
import com.example.aulavirtualr.ui.screens.assistant.taskStage
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.aulavirtualr.R
import com.example.aulavirtualr.data.RepositoryProvider
import com.example.aulavirtualr.data.model.Activity
import com.example.aulavirtualr.data.model.ActivityStatus
import com.example.aulavirtualr.data.model.ActivityType
import com.example.aulavirtualr.ui.components.AulaLoading
import com.example.aulavirtualr.ui.components.EmptyState
import com.example.aulavirtualr.ui.components.StatusChip
import com.example.aulavirtualr.ui.theme.UnamBlue
import com.example.aulavirtualr.ui.util.formatDueDate
import com.example.aulavirtualr.ui.util.relativeDueLabel
import java.time.LocalDateTime

@Composable
fun HomeScreen(
    onPlanTask: (Activity) -> Unit,
    onCourseClick: (String) -> Unit,
    onTaskClick: (Activity) -> Unit,
    onSeeAllTasks: () -> Unit,
    onSeeAllCourses: () -> Unit,
    onSettingsClick: () -> Unit,
    onResourcesClick: () -> Unit,
    onOpenSpaces: () -> Unit,
    onOpenAssistant: () -> Unit,
    onOpenCalendar: () -> Unit
) {
    val dashboard by RepositoryProvider.dashboard.state.collectAsState()

    LaunchedEffect(Unit) {
        RepositoryProvider.dashboard.refresh()
    }

    if (dashboard.loading && dashboard.courses.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            AulaLoading(message = "Preparando tu espacio...")
        }
        return
    }

    LoadTrace.Frame("back")
    if (dashboard.courses.isNotEmpty()) LoadTrace.Frame("courses")
    val now = LocalDateTime.now()
    val pending = dashboard.activities.filter {
        it.type == ActivityType.TAREA && it.status != ActivityStatus.COMPLETO &&
            it.status != ActivityStatus.VENCIDO
    }
    val upcoming = pending
        .filter { it.dueDate != null && it.dueDate.isAfter(now) }
        .sortedBy { it.dueDate }
    val nextTask = upcoming.firstOrNull()
    val carouselSpaces = upcoming.drop(1)
    val courseLabels = dashboard.courses.associate { it.id to it.code }
    val firstName = RepositoryProvider.displayName()
        .trim()
        .substringBefore(' ')
        .ifBlank { "estudiante" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, top = 14.dp, end = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") {
            HomeHeader(
                onAssistant = onOpenAssistant,
                firstName = firstName,
                period = RepositoryProvider.period(),
                onCalendarClick = onOpenCalendar,
                onSettingsClick = onSettingsClick
            )
        }

        item(key = "library") {
            LibraryLinks(onResourcesClick, onOpenSpaces)
        }

        item(key = "courses") {
            SectionHeader("Mis cursos", "Ver todos", onSeeAllCourses)
            if (dashboard.courses.isNotEmpty()) {
                CourseShelf(dashboard.courses, onCourseClick)
            } else if (!dashboard.loading && dashboard.error == null) {
                Text("No hay cursos registrados para este periodo.", style = MaterialTheme.typography.bodyMedium)
            }
        }

        item(key = "tasks") {
            SectionHeader("Próximas tareas", "Ver todas", onSeeAllTasks)
        }

        item(key = "hero") {
            if (nextTask != null) {
                NextTaskHero(
                    activity = nextTask,
                    courseLabel = courseLabels[nextTask.courseId],
                    onPlan = { onPlanTask(nextTask) },
                    onOpenTask = { onTaskClick(nextTask) }
                )
            } else if (dashboard.activitiesLoading) {
                AulaLoading(message = "Buscando tareas…")
            } else if (dashboard.error == null) {
                Text("No hay entregas próximas.", style = MaterialTheme.typography.bodyMedium)
            }
        }

        if (dashboard.error != null) {
            item(key = "error") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    EmptyState(
                        icon = Icons.Outlined.Schedule,
                        title = "No se pudieron cargar tus tareas",
                        message = dashboard.error.orEmpty()
                    )
                    TextButton(
                        onClick = { RepositoryProvider.dashboard.refresh(force = true) },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text("Reintentar")
                    }
                }
            }
        }

        if (carouselSpaces.isNotEmpty()) {
            item(key = "spaces-row") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(end = 4.dp)
                ) {
                    items(carouselSpaces.take(6), key = { it.id }) { activity ->
                        SpaceCard(
                            activity = activity,
                            courseLabel = courseLabels[activity.courseId],
                            onClick = { onTaskClick(activity) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(
    onAssistant: () -> Unit,
    firstName: String,
    period: Int,
    onCalendarClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(UnamBlue),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.logo_app),
                contentDescription = null,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            ModeSelector(assistant = false, onSwitch = onAssistant)
            Text(
                text = "Hola, $firstName · $period",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onCalendarClick) {
            Icon(
                imageVector = Icons.Outlined.CalendarMonth,
                contentDescription = "Calendario",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = onSettingsClick) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = "Ajustes",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun NextTaskHero(
    activity: Activity,
    courseLabel: String?,
    onPlan: () -> Unit,
    onOpenTask: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenTask),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "PRÓXIMA ENTREGA",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.weight(1f))
                CourseCode(courseLabel ?: activity.courseId)
            }

            Text(
                text = activity.title,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            activity.dueDate?.let { due ->
                Text(
                    text = "${due.formatDueDate()} · ${due.relativeDueLabel()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusChip(status = activity.status)
                taskStage(activity).takeUnless { it == "Planificar" }?.let { PlanChip(it) }
            }

            Button(
                onClick = onPlan,
                shape = MaterialTheme.shapes.small
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Abrir en Trazo")
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    action: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f)
        )
        if (action != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(action, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun SpaceCard(
    activity: Activity,
    courseLabel: String?,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .width(238.dp)
            .height(158.dp)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CourseCode(courseLabel ?: activity.courseId)
                    Spacer(Modifier.weight(1f))
                    StatusChip(status = activity.status)
                }
                Text(
                    text = activity.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (activity.status == ActivityStatus.COMPLETO) {
                        "Completado"
                    } else {
                        "Ver tarea  →"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (activity.status == ActivityStatus.COMPLETO) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.secondary
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = activity.dueDate?.relativeDueLabel() ?: "Sin fecha",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun CourseCode(label: String) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun PlanChip(label: String) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
