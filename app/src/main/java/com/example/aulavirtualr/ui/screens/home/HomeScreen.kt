package com.example.aulavirtualr.ui.screens.home

import android.widget.Toast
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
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

private data class PlannerTemplate(
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

private val plannerTemplates = listOf(
    PlannerTemplate("Informe", "Técnico", Icons.Outlined.Description),
    PlannerTemplate("Laboratorio", "Práctica", Icons.Outlined.Science),
    PlannerTemplate("Ensayo", "Argumento", Icons.Outlined.EditNote),
    PlannerTemplate("Presentación", "Diapositivas", Icons.Outlined.Slideshow)
)

@Composable
fun HomeScreen(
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
    val context = LocalContext.current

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

    val now = LocalDateTime.now()
    val pending = dashboard.activities.filter {
        it.type == ActivityType.TAREA && it.status != ActivityStatus.COMPLETO
    }
    val upcoming = pending
        .filter { it.dueDate != null && it.dueDate.isAfter(now) }
        .sortedBy { it.dueDate }
    val overdue = pending
        .filter { it.dueDate != null && !it.dueDate.isAfter(now) }
        .sortedByDescending { it.dueDate }

    val nextTask = upcoming.firstOrNull()
    val spaces = (upcoming + overdue).distinctBy { it.id }
    val carouselSpaces = if (nextTask != null) spaces.drop(1) else spaces
    val courseLabels = dashboard.courses.associate { it.id to it.code }
    val firstName = RepositoryProvider.displayName()
        .trim()
        .substringBefore(' ')
        .ifBlank { "estudiante" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, top = 14.dp, end = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(key = "header") {
            HomeHeader(
                firstName = firstName,
                period = RepositoryProvider.period(),
                onCalendarClick = onOpenCalendar,
                onSettingsClick = onSettingsClick
            )
        }

        item(key = "hero") {
            if (nextTask != null) {
                NextTaskHero(
                    activity = nextTask,
                    courseLabel = courseLabels[nextTask.courseId],
                    onPlan = onOpenAssistant,
                    onOpenTask = { onTaskClick(nextTask) }
                )
            } else {
                PlannerHero(onOpenAssistant = onOpenAssistant)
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

        item(key = "spaces") {
            SectionHeader(
                title = "Seguir planificando",
                action = "Ver todo",
                onAction = onOpenSpaces
            )
        }

        if (carouselSpaces.isEmpty()) {
            item(key = "spaces-empty") {
                if (dashboard.activitiesLoading) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Cargando consignas...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (nextTask != null) {
                    NewSpaceCard(onClick = onOpenAssistant)
                } else {
                    EmptyState(
                        icon = Icons.Outlined.Schedule,
                        title = "Nada pendiente",
                        message = "Cuando tengas una consigna, aparecerá aquí para planificarla."
                    )
                }
            }
        } else {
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
                    item(key = "new-space") {
                        NewSpaceCard(onClick = onOpenAssistant)
                    }
                }
            }
        }

        item(key = "templates-header") {
            SectionHeader(title = "Empezar")
        }

        item(key = "templates") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(end = 4.dp)
            ) {
                items(plannerTemplates, key = { it.title }) { template ->
                    TemplateCard(
                        template = template,
                        onClick = onOpenAssistant
                    )
                }
            }
        }

        item(key = "quick-header") {
            SectionHeader(title = "Acciones rápidas")
        }

        item(key = "quick-actions") {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickAction(
                    icon = Icons.Outlined.PhotoCamera,
                    label = "Foto",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        Toast.makeText(
                            context,
                            "Próximamente: captura de consigna con cámara",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )
                QuickAction(
                    icon = Icons.Outlined.CloudDownload,
                    label = "SIGEUN",
                    modifier = Modifier.weight(1f),
                    onClick = onSeeAllCourses
                )
                QuickAction(
                    icon = Icons.Outlined.Mic,
                    label = "Voz",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        Toast.makeText(
                            context,
                            "Próximamente: nota de voz",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )
            }
        }

        item(key = "explore") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "chip-courses") {
                    AssistChip(onClick = onSeeAllCourses, label = { Text("Cursos") })
                }
                item(key = "chip-tasks") {
                    AssistChip(onClick = onSeeAllTasks, label = { Text("Tareas") })
                }
                item(key = "chip-calendar") {
                    AssistChip(onClick = onOpenCalendar, label = { Text("Calendario") })
                }
                item(key = "chip-resources") {
                    AssistChip(onClick = onResourcesClick, label = { Text("Mis Recursos") })
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(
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
            Text(
                text = "Hola, $firstName",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Periodo $period",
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
                PlanChip()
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
                Text("Planificar")
            }
        }
    }
}

@Composable
private fun PlannerHero(onOpenAssistant: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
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
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "ASISTENTE DE PLANIFICACIÓN",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = "¿Qué vamos a planificar hoy?",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = "Convierte una consigna en un plan con fechas, requisitos y checklist.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onOpenAssistant,
                shape = MaterialTheme.shapes.small
            ) {
                Text("Abrir asistente")
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Outlined.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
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
                        "Sin plan · toca para empezar"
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
private fun NewSpaceCard(onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .width(238.dp)
            .height(158.dp)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Nuevo espacio",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Desde una consigna",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TemplateCard(
    template: PlannerTemplate,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .width(142.dp)
            .height(128.dp)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = template.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(21.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = template.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = template.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QuickAction(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(78.dp)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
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
private fun PlanChip() {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text = "Sin plan",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
