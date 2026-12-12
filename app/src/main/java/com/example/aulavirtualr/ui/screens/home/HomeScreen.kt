package com.example.aulavirtualr.ui.screens.home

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.aulavirtualr.R
import com.example.aulavirtualr.data.RepositoryProvider
import com.example.aulavirtualr.data.model.Activity
import com.example.aulavirtualr.data.model.ActivityStatus
import com.example.aulavirtualr.data.model.ActivityType
import com.example.aulavirtualr.data.model.Course
import com.example.aulavirtualr.data.model.Week
import com.example.aulavirtualr.ui.components.AulaLoading
import com.example.aulavirtualr.ui.components.CourseCard
import com.example.aulavirtualr.ui.components.EmptyState
import com.example.aulavirtualr.ui.components.ExpandableSection
import com.example.aulavirtualr.ui.components.SectionTitle
import com.example.aulavirtualr.ui.components.TaskRow
import com.example.aulavirtualr.ui.util.formatShortDate
import java.time.LocalDateTime

@Composable
fun HomeScreen(
    onCourseClick: (String) -> Unit,
    onTaskClick: (Activity) -> Unit,
    onSeeAllTasks: () -> Unit,
    onSeeAllCourses: () -> Unit,
    onSettingsClick: () -> Unit,
    onResourcesClick: () -> Unit
) {
    val dashboard by RepositoryProvider.dashboard.state.collectAsState()

    LaunchedEffect(Unit) {
        RepositoryProvider.dashboard.refresh()
    }

    val courses = dashboard.courses
    val pending = dashboard.activities.filter {
        it.type == ActivityType.TAREA && it.status != ActivityStatus.COMPLETO
    }
    val currentWeek = dashboard.currentWeek
    val loading = dashboard.loading
    val activitiesLoading = dashboard.activitiesLoading
    val error = dashboard.error

    if (dashboard.loading && courses.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            AulaLoading(message = "Cargando tu aula...")
        }
        return
    }

    val now = LocalDateTime.now()
    val upcoming = pending
        .filter { it.dueDate != null && it.dueDate.isAfter(now) }
        .sortedBy { it.dueDate }
    val overdue = pending
        .filter { it.dueDate != null && !it.dueDate.isAfter(now) }
        .sortedByDescending { it.dueDate }
    val courseLabels = courses.associate { it.id to it.code }

    val listState = rememberLazyListState()

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = painterResource(id = R.drawable.logo_app),
                    contentDescription = null,
                    modifier = Modifier.size(38.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hola, ${RepositoryProvider.displayName()}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Periodo ${RepositoryProvider.period()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text(
                        text = "2026-II",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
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

        if (loading && courses.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.onBackground)
                }
            }
        }

        if (error != null) {
            item {
                EmptyState(
                    icon = Icons.Outlined.Warning,
                    title = "No se pudieron cargar los datos",
                    message = error
                )
            }
        }

        item {
            currentWeek?.let { CurrentWeekCard(it) }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(
                    title = "Pendientes",
                    value = upcoming.size.toString(),
                    icon = Icons.AutoMirrored.Outlined.Assignment,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = "Cursos",
                    value = courses.size.toString(),
                    icon = Icons.AutoMirrored.Outlined.MenuBook,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (dashboard.syncingStatuses) {
            item {
                Text(
                    text = "Sincronizando estados de todas las tareas...",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onResourcesClick),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudUpload,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Mis Recursos",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Subir archivos al aula virtual",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "Abrir",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        item {
            SectionTitle(
                title = "Por vencer",
                action = "Ver todas",
                onAction = onSeeAllTasks
            )
        }

        if (activitiesLoading && upcoming.isEmpty()) {
            item {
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
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Actualizando estados de la semana...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (upcoming.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.AutoMirrored.Outlined.Assignment,
                    title = "No tienes entregas próximas",
                    message = "Cuando se acerque una fecha, aparecerá aquí."
                )
            }
        } else {
            items(upcoming.take(4)) { activity ->
                TaskRow(
                    activity = activity,
                    courseLabel = courseLabels[activity.courseId],
                    onClick = { onTaskClick(activity) }
                )
            }
        }

        if (overdue.isNotEmpty()) {
            item {
                ExpandableSection(
                    title = "Vencidas",
                    count = overdue.size,
                    initiallyExpanded = false
                ) {
                    overdue.forEach { activity ->
                        TaskRow(
                            activity = activity,
                            courseLabel = courseLabels[activity.courseId],
                            onClick = { onTaskClick(activity) }
                        )
                    }
                }
            }
        }

        item {
            SectionTitle(
                title = "Tus cursos",
                action = "Ver todos",
                onAction = onSeeAllCourses
            )
        }

        items(courses.take(3)) { course ->
            CourseCard(
                course = course,
                onClick = { onCourseClick(course.id) }
            )
        }
    }
}

@Composable
private fun CurrentWeekCard(week: Week) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Semana ${week.number} · ${week.unit}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = week.topic,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (week.startDate != null && week.endDate != null) {
                Text(
                    text = "${week.startDate.formatShortDate()} — ${week.endDate.formatShortDate()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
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
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
