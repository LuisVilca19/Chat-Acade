package com.example.aulavirtualr.ui.screens.spaces

import com.example.aulavirtualr.ui.navigation.AulaBackButton
import com.example.aulavirtualr.ui.screens.assistant.taskStage
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.aulavirtualr.data.RepositoryProvider
import com.example.aulavirtualr.data.model.Activity
import com.example.aulavirtualr.data.model.ActivityStatus
import com.example.aulavirtualr.data.model.ActivityType
import com.example.aulavirtualr.ui.components.AulaLoading
import com.example.aulavirtualr.ui.components.EmptyState
import com.example.aulavirtualr.ui.components.StatusChip
import com.example.aulavirtualr.ui.util.relativeDueLabel
import java.time.LocalDateTime

private enum class SpaceFilter(val label: String) {
    TODAS("Todas"),
    PENDIENTES("Pendientes"),
    VENCIDAS("Vencidas")
}

@Composable
fun SpacesScreen(onBack: () -> Unit,
    onPlanTask: (Activity) -> Unit,
    onActivityClick: (Activity) -> Unit,
    onOpenAssistant: () -> Unit
) {
    val dashboard by RepositoryProvider.dashboard.state.collectAsState()
    var query by rememberSaveable { androidx.compose.runtime.mutableStateOf("") }
    var filter by rememberSaveable { androidx.compose.runtime.mutableStateOf(SpaceFilter.PENDIENTES) }

    LaunchedEffect(Unit) {
        RepositoryProvider.dashboard.refresh()
    }

    if (dashboard.loading && dashboard.activities.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            AulaLoading(message = "Cargando tus espacios...")
        }
        return
    }

    val now = LocalDateTime.now()
    val courseLabels = dashboard.courses.associate { it.id to it.code }
    val activities = dashboard.activities
        .filter { it.type == ActivityType.TAREA }
        .distinctBy { it.id }
        .sortedWith(
            compareBy<Activity> { it.status == ActivityStatus.COMPLETO }
                .thenBy { it.dueDate?.isBefore(now) == true }
                .thenBy { it.dueDate }
        )

    val filtered = activities.filter { activity ->
        val matchesQuery = query.isBlank() ||
            activity.title.contains(query, ignoreCase = true) ||
            (courseLabels[activity.courseId] ?: "").contains(query, ignoreCase = true)
        val matchesFilter = when (filter) {
            SpaceFilter.TODAS -> true
            SpaceFilter.PENDIENTES -> activity.status != ActivityStatus.COMPLETO &&
                activity.dueDate?.isAfter(now) == true
            SpaceFilter.VENCIDAS -> activity.status != ActivityStatus.COMPLETO &&
                activity.dueDate?.isAfter(now) == false
        }
        matchesQuery && matchesFilter
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "title") {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        AulaBackButton(onBack)
                        Text(
                            text = "Espacios",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Text(
                        text = "Tus consignas convertidas en plan de trabajo",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item(key = "search") {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null
                        )
                    },
                    placeholder = { Text("Buscar por curso o título") }
                )
            }

            item(key = "filters") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(SpaceFilter.entries, key = { it.name }) { option ->
                        FilterChip(
                            selected = filter == option,
                            onClick = { filter = option },
                            label = { Text(option.label) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        icon = Icons.Outlined.Schedule,
                        title = "Sin espacios en esta vista",
                        message = "Crea un espacio desde una tarea o cambia el filtro."
                    )
                }
            } else {
                items(filtered, key = { it.id }) { activity ->
                    SpaceRow(
                        activity = activity,
                        courseLabel = courseLabels[activity.courseId],
                        onPlan = { onPlanTask(activity) },
                        onClick = { onActivityClick(activity) }
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onOpenAssistant,
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null
                )
            },
            text = { Text("Nuevo espacio") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 20.dp)
        )
    }
}

@Composable
private fun SpaceRow(
    onPlan: () -> Unit,
    activity: Activity,
    courseLabel: String?,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = courseLabel ?: activity.courseId,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
                Spacer(Modifier.weight(1f))
                StatusChip(status = activity.status)
            }

            Text(
                text = activity.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = activity.dueDate?.relativeDueLabel() ?: "Sin fecha",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
                Text(
                    modifier = Modifier.clickable(onClick = onPlan).padding(10.dp),
                    text = if (activity.status == ActivityStatus.COMPLETO) {
                        "Completado"
                    } else {
                        taskStage(activity) + "  →"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (activity.status == ActivityStatus.COMPLETO) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.secondary
                    }
                )
            }
        }
    }
}
