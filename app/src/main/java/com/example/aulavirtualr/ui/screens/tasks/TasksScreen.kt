package com.example.aulavirtualr.ui.screens.tasks

import com.example.aulavirtualr.ui.navigation.AulaBackButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.aulavirtualr.data.RepositoryProvider
import com.example.aulavirtualr.data.model.Activity
import com.example.aulavirtualr.data.model.ActivityStatus
import com.example.aulavirtualr.data.model.ActivityType
import com.example.aulavirtualr.ui.components.EmptyState
import com.example.aulavirtualr.ui.components.ExpandableSection
import com.example.aulavirtualr.ui.components.SectionTitle
import com.example.aulavirtualr.ui.components.TaskRow
import java.time.LocalDateTime

@Composable
fun TasksScreen(onBack: () -> Unit, onActivityClick: (Activity) -> Unit) {
    val dashboard by RepositoryProvider.dashboard.state.collectAsState()

    LaunchedEffect(Unit) {
        RepositoryProvider.dashboard.refresh()
    }

    val tasks = dashboard.activities.filter { it.type == ActivityType.TAREA }
    val courseLabels = dashboard.courses.associate { it.id to it.code }
    val activitiesLoading = dashboard.activitiesLoading
    val error = dashboard.error

    val now = LocalDateTime.now()
    val upcoming = tasks
        .filter { it.status != ActivityStatus.COMPLETO && it.dueDate != null && it.dueDate.isAfter(now) }
        .sortedBy { it.dueDate }
    val overdue = tasks
        .filter { it.status != ActivityStatus.COMPLETO && it.dueDate != null && !it.dueDate.isAfter(now) }
        .sortedByDescending { it.dueDate }
    val completed = tasks
        .filter { it.status == ActivityStatus.COMPLETO }
        .sortedByDescending { it.dueDate }

    val listState = rememberLazyListState()

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(bottom = 4.dp)) {
                androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    AulaBackButton(onBack)
                    Text(
                        text = "Tareas",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Text(
                    text = "${upcoming.size} pendientes · ${overdue.size} vencidas · ${completed.size} completadas",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (dashboard.syncingStatuses) {
                    Text(
                        text = "Sincronizando estados de todas las tareas...",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (activitiesLoading && tasks.isEmpty()) {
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
                    title = "No se pudieron cargar las tareas",
                    message = error
                )
            }
        }

        item { SectionTitle("Pendientes") }

        if (upcoming.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.AutoMirrored.Outlined.Assignment,
                    title = "Nada pendiente",
                    message = "No tienes entregas próximas."
                )
            }
        } else {
            items(upcoming) { activity ->
                TaskRow(
                    activity = activity,
                    courseLabel = courseLabels[activity.courseId],
                    onClick = { onActivityClick(activity) }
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
                            onClick = { onActivityClick(activity) }
                        )
                    }
                }
            }
        }

        if (completed.isNotEmpty()) {
            item {
                ExpandableSection(
                    title = "Completadas",
                    count = completed.size,
                    initiallyExpanded = false
                ) {
                    completed.forEach { activity ->
                        TaskRow(
                            activity = activity,
                            courseLabel = courseLabels[activity.courseId],
                            onClick = { onActivityClick(activity) }
                        )
                    }
                }
            }
        }
    }
}
